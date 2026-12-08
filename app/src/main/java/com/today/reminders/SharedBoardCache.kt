package com.today.reminders

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

internal fun isSharedNetworkAvailable(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    return manager.getNetworkCapabilities(manager.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
}

/** Local cache only. Network transport and explicit dashboard selection are separate. */
class SharedBoardCache(context: Context) {
    private val store = Store(context)
    private val prefs = context.getSharedPreferences("shared_board_cache", Context.MODE_PRIVATE)

    data class Snapshot(val household: String, val revision: Long, val receivedAt: Long, val payload: String)

    fun isDashboard(): Boolean = synchronized(lock) { prefs.getBoolean("dashboard", false) }

    fun setDashboard(enabled: Boolean): Boolean = synchronized(lock) {
        if (enabled && prefs.getString("household", null) == null) return@synchronized false
        prefs.edit().putBoolean("dashboard", enabled).commit()
    }

    fun read(): Snapshot? = synchronized(lock) {
        val household = prefs.getString("household", null) ?: return@synchronized null
        val payload = prefs.getString("payload", null) ?: return@synchronized null
        val revision = prefs.getLong("revision", -1)
        if (revision < 0) return@synchronized null
        if (runCatching { store.decodeSharedBoard(payload) }.isFailure) return@synchronized null
        Snapshot(household, revision, prefs.getLong("receivedAt", 0), payload)
    }

    /** Call only after authenticated membership has been established. */
    fun selectHousehold(household: String): Boolean = synchronized(lock) {
        require(household.isNotBlank())
        if (prefs.getString("household", null) == household) return@synchronized true
        prefs.edit().clear().putBoolean("dashboard", true).putString("household", household).commit()
    }

    fun accept(household: String, revision: Long, payload: String): Boolean = synchronized(lock) {
        if (household != prefs.getString("household", null)) return@synchronized false
        if (revision < 0 || revision < prefs.getLong("revision", -1)) return@synchronized false
        if (revision == prefs.getLong("revision", -1) && payload != prefs.getString("payload", null)) return@synchronized false
        if (runCatching { store.decodeSharedBoard(payload) }.isFailure) return@synchronized false
        prefs.edit().putLong("revision", revision).putString("payload", payload)
            .putLong("receivedAt", System.currentTimeMillis()).remove("status").commit()
    }

    fun status(): String? = synchronized(lock) { prefs.getString("status", null) }

    fun markUnavailable() = synchronized(lock) {
        prefs.edit().putString("status", "Offline or temporarily unavailable").commit()
    }

    fun invalidate(status: String): Boolean = synchronized(lock) {
        prefs.edit().remove("payload").remove("revision").remove("receivedAt").putString("status", status).commit()
    }

    fun waitForHousehold(): Boolean = synchronized(lock) {
        prefs.edit().clear().putBoolean("dashboard", true)
            .putString("status", "Ready to connect to another household").commit()
    }

    fun clear(): Boolean = synchronized(lock) { prefs.edit().clear().commit() }

    private companion object { val lock = Any() }
}
