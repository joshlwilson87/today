package com.today.reminders
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable fun HealthDialog(close:()->Unit){
 val c=LocalContext.current
 val alarm=c.getSystemService(AlarmManager::class.java)
 var revision by remember{mutableStateOf(0)}
 fun open(intent:Intent){runCatching{c.startActivity(intent)}}
 AlertDialog(onDismissRequest=close,title={Text("Lock screen setup")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
 if(Build.VERSION.SDK_INT>=31)TextButton(onClick={open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+c.packageName)))}){Text("Rollover permission")}
 key(revision) { Text(if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) "Exact rollover available" else "Midnight refresh may be delayed") }
 TextButton(onClick={Board.refresh(c);revision++}){Text("Refresh and check again")}
 }},confirmButton={TextButton(onClick=close){Text("Done")}})
}
