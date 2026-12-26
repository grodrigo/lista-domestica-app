package ar.com.listadomestica

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ar.com.listadomestica.data.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ShoppingRepositoryTest {
    private lateinit var db: ShoppingDatabase
    private lateinit var repository: ShoppingRepository

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ShoppingDatabase::class.java).build()
        repository = ShoppingRepository(db, FakeLive())
    }

    @After fun close() = db.close()

    private suspend fun items(list: String) =
        repository.snapshot().lists.single { it.name == list }.items.sortedBy { it.name }

    @Test fun anotarNoDuplicaYConservaLaNota() = runBlocking {
        val id = db.shoppingDao().insertList(ShoppingListEntity(name = "Súper"))
        db.shoppingDao().insertItem(ShoppingItemEntity(listId = id, name = "Azúcar", note = "x1", needed = false))
        repository.addNeeded(id, listOf("AZUCAR" to "", "Pan" to "integral"))
        assertEquals(listOf(BackupItem("Azúcar", "x1", true), BackupItem("Pan", "integral", true)), items("Súper"))
    }

    @Test fun elRespaldoVuelveIgual() = runBlocking {
        val original = Backup(listOf(
            BackupList("Súper", listOf(BackupItem("Café", "x2 \"molido\"", true), BackupItem("Ñoquis", "", false))),
            BackupList("Viaje", emptyList())
        ))
        repository.restore(original, replace = false)
        val read = parseBackup(repository.snapshot().toJson())!!
        assertEquals(original, read)
        db.shoppingDao().insertList(ShoppingListEntity(name = "Sobra"))
        repository.restore(read, replace = true)
        assertEquals(original, repository.snapshot())
    }

    @Test fun sumarNoBorraNada() = runBlocking {
        val id = db.shoppingDao().insertList(ShoppingListEntity(name = "Súper"))
        repository.addNeeded(id, listOf("Pan" to "", "Café" to ""))
        repository.restore(Backup(listOf(BackupList("super", listOf(BackupItem("cafe", "", false))))), replace = false)
        assertEquals(listOf(BackupItem("Café", "", false), BackupItem("Pan", "", true)), items("Súper"))
    }

    @Test fun rechazaArchivosAjenos() {
        assertNull(parseBackup("hola"))
        assertNull(parseBackup("{}"))
        assertNull(parseBackup("""{"app":"lista-domestica","format":2,"lists":[]}"""))
        assertNull(parseBackup("""{"app":"lista-domestica","format":1,"lists":[]}"""))
    }

    @Test fun elOrdenSeAprendeSeDeshaceYSeRespalda() = runBlocking {
        val dao = db.shoppingDao()
        val id = dao.insertList(ShoppingListEntity(name = "Súper"))
        repository.addNeeded(id, listOf("Aceite" to "", "Café" to "", "Pan" to ""))
        val (aceite, cafe, pan) = dao.itemsOf(id).sortedBy { it.name }.map { it.id }
        suspend fun order() = dao.itemsOf(id).filter { it.position != null }.sortedBy { it.position }.map { it.name }

        repository.learn(id, pan, cafe)
        assertEquals(listOf("Pan", "Café"), order())
        val before = repository.learn(id, cafe, aceite)
        assertEquals(listOf("Pan", "Café", "Aceite"), order())
        repository.restoreOrder(before)
        assertEquals(listOf("Pan", "Café"), order())

        val saved = parseBackup(repository.snapshot().toJson())!!
        dao.forgetOrder(id)
        assertEquals(emptyList<String>(), order())
        repository.restore(saved, replace = false)
        assertEquals(listOf("Pan", "Café"), order())

        // Con un orden propio, sumar un respaldo no lo pisa.
        repository.learn(id, cafe, pan)
        repository.restore(saved, replace = false)
        assertEquals(listOf("Café", "Pan"), order())
    }

    @Test fun lasComprasSeAnotanSeCorrigenYSeRespaldan() = runBlocking {
        val dao = db.shoppingDao()
        val id = dao.insertList(ShoppingListEntity(name = "Súper"))
        repository.addNeeded(id, listOf("Pan" to ""))
        val pan = dao.itemsOf(id).single()
        repository.restorePurchases(pan.id, listOf(1_000L))

        repository.setNeeded(pan.id, false, bought = false)
        assertEquals("ya estaba en casa", listOf(1_000L), dao.purchasesOf(pan.id))
        repository.setNeeded(pan.id, true)
        repository.setNeeded(pan.id, false)
        assertEquals(2, dao.purchasesOf(pan.id).size)
        repository.setNeeded(pan.id, true)
        assertEquals("destildar enseguida es un error, y no toca lo viejo", listOf(1_000L), dao.purchasesOf(pan.id))

        repository.deleteItem(pan.id)
        repository.undoDelete(pan)
        dao.deleteOrphanPurchases()
        assertEquals(listOf(1_000L), dao.purchasesOf(pan.id))

        val saved = parseBackup(repository.snapshot().toJson())!!
        repository.restore(saved, replace = false)
        assertEquals("sumar no repite", listOf(1_000L), dao.purchasesOf(pan.id))
        repository.restore(saved, replace = true)
        assertEquals(listOf(1_000L), dao.purchasesOf(dao.itemsOf(dao.allLists().single().id).single().id))
    }

    @Test fun leeRespaldosDeLa03() {
        val old = """{"app":"lista-domestica","format":1,"lists":[{"name":"S","items":[{"name":"Pan","note":"","needed":true}]}]}"""
        assertEquals(Backup(listOf(BackupList("S", listOf(BackupItem("Pan", "", true))))), parseBackup(old))
    }
}
