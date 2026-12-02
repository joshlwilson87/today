package com.today.reminders

import android.content.Context
import androidx.work.*
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.concurrent.TimeUnit

class SharedSyncWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result = synchronized(syncLock) {
        if (isStopped) return@synchronized Result.success()
        val context = applicationContext
        val setup = SharedSetup(context)
        val session = setup.session() ?: return@synchronized Result.success()
        val cache = SharedBoardCache(context)
        fun dashboard(action: () -> Unit) {
            if (session.role == "dashboard") setup.ifCurrent(session) {
                action()
                TodayWidget.refresh(context)
            }
        }
        try {
            val transport = setup.transport(session.config)
            if (transport.uid() != session.uid) {
                dashboard { cache.invalidate("Sign in again to reconnect") }
                return@synchronized Result.failure()
            }
            when (session.role) {
                "owner" -> {
                    val store = Store(context)
                    // Read again inside every transaction attempt, including server conflict retries.
                    Tasks.await(transport.publish(session.household) {
                        checkNotNull(setup.ifCurrent(session) {
                            check(transport.uid() == session.uid)
                            store.exportSharedBoard().also { store.decodeSharedBoard(it) }
                        })
                    }, 60, TimeUnit.SECONDS)
                }
                "dashboard" -> {
                    val remote = Tasks.await(transport.fetch(session.household), 30, TimeUnit.SECONDS)
                    dashboard {
                        if (transport.uid() != session.uid) cache.invalidate("Sign in again to reconnect")
                        else if (remote == null) cache.invalidate("Waiting for owner to publish")
                        else if (remote.revision >= (cache.read()?.revision ?: -1L) &&
                            !cache.accept(session.household, remote.revision, remote.payload))
                            cache.invalidate("Shared board data is invalid")
                    }
                }
                else -> return@synchronized Result.failure()
            }
            Result.success()
        } catch (failure: Exception) {
            val causes = generateSequence<Throwable>(failure) { it.cause }.toList()
            val code = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code
            when {
                code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    code == FirebaseFirestoreException.Code.UNAUTHENTICATED -> {
                    dashboard { cache.invalidate("Access lost. Contact the board owner.") }
                    Result.failure()
                }
                causes.any { it is IllegalArgumentException || it is IllegalStateException } -> {
                    dashboard { cache.invalidate("Shared board data is invalid") }
                    Result.failure()
                }
                else -> {
                    dashboard { cache.markUnavailable() }
                    Result.retry()
                }
            }
        }
    }

    companion object {
        private val syncLock = Any()
        private const val PERIODIC = "today-shared-periodic"
        private const val IMMEDIATE = "today-shared-immediate"
        private fun constraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val work = WorkManager.getInstance(context)
            val periodic = PeriodicWorkRequestBuilder<SharedSyncWorker>(15, TimeUnit.MINUTES)
            if (SharedSetup(context).role() == "owner") periodic.setConstraints(constraints())
            work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, periodic.build())
            request(context)
        }

        fun request(context: Context) {
            val role = SharedSetup(context).role() ?: return
            val request = OneTimeWorkRequestBuilder<SharedSyncWorker>()
            if (role == "owner") request.setConstraints(constraints())
            WorkManager.getInstance(context).enqueueUniqueWork(IMMEDIATE, if (role == "owner") ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP, request.build())
        }

        fun cancel(context: Context) {
            val work = WorkManager.getInstance(context)
            work.cancelUniqueWork(PERIODIC)
            work.cancelUniqueWork(IMMEDIATE)
        }
    }
}
