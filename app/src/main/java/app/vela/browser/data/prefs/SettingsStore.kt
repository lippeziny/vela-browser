// language: Kotlin, file: SettingsStore.kt, target: Android 8+ (minSdk 26)
package app.vela.browser.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.velaDataStore: DataStore<Preferences> by preferencesDataStore(name = "vela_settings")

object PrefKeys {
    val themeMode = stringPreferencesKey("theme_mode") // dark | light | system
    val homepage = stringPreferencesKey("homepage")
    val searchEngine = stringPreferencesKey("search_engine") // duckduckgo | google | bing | brave | custom
    val customSearchUrl = stringPreferencesKey("custom_search_url")
    val httpsOnly = booleanPreferencesKey("https_only")
    val dohMode = intPreferencesKey("doh_mode") // 0 off, 2 first, 3 only
    val dohUri = stringPreferencesKey("doh_uri")
    val etpLevel = intPreferencesKey("etp_level") // 0 none, 1 standard, 2 strict
    val cookieBehavior = intPreferencesKey("cookie_behavior")
    val cookieBannerMode = intPreferencesKey("cookie_banner_mode")
    val fingerprintingProtection = booleanPreferencesKey("fingerprinting_protection")
    val gpc = booleanPreferencesKey("gpc")
    val refererTrim = booleanPreferencesKey("referer_trim")
    val blockPopups = booleanPreferencesKey("block_popups")
    val askBeforeOpenExternal = booleanPreferencesKey("ask_before_open_external")
    val clearOnExit = booleanPreferencesKey("clear_on_exit")
    val devMode = booleanPreferencesKey("dev_mode")
    val tabLayout = stringPreferencesKey("tab_layout") // list | grid
    val uiDensity = stringPreferencesKey("ui_density") // comfortable | compact
    val animations = booleanPreferencesKey("animations")
    val vibration = booleanPreferencesKey("vibration")
    val activeWorkspaceId = stringPreferencesKey("active_workspace_id")
    val readerFontSize = floatPreferencesKey("reader_font_size")
    val readerLineHeight = floatPreferencesKey("reader_line_height")
    val readerWidth = intPreferencesKey("reader_width")
    val readerTheme = stringPreferencesKey("reader_theme") // light | dark | sepia
    val ttsRate = floatPreferencesKey("tts_rate")
    val swipeLeftAction = stringPreferencesKey("swipe_left_action")
    val swipeRightAction = stringPreferencesKey("swipe_right_action")
    val swipeUpAction = stringPreferencesKey("swipe_up_action")
    val swipeDownAction = stringPreferencesKey("swipe_down_action")
    val homeWidgets = stringPreferencesKey("home_widgets") // comma separated ids
    val privateLockEnabled = booleanPreferencesKey("private_lock_enabled")
    val vaultPinHash = stringPreferencesKey("vault_pin_hash")
    val vaultPinSalt = stringPreferencesKey("vault_pin_salt")
    val biometricEnabled = booleanPreferencesKey("biometric_enabled")
    val autoLockMinutes = intPreferencesKey("auto_lock_minutes")
    val blockImages = booleanPreferencesKey("block_images")
    val customUserAgent = stringPreferencesKey("custom_user_agent")
    val sessionRestore = booleanPreferencesKey("session_restore")
    val lastBackupAt = longPreferencesKey("last_backup_at")
    val autoUpdateCheck = booleanPreferencesKey("auto_update_check")
    val proxyEnabled = booleanPreferencesKey("proxy_enabled")
    val proxyType = stringPreferencesKey("proxy_type")
    val proxyHost = stringPreferencesKey("proxy_host")
    val proxyPort = intPreferencesKey("proxy_port")
    val proxyRemoteDns = booleanPreferencesKey("proxy_remote_dns")
}

data class SettingsData(
    val themeMode: String = "dark",
    val homepage: String = "vela://home",
    val searchEngine: String = "duckduckgo",
    val customSearchUrl: String = "https://duckduckgo.com/?q=%s",
    val httpsOnly: Boolean = true,
    val dohMode: Int = 2,
    val dohUri: String = "https://dns.quad9.net/dns-query",
    val etpLevel: Int = 1,
    val cookieBehavior: Int = 5,
    val cookieBannerMode: Int = 1,
    val fingerprintingProtection: Boolean = true,
    val gpc: Boolean = true,
    val refererTrim: Boolean = true,
    val blockPopups: Boolean = true,
    val askBeforeOpenExternal: Boolean = true,
    val clearOnExit: Boolean = false,
    val devMode: Boolean = false,
    val tabLayout: String = "list",
    val uiDensity: String = "comfortable",
    val animations: Boolean = true,
    val vibration: Boolean = true,
    val activeWorkspaceId: String = "personal",
    val readerFontSize: Float = 18f,
    val readerLineHeight: Float = 1.6f,
    val readerWidth: Int = 720,
    val readerTheme: String = "dark",
    val ttsRate: Float = 1.0f,
    val swipeLeftAction: String = "back",
    val swipeRightAction: String = "forward",
    val swipeUpAction: String = "tabs",
    val swipeDownAction: String = "none",
    val homeWidgets: String = "search,favorites,recent,articles,downloads,privacy",
    val privateLockEnabled: Boolean = false,
    val vaultPinHash: String = "",
    val vaultPinSalt: String = "",
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 5,
    val blockImages: Boolean = false,
    val customUserAgent: String = "",
    val sessionRestore: Boolean = true,
    val lastBackupAt: Long = 0L,
    val autoUpdateCheck: Boolean = true,
    val proxyEnabled: Boolean = false,
    val proxyType: String = "socks5",
    val proxyHost: String = "",
    val proxyPort: Int = 9050,
    val proxyRemoteDns: Boolean = true
)

