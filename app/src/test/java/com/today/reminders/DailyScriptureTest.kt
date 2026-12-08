package com.today.reminders

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DailyScriptureTest {
    private val day = LocalDate.of(2026,12,8)
    @Test fun fullRotationHasDistinctPassages() {
        val values = (0 until DailyScripture.entries.size).map {
            DailyScripture.select(day.plusDays(it.toLong()), "quiet", true, "", "NIV")
        }
        assertEquals(30, values.toSet().size)
        assertTrue(values.all { it != null && it.endsWith(" · WEB") && it.contains("\n") })
        assertEquals(values.first(), DailyScripture.select(day.plusDays(30), "quiet", true, "", "NIV"))
    }
    @Test fun sameDayIsStableAndEarlierDatesWork() {
        val earlier = LocalDate.of(1960,1,1)
        assertEquals(DailyScripture.select(earlier,"always",false,"","NIV"),
            DailyScripture.select(earlier,"always",true,"","ESV"))
        assertNotNull(DailyScripture.select(earlier,"always",false,"","NIV"))
    }
    @Test fun customOverridesFallback() {
        val custom = "First passage\n\nSecond passage"
        val a = DailyScripture.select(day,"always",false,custom,"ESV")
        val b = DailyScripture.select(day.plusDays(1),"always",false,custom,"ESV")
        assertEquals(setOf("First passage (ESV)", "Second passage (ESV)"), setOf(a,b))
    }
    @Test fun respectsDisplayModes() {
        assertNull(DailyScripture.select(day,"off",true,"","NIV"))
        assertNull(DailyScripture.select(day,"quiet",false,"","NIV"))
        assertNotNull(DailyScripture.select(day,"quiet",true,"","NIV"))
        assertNotNull(DailyScripture.select(day,"always",false,"","NIV"))
    }
}
