package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.notifications.DeadlineNotificationHelper
import com.example.security.CredentialVaultCrypto
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Context.asapDataStore: DataStore<Preferences> by preferencesDataStore(name = "asap_prefs")

data class DailyCreditPoint(
    val dateKey: String,
    val shortLabel: String,
    val creditsUsed: Int,
    val isToday: Boolean
)

data class GeminiApiConfig(
    val encryptedApiKey: String = "",
    val customKeyActive: Boolean = false,
    val dailyCreditLimit: Int = 50,
    val monthlyCreditLimit: Int = 500,
    val lowCreditThresholdPercent: Int = 20,
    val lowCreditAlertsEnabled: Boolean = true,
    val totalCreditsUsed: Int = 0,
    val totalRequestsCount: Int = 0,
    val dailyUsageMap: Map<String, Int> = emptyMap()
) {
    val hasSavedKey: Boolean get() = encryptedApiKey.isNotBlank()

    val decryptedApiKey: String
        get() = if (encryptedApiKey.isBlank()) "" else CredentialVaultCrypto.decryptSecret(encryptedApiKey)

    val maskedKeyPreview: String
        get() {
            val raw = decryptedApiKey
            if (raw.length <= 10) return if (raw.isBlank()) "Not configured" else "••••••••"
            return "${raw.take(6)}••••••${raw.takeLast(4)}"
        }

    val todayDateKey: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val todayCreditsUsed: Int
        get() = dailyUsageMap[todayDateKey] ?: 0

    val remainingDailyCredits: Int
        get() = (dailyCreditLimit - todayCreditsUsed).coerceAtLeast(0)

    val remainingMonthlyCredits: Int
        get() = (monthlyCreditLimit - totalCreditsUsed).coerceAtLeast(0)

    val monthlyRemainingPercent: Int
        get() = if (monthlyCreditLimit > 0) {
            ((remainingMonthlyCredits * 100.0) / monthlyCreditLimit).toInt().coerceIn(0, 100)
        } else 100

    val dailyRemainingPercent: Int
        get() = if (dailyCreditLimit > 0) {
            ((remainingDailyCredits * 100.0) / dailyCreditLimit).toInt().coerceIn(0, 100)
        } else 100

    val isLowCredit: Boolean
        get() = monthlyRemainingPercent <= lowCreditThresholdPercent ||
            dailyRemainingPercent <= lowCreditThresholdPercent

    val isLimitReached: Boolean
        get() = (dailyCreditLimit > 0 && todayCreditsUsed >= dailyCreditLimit) ||
            (monthlyCreditLimit > 0 && totalCreditsUsed >= monthlyCreditLimit)

    fun lastSevenDaysSeries(): List<DailyCreditPoint> {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance()
        val points = mutableListOf<DailyCreditPoint>()
        for (offset in 6 downTo 0) {
            cal.timeInMillis = System.currentTimeMillis()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val dateKey = keyFmt.format(cal.time)
            val label = if (offset == 0) "Today" else dayFmt.format(cal.time)
            points.add(
                DailyCreditPoint(
                    dateKey = dateKey,
                    shortLabel = label,
                    creditsUsed = dailyUsageMap[dateKey] ?: 0,
                    isToday = offset == 0
                )
            )
        }
        return points
    }
}

class PreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val colorThemeKey = stringPreferencesKey("app_color_theme")
    private val autoAlertsKey = booleanPreferencesKey("auto_alerts_enabled")
    private val soundEffectsEnabledKey = booleanPreferencesKey("sound_effects_enabled")
    private val guestModeKey = booleanPreferencesKey("guest_mode_active")
    private val guestNameKey = stringPreferencesKey("guest_display_name")

    // Daily Practice Quiz streak & counters
    private val dailyQuizLastDateKey = stringPreferencesKey("daily_quiz_last_date")
    private val dailyQuizTodayAnsweredKey = intPreferencesKey("daily_quiz_today_answered")
    private val dailyQuizTodayCorrectKey = intPreferencesKey("daily_quiz_today_correct")
    private val dailyQuizStreakKey = intPreferencesKey("daily_quiz_streak")
    private val dailyQuizTotalSolvedKey = intPreferencesKey("daily_quiz_total_solved")

    // Gemini API Key & Credits keys
    private val geminiApiKeyEncKey = stringPreferencesKey("gemini_api_key_enc")
    private val geminiCustomActiveKey = booleanPreferencesKey("gemini_custom_key_active")
    private val geminiDailyLimitKey = intPreferencesKey("gemini_daily_credit_limit")
    private val geminiMonthlyLimitKey = intPreferencesKey("gemini_monthly_credit_limit")
    private val geminiLowThresholdKey = intPreferencesKey("gemini_low_credit_threshold_pct")
    private val geminiLowAlertsEnabledKey = booleanPreferencesKey("gemini_low_credit_alerts_enabled")
    private val geminiTotalCreditsKey = intPreferencesKey("gemini_total_credits_used")
    private val geminiTotalRequestsKey = intPreferencesKey("gemini_total_requests_count")
    private val geminiDailyUsageJsonKey = stringPreferencesKey("gemini_daily_usage_json")

    val themeModeFlow: Flow<ThemeMode> = context.asapDataStore.data.map { prefs ->
        val raw = prefs[themeModeKey] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val colorThemeFlow: Flow<AppColorTheme> = context.asapDataStore.data.map { prefs ->
        AppColorTheme.fromRaw(prefs[colorThemeKey])
    }

    val autoAlertsFlow: Flow<Boolean> = context.asapDataStore.data.map { prefs ->
        prefs[autoAlertsKey] ?: true
    }

    val soundEffectsEnabledFlow: Flow<Boolean> = context.asapDataStore.data.map { prefs ->
        prefs[soundEffectsEnabledKey] ?: true
    }

    val dailyQuizStatsFlow: Flow<DailyQuizStats> = context.asapDataStore.data.map { prefs ->
        val today = DailyQuizBank.todayDateKey()
        val lastDate = prefs[dailyQuizLastDateKey].orEmpty()
        val isToday = lastDate == today
        DailyQuizStats(
            lastSolvedDateKey = lastDate,
            todayDateKey = today,
            todayAnswered = if (isToday) (prefs[dailyQuizTodayAnsweredKey] ?: 0).coerceAtLeast(0) else 0,
            todayCorrect = if (isToday) (prefs[dailyQuizTodayCorrectKey] ?: 0).coerceAtLeast(0) else 0,
            dailyStreak = (prefs[dailyQuizStreakKey] ?: 0).coerceAtLeast(0),
            totalSolved = (prefs[dailyQuizTotalSolvedKey] ?: 0).coerceAtLeast(0)
        )
    }

    val guestModeFlow: Flow<Boolean> = context.asapDataStore.data.map { prefs ->
        prefs[guestModeKey] ?: false
    }

    val guestNameFlow: Flow<String> = context.asapDataStore.data.map { prefs ->
        prefs[guestNameKey]?.ifBlank { "Guest Aspirant" } ?: "Guest Aspirant"
    }

    val geminiApiConfigFlow: Flow<GeminiApiConfig> = context.asapDataStore.data.map { prefs ->
        GeminiApiConfig(
            encryptedApiKey = prefs[geminiApiKeyEncKey].orEmpty(),
            customKeyActive = prefs[geminiCustomActiveKey] ?: false,
            dailyCreditLimit = (prefs[geminiDailyLimitKey] ?: 50).coerceIn(5, 10000),
            monthlyCreditLimit = (prefs[geminiMonthlyLimitKey] ?: 500).coerceIn(20, 100000),
            lowCreditThresholdPercent = (prefs[geminiLowThresholdKey] ?: 20).coerceIn(5, 50),
            lowCreditAlertsEnabled = prefs[geminiLowAlertsEnabledKey] ?: true,
            totalCreditsUsed = (prefs[geminiTotalCreditsKey] ?: 0).coerceAtLeast(0),
            totalRequestsCount = (prefs[geminiTotalRequestsKey] ?: 0).coerceAtLeast(0),
            dailyUsageMap = decodeDailyUsage(prefs[geminiDailyUsageJsonKey].orEmpty())
        )
    }

    suspend fun getGeminiApiConfigOnce(): GeminiApiConfig = geminiApiConfigFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.asapDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setColorTheme(colorTheme: AppColorTheme) {
        context.asapDataStore.edit { prefs ->
            prefs[colorThemeKey] = colorTheme.name
        }
    }

    suspend fun setAutoAlertsEnabled(enabled: Boolean) {
        context.asapDataStore.edit { prefs ->
            prefs[autoAlertsKey] = enabled
        }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.asapDataStore.edit { prefs ->
            prefs[soundEffectsEnabledKey] = enabled
        }
    }

    suspend fun recordDailyQuizAnswer(correct: Boolean) {
        val todayKey = DailyQuizBank.todayDateKey()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

        context.asapDataStore.edit { prefs ->
            val prevDate = prefs[dailyQuizLastDateKey].orEmpty()
            val prevStreak = (prefs[dailyQuizStreakKey] ?: 0).coerceAtLeast(0)
            val prevAnsweredToday = if (prevDate == todayKey) (prefs[dailyQuizTodayAnsweredKey] ?: 0) else 0
            val prevCorrectToday = if (prevDate == todayKey) (prefs[dailyQuizTodayCorrectKey] ?: 0) else 0

            val nextStreak = when {
                prevDate == todayKey -> prevStreak.coerceAtLeast(1)
                prevDate == yesterdayKey -> prevStreak + 1
                else -> 1
            }

            prefs[dailyQuizLastDateKey] = todayKey
            prefs[dailyQuizTodayAnsweredKey] = prevAnsweredToday + 1
            prefs[dailyQuizTodayCorrectKey] = prevCorrectToday + if (correct) 1 else 0
            prefs[dailyQuizStreakKey] = nextStreak
            prefs[dailyQuizTotalSolvedKey] = (prefs[dailyQuizTotalSolvedKey] ?: 0) + 1
        }
    }

    suspend fun enterGuestMode(displayName: String = "Guest Aspirant") {
        context.asapDataStore.edit { prefs ->
            prefs[guestModeKey] = true
            prefs[guestNameKey] = displayName.trim().ifBlank { "Guest Aspirant" }.take(60)
        }
    }

    suspend fun exitGuestMode() {
        context.asapDataStore.edit { prefs ->
            prefs[guestModeKey] = false
        }
    }

    suspend fun saveGeminiApiKey(rawKey: String, activateImmediately: Boolean = true) {
        val clean = rawKey.trim()
        val encrypted = if (clean.isEmpty()) "" else CredentialVaultCrypto.encryptSecret(clean)
        context.asapDataStore.edit { prefs ->
            prefs[geminiApiKeyEncKey] = encrypted
            prefs[geminiCustomActiveKey] = encrypted.isNotBlank() && activateImmediately
        }
    }

    suspend fun clearGeminiApiKey() {
        context.asapDataStore.edit { prefs ->
            prefs[geminiApiKeyEncKey] = ""
            prefs[geminiCustomActiveKey] = false
        }
    }

    suspend fun setCustomGeminiKeyActive(active: Boolean) {
        context.asapDataStore.edit { prefs ->
            val hasKey = !prefs[geminiApiKeyEncKey].isNullOrBlank()
            prefs[geminiCustomActiveKey] = active && hasKey
        }
    }

    suspend fun updateGeminiCreditLimits(
        dailyLimit: Int,
        monthlyLimit: Int,
        lowThresholdPercent: Int,
        lowAlertsEnabled: Boolean
    ) {
        val safeDaily = dailyLimit.coerceIn(5, 10000)
        val safeMonthly = monthlyLimit.coerceIn(safeDaily, 100000)
        val safeThreshold = lowThresholdPercent.coerceIn(5, 50)
        context.asapDataStore.edit { prefs ->
            prefs[geminiDailyLimitKey] = safeDaily
            prefs[geminiMonthlyLimitKey] = safeMonthly
            prefs[geminiLowThresholdKey] = safeThreshold
            prefs[geminiLowAlertsEnabledKey] = lowAlertsEnabled
        }
    }

    suspend fun recordAiCreditUsage(credits: Int): GeminiApiConfig {
        val addCredits = credits.coerceIn(1, 50)
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        var updatedConfig = GeminiApiConfig()
        context.asapDataStore.edit { prefs ->
            val currentMap = decodeDailyUsage(prefs[geminiDailyUsageJsonKey].orEmpty()).toMutableMap()
            currentMap[todayKey] = (currentMap[todayKey] ?: 0) + addCredits

            // Prune entries older than 30 days to keep DataStore lean
            val trimmedMap = currentMap.entries
                .sortedByDescending { it.key }
                .take(30)
                .associate { it.key to it.value }

            val newTotal = (prefs[geminiTotalCreditsKey] ?: 0) + addCredits
            val newReqCount = (prefs[geminiTotalRequestsKey] ?: 0) + 1

            prefs[geminiDailyUsageJsonKey] = encodeDailyUsage(trimmedMap)
            prefs[geminiTotalCreditsKey] = newTotal
            prefs[geminiTotalRequestsKey] = newReqCount

            updatedConfig = GeminiApiConfig(
                encryptedApiKey = prefs[geminiApiKeyEncKey].orEmpty(),
                customKeyActive = prefs[geminiCustomActiveKey] ?: false,
                dailyCreditLimit = (prefs[geminiDailyLimitKey] ?: 50).coerceIn(5, 10000),
                monthlyCreditLimit = (prefs[geminiMonthlyLimitKey] ?: 500).coerceIn(20, 100000),
                lowCreditThresholdPercent = (prefs[geminiLowThresholdKey] ?: 20).coerceIn(5, 50),
                lowCreditAlertsEnabled = prefs[geminiLowAlertsEnabledKey] ?: true,
                totalCreditsUsed = newTotal,
                totalRequestsCount = newReqCount,
                dailyUsageMap = trimmedMap
            )
        }

        if (updatedConfig.lowCreditAlertsEnabled && updatedConfig.isLowCredit) {
            DeadlineNotificationHelper.showImmediateNotification(
                context = context,
                notificationId = LOW_CREDIT_NOTIFICATION_ID,
                title = "Low Gemini AI Credits Alert",
                body = "Daily remaining: ${updatedConfig.remainingDailyCredits}/${updatedConfig.dailyCreditLimit} credits • Cycle remaining: ${updatedConfig.remainingMonthlyCredits}/${updatedConfig.monthlyCreditLimit}."
            )
        }

        return updatedConfig
    }

    suspend fun resetAiCreditUsage() {
        context.asapDataStore.edit { prefs ->
            prefs[geminiTotalCreditsKey] = 0
            prefs[geminiTotalRequestsKey] = 0
            prefs[geminiDailyUsageJsonKey] = "{}"
        }
    }

    private fun decodeDailyUsage(raw: String): Map<String, Int> = runCatching {
        if (raw.isBlank()) return emptyMap()
        val obj = JSONObject(raw)
        val map = linkedMapOf<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optInt(k, 0).coerceAtLeast(0)
        }
        map
    }.getOrDefault(emptyMap())

    private fun encodeDailyUsage(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    companion object {
        const val LOW_CREDIT_NOTIFICATION_ID = 9402
    }
}
