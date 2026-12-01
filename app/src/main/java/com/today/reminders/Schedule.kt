package com.today.reminders
import java.time.*
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class Frequency { ONCE, DAILY, WEEKLY, MONTHLY, YEARLY }
data class Term(val start: LocalDate, val end: LocalDate)
data class SchoolCalendar(val id: String, val terms: List<Term>, val exclusions: Set<LocalDate> = emptySet()) {
 fun contains(day: LocalDate) = day !in exclusions && terms.any { day >= it.start && day <= it.end }
}
data class Reminder(val title: String, val start: LocalDate, val id: String = UUID.randomUUID().toString(), val frequency: Frequency = Frequency.ONCE, val interval: Int = 1, val weekdays: Set<DayOfWeek> = setOf(start.dayOfWeek), val end: LocalDate? = null, val advance: Int = 0, val duration: Int = 1, val calendarId: String? = null, val paused: Boolean = false, val resume: LocalDate? = null, val skipped: Set<LocalDate> = emptySet(), val extras: Set<LocalDate> = emptySet(), val monthlyOrdinal: Int? = null, val monthlyWeekday: DayOfWeek = start.dayOfWeek) {
 init { require((monthlyOrdinal == null || monthlyOrdinal in 1..5 || monthlyOrdinal == -1) && title.isNotBlank() && id.isNotBlank() && interval in 1..365 && advance in 0..365 && duration in 1..365 && (end == null || end >= start) && (frequency != Frequency.WEEKLY || weekdays.isNotEmpty())) }
 fun occurs(day: LocalDate, calendars: Map<String, SchoolCalendar> = emptyMap()): Boolean {
  if (paused || (resume != null && day < resume) || day in skipped) return false
  if (day in extras) return true
  if (day < start || (end != null && day > end)) return false
  if (calendarId != null && calendars[calendarId]?.contains(day) != true) return false
  return when(frequency) {
   Frequency.ONCE -> day == start
   Frequency.DAILY -> ChronoUnit.DAYS.between(start,day) % interval == 0L
   Frequency.WEEKLY -> day.dayOfWeek in weekdays && ChronoUnit.WEEKS.between(start.minusDays((start.dayOfWeek.value-1).toLong()),day.minusDays((day.dayOfWeek.value-1).toLong())) % interval == 0L
   Frequency.MONTHLY -> ChronoUnit.MONTHS.between(YearMonth.from(start),YearMonth.from(day)) % interval == 0L && (if(monthlyOrdinal==null) day.dayOfMonth == minOf(start.dayOfMonth,day.lengthOfMonth()) else day.dayOfWeek==monthlyWeekday && (if(monthlyOrdinal == -1) day.plusWeeks(1).month!=day.month else (day.dayOfMonth-1)/7+1==monthlyOrdinal))
   Frequency.YEARLY -> (day.year-start.year)%interval == 0 && day.month == start.month && day.dayOfMonth == minOf(start.dayOfMonth,day.lengthOfMonth())
  }
 }
 fun visible(day: LocalDate, calendars: Map<String,SchoolCalendar> = emptyMap()): Boolean {
  if (paused || (resume != null && day < resume)) return false
  if(day in extras && day !in skipped) return true
  return (-duration+1..advance).any { offset -> occurs(day.plusDays(offset.toLong()),calendars) }
 }
 fun visibleOccurrence(day:LocalDate,calendars:Map<String,SchoolCalendar>):LocalDate? = if(day in extras && day !in skipped && occurs(day,calendars)) day else (-duration+1..advance).map{day.plusDays(it.toLong())}.firstOrNull{occurs(it,calendars)}
 fun nextOccurrence(from:LocalDate,calendars:Map<String,SchoolCalendar>):LocalDate? = (0..3660).asSequence().map{from.plusDays(it.toLong())}.firstOrNull{occurs(it,calendars)}
 fun carryTo(day: LocalDate) = copy(extras = extras + day, skipped = skipped - day)
}
fun boardDate(now: LocalDateTime, rollover: LocalTime = LocalTime.MIDNIGHT): LocalDate = if(rollover != LocalTime.MIDNIGHT && now.toLocalTime() >= rollover) now.toLocalDate().plusDays(1) else now.toLocalDate()

fun replaceOccurrence(items: List<Reminder>, originalId: String, occurrence: LocalDate, replacement: Reminder): List<Reminder> {
 require(replacement.id != originalId)
 require(items.any { it.id == originalId })
 return items.map { if (it.id == originalId) it.copy(skipped = it.skipped + occurrence, extras = it.extras - occurrence) else it } + replacement
}

fun Reminder.archived(day:LocalDate):Boolean = (frequency==Frequency.ONCE || end!=null) && maxOf(if(frequency==Frequency.ONCE)start else end!!,extras.maxOrNull()?:start).plusDays(duration.toLong()-1)<day
