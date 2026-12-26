package ar.com.listadomestica

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import ar.com.listadomestica.data.ShoppingDatabase
import ar.com.listadomestica.live.Invitation
import com.google.firebase.FirebaseApp
import java.util.Base64
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

/** Abre la app completa y la usa como lo haría una persona. */
@OptIn(ExperimentalTestApi::class)
class ScreenTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) = app.waitUntilAtLeastOneExists(hasText(text), 10_000)

    @Test fun usoCompleto() {
        waitFor("Falta comprar · 7")

        app.onNodeWithText("Huevos").performClick()
        waitFor("Ya tenemos · 1")
        waitFor("Huevos: comprado")
        waitFor("hoy")
        app.onNodeWithText("Deshacer").performClick()
        waitFor("Falta comprar · 7")

        // Deslizar lo saca de la lista, pero no es una compra.
        app.onNodeWithText("Café").performTouchInput { swipeLeft() }
        waitFor("Ya tenemos · 1")
        waitFor("Café: esta vez no")
        app.onNodeWithText("hoy").assertDoesNotExist()
        app.onNodeWithText("Deshacer").performClick()
        waitFor("Falta comprar · 7")
        app.onNodeWithContentDescription("Editar Café").performClick()
        app.onNodeWithText("Esta vez no").performClick()
        waitFor("Ya tenemos · 1")
        app.onNodeWithText("Café").performClick()
        waitFor("Falta comprar · 7")

        app.onNodeWithContentDescription("Más opciones").performClick()
        app.onNodeWithText("Pegar una lista").performClick()
        app.onNode(hasSetTextAction() and hasText("Lista")).performTextInput("*Súper*\n• Yerba (x2)\n• cafe")
        app.onNodeWithText("Anotar 2").performClick()
        waitFor("Falta comprar · 8")
        app.onNodeWithText("x2").assertExists()

        app.onNodeWithContentDescription("Editar Huevos").performClick()
        app.onNode(hasSetTextAction() and hasText("Huevos")).performTextReplacement("aceite")
        waitFor("Ya hay un artículo con ese nombre")
        app.onNodeWithText("Guardar").assertIsNotEnabled()
        app.onNodeWithText("Borrar artículo").performClick()
        waitFor("Falta comprar · 7")
        app.onNodeWithText("Deshacer").performClick()
        waitFor("Falta comprar · 8")

        // Comprar Jabón y después Azúcar enseña ese orden, aunque el alfabético sea el inverso.
        fun top(text: String) = app.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
        assertTrue(top("Azúcar") < top("Jabón tocador"))
        app.onNodeWithText("Jabón tocador").performClick()
        waitFor("Falta comprar · 7")
        app.onNodeWithText("Azúcar").performClick()
        waitFor("Falta comprar · 6")
        app.onNodeWithText("Azúcar").performClick()
        waitFor("Falta comprar · 7")
        app.onNodeWithText("Jabón tocador").performClick()
        waitFor("Falta comprar · 8")
        assertTrue(top("Jabón tocador") < top("Azúcar"))

        usarElWidget()
        compartirEnVivo()
    }

    /** Tildar en la pantalla de inicio vale igual que en la app, y al revés. */
    private fun usarElWidget() {
        HomeScreen(app.activity).use { home ->
            app.waitUntil(20_000) { home.title() == "Supermercado · 8" && "Azúcar" in home.names() }
            val before = home.names()
            home.tap("Azúcar")
            waitFor("Falta comprar · 7")
            app.waitUntil(10_000) { home.title() == "Supermercado · 7" }
            assertEquals("lo tildado queda un rato en su lugar", before, home.names())
            app.waitUntil(20_000) { "Azúcar" !in home.names() }
            app.onNodeWithText("Azúcar").performClick()
            app.waitUntil(10_000) { "Azúcar" in home.names() }
            waitFor("Falta comprar · 8")
        }
    }

    /** Otra persona se une con el código que muestra la pantalla, y los cambios van y vienen. */
    private fun compartirEnVivo() {
        app.onNodeWithContentDescription("Más opciones").performClick()
        app.onNodeWithText("Compartir en vivo").performClick()
        app.onNodeWithText("Compartir").performClick()
        app.waitUntilAtLeastOneExists(hasText("Enviar"), 40_000)
        val vm = ViewModelProvider(app.activity)[ShoppingViewModel::class.java]
        val message = vm.invite.value!!.let { it.invitation.message(it.listName) }
        app.onNodeWithText("Listo").performClick()
        waitFor("Solo vos por ahora")

        app.onNodeWithContentDescription("Más opciones").performClick()
        app.onNodeWithText("Versión", substring = true).assertExists()
        app.onNodeWithText("Unirme a una lista").performClick()
        app.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextInput(message)
        app.onNode(hasText("Unirme") and hasClickAction()).performClick()
        app.waitUntilAtLeastOneExists(hasText("Ya estás en esta lista"), 40_000)
        waitFor("Solo vos por ahora")

        OtherPhone("beto").use { beto ->
            val list = beto.join(message)
            assertEquals(8, beto.items(list).size)
            waitFor("Compartida entre 2")

            beto.toggle(list, "Huevos", needed = false)
            waitFor("Falta comprar · 7")
            app.onNodeWithText("Azúcar").performTouchInput { swipeRight() }
            beto.waitUntil(list) { items -> items.any { it.name == "Azúcar" && !it.needed } }
            assertEquals("para el otro tampoco es una compra", 0, beto.purchases(list, "Azúcar"))
            app.onNodeWithText("Yerba").performClick()
            beto.waitUntil(list) { items -> items.any { it.name == "Yerba" && !it.needed } }
            assertEquals(1, beto.purchases(list, "Yerba"))

            // Quien administra el servidor ve que hay artículos, pero no cuáles ni cómo están.
            val key = runBlocking { ShoppingDatabase.get(app.activity).shoppingDao().allLists() }.firstNotNullOf { it.liveKey }
            val words = Invitation.parse(message)!!.words
            val stored = readAsAdmin("lists") + readAsAdmin("invites")
            val sealed = Regex("\"([A-Za-z0-9+/=]{80,})\"").findAll(stored).map { it.groupValues[1] }.toList()
            assertEquals("nombre, artículos, palabras y clave", 1 + 8 * 3 + 2, sealed.size)
            val readable = stored + sealed.joinToString { String(Base64.getDecoder().decode(it), Charsets.ISO_8859_1) }
            for (secret in listOf("Huevos", "tocador", "Supermercado", "true", "false", key, words)) {
                assertFalse(secret, readable.contains(secret))
            }

            app.onNodeWithContentDescription("Más opciones").performClick()
            app.onNodeWithText("Dejar de compartir").performClick()
            app.onNodeWithText("Aceptar").performClick()
            app.waitUntilAtLeastOneExists(hasText("Sin compartir"), 40_000)
            waitFor("Falta comprar · 5") // la copia queda
            assertEquals(8, beto.items(list).size)
        }
    }

    companion object {
        @BeforeClass @JvmStatic fun simulado() = useLocalFirebase(FirebaseApp.getInstance())
    }
}
