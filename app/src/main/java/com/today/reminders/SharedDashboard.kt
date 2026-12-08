package com.today.reminders

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SharedDashboard() {
    val context = LocalContext.current
    val cache = remember { SharedBoardCache(context) }
    val store = remember { Store(context) }
    var snapshot by remember { mutableStateOf(cache.read()) }
    var status by remember { mutableStateOf(cache.status()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var day by remember { mutableStateOf(LocalDate.now()) }
    var online by remember { mutableStateOf(isSharedNetworkAvailable(context)) }
    DisposableEffect(context) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val handler = Handler(Looper.getMainLooper())
        fun update() {
            val connected = isSharedNetworkAvailable(context)
            if (connected && !online) SharedSyncWorker.request(context)
            online = connected
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                handler.post { update() }
            }
            override fun onLost(network: Network) { handler.post { update() } }
        }
        manager.registerDefaultNetworkCallback(callback)
        onDispose {
            manager.unregisterNetworkCallback(callback)
            handler.removeCallbacksAndMessages(null)
        }
    }
    var settings by remember { mutableStateOf(false) }
    DisposableEffect(cache) {
        val prefs = context.getSharedPreferences("shared_board_cache", 0)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            snapshot = cache.read()
            status = cache.status()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val setup = remember(context) { SharedSetup(context) }
    var currentSession by remember(setup) { mutableStateOf(setup.session()) }
    DisposableEffect(setup) {
        val prefs = context.getSharedPreferences("shared_sync", 0)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            currentSession = setup.session()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        currentSession = setup.session()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    DisposableEffect(context, currentSession) {
        val session = currentSession
        var active = true
        val registration = if (session?.role == "dashboard") runCatching {
            val transport = setup.transport(session.config)
            check(transport.uid() == session.uid)
            transport.listen(session.household) { remote, error, confirmed ->
                if (active) setup.ifCurrent(session) {
                    if (transport.uid() != session.uid) cache.invalidate("Sign in again to reconnect")
                    else if (error != null) {
                        when (error.code) {
                            com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED,
                            com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                                cache.invalidate("Access lost. Contact the board owner.")
                            else -> cache.markUnavailable()
                        }
                    } else if (confirmed) {
                        if (remote == null) cache.invalidate("Waiting for owner to publish")
                        else if (remote.revision >= (cache.read()?.revision ?: -1L)) {
                            if (!cache.accept(session.household, remote.revision, remote.payload))
                                cache.invalidate("Shared board data is invalid")
                        }
                    }
                    TodayWidget.refresh(context)
                }
            }
        }.getOrNull() else null
        onDispose {
            active = false
            registration?.remove()
        }
    }
    LaunchedEffect(Unit) {
        SharedSyncWorker.request(context)
        while (true) {
            now = System.currentTimeMillis()
            day = LocalDate.now()
            delay(60_000L - now % 60_000L)
        }
    }
    val board = remember(snapshot) { snapshot?.let { runCatching { store.decodeSharedBoard(it.payload) }.getOrNull() } }
    val remoteDone = SharedCompletion.read(snapshot?.payload, day)
    val reminders = board?.let { (items, calendars) -> items.filter { it.visible(day, calendars) && it.id !in remoteDone } }.orEmpty()
    val stale = snapshot?.let { now - it.receivedAt > 3_600_000L || status != null || !online } == true
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("today.", style = MaterialTheme.typography.displayMedium.copy(fontFamily = FontFamily.Serif),
                color = MaterialTheme.colorScheme.primary)
            Text(day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = MaterialTheme.colorScheme.primary)
            Text("Shared Today", style = MaterialTheme.typography.titleLarge)
            Text(when {
                stale -> "Showing last synced reminders · " + (if (!online) "Offline" else status ?: "Sync overdue")
                status != null -> status.orEmpty()
                !online -> "Offline · waiting for shared reminders"
                snapshot == null -> "Waiting for shared reminders"
                else -> "Up to date"
            })
            Row {
                TextButton(onClick = { SharedSyncWorker.request(context) }) { Text("Refresh") }
                TextButton(onClick = { settings = true }) { Text("Connection settings") }
            }
            TextButton(onClick = { context.startActivity(android.content.Intent(context, UpdateActivity::class.java)) }) { Text("Check for updates") }
            if (board != null) {
                if (reminders.isEmpty()) Text("No reminders for today.")
                reminders.forEach { reminder ->
                    Card(Modifier.fillMaxWidth()) { Text(reminder.title, Modifier.padding(12.dp)) }
                }
                store.verse(day, reminders.isEmpty())?.let { Text(it) }
            }
        }
    }
    if (settings) SharedSettings { settings = false }
}
