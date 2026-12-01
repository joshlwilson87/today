package com.today.reminders
import java.time.*
import org.junit.Test
import org.junit.Assert.*

class ScheduleTest {
 private fun d(s:String)=LocalDate.parse(s)
 @Test fun oneOffAndVisibility() {
  val r=Reminder("Parcel",d("2026-12-05"),advance=2,duration=3)
  assertFalse(r.visible(d("2026-12-02")))
  for(i in 3..7) assertTrue(r.visible(d("2026-12-0"+i)))
  assertFalse(r.visible(d("2026-12-08")))
 }
 @Test fun fortnightlyAcrossYear() {
  val r=Reminder("Bins",d("2026-12-22"),frequency=Frequency.WEEKLY,interval=2)
  assertTrue(r.occurs(d("2027-01-05")))
  assertFalse(r.occurs(d("2026-12-29")))
  assertFalse(r.occurs(d("2027-01-06")))
 }
 @Test fun monthEndAndLeapYear() {
  val r=Reminder("Monthly",d("2024-01-31"),frequency=Frequency.MONTHLY)
  assertTrue(r.occurs(d("2024-02-29")))
  assertTrue(r.occurs(d("2024-03-31")))
  assertFalse(r.occurs(d("2024-03-29")))
  val y=Reminder("Annual",d("2024-02-29"),frequency=Frequency.YEARLY)
  assertTrue(y.occurs(d("2025-02-28")))
  assertTrue(y.occurs(d("2028-02-29")))
 }
 @Test fun schoolExclusionsAndTermBoundaries() {
  val c=SchoolCalendar("school",listOf(Term(d("2026-02-02"),d("2026-04-02"))),setOf(d("2026-02-03")))
  val r=Reminder("School",d("2026-01-01"),frequency=Frequency.DAILY,calendarId="school")
  val calendars=mapOf(c.id to c)
  assertFalse(r.occurs(d("2026-02-01"),calendars))
  assertTrue(r.occurs(d("2026-02-02"),calendars))
  assertFalse(r.occurs(d("2026-02-03"),calendars))
  assertTrue(r.occurs(d("2026-04-02"),calendars))
  assertFalse(r.occurs(d("2026-04-03"),calendars))
 }
 @Test fun carryDoesNotChangeScheduleAndDeduplicates() {
  val r=Reminder("Bins",d("2026-12-01"),frequency=Frequency.WEEKLY)
  val next=d("2026-12-02")
  val c=r.carryTo(next).carryTo(next)
  assertEquals(setOf(next),c.extras)
  assertTrue(c.occurs(r.start))
  assertTrue(c.occurs(next))
  assertTrue(c.occurs(d("2026-12-08")))
  assertFalse(c.occurs(d("2026-12-09")))
 }
 @Test fun pauseSkipAndResume() {
  val r=Reminder("Daily",d("2026-12-01"),frequency=Frequency.DAILY)
  assertFalse(r.copy(paused=true).visible(r.start))
  assertFalse(r.copy(skipped=setOf(r.start)).occurs(r.start))
  val p=r.copy(resume=d("2026-12-03"))
  assertFalse(p.visible(d("2026-12-02")))
  assertTrue(p.visible(d("2026-12-03")))
 }
 @Test fun occurrenceReplacementPreservesSeries() {
  val r=Reminder("Daily",d("2026-12-01"),frequency=Frequency.DAILY)
  val date=d("2026-12-02")
  val replacement=Reminder("Changed",date)
  val items=replaceOccurrence(listOf(r),r.id,date,replacement)
  assertFalse(items.first().occurs(date))
  assertTrue(items.first().occurs(date.plusDays(1)))
  assertTrue(items.last().occurs(date))
 }
 @Test fun rolloverAndArchive() {
  val date=d("2026-12-01")
  assertEquals(date,boardDate(date.atTime(23,59)))
  assertEquals(date.plusDays(1),boardDate(date.atTime(21,0),LocalTime.of(21,0)))
  val r=Reminder("Once",date,duration=2)
  assertFalse(r.archived(date.plusDays(1)))
  assertTrue(r.archived(date.plusDays(2)))
  assertFalse(r.carryTo(date.plusDays(3)).archived(date.plusDays(2)))
 }
}
