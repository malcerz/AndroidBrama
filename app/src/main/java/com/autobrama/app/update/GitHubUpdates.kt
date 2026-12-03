package com.autobrama.app.update

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

data class GitHubRelease(
    val version: String,
    val apkUrl: String,
    val sha256: String,
    val bytes: Long
)

/** Compare stable, numeric versionName tags such as 1.3.4 and v1.3.5. */
object ReleaseVersions {
    private val format = Regex("^v?[0-9]+(\\.[0-9]+){1,3}$")

    fun isNewer(latest: String, installed: String): Boolean {
        if (!format.matches(latest) || !format.matches(installed)) return false
        val l = latest.removePrefix("v").split('.').map { it.toLongOrNull() ?: return false }
        val c = installed.removePrefix("v").split('.').map { it.toLongOrNull() ?: return false }
        for (i in 0 until maxOf(l.size, c.size)) {
            val a = l.getOrElse(i) { 0L }
            val b = c.getOrElse(i) { 0L }
            if (a != b) return a > b
        }
        return false
    }
}

object GitHubUpdates {
    private const val LATEST =
        "https://api.github.com/repos/malcerz/AndroidBrama/releases/latest"
    private const val APK_LIMIT = 150L * 1024L * 1024L

    fun newestRelease(installed: String): GitHubRelease? {
        val conn = URL(LATEST).openConnection() as HttpsURLConnection
        conn.connectTimeout = 12_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "AndroidBrama-Updater")
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK)
                error("GitHub API: HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
            val tag = root.getString("tag_name")
            if (!ReleaseVersions.isNewer(tag, installed)) return null
            val version = tag.removePrefix("v")
            val requiredName = "AndroidBrama-v${version}.apk"
            val assets = root.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name") != requiredName) continue
                val url = a.getString("browser_download_url")
                val expected = "https://github.com/malcerz/AndroidBrama/releases/download/v${version}/${requiredName}"
                require(url == expected) { "Nieprawidłowy adres APK w wydaniu GitHub." }
                val digest = a.optString("digest")
                require(Regex("^sha256:[0-9a-fA-F]{64}$").matches(digest)) {
                    "Brak sumy SHA-256 dla wydania GitHub."
                }
                val bytes = a.getLong("size")
                require(bytes in 1..APK_LIMIT) { "Nieprawidłowy rozmiar pakietu APK." }
                return GitHubRelease(version, url, digest.substringAfter(':').lowercase(), bytes)
            }
            error("Wydanie GitHub nie zawiera podpisanego AndroidBrama-v${version}.apk")
        } finally {
            conn.disconnect()
        }
    }

    /** Download is user-initiated. Internal storage + SHA-256 prevent tampering. */
    fun download(context: Context, release: GitHubRelease, progress: (Int) -> Unit): File {
        val dir = File(context.cacheDir, "updates")
        check(dir.isDirectory || dir.mkdirs()) { "Nie można utworzyć katalogu aktualizacji." }
        val target = File(dir, "AndroidBrama-v${release.version}.apk")
        if (target.exists()) {
            if (target.length() == release.bytes && digest(target) == release.sha256) {
                progress(100)
                return target
            }
            target.delete()
        }

        val temp = File(dir, "pending.apk.part")
        temp.delete()
        val conn = URL(release.apkUrl).openConnection() as HttpsURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "AndroidBrama-Updater")
        try {
            check(conn.responseCode == HttpURLConnection.HTTP_OK) {
                "Nie udało się pobrać APK: HTTP ${conn.responseCode}"
            }
            var written = 0L
            val md = MessageDigest.getInstance("SHA-256")
            conn.inputStream.use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var n = input.read(buffer)
                    while (n >= 0) {
                        if (n > 0) {
                            written += n
                            check(written <= APK_LIMIT && written <= release.bytes) {
                                "Pakiet APK jest większy niż rozmiar podany na GitHub."
                            }
                            md.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                            progress((written * 100L / release.bytes).toInt().coerceIn(0, 100))
                        }
                        n = input.read(buffer)
                    }
                }
            }
            val sha = md.digest().joinToString("") { "%02x".format(it) }
            check(written == release.bytes && sha == release.sha256) {
                "Błąd weryfikacji APK (rozmiar lub SHA-256). Instalacja została zablokowana."
            }
            check(temp.renameTo(target)) { "Nie udało się zapisać zweryfikowanego APK." }
            progress(100)
            return target
        } finally {
            conn.disconnect()
            temp.delete()
        }
    }

    private fun digest(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { stream ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                md.update(buffer, 0, count)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
