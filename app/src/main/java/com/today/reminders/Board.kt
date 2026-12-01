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
  manager.createNotificationChannel(NotificationChannel("daily","Daily noticeboard",NotificationManager.IMPORTANCE_LOW).apply { setSound(null,null);enableVibration(false);lockscreenVisibility=Notification.VISIBILITY_PUBLIC })
  val lines=runCatching { Store(c).let { store -> val day=LocalDate.now();val calendars=store.calendars();val items=store.load();items.filter { it.visible(day,calendars) }.map{it.title} + if(items.any{r->r.calendarId!=null && calendars[r.calendarId]?.terms?.none{it.start.year==day.year}!=false}) listOf("Check school calendar dates for this year.") else emptyList() } }.getOrElse { listOf("Open Today to check your reminders.") }
  val body=(lines.ifEmpty { listOf("No reminders for today.") } + listOfNotNull(Store(c).verse(LocalDate.now(),lines.isEmpty()))).joinToString("\n")
  val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  if(!c.getSharedPreferences("today_display",Context.MODE_PRIVATE).getBoolean("notification",false)) manager.cancel(1)
  else if(manager.areNotificationsEnabled()) manager.notify(1,Notification.Builder(c,"daily").setSmallIcon(R.drawable.ic_notice).setContentTitle("Today.").setContentText(body).setStyle(Notification.BigTextStyle().bigText(body)).setContentIntent(open).setDefaults(0).setSound(null).setVibrate(null).setShowWhen(false).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).build())
 }
 private fun scheduleNext(c:Context) {
  val alarm=c.getSystemService(AlarmManager::class.java);val next=LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();val pending=PendingIntent.getBroadcast(c,1,Intent(c,RefreshReceiver::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  try { if(Build.VERSION.SDK_INT<31 || alarm.canScheduleExactAlarms()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending) else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending) } catch(e:SecurityException) { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending) }
 }
}
class RefreshReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  Board.refresh(context)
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
