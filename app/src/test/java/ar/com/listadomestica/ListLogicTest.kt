package ar.com.listadomestica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ListLogicTest {
    @Test fun mismoArticuloAunqueCambienAcentosMayusculasOEspacios() {
        assertEquals(nameKey("Azúcar"), nameKey("  AZUCAR "))
        assertEquals(nameKey("Aceite de oliva"), nameKey("aceite  de   oliva"))
        assertNotEquals(nameKey("Aceite"), nameKey("Aceite de oliva"))
    }

    @Test fun textoParaCompartir() {
        assertEquals(
            "*Supermercado*\n• Huevos (x12)\n• Café",
            shareText("Supermercado", listOf("Huevos" to "x12", "Café" to ""))
        )
    }

    @Test fun loCompartidoSePuedePegar() {
        val items = listOf("Huevos" to "x12", "Café" to "", "Leche (descremada)" to "x2 (grande)")
        assertEquals(items, parseItems(shareText("Supermercado", items)))
    }

    @Test fun textoEscritoAMano() {
        assertEquals(
            listOf("huevos" to "", "2 leches" to "", "Pan" to "", "yerba" to ""),
            parseItems("- huevos\n\n2 leches\n1. Pan\n☐ yerba\n- HUEVOS")
        )
        assertEquals(listOf("huevos" to "", "1,5 l de leche" to ""), parseItems("huevos, 1,5 l de leche"))
        assertEquals(emptyList<Pair<String, String>>(), parseItems(" \n-\n"))
    }

    @Test fun haceCuantoSeCompro() {
        val zone = java.time.ZoneId.of("America/Argentina/Buenos_Aires")
        fun time(text: String) = java.time.LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
        val now = time("2027-01-30T09:00")
        fun ago(text: String) = timeAgo(time(text), now, zone)
        assertEquals("hoy", ago("2027-01-30T08:00"))
        assertEquals("ayer", ago("2027-01-29T23:00"))
        assertEquals("hace 13 días", ago("2027-01-17T09:00"))
        assertEquals("hace 2 semanas", ago("2027-01-16T09:00"))
        assertEquals("hace 2 meses", ago("2026-12-01T09:00"))
        assertEquals("hace más de un año", ago("2025-12-01T09:00"))
        assertEquals("un reloj adelantado no confunde", "hoy", ago("2027-02-01T09:00"))
    }
}
