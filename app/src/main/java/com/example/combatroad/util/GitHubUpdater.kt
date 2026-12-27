package com.example.combatroad.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class GitHubReleaseInfo(
    val versionTag: String,
    val releaseName: String,
    val notes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val expectedSha256: String?
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val message: String) : UpdateState
    data class Available(val release: GitHubReleaseInfo) : UpdateState
    data class Downloading(val release: GitHubReleaseInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : UpdateState
    data class Error(val message: String) : UpdateState
}

/**
 * Checks public GitHub releases for tecwagnerti-hub/Racing over HTTPS, automatically downloads
 * newer APKs into the app's private cache with strict host allowlisting, redirect verification,
 * APK header validation, and SHA-256 verification (when provided by GitHub), then hands off
 * installation to Android's standard Package Installer via FileProvider.
 */
object GitHubUpdater {

    private const val REPO_OWNER = "tecwagnerti-hub"
    private const val REPO_NAME = "Racing"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    private const val UPDATE_APK_NAME = "combatroad-update.apk"
    private const val MAX_APK_BYTES = 260L * 1024L * 1024L
    private const val MAX_REDIRECTS = 5

    private val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    @Volatile
    private var autoCheckTriggered = false

    val currentVersionLabel: String
        get() = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    fun getReleasesPageUrl(): String = RELEASES_PAGE_URL

    suspend fun checkAndAutoDownload(context: Context, forceManual: Boolean = false) {
        if (!forceManual && autoCheckTriggered) return
        autoCheckTriggered = true

        val currentState = _state.value
        if (currentState is UpdateState.Checking || currentState is UpdateState.Downloading) return

        _state.value = UpdateState.Checking
        val result = withContext(Dispatchers.IO) {
            fetchLatestRelease()
        }

        when (result) {
            is FetchResult.NoRelease -> {
                _state.value = UpdateState.UpToDate("Nenhuma release publicada no GitHub ainda.")
            }
            is FetchResult.Failure -> {
                _state.value = if (forceManual) {
                    UpdateState.Error(result.message)
                } else {
                    UpdateState.Idle
                }
            }
            is FetchResult.Success -> {
                val rel = result.release
                if (!isNewerVersion(rel.versionTag, BuildConfig.VERSION_NAME)) {
                    _state.value = UpdateState.UpToDate("Você já está na versão mais recente ($currentVersionLabel).")
                    return
                }
                if (rel.apkDownloadUrl != null && isAllowedHttpsUrl(rel.apkDownloadUrl)) {
                    _state.value = UpdateState.Downloading(rel, 0f)
                    val dlResult = withContext(Dispatchers.IO) {
                        downloadVerifiedApk(context.applicationContext, rel) { progress ->
                            _state.value = UpdateState.Downloading(rel, progress)
                        }
                    }
                    when (dlResult) {
                        is DownloadResult.Success -> {
                            _state.value = UpdateState.ReadyToInstall(rel, dlResult.file)
                        }
                        is DownloadResult.Failure -> {
                            _state.value = UpdateState.Error(dlResult.message)
                        }
                    }
                } else {
                    _state.value = UpdateState.Available(rel)
                }
            }
        }
    }

    fun dismissNotice() {
        val s = _state.value
        if (s is UpdateState.ReadyToInstall || s is UpdateState.Available || s is UpdateState.UpToDate || s is UpdateState.Error) {
            _state.value = UpdateState.Idle
        }
    }

    fun needsInstallPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        val updatesDir = File(context.cacheDir, "updates")
        if (!apkFile.exists()) {
            _state.value = UpdateState.Error("Arquivo de atualização não encontrado.")
            return false
        }
        val canonicalDir = updatesDir.canonicalPath + File.separator
        if (!apkFile.canonicalPath.startsWith(canonicalDir)) {
            _state.value = UpdateState.Error("Caminho de atualização inválido.")
            return false
        }
        if (needsInstallPermission(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            _state.value = UpdateState.Error("Não foi possível abrir o instalador do Android.")
            false
        }
    }

    fun openReleaseInBrowser(context: Context, rawUrl: String) {
        val safeUrl = if (isAllowedHttpsUrl(rawUrl)) rawUrl else RELEASES_PAGE_URL
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private sealed interface FetchResult {
        data class Success(val release: GitHubReleaseInfo) : FetchResult
        data object NoRelease : FetchResult
        data class Failure(val message: String) : FetchResult
    }

    private sealed interface DownloadResult {
        data class Success(val file: File) : DownloadResult
        data class Failure(val message: String) : DownloadResult
    }

    private fun isAllowedHttpsUrl(rawUrl: String): Boolean {
        return runCatching {
            val url = URL(rawUrl)
            url.protocol.equals("https", ignoreCase = true) &&
                url.host.lowercase() in ALLOWED_HOSTS
        }.getOrDefault(false)
    }

    private fun openSafeConnection(rawUrl: String, acceptHeader: String): HttpURLConnection? {
        var currentUrl = rawUrl
        repeat(MAX_REDIRECTS) {
            if (!isAllowedHttpsUrl(currentUrl)) return null
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 8000
                readTimeout = 15000
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "CombatRoad-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) return null
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                return conn
            }
        }
        return null
    }

