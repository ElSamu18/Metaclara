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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "metaclara_profile")

class LocalProfileStore(private val context: Context) {

    private object Keys {
        val HAS_COMPLETED_TUTORIAL = booleanPreferencesKey("has_completed_tutorial")
        val IS_REGISTERED = booleanPreferencesKey("is_registered")
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val PROFILE_ID = stringPreferencesKey("profile_id")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val EMAIL = stringPreferencesKey("email")
        val PRIMARY_CURRENCY = stringPreferencesKey("primary_currency")
        val INITIAL_EXCHANGE_RATE = doublePreferencesKey("initial_exchange_rate")
        val INITIAL_DAILY_LIMIT = doublePreferencesKey("initial_daily_limit")
        val INITIAL_GOAL_TITLE = stringPreferencesKey("initial_goal_title")
        val INITIAL_GOAL_TARGET = doublePreferencesKey("initial_goal_target")
    }

    val profileFlow: Flow<LocalProfile> = context.profileDataStore.data.map { prefs ->
        LocalProfile(
            hasCompletedTutorial = prefs[Keys.HAS_COMPLETED_TUTORIAL] ?: false,
            isRegistered = prefs[Keys.IS_REGISTERED] ?: false,
            isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
            profileId = prefs[Keys.PROFILE_ID] ?: "local_user",
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            email = prefs[Keys.EMAIL] ?: "",
            preferredPrimaryCurrency = prefs[Keys.PRIMARY_CURRENCY] ?: "USD",
            initialExchangeRate = prefs[Keys.INITIAL_EXCHANGE_RATE] ?: 48.50,
            initialDailyLimit = prefs[Keys.INITIAL_DAILY_LIMIT] ?: 40.0,
            initialGoalTitle = prefs[Keys.INITIAL_GOAL_TITLE] ?: "Fondo de Emergencia",
            initialGoalTarget = prefs[Keys.INITIAL_GOAL_TARGET] ?: 2000.0
        )
    }

    suspend fun markTutorialCompleted() {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_TUTORIAL] = true
        }
    }

    suspend fun registerLocalProfile(
        displayName: String,
        email: String,
        primaryCurrency: String,
        exchangeRate: Double,
        dailyLimit: Double,
        goalTitle: String,
        goalTarget: Double,
        profileId: String = "local_${UUID.randomUUID().toString().take(8)}"
    ): LocalProfile {
        val cleanName = displayName.trim().ifBlank { "Usuario" }
        val cleanEmail = email.trim()
        val cleanCurr = primaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val cleanRate = exchangeRate.coerceIn(0.01, 100000000.0)
        val cleanLimit = dailyLimit.coerceIn(1.0, 10000000.0)
        val cleanGoalTitle = goalTitle.trim().ifBlank { "Fondo de Emergencia" }
        val cleanGoalTarget = goalTarget.coerceAtLeast(10.0)

        context.profileDataStore.edit { prefs ->
            prefs[Keys.IS_REGISTERED] = true
            prefs[Keys.IS_SIGNED_IN] = true
            prefs[Keys.PROFILE_ID] = profileId
            prefs[Keys.DISPLAY_NAME] = cleanName
            prefs[Keys.EMAIL] = cleanEmail
            prefs[Keys.PRIMARY_CURRENCY] = cleanCurr
            prefs[Keys.INITIAL_EXCHANGE_RATE] = cleanRate
            prefs[Keys.INITIAL_DAILY_LIMIT] = cleanLimit
            prefs[Keys.INITIAL_GOAL_TITLE] = cleanGoalTitle
            prefs[Keys.INITIAL_GOAL_TARGET] = cleanGoalTarget
        }

        return LocalProfile(
            hasCompletedTutorial = true,
            isRegistered = true,
            isSignedIn = true,
            profileId = profileId,
            displayName = cleanName,
            email = cleanEmail,
            preferredPrimaryCurrency = cleanCurr,
            initialExchangeRate = cleanRate,
            initialDailyLimit = cleanLimit,
            initialGoalTitle = cleanGoalTitle,
            initialGoalTarget = cleanGoalTarget
        )
    }

    suspend fun resumeExistingProfile() {
        context.profileDataStore.edit { prefs ->
            if (prefs[Keys.IS_REGISTERED] == true) {
                prefs[Keys.IS_SIGNED_IN] = true
            }
        }
    }

    suspend fun signOutLocally() {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.IS_SIGNED_IN] = false
        }
    }
}
