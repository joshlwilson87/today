package com.today.reminders

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun SharedSettings(close: () -> Unit) {
    val context = LocalContext.current
    val setup = remember { SharedSetup(context) }
    val prefs = remember { context.getSharedPreferences("shared_sync", 0) }
    var project by remember { mutableStateOf(prefs.getString("projectId", "today-shared").orEmpty()) }
    var appId by remember { mutableStateOf(prefs.getString("applicationId", "1:39109733074:android:bab3c081584f28b353db0b").orEmpty()) }
    var key by remember { mutableStateOf(prefs.getString("apiKey", "AIzaSyCuWt4LYS1AHGtpLg-MEyf-60dkLQDzHuQ").orEmpty()) }
    var advanced by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var household by remember { mutableStateOf(prefs.getString("household", "").orEmpty()) }
    var ownerHousehold by remember { mutableStateOf<String?>(null) }
    var viewer by remember { mutableStateOf("") }
    var scannedRequest by remember { mutableStateOf<SharedPairing.Request?>(null) }
    var pairingId by remember { mutableStateOf<String?>(null) }
    var uid by remember { mutableStateOf(prefs.getString("uid", "").orEmpty()) }
    val dashboard = remember { SharedBoardCache(context) }
    var switching by remember { mutableStateOf(dashboard.isDashboard() && setup.role() == null) }
    var role by remember { mutableStateOf(setup.role()) }
    var consent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    fun config() = SharedSetup.Config(project.trim(), appId.trim(), key.trim())
    fun <T> runTask(action: () -> com.google.android.gms.tasks.Task<T>, success: () -> Unit) {
        busy = true
        status = ""
        try {
            action().addOnCompleteListener { task ->
                busy = false
                if (task.isSuccessful) {
                    runCatching(success).onFailure { status = "Setup could not be completed." }
                } else status = sharedFailure(task.exception)
            }
        } catch (e: Exception) { busy = false; status = sharedFailure(e) }
    }
    fun startPairing() {
        if (!isSharedNetworkAvailable(context)) {
            status = "Connect to the internet to generate a pairing code."
            return
        }
        val id = SharedPairing.newRequestId()
        runTask({ setup.transport(config()).createPairingRequest(id) }) {
            pairingId = id
            status = "Waiting for approval. This code lasts 10 minutes."
        }
    }
    LaunchedEffect(Unit) {
        if (role == null) uid = runCatching { setup.transport(config()).uid().orEmpty() }.getOrDefault("")
    }
    LaunchedEffect(pairingId, uid, role) {
        val id = pairingId ?: return@LaunchedEffect
        if (uid.isBlank() || role != null) return@LaunchedEffect
        val transport = setup.transport(config())
        val deadline = android.os.SystemClock.elapsedRealtime() + 600_000L
        while (pairingId == id && android.os.SystemClock.elapsedRealtime() < deadline) {
            if (!busy) {
                try {
                    val approvedHousehold = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.google.android.gms.tasks.Tasks.await(transport.fetchPairingHousehold(id), 10, java.util.concurrent.TimeUnit.SECONDS)
                    }
                    if (!busy && pairingId == id && approvedHousehold != null && validSharedId(approvedHousehold)) {
                        busy = true
                        try {
                            val activation = setup.enableDashboard(config(), approvedHousehold)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                com.google.android.gms.tasks.Tasks.await(activation)
                            }
                            household = approvedHousehold
                            pairingId = null
                            switching = false
                            role = setup.role()
                            status = "Dashboard connected."
                            transport.cancelPairingRequest(id)
                            return@LaunchedEffect
                        } finally {
                            busy = false
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = if (!isSharedNetworkAvailable(context)) "Offline. Reconnect before the code expires." else sharedFailure(e)
                }
            }
            kotlinx.coroutines.delay(3000)
        }
        while (busy && pairingId == id) kotlinx.coroutines.delay(200)
        if (pairingId == id) {
            pairingId = null
            status = "Pairing expired. Generate another code."
        }
    }
    AlertDialog(onDismissRequest = { if (!busy && pairingId == null) close() }, title = { Text("Shared Today") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (switching) Text("Connect this display to another household.")
            if (role == null) {
                TextButton(onClick = { advanced = !advanced }, enabled = !busy && uid.isBlank()) { Text(if (advanced) "Hide connection settings" else "Advanced connection settings") }
                if (advanced) {
                OutlinedTextField(project, { project = it }, label = { Text("Firebase project ID") }, enabled = !busy && uid.isBlank())
                OutlinedTextField(appId, { appId = it }, label = { Text("Firebase app ID") }, enabled = !busy && uid.isBlank())
                OutlinedTextField(key, { key = it }, label = { Text("Firebase API key") }, enabled = !busy && uid.isBlank())
                }
                if (uid.isBlank()) {
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, enabled = !busy)
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), enabled = !busy)
                Row {
                    TextButton(enabled = !busy && pairingId == null, onClick = { runTask({ setup.transport(config()).signIn(email.trim(), password) }) { uid = setup.transport(config()).uid().orEmpty(); password = "" } }) { Text("Sign in") }
                    TextButton(enabled = !busy && pairingId == null, onClick = { runTask({ setup.transport(config()).register(email.trim(), password) }) { uid = setup.transport(config()).uid().orEmpty(); password = "" } }) { Text("Create account") }
                }
                }
                if (uid.isNotBlank()) {
                    if (pairingId == null) {
                        Button(enabled = !busy, onClick = { startPairing() }) {
                            Text(if (switching) "Generate pairing QR code" else "Connect this family display")
                        }
                    } else {
                        pairingId?.let { id -> PairingQrImage(SharedPairing.encodeRequest(SharedPairing.Request(id, uid))) }
                        Text("Scan this code from the owner's phone and approve. This display will connect automatically.")
                        TextButton(enabled = !busy, onClick = {
                            val id = pairingId
                            if (id != null && isSharedNetworkAvailable(context)) {
                                runTask({ setup.transport(config()).cancelPairingRequest(id) }) {
                                    pairingId = null
                                    status = "Pairing cancelled. An approval already granted can be revoked by the owner."
                                }
                            } else {
                                pairingId = null
                                status = "Pairing stopped on this display. The offline code expires within 10 minutes."
                            }
                        }) { Text("Cancel pairing") }
                    }
                    if (pairingId == null) {
                        TextButton(enabled = !busy, onClick = { manual = !manual }) { Text(if (manual) "Hide manual pairing" else "Manual pairing options") }
                    }
                    if (manual && pairingId == null) {
                        SelectionContainerText("Account ID: " + uid)
                        ViewerPairingQr(uid)
                        OutlinedTextField(household, { household = it }, label = { Text("Household ID") }, enabled = !busy)
                    }
                    TextButton(enabled = !busy && pairingId == null, onClick = {
                        runCatching { setup.transport(config()).signOut() }.onSuccess {
                            uid = ""; pairingId = null; consent = false; ownerHousehold = null
                        }.onFailure { status = "Check configuration and sign-in." }
                    }) { Text("Sign out") }
                    if (!switching) {
                    Row { Checkbox(consent, { consent = it }, enabled = !busy); Text("Share all reminders and school calendars with approved viewers.") }
                    Button(enabled = consent && !busy && pairingId == null, onClick = {
                        val id = ownerHousehold ?: java.util.UUID.randomUUID().toString().also { ownerHousehold = it }
                        runTask({ setup.enableOwner(config(), id, consent) }) { household = id; role = setup.role() }
                    }) { Text("Share reminders from this phone") }
                    if (manual) TextButton(enabled = consent && !busy && pairingId == null && validSharedId(household.trim()), onClick = {
                        household = household.trim()
                        runTask({ setup.reconnectOwner(config(), household, consent) }) { role = setup.role() }
                    }) { Text("Reconnect as owner") }
                    }
                    if (manual) Button(enabled = !busy && pairingId == null && validSharedId(household.trim()), onClick = {
                        runTask({ setup.enableDashboard(config(), household.trim()) }) { role = setup.role() }
                    }) { Text("Connect as dashboard") }
                }
            } else {
                Text(if (role == "owner") "Sharing enabled" else "Dashboard connected")
                TextButton(onClick = { manual = !manual }, enabled = !busy) { Text(if (manual) "Hide technical details" else "Manual connection options") }
                if (manual) SelectionContainerText("Household ID: " + household)
                if (manual && role == "dashboard" && uid.isNotBlank()) ViewerPairingQr(uid)
                if (role == "owner") {
                    if (manual) OutlinedTextField(viewer, { viewer = it; scannedRequest = null }, label = { Text("Viewer account ID") }, enabled = !busy)
                    TextButton(enabled = !busy, onClick = {
                        runCatching {
                            com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context).startScan()
                                .addOnSuccessListener { barcode ->
                                    val raw = barcode.rawValue.orEmpty()
                                    scannedRequest = SharedPairing.decodeRequest(raw)
                                    val decoded = scannedRequest?.viewerUid ?: SharedPairing.decode(raw)
                                    if (decoded != null) { viewer = decoded; status = "Viewer scanned. Tap Approve display to grant access." }
                                    else { viewer = ""; status = "Not a Today viewer code." }
                                }.addOnFailureListener { status = "Scanner unavailable. Enter the viewer ID manually." }
                        }.onFailure { status = "Scanner unavailable. Enter the viewer ID manually." }
                    }) { Text("Scan family display QR") }
                    TextButton(enabled = !busy && viewer.isNotBlank(), onClick = {
                        val request = scannedRequest
                        if (request != null) {
                            runTask({ setup.transport(config()).completePairingRequest(request.id, request.viewerUid, household) }) {
                                scannedRequest = null; status = "Viewer approved. The display can now connect."
                            }
                        } else runTask({ setup.transport(config()).approve(household, viewer.trim()) }) { status = "Viewer approved." }
                    }) { Text("Approve display") }
                    if (manual) TextButton(enabled = !busy && viewer.isNotBlank(), onClick = {
                        runTask({ setup.transport(config()).revoke(household, viewer.trim()) }) { status = "Viewer revoked." }
                    }) { Text("Revoke display access") }
                }
                TextButton(enabled = !busy, onClick = { SharedSyncWorker.request(context); status = "Sync requested." }) { Text("Sync now") }
                if (role == "dashboard") Button(enabled = !busy, onClick = {
                    runCatching { setup.switchHousehold() }.onSuccess {
                        uid = it.orEmpty()
                        role = null
                        household = ""
                        switching = true
                        manual = false
                        status = if (uid.isBlank()) "Sign in to your display account." else ""
                    }.onFailure { status = "Could not switch household." }
                }) { Text("Switch household") }
                if (role == "owner" || manual) TextButton(enabled = !busy, onClick = {
                    runCatching { setup.disconnect() }.onSuccess {
                        role = null; uid = ""; status = "Disconnected locally."
                    }.onFailure { status = "Disconnect failed." }
                }) { Text(if (role == "dashboard") "Disconnect and sign out" else "Stop sharing from this phone") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (status.isNotBlank()) Text(status)
        } }, confirmButton = { TextButton(enabled = !busy && pairingId == null, onClick = close) { Text("Done") } })
}

