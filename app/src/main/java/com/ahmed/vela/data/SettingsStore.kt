package com.ahmed.vela.data

import android.content.Context
import android.content.SharedPreferences
import com.ahmed.vela.browser.SearchEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ThemeMode { DARK, LIGHT, SYSTEM }

data class VelaSettings(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val adBlockEnabled: Boolean = true,
    val darkPages: Boolean = false,
    val desktopMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val thirdPartyCookies: Boolean = false,
    val autoUpdateBlocklist: Boolean = true,
    val blocklistUpdatedAt: Long = 0L,
    val blockedToday: Int = 0,
    val blockedTotal: Long = 0L,
    val allowedSites: Set<String> = emptySet()
)

/**
 * All user preferences in one SharedPreferences file, exposed as a
 * StateFlow so Compose reacts immediately to every change.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("vela_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<VelaSettings> = _settings.asStateFlow()

    private fun read(): VelaSettings {
        val today = todayKey()
        val storedDay = prefs.getString(KEY_BLOCKED_DAY, "")
        return VelaSettings(
            searchEngine = SearchEngine.fromId(prefs.getString(KEY_ENGINE, null)),
            adBlockEnabled = prefs.getBoolean(KEY_ADBLOCK, true),
            darkPages = prefs.getBoolean(KEY_DARK_PAGES, false),
            desktopMode = prefs.getBoolean(KEY_DESKTOP, false),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.DARK.name)!!)
            }.getOrDefault(ThemeMode.DARK),
            thirdPartyCookies = prefs.getBoolean(KEY_3P_COOKIES, false),
            autoUpdateBlocklist = prefs.getBoolean(KEY_AUTO_UPDATE, true),
            blocklistUpdatedAt = prefs.getLong(KEY_LIST_UPDATED, 0L),
            blockedToday = if (storedDay == today) prefs.getInt(KEY_BLOCKED_TODAY, 0) else 0,
            blockedTotal = prefs.getLong(KEY_BLOCKED_TOTAL, 0L),
            allowedSites = prefs.getStringSet(KEY_ALLOWED_SITES, emptySet()) ?: emptySet()
        )
    }

    private fun update(transform: (VelaSettings) -> VelaSettings) {
        _settings.value = transform(_settings.value)
    }

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit().putString(KEY_ENGINE, engine.id).apply()
        update { it.copy(searchEngine = engine) }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ADBLOCK, enabled).apply()
        update { it.copy(adBlockEnabled = enabled) }
    }

    fun setDarkPages(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_PAGES, enabled).apply()
        update { it.copy(darkPages = enabled) }
    }

    fun setDesktopMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DESKTOP, enabled).apply()
        update { it.copy(desktopMode = enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        update { it.copy(themeMode = mode) }
    }

    fun setThirdPartyCookies(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_3P_COOKIES, enabled).apply()
        update { it.copy(thirdPartyCookies = enabled) }
    }

    fun setAutoUpdateBlocklist(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
        update { it.copy(autoUpdateBlocklist = enabled) }
    }

    fun setBlocklistUpdatedAt(time: Long) {
        prefs.edit().putLong(KEY_LIST_UPDATED, time).apply()
        update { it.copy(blocklistUpdatedAt = time) }
    }

    fun setSiteAllowed(host: String, allowed: Boolean) {
        if (host.isBlank()) return
        val current = _settings.value.allowedSites.toMutableSet()
        if (allowed) current.add(host) else current.remove(host)
        prefs.edit().putStringSet(KEY_ALLOWED_SITES, current).apply()
        update { it.copy(allowedSites = current) }
    }

    fun isSiteAllowed(host: String): Boolean =
        host.isNotBlank() && _settings.value.allowedSites.contains(host)

    /** Adds [count] to today's and total blocked counters (batched by caller). */
    fun addBlocked(count: Int) {
        if (count <= 0) return
        val today = todayKey()
        val current = _settings.value
        val newToday = (if (prefs.getString(KEY_BLOCKED_DAY, "") == today) current.blockedToday else 0) + count
        val newTotal = current.blockedTotal + count
        prefs.edit()
            .putString(KEY_BLOCKED_DAY, today)
            .putInt(KEY_BLOCKED_TODAY, newToday)
            .putLong(KEY_BLOCKED_TOTAL, newTotal)
            .apply()
        update { it.copy(blockedToday = newToday, blockedTotal = newTotal) }
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        private const val KEY_ENGINE = "search_engine"
        private const val KEY_ADBLOCK = "adblock_enabled"
        private const val KEY_DARK_PAGES = "dark_pages"
        private const val KEY_DESKTOP = "desktop_mode"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_3P_COOKIES = "third_party_cookies"
        private const val KEY_AUTO_UPDATE = "auto_update_blocklist"
        private const val KEY_LIST_UPDATED = "blocklist_updated_at"
        private const val KEY_BLOCKED_DAY = "blocked_day"
        private const val KEY_BLOCKED_TODAY = "blocked_today"
        private const val KEY_BLOCKED_TOTAL = "blocked_total"
        private const val KEY_ALLOWED_SITES = "allowed_sites"
    }
}
