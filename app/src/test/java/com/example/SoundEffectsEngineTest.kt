package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.local.LocalProfileStore
import com.example.util.AndroidSoundEffectsEngine
import com.example.util.ToneSegment
import com.example.util.WaveShape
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
import kotlin.math.abs

class SoundEffectsEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun synthesizePcm16ProducesBoundedAntiClickWaveforms() {
        val sampleRate = AndroidSoundEffectsEngine.SAMPLE_RATE_HZ
        val presets = listOf(
            // playIncome (~187 ms)
            listOf(
                ToneSegment(523.25, startOffsetMs = 0, durationMs = 95, gain = 0.11, shape = WaveShape.SINE, decayRate = 11.0),
                ToneSegment(659.25, startOffsetMs = 72, durationMs = 115, gain = 0.12, shape = WaveShape.TRIANGLE, decayRate = 10.0)
            ),
            // playExpense (~126 ms)
            listOf(
                ToneSegment(392.00, startOffsetMs = 0, durationMs = 60, gain = 0.09, shape = WaveShape.SINE, decayRate = 14.0),
                ToneSegment(293.66, startOffsetMs = 46, durationMs = 80, gain = 0.10, shape = WaveShape.SINE, decayRate = 13.0)
            ),
            // playScanSuccess (~144 ms)
            listOf(
                ToneSegment(880.00, startOffsetMs = 0, durationMs = 68, gain = 0.10, shape = WaveShape.SINE, decayRate = 15.0),
                ToneSegment(1174.66, startOffsetMs = 52, durationMs = 92, gain = 0.11, shape = WaveShape.TRIANGLE, decayRate = 12.0)
            ),
            // playGoalComplete (~360 ms)
            listOf(
                ToneSegment(523.25, startOffsetMs = 0, durationMs = 130, gain = 0.10, shape = WaveShape.SINE, decayRate = 8.5),
                ToneSegment(659.25, startOffsetMs = 90, durationMs = 145, gain = 0.11, shape = WaveShape.TRIANGLE, decayRate = 8.0),
                ToneSegment(783.99, startOffsetMs = 185, durationMs = 175, gain = 0.13, shape = WaveShape.SINE, decayRate = 7.0)
            ),
            // playTap (35 ms)
            listOf(
                ToneSegment(960.0, endFreqHz = 620.0, startOffsetMs = 0, durationMs = 35, gain = 0.08, shape = WaveShape.SINE, decayRate = 32.0)
            )
        )

        presets.forEach { segments ->
            val expectedMs = segments.maxOf { it.startOffsetMs + it.durationMs }
            val pcm = AndroidSoundEffectsEngine.synthesizePcm16(segments)
            assertEquals((expectedMs * sampleRate) / 1000, pcm.size)

            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("Expected audible non-zero samples", peak in 500..12_000)
            // First sample starts at zero amplitude (attack envelope prevents click)
            assertEquals(0, pcm.first().toInt())
            // Last sample tapers near zero (release envelope prevents click)
            assertTrue("Expected smooth tail taper", abs(pcm.last().toInt()) < 250)
        }
    }

    @Test
    fun soundsPreferenceDefaultsTrueAndPersistsToggle() = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val file = File(tempFolder.root, "sound_pref.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(
                scope = testScope,
                produceFile = { file }
            )
            val store = LocalProfileStore(dataStore)

            val initial = store.profileFlow.first()
            assertTrue(initial.soundsEnabled)

            store.setSoundsEnabled(false)
            assertFalse(store.profileFlow.first().soundsEnabled)

            // Re-running onboarding setup preserves user's mute preference
            val updated = store.completeOnboarding(
                displayName = "Samuel",
                primaryCurrency = "USD",
                exchangeRate = 939.76,
                dailyLimit = 30.0,
                goalTitle = "Laptop",
                goalTarget = 800.0
            )
            assertFalse(updated.soundsEnabled)
            assertFalse(store.profileFlow.first().soundsEnabled)

            store.setSoundsEnabled(true)
            assertTrue(store.profileFlow.first().soundsEnabled)
        } finally {
            testScope.cancel()
        }
    }
}
