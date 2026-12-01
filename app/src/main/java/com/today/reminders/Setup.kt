package com.today.reminders
import android.content.*
import android.net.Uri
import android.appwidget.AppWidgetManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable fun SamsungSetup(close:()->Unit){
 val context=LocalContext.current
 val owner=LocalLifecycleOwner.current
 val good="com.samsung.android.goodlock"
 val lock="com.samsung.systemui.lockstar"
 fun installed(p:String)=runCatching{context.packageManager.getPackageInfo(p,0)}.isSuccess
 var goodInstalled by remember{mutableStateOf(installed(good))}
 var lockInstalled by remember{mutableStateOf(installed(lock))}
 var message by remember{mutableStateOf("")}
 DisposableEffect(owner){val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME){goodInstalled=installed(good);lockInstalled=installed(lock)}};owner.lifecycle.addObserver(observer);onDispose{owner.lifecycle.removeObserver(observer)}}
 fun launch(p:String):Boolean=runCatching{val i=context.packageManager.getLaunchIntentForPackage(p)?:return@runCatching false;context.startActivity(i);true}.getOrDefault(false)
 fun store(p:String){val urls=listOf("samsungapps://ProductDetail/"+p,"https://galaxystore.samsung.com/detail/"+p);if(!urls.any{u->runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(u)));true}.getOrDefault(false)})message="Open Galaxy Store and search for "+if(p==good)"Good Lock" else "LockStar"}
 AlertDialog(onDismissRequest=close,title={Text("A little setup")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
 Text("Keep the things you need to remember right on your lock screen.")
 if(Build.MANUFACTURER.equals("samsung",true)){
 Text("1. Good Lock"+if(goodInstalled)" — installed" else "")
 OutlinedButton(onClick={if(!goodInstalled||!launch(good))store(good)}){Text(if(goodInstalled)"Open Good Lock" else "Install Good Lock")}
 Text("2. LockStar"+if(lockInstalled)" — installed" else "")
 OutlinedButton(onClick={if(!lockInstalled)store(lock) else if(!launch(lock)&&!launch(good))store(lock)}){Text(if(lockInstalled)"Open LockStar" else "Install LockStar")}
 Text("3. Add Today to your lock screen")
 Text("In Good Lock, open LockStar and enable the lock screen. Edit the layout, choose Add widget, select Today noticeboard, position it and save. Menu names may vary by One UI version.")
 OutlinedButton(onClick={if(!launch(lock)&&!launch(good))store(good)}){Text("Open lock screen setup")}
 }else Text("Samsung LockStar is not available on every phone. You can still use the home screen widget or notification fallback.")
 HorizontalDivider()
 Text("Add reminders from your home screen")
 OutlinedButton(onClick={val m=AppWidgetManager.getInstance(context);message=if(m.isRequestPinAppWidgetSupported&&runCatching{m.requestPinAppWidget(ComponentName(context,QuickAddWidget::class.java),null,null)}.getOrDefault(false))"Confirm the widget on your home screen." else "Long press your home screen, choose Widgets, then Today – Quick Add."}){Text("Add Quick Add widget")}
 if(message.isNotBlank())Text(message)
 }},confirmButton={TextButton(onClick=close){Text("Done")}},dismissButton={TextButton(onClick=close){Text("Later")}})
}
