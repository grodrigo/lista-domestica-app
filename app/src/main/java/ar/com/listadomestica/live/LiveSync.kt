package ar.com.listadomestica.live

import androidx.room.withTransaction
import ar.com.listadomestica.data.ShoppingDatabase
import ar.com.listadomestica.data.ShoppingItemEntity
import ar.com.listadomestica.data.ShoppingListEntity
import ar.com.listadomestica.data.newItemRemoteId
import ar.com.listadomestica.data.liveRef
import ar.com.listadomestica.data.toLive
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Une la base del teléfono con las listas en vivo. La pantalla siempre lee la base local; acá se
 * copia en ella lo que llega. [writes] es el mismo candado que usan los cambios locales:
 * [share], [join] y [leave] se llaman con el candado ya tomado.
 */
class LiveSync(private val db: ShoppingDatabase, private val live: LiveLists, private val writes: Mutex) {
    private val dao = db.shoppingDao()
    private val peopleState = MutableStateFlow(emptyMap<String, Int>())

    /** Cuántos teléfonos comparten cada lista, por identificador del servidor. */
    val people = peopleState.asStateFlow()

    suspend fun share(listId: Long) {
        val list = dao.list(listId) ?: return
        if (list.remoteId != null) return
        checkSlot()
        if (dao.itemsOf(listId).size > LiveLimits.ITEMS) throw LiveException(LiveProblem.TOO_MANY_ITEMS)
        val key = ListKey.create()
        val ids = mutableMapOf<String, ShoppingItemEntity>()
        dao.itemsOf(listId).forEach { ids[newItemRemoteId(key, it.name, ids.keys)] = it }
        val ref = live.create(key, list.name, ids.mapValues { it.value.toLive() })
        db.withTransaction {
            dao.setLive(listId, ref.id, key.hex)
            ids.forEach { (id, item) -> dao.setItemRemoteId(item.id, id) }
        }
    }

    /** [isNew] es false si este teléfono ya estaba en la lista. */
    class Joined(val listId: Long, val isNew: Boolean)

    suspend fun join(invitation: Invitation): Joined {
        checkSlot()
        val joined = live.join(invitation)
        dao.listByRemoteId(joined.ref.id)?.let { return Joined(it.id, isNew = false) }
        return db.withTransaction {
            val id = dao.insertList(
                ShoppingListEntity(name = joined.name, remoteId = joined.ref.id, liveKey = joined.ref.key.hex)
            )
            joined.items.forEach { (remoteId, item) -> dao.insertItem(item.toEntity(id, remoteId)) }
            Joined(id, isNew = true)
        }
    }

    private suspend fun checkSlot() {
        if (dao.allLists().count { it.remoteId != null } >= LiveLimits.LISTS) throw LiveException(LiveProblem.TOO_MANY_LISTS)
    }

    /** Deja de compartir y conserva una copia propia en el teléfono. */
    suspend fun leave(listId: Long) {
        val ref = dao.list(listId)?.liveRef ?: return
        try {
            live.leave(ref)
        } catch (e: LiveException) {
            if (e.problem != LiveProblem.NO_ACCESS) throw e // sin acceso ya estamos afuera
        }
        detach(listId)
    }

    /** Mantiene al día las listas compartidas mientras corre. No termina sola. */
    suspend fun follow(onLost: (listName: String) -> Unit) {
        dao.observeLists().map { lists -> lists.mapNotNull { it.liveRef }.toSet() }.distinctUntilChanged()
            .collectLatest { refs ->
                coroutineScope { refs.forEach { ref -> launch { follow(ref, onLost) } } }
            }
    }

    /**
     * Envía lo pendiente y trae una vez cada lista. Devuelve false si quedó algo sin enviar.
     * Si alguna ya no se comparte, no hace nada: se avisa al abrir la app.
     */
    suspend fun refresh(): Boolean {
        val sent = withTimeoutOrNull(20_000) { live.flush() } != null
        dao.allLists().mapNotNull { it.liveRef }.forEach { ref ->
            try {
                withTimeoutOrNull(10_000) {
                    live.observe(ref).onEach { writes.withLock { mirror(ref.id, it) } }.firstOrNull { it.confirmed }
                }
            } catch (_: LiveException) {
                // Se vuelve a intentar la próxima vez.
            }
        }
        return sent
    }

    private suspend fun follow(ref: LiveRef, onLost: (String) -> Unit) {
        while (true) {
            try {
                live.observe(ref).collect { update -> writes.withLock { mirror(ref.id, update) } }
            } catch (e: LiveException) {
                if (e.problem == LiveProblem.NO_ACCESS) {
                    writes.withLock {
                        // Si salimos por decisión propia, la lista ya no figura como compartida.
                        dao.listByRemoteId(ref.id)?.let { detach(it.id); onLost(it.name) }
                    }
                    return
                }
            }
            delay(30_000)
        }
    }

    private suspend fun detach(listId: Long) = db.withTransaction {
        dao.setLive(listId, null, null)
        dao.itemsOf(listId).forEach { dao.setItemRemoteId(it.id, null) }
    }

    /** Copia una novedad en la base local. El orden del recorrido es de cada teléfono y no se toca. */
    internal suspend fun mirror(remoteId: String, update: LiveUpdate) = db.withTransaction {
        peopleState.update { it + (remoteId to update.people) }
        val list = dao.listByRemoteId(remoteId) ?: return@withTransaction
        update.name?.let { if (it != list.name) dao.renameList(list.id, it) }
        val remote = update.items
        val local = dao.itemsOf(list.id).associateBy { it.remoteId }
        remote.forEach { (id, item) ->
            val existing = local[id]
            if (existing == null) dao.insertItem(item.toEntity(list.id, id))
            else if (existing.toLive() != item.copy(skipped = false)) {
                if (existing.needed != item.needed && !item.skipped) dao.track(existing.id, item.needed)
                dao.updateItem(existing.copy(name = item.name, note = item.note, needed = item.needed))
            }
        }
        // Solo el servidor puede decir que algo ya no está: una copia parcial no alcanza para borrar.
        if (update.confirmed) local.forEach { (id, item) -> if (id != null && id !in remote) dao.deleteItem(item.id) }
    }

    private fun LiveItem.toEntity(listId: Long, remoteId: String) =
        ShoppingItemEntity(listId = listId, name = name, note = note, needed = needed, remoteId = remoteId)
}
