package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LocalProfile
import com.example.data.model.RateOrigin
import com.example.util.ExactCurrencyMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "metaclara_profile")

class LocalProfileStore internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.profileDataStore)

    private object Keys {
        val ONBOARDING_COMPLETADO = booleanPreferencesKey("onboarding_completado")
        val LEGACY_IS_REGISTERED = booleanPreferencesKey("is_registered")
        val PROFILE_ID = stringPreferencesKey("profile_id")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val PRIMARY_CURRENCY = stringPreferencesKey("primary_currency")
        val INITIAL_EXCHANGE_RATE = doublePreferencesKey("initial_exchange_rate")
        val INITIAL_DAILY_LIMIT = doublePreferencesKey("initial_daily_limit")
        val INITIAL_BALANCE_PRIMARY = doublePreferencesKey("initial_balance_primary")
        val INITIAL_GOAL_TITLE = stringPreferencesKey("initial_goal_title")
        val INITIAL_GOAL_TARGET = doublePreferencesKey("initial_goal_target")

        // Cached automatic/manual exchange rate metadata
        val LAST_KNOWN_RATE = doublePreferencesKey("lastKnownRate")
        val LAST_KNOWN_USD_RATE = doublePreferencesKey("lastKnownUsdRate")
        val LAST_KNOWN_USDT_RATE = doublePreferencesKey("lastKnownUsdtRate")
        val LAST_RATE_UPDATED_AT = longPreferencesKey("lastRateUpdatedAt")
        val LAST_RATE_SOURCE = stringPreferencesKey("lastRateSource")
        val MANUAL_USD_PINNED = booleanPreferencesKey("manualUsdPinned")
        val MANUAL_USDT_PINNED = booleanPreferencesKey("manualUsdtPinned")
        val SOUNDS_ENABLED = booleanPreferencesKey("metaclara_sounds_enabled")
    }

    val profileFlow: Flow<LocalProfile> = dataStore.data.map { prefs ->
        val completed = prefs[Keys.ONBOARDING_COMPLETADO]
            ?: (prefs[Keys.LEGACY_IS_REGISTERED] == true && !prefs[Keys.DISPLAY_NAME].isNullOrBlank())
        val initialRate = prefs[Keys.INITIAL_EXCHANGE_RATE] ?: 48.50
        val lastKnownRate = prefs[Keys.LAST_KNOWN_RATE] ?: initialRate
        LocalProfile(
            onboardingCompletado = completed,
            profileId = prefs[Keys.PROFILE_ID] ?: "local_user",
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            preferredPrimaryCurrency = prefs[Keys.PRIMARY_CURRENCY] ?: "USD",
            initialExchangeRate = initialRate,
            initialDailyLimit = prefs[Keys.INITIAL_DAILY_LIMIT] ?: 40.0,
            initialBalancePrimary = prefs[Keys.INITIAL_BALANCE_PRIMARY] ?: 0.0,
            initialGoalTitle = prefs[Keys.INITIAL_GOAL_TITLE] ?: "Fondo de Emergencia",
            initialGoalTarget = prefs[Keys.INITIAL_GOAL_TARGET] ?: 2000.0,
            lastKnownRate = lastKnownRate,
            lastKnownUsdRate = prefs[Keys.LAST_KNOWN_USD_RATE] ?: 0.0,
            lastKnownUsdtRate = prefs[Keys.LAST_KNOWN_USDT_RATE] ?: 0.0,
            lastRateUpdatedAt = prefs[Keys.LAST_RATE_UPDATED_AT] ?: 0L,
            lastRateSource = prefs[Keys.LAST_RATE_SOURCE] ?: RateOrigin.MANUAL.name,
            manualUsdPinned = prefs[Keys.MANUAL_USD_PINNED] ?: false,
            manualUsdtPinned = prefs[Keys.MANUAL_USDT_PINNED] ?: false,
            soundsEnabled = prefs[Keys.SOUNDS_ENABLED] ?: true
        )
    }

    suspend fun completeOnboarding(
        displayName: String,
        primaryCurrency: String,
        exchangeRate: Double,
        dailyLimit: Double,
        goalTitle: String,
        goalTarget: Double,
        existingProfileId: String = "local_user",
        rateOrigin: RateOrigin = RateOrigin.MANUAL,
        initialBalance: Double = 0.0
    ): LocalProfile {
        val cleanProfileId = existingProfileId.ifBlank { "local_user" }
        val cleanName = displayName.trim().ifBlank { "Usuario" }
        val cleanCurr = primaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val cleanRate = ExactCurrencyMath.roundRate(exchangeRate)
        val cleanLimit = ExactCurrencyMath.roundMoney(dailyLimit.coerceIn(1.0, 10_000_000.0))
        val cleanInitialBalance = ExactCurrencyMath.roundMoney(initialBalance.coerceIn(0.0, 100_000_000.0))
        val cleanGoalTitle = goalTitle.trim().ifBlank { "Fondo de emergencia" }
        val cleanGoalTarget = ExactCurrencyMath.roundMoney(goalTarget.coerceAtLeast(1.0))
        val now = System.currentTimeMillis()

        var preservedSoundsEnabled = true
        dataStore.edit { prefs ->
            preservedSoundsEnabled = prefs[Keys.SOUNDS_ENABLED] ?: true
            prefs[Keys.ONBOARDING_COMPLETADO] = true
            prefs[Keys.PROFILE_ID] = cleanProfileId
            prefs[Keys.DISPLAY_NAME] = cleanName
            prefs[Keys.PRIMARY_CURRENCY] = cleanCurr
            prefs[Keys.INITIAL_EXCHANGE_RATE] = cleanRate
            prefs[Keys.INITIAL_DAILY_LIMIT] = cleanLimit
            prefs[Keys.INITIAL_BALANCE_PRIMARY] = cleanInitialBalance
            prefs[Keys.INITIAL_GOAL_TITLE] = cleanGoalTitle
            prefs[Keys.INITIAL_GOAL_TARGET] = cleanGoalTarget
            prefs[Keys.LAST_KNOWN_RATE] = cleanRate
            if (cleanCurr == "USDT") {
                prefs[Keys.LAST_KNOWN_USDT_RATE] = cleanRate
            } else {
                prefs[Keys.LAST_KNOWN_USD_RATE] = cleanRate
            }
            prefs[Keys.LAST_RATE_UPDATED_AT] = now
            prefs[Keys.LAST_RATE_SOURCE] = rateOrigin.name
        }

        return LocalProfile(
            onboardingCompletado = true,
            profileId = cleanProfileId,
            displayName = cleanName,
            preferredPrimaryCurrency = cleanCurr,
            initialExchangeRate = cleanRate,
            initialDailyLimit = cleanLimit,
            initialBalancePrimary = cleanInitialBalance,
            initialGoalTitle = cleanGoalTitle,
            initialGoalTarget = cleanGoalTarget,
            lastKnownRate = cleanRate,
            lastKnownUsdRate = if (cleanCurr == "USD") cleanRate else 0.0,
            lastKnownUsdtRate = if (cleanCurr == "USDT") cleanRate else 0.0,
            lastRateUpdatedAt = now,
            lastRateSource = rateOrigin.name,
            soundsEnabled = preservedSoundsEnabled
        )
    }

    suspend fun saveLastKnownRate(
        activeRate: Double,
        primaryCurrency: String,
        origin: RateOrigin,
        officialRate: Double? = null,
        parallelRate: Double? = null,
        manualUsdPinned: Boolean? = null,
        manualUsdtPinned: Boolean? = null,
        updatedAtMillis: Long = System.currentTimeMillis()
    ) {
        val cleanActive = ExactCurrencyMath.roundRate(activeRate)
        val cleanCurr = primaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        dataStore.edit { prefs ->
            prefs[Keys.PRIMARY_CURRENCY] = cleanCurr
            prefs[Keys.LAST_KNOWN_RATE] = cleanActive
            prefs[Keys.LAST_RATE_UPDATED_AT] = updatedAtMillis
            prefs[Keys.LAST_RATE_SOURCE] = origin.name
            if (officialRate != null && officialRate > 0.0) {
                prefs[Keys.LAST_KNOWN_USD_RATE] = ExactCurrencyMath.roundRate(officialRate)
            } else if (cleanCurr == "USD") {
                prefs[Keys.LAST_KNOWN_USD_RATE] = cleanActive
            }
            if (parallelRate != null && parallelRate > 0.0) {
                prefs[Keys.LAST_KNOWN_USDT_RATE] = ExactCurrencyMath.roundRate(parallelRate)
            } else if (cleanCurr == "USDT") {
                prefs[Keys.LAST_KNOWN_USDT_RATE] = cleanActive
            }
            if (manualUsdPinned != null) {
                prefs[Keys.MANUAL_USD_PINNED] = manualUsdPinned
            }
            if (manualUsdtPinned != null) {
                prefs[Keys.MANUAL_USDT_PINNED] = manualUsdtPinned
            }
        }
    }

    suspend fun setSoundsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SOUNDS_ENABLED] = enabled
        }
    }
}
