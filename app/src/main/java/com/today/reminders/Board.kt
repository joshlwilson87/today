package com.today.reminders
import android.app.*
import android.content.*
import android.os.Build
import java.time.*
object Board {
 fun refresh(c:Context) {
  runCatching { scheduleNext(c) }.onFailure { android.util.Log.e("TodayBoard", "Scheduling failed", it) }
  runCatching { refreshDisplays(c) }.onFailure { android.util.Log.e("TodayBoard", "Display refresh failed", it) }
 }
 private fun refreshDisplays(c:Context) {
  runCatching { TodayWidget.refresh(c) }.onFailure { android.util.Log.e("TodayWidget", "Refresh failed", it) }
  val manager=c.getSystemService(NotificationManager::class.java)
  if (c.getSharedPreferences("today_display", Context.MODE_PRIVATE).contains("notification")) {
   c.getSharedPreferences("today_display", Context.MODE_PRIVATE).edit().remove("notification").apply()
  }
  manager.cancel(1)
  if (manager.getNotificationChannel("daily") != null) manager.deleteNotificationChannel("daily")
  val widgets = android.appwidget.AppWidgetManager.getInstance(c)
  val quick = widgets.getAppWidgetIds(ComponentName(c, QuickAddWidget::class.java))
  if (quick.isNotEmpty()) QuickAddWidget().onUpdate(c, widgets, quick)
 }
 private fun scheduleNext(c:Context) {
  val alarm=c.getSystemService(AlarmManager::class.java);val next=LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();val pending=PendingIntent.getBroadcast(c,1,Intent(c,RefreshReceiver::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  try { if(Build.VERSION.SDK_INT<31 || alarm.canScheduleExactAlarms()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending) else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending) } catch(e:SecurityException) { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending) }
 }
}
class RefreshReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  Board.refresh(context)
  if (SharedSetup(context).role() == "owner") SharedSyncWorker.request(context)
  if(intent.action==Intent.ACTION_BOOT_COMPLETED || intent.action==Intent.ACTION_MY_PACKAGE_REPLACED){
   runCatching { Updates.schedule(context) }.onFailure { android.util.Log.e("TodayBoard","Update scheduling failed",it) }
   runCatching {
    val manager=android.appwidget.AppWidgetManager.getInstance(context)
    val ids=manager.getAppWidgetIds(ComponentName(context,QuickAddWidget::class.java))
    if(ids.isNotEmpty()) QuickAddWidget().onUpdate(context,manager,ids)
   }.onFailure { android.util.Log.e("TodayBoard","Quick widget refresh failed",it) }
  }
 }
}
