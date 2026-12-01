package com.today.reminders
import java.time.*
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Parsed(val reminder: Reminder, val needsReview: Boolean)
fun parseReminder(input: String, today: LocalDate): Parsed {
 val text=input.trim(); var title=text; var start=today; var frequency=Frequency.ONCE; var interval=1; var duration=1; var advance=0; var recognized=false; var uncertain=false
 val term=Regex("(?i)\\s+during (?:school )?terms?$").containsMatchIn(title)
 title=title.replace(Regex("(?i)\\s+during (?:school )?terms?$"),"")
 fun consume(pattern:String, action:(MatchResult)->Unit):Boolean { val m=Regex(pattern,RegexOption.IGNORE_CASE).find(title)?:return false; action(m);title=title.substring(0,m.range.first).trim();recognized=true;return true }
 fun weekday(s:String)=DayOfWeek.valueOf(s.uppercase(Locale.ROOT).removeSuffix("S"))
 val days="monday|tuesday|wednesday|thursday|friday|saturday|sunday"
 consume("\\s+with (\\d+) days? notice$"){advance=it.groupValues[1].toIntOrNull()?.coerceIn(0,365)?:0}
 if(!consume("\\s+from ($days) to ($days)$"){start=today.with(TemporalAdjusters.nextOrSame(weekday(it.groupValues[1])));duration=((weekday(it.groupValues[2]).value-start.dayOfWeek.value+7)%7)+1})
 if(!consume("\\s+(every (?:second |other |\\d+ )?|this |next |on )?($days)(s)?$"){ val prefix=it.groupValues[1].lowercase();val day=weekday(it.groupValues[2]);start=today.with(if(prefix=="next ")TemporalAdjusters.next(day) else TemporalAdjusters.nextOrSame(day));if(prefix.startsWith("every")||it.groupValues[3].isNotEmpty()||term){frequency=Frequency.WEEKLY;interval=if(prefix.contains("second")||prefix.contains("other"))2 else Regex("\\d+").find(prefix)?.value?.toIntOrNull()?.coerceIn(1,365)?:1};uncertain=prefix=="next "})
 if(!consume("\\s+every (?:(\\d+) )?(day|week|month|year)s?$"){interval=it.groupValues[1].toIntOrNull()?.coerceIn(1,365)?:1;frequency=when(it.groupValues[2].lowercase()){ "day"->Frequency.DAILY;"week"->Frequency.WEEKLY;"month"->Frequency.MONTHLY;else->Frequency.YEARLY }})
 if(!consume("\\s+(today|tomorrow)$"){if(it.groupValues[1].equals("tomorrow",true))start=today.plusDays(1)})
 consume("\\s+(?:(every|on) )?(\\d{1,2}) ([a-z]+)(?: (\\d{4}))?$"){m-> val month=Month.entries.firstOrNull{it.name.equals(m.groupValues[3],true)||it.name.take(3).equals(m.groupValues[3],true)};val date=runCatching{LocalDate.of(m.groupValues[4].toIntOrNull()?:today.year,month!!,m.groupValues[2].toInt())}.getOrNull();if(date==null){uncertain=true}else{start=if(date<today&&m.groupValues[4].isEmpty())date.plusYears(1)else date;if(m.groupValues[1].equals("every",true))frequency=Frequency.YEARLY}}
 return Parsed(Reminder(title.ifBlank{text},start,frequency=frequency,interval=interval,duration=duration,advance=advance,calendarId=if(term)"school" else null),!recognized||uncertain||term||title.isBlank())
}
