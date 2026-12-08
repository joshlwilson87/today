package com.today.reminders

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import java.security.MessageDigest

internal const val SHARED_PAYLOAD_LIMIT = 125_000
private val documentId = Regex("[A-Za-z0-9_-]{1,128}")
internal fun validSharedId(id: String) = documentId.matches(id) && !id.startsWith("__")

/** Explicitly configured named Firebase app; no network initialization for local-only users. */
class SharedTransport private constructor(private val app: FirebaseApp) {
    private val auth = FirebaseAuth.getInstance(app)
    private val db = FirebaseFirestore.getInstance(app)

    fun signIn(email: String, password: String) = auth.signInWithEmailAndPassword(email, password)
    fun register(email: String, password: String) = auth.createUserWithEmailAndPassword(email, password)
    fun uid(): String? = auth.currentUser?.uid
    fun signOut() = auth.signOut()

    private fun household(id: String) = db.collection("households").document(id.also { require(validSharedId(it)) })
    private fun viewer(id: String, uid: String) =
        household(id).collection("viewers").document(uid.also { require(validSharedId(it)) })
    private fun board(id: String) = household(id).collection("boards").document("current")

    fun createHousehold(id: String): Task<Void> {
        val owner = requireNotNull(uid())
        return household(id).set(mapOf("ownerUid" to owner))
    }

    fun verifyOwner(id: String): Task<Void?> {
        val owner = requireNotNull(uid())
        return household(id).get(Source.SERVER).continueWith { task ->
            check(task.result?.getString("ownerUid") == owner) { "This account does not own the board" }
            null
        }
    }

    fun approve(id: String, viewerUid: String): Task<Void> {
        requireNotNull(uid())
        return viewer(id, viewerUid).set(mapOf("approved" to true))
    }

    fun revoke(id: String, viewerUid: String): Task<Void> {
        requireNotNull(uid())
        return viewer(id, viewerUid).delete()
    }

    fun publish(id: String, payload: () -> String): Task<Long> {
        requireNotNull(uid())
        val ref = board(id)
        return db.runTransaction { transaction ->
            val previous = transaction.get(ref)
            val latest = payload()
            require(latest.toByteArray(Charsets.UTF_8).size <= SHARED_PAYLOAD_LIMIT)
            val revision = if (previous.exists()) requireNotNull(previous.getLong("revision")) else -1L
            if (previous.exists() && previous.getString("payload") == latest) revision
            else {
                transaction.set(ref, mapOf("revision" to revision + 1, "payload" to latest, "updatedAt" to FieldValue.serverTimestamp()))
                revision + 1
            }
        }
    }

    fun createPairingRequest(id: String): Task<Void> {
        require(id.matches(Regex("[a-f0-9]{32}")))
        val request = db.collection("pairingRequests").document(id)
        val viewerUid = requireNotNull(uid())
        return db.runTransaction<Void> { transaction ->
            transaction.set(request, mapOf("viewerUid" to viewerUid, "createdAt" to FieldValue.serverTimestamp()))
            null
        }
    }

    fun completePairingRequest(id: String, viewerUid: String, householdId: String): Task<Void?> {
        require(id.matches(Regex("[a-f0-9]{32}")))
        requireNotNull(uid())
        val request = db.collection("pairingRequests").document(id)
        return db.runTransaction { transaction ->
            val snapshot = transaction.get(request)
            check(snapshot.getString("viewerUid") == viewerUid)
            check(snapshot.getString("household") == null)
            transaction.set(viewer(householdId, viewerUid), mapOf("approved" to true))
            transaction.update(request, "household", householdId)
            null
        }
    }

    fun cancelPairingRequest(id: String): Task<Void> {
        require(id.matches(Regex("[a-f0-9]{32}")))
        requireNotNull(uid())
        val request = db.collection("pairingRequests").document(id)
        return db.runTransaction<Void> { transaction ->
            transaction.delete(request)
            null
        }
    }

    fun fetchPairingHousehold(id: String): Task<String?> {
        require(id.matches(Regex("[a-f0-9]{32}")))
        val viewerUid = requireNotNull(uid())
        return db.collection("pairingRequests").document(id).get(Source.SERVER).continueWith { task ->
            val snapshot = requireNotNull(task.result)
            check(snapshot.getString("viewerUid") == viewerUid)
            snapshot.getString("household")
        }
    }

    data class RemoteBoard(val revision: Long, val payload: String)

    fun fetch(id: String): Task<RemoteBoard?> {
        requireNotNull(uid())
        return board(id).get(Source.SERVER).continueWith { task ->
            val doc = task.result ?: error("Missing board response")
            if (!doc.exists()) null else RemoteBoard(doc.getLong("revision") ?: -1L, doc.getString("payload").orEmpty())
        }
    }

    fun listen(id: String, callback: (RemoteBoard?, FirebaseFirestoreException?, Boolean) -> Unit): com.google.firebase.firestore.ListenerRegistration {
        requireNotNull(uid())
        return board(id).addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { doc, error ->
            if (error != null) callback(null, error, false)
            else if (doc != null && !doc.metadata.isFromCache && !doc.metadata.hasPendingWrites()) {
                callback(if (doc.exists()) RemoteBoard(doc.getLong("revision") ?: -1L, doc.getString("payload").orEmpty()) else null, null, true)
            }
        }
    }

    companion object {
        private val configured = mutableSetOf<String>()
        @Synchronized
        fun initialize(context: Context, projectId: String, applicationId: String, apiKey: String): SharedTransport {
            require(projectId.isNotBlank() && applicationId.isNotBlank() && apiKey.isNotBlank())
            val identity = listOf(projectId, applicationId, apiKey).joinToString("\n")
            val hash = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray())
                .joinToString("") { "%02x".format(it) }
            val prefs = context.getSharedPreferences("shared_sync", Context.MODE_PRIVATE)
            val legacy = prefs.getString("projectId", null) == projectId &&
                prefs.getString("applicationId", null) == applicationId &&
                prefs.getString("apiKey", null) == apiKey &&
                (!prefs.contains("token") || prefs.getBoolean("legacyFirebase", false))
            val name = if (legacy) "today-sharing" else "today-sharing-memory-$hash"
            val existing = FirebaseApp.getApps(context).firstOrNull { it.name == name }
            val app = existing ?: FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
                .setProjectId(projectId).setApplicationId(applicationId).setApiKey(apiKey).build(), name)
            if (name !in configured) {
                val db = FirebaseFirestore.getInstance(app)
                if (legacy) db.clearPersistence().addOnFailureListener {
                    android.util.Log.w("SharedToday", "Could not clear the legacy Firestore cache", it)
                }
                db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
                configured.add(name)
            }
            return SharedTransport(app)
        }
    }
}
