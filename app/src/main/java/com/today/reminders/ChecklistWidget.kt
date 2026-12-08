package com.today.reminders

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate

/** Local-only prototype. Never modifies Store or publishes a shared board. */
class ChecklistWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) = refresh(context)
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action !in setOf(COMPLETE, RESET, UNDO)) return
        if (SharedBoardCache(context).isDashboard() || !enabled(context)) return
        val day = LocalDate.now()
        if (intent.getStringExtra("day") != day.toString()) { refresh(context); return }
        val state = ChecklistState(context)
        when (intent.action) {
            COMPLETE -> {
                val id = intent.getStringExtra("id") ?: return
                val store = Store(context)
                if (store.load().any { it.id == id && it.visible(day, store.calendars()) }) state.toggle(day, id)
            }
            RESET -> state.reset(day)
            UNDO -> state.reset(day)
        }
        refresh(context, false)
    }
    companion object {
        fun enabled(context: Context) = context.getSharedPreferences("today_appearance", 0).getBoolean("interactive", true)
        private const val COMPLETE = "com.today.reminders.prototype.COMPLETE"
        private const val RESET = "com.today.reminders.prototype.RESET"
        private const val UNDO = "com.today.reminders.prototype.UNDO"
        private fun action(context: Context, day: LocalDate, action: String, id: String = ""): PendingIntent {
            val intent = Intent(context, TodayWidget::class.java).setAction(action)
                .setData(Uri.Builder().scheme("today-checklist").authority("local").appendPath(day.toString()).appendPath(action).appendPath(id).build())
                .putExtra("day", day.toString()).putExtra("id", id)
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        private var screenReceiver: android.content.BroadcastReceiver? = null
        private fun watchScreen(context: Context) {
            if (screenReceiver != null) return
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_SCREEN_OFF || intent.action == Intent.ACTION_USER_PRESENT) refresh(ctx)
                }
            }
            val filter = android.content.IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT) }
            val app = context.applicationContext
            if (android.os.Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else app.registerReceiver(receiver, filter)
            screenReceiver = receiver
        }
        fun refresh(context: Context, advance: Boolean = true) {
            if (!enabled(context) || SharedBoardCache(context).isDashboard()) return
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java)) + manager.getAppWidgetIds(ComponentName(context, ChecklistWidget::class.java))
            if (ids.isEmpty()) return
            val day = LocalDate.now()
            val state = ChecklistState(context)
            val dashboard = SharedBoardCache(context).isDashboard()
            watchScreen(context)
            if (advance && !dashboard) state.advance(day)
            val pending = state.pending(day)
            val store = Store(context)
            val completed = state.completed(day)
            val visible = if (dashboard) emptyList() else store.load().filter { it.visible(day, store.calendars()) }
            val remaining = visible.filterNot { it.id in completed }
            val count = visible.count { it.id in completed || it.id in pending }
            for (widgetId in ids) {
                val views = RemoteViews(context.packageName, R.layout.checklist_widget)
                WidgetAppearance.apply(context, views)
                val prefs = context.getSharedPreferences("today_appearance", 0)
                val theme = prefs.getString("theme", "Linen")
                val light = theme == "Dark" || (theme == "Transparent" && prefs.getBoolean("lightText", true))
                val ink = android.graphics.Color.parseColor(if (light) "#F8F7EF" else "#344237")
                val accent = android.graphics.Color.parseColor(if (light) "#DCE9D6" else "#526C5B")
                val options = manager.getAppWidgetOptions(widgetId)
                val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
                val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180)
                val metrics = context.resources.displayMetrics
                fun dp(v: Int) = (v * metrics.density).toInt()
                fun rowHeight(title: String, size: Int, compact: Boolean): Int {
                    val paint = android.text.TextPaint().apply {
                        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, size.toFloat(), metrics)
                    }
                    val label = "☐  " + title
                    return maxOf(dp(28), android.text.StaticLayout.Builder.obtain(label, 0, label.length, paint,
                        dp(width - if (compact) 32 else 48).coerceAtLeast(1)).build().height + dp(6))
                }
                val preferred = if (width >= 360) 23 else 17
                var size = preferred
                var compact = false
                var limit = remaining.size
                val available = dp(height - 108 - if (count > 0) 36 else 0)
                fun fits(s: Int, dense: Boolean): Boolean = remaining.sumOf { rowHeight(it.title, s, dense) } <= available + if (dense) dp(16) else 0
                if (!fits(size, false)) {
                    compact = true
                    while (size > 12 && !fits(size, true)) size--
                    if (!fits(size, true)) {
                        var used = 0
                        limit = remaining.takeWhile {
                            used += rowHeight(it.title, size, true)
                            used <= available + dp(16)
                        }.size
                    }
                    views.setViewPadding(R.id.checklist_panel, dp(12), dp(12), dp(12), dp(12))
                    views.setTextViewTextSize(R.id.widget_heading, android.util.TypedValue.COMPLEX_UNIT_SP, 22f)
                }
                views.setTextColor(R.id.checklist_undo, accent)
                views.removeAllViews(R.id.checklist_rows)
                for (reminder in remaining.take(limit)) {
                    val row = RemoteViews(context.packageName, R.layout.checklist_row)
                    val checked = reminder.id in pending
                    val label = android.text.SpannableString((if (checked) "☑  " else "☐  ") + reminder.title)
                    if (checked) label.setSpan(android.text.style.StrikethroughSpan(), 3, label.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    row.setTextViewText(R.id.checklist_task, label)
                    row.setTextColor(R.id.checklist_task, if (checked) accent else ink)
                    row.setTextViewTextSize(R.id.checklist_task, android.util.TypedValue.COMPLEX_UNIT_SP, size.toFloat())
                    row.setOnClickPendingIntent(R.id.checklist_task, action(context, day, COMPLETE, reminder.id))
                    views.addView(R.id.checklist_rows, row)
                }
                views.setTextViewText(R.id.widget_footer, when {
                    dashboard -> "Prototype is local only."
                    visible.isEmpty() -> store.verse(day, true) ?: "Nothing to remember today."
                    remaining.isEmpty() -> store.verse(day, true) ?: "All done for today!"
                    remaining.size > limit -> "$count done · ${remaining.size - limit} more · open Today"
                    else -> store.verse(day, false) ?: "$count of ${visible.size} completed"
                })
                views.setViewVisibility(R.id.checklist_undo, if (count > 0 && !dashboard) View.VISIBLE else View.GONE)
                views.setOnClickPendingIntent(R.id.checklist_undo, action(context, day, RESET))
                views.setOnClickPendingIntent(R.id.widget_heading, PendingIntent.getActivity(context, 811,
                    Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
