package org.southtyrol.transit

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import org.southtyrol.transit.data.Codec
import org.southtyrol.transit.data.SettingsRepository
import org.southtyrol.transit.data.ThemeMode
import org.southtyrol.transit.data.UserSettings
import org.southtyrol.transit.design.TransitTheme
import org.southtyrol.transit.feature.onboarding.OnboardingGate
import org.southtyrol.transit.feature.onboarding.OnboardingScreen
import org.southtyrol.transit.map.LocalMapPureBlack
import org.southtyrol.transit.map.LocalMapStyle
import org.southtyrol.transit.map.MapStyle
import org.southtyrol.transit.map.style
import org.southtyrol.transit.model.ServiceAlert
import org.southtyrol.transit.ui.OpenedAlert
import org.southtyrol.transit.ui.TransitApp
import javax.inject.Inject

/** AppCompatActivity so per-app language selection also works on Android 12 and lower. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var settingsRepository: SettingsRepository

    /** A stop to open, e.g. from the home-screen widget; consumed once shown. */
    private val openStop = mutableStateOf<Pair<String, String>?>(null)

    /** Set when the followed journey's notification was tapped; consumed once shown. */
    private val openFollow = mutableStateOf(false)

    /** An alert to open in a sheet, e.g. from an alert notification; consumed once shown. */
    private val openAlert = mutableStateOf<OpenedAlert?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: android.content.Intent?) {
        if (intent == null) return
        val follow = try {
            intent.getBooleanExtra(EXTRA_FOLLOW, false)
        } catch (_: RuntimeException) {
            android.util.Log.w(TAG, "Ignored malformed intent extras")
            return
        }
        if (follow) {
            openFollow.value = true
            intent.removeExtra(EXTRA_FOLLOW)
        }
        parseAlertIntent(intent)?.let { alert ->
            openAlert.value = alert
        }
        intent.removeExtra(EXTRA_ALERT_ID)
        intent.removeExtra(EXTRA_ALERT_IDS)
        intent.removeExtra(EXTRA_ALERT_SNAPSHOT)
        val rawKey = try {
            intent.getStringExtra(EXTRA_STOP_KEY)
        } catch (_: RuntimeException) {
            android.util.Log.w(TAG, "Ignored malformed stop intent extras")
            return
        }
        if (rawKey != null) {
            val key = sanitizeStopKey(rawKey)
            if (key != null) {
                val rawName = runCatching { intent.getStringExtra(EXTRA_STOP_NAME) }.getOrNull()
                openStop.value = key to sanitizeStopName(rawName)
            }
            intent.removeExtra(EXTRA_STOP_KEY)
            intent.removeExtra(EXTRA_STOP_NAME)
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val EXTRA_STOP_KEY = "org.southtyrol.transit.STOP_KEY"
        private const val EXTRA_STOP_NAME = "org.southtyrol.transit.STOP_NAME"
        private const val EXTRA_FOLLOW = "org.southtyrol.transit.FOLLOW"
        private const val EXTRA_ALERT_ID = "org.southtyrol.transit.ALERT_ID"
        private const val EXTRA_ALERT_IDS = "org.southtyrol.transit.ALERT_IDS"
        private const val EXTRA_ALERT_SNAPSHOT = "org.southtyrol.transit.ALERT_SNAPSHOT"
        private const val MAX_STOP_KEY_LENGTH = 128
        private const val MAX_STOP_NAME_LENGTH = 200
        private const val MAX_ALERT_ID_LENGTH = 256
        private const val MAX_ALERT_IDS = 32
        internal const val MAX_ALERT_SNAPSHOT_CHARS = 32_768

        internal fun sanitizeStopKey(raw: String?): String? {
            val trimmed = raw?.trim() ?: return null
            if (trimmed.isEmpty() || trimmed.length > MAX_STOP_KEY_LENGTH) return null
            if (trimmed.any { it.isISOControl() }) return null
            return trimmed
        }

        internal fun sanitizeStopName(raw: String?): String =
            raw.orEmpty().filterNot { it.isISOControl() }.trim().take(MAX_STOP_NAME_LENGTH)

        internal fun sanitizeAlertId(raw: String?): String? {
            val trimmed = raw?.trim() ?: return null
            if (trimmed.isEmpty() || trimmed.length > MAX_ALERT_ID_LENGTH) return null
            if (trimmed.any { it.isISOControl() }) return null
            return trimmed
        }

        fun openAlertIntent(context: android.content.Context, alert: ServiceAlert): android.content.Intent {
            val encoded = Codec.alert(alert.copy(trips = emptySet()))
            return android.content.Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_ALERT_ID, alert.id)
                .putExtra(EXTRA_ALERT_IDS, alert.allIds.toTypedArray())
                .apply {
                    if (encoded.length <= MAX_ALERT_SNAPSHOT_CHARS) putExtra(EXTRA_ALERT_SNAPSHOT, encoded)
                }
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                // Distinct data per alert so concurrent alert notifications keep separate PendingIntents.
                .setData(android.net.Uri.parse("southtyroltransit://alert/" + android.net.Uri.encode(alert.id)))
        }

        internal fun parseAlertIntent(intent: android.content.Intent?): OpenedAlert? {
            if (intent == null) return null
            return try {
                val id = sanitizeAlertId(intent.getStringExtra(EXTRA_ALERT_ID)) ?: return null
                val ids = intent.getStringArrayExtra(EXTRA_ALERT_IDS)
                    ?.mapNotNull(::sanitizeAlertId)
                    ?.take(MAX_ALERT_IDS)
                    ?.toSet()
                    .orEmpty() + id
                val snapshot = intent.getStringExtra(EXTRA_ALERT_SNAPSHOT)
                    ?.takeIf { it.length <= MAX_ALERT_SNAPSHOT_CHARS }
                OpenedAlert(id, ids, snapshot)
            } catch (_: RuntimeException) {
                android.util.Log.w(TAG, "Ignored malformed alert intent extras")
                null
            }
        }

        fun openFollowIntent(context: android.content.Context): android.content.Intent =
            android.content.Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_FOLLOW, true)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .setData(android.net.Uri.parse("southtyroltransit://follow"))

        fun openStopIntent(context: android.content.Context, stopKey: String, name: String): android.content.Intent =
            android.content.Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_STOP_KEY, stopKey).putExtra(EXTRA_STOP_NAME, name)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                // Distinct data per stop so each widget's PendingIntent stays separate.
                .setData(android.net.Uri.parse("southtyroltransit://stop/" + android.net.Uri.encode(stopKey)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Keep the splash up until settings are read, so the chosen start tab opens directly.
        var initial: UserSettings? = null
        installSplashScreen().setKeepOnScreenCondition { initial == null }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readIntent(intent)
        // A build's overridden dark style serves both dark mode and pure black.
        val darkOverride = BuildConfig.MAP_STYLE_DARK.ifBlank { BuildConfig.MAP_STYLE_LIGHT }
        val defaultStyle = MapStyle(
            lightUrl = BuildConfig.MAP_STYLE_LIGHT.ifBlank { "https://tiles.openfreemap.org/styles/positron" },
            darkUrl = darkOverride.ifBlank { "https://tiles.openfreemap.org/styles/fiord" },
            blackUrl = darkOverride.ifBlank { "https://tiles.openfreemap.org/styles/dark" },
        )
        lifecycleScope.launch { initial = settingsRepository.current() }
        setContent {
            val first = remember { mutableStateOf<UserSettings?>(null) }
            LaunchedEffect(Unit) { first.value = OnboardingGate.resolve(settingsRepository, this@MainActivity) }
            val start = first.value ?: return@setContent
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = start)
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // System bar icons follow the app's theme, not the system's: with the phone in dark mode and the
            // app set to Light, "auto" would keep white icons on a light background.
            SideEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            TransitTheme(darkTheme = dark, dynamicColor = settings.dynamicColor, amoled = settings.amoledDark) {
                CompositionLocalProvider(
                    LocalMapStyle provides settings.mapBase.style(defaultStyle),
                    LocalMapPureBlack provides (dark && settings.amoledDark),
                    LocalDarkTheme provides dark,
                ) {
                    // The start tab is read once, when the app first shows: after the first-run screens that is
                    // the tab just chosen there. Right after them the timetable is not checked: its download
                    // was set up there a moment ago.
                    if (settings.onboardingDone) TransitApp(
                        startTab = settings.startTab,
                        floatingNavBar = settings.floatingNavBar,
                        openStop = openStop.value, onStopOpened = { openStop.value = null },
                        openFollow = openFollow.value, onFollowOpened = { openFollow.value = false },
                        openAlert = openAlert.value, onAlertOpened = { openAlert.value = null },
                        checkTimetable = start.onboardingDone,
                    )
                    else OnboardingScreen()
                }
            }
        }
    }
}

/** Effective dark mode (user setting or system), e.g. for choosing the map style. */
val LocalDarkTheme = androidx.compose.runtime.staticCompositionLocalOf { false }
