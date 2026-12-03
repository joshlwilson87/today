package com.today.reminders

/** QR payload identifies a viewer only; it never grants access or contains credentials. */
internal object SharedPairing {
    private const val PREFIX = "today-viewer:v1:"
    fun encode(uid: String): String {
        require(validSharedId(uid))
        return PREFIX + uid
    }
    fun decode(value: String): String? {
        if (!value.startsWith(PREFIX)) return null
        return value.removePrefix(PREFIX).takeIf { validSharedId(it) }
    }
}
