package app.delta.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.delta.DeltaApplication
import app.delta.MainActivity
import app.delta.R
import app.delta.data.Dates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Widget da tela inicial: contagem regressiva da próxima viagem, ou o roteiro de hoje durante a viagem. */
class NextTripWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                render(context, manager, ids)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NextTripWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val graph = (context.applicationContext as DeltaApplication).graph
            val today = Dates.today()
            val trips = graph.vault.trips.tripsNow()
            val current = trips.firstOrNull {
                val a = Dates.parse(it.startDate)
                val b = Dates.parse(it.endDate)
                a != null && b != null && !today.isBefore(a) && !today.isAfter(b)
            }
            val next = trips.filter { (Dates.parse(it.startDate)?.isAfter(today)) == true }.minByOrNull { it.startDate }
            val (title, line1, line2) = when {
                current != null -> {
                    val dayIndex = Dates.days(current.startDate, current.endDate).indexOf(today)
                    val entries = graph.vault.trips.entriesNow(current.id).filter { it.day == dayIndex }
                    val names = entries.mapNotNull { graph.vault.vault.itemNow(it.itemId)?.name }
                    Triple(current.name, "Hoje, dia ${dayIndex + 1}", names.take(4).joinToString(" · ").ifBlank { "Nada no roteiro de hoje" })
                }
                next != null -> {
                    val d = Dates.daysUntil(next.startDate) ?: 0
                    Triple(next.name, if (d == 1L) "falta 1 dia" else "faltam $d dias", Dates.range(next.startDate, next.endDate))
                }
                else -> Triple("Delta", "Nenhuma viagem marcada", "Toque para abrir o cofre")
            }
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_next_trip).apply {
                    setTextViewText(R.id.widget_title, title)
                    setTextViewText(R.id.widget_line1, line1)
                    setTextViewText(R.id.widget_line2, line2)
                    setOnClickPendingIntent(R.id.widget_root, open)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
