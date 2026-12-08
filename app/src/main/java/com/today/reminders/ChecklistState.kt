package com.today.reminders

import android.content.Context
import java.time.LocalDate

internal class ChecklistState(context: Context) {
    private val app = context.applicationContext
    private fun publish() {
        if (SharedSetup(app).role() == "owner") SharedSyncWorker.request(app)
    }
    private val prefs = context.getSharedPreferences("prototype_checklist", Context.MODE_PRIVATE)
    private fun ids(day: LocalDate, key: String): Set<String> =
        if (prefs.getString("day", null) == day.toString())
            prefs.getStringSet(key, emptySet())?.toSet().orEmpty()
        else emptySet()
    fun completed(day: LocalDate) = ids(day, "completed")
    fun pending(day: LocalDate) = ids(day, "pending")
    fun toggle(day: LocalDate, id: String) {
        if (id in completed(day)) {
            prefs.edit().putStringSet("completed", completed(day) - id).apply()
            publish()
            return
        }
        val previous = pending(day)
        prefs.edit().putString("day", day.toString())
            .putStringSet("completed", completed(day))
            .putStringSet("pending", if (id in previous) previous - id else previous + id).apply()
        publish()
    }
    fun advance(day: LocalDate) {
        val pending = pending(day)
        if (pending.isEmpty()) return
        prefs.edit().putStringSet("completed", completed(day) + pending).remove("pending").apply()
    }
    fun reset(day: LocalDate) {
        prefs.edit().putString("day", day.toString()).remove("completed").remove("pending").remove("last").apply()
        publish()
    }
}
