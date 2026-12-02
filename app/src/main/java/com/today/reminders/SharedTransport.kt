package com.today.reminders

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source

/** Explicitly configured named Firebase app; no network initialization for local-only users. */
class SharedTransport private constructor(private val app: FirebaseApp) {
    private val auth = FirebaseAuth.getInstance(app)
    private val db = FirebaseFirestore.getInstance(app)

    fun signIn(email: String, password: String) = auth.signInWithEmailAndPassword(email, password)
    fun register(email: String, password: String) = auth.createUserWithEmailAndPassword(email, password)
    fun uid(): String? = auth.currentUser?.uid
    fun signOut() = auth.signOut()

    private fun household(id: String) = db.collection("households").document(id)
    private fun board(id: String) = household(id).collection("boards").document("current")

    fun createHousehold(id: String): Task<Void> {
        val owner = requireNotNull(uid())
        return household(id).set(mapOf("ownerUid" to owner))
    }

    fun approve(id: String, viewerUid: String): Task<Void> {
        requireNotNull(uid())
        return household(id).collection("viewers").document(viewerUid).set(mapOf("approved" to true))
    }

    fun revoke(id: String, viewerUid: String): Task<Void> {
        requireNotNull(uid())
        return household(id).collection("viewers").document(viewerUid).delete()
    }

    fun publish(id: String, payload: String): Task<Long> {
        requireNotNull(uid())
        require(payload.toByteArray(Charsets.UTF_8).size <= 125_000)
        val ref = board(id)
        return db.runTransaction { transaction ->
            val previous = transaction.get(ref)
            val revision = if (previous.exists()) requireNotNull(previous.getLong("revision")) + 1 else 0L
            transaction.set(ref, mapOf("revision" to revision, "payload" to payload, "updatedAt" to FieldValue.serverTimestamp()))
            revision
        }
    }

    data class RemoteBoard(val revision: Long, val payload: String)

    fun fetch(id: String): Task<RemoteBoard?> {
        requireNotNull(uid())
        return board(id).get(Source.SERVER).continueWith { task ->
            val doc = task.result
            if (!doc.exists()) null else RemoteBoard(requireNotNull(doc.getLong("revision")), requireNotNull(doc.getString("payload")))
        }
    }

    companion object {
        private const val NAME = "today-sharing"
        @Synchronized
        fun initialize(context: Context, projectId: String, applicationId: String, apiKey: String): SharedTransport {
            require(projectId.isNotBlank() && applicationId.isNotBlank() && apiKey.isNotBlank())
            val existing = FirebaseApp.getApps(context).firstOrNull { it.name == NAME }
            val app = existing ?: FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
                .setProjectId(projectId).setApplicationId(applicationId).setApiKey(apiKey).build(), NAME)
            require(app.options.projectId == projectId && app.options.applicationId == applicationId && app.options.apiKey == apiKey)
            return SharedTransport(app)
        }
    }
}
