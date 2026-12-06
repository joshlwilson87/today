package com.today.reminders

/** Select the largest readable layout that fits whole reminders, including wrapped lines. */
internal object WidgetFit {
    data class Result(val text: String, val sizeSp: Int, val compact: Boolean, val hidden: Int)
    fun choose(items: List<String>, preferred: Int, fits: (String, Int, Boolean) -> Boolean): Result {
        val all = items.joinToString("\n")
        for (compact in listOf(false, true)) {
            val min = if (compact) 12 else maxOf(12, preferred - 3)
            for (size in preferred downTo min) {
                if (fits(all, size, compact)) return Result(all, size, compact, 0)
            }
        }
        for (count in items.size - 1 downTo 0) {
            val hidden = items.size - count
            val text = (items.take(count) + "⚠ $hidden more — open Today").joinToString("\n")
            if (fits(text, 12, true)) return Result(text, 12, true, hidden)
        }
        return Result("⚠ ${items.size} reminders — open Today", 12, true, items.size)
    }
}
