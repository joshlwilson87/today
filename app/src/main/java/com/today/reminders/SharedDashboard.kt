package com.today.reminders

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
    LaunchedEffect(Unit) {
        SharedSyncWorker.request(context)
        while (true) {
            now = System.currentTimeMillis()
            day = LocalDate.now()
            delay(60_000L - now % 60_000L)
        }
    }
    val board = remember(snapshot) { snapshot?.let { runCatching { store.decodeSharedBoard(it.payload) }.getOrNull() } }
    val reminders = board?.let { (items, calendars) -> items.filter { it.visible(day, calendars) } }.orEmpty()
    val stale = snapshot?.let { now - it.receivedAt > 3_600_000L || status != null } == true
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("today.", style = MaterialTheme.typography.displayMedium.copy(fontFamily = FontFamily.Serif),
                color = MaterialTheme.colorScheme.primary)
            Text(day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = MaterialTheme.colorScheme.primary)
            Text("Shared Today", style = MaterialTheme.typography.titleLarge)
            Text(when {
                stale -> "Showing last synced reminders · " + (status ?: "Sync overdue")
                status != null -> status.orEmpty()
                snapshot == null -> "Waiting for shared reminders"
                else -> "Up to date"
            })
            Row {
                TextButton(onClick = { SharedSyncWorker.request(context) }) { Text("Refresh") }
                TextButton(onClick = { settings = true }) { Text("Connection settings") }
            }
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
