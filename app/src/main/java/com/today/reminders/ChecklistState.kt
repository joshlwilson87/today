package com.today.reminders

import android.content.Context
import java.time.LocalDate

internal class ChecklistState(context: Context) {
    private val prefs = context.getSharedPreferences("prototype_checklist", Context.MODE_PRIVATE)
    fun completed(day: LocalDate): Set<String> =
        if (prefs.getString("day", null) == day.toString())
            prefs.getStringSet("completed", emptySet())?.toSet().orEmpty()
        else emptySet()
    fun complete(day: LocalDate, id: String) {
        val previous = completed(day)
        if (id in previous) return
        prefs.edit().putString("day", day.toString())
            .putStringSet("completed", previous + id).putString("last", id).apply()
    }
    fun undo(day: LocalDate) {
        val last = prefs.getString("last", null) ?: return
        prefs.edit().putString("day", day.toString())
            .putStringSet("completed", completed(day) - last).remove("last").apply()
    }
    fun reset(day: LocalDate) {
        prefs.edit().putString("day", day.toString()).remove("completed").remove("last").apply()
    }
}
