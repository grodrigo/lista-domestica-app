package ar.com.listadomestica

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry

/** Hace de pantalla de inicio: muestra el widget de verdad, encima de [activity]. */
class HomeScreen(private val activity: Activity, widthDp: Int = 280, heightDp: Int = 340) : AutoCloseable {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val host = AppWidgetHost(activity, 7)
    private lateinit var view: ViewGroup

    init {
        val command = "appwidget grantbind --package ${activity.packageName} --user 0"
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
        onScreen {
            val manager = AppWidgetManager.getInstance(activity)
            val id = host.allocateAppWidgetId()
            check(manager.bindAppWidgetIdIfAllowed(id, ComponentName(activity, ShoppingWidget::class.java)))
            host.startListening()
            view = host.createView(activity, id, manager.getAppWidgetInfo(id))
            val scale = activity.resources.displayMetrics.density
            activity.addContentView(view, FrameLayout.LayoutParams((widthDp * scale).toInt(), (heightDp * scale).toInt(), android.view.Gravity.CENTER))
        }
    }

    private fun onScreen(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun views(view: View): List<View> =
        listOf(view) + if (view is ViewGroup) (0 until view.childCount).flatMap { views(view.getChildAt(it)) } else emptyList()

    fun title(): String? {
        var text: String? = null
        onScreen { text = view.findViewById<TextView>(R.id.widget_title)?.text?.toString() }
        return text
    }

    fun names(): List<String> {
        var names = emptyList<String>()
        onScreen { names = views(view).filter { it.id == R.id.widget_item_name }.map { (it as TextView).text.toString() } }
        return names
    }

    fun tap(name: String) = onScreen {
        val list = view.findViewById<ListView>(R.id.widget_items)
        val row = (0 until list.childCount).first { i ->
            views(list.getChildAt(i)).any { it is TextView && it.text.toString() == name }
        }
        // Como un dedo: el toque lo recibe la fila o la lista, según la versión de Android.
        val target = views(list.getChildAt(row)).first { it.id == R.id.widget_item }
        if (!target.performClick()) list.performItemClick(list.getChildAt(row), list.firstVisiblePosition + row, 0)
    }

    override fun close() = onScreen {
        (view.parent as ViewGroup).removeView(view)
        host.deleteHost()
    }
}
