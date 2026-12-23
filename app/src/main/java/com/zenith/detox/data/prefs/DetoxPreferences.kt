package com.zenith.detox.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zenith.detox.data.db.ProfileTag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore by preferencesDataStore(name = "zenith_prefs")

enum class LauncherThemeMode { MONOCHROME_DETOX, MATERIAL_DARK, MATERIAL_LIGHT }
enum class ClockStyle { MINIMAL, EDITORIAL, STACKED, COMPACT }
enum class FontChoice { SANS, SERIF, MONO, ROUNDED }
enum class AppSortOrder { ALPHABETICAL, PRIORITY_PINNED, MOST_USED }
enum class AppLanguage(val code: String, val label: String) {
    ENGLISH("en", "English"),
    HINGLISH("hi_latn", "Hinglish"),
    HINDI("hi", "हिन्दी")
}

enum class ProPlanType { NONE, YEARLY, LIFETIME }

data class DetoxSettings(
    val themeMode: LauncherThemeMode = LauncherThemeMode.MONOCHROME_DETOX,
    val accentColorHex: Long = 0xFF6EE7B7,
    val clockStyle: ClockStyle = ClockStyle.MINIMAL,
    val fontChoice: FontChoice = FontChoice.SANS,
    val hideStatusBar: Boolean = false,
    val appSortOrder: AppSortOrder = AppSortOrder.PRIORITY_PINNED,
    val language: AppLanguage = AppLanguage.HINGLISH,
    val activeProfile: ProfileTag = ProfileTag.ALL,
    val hardModeActiveUntilMs: Long = 0L,
    val allowOnlyModeActive: Boolean = false,
    val uninstallProtectionEnabled: Boolean = true,
    val pinHash: String = "",
    val reelGateEnabled: Boolean = true,
    val reelPauseSeconds: Int = 7,
    val reelAutoCloseSeconds: Int = 5,
    val reelFallbackDetectSeconds: Int = 22,
    val breatheDelaySeconds: Int = 7,
    val usageBreakerMinutes: Int = 15,
    val notificationDigestEnabled: Boolean = true,
    val vpnBlockerEnabled: Boolean = false,
    val doubleTapToSleepEnabled: Boolean = true,
    val totalFocusGems: Int = 0,
    val firstLaunchEpochMs: Long = 0L,
    val isProUnlocked: Boolean = false,
    val proPlanType: ProPlanType = ProPlanType.NONE
) {
    val isHardModeCurrentlyLocked: Boolean
        get() = hardModeActiveUntilMs > System.currentTimeMillis()
}

class DetoxPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = longPreferencesKey("accent_color")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val LANGUAGE = stringPreferencesKey("language")
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile")
        val HARD_MODE_UNTIL = longPreferencesKey("hard_mode_until")
        val ALLOW_ONLY_ACTIVE = booleanPreferencesKey("allow_only_active")
        val UNINSTALL_PROT = booleanPreferencesKey("uninstall_prot")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val REEL_GATE_ENABLED = booleanPreferencesKey("reel_gate_enabled")
        val REEL_PAUSE_SEC = intPreferencesKey("reel_pause_sec")
        val REEL_AUTOCLOSE_SEC = intPreferencesKey("reel_autoclose_sec")
        val REEL_FALLBACK_SEC = intPreferencesKey("reel_fallback_sec")
        val BREATHE_DELAY_SEC = intPreferencesKey("breathe_delay_sec")
        val USAGE_BREAKER_MIN = intPreferencesKey("usage_breaker_min")
        val NOTIF_DIGEST = booleanPreferencesKey("notif_digest")
        val VPN_BLOCKER = booleanPreferencesKey("vpn_blocker")
        val DOUBLE_TAP_SLEEP = booleanPreferencesKey("double_tap_sleep")
        val FOCUS_GEMS = intPreferencesKey("focus_gems")
        val FIRST_LAUNCH_MS = longPreferencesKey("first_launch_ms")
        val IS_PRO_UNLOCKED = booleanPreferencesKey("is_pro_unlocked")
        val PRO_PLAN_TYPE = stringPreferencesKey("pro_plan_type")
    }

    val settingsFlow: Flow<DetoxSettings> = context.dataStore.data.map { p ->
        DetoxSettings(
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { LauncherThemeMode.valueOf(it) }.getOrNull() }
                ?: LauncherThemeMode.MONOCHROME_DETOX,
            accentColorHex = p[Keys.ACCENT_COLOR] ?: 0xFF6EE7B7,
            clockStyle = p[Keys.CLOCK_STYLE]?.let { runCatching { ClockStyle.valueOf(it) }.getOrNull() }
                ?: ClockStyle.MINIMAL,
            fontChoice = p[Keys.FONT_CHOICE]?.let { runCatching { FontChoice.valueOf(it) }.getOrNull() }
                ?: FontChoice.SANS,
            hideStatusBar = p[Keys.HIDE_STATUS_BAR] ?: false,
            appSortOrder = p[Keys.SORT_ORDER]?.let { runCatching { AppSortOrder.valueOf(it) }.getOrNull() }
                ?: AppSortOrder.PRIORITY_PINNED,
            language = p[Keys.LANGUAGE]?.let { code -> AppLanguage.entries.find { it.code == code } }
                ?: AppLanguage.HINGLISH,
            activeProfile = p[Keys.ACTIVE_PROFILE]?.let { runCatching { ProfileTag.valueOf(it) }.getOrNull() }
                ?: ProfileTag.ALL,
            hardModeActiveUntilMs = p[Keys.HARD_MODE_UNTIL] ?: 0L,
            allowOnlyModeActive = p[Keys.ALLOW_ONLY_ACTIVE] ?: false,
            uninstallProtectionEnabled = p[Keys.UNINSTALL_PROT] ?: true,
            pinHash = p[Keys.PIN_HASH] ?: "",
            reelGateEnabled = p[Keys.REEL_GATE_ENABLED] ?: true,
            reelPauseSeconds = p[Keys.REEL_PAUSE_SEC] ?: 7,
            reelAutoCloseSeconds = p[Keys.REEL_AUTOCLOSE_SEC] ?: 5,
            reelFallbackDetectSeconds = p[Keys.REEL_FALLBACK_SEC] ?: 22,
            breatheDelaySeconds = p[Keys.BREATHE_DELAY_SEC] ?: 7,
            usageBreakerMinutes = p[Keys.USAGE_BREAKER_MIN] ?: 15,
            notificationDigestEnabled = p[Keys.NOTIF_DIGEST] ?: true,
            vpnBlockerEnabled = p[Keys.VPN_BLOCKER] ?: false,
            doubleTapToSleepEnabled = p[Keys.DOUBLE_TAP_SLEEP] ?: true,
            totalFocusGems = p[Keys.FOCUS_GEMS] ?: 0,
            firstLaunchEpochMs = p[Keys.FIRST_LAUNCH_MS] ?: 0L,
            isProUnlocked = p[Keys.IS_PRO_UNLOCKED] ?: false,
            proPlanType = p[Keys.PRO_PLAN_TYPE]?.let { runCatching { ProPlanType.valueOf(it) }.getOrNull() }
                ?: ProPlanType.NONE
        )
    }

    suspend fun ensureFirstLaunchRecorded(installTimeMs: Long) = context.dataStore.edit {
        val current = it[Keys.FIRST_LAUNCH_MS] ?: 0L
        if (current == 0L) {
            it[Keys.FIRST_LAUNCH_MS] = minOf(installTimeMs, System.currentTimeMillis())
        }
    }

    suspend fun setProStatus(unlocked: Boolean, planType: ProPlanType) = context.dataStore.edit {
        it[Keys.IS_PRO_UNLOCKED] = unlocked
        it[Keys.PRO_PLAN_TYPE] = planType.name
    }

    suspend fun updateThemeMode(mode: LauncherThemeMode) = context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun updateAccentColor(hex: Long) = context.dataStore.edit { it[Keys.ACCENT_COLOR] = hex }
    suspend fun updateClockStyle(style: ClockStyle) = context.dataStore.edit { it[Keys.CLOCK_STYLE] = style.name }
    suspend fun updateFontChoice(font: FontChoice) = context.dataStore.edit { it[Keys.FONT_CHOICE] = font.name }
    suspend fun updateHideStatusBar(hide: Boolean) = context.dataStore.edit { it[Keys.HIDE_STATUS_BAR] = hide }
    suspend fun updateSortOrder(order: AppSortOrder) = context.dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    suspend fun updateLanguage(lang: AppLanguage) = context.dataStore.edit { it[Keys.LANGUAGE] = lang.code }
    suspend fun updateActiveProfile(profile: ProfileTag) = context.dataStore.edit { it[Keys.ACTIVE_PROFILE] = profile.name }
    suspend fun setHardModeUntil(untilMs: Long) = context.dataStore.edit { it[Keys.HARD_MODE_UNTIL] = untilMs }
    suspend fun setAllowOnlyActive(active: Boolean) = context.dataStore.edit { it[Keys.ALLOW_ONLY_ACTIVE] = active }
    suspend fun setUninstallProtection(enabled: Boolean) = context.dataStore.edit { it[Keys.UNINSTALL_PROT] = enabled }
    suspend fun setReelGateEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.REEL_GATE_ENABLED] = enabled }
    suspend fun setReelTiming(pauseSec: Int, autoCloseSec: Int, fallbackSec: Int) = context.dataStore.edit {
        it[Keys.REEL_PAUSE_SEC] = pauseSec
        it[Keys.REEL_AUTOCLOSE_SEC] = autoCloseSec
        it[Keys.REEL_FALLBACK_SEC] = fallbackSec
    }
    suspend fun setBreatheDelaySeconds(sec: Int) = context.dataStore.edit { it[Keys.BREATHE_DELAY_SEC] = sec }
    suspend fun setUsageBreakerMinutes(min: Int) = context.dataStore.edit { it[Keys.USAGE_BREAKER_MIN] = min }
    suspend fun setNotificationDigestEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.NOTIF_DIGEST] = enabled }
    suspend fun setVpnBlockerEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.VPN_BLOCKER] = enabled }
    suspend fun setDoubleTapToSleep(enabled: Boolean) = context.dataStore.edit { it[Keys.DOUBLE_TAP_SLEEP] = enabled }
    suspend fun addFocusGems(delta: Int) = context.dataStore.edit {
        val current = it[Keys.FOCUS_GEMS] ?: 0
        it[Keys.FOCUS_GEMS] = (current + delta).coerceAtLeast(0)
    }

    suspend fun setPin(rawPin: String) = context.dataStore.edit {
        it[Keys.PIN_HASH] = if (rawPin.isBlank()) "" else hashPin(rawPin)
    }

    fun verifyPin(rawPin: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return true
        return hashPin(rawPin) == storedHash
    }

    private fun hashPin(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
