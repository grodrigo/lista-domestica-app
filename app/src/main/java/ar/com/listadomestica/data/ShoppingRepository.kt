package ar.com.listadomestica.data

import androidx.room.withTransaction
import ar.com.listadomestica.cleanName
import ar.com.listadomestica.learnOrder
import ar.com.listadomestica.live.LiveEdit
import ar.com.listadomestica.live.LiveItem
import ar.com.listadomestica.live.LiveLimits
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
 * Si la lista se comparte en vivo, además se envía a [live], todo junto y una vez guardado.
 */
class ShoppingRepository(private val db: ShoppingDatabase, private val live: LiveLists) {
    private val dao = db.shoppingDao()

    /** Lo que hay que enviar al terminar la transacción, por lista y por artículo. */
    private class Outbox {
        val edits = linkedMapOf<LiveRef, MutableMap<String, LiveEdit?>>()

        fun add(list: LiveRef, itemId: String, edit: LiveEdit?) {
            val items = edits.getOrPut(list) { linkedMapOf() }
            val previous = items[itemId]
            items[itemId] =
                if (edit == null || previous == null) edit
                else LiveEdit(
                    edit.name ?: previous.name, edit.note ?: previous.note, edit.needed ?: previous.needed,
                    if (edit.needed != null) edit.skipped else previous.skipped
                )
        }
    }

    private suspend fun <T> change(block: suspend Outbox.() -> T): T {
        val outbox = Outbox()
        val result = db.withTransaction { outbox.block() }
        outbox.edits.forEach { (list, edits) -> live.edit(list, edits) }
        return result
    }

    /**
     * Anota artículos como faltantes. Los que ya están en la lista no se duplican.
     * Devuelve false si alguno no entró, porque las listas en vivo tienen un tope.
     */
    suspend fun addNeeded(listId: Long, entries: List<Pair<String, String>>): Boolean = change {
        val list = dao.list(listId) ?: return@change true
        entries.map { (name, note) -> upsert(list, name, note, needed = true) }.all { it }
    }

    /** Sin [bought], deja de faltar pero no se anota una compra. Destildar algo recién comprado la borra. */
    suspend fun setNeeded(itemId: Long, needed: Boolean, bought: Boolean = true) = change {
        if (needed || bought) dao.track(itemId, needed)
        markNeeded(itemId, needed, skipped = !needed && !bought)
    }

    suspend fun restorePurchases(itemId: Long, purchases: List<Long>) = db.withTransaction {
        dao.deletePurchases(itemId)
        purchases.forEach { dao.insertPurchase(PurchaseEntity(itemId = itemId, at = it)) }
    }

    suspend fun needAll(listId: Long) = change {
        dao.itemsOf(listId).filterNot { it.needed }.forEach { markNeeded(it.id, true) }
    }

    private suspend fun Outbox.markNeeded(itemId: Long, needed: Boolean, skipped: Boolean = false) {
        dao.setNeeded(itemId, needed)
        send(itemId, LiveEdit(needed = needed, skipped = skipped))
    }

    suspend fun editItem(itemId: Long, name: String, note: String) = change {
        val item = dao.item(itemId) ?: return@change
        val edited = item.copy(name = cleanName(name), note = cleanName(note))
        if (edited.name.isEmpty() || edited == item) return@change
        dao.updateItem(edited)
        send(itemId, LiveEdit(edited.name.takeIf { it != item.name }, edited.note.takeIf { it != item.note }))
    }

    suspend fun deleteItem(itemId: Long) = change {
        send(itemId, null)
        dao.deleteItem(itemId)
    }

    /** Repone un artículo borrado, salvo que mientras tanto haya vuelto por otro lado. */
    suspend fun undoDelete(item: ShoppingItemEntity) = change {
        val list = dao.list(item.listId) ?: return@change
        val items = dao.itemsOf(list.id)
        if (items.any { nameKey(it.name) == nameKey(item.name) }) return@change
        val ref = list.liveRef
        val remoteId = ref?.let {
            item.remoteId?.takeIf { id -> items.none { it.remoteId == id } }
                ?: newItemRemoteId(ref.key, item.name, items.map { it.remoteId })
        }
        sendNew(dao.insertItem(item.copy(remoteId = remoteId)), item)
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
            BackupList(list.name, dao.itemsOf(list.id).map { BackupItem(it.name, it.note, it.needed, it.position, dao.purchasesOf(it.id)) })
        })
    }

    /**
     * Sin [replace], suma: nada se borra y los artículos repetidos quedan como en el respaldo.
     * Nunca toca las listas en vivo, porque el cambio les llegaría a los demás.
     */
    suspend fun restore(backup: Backup, replace: Boolean) = change {
        if (replace) dao.deleteLocalLists()
        backup.lists.forEach { saved ->
            val name = cleanName(saved.name)
            val list = dao.allLists().firstOrNull { it.remoteId == null && nameKey(it.name) == nameKey(name) }
                ?: ShoppingListEntity(name = name).let { it.copy(id = dao.insertList(it)) }
            // El orden del respaldo solo se usa si esta lista todavía no aprendió uno propio.
            val hasOwnOrder = dao.itemsOf(list.id).any { it.position != null }
            saved.items.forEach { upsert(list, it.name, it.note, it.needed) }
            val ids = dao.itemsOf(list.id).associate { nameKey(it.name) to it.id }
            saved.items.forEach { item ->
                val id = ids[nameKey(cleanName(item.name))] ?: return@forEach
                (item.bought - dao.purchasesOf(id).toSet()).forEach { dao.insertPurchase(PurchaseEntity(itemId = id, at = it)) }
            }
            if (!hasOwnOrder) {
                val positions = saved.items.associate { nameKey(it.name) to it.position }
                dao.itemsOf(list.id).forEach { dao.setPosition(it.id, positions[nameKey(it.name)]) }
            }
        }
    }

    /** Devuelve false si la lista en vivo ya está completa. */
    private suspend fun Outbox.upsert(list: ShoppingListEntity, name: String, note: String, needed: Boolean): Boolean {
        val cleaned = cleanName(name)
        if (cleaned.isEmpty()) return true
        val items = dao.itemsOf(list.id)
        val existing = items.firstOrNull { nameKey(it.name) == nameKey(cleaned) }
        if (existing == null) {
            val ref = list.liveRef
            if (ref != null && items.size >= LiveLimits.ITEMS) return false
            val item = ShoppingItemEntity(
                listId = list.id, name = cleaned, note = cleanName(note), needed = needed,
                remoteId = ref?.let { newItemRemoteId(it.key, cleaned, items.map { item -> item.remoteId }) }
            )
            sendNew(dao.insertItem(item), item)
        } else {
            val newNote = cleanName(note).ifEmpty { existing.note }
            dao.updateItem(existing.copy(note = newNote, needed = needed))
            send(existing.id, LiveEdit(note = newNote.takeIf { it != existing.note }, needed = needed))
        }
        return true
    }

    private suspend fun Outbox.sendNew(itemId: Long, item: ShoppingItemEntity) =
        send(itemId, LiveEdit(item.name, item.note, item.needed))

    /** Si el artículo es de una lista en vivo, deja el cambio listo para enviar. */
    private suspend fun Outbox.send(itemId: Long, edit: LiveEdit?) {
        val item = dao.item(itemId) ?: return
        val ref = dao.list(item.listId)?.liveRef ?: return
        add(ref, item.remoteId ?: return, edit)
    }
}
