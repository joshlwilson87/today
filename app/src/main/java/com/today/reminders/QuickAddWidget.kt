package com.today.reminders
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
class QuickAddWidget:AppWidgetProvider(){
 override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray){
  for(id in ids){
   val views=RemoteViews(context.packageName,R.layout.quick_add_widget)
   val open=PendingIntent.getActivity(context,821,Intent(context,if (SharedBoardCache(context).isDashboard()) MainActivity::class.java else QuickAddActivity::class.java).putExtra("voice",true),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   views.setOnClickPendingIntent(R.id.quick_voice,open)
   manager.updateAppWidget(id,views)
  }
 }
}
