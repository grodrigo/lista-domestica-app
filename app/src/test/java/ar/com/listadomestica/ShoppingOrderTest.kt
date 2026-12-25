package ar.com.listadomestica

import ar.com.listadomestica.data.ShoppingItemEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingOrderTest {
    private fun trip(order: List<Long>, vararg bought: Long) =
        bought.toList().zipWithNext().fold(order) { learned, (a, b) -> learnOrder(learned, a, b) }

    @Test fun unRecorridoAlcanzaParaAprenderElOrden() {
        assertEquals(listOf(3L, 1L, 2L), trip(emptyList(), 3, 1, 2))
        assertEquals(listOf(4L, 1L, 2L, 3L), trip(listOf(1, 2, 3, 4), 4, 1, 2, 3))
    }

    @Test fun loQueNoSeComproConservaSuLugar() {
        assertEquals(listOf(1L, 2L, 3L, 4L), trip(listOf(1, 2, 3, 4), 1, 3))
        assertEquals(listOf(2L, 3L, 1L, 4L), trip(listOf(1, 2, 3, 4), 3, 1))
    }

    @Test fun unArticuloNuevoEntraDetrasDelAnterior() {
        assertEquals(listOf(1L, 2L, 9L, 3L), trip(listOf(1, 2, 3), 2, 9))
        assertEquals(listOf(1L, 9L, 2L, 3L), trip(listOf(1, 2, 3), 9, 2))
    }

    @Test fun cualquierRecorridoQuedaEnSuOrden() {
        val random = java.util.Random(1)
        repeat(500) {
            val order = (1L..12L).shuffled(random).take(random.nextInt(13))
            val bought = (1L..12L).shuffled(random).take(2 + random.nextInt(11))
            val learned = trip(order, *bought.toLongArray())
            assertEquals(bought, learned.filter { it in bought })
            assertEquals(order.filterNot { it in bought }, learned.filterNot { it in bought })
            assertEquals(learned.distinct(), learned)
        }
    }

    @Test fun loNoAprendidoVaAlFinalYAlfabetico() {
        val items = listOf("Aceite" to null, "Café" to 1, "Huevos" to null, "Pan" to 0)
            .map { (name, position) -> ShoppingItemEntity(listId = 1, name = name, position = position) }
        assertEquals(listOf("Pan", "Café", "Aceite", "Huevos"), inShoppingOrder(items).map { it.name })
    }
}
