package ar.com.listadomestica

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.widget.RemoteViewsCompat
import ar.com.listadomestica.data.ShoppingItemEntity
import ar.com.listadomestica.live.SyncJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Lo que falta comprar, en la pantalla de inicio. Muestra la última lista que se abrió en la app.
 *
 * Lo recién tildado queda unos segundos tildado en su lugar: así se puede corregir, y las filas no
 * se mueven debajo del dedo.
 */
class ShoppingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work(context) {
        draw(context)
        SyncJob.schedule(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TOGGLE) return super.onReceive(context, intent)
        val id = intent.getLongExtra(ITEM, 0)
        val needed = intent.getBooleanExtra(NEEDED, false)
        work(context) {
            val shopping = Shopping.get(context)
            drawing.withLock { if (touched.isEmpty()) order = shown(shopping.currentItems.first()).map { it.id }; touched += id }
            shopping.setNeeded(id, needed)
            draw(context)
            SyncJob.schedule(context)
            clearing?.cancel()
            clearing = shopping.scope.launch {
                delay(8_000)
                drawing.withLock { touched.clear() }
                draw(context)
            }
        }
    }

    /** Android puede cerrar la app apenas termina onReceive; esto le avisa que todavía hay trabajo. */
    private fun work(context: Context, block: suspend () -> Unit) {
        val pending = goAsync()
        Shopping.get(context).scope.launch { try { block() } finally { pending.finish() } }
    }

    companion object {
        private const val TOGGLE = "ar.com.listadomestica.TILDAR"
        private const val ITEM = "item"
        private const val NEEDED = "needed"
        /** Un widget tiene un tamaño máximo; más de esto no se recorre en una pantalla de inicio. */
        private const val MAX_ROWS = 100

        private val drawing = Mutex()
        private val touched = mutableSetOf<Long>()
        private var order = emptyList<Long>()
        @Volatile private var clearing: Job? = null

        private fun shown(items: List<ShoppingItemEntity>): List<ShoppingItemEntity> {
            val visible = inShoppingOrder(items.filter { it.needed || it.id in touched })
            if (touched.isEmpty()) return visible
            return visible.sortedBy { order.indexOf(it.id).let { place -> if (place < 0) order.size else place } }
        }

        suspend fun draw(context: Context) = drawing.withLock {
            val manager = AppWidgetManager.getInstance(context) ?: return@withLock
            val ids = manager.getAppWidgetIds(ComponentName(context, ShoppingWidget::class.java))
            if (ids.isEmpty()) return@withLock
            val shopping = Shopping.get(context)
            val list = shopping.currentList.first()
            val items = shopping.currentItems.first()
            val rows = RemoteViewsCompat.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
            shown(items).take(MAX_ROWS).forEach { rows.addItem(it.id, row(context, it)) }
            val content = rows.build()
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget)
                views.setTextViewText(R.id.widget_title, "${list?.name ?: "Lista Doméstica"} · ${items.count { it.needed }}")
                views.setOnClickPendingIntent(R.id.widget_title, open(context, add = false))
                views.setOnClickPendingIntent(R.id.widget_add, open(context, add = true))
                views.setEmptyView(R.id.widget_items, R.id.widget_empty)
                views.setPendingIntentTemplate(
                    R.id.widget_items,
                    // Tiene que ser modificable: cada fila le agrega su artículo.
                    PendingIntent.getBroadcast(
                        context, 0, Intent(context, ShoppingWidget::class.java).setAction(TOGGLE), MUTABLE
                    )
                )
                RemoteViewsCompat.setRemoteAdapter(context, views, id, R.id.widget_items, content)
                manager.updateAppWidget(id, views)
            }
        }

        private fun row(context: Context, item: ShoppingItemEntity) =
            RemoteViews(context.packageName, R.layout.widget_item).apply {
                setTextViewText(R.id.widget_item_name, item.name)
                setTextViewText(R.id.widget_item_note, item.note)
                setViewVisibility(R.id.widget_item_note, if (item.note.isEmpty()) View.GONE else View.VISIBLE)
                setImageViewResource(
                    R.id.widget_item_check, if (item.needed) R.drawable.widget_unchecked else R.drawable.widget_checked
                )
                setContentDescription(R.id.widget_item_check, if (item.needed) "Falta" else "Ya tenemos")
                setOnClickFillInIntent(
                    R.id.widget_item, Intent().putExtra(ITEM, item.id).putExtra(NEEDED, !item.needed)
                )
            }

        private fun open(context: Context, add: Boolean) = PendingIntent.getActivity(
            context, if (add) 1 else 0,
            Intent(context, MainActivity::class.java)
                .setAction(if (add) MainActivity.ADD else Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private val MUTABLE = PendingIntent.FLAG_UPDATE_CURRENT or
            if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
    }
}