    private fun fetchLatestRelease(): FetchResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = openSafeConnection(LATEST_RELEASE_API, "application/vnd.github+json")
                ?: return FetchResult.Failure("Endereço de atualização inválido ou bloqueado.")
            when (conn.responseCode) {
                HttpURLConnection.HTTP_NOT_FOUND -> FetchResult.NoRelease
                HttpURLConnection.HTTP_OK -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", "").trim()
                    if (tag.isEmpty()) return FetchResult.NoRelease
                    val name = json.optString("name", tag).ifBlank { tag }
                    val notes = json.optString("body", "").take(1200)
                    val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL)
                        .takeIf { isAllowedHttpsUrl(it) } ?: RELEASES_PAGE_URL

                    var apkUrl: String? = null
                    var apkName: String? = null
                    var sha256: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val aName = asset.optString("name", "")
                            val dlUrl = asset.optString("browser_download_url", "")
                            if (aName.endsWith(".apk", ignoreCase = true) && isAllowedHttpsUrl(dlUrl)) {
                                apkUrl = dlUrl
                                apkName = aName
                                val digest = asset.optString("digest", "")
                                if (digest.startsWith("sha256:", ignoreCase = true)) {
                                    sha256 = digest.substringAfter(":").trim().lowercase()
                                }
                                break
                            }
                        }
                    }
                    FetchResult.Success(
                        GitHubReleaseInfo(
                            versionTag = tag,
                            releaseName = name,
                            notes = notes,
                            htmlUrl = htmlUrl,
                            apkDownloadUrl = apkUrl,
                            apkFileName = apkName,
                            expectedSha256 = sha256
                        )
                    )
                }
                else -> FetchResult.Failure("GitHub respondeu HTTP ${conn.responseCode}.")
            }
        } catch (_: Exception) {
            FetchResult.Failure("Sem conexão para verificar atualizações no GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun downloadVerifiedApk(
        context: Context,
        release: GitHubReleaseInfo,
        onProgress: (Float) -> Unit
    ): DownloadResult {
        val url = release.apkDownloadUrl ?: return DownloadResult.Failure("Nenhum APK anexado na release.")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous downloads safely
        updatesDir.listFiles()?.forEach { f ->
            if (f.canonicalPath.startsWith(updatesDir.canonicalPath + File.separator)) {
                runCatching { f.delete() }
            }
        }
        val outFile = File(updatesDir, UPDATE_APK_NAME)
        val canonicalBase = updatesDir.canonicalPath + File.separator
        if (!outFile.canonicalPath.startsWith(canonicalBase)) {
            return DownloadResult.Failure("Destino de download inválido.")
        }

        var conn: HttpURLConnection? = null
        return try {
            conn = openSafeConnection(url, "application/octet-stream")
                ?: return DownloadResult.Failure("Falha ao conectar no servidor do GitHub.")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                return DownloadResult.Failure("Erro ao baixar APK (HTTP ${conn.responseCode}).")
            }
            val totalBytes = conn.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                return DownloadResult.Failure("Arquivo de atualização excede o limite permitido.")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var firstBytesRead = false
            val header = ByteArray(4)

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (!firstBytesRead && read >= 4) {
                            System.arraycopy(buffer, 0, header, 0, 4)
                            firstBytesRead = true
                            // Reject non-ZIP/APK responses (e.g. HTML error pages)
                            val isZip = header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
                                header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
                            if (!isZip) {
                                outFile.delete()
                                return DownloadResult.Failure("O arquivo baixado não é um APK válido.")
                            }
                        }
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            outFile.delete()
                            return DownloadResult.Failure("Download cancelado: tamanho excessivo.")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        if (totalBytes > 0) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            val expected = release.expectedSha256
            if (!expected.isNullOrBlank() && !actualSha.equals(expected, ignoreCase = true)) {
                outFile.delete()
                return DownloadResult.Failure("Verificação de integridade SHA-256 falhou. Download descartado.")
            }

            onProgress(1f)
            DownloadResult.Success(outFile)
        } catch (_: Exception) {
            runCatching { outFile.delete() }
            DownloadResult.Failure("Falha ao baixar atualização do GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    internal fun isNewerVersion(remoteTag: String, localVersion: String): Boolean {
        val remoteParts = extractVersionParts(remoteTag)
        val localParts = extractVersionParts(localVersion)
        if (remoteParts.isEmpty() || localParts.isEmpty()) return false
        val len = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until len) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun extractVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".").mapNotNull { it.trim().toIntOrNull() }
    }
}
