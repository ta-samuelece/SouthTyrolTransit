package org.southtyrol.transit.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.southtyrol.transit.BuildConfig
import org.southtyrol.transit.whatsnew.WhatsNew
import org.southtyrol.transit.whatsnew.WhatsNewParser
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** A published release that carries an installable APK. */
data class AppRelease(
    val version: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String,
    val apkSize: Long,
    val preview: Boolean = false,
    val published: Instant? = null,
    /** Where this release's cards and translated notes are; null on releases published without them. */
    val whatsNewUrl: String? = null,
    /** Those cards and notes once fetched; stays null if that failed, and the sheet shows [notes] instead. */
    val whatsNew: WhatsNew? = null,
)

enum class UpdateError { NETWORK, NO_APK, DOWNLOAD, WRONG_PACKAGE, NOT_NEWER, SIGNATURE }

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val checkedAt: Instant) : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val bytes: Long, val total: Long) : UpdateState
    data class Ready(val release: AppRelease, val file: File) : UpdateState
    data class Failed(val error: UpdateError, val release: AppRelease?) : UpdateState
}

/** The release this state is about, if any. */
val UpdateState.release: AppRelease?
    get() = when (this) {
        is UpdateState.Available -> release
        is UpdateState.Downloading -> release
        is UpdateState.Ready -> release
        is UpdateState.Failed -> release
        else -> null
    }

/**
 * Whether the app-wide sheet shows. A running download always does; everything else stays closed once the
 * user chose "Later" and the version they skipped is not offered again.
 */
internal fun shouldPrompt(state: UpdateState, dismissed: Boolean, skippedVersion: String): Boolean = when (state) {
    is UpdateState.Available -> !dismissed && state.release.version != skippedVersion
    is UpdateState.Downloading -> true
    is UpdateState.Ready -> !dismissed
    is UpdateState.Failed -> !dismissed && state.release != null
    else -> false
}

/**
 * Release versions like "v1.2.0" or "1.10.0-preview.2": numeric parts compare numerically, a suffix
 * (pre-release) ranks below the plain version, and suffix parts compare numerically where they are
 * numbers ("preview.10" is newer than "preview.9").
 */
object Versions {
    fun clean(tag: String): String = tag.trim().removePrefix("v").removePrefix("V")

    fun compare(a: String, b: String): Int {
        val (coreA, suffixA) = clean(a).split('-', '+', limit = 2).let { it[0] to it.getOrNull(1) }
        val (coreB, suffixB) = clean(b).split('-', '+', limit = 2).let { it[0] to it.getOrNull(1) }
        val partsA = coreA.split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = coreB.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(partsA.size, partsB.size)) {
            val c = (partsA.getOrElse(i) { 0 }).compareTo(partsB.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return when {
            suffixA == suffixB -> 0
            suffixA == null -> 1
            suffixB == null -> -1
            else -> compareSuffix(suffixA, suffixB)
        }
    }

    private fun compareSuffix(a: String, b: String): Int {
        val pa = a.split('.'); val pb = b.split('.')
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrNull(i) ?: return -1
            val y = pb.getOrNull(i) ?: return 1
            val c = if (x.toIntOrNull() != null && y.toIntOrNull() != null) x.toInt().compareTo(y.toInt()) else x.compareTo(y)
            if (c != 0) return c
        }
        return 0
    }

    fun isNewer(candidate: String, current: String) = compare(candidate, current) > 0
}

/**
 * Parses GitHub release responses. The stable channel reads "latest release" (GitHub never returns a
 * pre-release there); the preview channel reads the release list and takes the newest version of any
 * kind. Drafts and releases without an APK are never offered.
 */
object ReleaseParser {
    @Serializable
    private data class Asset(val name: String, @SerialName("browser_download_url") val url: String, val size: Long = 0)

