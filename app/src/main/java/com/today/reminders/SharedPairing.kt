package com.today.reminders

/** QR payload identifies a viewer only; it never grants access or contains credentials. */
internal object SharedPairing {
    data class Request(val id: String, val viewerUid: String)
    private const val REQUEST_PREFIX = "today-viewer:v2:"
    private fun validRequestId(id: String) = id.matches(Regex("[a-f0-9]{32}"))
    fun newRequestId() = java.util.UUID.randomUUID().toString().replace("-", "")
    fun encodeRequest(request: Request): String {
        require(validRequestId(request.id) && validSharedId(request.viewerUid))
        return REQUEST_PREFIX + request.id + ":" + request.viewerUid
    }
    fun decodeRequest(value: String): Request? {
        if (!value.startsWith(REQUEST_PREFIX)) return null
        val parts = value.removePrefix(REQUEST_PREFIX).split(':')
        if (parts.size != 2 || !validRequestId(parts[0]) || !validSharedId(parts[1])) return null
        return Request(parts[0], parts[1])
    }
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
