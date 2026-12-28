package com.example.combatroad.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class GitHubReleaseInfo(
    val versionTag: String,
    val releaseName: String,
    val notes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val expectedSha256: String?,
    val buildNumber: Int? = null,
    val apkSizeBytes: Long = -1L,
    val publishedAtMillis: Long = 0L
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val message: String, val latestRelease: GitHubReleaseInfo? = null) : UpdateState
    data class Available(val release: GitHubReleaseInfo) : UpdateState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L,
        val inBackground: Boolean = false
    ) : UpdateState
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : UpdateState
    data class Error(val message: String, val release: GitHubReleaseInfo? = null) : UpdateState
}

/**
 * Checks public GitHub releases for tecwagnerti-hub/Racing over HTTPS every time the app opens,
 * supports semver tags (e.g. v0.5.3), GitHub Actions build tags (e.g. v0.5.2-build.35), and
 * published_at timestamps when local versionCode differs from workflow run_number.
 * Downloads the APK with HTTPS/host/redirect/size/ZIP/SHA-256 verification and launches
 * Android's official Package Installer via FileProvider.
 */
object GitHubUpdater {

    private const val TAG = "GitHubUpdater"
    private const val REPO_OWNER = "tecwagnerti-hub"
    private const val REPO_NAME = "Racing"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val ALL_RELEASES_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=10"
    private const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    private const val UPDATE_APK_NAME = "combatroad-update.apk"
    private const val MAX_APK_BYTES = 260L * 1024L * 1024L
    private const val MAX_REDIRECTS = 6
    private const val AUTO_CHECK_COOLDOWN_MS = 10_000L
    private const val PROGRESS_EMIT_INTERVAL_MS = 80L

    private const val PREFS_NAME = "combatroad_updater"
    private const val KEY_INSTALLED_VERSION = "installed_version_name"
    private const val KEY_INSTALLED_TAG = "installed_tag"
    private const val KEY_INSTALLED_BUILD = "installed_build"
    private const val KEY_PENDING_TAG = "pending_tag"
    private const val KEY_PENDING_BUILD = "pending_build"
    private const val KEY_PENDING_LAUNCH_UPDATE_TIME = "pending_launch_update_time"

