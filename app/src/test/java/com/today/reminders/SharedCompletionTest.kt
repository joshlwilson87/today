package com.today.reminders

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SharedCompletionTest {
    private val day = LocalDate.of(2026,12,8)
    private fun payload(ids: Set<String>, date: LocalDate = day) =
        JSONObject().put("version", 1).put("completion", SharedCompletion.encode(date, ids)).toString()

    @Test fun ownerCompletionRoundTrip() {
        assertEquals(setOf("a","b"), SharedCompletion.read(payload(setOf("a","b")), day))
    }
    @Test fun undoClearsPreviousCompletion() {
        assertEquals(setOf("a"), SharedCompletion.read(payload(setOf("a")), day))
        assertTrue(SharedCompletion.read(payload(emptySet()), day).isEmpty())
    }
    @Test fun nextDayDoesNotHideRecurringReminders() {
        assertTrue(SharedCompletion.read(payload(setOf("a")), day.plusDays(1)).isEmpty())
    }
    @Test fun oldOrMissingBoardDoesNotHideAnything() {
        assertTrue(SharedCompletion.read(null, day).isEmpty())
        assertTrue(SharedCompletion.read("{\"version\":1}", day).isEmpty())
    }
    @Test fun malformedCompletionFailsOpen() {
        val raw = """{"completion":{"day":"2026-12-08","ids":["a",42]}}"""
        assertTrue(SharedCompletion.read(raw, day).isEmpty())
        assertTrue(SharedCompletion.read("broken", day).isEmpty())
    }
    @Test fun otherHouseholdPayloadDoesNotInheritPreviousIds() {
        assertEquals(setOf("a"), SharedCompletion.read(payload(setOf("a")), day))
        assertEquals(setOf("b"), SharedCompletion.read(payload(setOf("b")), day))
    }
}
