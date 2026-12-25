package ar.com.listadomestica

import ar.com.listadomestica.live.ListKey
import org.junit.Assert.*
import org.junit.Test

class ListKeyTest {
    private val key = ListKey.create()

    @Test fun loCifradoVuelveIgual() {
        for (text in listOf("", "Pan", "Ñoquis «caseros» 🍝", "x".repeat(27), "x".repeat(28), "x".repeat(29), "é".repeat(200))) {
            assertEquals(text, key.open("L/a/name", key.seal("L/a/name", text)))
        }
    }

    @Test fun sinLaClaveOFueraDeLugarNoSeAbre() {
        val sealed = key.seal("L/a/name", "Pan")
        assertNull(ListKey.create().open("L/a/name", sealed))
        assertNull(key.open("L/b/name", sealed))
        assertNull(key.open("L/a/note", sealed))
    }

    @Test fun cualquierAlteracionSeDetecta() {
        val sealed = key.seal("c", "Pan")
        for (i in sealed.indices) {
            assertNull(key.open("c", sealed.copyOf().also { it[i] = (it[i].toInt() xor 1).toByte() }))
        }
        assertNull(key.open("c", sealed.copyOf(sealed.size - 1)))
        assertNull(key.open("c", ByteArray(0)))
    }

    @Test fun loCifradoNoDelataSiSeRepiteNiCuantoMide() {
        assertFalse(key.seal("c", "Pan").contentEquals(key.seal("c", "Pan")))
        assertEquals(60, key.seal("c", "true").size)
        assertEquals(60, key.seal("c", "Aceite de oliva").size)
        assertTrue("200 así entran en las reglas", key.seal("c", cleanName("\uFFFF".repeat(300))).size * 4 / 3 + 4 <= 560)
    }

    @Test fun elIdentificadorDependeDeLaClave() {
        assertEquals(key.itemId("pan"), ListKey(key.hex).itemId("pan"))
        assertNotEquals(key.itemId("pan"), key.itemId("cafe"))
        assertNotEquals(key.itemId("pan"), ListKey.create().itemId("pan"))
    }

    @Test fun laClaveNoSeImprime() = assertFalse(key.toString().contains(key.hex))
}
