package ar.com.listadomestica

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ar.com.listadomestica.data.*
import ar.com.listadomestica.live.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Anota lo que se enviaría al servidor. */
class FakeLive : LiveLists {
    val sent = mutableListOf<String>()
    override suspend fun create(key: ListKey, name: String, items: Map<String, LiveItem>) = LiveRef("R", key)
    override suspend fun invite(list: LiveRef) = Invitation("ABCDEFGH23", list.key)
    override suspend fun join(invitation: Invitation) = LiveList(LiveRef("R", invitation.key), "Súper", emptyMap())
    override suspend fun leave(list: LiveRef) = Unit
    override fun observe(list: LiveRef): Flow<LiveUpdate> = emptyFlow()
    override fun rename(list: LiveRef, name: String) { sent += "nombre $name" }
    override fun put(list: LiveRef, itemId: String, item: LiveItem) { sent += "alta ${item.name}" }
    override fun change(list: LiveRef, itemId: String, name: String?, note: String?, needed: Boolean?) {
        sent += "cambio $name $note $needed"
    }
    override fun remove(list: LiveRef, itemId: String) { sent += "baja" }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveSyncTest {
    private lateinit var db: ShoppingDatabase
    private val live = FakeLive()
    private lateinit var repository: ShoppingRepository
    private lateinit var sync: LiveSync
    private var listId = 0L

    @Before fun open() = runBlocking<Unit> {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ShoppingDatabase::class.java).build()
        repository = ShoppingRepository(db, live)
        sync = LiveSync(db, live, Mutex())
        listId = db.shoppingDao().insertList(ShoppingListEntity(name = "Súper"))
        repository.addNeeded(listId, listOf("Pan" to "", "Café" to "x1"))
    }

    @After fun close() = db.close()

    private suspend fun items() = db.shoppingDao().itemsOf(listId)
    private suspend fun item(name: String) = items().single { it.name == name }

    @Test fun unaListaPropiaNoEnviaNada() = runBlocking {
        repository.setNeeded(item("Pan").id, false)
        repository.renameList(listId, "Compras")
        repository.deleteItem(item("Café").id)
        assertEquals(emptyList<String>(), live.sent)
    }

    @Test fun unaCompartidaEnviaSoloLoQueCambio() = runBlocking {
        sync.share(listId)
        repository.setNeeded(item("Pan").id, false)
        repository.editItem(item("Café").id, "Café", "x2")
        repository.addNeeded(listId, listOf("Yerba" to "", "PAN" to ""))
        val pan = item("Pan")
        repository.deleteItem(pan.id)
        repository.undoDelete(pan)
        assertEquals(
            listOf("cambio null null false", "cambio null x2 null", "alta Yerba", "cambio null null true", "baja", "alta Pan"),
            live.sent
        )
        assertEquals(pan.remoteId, item("Pan").remoteId)
    }

    @Test fun unaCopiaParcialNoBorraYElOrdenPropioSeConserva() = runBlocking {
        sync.share(listId)
        repository.learn(listId, item("Pan").id, item("Café").id)
        val pan = item("Pan")
        val soloPan = mapOf(pan.remoteId!! to LiveItem("Pan", "lactal", false))

        sync.mirror("R", LiveUpdate(items = soloPan, confirmed = false))
        assertEquals(2, items().size)
        assertEquals("lactal", item("Pan").note)
        assertEquals(pan.position, item("Pan").position)

        sync.mirror("R", LiveUpdate(items = soloPan, confirmed = true))
        assertEquals(listOf("Pan"), items().map { it.name })
        assertTrue("lo que llega no se reenvía", live.sent.isEmpty())
    }

    @Test fun recuperarUnRespaldoNoTocaLasCompartidas() = runBlocking {
        val saved = repository.snapshot()
        sync.share(listId)
        repository.restore(saved, replace = true)
        assertEquals(emptyList<String>(), live.sent)
        assertEquals(listOf("R", null), db.shoppingDao().allLists().map { it.remoteId })
    }

    @Test fun deshacerNoFallaSiLaListaYaNoEsta() = runBlocking {
        val pan = item("Pan")
        repository.deleteItem(pan.id)
        db.shoppingDao().deleteList(listId)
        repository.undoDelete(pan)
        assertEquals(0, db.shoppingDao().listCount())
    }

    @Test fun laInvitacionSeLeeDentroDelMensaje() {
        repeat(200) {
            val invitation = Invitation(newInviteCode(), ListKey.create())
            assertEquals(invitation, Invitation.parse(invitation.message("Súper-lista")))
            assertEquals(invitation, Invitation.parse(" ${invitation.token}\n"))
            assertNull("cortada", Invitation.parse(invitation.token.dropLast(1)))
            assertNull("sin clave", Invitation.parse(invitation.code))
        }
    }
}
