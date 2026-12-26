package ar.com.listadomestica

import android.content.Context
import android.os.SystemClock
import ar.com.listadomestica.data.ShoppingDatabase
import ar.com.listadomestica.data.ShoppingRepository
import ar.com.listadomestica.live.LiveSync
import ar.com.listadomestica.live.NoLiveLists
import ar.com.listadomestica.live.createLiveLists
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Lo que comparten la pantalla y el widget: hay uno solo mientras la app esté en memoria. */
@OptIn(ExperimentalCoroutinesApi::class)
class Shopping private constructor(context: Context) {
    private val db = ShoppingDatabase.get(context)
    val dao = db.shoppingDao()
    val live = createLiveLists() ?: NoLiveLists
    val repository = ShoppingRepository(db, live)

    /** Todo cambio se hace con este candado tomado. */
    val writes = Mutex()
    val liveSync = LiveSync(db, live, writes)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** La compra en curso, para aprender el orden del recorrido. Solo se toca con [writes] tomado. */
    var trip = Trip()

    private val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
    private val selectedId = MutableStateFlow(prefs.getLong("list", -1L))

    /** La lista elegida o, si ya no existe, la primera. */
    val currentList = combine(dao.observeLists(), selectedId) { all, id ->
        all.firstOrNull { it.id == id } ?: all.firstOrNull()
    }
    val currentItems = currentList.flatMapLatest { if (it == null) flowOf(emptyList()) else dao.observeItems(it.id) }

    /** Cuándo se compró por última vez cada artículo de la lista elegida. */
    val lastPurchases = currentList.flatMapLatest { list ->
        if (list == null) flowOf(emptyMap())
        else dao.observeLastPurchases(list.id).map { all -> all.associate { it.itemId to it.at } }
    }

    init {
        // Cualquier cambio, venga de la pantalla o de otra persona, se ve en el widget.
        scope.launch { combine(currentList, currentItems) { _, _ -> }.collect { ShoppingWidget.draw(context) } }
    }

    fun selectList(id: Long) {
        selectedId.value = id
        prefs.edit().putLong("list", id).apply()
    }

    class Change(val bought: Boolean, val undo: suspend () -> Unit)

    /**
     * Pasa un artículo de un lado al otro; si es una compra, la anota y aprende el orden. Con [skip] sale de lo
     * que falta sin haberse comprado. Devuelve null si no cambió nada.
     */
    suspend fun setNeeded(itemId: Long, needed: Boolean, skip: Boolean = false): Change? = writes.withLock {
        val item = dao.item(itemId)?.takeIf { it.needed != needed } ?: return@withLock null
        val now = SystemClock.elapsedRealtime()
        val tripBefore = trip
        val purchasesBefore = dao.purchasesOf(itemId)
        var orderBefore = emptyMap<Long, Int?>()
        val bought = !needed && !skip && !trip.isPlanning(now)
        repository.setNeeded(itemId, needed, bought)
        // Destildar borró una compra reciente: al deshacer, los demás tienen que volver a anotarla.
        val erased = dao.purchasesOf(itemId).size < purchasesBefore.size
        if (needed) {
            trip = trip.returned(itemId)
        } else if (!skip) {
            trip.previous(item.listId, now)?.let { orderBefore = repository.learn(item.listId, it, itemId) }
            trip = trip.bought(item.listId, itemId, now)
        }
        Change(bought) {
            writes.withLock {
                repository.setNeeded(itemId, !needed, bought = erased)
                repository.restorePurchases(itemId, purchasesBefore)
                repository.restoreOrder(orderBefore)
                trip = tripBefore
            }
        }
    }

    companion object {
        @Volatile private var instance: Shopping? = null
        fun get(context: Context): Shopping =
            instance ?: synchronized(this) { instance ?: Shopping(context.applicationContext).also { instance = it } }
    }
}
