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
   fun open(voice:Boolean)=PendingIntent.getActivity(context,if(voice) 821 else 820,Intent(context,QuickAddActivity::class.java).putExtra("voice",voice),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   views.setOnClickPendingIntent(R.id.quick_title,open(false))
   views.setOnClickPendingIntent(R.id.quick_entry,open(false))
   views.setOnClickPendingIntent(R.id.quick_voice,open(true))
   manager.updateAppWidget(id,views)
  }
 }
}
