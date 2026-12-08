package com.today.reminders

import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.security.MessageDigest

object Updates {
    private const val ROOT = "https://github.com/joshlwilson87/today/releases/"
    private const val RELEASES = "https://api.github.com/repos/joshlwilson87/today/releases?per_page=30"
    private data class Source(val root: String, val apk: String)
    fun experimental(context: Context) = context.getSharedPreferences("today_updates", 0).getBoolean("experimental", false)
    fun setExperimental(context: Context, enabled: Boolean) {
        context.getSharedPreferences("today_updates", 0).edit().putBoolean("experimental", enabled).apply()
    }
    private fun source(context: Context): Source {
        if (!experimental(context)) return Source(ROOT + "latest/download/", "today.apk")
        val releases = org.json.JSONArray(String(read(RELEASES, 2*1024*1024), Charsets.UTF_8))
        var best = -1L
        var tag: String? = null
        for (i in 0 until releases.length()) {
            val release = releases.getJSONObject(i)
            val name = release.optString("tag_name")
            val number = Regex("checklist-trial-([0-9]+)").matchEntire(name)?.groupValues?.get(1)?.toLongOrNull() ?: continue
            if (!release.optBoolean("prerelease") || release.optBoolean("draft")) continue
            val assets = release.optJSONArray("assets") ?: continue
            val names = (0 until assets.length()).map { assets.getJSONObject(it).optString("name") }
            if ("update.json" in names && "today-candidate.apk" in names && number > best) {
                best = number
                tag = name
            }
        }
        return Source(ROOT + "download/" + requireNotNull(tag) + "/", "today-candidate.apk")
    }
    fun installedVersion(context: Context) = currentVersion(context)
    fun availableVersion(context: Context): Long {
        val source = source(context)
        return JSONObject(String(read(source.root + "update.json", 4096), Charsets.UTF_8)).getLong("versionCode")
    }
    private const val CHANNEL = "today_updates"
    fun schedule(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        if (scheduler.getPendingJob(7021) == null)
            scheduler.schedule(JobInfo.Builder(7021, ComponentName(context, UpdateJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(12*60*60*1000L)
                .setPersisted(true).build())
    }
    private fun read(address: String, limit: Int): ByteArray {
        var failure: java.io.IOException? = null
        for (attempt in 0..2) {
            try { return readOnce(address, limit) }
            catch (e: java.io.IOException) {
                if (e is javax.net.ssl.SSLException || Thread.currentThread().isInterrupted) throw e
                failure = e
                if (attempt < 2) Thread.sleep(500L * (attempt + 1))
            }
        }
        throw failure ?: java.io.IOException("Update download failed")
    }
    private fun readOnce(address: String, limit: Int): ByteArray {
        var url = URL(address)
        var connection: HttpURLConnection? = null
        for (hop in 0 until 6) {
            require(url.protocol == "https" && (url.host == "api.github.com" || url.host == "github.com" || url.host == "release-assets.githubusercontent.com" || url.host == "objects.githubusercontent.com")) { "Unexpected update host" }
            val next = url.openConnection() as HttpURLConnection
            next.instanceFollowRedirects = false
            next.setRequestProperty("User-Agent", "Today-Android-Updater")
            if (url.host == "api.github.com") next.setRequestProperty("Accept", "application/vnd.github+json")
            next.connectTimeout = 15000; next.readTimeout = 30000
            val status = try { next.responseCode } catch (e: Exception) { next.disconnect(); throw e }
            if (status in listOf(301, 302, 303, 307, 308)) {
                try { url = URL(url, next.getHeaderField("Location") ?: error("Missing redirect")) } finally { next.disconnect() }
            } else { connection = next; break }
        }
        val c = connection ?: error("Too many redirects")
        try {
            val status = c.responseCode
            if (status == 408 || status == 429 || status in 500..599) throw java.io.IOException("Temporary update server error: $status")
            require(status == 200)
            require(c.contentLengthLong <= limit)
            return c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16384)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(out.size() + n <= limit)
                    out.write(buffer, 0, n)
                }
                if (c.contentLengthLong >= 0 && out.size().toLong() != c.contentLengthLong) throw java.io.EOFException("Incomplete update download")
                out.toByteArray()
            }
        } finally { c.disconnect() }
    }
    private fun currentVersion(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        val current = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return current
    }
    fun available(context: Context): Boolean {
        return availableVersion(context) > currentVersion(context)
    }
    fun notifyAvailable(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Today updates", NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null); enableVibration(false)
        })
        val intent = PendingIntent.getActivity(context, 7021, Intent(context, UpdateActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(7021, Notification.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Today update available").setContentText("Tap when convenient to install.").setContentIntent(intent)
            .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
    }
    fun install(context: Context) {
        require(context.packageManager.canRequestPackageInstalls())
        val source = source(context)
        val manifest = JSONObject(String(read(source.root + "update.json", 4096), Charsets.UTF_8))
        require(manifest.getLong("versionCode") > currentVersion(context))
        val apk = read(source.root + source.apk, 64*1024*1024)
        val digest = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it.toInt() and 255) }
        require(digest.equals(manifest.getString("sha256"), true))
        // Verify package identity, version and signing certificate before opening an install session.
        val file = java.io.File.createTempFile("today-update-", ".apk", context.cacheDir)
        try {
            file.writeBytes(apk)
            @Suppress("DEPRECATION")
            val candidate = context.packageManager.getPackageArchiveInfo(file.absolutePath, android.content.pm.PackageManager.GET_SIGNATURES)
                ?: error("Invalid APK")
            @Suppress("DEPRECATION")
            val installed = context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
            require(candidate.packageName == context.packageName)
            @Suppress("DEPRECATION")
            val version = if (Build.VERSION.SDK_INT >= 28) candidate.longVersionCode else candidate.versionCode.toLong()
            require(version == manifest.getLong("versionCode") && version > currentVersion(context))
            @Suppress("DEPRECATION")
            val expected = installed.signatures?.toSet() ?: error("Missing installed signature")
            @Suppress("DEPRECATION")
            val actual = candidate.signatures?.toSet() ?: error("Missing update signature")
            require(expected.isNotEmpty() && actual == expected) { "Update signing key differs" }
        } finally { file.delete() }
        val installer = context.packageManager.packageInstaller
        require(installer.mySessions.none { it.appPackageName == context.packageName }) { "An update installation is already pending" }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, apk.size.toLong()).use { stream -> stream.write(apk); session.fsync(stream) }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val result = PendingIntent.getBroadcast(context, id, Intent(context, UpdateResult::class.java), flags)
                session.commit(result.intentSender)
            }
        } catch (e: Exception) { installer.abandonSession(id); throw e }
    }
}
class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread { runCatching { if (Updates.available(this)) Updates.notifyAvailable(this) }; jobFinished(params, false) }.start()
        return true
    }
    override fun onStopJob(params: JobParameters) = false
}
class UpdateResult : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirmation = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            confirmation?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            val message = when (status) {
                PackageInstaller.STATUS_FAILURE_ABORTED -> "Update cancelled. You can try again later."
                PackageInstaller.STATUS_FAILURE_BLOCKED -> "Android blocked this update. Review the security warning before continuing."
                PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough storage to install the update."
                PackageInstaller.STATUS_FAILURE_CONFLICT -> "Update conflicts with the installed app."
                else -> "Update not installed. Please try again."
            }
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}
class UpdateActivity : Activity() {
    private var working = false
    override fun onCreate(state: android.os.Bundle?) {
        super.onCreate(state)
        val installed = Updates.installedVersion(this)
        val version = android.widget.TextView(this).apply { text = "Installed build: $installed" }
        val label = android.widget.TextView(this).apply { text = "Choose an update channel." }
        val channel = android.widget.Switch(this).apply {
            text = "Personal trial updates"
            isChecked = Updates.experimental(this@UpdateActivity)
        }
        val description = android.widget.TextView(this).apply {
            text = "Stable updates are approved for everyday use. Personal trial updates are isolated checklist prototypes and are not distributed to the family update channel."
        }
        val check = android.widget.Button(this).apply { text = "Check for updates" }
        val button = android.widget.Button(this).apply { text = "Install update"; isEnabled = false }
        val content = android.widget.LinearLayout(this).apply {
            orientation = 1
            val p = (20 * resources.displayMetrics.density).toInt()
            setPadding(p,p,p,p)
            addView(version); addView(channel); addView(description); addView(label); addView(check); addView(button)
        }
        setContentView(android.widget.ScrollView(this).apply { addView(content) })
        fun busy(value: Boolean) {
            working = value
            check.isEnabled = !value
            channel.isEnabled = !value
            if (value) button.isEnabled = false
        }
        fun refresh() {
            if (working) return
            busy(true)
            val selected = if (Updates.experimental(this)) "Personal trial" else "Stable"
            label.text = "Checking $selected channel…"
            Thread {
                val result = runCatching { Updates.availableVersion(this) }
                runOnUiThread {
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    busy(false)
                    label.text = result.fold({ remote ->
                        when {
                            remote > installed -> "Update available: build $remote ($selected)."
                            remote == installed -> "Verified up to date: build $installed ($selected)."
                            else -> "Installed build $installed is newer than $selected build $remote. No downgrade offered."
                        }
                    }, { "Could not verify the latest build. Check your internet connection and try again." })
                    button.isEnabled = result.getOrNull()?.let { it > installed } == true
                }
            }.start()
        }
        channel.setOnCheckedChangeListener { _, enabled ->
            if (enabled) {
                AlertDialog.Builder(this).setTitle("Enable personal trial updates?")
                    .setMessage("Receive isolated checklist prototype builds for your own device. You can return to Stable at any time; downgrades are not offered.")
                    .setPositiveButton("Enable") { _, _ -> Updates.setExperimental(this, true); refresh() }
                    .setNegativeButton("Cancel") { _, _ -> channel.isChecked = false }
                    .setOnCancelListener { channel.isChecked = false }.show()
            } else {
                Updates.setExperimental(this, false)
                refresh()
            }
        }
        check.setOnClickListener { refresh() }
        button.setOnClickListener {
            if (working) return@setOnClickListener
            if (!packageManager.canRequestPackageInstalls()) {
                startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + packageName)))
                label.text = "Allow Today to install updates, then return and tap Install update."
            } else {
                busy(true)
                label.text = "Downloading and verifying update…"
                Thread {
                    val result = runCatching { Updates.install(this) }
                    runOnUiThread {
                        if (isDestroyed || isFinishing) return@runOnUiThread
                        busy(false)
                        label.text = if(result.isSuccess) "Confirm installation when prompted." else "Update could not be installed. Check whether an installation is already pending, then try again."
                        button.isEnabled = result.isFailure
                    }
                }.start()
            }
        }
        refresh()
    }
}
