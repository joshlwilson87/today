package com.today.reminders

import android.content.Context
import com.google.android.gms.tasks.Task
import java.util.UUID

class SharedSetup(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("shared_sync", Context.MODE_PRIVATE)
    private val cache = SharedBoardCache(app)

    data class Config(val projectId: String, val applicationId: String, val apiKey: String)
    data class Session(val config: Config, val household: String, val uid: String, val role: String, val token: String)

    fun role(): String? = prefs.getString("role", null)
    fun transport(config: Config) = SharedTransport.initialize(app, config.projectId, config.applicationId, config.apiKey)

    private fun savedConfig() = Config(prefs.getString("projectId", "").orEmpty(),
        prefs.getString("applicationId", "").orEmpty(), prefs.getString("apiKey", "").orEmpty())

    fun session(): Session? = synchronized(lock) {
        Session(savedConfig(), prefs.getString("household", null) ?: return@synchronized null,
            prefs.getString("uid", null) ?: return@synchronized null, role() ?: return@synchronized null,
            prefs.getString("token", "legacy").orEmpty())
    }

    fun <T> ifCurrent(session: Session, action: () -> T): T? = synchronized(lock) {
        if (session() == session) action() else null
    }

    fun enableOwner(config: Config, household: String, consent: Boolean): Task<Void> {
        require(consent)
        return enable(config, household, "owner", { it.createHousehold(household) }) { null }
    }

    fun reconnectOwner(config: Config, household: String, consent: Boolean): Task<Void?> {
        require(consent)
        return enable(config, household, "owner", { it.verifyOwner(household) }) { null }
    }

    fun enableDashboard(config: Config, household: String): Task<SharedTransport.RemoteBoard?> =
        enable(config, household, "dashboard", { it.fetch(household) }) { it }

    private fun <T> enable(config: Config, household: String, role: String, start: (SharedTransport) -> Task<T>,
        board: (T) -> SharedTransport.RemoteBoard?): Task<T> = synchronized(lock) {
        require(this.role() == null && validSharedId(household))
        val transport = transport(config)
        val uid = requireNotNull(transport.uid())
        val legacy = prefs.getBoolean("legacyFirebase", false) || (savedConfig() == config && !prefs.contains("token"))
        val attempt = ++generation
        start(transport).onSuccessTask { result ->
            synchronized(lock) {
                check(generation == attempt && this.role() == null && transport.uid() == uid)
                val switching = cache.isDashboard()
                try {
                    if (role == "dashboard") {
                        check(cache.selectHousehold(household))
                        board(result)?.let { check(cache.accept(household, it.revision, it.payload)) }
                        if (board(result) == null) cache.invalidate("Waiting for owner to publish")
                        check(cache.setDashboard(true))
                    }
                    check(prefs.edit().clear().putString("projectId", config.projectId)
                        .putString("applicationId", config.applicationId).putString("apiKey", config.apiKey)
                        .putString("household", household).putString("uid", uid).putString("role", role)
                        .putString("token", UUID.randomUUID().toString()).putBoolean("legacyFirebase", legacy).commit())
                    SharedSyncWorker.schedule(app)
                } catch (failure: Exception) {
                    prefs.edit().remove("role").remove("uid").remove("household").commit()
                    if (switching) cache.waitForHousehold() else cache.clear()
                    throw failure
                }
                runCatching { Board.refresh(app) }
            }
            com.google.android.gms.tasks.Tasks.forResult(result)
        }
    }

    fun switchHousehold(): String? = synchronized(lock) {
        val current = checkNotNull(session())
        check(current.role == "dashboard")
        val uid = transport(current.config).uid()?.takeIf { it == current.uid }
        generation++
        // Invalidate the old session before a listener or worker can write again.
        check(prefs.edit().remove("household").remove("role").remove("uid").commit())
        check(cache.waitForHousehold())
        SharedSyncWorker.cancel(app)
        Board.refresh(app)
        uid
    }

    fun disconnect() = synchronized(lock) {
        generation++
        val config = savedConfig()
        val transport = if (config.projectId.isNotBlank()) runCatching { transport(config) }.getOrNull() else null
        check(prefs.edit().clear().commit())
        check(cache.clear())
        transport?.signOut()
        SharedSyncWorker.cancel(app)
        Board.refresh(app)
    }

    private companion object {
        val lock = Any()
        var generation = 0L
    }
}
