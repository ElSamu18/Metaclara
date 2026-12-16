package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.local.LocalProfileStore
import com.example.ui.components.MetaClaraToast
import com.example.ui.components.ToastKind
import com.example.ui.components.showToast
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
    fun synthesizePcm16ProducesLoudBoundedAntiClickWaveforms() {
        val sampleRate = AndroidSoundEffectsEngine.SAMPLE_RATE_HZ
        val presets = listOf(
            // playIncome (180 ms)
            listOf(
                ToneSegment(523.25, startOffsetMs = 0, durationMs = 90, gain = 0.22, shape = WaveShape.SINE, decayRate = 9.5),
                ToneSegment(659.25, startOffsetMs = 68, durationMs = 112, gain = 0.24, shape = WaveShape.TRIANGLE, decayRate = 8.5)
            ),
            // playExpense (140 ms)
            listOf(
                ToneSegment(392.00, startOffsetMs = 0, durationMs = 65, gain = 0.20, shape = WaveShape.SINE, decayRate = 11.5),
                ToneSegment(293.66, startOffsetMs = 50, durationMs = 90, gain = 0.22, shape = WaveShape.SINE, decayRate = 10.5)
            ),
            // playScanSuccess (150 ms)
            listOf(
                ToneSegment(880.00, startOffsetMs = 0, durationMs = 70, gain = 0.20, shape = WaveShape.SINE, decayRate = 12.0),
                ToneSegment(1174.66, startOffsetMs = 55, durationMs = 95, gain = 0.22, shape = WaveShape.TRIANGLE, decayRate = 10.0)
            ),
            // playGoalComplete (340 ms)
            listOf(
                ToneSegment(523.25, startOffsetMs = 0, durationMs = 120, gain = 0.20, shape = WaveShape.SINE, decayRate = 8.0),
                ToneSegment(659.25, startOffsetMs = 85, durationMs = 130, gain = 0.22, shape = WaveShape.TRIANGLE, decayRate = 7.5),
                ToneSegment(783.99, startOffsetMs = 175, durationMs = 165, gain = 0.26, shape = WaveShape.SINE, decayRate = 6.5)
            ),
            // playTap (45 ms)
            listOf(
                ToneSegment(600.0, endFreqHz = 480.0, startOffsetMs = 0, durationMs = 45, gain = 0.18, shape = WaveShape.SINE, decayRate = 22.0)
            )
        )

        presets.forEach { segments ->
            val expectedMs = segments.maxOf { it.startOffsetMs + it.durationMs }
            val pcm = AndroidSoundEffectsEngine.synthesizePcm16(segments)
            assertEquals((expectedMs * sampleRate) / 1000, pcm.size)

            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("Expected audible non-clipping speaker amplitude, got $peak", peak in 2_000..28_000)
            // First sample starts at zero amplitude (attack envelope prevents click)
            assertEquals(0, pcm.first().toInt())
            // Last sample tapers near zero (release envelope prevents click)
            assertTrue("Expected smooth tail taper", abs(pcm.last().toInt()) < 400)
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

    @Test
    fun unifiedFloatingToastReplacesPreviousAndClears() {
        MetaClaraToast.clear()
        assertNull(MetaClaraToast.current.value)

        showToast("Guardado con éxito", ToastKind.SUCCESS)
        val first = MetaClaraToast.current.value
        assertEquals("Guardado con éxito", first?.message)
        assertEquals(ToastKind.SUCCESS, first?.kind)

        showToast("Saldo insuficiente", ToastKind.WARNING)
        val second = MetaClaraToast.current.value
        assertEquals("Saldo insuficiente", second?.message)
        assertEquals(ToastKind.WARNING, second?.kind)
        assertNotEquals(first?.id, second?.id)

        showToast("Error al guardar", ToastKind.ERROR)
        assertEquals(ToastKind.ERROR, MetaClaraToast.current.value?.kind)

        MetaClaraToast.clear()
        assertNull(MetaClaraToast.current.value)
    }
}