    @Serializable
    private data class Release(
        @SerialName("tag_name") val tag: String,
        val body: String? = null,
        @SerialName("html_url") val pageUrl: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        @SerialName("published_at") val publishedAt: String? = null,
        val assets: List<Asset> = emptyList(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    /** One release ("latest"). Null when it cannot be offered; [hasApk] distinguishes "no APK attached". */
    fun parse(body: String): Pair<AppRelease?, Boolean> = offer(json.decodeFromString<Release>(body), allowPreview = false)

    /** A release list: the newest offerable version, pre-releases included when [allowPreview]. */
    fun parseList(body: String, allowPreview: Boolean): Pair<AppRelease?, Boolean> {
        val offers = json.decodeFromString<List<Release>>(body).map { offer(it, allowPreview) }
        val best = offers.mapNotNull { it.first }.maxWithOrNull { a, b -> Versions.compare(a.version, b.version) }
        // "No APK" only when the newest candidate release lacks one; otherwise it is just "nothing newer".
        return best to (best != null || offers.none { (r, hasApk) -> r == null && !hasApk })
    }

    private fun offer(r: Release, allowPreview: Boolean): Pair<AppRelease?, Boolean> {
        if (r.draft || (r.prerelease && !allowPreview)) return null to true
        val apks = r.assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        // Prefer the release build; never offer a debug build if a proper one exists.
        val apk = apks.firstOrNull { "release" in it.name.lowercase() || "preview" in it.name.lowercase() }
            ?: apks.firstOrNull { "debug" !in it.name.lowercase() } ?: apks.firstOrNull()
            ?: return null to false
        return AppRelease(
            version = Versions.clean(r.tag),
            notes = r.body.orEmpty().trim(),
            pageUrl = r.pageUrl.trim().takeIf { it.startsWith("https://") }.orEmpty(),
            apkUrl = apk.url,
            apkSize = apk.size,
            preview = r.prerelease,
            published = r.publishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
            whatsNewUrl = r.assets.firstOrNull { it.name == WHATS_NEW_ASSET }?.url,
        ) to true
    }

    /** Written by `tools/release.py`; keep the name in step with it. */
    private const val WHATS_NEW_ASSET = "whats-new.json"
}

/** Name prefix of downloaded update APKs in `cacheDir/updates`, followed by the version and `.apk`. */
private const val APK_PREFIX = "SouthTyrolTransit-"

/** True for a file in `cacheDir/updates` that is not a download newer than [installed]: already installed, or unknown. */
internal fun isStaleUpdateFile(name: String, installed: String): Boolean {
    val version = name.takeIf { it.startsWith(APK_PREFIX) && it.endsWith(".apk") }?.removePrefix(APK_PREFIX)?.removeSuffix(".apk")
    return version == null || !Versions.isNewer(version, installed)
}

/**
 * In-app updates from GitHub Releases: checks the latest release, downloads its APK, verifies that it is
 * a newer build of this app signed with the same key, and hands it to the system installer. Android always
 * asks the user to confirm; nothing is installed silently.
 */
@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    client: OkHttpClient,
) {
    private val repo = BuildConfig.UPDATE_REPO.trim()
    val enabled: Boolean = repo.isNotBlank() && repo != "none" && '/' in repo
    val currentVersion: String = BuildConfig.VERSION_NAME

    // Big downloads must not go through (or evict) the HTTP response cache.
    private val http = client.newBuilder().cache(null).readTimeout(Duration.ofSeconds(60)).build()
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var lastCheck: Instant = Instant.EPOCH
    // Downloads outlive any single screen (e.g. leaving Settings mid-download).
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Default)
    private var downloadJob: kotlinx.coroutines.Job? = null

    init {
        scope.launch(Dispatchers.IO) { removeInstalledDownloads() }
    }

    /** An installed update's APK is dead weight (tens of MB); keep only a download newer than this build. */
    private fun removeInstalledDownloads() {
        File(context.cacheDir, "updates").listFiles()?.filter { isStaleUpdateFile(it.name, currentVersion) }?.forEach { it.delete() }
    }

    fun startDownload(release: AppRelease) {
        if (downloadJob?.isActive == true) return
        setDismissed(false)
        downloadJob = scope.launch { download(release) }
    }

    fun cancelDownload(release: AppRelease) {
        downloadJob?.cancel()
        _state.value = UpdateState.Available(release)
    }

    private val _dismissed = MutableStateFlow(false)