    private val EXACT_ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com"
    )

    private val BUILD_TAG_REGEX = Regex("""(?i)(?:[-_. ]build[-_. ]|\(build\s+)(\d+)""")

    private val updaterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    @Volatile
    private var lastAutoCheckMs = 0L

    @Volatile
    private var needsScanOnNextResume = true

    @Volatile
    private var ignoredTagForSession: String? = null

    @Volatile
    private var waitingForInstallPermission = false

    @Volatile
    private var pendingApkFile: File? = null

    val currentVersionLabel: String
        get() = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    fun getReleasesPageUrl(): String = RELEASES_PAGE_URL

    fun getInstalledBuildLabel(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTag = prefs.getString(KEY_INSTALLED_TAG, null)
        return if (!savedTag.isNullOrBlank()) {
            "v${BuildConfig.VERSION_NAME} · $savedTag"
        } else {
            currentVersionLabel
        }
    }

    /**
     * Marks the app as having gone to background so the next app open scans GitHub again
     * and clears the per-session ignore decision.
     */
    fun onAppBackgrounded() {
        if (!waitingForInstallPermission) {
            needsScanOnNextResume = true
            ignoredTagForSession = null
        }
    }

    /**
     * Called on every app resume/open. Scans GitHub immediately whenever the app is opened
     * anew, while avoiding redundant checks during permission prompts or screen rotations.
     */
    fun checkOnAppOpen(context: Context) {
        if (!needsScanOnNextResume) return
        val now = System.currentTimeMillis()
        if (now - lastAutoCheckMs < AUTO_CHECK_COOLDOWN_MS) return
        val cur = _state.value
        if (cur is UpdateState.Downloading || cur is UpdateState.ReadyToInstall) return
        needsScanOnNextResume = false
        checkForUpdates(context, forceManual = false)
    }

    fun checkForUpdates(context: Context, forceManual: Boolean = false) {
        val current = _state.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        if (forceManual) {
            ignoredTagForSession = null
        }
        lastAutoCheckMs = System.currentTimeMillis()

        val appCtx = context.applicationContext
        updaterScope.launch {
            syncInstalledStateFromPackageManager(appCtx)
            _state.value = UpdateState.Checking
            Log.d(TAG, "Checking GitHub releases for $REPO_OWNER/$REPO_NAME (manual=$forceManual)")

            val result = fetchLatestRelease()
            when (result) {
                is FetchResult.NoRelease -> {
                    Log.d(TAG, "No published releases found.")
                    _state.value = if (forceManual) {
                        UpdateState.UpToDate("Nenhuma release com APK encontrada no GitHub ainda.")
                    } else {
                        UpdateState.Idle
                    }
                }
                is FetchResult.Failure -> {
                    Log.w(TAG, "Release check failed: ${result.message}")
                    _state.value = UpdateState.Error(result.message, release = null)
                }
                is FetchResult.Success -> {
                    val rel = result.release
                    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val installedTag = prefs.getString(KEY_INSTALLED_TAG, null).orEmpty()
                    val installedBuild = prefs.getInt(KEY_INSTALLED_BUILD, 0)
                    val lastUpdateTime = getLastUpdateTime(appCtx)
                    val newer = isNewerRelease(
                        release = rel,
                        localVersion = BuildConfig.VERSION_NAME,
                        localVersionCode = BuildConfig.VERSION_CODE,
                        installedTag = installedTag,
                        installedBuild = installedBuild,
                        packageLastUpdateTime = lastUpdateTime
                    )
                    Log.d(
                        TAG,
                        "Latest=${rel.versionTag} (build=${rel.buildNumber}, published=${rel.publishedAtMillis}), local=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), installedTag=$installedTag, installedBuild=$installedBuild, lastUpdate=$lastUpdateTime, newer=$newer"
                    )
                    if (newer) {
                        if (!forceManual && ignoredTagForSession.equals(rel.versionTag, ignoreCase = true)) {
                            _state.value = UpdateState.Idle
                        } else {
                            _state.value = UpdateState.Available(rel)
                        }
                    } else {
                        _state.value = UpdateState.UpToDate(
                            message = "Você já está na versão mais recente ($currentVersionLabel).",
                            latestRelease = rel
                        )
                    }
                }
            }
        }
    }

    fun ignoreRelease(release: GitHubReleaseInfo) {
        ignoredTagForSession = release.versionTag
        if (_state.value is UpdateState.Available) {
            _state.value = UpdateState.Idle
        }
    }

    fun startDownloadAndInstall(context: Context, release: GitHubReleaseInfo) {
        val current = _state.value
        if (current is UpdateState.Downloading) return

        val appCtx = context.applicationContext
        if (release.apkDownloadUrl == null || !isAllowedHttpsUrl(release.apkDownloadUrl)) {
            openReleaseInBrowser(appCtx, release.htmlUrl)
            return
        }

        updaterScope.launch {
            _state.value = UpdateState.Downloading(
                release = release,
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes,
                inBackground = false
            )
            var lastEmitMs = 0L
            val dlResult = downloadVerifiedApk(appCtx, release) { downloaded, total ->
                val now = System.currentTimeMillis()
                if (now - lastEmitMs < PROGRESS_EMIT_INTERVAL_MS && downloaded < total) {
                    return@downloadVerifiedApk
                }
                lastEmitMs = now
                val cur = _state.value
                val inBg = (cur as? UpdateState.Downloading)?.inBackground ?: false
                val prog = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                _state.value = UpdateState.Downloading(
                    release = release,
                    progress = prog,
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    inBackground = inBg
                )
            }
            when (dlResult) {
                is DownloadResult.Success -> {
                    pendingApkFile = dlResult.file
                    recordPendingInstall(appCtx, release)
                    _state.value = UpdateState.ReadyToInstall(release, dlResult.file)
                    if (!needsInstallPermission(appCtx)) {
                        withContext(Dispatchers.Main) {
                            launchApkInstaller(appCtx, dlResult.file)
                        }
                    }
                }
                is DownloadResult.Failure -> {
                    Log.w(TAG, "Download failed: ${dlResult.message}")
                    _state.value = UpdateState.Error(dlResult.message, release = release)
                }
            }
        }
    }

    fun moveDownloadToBackground() {
        val s = _state.value
        if (s is UpdateState.Downloading) {
            _state.value = s.copy(inBackground = true)
        }
    }

    fun bringDownloadToForeground() {
        val s = _state.value
        if (s is UpdateState.Downloading) {
            _state.value = s.copy(inBackground = false)
        }
    }

    fun dismissNotice() {
        val s = _state.value
        if (s is UpdateState.Available) {
            ignoredTagForSession = s.release.versionTag
            _state.value = UpdateState.Idle
        } else if (s is UpdateState.ReadyToInstall || s is UpdateState.UpToDate || s is UpdateState.Error) {
            _state.value = UpdateState.Idle
        }
    }

    fun resumePendingInstallIfAllowed(context: Context) {
        if (!waitingForInstallPermission) return
        val file = pendingApkFile ?: return
        if (!needsInstallPermission(context)) {
            waitingForInstallPermission = false
            launchApkInstaller(context, file)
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
        pendingApkFile = apkFile
        if (needsInstallPermission(context)) {
            waitingForInstallPermission = true
            openInstallPermissionSettings(context)
            return false
        }
        waitingForInstallPermission = false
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

    private fun getLastUpdateTime(context: Context): Long {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                ).lastUpdateTime
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
            }
        }.getOrDefault(0L)
    }

    private fun syncInstalledStateFromPackageManager(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedVersion = prefs.getString(KEY_INSTALLED_VERSION, null)
        if (savedVersion != null && savedVersion != BuildConfig.VERSION_NAME) {
            prefs.edit()
                .putString(KEY_INSTALLED_VERSION, BuildConfig.VERSION_NAME)
                .remove(KEY_INSTALLED_TAG)
                .remove(KEY_INSTALLED_BUILD)
                .remove(KEY_PENDING_TAG)
                .remove(KEY_PENDING_BUILD)
                .remove(KEY_PENDING_LAUNCH_UPDATE_TIME)
                .apply()
            return
        }
        val pendingTag = prefs.getString(KEY_PENDING_TAG, null)
        val pendingLaunchTime = prefs.getLong(KEY_PENDING_LAUNCH_UPDATE_TIME, 0L)
        val currentUpdateTime = getLastUpdateTime(context)
        if (!pendingTag.isNullOrBlank() && pendingLaunchTime > 0L && currentUpdateTime > pendingLaunchTime) {
            val pendingBuild = prefs.getInt(KEY_PENDING_BUILD, 0)
            prefs.edit()
                .putString(KEY_INSTALLED_VERSION, BuildConfig.VERSION_NAME)
                .putString(KEY_INSTALLED_TAG, pendingTag)
                .putInt(KEY_INSTALLED_BUILD, pendingBuild)
                .remove(KEY_PENDING_TAG)
                .remove(KEY_PENDING_BUILD)
                .remove(KEY_PENDING_LAUNCH_UPDATE_TIME)
                .apply()
        }
    }

    private fun recordPendingInstall(context: Context, release: GitHubReleaseInfo) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_INSTALLED_VERSION, BuildConfig.VERSION_NAME)
            .putString(KEY_PENDING_TAG, release.versionTag)
            .putInt(KEY_PENDING_BUILD, release.buildNumber ?: 0)
            .putLong(KEY_PENDING_LAUNCH_UPDATE_TIME, getLastUpdateTime(context))
            .apply()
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
            if (!url.protocol.equals("https", ignoreCase = true)) return@runCatching false
            val host = url.host.lowercase(Locale.ROOT)
            host in EXACT_ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
        }.getOrDefault(false)
    }

    private fun openSafeConnection(rawUrl: String, acceptHeader: String): HttpURLConnection? {
        var currentUrl = rawUrl
        repeat(MAX_REDIRECTS) {
            if (!isAllowedHttpsUrl(currentUrl)) {
                Log.w(TAG, "Blocked redirect/URL host: $currentUrl")
                return null
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                useCaches = false
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "CombatRoad-Android/${BuildConfig.VERSION_NAME}")
                if (URL(currentUrl).host.equals("api.github.com", ignoreCase = true)) {
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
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

    private fun parsePublishedAtMillis(raw: String): Long {
        if (raw.isBlank()) return 0L
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(raw.trim())?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun parseReleaseJson(json: JSONObject): GitHubReleaseInfo? {
        val tag = json.optString("tag_name", "").trim()
        if (tag.isEmpty()) return null
        val name = json.optString("name", tag).ifBlank { tag }
        val notes = json.optString("body", "").take(1200)
        val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL)
            .takeIf { isAllowedHttpsUrl(it) } ?: RELEASES_PAGE_URL
        val publishedAt = parsePublishedAtMillis(json.optString("published_at", ""))

        var apkUrl: String? = null
        var apkName: String? = null
        var sha256: String? = null
        var apkSize = -1L
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val aName = asset.optString("name", "")
                val dlUrl = asset.optString("browser_download_url", "")
                if (aName.endsWith(".apk", ignoreCase = true) && isAllowedHttpsUrl(dlUrl)) {
                    apkUrl = dlUrl
                    apkName = aName
                    apkSize = asset.optLong("size", -1L)
                    val digest = asset.optString("digest", "")
                    if (digest.startsWith("sha256:", ignoreCase = true)) {
                        sha256 = digest.substringAfter(":").trim().lowercase(Locale.ROOT)
                    }
                    break
                }
            }
        }
        return GitHubReleaseInfo(
            versionTag = tag,
            releaseName = name,
            notes = notes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            expectedSha256 = sha256,
            buildNumber = extractBuildNumber(tag, name),
            apkSizeBytes = apkSize,
            publishedAtMillis = publishedAt
        )
    }

    private fun fetchLatestRelease(): FetchResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = openSafeConnection(LATEST_RELEASE_API, "application/vnd.github+json")
                ?: return FetchResult.Failure("Endereço de atualização inválido ou bloqueado.")
            when (conn.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val rel = parseReleaseJson(JSONObject(body))
                        ?: return FetchResult.NoRelease
                    FetchResult.Success(rel)
                }
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    conn.disconnect()
                    conn = null
                    fetchFirstReleaseFromList()
                }
                HttpURLConnection.HTTP_FORBIDDEN -> {
                    FetchResult.Failure("Limite temporário de consultas do GitHub atingido (HTTP 403).")
                }
                else -> FetchResult.Failure("GitHub respondeu HTTP ${conn.responseCode}.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchLatestRelease error: ${e.javaClass.simpleName}: ${e.message}")
            FetchResult.Failure("Sem conexão para verificar atualizações no GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchFirstReleaseFromList(): FetchResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = openSafeConnection(ALL_RELEASES_API, "application/vnd.github+json")
                ?: return FetchResult.Failure("Endereço de releases inválido.")
            when (conn.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    // Prefer the newest non-draft release that includes an APK asset
                    var fallbackRelease: GitHubReleaseInfo? = null
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        if (obj.optBoolean("draft", false)) continue
                        val parsed = parseReleaseJson(obj) ?: continue
                        if (parsed.apkDownloadUrl != null) return FetchResult.Success(parsed)
                        if (fallbackRelease == null) fallbackRelease = parsed
                    }
                    if (fallbackRelease != null) FetchResult.Success(fallbackRelease) else FetchResult.NoRelease
                }
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    FetchResult.Failure("Repositório $REPO_OWNER/$REPO_NAME não acessível (privado ou sem Releases públicas, HTTP 404).")
                }
                HttpURLConnection.HTTP_FORBIDDEN -> FetchResult.Failure("Limite temporário do GitHub atingido (HTTP 403).")
                else -> FetchResult.Failure("GitHub respondeu HTTP ${conn.responseCode}.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchFirstReleaseFromList error: ${e.javaClass.simpleName}: ${e.message}")
            FetchResult.Failure("Sem conexão para verificar atualizações no GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun downloadVerifiedApk(
        context: Context,
        release: GitHubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): DownloadResult {
        val url = release.apkDownloadUrl ?: return DownloadResult.Failure("Nenhum APK anexado na release.")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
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
            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            if (totalBytes > MAX_APK_BYTES) {
                return DownloadResult.Failure("Arquivo de atualização excede o limite permitido.")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            val header = ByteArray(4)
            var headerFilled = 0
            var headerChecked = false

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (!headerChecked) {
                            val needed = 4 - headerFilled
                            val copy = minOf(needed, read)
                            System.arraycopy(buffer, 0, header, headerFilled, copy)
                            headerFilled += copy
                            if (headerFilled == 4) {
                                headerChecked = true
                                val isZip = header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
                                    header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
                                if (!isZip) {
                                    outFile.delete()
                                    return DownloadResult.Failure("O arquivo baixado não é um APK válido.")
                                }
                            }
                        }
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            outFile.delete()
                            return DownloadResult.Failure("Download cancelado: tamanho excessivo.")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        onProgress(downloaded, totalBytes)
                    }
                    output.flush()
                }
            }

            if (!headerChecked) {
                outFile.delete()
                return DownloadResult.Failure("Arquivo baixado está incompleto ou corrompido.")
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            val expected = release.expectedSha256
            if (!expected.isNullOrBlank() && !actualSha.equals(expected, ignoreCase = true)) {
                outFile.delete()
                return DownloadResult.Failure("Verificação de integridade SHA-256 falhou. Download descartado.")
            }

            onProgress(downloaded, downloaded)
            DownloadResult.Success(outFile)
        } catch (e: Exception) {
            Log.w(TAG, "downloadVerifiedApk error: ${e.javaClass.simpleName}: ${e.message}")
            runCatching { outFile.delete() }
            DownloadResult.Failure("Falha ao baixar atualização do GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    internal fun isNewerRelease(
        release: GitHubReleaseInfo,
        localVersion: String,
        localVersionCode: Int,
        installedTag: String,
        installedBuild: Int,
        packageLastUpdateTime: Long = 0L
    ): Boolean {
        if (installedTag.isNotBlank() && release.versionTag.equals(installedTag, ignoreCase = true)) {
            return false
        }
        val remoteParts = extractVersionParts(release.versionTag)
        val localParts = extractVersionParts(localVersion)
        if (remoteParts.isNotEmpty() && localParts.isNotEmpty()) {
            val len = maxOf(remoteParts.size, localParts.size)
            for (i in 0 until len) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r != l) return r > l
            }
        }
        val remoteBuild = release.buildNumber ?: extractBuildNumber(release.versionTag, release.releaseName)
        if (remoteBuild != null) {
            if (installedBuild > 0) {
                return remoteBuild > installedBuild
            }
            if (installedTag.isBlank() && release.publishedAtMillis > 0L && packageLastUpdateTime > 0L) {
                return release.publishedAtMillis > (packageLastUpdateTime + 60_000L)
            }
            return remoteBuild > localVersionCode
        }
        return false
    }

    private fun extractBuildNumber(tag: String, name: String): Int? {
        BUILD_TAG_REGEX.find(tag)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        BUILD_TAG_REGEX.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return null
    }

    private fun extractVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".").mapNotNull { it.trim().toIntOrNull() }
    }
}
