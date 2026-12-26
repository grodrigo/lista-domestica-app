package ar.com.listadomestica

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import ar.com.listadomestica.data.PurchaseEntity
import ar.com.listadomestica.data.ShoppingDatabase
import ar.com.listadomestica.data.ShoppingItemEntity
import ar.com.listadomestica.data.ShoppingListEntity
import ar.com.listadomestica.live.Invitation
import com.google.firebase.FirebaseApp
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** No es una prueba: saca las imágenes del README. Solo corre desde capturas.yml. */
@OptIn(ExperimentalTestApi::class)
class Capturas {
    @get:Rule val app = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun sacar() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("capturas") == "si")
        useLocalFirebase(FirebaseApp.getInstance())
        prepararListas()
        ActivityScenario.launch(MainActivity::class.java).use {
            app.waitUntilAtLeastOneExists(hasText("Leche"), 20_000)
            guardar("lista")
            app.onNodeWithText("Huevos").performTouchInput {
                down(centerRight)
                repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(-width * 0.05f, 0f)) }
            }
            guardar("deslizar")
            app.onNodeWithText("Huevos").performTouchInput { cancel() }

            lateinit var activity: MainActivity
            it.onActivity { opened -> activity = opened }
            instrumentation.runOnMainSync {
                val wallpaper = android.view.View(activity).apply { setBackgroundColor(0xFF6E9480.toInt()); tag = "fondo" }
                activity.addContentView(wallpaper, android.view.ViewGroup.LayoutParams(-1, -1))
            }
            HomeScreen(activity).use { home ->
                app.waitUntil(20_000) { home.names().size > 4 }
                home.tap("Leche")
                app.waitUntil(10_000) { home.title() == "Supermercado · 5" }
                guardar("widget")
            }
            instrumentation.runOnMainSync {
                activity.window.decorView.findViewWithTag<android.view.View>("fondo").let { v -> (v.parent as android.view.ViewGroup).removeView(v) }
            }

            app.onNodeWithContentDescription("Más opciones").performClick()
            app.onNodeWithText("Compartir en vivo").performClick()
            app.onNodeWithText("Compartir").performClick()
            app.waitUntilAtLeastOneExists(hasText("Enviar"), 40_000)
            it.onActivity(::elegirPalabras)
            guardar("invitacion")
        }
    }

    /** Las palabras son al azar; para la imagen se muestran siempre las mismas. */
    private fun elegirPalabras(activity: MainActivity) {
        val vm = ViewModelProvider(activity)[ShoppingViewModel::class.java]
        val field = ShoppingViewModel::class.java.getDeclaredField("inviteState").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (field.get(vm) as MutableStateFlow<Invite?>).value = Invite("Supermercado", Invitation("luna-naranja-tortuga"))
    }

    private fun prepararListas() = runBlocking {
        val dao = ShoppingDatabase.get(ApplicationProvider.getApplicationContext()).shoppingDao()
        val id = dao.insertList(ShoppingListEntity(name = "Supermercado", createdAt = 1))
        listOf("Leche" to "x2", "Pan integral" to "", "Huevos" to "docena", "Tomates" to "1 kg", "Café" to "", "Yerba" to "")
            .forEachIndexed { i, (name, note) -> dao.insertItem(ShoppingItemEntity(listId = id, name = name, note = note, position = i)) }
        listOf("Aceite de oliva", "Arroz", "Azúcar", "Fideos", "Jabón")
            .forEachIndexed { i, name ->
                val item = dao.insertItem(ShoppingItemEntity(listId = id, name = name, needed = false))
                val days = listOf(40, 12, 23, 1, 65)[i]
                dao.insertPurchase(PurchaseEntity(itemId = item, at = System.currentTimeMillis() - days * 86_400_000L))
            }
        dao.insertList(ShoppingListEntity(name = "Ferretería", createdAt = 2))
        dao.insertList(ShoppingListEntity(name = "Viaje", createdAt = 3))
        Unit
    }

    private fun guardar(name: String) {
        app.waitForIdle()
        Thread.sleep(1500)
        File(instrumentation.targetContext.filesDir, "$name.png").outputStream().use {
            instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
