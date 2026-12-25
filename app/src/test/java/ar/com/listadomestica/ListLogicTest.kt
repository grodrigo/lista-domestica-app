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
}
