package com.today.reminders
import java.time.LocalDate
// NSW Education: https://education.nsw.gov.au/schooling/calendars/2026 and /2027
fun defaultCalendars(): Map<String,SchoolCalendar> {
 val terms=listOf("2026-02-02/2026-04-02","2026-04-22/2026-07-03","2026-07-21/2026-09-25","2026-10-13/2026-12-17","2027-02-03/2027-04-09","2027-04-29/2027-07-02","2027-07-20/2027-09-24","2027-10-11/2027-12-17").map{val p=it.split("/");Term(LocalDate.parse(p[0]),LocalDate.parse(p[1]))}
 return mapOf("school" to SchoolCalendar("school",terms,setOf("2026-06-08","2027-03-26","2027-03-29","2027-06-14").map(LocalDate::parse).toSet()))
}