class SettingsStore(private val context: Context) {

    val flow: Flow<SettingsData> = context.velaDataStore.data.map { parse(it) }

    private fun parse(p: Preferences): SettingsData {
        val d = SettingsData()
        return SettingsData(
            themeMode = p[PrefKeys.themeMode] ?: d.themeMode,
            homepage = p[PrefKeys.homepage] ?: d.homepage,
            searchEngine = p[PrefKeys.searchEngine] ?: d.searchEngine,
            customSearchUrl = p[PrefKeys.customSearchUrl] ?: d.customSearchUrl,
            httpsOnly = p[PrefKeys.httpsOnly] ?: d.httpsOnly,
            dohMode = p[PrefKeys.dohMode] ?: d.dohMode,
            dohUri = p[PrefKeys.dohUri] ?: d.dohUri,
            etpLevel = p[PrefKeys.etpLevel] ?: d.etpLevel,
            cookieBehavior = p[PrefKeys.cookieBehavior] ?: d.cookieBehavior,
            cookieBannerMode = p[PrefKeys.cookieBannerMode] ?: d.cookieBannerMode,
            fingerprintingProtection = p[PrefKeys.fingerprintingProtection] ?: d.fingerprintingProtection,
            gpc = p[PrefKeys.gpc] ?: d.gpc,
            refererTrim = p[PrefKeys.refererTrim] ?: d.refererTrim,
            blockPopups = p[PrefKeys.blockPopups] ?: d.blockPopups,
            askBeforeOpenExternal = p[PrefKeys.askBeforeOpenExternal] ?: d.askBeforeOpenExternal,
            clearOnExit = p[PrefKeys.clearOnExit] ?: d.clearOnExit,
            devMode = p[PrefKeys.devMode] ?: d.devMode,
            tabLayout = p[PrefKeys.tabLayout] ?: d.tabLayout,
            uiDensity = p[PrefKeys.uiDensity] ?: d.uiDensity,
            animations = p[PrefKeys.animations] ?: d.animations,
            vibration = p[PrefKeys.vibration] ?: d.vibration,
            activeWorkspaceId = p[PrefKeys.activeWorkspaceId] ?: d.activeWorkspaceId,
            readerFontSize = p[PrefKeys.readerFontSize] ?: d.readerFontSize,
            readerLineHeight = p[PrefKeys.readerLineHeight] ?: d.readerLineHeight,
            readerWidth = p[PrefKeys.readerWidth] ?: d.readerWidth,
            readerTheme = p[PrefKeys.readerTheme] ?: d.readerTheme,
            ttsRate = p[PrefKeys.ttsRate] ?: d.ttsRate,
            swipeLeftAction = p[PrefKeys.swipeLeftAction] ?: d.swipeLeftAction,
            swipeRightAction = p[PrefKeys.swipeRightAction] ?: d.swipeRightAction,
            swipeUpAction = p[PrefKeys.swipeUpAction] ?: d.swipeUpAction,
            swipeDownAction = p[PrefKeys.swipeDownAction] ?: d.swipeDownAction,
            homeWidgets = p[PrefKeys.homeWidgets] ?: d.homeWidgets,
            privateLockEnabled = p[PrefKeys.privateLockEnabled] ?: d.privateLockEnabled,
            vaultPinHash = p[PrefKeys.vaultPinHash] ?: d.vaultPinHash,
            vaultPinSalt = p[PrefKeys.vaultPinSalt] ?: d.vaultPinSalt,
            biometricEnabled = p[PrefKeys.biometricEnabled] ?: d.biometricEnabled,
            autoLockMinutes = p[PrefKeys.autoLockMinutes] ?: d.autoLockMinutes,
            blockImages = p[PrefKeys.blockImages] ?: d.blockImages,
            customUserAgent = p[PrefKeys.customUserAgent] ?: d.customUserAgent,
            sessionRestore = p[PrefKeys.sessionRestore] ?: d.sessionRestore,
            lastBackupAt = p[PrefKeys.lastBackupAt] ?: d.lastBackupAt,
            autoUpdateCheck = p[PrefKeys.autoUpdateCheck] ?: d.autoUpdateCheck,
            proxyEnabled = p[PrefKeys.proxyEnabled] ?: d.proxyEnabled,
            proxyType = p[PrefKeys.proxyType] ?: d.proxyType,
            proxyHost = p[PrefKeys.proxyHost] ?: d.proxyHost,
            proxyPort = p[PrefKeys.proxyPort] ?: d.proxyPort,
            proxyRemoteDns = p[PrefKeys.proxyRemoteDns] ?: d.proxyRemoteDns
        )
    }

    suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.velaDataStore.edit(block)
    }

    suspend fun setString(key: Preferences.Key<String>, value: String) = update { it[key] = value }
    suspend fun setBool(key: Preferences.Key<Boolean>, value: Boolean) = update { it[key] = value }
    suspend fun setInt(key: Preferences.Key<Int>, value: Int) = update { it[key] = value }
    suspend fun setFloat(key: Preferences.Key<Float>, value: Float) = update { it[key] = value }
    suspend fun setLong(key: Preferences.Key<Long>, value: Long) = update { it[key] = value }
    suspend fun clear() = update { it.clear() }

    /** Search URL template for the configured engine. */
    fun searchUrl(settings: SettingsData, query: String): String {
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        val template = when (settings.searchEngine) {
            "google" -> "https://www.google.com/search?q=%s"
            "bing" -> "https://www.bing.com/search?q=%s"
            "brave" -> "https://search.brave.com/search?q=%s"
            "custom" -> settings.customSearchUrl.ifBlank { "https://duckduckgo.com/?q=%s" }
            else -> "https://duckduckgo.com/?q=%s"
        }
        return template.replace("%s", encoded)
    }
}
