package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.LocalFinanceEngine
import com.example.data.local.MetaClaraDatabase
import com.example.data.model.LocalProfile
import com.example.data.model.ParsedCaptureItem
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.remote.ExchangeRateService
import com.example.data.repository.RoomFinanceRepository
import com.example.ui.components.MetaClaraToast
import com.example.ui.components.ToastKind
import com.example.ui.viewmodel.MetaClaraViewModel
import com.example.util.EvidenceImageHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.IOException
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EvidenceImageTest {

    private lateinit var context: Context
    private lateinit var db: MetaClaraDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MetaClaraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        MetaClaraToast.clear()
    }

    @After
    fun tearDown() {
        db.close()
        File(context.filesDir, "evidence").deleteRecursively()
    }

    private fun createLargeReceiptBitmap(width: Int = 2400, height: Int = 1600): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 48f
            isAntiAlias = true
        }
        canvas.drawText("BINANCE PAY REF 88231940", 120f, 300f, paint)
        canvas.drawText("TOTAL: 24.50 USDT", 120f, 400f, paint)
        return bmp
    }

    private fun offlineRateService(): ExchangeRateService =
        ExchangeRateService(httpGet = { throw IOException("offline in test") })

    @Test
    fun compressEvidenceImageScalesToMax1080AndStaysUnder120Kb() {
        val largeBmp = createLargeReceiptBitmap(2400, 1600)
        try {
            val compressed = EvidenceImageHelper.compressEvidenceImage(largeBmp)
            assertTrue(max(compressed.width, compressed.height) <= EvidenceImageHelper.MAX_DIMENSION_PX)
            assertEquals(1080, compressed.width)
            assertEquals(720, compressed.height)
            assertTrue(compressed.bytes.isNotEmpty())
            assertTrue(compressed.bytes.size <= EvidenceImageHelper.MAX_EVIDENCE_BYTES)
        } finally {
            largeBmp.recycle()
        }
    }

    @Test
    fun persistDecodeAndDeleteEvidenceFileRoundTrip() {
        val bmp = createLargeReceiptBitmap(1200, 900)
        val compressed = try {
            EvidenceImageHelper.compressEvidenceImage(bmp)
        } finally {
            bmp.recycle()
        }

        val savedPath = EvidenceImageHelper.persistEvidenceBytes(context, compressed.bytes, "tx_roundtrip")
            .getOrThrow()
        assertTrue(File(savedPath).exists())

        val decoded = EvidenceImageHelper.decodeEvidenceBitmap(savedPath)
        assertNotNull(decoded)
        decoded?.recycle()

        EvidenceImageHelper.deleteEvidenceFileIfOwned(context, savedPath)
        assertFalse(File(savedPath).exists())
    }

    @Test
    fun roomPersistsEvidenceImageAndPreservesAcrossEdits() = runBlocking {
        val userId = "user_evidence"
        val repo = RoomFinanceRepository(
            db.metaClaraDao(),
            LocalProfile(onboardingCompletado = true, profileId = userId, displayName = "María")
        )
        repo.ensureSeeded(userId).getOrThrow()

        val initialTx = TransactionItem(
            userId = userId,
            title = "Pago Móvil Farmacia",
            kind = TxKind.EXPENSE.name,
            amountPrimary = 12.0,
            montoUsd = 12.0,
            montoBs = 600.0,
            tasaAplicada = 50.0,
            originalAmount = 600.0,
            originalCurrency = "VES",
            exchangeRateUsed = 50.0,
            category = "Salud",
            source = TxSource.OCR_AI.name,
            evidenceImage = "/tmp/evidence_1.jpg",
            dateIso = "2026-12-16"
        )
        repo.addTransactionDirect(userId, initialTx).getOrThrow()

        val stored = repo.observeTransactions(userId).first().first { it.title == "Pago Móvil Farmacia" }
        assertEquals("/tmp/evidence_1.jpg", stored.evidenceImage)

        val edited = stored.copy(title = "Farmacia Central", evidenceImage = stored.evidenceImage)
        repo.editTransaction(userId, stored, edited).getOrThrow()

        val reloaded = repo.observeTransactions(userId).first().first { it.id == stored.id }
        assertEquals("Farmacia Central", reloaded.title)
        assertEquals("/tmp/evidence_1.jpg", reloaded.evidenceImage)
    }

    @Test
    fun storageFullSavesTransactionWithoutBlockingAndShowsWarningToast() = runBlocking {
        val userId = "user_full_storage"
        val repo = RoomFinanceRepository(
            db.metaClaraDao(),
            LocalProfile(onboardingCompletado = true, profileId = userId, displayName = "Carlos")
        )
        repo.ensureSeeded(userId).getOrThrow()

        val vm = MetaClaraViewModel(
            repository = repo,
            financeEngine = LocalFinanceEngine(),
            currentUserId = userId,
            exchangeRateService = offlineRateService(),
            evidenceWriter = { _, _ -> Result.failure(IOException("No space left on device")) },
            evidenceDeleter = {}
        )
        val collector = launch { vm.dashboardState.collect {} }
        ShadowLooper.idleMainLooper()

        var completed = false
        vm.saveManualTransaction(
            title = "Mercado semanal",
            amount = 18.0,
            currency = "USD",
            category = "Comida",
            isAntExpense = false,
            kind = TxKind.EXPENSE,
            dateIso = "2026-12-16",
            evidenceBytes = byteArrayOf(1, 2, 3, 4)
        ) {
            completed = true
        }

        repeat(40) {
            ShadowLooper.idleMainLooper()
            if (completed) return@repeat
            delay(25L)
        }
        collector.cancel()

        assertTrue(completed)
        val savedTx = repo.observeTransactions(userId).first().firstOrNull { it.title == "Mercado semanal" }
        assertNotNull(savedTx)
        assertNull(savedTx?.evidenceImage)
        val toast = MetaClaraToast.current.value
        assertNotNull(toast)
        assertEquals(ToastKind.WARNING, toast?.kind)
        assertTrue(toast?.message?.contains("memoria llena", ignoreCase = true) == true)
    }

    @Test
    fun scannerOrGalleryConfirmedItemPersistsCompressedEvidenceFileAndReplacesCleanly() = runBlocking {
        val userId = "user_scanner_ev"
        val repo = RoomFinanceRepository(
            db.metaClaraDao(),
            LocalProfile(onboardingCompletado = true, profileId = userId, displayName = "Lucía")
        )
        repo.ensureSeeded(userId).getOrThrow()

        val vm = MetaClaraViewModel(
            repository = repo,
            financeEngine = LocalFinanceEngine(),
            currentUserId = userId,
            exchangeRateService = offlineRateService(),
            evidenceWriter = { bytes, hint -> EvidenceImageHelper.persistEvidenceBytes(context, bytes, hint) },
            evidenceDeleter = { path -> EvidenceImageHelper.deleteEvidenceFileIfOwned(context, path) }
        )
        val collector = launch { vm.dashboardState.collect {} }
        ShadowLooper.idleMainLooper()

        val bmp1 = createLargeReceiptBitmap(1600, 1200)
        val bmp2 = createLargeReceiptBitmap(1400, 1000)
        val bytes1 = try { EvidenceImageHelper.compressEvidenceImage(bmp1).bytes } finally { bmp1.recycle() }
        val bytes2 = try { EvidenceImageHelper.compressEvidenceImage(bmp2).bytes } finally { bmp2.recycle() }

        val parsed = ParsedCaptureItem(
            title = "Binance Pay USDT",
            amount = 24.50,
            currency = "USDT",
            convertedAmountPrimary = 24.50,
            category = "Compras",
            pocketKindSuggestion = com.example.data.model.PocketKind.FREE,
            isAntExpense = false,
            merchantRef = "REF 88231940",
            dateIso = "2026-12-16",
            kind = TxKind.EXPENSE,
            monedaDetectada = "USDT",
            montoUsd = 24.50,
            montoBs = 1592.50,
            tasaAplicada = 65.0
        )

        var done = false
        vm.saveConfirmedCaptureItems(listOf(parsed), TxSource.OCR_AI, bytes1) {
            done = true
        }
        repeat(40) {
            ShadowLooper.idleMainLooper()
            if (done) return@repeat
            delay(25L)
        }
        assertTrue(done)

        val savedTx = repo.observeTransactions(userId).first().firstOrNull { it.title == "Binance Pay USDT" }
        assertNotNull(savedTx)
        val firstPath = savedTx!!.evidenceImage
        assertNotNull(firstPath)
        assertTrue(File(firstPath!!).exists())

        var replaced = false
        vm.attachOrReplaceEvidence(savedTx, bytes2) {
            replaced = true
        }
        repeat(40) {
            ShadowLooper.idleMainLooper()
            if (replaced) return@repeat
            delay(25L)
        }
        collector.cancel()
        assertTrue(replaced)

        val updatedTx = repo.observeTransactions(userId).first().first { it.id == savedTx.id }
        assertNotNull(updatedTx.evidenceImage)
        assertTrue(updatedTx.evidenceImage != firstPath)
        assertTrue(File(updatedTx.evidenceImage!!).exists())
        assertFalse(File(firstPath).exists())
    }
}
