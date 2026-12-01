package com.today.reminders
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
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
            val calendars = store.calendars()
            val reminders = store.load().filter { it.visible(day, calendars) }.map { "• " + it.title }
            val lines = reminders.ifEmpty { listOf("Nothing to remember today.") }
            val open = PendingIntent.getActivity(context, 810, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.today_widget)
                WidgetAppearance.apply(context, views)
                views.setTextViewText(R.id.widget_body, lines.joinToString("\n"))
                views.setTextViewText(R.id.widget_footer, store.verse(day, reminders.isEmpty()) ?: "One day at a time.")
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
