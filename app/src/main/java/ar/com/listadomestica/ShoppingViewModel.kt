package ar.com.listadomestica

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ar.com.listadomestica.data.Backup
import ar.com.listadomestica.data.ShoppingDatabase
import ar.com.listadomestica.data.ShoppingItemEntity
import ar.com.listadomestica.data.ShoppingListEntity
import ar.com.listadomestica.data.ShoppingRepository
import ar.com.listadomestica.data.parseBackup
import ar.com.listadomestica.data.toJson
import ar.com.listadomestica.data.liveRef
import ar.com.listadomestica.live.Invitation
import ar.com.listadomestica.live.LiveException
import ar.com.listadomestica.live.LiveLimits
import ar.com.listadomestica.live.LiveProblem
import ar.com.listadomestica.live.LiveSync
import ar.com.listadomestica.live.NoLiveLists
import ar.com.listadomestica.live.createLiveLists
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class Invite(val listName: String, val invitation: Invitation)

private class Purchase(val listId: Long, val itemId: Long, val at: Long)

/** Aviso breve al pie. Si [undo] no es null, se ofrece «Deshacer». */
class Notice(val text: String, val undo: (() -> Unit)? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingViewModel(app: Application) : AndroidViewModel(app) {
    private val db = ShoppingDatabase.get(app)
    private val dao = db.shoppingDao()
    private val live = createLiveLists() ?: NoLiveLists

    /** Falso en las versiones compiladas sin servicio: no se ofrece compartir en vivo. */
    val canShareLive = live !== NoLiveLists
    private val repository = ShoppingRepository(db, live)
    private val prefs = app.getSharedPreferences("ui", Context.MODE_PRIVATE)
    private val writes = Mutex()
    private val liveSync = LiveSync(db, live, writes)
    private val selectedId = MutableStateFlow(prefs.getLong("list", -1L))
    private val whileVisible = SharingStarted.WhileSubscribed(5_000)

    /** Lo último que se tildó, para aprender el orden del recorrido. Solo se toca dentro de [write]. */
    private var lastPurchase: Purchase? = null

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

    /** La lista elegida o, si ya no existe, la primera. */
    val currentList = combine(dao.observeLists(), selectedId) { all, id ->
        all.firstOrNull { it.id == id } ?: all.firstOrNull()
    }.stateIn(viewModelScope, whileVisible, null)

    val items = currentList
        .flatMapLatest { list -> if (list == null) flowOf(emptyList()) else dao.observeItems(list.id) }
        .stateIn(viewModelScope, whileVisible, emptyList())

    init {
        write {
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

    fun selectList(id: Long) {
        selectedId.value = id
        prefs.edit().putLong("list", id).apply()
    }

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
        connect { selectList(liveSync.join(invitation)) }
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

    fun setNeeded(item: ShoppingItemEntity, needed: Boolean) {
        val now = SystemClock.elapsedRealtime()
        var purchaseBefore: Purchase? = null
        var orderBefore = emptyMap<Long, Int?>()
        write {
            repository.setNeeded(item.id, needed)
            val previous = lastPurchase
            purchaseBefore = previous
            if (needed) {
                if (previous?.itemId == item.id) lastPurchase = null
            } else {
                if (previous != null && previous.listId == item.listId && now - previous.at < SAME_TRIP_MILLIS) {
                    orderBefore = repository.learn(item.listId, previous.itemId, item.id)
                }
                lastPurchase = Purchase(item.listId, item.id, now)
            }
        }
        notify(if (needed) "${item.name}: falta comprar" else "${item.name}: ya tenemos") {
            write {
                repository.setNeeded(item.id, !needed)
                repository.restoreOrder(orderBefore)
                lastPurchase = purchaseBefore
            }
        }
    }

    fun forgetOrder(listId: Long) = write {
        dao.forgetOrder(listId)
        lastPurchase = null
    }

    fun needAll(listId: Long) = write { repository.needAll(listId) }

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
