package ar.com.listadomestica

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ar.com.listadomestica.data.Backup
import ar.com.listadomestica.data.ShoppingItemEntity
import ar.com.listadomestica.data.ShoppingListEntity
import ar.com.listadomestica.data.parseBackup
import ar.com.listadomestica.data.toJson
import ar.com.listadomestica.data.liveRef
import ar.com.listadomestica.live.Invitation
import ar.com.listadomestica.live.LiveException
import ar.com.listadomestica.live.LiveLimits
import ar.com.listadomestica.live.LiveProblem
import ar.com.listadomestica.live.NoLiveLists
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Con cuántos se comparte una lista, para mostrar debajo del nombre. [people] es 0 si todavía no se sabe. */
fun sharingText(isLive: Boolean, people: Int) = when {
    !isLive -> "Sin compartir"
    people == 0 -> "Compartida"
    people == 1 -> "Solo vos por ahora"
    else -> "Compartida entre $people"
}

class Invite(val listName: String, val invitation: Invitation)

/** Aviso breve al pie. Si [undo] no es null, se ofrece «Deshacer». */
class Notice(val text: String, val undo: (() -> Unit)? = null)

class ShoppingViewModel(app: Application) : AndroidViewModel(app) {
    private val shopping = Shopping.get(app)
    private val dao = shopping.dao
    private val live = shopping.live
    private val repository = shopping.repository
    private val writes = shopping.writes
    private val liveSync = shopping.liveSync

    /** Falso en las versiones compiladas sin servicio: no se ofrece compartir en vivo. */
    val canShareLive = live !== NoLiveLists
    private val whileVisible = SharingStarted.WhileSubscribed(5_000)

    private val noticeChannel = Channel<Notice>(Channel.BUFFERED)
    val notices = noticeChannel.receiveAsFlow()

    /** Respaldo ya leído, a la espera de que se elija sumar o reemplazar. */
    private val pendingRestore = MutableStateFlow<Backup?>(null)
    val restoreRequest = pendingRestore.asStateFlow()

    /** Hay una operación en vivo esperando al servidor. */
    private val connectingState = MutableStateFlow(false)
    val connecting = connectingState.asStateFlow()

    /** Invitación recién creada, para mostrar y enviar. */
    private val inviteState = MutableStateFlow<Invite?>(null)
    val invite = inviteState.asStateFlow()

    val lists = dao.observeLists().stateIn(viewModelScope, whileVisible, emptyList())

    val currentList = shopping.currentList.stateIn(viewModelScope, whileVisible, null)
    val people = liveSync.people
    val items = shopping.currentItems.stateIn(viewModelScope, whileVisible, emptyList())

    val lastPurchases = shopping.lastPurchases.stateIn(viewModelScope, whileVisible, emptyMap())

    init {
        write {
            dao.deleteOrphanPurchases()
            if (dao.listCount() == 0) {
                val id = dao.insertList(ShoppingListEntity(name = "Supermercado"))
                listOf("Aceite de oliva", "Huevos", "Aceite", "Azúcar", "Harina integral", "Café", "Jabón tocador")
                    .forEach { dao.insertItem(ShoppingItemEntity(listId = id, name = it)) }
            }
        }
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { writes.withLock { block() } }
    }

    private fun notify(text: String, undo: (() -> Unit)? = null) {
        noticeChannel.trySend(Notice(text, undo))
    }

    fun selectList(id: Long) = shopping.selectList(id)

    fun createList(name: String) {
        val cleaned = cleanName(name)
        if (cleaned.isNotEmpty()) write { selectList(dao.insertList(ShoppingListEntity(name = cleaned))) }
    }

    fun renameList(id: Long, name: String) {
        val cleaned = cleanName(name)
        if (cleaned.isNotEmpty()) write { repository.renameList(id, cleaned) }
    }

    fun deleteList(list: ShoppingListEntity) {
        if (list.remoteId == null) write { if (dao.listCount() > 1) dao.deleteList(list.id) }
        else connect {
            liveSync.leave(list.id)
            if (dao.listCount() > 1) dao.deleteList(list.id)
        }
    }

    /** Se mantiene activa mientras la app está a la vista. */
    suspend fun followLiveLists() = liveSync.follow { name ->
        notify("«$name» ya no está compartida; te queda tu copia")
    }

    fun shareLive(list: ShoppingListEntity) = connect {
        liveSync.share(list.id)
        createInvite(list.id)
    }

