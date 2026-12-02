package com.today.reminders
import android.content.Context
import org.json.*
import java.time.*
class Store(context: Context) {
 private val appContext = context.applicationContext
 private fun requestPublish() {
  if (appContext.getSharedPreferences("shared_sync", Context.MODE_PRIVATE).getString("role", null) == "owner") SharedSyncWorker.request(appContext)
 }
 private val prefs=context.getSharedPreferences("today",Context.MODE_PRIVATE)
 fun load(): List<Reminder> = decodeReminders(JSONArray(prefs.getString("reminders","[]")))
 private fun decodeReminders(a:JSONArray): List<Reminder> = runCatching { (0 until a.length()).map { val o=a.getJSONObject(it); fun dates(k:String):Set<LocalDate> { val v=o.optJSONArray(k)?:JSONArray(); return (0 until v.length()).map { LocalDate.parse(v.getString(it)) }.toSet() }; val start=LocalDate.parse(o.getString("start")); val w=o.optJSONArray("weekdays"); Reminder(o.getString("title"),start,o.getString("id"),Frequency.valueOf(o.getString("frequency")),o.optInt("interval",1),if(w==null)setOf(start.dayOfWeek) else (0 until w.length()).map { DayOfWeek.valueOf(w.getString(it)) }.toSet(),o.optString("end").takeIf{it.isNotBlank()}?.let(LocalDate::parse),o.optInt("advance"),o.optInt("duration",1),o.optString("calendar").takeIf{it.isNotBlank()},o.optBoolean("paused"),o.optString("resume").takeIf{it.isNotBlank()}?.let(LocalDate::parse),dates("skipped"),dates("extras"),o.optInt("monthlyOrdinal",0).takeIf{it!=0},o.optString("monthlyWeekday").takeIf{it.isNotBlank()}?.let(DayOfWeek::valueOf)?:start.dayOfWeek) } }.getOrThrow()
 fun save(items:List<Reminder>) { val a=JSONArray(); items.forEach { r -> a.put(JSONObject().apply { put("title",r.title);put("id",r.id);put("start",r.start.toString());put("frequency",r.frequency.name);put("interval",r.interval);put("weekdays",JSONArray(r.weekdays.map{it.name}));put("end",r.end?.toString()?:"");put("advance",r.advance);put("duration",r.duration);put("calendar",r.calendarId?:"");put("paused",r.paused);put("resume",r.resume?.toString()?:"");put("skipped",JSONArray(r.skipped.map{it.toString()}));put("extras",JSONArray(r.extras.map{it.toString()}));put("monthlyOrdinal",r.monthlyOrdinal?:0);put("monthlyWeekday",r.monthlyWeekday.name) }) }; prefs.edit().putString("reminders",a.toString()).apply(); requestPublish() }
 fun calendars(): Map<String,SchoolCalendar> = if(!prefs.contains("calendars")) defaultCalendars() else decodeCalendars(JSONArray(prefs.getString("calendars","[]")))
 private fun decodeCalendars(a:JSONArray): Map<String,SchoolCalendar> {return (0 until a.length()).associate { i -> val o=a.getJSONObject(i);val id=o.getString("id");val t=o.getJSONArray("terms");val e=o.optJSONArray("exclusions")?:JSONArray();id to SchoolCalendar(id,(0 until t.length()).map{j->val pair=t.getJSONArray(j);Term(LocalDate.parse(pair.getString(0)),LocalDate.parse(pair.getString(1)))},(0 until e.length()).map{LocalDate.parse(e.getString(it))}.toSet()) } }
 fun saveCalendars(calendars:Map<String,SchoolCalendar>) { val a=JSONArray();calendars.values.forEach{c->a.put(JSONObject().put("id",c.id).put("terms",JSONArray(c.terms.map{JSONArray(listOf(it.start.toString(),it.end.toString()))})).put("exclusions",JSONArray(c.exclusions.map{it.toString()})))};prefs.edit().putString("calendars",a.toString()).apply(); requestPublish() }
 fun scriptureMode()=prefs.getString("scriptureMode","quiet") ?: "quiet"
 fun translation()=prefs.getString("translation","NIV") ?: "NIV"
 fun verses(t:String=translation())=prefs.getString("verses_$t", if(t==translation()) prefs.getString("verses", "") else "") ?: ""
 fun saveScripture(mode:String,translation:String,verses:String){prefs.edit().putString("scriptureMode",mode).putString("translation",translation).putString("verses_$translation",verses).remove("verses").apply()}
 fun verse(day:LocalDate,empty:Boolean):String? {if(scriptureMode()=="off" || (!empty && scriptureMode()!="always"))return null;val lines=verses().lines().filter{it.isNotBlank()};return if(lines.isEmpty()) (if(translation()=="ESV") "Be still, and know that I am God. I will be exalted among the nations, I will be exalted in the earth!" else "He says, ‘Be still, and know that I am God; I will be exalted among the nations, I will be exalted in the earth.’") + "\nPsalm 46:10 · ${translation()}" else lines[Math.floorMod(day.toEpochDay(),lines.size.toLong()).toInt()] + " (${translation()})"}
 fun exportBackup():String { val calendarJson = if(prefs.contains("calendars")) JSONArray(prefs.getString("calendars","[]")) else JSONArray(defaultCalendars().values.map{c->JSONObject().put("id",c.id).put("terms",JSONArray(c.terms.map{JSONArray(listOf(it.start.toString(),it.end.toString()))})).put("exclusions",JSONArray(c.exclusions.map{it.toString()}))}); return JSONObject().put("version",1).put("reminders",JSONArray(prefs.getString("reminders","[]"))).put("calendars",calendarJson).put("scriptureMode",scriptureMode()).put("translation",translation()).put("verses",verses()).put("verses_NIV",verses("NIV")).put("verses_ESV",verses("ESV")).toString(2) }
 // Shared boards deliberately exclude device settings and scripture.
 fun exportSharedBoard(): String {
  val backup = JSONObject(exportBackup())
  return JSONObject().put("version", 1).put("reminders", backup.getJSONArray("reminders")).put("calendars", backup.getJSONArray("calendars")).toString()
 }
 fun decodeSharedBoard(raw: String): Pair<List<Reminder>, Map<String, SchoolCalendar>> {
  require(raw.toByteArray(Charsets.UTF_8).size <= SHARED_PAYLOAD_LIMIT)
  val o = JSONObject(raw)
  require(o.getInt("version") == 1)
  val r = decodeReminders(o.getJSONArray("reminders"))
  val c = decodeCalendars(o.getJSONArray("calendars"))
  require(r.map { it.id }.distinct().size == r.size)
  require(r.all { it.id.isNotBlank() && (it.calendarId == null || it.calendarId in c) })
  require(c.size == o.getJSONArray("calendars").length())
  require(c.values.all { it.id.isNotBlank() && it.terms.all { t -> t.start <= t.end } })
  return r to c
 }
 fun hasPreviousBackup() = prefs.contains("previousBackup")
 fun undoRestore(){ val previous=prefs.getString("previousBackup",null) ?: error("No previous backup"); importBackup(previous) }
 fun importBackup(raw:String){
  require(raw.length <= 2_000_000); val o=JSONObject(raw); require(o.getInt("version")==1)
  val mode=o.optString("scriptureMode","quiet"); val translation=o.optString("translation","NIV")
  require(mode in setOf("quiet","always","off")); require(translation in setOf("NIV","ESV"))
  val r=o.getJSONArray("reminders"); val c=o.getJSONArray("calendars")
  val items=decodeReminders(r); val calendars=decodeCalendars(c)
  require(items.map{it.id}.distinct().size==items.size); require(calendars.size==c.length())
  require(items.all{it.calendarId==null || it.calendarId in calendars}); require(calendars.values.all{it.id.isNotBlank() && it.terms.all{t->t.start<=t.end}})
  val edit=prefs.edit().putString("reminders",r.toString()).putString("calendars",c.toString()).putString("scriptureMode",mode).putString("translation",translation).remove("verses")
  for(t in listOf("NIV","ESV")) edit.putString("verses_$t",o.optString("verses_$t",if(t==translation)o.optString("verses") else ""))
  // Preserve the previous board atomically with the replacement.
  edit.putString("previousBackup", exportBackup())
  check(edit.commit()) { "Backup write failed" }
  requestPublish()
 }
}
