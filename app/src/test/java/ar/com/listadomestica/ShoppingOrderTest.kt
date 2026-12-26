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

    private val minute = 60_000L

    @Test fun ensenanDosTildesCercanosDeLaMismaLista() {
        val trip = Trip().bought(1, 10, now = 0)
        assertEquals(null, Trip().previous(1, 0))
        assertEquals(10L, trip.previous(1, 19 * minute))
        assertEquals(null, trip.previous(1, 21 * minute))
        assertEquals(null, trip.previous(2, minute))
        assertEquals(null, trip.returned(10).previous(1, minute))
        assertEquals(10L, trip.returned(11).previous(1, minute))
    }

    @Test fun repasarLaCasaNoEnsenaPeroLaCompraSiguienteSi() {
        var trip = Trip().bought(1, 9, 0).planning(minute)
        for (i in 2L..10L) { // un tilde por minuto, en casa
            assertEquals(null, trip.previous(1, i * minute))
            trip = trip.bought(1, i, i * minute)
        }
        val store = 16 * minute // seis minutos después, en el súper
        assertEquals(null, trip.previous(1, store))
        trip = trip.bought(1, 20, store)
        assertEquals(20L, trip.previous(1, store + minute))
    }

    @Test fun loNoAprendidoVaAlFinalYAlfabetico() {
        val items = listOf("Aceite" to null, "Café" to 1, "Huevos" to null, "Pan" to 0)
            .map { (name, position) -> ShoppingItemEntity(listId = 1, name = name, position = position) }
        assertEquals(listOf("Pan", "Café", "Aceite", "Huevos"), inShoppingOrder(items).map { it.name })
    }
}
