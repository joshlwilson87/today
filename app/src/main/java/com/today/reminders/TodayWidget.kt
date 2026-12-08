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
import android.text.StaticLayout
import android.text.TextPaint
import android.graphics.Typeface
import java.time.LocalDate

class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        refresh(context)
    }
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action?.startsWith("com.today.reminders.prototype.") == true) {
            ChecklistWidget().onReceive(context, intent)
        } else super.onReceive(context, intent)
    }
    companion object {
        fun refresh(context: Context) {
            if (!SharedBoardCache(context).isDashboard() && ChecklistWidget.enabled(context)) {
                ChecklistWidget.refresh(context)
                return
            }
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
            val remoteDone = if (dashboard) SharedCompletion.read(snapshot?.payload, day) else emptySet()
            val reminders = board?.let { (items, calendars) -> items.filter { it.visible(day, calendars) && it.id !in remoteDone }.map { "• " + it.title } }.orEmpty()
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
                var views = RemoteViews(context.packageName, if (spaciousVerse) R.layout.today_widget_scripture else R.layout.today_widget)
                WidgetAppearance.apply(context, views)
                if (width >= 360 && height >= 220) {
                    views.setTextViewTextSize(R.id.widget_heading, TypedValue.COMPLEX_UNIT_SP, 38f)
                    views.setTextViewTextSize(R.id.widget_body, TypedValue.COMPLEX_UNIT_SP, 23f)
                    if (!spaciousVerse) views.setTextViewTextSize(R.id.widget_footer, TypedValue.COMPLEX_UNIT_SP, 17f)
                }
                if (reminders.isNotEmpty()) {
                    val metrics = context.resources.displayMetrics
                    fun dp(value: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, metrics)
                    fun sp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value.toFloat(), metrics)
                    fun measured(text: String, size: Int, contentWidth: Int, spacing: Float, serif: Boolean = false): Int {
                        val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = sp(size)
                            typeface = if (serif) Typeface.create("serif", Typeface.ITALIC) else Typeface.DEFAULT
                        }
                        return StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth.coerceAtLeast(1))
                            .setIncludePad(true).setLineSpacing(dp(spacing), 1f).build().height
                    }
                    val large = width >= 360 && height >= 220
                    val keepWarning = dashboard && (snapshot == null || !isSharedNetworkAvailable(context) ||
                        cache.status() != null || System.currentTimeMillis() - snapshot.receivedAt > 3_600_000L)
                    val fit = WidgetFit.choose(reminders, if (large) 23 else 17) { body, size, compact ->
                        val contentWidth = dp((width - if (compact) 32 else 48).toFloat()).toInt()
                        val heading = maxOf(dp(if (compact) 24f else 32f).toInt(), measured("today.", if (compact) 22 else if (large) 38 else 30, contentWidth, 0f, true))
                        val footerHeight = if (compact && !keepWarning) 0 else
                            measured(footer, if (compact) 12 else 17, contentWidth, 0f, true) +
                                dp(if (compact) 12f else 27f).toInt()
                        val total = dp(if (compact) 32f else 48f).toInt() + heading + footerHeight +
                            dp(if (compact) 8f else 28f).toInt() +
                            measured(body, size, contentWidth, if (compact) 2f else 8f)
                        total <= dp(height.toFloat()).toInt()
                    }
                    if (fit.compact) {
                        views = RemoteViews(context.packageName, R.layout.today_widget_compact)
                        WidgetAppearance.apply(context, views)
                    }
                    views.setTextViewTextSize(R.id.widget_body, TypedValue.COMPLEX_UNIT_SP, fit.sizeSp.toFloat())
                    views.setInt(R.id.widget_body, "setMaxLines", Int.MAX_VALUE)
                    views.setTextViewText(R.id.widget_body, fit.text)
                    if (fit.compact) {
                        views.setTextViewTextSize(R.id.widget_heading, TypedValue.COMPLEX_UNIT_SP, 22f)
                        views.setViewPadding(R.id.widget_body, 0, dp(4f).toInt(), 0, dp(4f).toInt())
                        if (!keepWarning) {
                            views.setViewVisibility(R.id.widget_footer, View.GONE)
                            views.setViewVisibility(R.id.widget_rule, View.GONE)
                        } else {
                            views.setTextViewTextSize(R.id.widget_footer, TypedValue.COMPLEX_UNIT_SP, 12f)
                            views.setViewPadding(R.id.widget_footer, 0, dp(5f).toInt(), 0, dp(5f).toInt())
                        }
                    }
                } else {
                    views.setTextViewText(R.id.widget_body, lines.joinToString("\n"))
                }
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
