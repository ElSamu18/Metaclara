package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LocalProfile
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
        val INITIAL_GOAL_TITLE = stringPreferencesKey("initial_goal_title")
        val INITIAL_GOAL_TARGET = doublePreferencesKey("initial_goal_target")
    }

    val profileFlow: Flow<LocalProfile> = dataStore.data.map { prefs ->
        val completed = prefs[Keys.ONBOARDING_COMPLETADO]
            ?: (prefs[Keys.LEGACY_IS_REGISTERED] == true && !prefs[Keys.DISPLAY_NAME].isNullOrBlank())
        LocalProfile(
            onboardingCompletado = completed,
            profileId = prefs[Keys.PROFILE_ID] ?: "local_user",
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            preferredPrimaryCurrency = prefs[Keys.PRIMARY_CURRENCY] ?: "USD",
            initialExchangeRate = prefs[Keys.INITIAL_EXCHANGE_RATE] ?: 48.50,
            initialDailyLimit = prefs[Keys.INITIAL_DAILY_LIMIT] ?: 40.0,
            initialGoalTitle = prefs[Keys.INITIAL_GOAL_TITLE] ?: "Fondo de Emergencia",
            initialGoalTarget = prefs[Keys.INITIAL_GOAL_TARGET] ?: 2000.0
        )
    }

    suspend fun completeOnboarding(
        displayName: String,
        primaryCurrency: String,
        exchangeRate: Double,
        dailyLimit: Double,
        goalTitle: String,
        goalTarget: Double,
        existingProfileId: String = "local_user"
    ): LocalProfile {
        val cleanProfileId = existingProfileId.ifBlank { "local_user" }
        val cleanName = displayName.trim().ifBlank { "Usuario" }
        val cleanCurr = primaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val cleanRate = ExactCurrencyMath.roundRate(exchangeRate)
        val cleanLimit = ExactCurrencyMath.roundMoney(dailyLimit.coerceIn(1.0, 10_000_000.0))
        val cleanGoalTitle = goalTitle.trim().ifBlank { "Fondo de emergencia" }
        val cleanGoalTarget = ExactCurrencyMath.roundMoney(goalTarget.coerceAtLeast(1.0))

        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETADO] = true
            prefs[Keys.PROFILE_ID] = cleanProfileId
            prefs[Keys.DISPLAY_NAME] = cleanName
            prefs[Keys.PRIMARY_CURRENCY] = cleanCurr
            prefs[Keys.INITIAL_EXCHANGE_RATE] = cleanRate
            prefs[Keys.INITIAL_DAILY_LIMIT] = cleanLimit
            prefs[Keys.INITIAL_GOAL_TITLE] = cleanGoalTitle
            prefs[Keys.INITIAL_GOAL_TARGET] = cleanGoalTarget
        }

        return LocalProfile(
            onboardingCompletado = true,
            profileId = cleanProfileId,
            displayName = cleanName,
            preferredPrimaryCurrency = cleanCurr,
            initialExchangeRate = cleanRate,
            initialDailyLimit = cleanLimit,
            initialGoalTitle = cleanGoalTitle,
            initialGoalTarget = cleanGoalTarget
        )
    }
}
