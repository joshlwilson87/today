package com.today.reminders
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.util.TypedValue
import android.view.View
import java.time.LocalDate

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        refresh(context)
    }
    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return
            val store = Store(context)
            val day = LocalDate.now()
            val cache = SharedBoardCache(context)
            val dashboard = cache.isDashboard()
            val snapshot = if (dashboard) cache.read() else null
            val board = if (dashboard) snapshot?.let { runCatching { store.decodeSharedBoard(it.payload) }.getOrNull() }
                else store.load() to store.calendars()
            val reminders = board?.let { (items, calendars) -> items.filter { it.visible(day, calendars) }.map { "• " + it.title } }.orEmpty()
            val lines = if (board == null) listOf("Waiting for shared reminders…") else reminders.ifEmpty { listOf("Nothing to remember today.") }
            val verse = if (!dashboard || board != null) store.verse(day, reminders.isEmpty()) else null
            val footer = when {
                dashboard && snapshot == null -> cache.status() ?: "Not yet synchronised"
                dashboard && !isSharedNetworkAvailable(context) -> "Stale · Offline"
                dashboard && cache.status() != null -> "Stale · " + cache.status()
                dashboard && snapshot != null && System.currentTimeMillis() - snapshot.receivedAt > 3_600_000L -> "Last synced " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(snapshot.receivedAt))
                else -> verse ?: "One day at a time."
            }
            val open = PendingIntent.getActivity(context, 810, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            for (id in ids) {
                val options = manager.getAppWidgetOptions(id)
                val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180)
                val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                val spaciousVerse = width >= 360 && height >= 220 && board != null && reminders.isEmpty() && verse != null && footer == verse
                val views = RemoteViews(context.packageName, if (spaciousVerse) R.layout.today_widget_scripture else R.layout.today_widget)
                WidgetAppearance.apply(context, views)
                if (width >= 360 && height >= 220) {
                    views.setTextViewTextSize(R.id.widget_heading, TypedValue.COMPLEX_UNIT_SP, 38f)
                    views.setTextViewTextSize(R.id.widget_body, TypedValue.COMPLEX_UNIT_SP, 23f)
                    if (!spaciousVerse) views.setTextViewTextSize(R.id.widget_footer, TypedValue.COMPLEX_UNIT_SP, 17f)
                }
                val maxLines = ((height - 105) / if (width >= 360 && height >= 220) 32 else 25).coerceAtLeast(1)
                val display = if (lines.size > maxLines) lines.take(maxLines - 1) +
                    "Open Today for ${lines.size - maxLines + 1} more" else lines
                views.setInt(R.id.widget_body, "setMaxLines", maxLines)
                views.setTextViewText(R.id.widget_body, display.joinToString("\n"))
                if (spaciousVerse) {
                    views.setViewVisibility(R.id.widget_body, View.GONE)
                } else if (board != null && reminders.isEmpty() && verse != null && footer == verse && height < 220) {
                    views.setViewVisibility(R.id.widget_body, View.GONE)
                    views.setTextViewTextSize(R.id.widget_footer, TypedValue.COMPLEX_UNIT_SP, 13f)
                    val gap = (6 * context.resources.displayMetrics.density).toInt()
                    views.setViewPadding(R.id.widget_footer, 0, gap, 0, 0)
                }
                views.setTextViewText(R.id.widget_footer, footer)
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