    fun inviteTo(list: ShoppingListEntity) = connect { createInvite(list.id) }

    private suspend fun createInvite(listId: Long) {
        val list = dao.list(listId) ?: return
        inviteState.value = Invite(list.name, live.invite(list.liveRef ?: return))
    }

    fun closeInvite() { inviteState.value = null }

    fun joinLive(text: String) {
        val invitation = Invitation.parse(text) ?: return
        connect {
            val joined = liveSync.join(invitation)
            selectList(joined.listId)
            if (!joined.isNew) notify("Ya estás en esta lista")
        }
    }

    fun leaveLive(list: ShoppingListEntity) = connect {
        liveSync.leave(list.id)
        notify("Dejaste de compartir «${list.name}»; te queda tu copia")
    }

    private fun connect(block: suspend () -> Unit) {
        connectingState.value = true
        write {
            try {
                block()
            } catch (e: LiveException) {
                notify(
                    when (e.problem) {
                        LiveProblem.BAD_CODE ->
                            "La invitación no sirve, venció o la lista está completa (${LiveLimits.PEOPLE} personas)"
                        LiveProblem.NO_ACCESS -> "El servidor no lo permitió"
                        LiveProblem.TOO_MANY_LISTS -> "Podés estar en ${LiveLimits.LISTS} listas en vivo como máximo"
                        LiveProblem.TOO_MANY_ITEMS -> "En vivo entran hasta ${LiveLimits.ITEMS} artículos por lista"
                        LiveProblem.NO_CONNECTION -> "No se pudo conectar. Probá de nuevo con Internet"
                    }
                )
            } finally {
                connectingState.value = false
            }
        }
    }

    fun addItem(name: String) = addItems(listOf(name to ""))

    /** Si un artículo ya existe en la lista, lo vuelve a anotar como faltante en vez de duplicarlo. */
    fun addItems(entries: List<Pair<String, String>>) {
        val listId = currentList.value?.id ?: return
        write {
            if (!repository.addNeeded(listId, entries)) {
                notify("La lista está completa: en vivo entran hasta ${LiveLimits.ITEMS} artículos")
            }
        }
    }

    /** Con [skip], deja de faltar por esta vez, sin contar como compra. */
    fun setNeeded(item: ShoppingItemEntity, needed: Boolean, skip: Boolean = false) {
        viewModelScope.launch {
            val change = shopping.setNeeded(item.id, needed, skip) ?: return@launch
            val what = when {
                needed -> "falta comprar"
                skip -> "esta vez no"
                change.bought -> "comprado"
                else -> "ya tenemos"
            }
            notify("${item.name}: $what") {
                viewModelScope.launch { change.undo() }
            }
        }
    }

    fun forgetOrder(listId: Long) = write {
        dao.forgetOrder(listId)
        shopping.trip = Trip()
    }

    fun needAll(listId: Long) {
        val now = SystemClock.elapsedRealtime()
        write {
            repository.needAll(listId)
            shopping.trip = shopping.trip.planning(now)
        }
    }

    fun editItem(item: ShoppingItemEntity, name: String, note: String) = write { repository.editItem(item.id, name, note) }

    fun deleteItem(item: ShoppingItemEntity) {
        write { repository.deleteItem(item.id) }
        notify("${item.name}: borrado") { write { repository.undoDelete(item) } }
    }

    fun exportBackup(uri: Uri) = write {
        val saved = attempt {
            val json = repository.snapshot().toJson()
            withContext(Dispatchers.IO) {
                // "wt" vacía el archivo antes de escribir, por si se elige uno que ya existía.
                val stream = checkNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                stream.bufferedWriter().use { it.write(json) }
            }
        }
        notify(if (saved != null) "Respaldo guardado" else "No se pudo guardar el respaldo")
    }

    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            val text = attempt {
                withContext(Dispatchers.IO) {
                    checkNotNull(getApplication<Application>().contentResolver.openInputStream(uri))
                        .bufferedReader().use { it.readText() }
                }
            }
            val backup = text?.let(::parseBackup)
            if (backup == null) notify("Ese archivo no es un respaldo de esta app") else pendingRestore.value = backup
        }
    }

    fun restore(backup: Backup, replace: Boolean) {
        pendingRestore.value = null
        write {
            repository.restore(backup, replace)
            notify("Respaldo recuperado")
        }
    }

    fun cancelRestore() { pendingRestore.value = null }

    private suspend fun <T : Any> attempt(block: suspend () -> T): T? =
        try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
}
