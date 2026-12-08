package com.today.reminders

import org.json.JSONObject
import org.json.JSONArray
import java.time.LocalDate

internal object SharedCompletion {
    fun encode(day: LocalDate, ids: Set<String>) = JSONObject()
        .put("day", day.toString()).put("ids", JSONArray(ids.sorted()))
    fun read(payload: String?, day: LocalDate): Set<String> = runCatching {
        val completion = JSONObject(payload ?: return emptySet()).optJSONObject("completion") ?: return emptySet()
        if (completion.optString("day") != day.toString()) return emptySet()
        val ids = completion.optJSONArray("ids") ?: return emptySet()
        if (ids.length() > 10000) return emptySet()
        (0 until ids.length()).map {
            (ids.get(it) as? String)?.takeIf { id -> id.isNotBlank() && id.length <= 256 }
                ?: error("Invalid completion id")
        }.toSet()
    }.getOrDefault(emptySet())
}