    /** Set once the user dismissed the prompt; it is not shown again until the next app start or a manual reopen. */
    val dismissed: StateFlow<Boolean> = _dismissed.asStateFlow()

    fun setDismissed(value: Boolean) {
        _dismissed.value = value
    }

    suspend fun check(force: Boolean = false, preview: Boolean = false) {
        if (!enabled) return
        val busy = _state.value is UpdateState.Checking || _state.value is UpdateState.Downloading || _state.value is UpdateState.Ready
        if (busy || (!force && Duration.between(lastCheck, Instant.now()) < Duration.ofHours(1))) return
        _state.value = UpdateState.Checking
        _state.value = try {
            val request = Request.Builder()
                .url(if (preview) "https://api.github.com/repos/$repo/releases?per_page=30" else "https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .build()
            val result = withContext(Dispatchers.IO) {
                http.newCall(request).execute().use { response ->
                    when {
                        response.code == 404 -> null to true // no release published yet
                        !response.isSuccessful -> throw IOException("HTTP ${response.code}")
                        preview -> ReleaseParser.parseList(response.body.string(), allowPreview = true)
                        else -> ReleaseParser.parse(response.body.string())
                    }
                }
            }
            lastCheck = Instant.now()
            val (release, hasApk) = result
            when {
                release != null && Versions.isNewer(release.version, currentVersion) -> UpdateState.Available(release.copy(whatsNew = fetchWhatsNew(release)))
                !hasApk -> UpdateState.Failed(UpdateError.NO_APK, null)
                else -> UpdateState.UpToDate(lastCheck)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            UpdateState.Failed(UpdateError.NETWORK, null)
        }
    }

    /** Best effort and quick: without it the sheet still offers the update, with the plain notes. */
    private suspend fun fetchWhatsNew(release: AppRelease): WhatsNew? {
        val url = release.whatsNewUrl ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                http.newBuilder().callTimeout(Duration.ofSeconds(10)).build().newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (response.isSuccessful) WhatsNewParser.parse(response.body.string()) else null
                }
            }.getOrNull()
        }
    }

    private suspend fun download(release: AppRelease) {
        _state.value = UpdateState.Downloading(release, 0, release.apkSize)
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "$APK_PREFIX${release.version}.apk")
        _state.value = try {
            withContext(Dispatchers.IO) {
                http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val total = response.body.contentLength().takeIf { it > 0 } ?: release.apkSize
                    response.body.byteStream().use { input ->
                        file.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var bytes = 0L
                            var reported = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                output.write(buffer, 0, n)
                                bytes += n
                                if (bytes - reported > 256 * 1024) {
                                    reported = bytes
                                    _state.value = UpdateState.Downloading(release, bytes, total)
                                }
                            }
                        }
                    }
                }
            }
            verify(file)?.let { UpdateState.Failed(it, release).also { file.delete() } } ?: UpdateState.Ready(release, file)
        } catch (e: CancellationException) {
            file.delete()
            _state.value = UpdateState.Available(release)
            throw e
        } catch (_: Exception) {
            file.delete()
            UpdateState.Failed(UpdateError.DOWNLOAD, release)
        }
    }

    /** Checks package name, version code and signing certificate before Android's installer sees the file. */
    private fun verify(file: File): UpdateError? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.path, flags) ?: return UpdateError.WRONG_PACKAGE
        if (archive.packageName != context.packageName) return UpdateError.WRONG_PACKAGE
        val installed = pm.getPackageInfo(context.packageName, flags)
        if (versionCode(archive) <= versionCode(installed)) return UpdateError.NOT_NEWER
        val newCerts = certificates(archive)
        val oldCerts = certificates(installed)
        // Only block when both sides are readable and clearly differ; otherwise Android's installer decides.
        if (newCerts.isNotEmpty() && oldCerts.isNotEmpty() && newCerts.intersect(oldCerts).isEmpty()) return UpdateError.SIGNATURE
        return null
    }

    @Suppress("DEPRECATION")
    private fun versionCode(info: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun certificates(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.orEmpty().map { s -> digest.digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
    }

    /** False until the user allows this app to install unknown apps (Android asks once). */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun permissionIntent(): Intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    fun installIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
