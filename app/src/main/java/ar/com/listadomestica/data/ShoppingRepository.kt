package ar.com.listadomestica.data

import androidx.room.withTransaction
import ar.com.listadomestica.cleanName
import ar.com.listadomestica.learnOrder
import ar.com.listadomestica.live.LiveItem
import ar.com.listadomestica.live.ListKey
import ar.com.listadomestica.live.LiveLists
import ar.com.listadomestica.live.LiveRef
import ar.com.listadomestica.nameKey
import java.util.UUID

fun ShoppingItemEntity.toLive() = LiveItem(name, note, needed)

val ShoppingListEntity.liveRef: LiveRef?
    get() = if (remoteId != null && liveKey != null) LiveRef(remoteId, ListKey(liveKey)) else null

/**
 * Sale del nombre: si dos personas anotan «Pan» sin conexión, al reconectarse es el mismo artículo.
 * Si ya lo usa otro (que se llamaba así y fue renombrado), es al azar.
 */
fun newItemRemoteId(key: ListKey, name: String, taken: Collection<String?>): String {
    val id = key.itemId(nameKey(name))
    return if (id in taken) UUID.randomUUID().toString() else id
}

/**
 * Cambios sobre las listas. Cada uno es una transacción: se aplica entero o no se aplica.
 * Si la lista se comparte en vivo, además lo envía a [live].
 */
class ShoppingRepository(private val db: ShoppingDatabase, private val live: LiveLists) {
    private val dao = db.shoppingDao()

    /** Anota artículos como faltantes. Los que ya están en la lista no se duplican. */
    suspend fun addNeeded(listId: Long, entries: List<Pair<String, String>>) = db.withTransaction {
        dao.list(listId)?.let { list ->
            entries.forEach { (name, note) -> upsert(list, name, note, needed = true) }
        }
    }

    suspend fun setNeeded(itemId: Long, needed: Boolean) = db.withTransaction {
        dao.setNeeded(itemId, needed)
        ifLive(itemId) { ref, id -> live.change(ref, id, needed = needed) }
    }

    suspend fun needAll(listId: Long) = db.withTransaction {
        dao.itemsOf(listId).filterNot { it.needed }.forEach { setNeeded(it.id, true) }
    }

    suspend fun editItem(itemId: Long, name: String, note: String) = db.withTransaction {
        val item = dao.item(itemId) ?: return@withTransaction
        val edited = item.copy(name = cleanName(name), note = cleanName(note))
        if (edited.name.isEmpty() || edited == item) return@withTransaction
        dao.updateItem(edited)
        ifLive(itemId) { ref, id ->
            live.change(ref, id, edited.name.takeIf { it != item.name }, edited.note.takeIf { it != item.note })
        }
    }

    suspend fun deleteItem(itemId: Long) = db.withTransaction {
        ifLive(itemId) { ref, id -> live.remove(ref, id) }
        dao.deleteItem(itemId)
    }

    /** Repone un artículo borrado, salvo que mientras tanto haya vuelto por otro lado. */
    suspend fun undoDelete(item: ShoppingItemEntity) = db.withTransaction {
        val list = dao.list(item.listId) ?: return@withTransaction
        val items = dao.itemsOf(list.id)
        if (items.any { nameKey(it.name) == nameKey(item.name) }) return@withTransaction
        val ref = list.liveRef
        val remoteId = ref?.let {
            item.remoteId?.takeIf { id -> items.none { it.remoteId == id } }
                ?: newItemRemoteId(ref.key, item.name, items.map { it.remoteId })
        }
        dao.insertItem(item.copy(remoteId = remoteId))
        if (ref != null && remoteId != null) live.put(ref, remoteId, item.toLive())
    }

    suspend fun renameList(listId: Long, name: String) = db.withTransaction {
        dao.renameList(listId, name)
        dao.list(listId)?.liveRef?.let { live.rename(it, name) }
    }

    /** Registra que [current] se compró después de [previous]. Devuelve el orden anterior, para deshacer. */
    suspend fun learn(listId: Long, previous: Long, current: Long): Map<Long, Int?> = db.withTransaction {
        val before = dao.itemsOf(listId).associate { it.id to it.position }
        val order = before.filterValues { it != null }.entries.sortedBy { it.value }.map { it.key }
        learnOrder(order, previous, current).forEachIndexed { index, id ->
            if (before[id] != index) dao.setPosition(id, index)
        }
        before
    }

    suspend fun restoreOrder(positions: Map<Long, Int?>) = db.withTransaction {
        positions.forEach { (id, position) -> dao.setPosition(id, position) }
    }

    suspend fun snapshot(): Backup = db.withTransaction {
        Backup(dao.allLists().map { list ->
            BackupList(list.name, dao.itemsOf(list.id).map { BackupItem(it.name, it.note, it.needed, it.position) })
        })
    }

    /**
     * Sin [replace], suma: nada se borra y los artículos repetidos quedan como en el respaldo.
     * Nunca toca las listas en vivo, porque el cambio les llegaría a los demás.
     */
    suspend fun restore(backup: Backup, replace: Boolean) = db.withTransaction {
        if (replace) dao.deleteLocalLists()
        backup.lists.forEach { saved ->
            val name = cleanName(saved.name)
            val list = dao.allLists().firstOrNull { it.remoteId == null && nameKey(it.name) == nameKey(name) }
                ?: ShoppingListEntity(name = name).let { it.copy(id = dao.insertList(it)) }
            // El orden del respaldo solo se usa si esta lista todavía no aprendió uno propio.
            val hasOwnOrder = dao.itemsOf(list.id).any { it.position != null }
            saved.items.forEach { upsert(list, it.name, it.note, it.needed) }
            if (!hasOwnOrder) {
                val positions = saved.items.associate { nameKey(it.name) to it.position }
                dao.itemsOf(list.id).forEach { dao.setPosition(it.id, positions[nameKey(it.name)]) }
            }
        }
    }

    private suspend fun upsert(list: ShoppingListEntity, name: String, note: String, needed: Boolean) {
        val cleaned = cleanName(name)
        if (cleaned.isEmpty()) return
        val items = dao.itemsOf(list.id)
        val existing = items.firstOrNull { nameKey(it.name) == nameKey(cleaned) }
        if (existing == null) {
            val ref = list.liveRef
            val remoteId = ref?.let { newItemRemoteId(it.key, cleaned, items.map { item -> item.remoteId }) }
            val item = ShoppingItemEntity(
                listId = list.id, name = cleaned, note = cleanName(note), needed = needed, remoteId = remoteId
            )
            dao.insertItem(item)
            if (ref != null && remoteId != null) live.put(ref, remoteId, item.toLive())
        } else {
            val newNote = cleanName(note).ifEmpty { existing.note }
            dao.updateItem(existing.copy(note = newNote, needed = needed))
            ifLive(existing.id) { ref, id ->
                live.change(ref, id, note = newNote.takeIf { it != existing.note }, needed = needed)
            }
        }
    }

    private suspend fun ifLive(itemId: Long, send: (list: LiveRef, itemId: String) -> Unit) {
        val item = dao.item(itemId) ?: return
        val ref = dao.list(item.listId)?.liveRef ?: return
        send(ref, item.remoteId ?: return)
    }
}
