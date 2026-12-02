package com.today.reminders

import android.content.Context
import com.google.android.gms.tasks.Task

class SharedSetup(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("shared_sync", Context.MODE_PRIVATE)

    data class Config(val projectId: String, val applicationId: String, val apiKey: String)
    fun role(): String? = prefs.getString("role", null)
    fun household(): String? = prefs.getString("household", null)
    fun transport(config: Config) = SharedTransport.initialize(app, config.projectId, config.applicationId, config.apiKey)

    /** Invoke only after explicit consent to upload the entire reminder board. */
    fun enableOwner(config: Config, household: String, consent: Boolean): Task<Void> {
        require(consent && role() == null && household.isNotBlank())
        val transport = transport(config)
        val uid = requireNotNull(transport.uid())
        return transport.createHousehold(household).addOnSuccessListener {
            activate(config, household, uid, "owner")
        }
    }

    /** Requires an authenticated viewer and successful server-authorized board read. */
    fun enableDashboard(config: Config, household: String): Task<SharedTransport.RemoteBoard?> {
        require(role() == null && household.isNotBlank())
        val transport = transport(config)
        val uid = requireNotNull(transport.uid())
        return transport.fetch(household).addOnSuccessListener { board ->
            val cache = SharedBoardCache(app)
            check(cache.selectHousehold(household))
            if (board != null) check(cache.accept(household, board.revision, board.payload))
            check(cache.setDashboard(true))
            activate(config, household, uid, "dashboard")
            TodayWidget.refresh(app)
        }
    }

    private fun activate(config: Config, household: String, uid: String, role: String) {
        check(prefs.edit().clear().putString("projectId", config.projectId)
            .putString("applicationId", config.applicationId).putString("apiKey", config.apiKey)
            .putString("household", household).putString("uid", uid).putString("role", role).commit())
        SharedSyncWorker.schedule(app)
    }

    /** Local disconnect; remote membership must be revoked separately by owner. */
    fun disconnect() {
        SharedSyncWorker.cancel(app)
        val config = Config(prefs.getString("projectId", "").orEmpty(),
            prefs.getString("applicationId", "").orEmpty(), prefs.getString("apiKey", "").orEmpty())
        if (config.projectId.isNotBlank()) runCatching { transport(config).signOut() }
        check(prefs.edit().clear().commit())
        check(SharedBoardCache(app).clear())
        TodayWidget.refresh(app)
    }
}
