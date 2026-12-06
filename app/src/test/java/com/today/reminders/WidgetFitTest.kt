package com.today.reminders

import org.junit.Assert.*
import org.junit.Test

class WidgetFitTest {
    private val items = (1..8).map { "• Reminder $it" }

    @Test fun preservesPreferredSizeWhenPossible() {
        val result = WidgetFit.choose(items, 23) { _, _, _ -> true }
        assertEquals(23, result.sizeSp)
        assertFalse(result.compact)
        assertEquals(0, result.hidden)
        assertEquals(items.joinToString("\n"), result.text)
    }

    @Test fun shrinksBeforeOmittingAnyReminder() {
        val result = WidgetFit.choose(items, 23) { _, size, compact -> compact && size <= 14 }
        assertEquals(14, result.sizeSp)
        assertTrue(result.compact)
        assertEquals(0, result.hidden)
        assertEquals(items.joinToString("\n"), result.text)
    }

    @Test fun accountsForLongWrappedTextThroughMeasurement() {
        val long = listOf("• Short", "• " + "long ".repeat(20))
        val result = WidgetFit.choose(long, 17) { text, size, _ -> text.length * size <= 1500 }
        assertEquals(0, result.hidden)
        assertTrue(result.sizeSp < 17)
        assertEquals(long.joinToString("\n"), result.text)
    }

    @Test fun reportsExactOverflowCount() {
        val result = WidgetFit.choose(items, 17) { text, _, _ -> text.lines().size <= 4 }
        assertEquals(5, result.hidden)
        assertTrue(result.text.endsWith("5 more — open Today"))
        assertEquals(items.take(3), result.text.lines().take(3))
    }

    @Test fun tinyWidgetStillReportsAllHiddenItems() {
        val result = WidgetFit.choose(items, 17) { _, _, _ -> false }
        assertEquals(8, result.hidden)
        assertTrue(result.text.contains("8 reminders"))
    }
}
