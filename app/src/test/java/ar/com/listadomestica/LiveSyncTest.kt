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
    override suspend fun invite(list: LiveRef) = Invitation("pesca-lapiz-abeja")
    override suspend fun join(invitation: Invitation) = LiveList(LiveRef("R", ListKey.create()), "Súper", emptyMap())
    override suspend fun leave(list: LiveRef) = Unit
    override fun observe(list: LiveRef): Flow<LiveUpdate> = emptyFlow()
    override fun rename(list: LiveRef, name: String) { sent += "nombre $name" }
    override fun edit(list: LiveRef, edits: Map<String, LiveEdit?>) {
        sent += edits.values.joinToString { it?.run { "$name/$note/$needed" + if (skipped) "/esta vez no" else "" } ?: "baja" }
    }
    override suspend fun flush() = Unit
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
listOf("null/null/false", "null/x2/null", "Yerba//true, null/null/true", "baja", "Pan//true"),
            live.sent
        )
        assertEquals(pan.remoteId, item("Pan").remoteId)
    }

    @Test fun unaCopiaParcialNoBorraYElOrdenPropioSeConserva() = runBlocking {
        sync.share(listId)
        repository.learn(listId, item("Pan").id, item("Café").id)
        val pan = item("Pan")
        val soloPan = mapOf(pan.remoteId!! to LiveItem("Pan", "lactal", false))

        sync.mirror("R", LiveUpdate("Súper", soloPan, confirmed = false))
        assertEquals(2, items().size)
        assertEquals("lactal", item("Pan").note)
        assertEquals(pan.position, item("Pan").position)

        sync.mirror("R", LiveUpdate("Súper", soloPan, confirmed = true))
        assertEquals(listOf("Pan"), items().map { it.name })
        assertTrue("lo que llega no se reenvía", live.sent.isEmpty())
    }

    @Test fun loQueCompraOtroTambienSeAnota() = runBlocking {
        sync.share(listId)
        val pan = item("Pan")
        suspend fun llega(needed: Boolean) =
            sync.mirror("R", LiveUpdate("Súper", mapOf(pan.remoteId!! to LiveItem("Pan", "", needed)), confirmed = false))
        llega(false)
        llega(false)
        assertEquals(1, db.shoppingDao().purchasesOf(pan.id).size)
        llega(true)
        assertEquals("era un error", 0, db.shoppingDao().purchasesOf(pan.id).size)
    }

    @Test fun estaVezNoNoEsCompraParaNadie() = runBlocking {
        sync.share(listId)
        val pan = item("Pan")
        repository.setNeeded(pan.id, false, bought = false)
        assertEquals(listOf("null/null/false/esta vez no"), live.sent)
        assertEquals(0, db.shoppingDao().purchasesOf(pan.id).size)

        repository.setNeeded(pan.id, true)
        val skipped = mapOf(pan.remoteId!! to LiveItem("Pan", "", needed = false, skipped = true))
        sync.mirror("R", LiveUpdate("Súper", skipped, confirmed = false))
        assertFalse(item("Pan").needed)
        assertEquals(0, db.shoppingDao().purchasesOf(pan.id).size)
    }

    @Test fun enVivoEntranHasta200Articulos() = runBlocking {
        sync.share(listId)
        val many = (1..198).map { "Artículo $it" to "" }
        assertTrue(repository.addNeeded(listId, many))
        assertEquals("se envían juntos", 1, live.sent.size)
        assertFalse(repository.addNeeded(listId, listOf("Otro" to "")))
        assertTrue("repetir uno no agrega", repository.addNeeded(listId, listOf("pan" to "")))
        assertEquals(200, items().size)

        val own = db.shoppingDao().insertList(ShoppingListEntity(name = "Propia"))
        assertTrue(repository.addNeeded(own, many + listOf("A" to "", "B" to "", "C" to "")))
        try { sync.share(own); fail() } catch (e: LiveException) { assertEquals(LiveProblem.TOO_MANY_ITEMS, e.problem) }
    }

    @Test fun hasta10ListasEnVivo() = runBlocking {
        val dao = db.shoppingDao()
        repeat(10) { dao.insertList(ShoppingListEntity(name = "$it", remoteId = "r$it", liveKey = ListKey.create().hex)) }
        val invitation = Invitation.create()
        for (attempt in listOf<suspend () -> Unit>({ sync.share(listId) }, { sync.join(invitation) })) {
            try { attempt(); fail() } catch (e: LiveException) { assertEquals(LiveProblem.TOO_MANY_LISTS, e.problem) }
        }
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

    @Test fun laInvitacionSePuedeEscribirDeVariasManeras() {
        repeat(500) {
            val invitation = Invitation.create()
            assertEquals(invitation, Invitation.parse(invitation.message("Mi-lista-verde del súper".repeat(5))))
            assertEquals(invitation, Invitation.parse(" ${invitation.words.uppercase()}\n"))
            assertEquals(invitation, Invitation.parse(invitation.words.replace("-", " ")))
            assertEquals(invitation, Invitation.parse(invitation.words.replace("-", ", ")))
        }
        assertEquals("abeja-lapiz-abaco", Invitation.parse("Abeja lápiz ÁBACO")!!.words)
        assertEquals("mensaje de la 0.8", "abeja-lapiz-abaco",
            Invitation.parse("Te invito a mi lista «casa»\n\n*abeja-lapiz-abaco*\n\nSirven por 24 horas.")!!.words)
        assertEquals("un nombre de tres palabras no confunde", "abeja-lapiz-abaco",
            Invitation.parse(Invitation("abeja-lapiz-abaco").message("casa playa verano"))!!.words)
        assertFalse(Invitation("abeja-lapiz-abaco").message("Súper").contains("abeja-lapiz"))
        assertEquals("elige la que sirve, no la del nombre", "abeja-lapiz-abaco",
            Invitation.parse(Invitation("abeja-lapiz-abaco").message("casa-de-pepe"))!!.words)
        for (wrong in listOf("", "abeja lapiz", "abeja lapiz abaco abeja", "abeja lapis abaco", "1234")) {
            assertNull(wrong, Invitation.parse(wrong))
        }
    }

    @Test fun deLasPalabrasSaleSiempreLoMismo() {
        val one = Invitation("abeja-lapiz-abaco"); val same = Invitation("abeja-lapiz-abaco")
        val other = Invitation("abeja-abaco-lapiz")
        assertEquals(one.id, same.id)
        assertEquals(one.key, same.key)
        assertEquals(32, one.id.length)
        assertNotEquals(one.id, other.id)
        assertNotEquals(one.key, other.key)
        assertFalse(one.key.hex.contains(one.id))
    }

    @Test fun elDiccionarioNoTieneSorpresas() {
        assertEquals(WORDS.size, WORDS.toSet().size)
        assertTrue(WORDS.size > 1000)
        assertTrue(WORDS.all { it.matches(Regex("[a-z]{4,}")) && it == nameKey(it) })
    }
}
