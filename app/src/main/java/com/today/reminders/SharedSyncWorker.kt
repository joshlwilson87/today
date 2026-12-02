package com.today.reminders

import android.content.Context
import androidx.work.*
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestoreException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class SharedSyncWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val context = applicationContext
        val prefs = context.getSharedPreferences("shared_sync", Context.MODE_PRIVATE)
        val role = prefs.getString("role", null) ?: return Result.success()
        val household = prefs.getString("household", null) ?: return Result.failure()
        val cache = SharedBoardCache(context)
        try {
            val transport = SharedTransport.initialize(context,
                prefs.getString("projectId", "").orEmpty(),
                prefs.getString("applicationId", "").orEmpty(),
                prefs.getString("apiKey", "").orEmpty())
            if (transport.uid() != prefs.getString("uid", null) || transport.uid() == null) {
                if (role == "dashboard") { cache.invalidate(); TodayWidget.refresh(context) }
                return Result.failure()
            }
            when (role) {
                "owner" -> {
                    val payload = Store(context).exportSharedBoard()
                    val hash = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
                    if (hash != prefs.getString("publishedHash", null)) {
                        Tasks.await(transport.publish(household, payload), 30, TimeUnit.SECONDS)
                        prefs.edit().putString("publishedHash", hash).commit()
                    }
                }
                "dashboard" -> {
                    val remote = Tasks.await(transport.fetch(household), 30, TimeUnit.SECONDS)
                    if (remote != null) check(cache.accept(household, remote.revision, remote.payload)) else cache.invalidate()
                    TodayWidget.refresh(context)
                }
                else -> return Result.failure()
            }
            return Result.success()
        } catch (e: Exception) {
            val cause = generateSequence<Throwable>(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (cause?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED || cause?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED) {
                if (role == "dashboard") { cache.invalidate(); TodayWidget.refresh(context) }
                return Result.failure()
            }
            return Result.retry()
        }
    }

    companion object {
        private const val PERIODIC = "today-shared-periodic"
        private const val IMMEDIATE = "today-shared-immediate"
        private fun constraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val work = WorkManager.getInstance(context)
            work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SharedSyncWorker>(15, TimeUnit.MINUTES).setConstraints(constraints()).build())
            request(context)
        }

        fun request(context: Context) {
            if (!context.getSharedPreferences("shared_sync", Context.MODE_PRIVATE).contains("role")) return
            WorkManager.getInstance(context).enqueueUniqueWork(IMMEDIATE, ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<SharedSyncWorker>().setConstraints(constraints()).build())
        }

        fun cancel(context: Context) {
            val work = WorkManager.getInstance(context)
            work.cancelUniqueWork(PERIODIC)
            work.cancelUniqueWork(IMMEDIATE)
        }
    }
}
