package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.local.LocalProfileStore
import com.example.ui.screens.parseFlexibleDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OnboardingPersistenceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun localOnboardingPersistsAndSkipsOnReopen() = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val file = File(tempFolder.root, "test_profile.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(
                scope = testScope,
                produceFile = { file }
            )
            val store = LocalProfileStore(dataStore)

            val initial = store.profileFlow.first()
            assertFalse(initial.onboardingCompletado)

            store.completeOnboarding(
                displayName = "Samuel",
                primaryCurrency = "USDT",
                exchangeRate = 939.00,
                dailyLimit = 35.0,
                goalTitle = "Teléfono",
                goalTarget = 650.0,
                initialBalance = 120.50
            )

            val saved = store.profileFlow.first()
            assertTrue(saved.onboardingCompletado)
            assertEquals("Samuel", saved.displayName)
            assertEquals("USDT", saved.preferredPrimaryCurrency)
            assertEquals(939.0, saved.initialExchangeRate, 0.001)
            assertEquals(35.0, saved.initialDailyLimit, 0.001)
            assertEquals(120.50, saved.initialBalancePrimary, 0.001)
            assertEquals("Teléfono", saved.initialGoalTitle)
            assertEquals(650.0, saved.initialGoalTarget, 0.001)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun parseFlexibleDecimalHandlesVenezuelanAndStandardNumbers() {
        assertEquals(48.50, parseFlexibleDecimal("48.50")!!, 0.0001)
        assertEquals(939.00, parseFlexibleDecimal("939,00")!!, 0.0001)
        assertEquals(1250.50, parseFlexibleDecimal("1.250,50")!!, 0.0001)
    }

    @Test
    fun lastKnownRateAndTimestampPersistOffline() = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val file = File(tempFolder.root, "test_rate_cache.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(
                scope = testScope,
                produceFile = { file }
            )
            val store = LocalProfileStore(dataStore)
            val ts = 1_765_735_000_000L

            store.saveLastKnownRate(
                activeRate = 939.56,
                primaryCurrency = "USD",
                origin = com.example.data.model.RateOrigin.AUTO_BCV,
                officialRate = 939.56,
                parallelRate = 965.20,
                updatedAtMillis = ts
            )

            val loaded = store.profileFlow.first()
            assertEquals(939.56, loaded.lastKnownRate, 0.0001)
            assertEquals(939.56, loaded.lastKnownUsdRate, 0.0001)
            assertEquals(965.20, loaded.lastKnownUsdtRate, 0.0001)
            assertEquals(ts, loaded.lastRateUpdatedAt)
            assertEquals(com.example.data.model.RateOrigin.AUTO_BCV, loaded.rateOriginEnum)
        } finally {
            testScope.cancel()
        }
    }
}
