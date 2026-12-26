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

    init {
        // Cualquier cambio, venga de la pantalla o de otra persona, se ve en el widget.
        scope.launch { combine(currentList, currentItems) { _, _ -> }.collect { ShoppingWidget.draw(context) } }
    }

    fun selectList(id: Long) {
        selectedId.value = id
        prefs.edit().putLong("list", id).apply()
    }

    /** Tilda o destilda, aprende el orden y anota la compra. Devuelve cómo deshacerlo, o null si no cambió nada. */
    suspend fun setNeeded(itemId: Long, needed: Boolean): (suspend () -> Unit)? = writes.withLock {
        val item = dao.item(itemId)?.takeIf { it.needed != needed } ?: return@withLock null
        val now = SystemClock.elapsedRealtime()
        val tripBefore = trip
        val purchasesBefore = dao.purchasesOf(itemId)
        var orderBefore = emptyMap<Long, Int?>()
        repository.setNeeded(itemId, needed, bought = !trip.isPlanning(now))
        if (needed) {
            trip = trip.returned(itemId)
        } else {
            trip.previous(item.listId, now)?.let { orderBefore = repository.learn(item.listId, it, itemId) }
            trip = trip.bought(item.listId, itemId, now)
        }
        suspend {
            writes.withLock {
                repository.setNeeded(itemId, !needed, bought = false)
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
