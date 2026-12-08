package com.today.reminders
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import java.time.LocalDate

class QuickAddActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  if (SharedBoardCache(this).isDashboard()) { finish(); return }
  val store=Store(this)
  setContent{
   MaterialTheme(colorScheme=if(androidx.compose.foundation.isSystemInDarkTheme())darkColorScheme(primary=Color(0xFFB6CDB0)) else lightColorScheme(primary=Color(0xFF526C5B),surface=Color(0xFFFFFDF6))){
    var input by remember{mutableStateOf("")}
    var date by remember{mutableStateOf<String?>(null)}
    var advanced by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val today=LocalDate.now()
    val focus=remember{FocusRequester()}
    val voice=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){r->r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let{input=it}}
    fun dictate(){runCatching{voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM))}.onFailure{error="Voice entry unavailable"}}
    LaunchedEffect(Unit){if(intent.getBooleanExtra("voice",false))dictate() else focus.requestFocus()}
    val draft=remember(input,date){if(input.isBlank())null else runCatching{val p=parseReminder(input,today).reminder;date?.let{val d=LocalDate.parse(it);p.copy(start=d,end=p.end?.takeIf{e->e>=d},weekdays=if(p.frequency==Frequency.WEEKLY)p.weekdays else setOf(d.dayOfWeek))}?:p}.getOrElse{Reminder(input.trim(),LocalDate.parse(date?:today.toString()))}}
    fun save(r:Reminder){if (SharedBoardCache(this).isDashboard()) { finish(); return };runCatching{store.save(store.load()+r)}.onSuccess{runCatching{Board.refresh(this@QuickAddActivity)};finish()}.onFailure{error="Could not save reminder"}}
    if(advanced && draft!=null)Editor(draft,store.calendars(),{advanced=false},{save(it)})
    else AlertDialog(onDismissRequest={finish()},title={Text("Remember…")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
     OutlinedTextField(input,{input=it},modifier=Modifier.fillMaxWidth().focusRequester(focus),placeholder={Text("What do you need to remember?")})
     DateField("Date",date?:draft?.start?.toString()?:today.toString()){date=it}
     TextButton(onClick={dictate()}){Text("Dictate")}
     TextButton(onClick={advanced=true},enabled=draft!=null){Text("Advanced options")}
     if(error.isNotBlank())Text(error)
    }},confirmButton={Button(onClick={draft?.let{save(it)}},enabled=draft!=null){Text("Add reminder")}},dismissButton={TextButton(onClick={finish()}){Text("Cancel")}})
   }
  }
 }
}