@Composable
private fun SelectionContainerText(value: String) {
    androidx.compose.foundation.text.selection.SelectionContainer { Text(value) }
}

// Show only stable error identifiers, never raw exception messages or credentials.
private fun sharedFailure(error: Throwable?): String {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val auth = chain.filterIsInstance<com.google.firebase.auth.FirebaseAuthException>().firstOrNull()
    val firestore = chain.filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>().firstOrNull()
    val code = auth?.errorCode ?: firestore?.code?.name ?: chain.lastOrNull()?.javaClass?.simpleName ?: "UNKNOWN"
    return "Request failed ($code). " + when (code) {
        "ERROR_NETWORK_REQUEST_FAILED", "FirebaseNetworkException", "UNAVAILABLE" -> "Check internet access and automatic date/time."
        "ERROR_INVALID_API_KEY", "ERROR_APP_NOT_AUTHORIZED" -> "Check Firebase configuration and API restrictions."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "This account already exists. Use Sign in."
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> "Check email and password."
        "ERROR_WEAK_PASSWORD" -> "Choose a stronger password."
        "PERMISSION_DENIED" -> "This code may have expired or the pairing rules may need updating. Generate a new code, or use manual pairing."
        else -> "Report this code for troubleshooting."
    }
}

@Composable
private fun ViewerPairingQr(uid: String) {
    var visible by remember(uid) { mutableStateOf(false) }
    TextButton(onClick = { visible = !visible }) { Text(if (visible) "Hide pairing QR" else "Show pairing QR") }
    if (visible) {
        PairingQrImage(SharedPairing.encode(uid))
        Text("Scan from the owner's Shared Today settings, then approve the viewer.")
    }
}

@Composable
private fun PairingQrImage(payload: String) {
    val bitmap = remember(payload) {
        runCatching {
            val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
                payload, com.google.zxing.BarcodeFormat.QR_CODE, 512, 512)
            android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888).apply {
                val pixels = IntArray(512 * 512) { i ->
                    if (matrix[i % 512, i / 512]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                }
                setPixels(pixels, 0, 512, 0, 0, 512, 512)
            }
        }.getOrNull()
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap.asImageBitmap(), contentDescription = "Viewer pairing QR code",
            modifier = Modifier.size(220.dp))
    } else Text("QR unavailable. Use manual pairing.")
}
