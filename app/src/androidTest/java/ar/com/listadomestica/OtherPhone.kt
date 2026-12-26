package ar.com.listadomestica

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ar.com.listadomestica.data.ShoppingDatabase
import ar.com.listadomestica.data.ShoppingItemEntity
import ar.com.listadomestica.data.ShoppingRepository
import ar.com.listadomestica.live.FirebaseLiveLists
import ar.com.listadomestica.live.Invitation
import ar.com.listadomestica.live.LiveSync
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/** 10.0.2.2 es la computadora que corre el emulador, donde está el Firebase simulado. */
fun useLocalFirebase(app: FirebaseApp) {
    FirebaseAuth.getInstance(app).useEmulator("10.0.2.2", 9099)
    FirebaseFirestore.getInstance(app).useEmulator("10.0.2.2", 8080)
}

/** Todo lo que guarda [path] visto como administrador, salteando las reglas. */
fun readAsAdmin(path: String): String {
    val url = "http://10.0.2.2:8080/v1/projects/demo-lista/databases/(default)/documents/$path"
    val connection = URL(url).openConnection().apply { setRequestProperty("Authorization", "Bearer owner") }
    return connection.getInputStream().bufferedReader().use { it.readText() }
}

/** Otra persona con su propia base y su propia identidad, en el mismo proceso. */
class OtherPhone(name: String) : AutoCloseable {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val app = FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, name).also(::useLocalFirebase)
    private val db = Room.inMemoryDatabaseBuilder(context, ShoppingDatabase::class.java).build()
    private val live = FirebaseLiveLists(FirebaseFirestore.getInstance(app), FirebaseAuth.getInstance(app))
    private val repository = ShoppingRepository(db, live)
    private val lock = Mutex()
    private val sync = LiveSync(db, live, lock)
    private val scope = CoroutineScope(Dispatchers.IO)

    fun join(text: String): Long = runBlocking {
        val id = lock.withLock { sync.join(Invitation.parse(text)!!).listId }
        scope.launch { sync.follow {} }
        id
    }

    fun items(listId: Long): List<ShoppingItemEntity> = runBlocking { db.shoppingDao().itemsOf(listId) }

    fun purchases(listId: Long, name: String): Int = runBlocking {
        db.shoppingDao().purchasesOf(items(listId).single { it.name == name }.id).size
    }

    fun toggle(listId: Long, name: String, needed: Boolean) = runBlocking {
        lock.withLock { repository.setNeeded(items(listId).single { it.name == name }.id, needed) }
    }

    fun waitUntil(listId: Long, condition: (List<ShoppingItemEntity>) -> Boolean) = runBlocking {
        withTimeout(20_000) { while (!condition(items(listId))) delay(100) }
    }

    override fun close() { scope.cancel(); db.close() }
}
