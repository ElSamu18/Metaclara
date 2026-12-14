package com.example.ai

import android.graphics.Bitmap
import com.example.data.model.CategoryBreakdownItem
import com.example.data.model.DailyRate
import com.example.data.model.Goal
import com.example.data.model.ImpulseAnalysisResult
import com.example.data.model.MoneyLeak
import com.example.data.model.NeedLevel
import com.example.data.model.ParsedCaptureItem
import com.example.data.model.PocketKind
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.UserSettings
import com.example.data.model.WeeklyAuditReport
import com.example.util.ExactCurrencyMath
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ceil
import kotlin.math.pow

class LocalFinanceEngine {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    fun parseNaturalText(
        textInput: String,
        settings: UserSettings,
        todayIso: String,
        rateHistory: List<DailyRate> = emptyList(),
        preferredKind: TxKind? = null
    ): List<ParsedCaptureItem> {
        val clauses = splitClauses(textInput)
        val parsed = clauses.mapNotNull { clause ->
            parseSingleClause(clause, settings, todayIso, rateHistory, preferredKind)
        }
        if (parsed.isNotEmpty()) return parsed

        // Fallback if user entered a short phrase without clear connectors
        val monedaDetectada = detectMonedaDetectada(textInput, isReceiptOrTransfer = false)
        val fallbackAmount = extractFirstNumber(textInput, preferVenezuelanFormat = monedaDetectada == "VES")
        if (fallbackAmount != null && fallbackAmount > 0.0) {
            val dateIso = extractDateIso(textInput, todayIso) ?: todayIso
            val appliedRate = resolveRateForDate(dateIso, rateHistory, settings.exchangeRate)
            val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
                rawAmount = fallbackAmount,
                monedaDetectada = monedaDetectada,
                tasaDelDia = appliedRate
            )
            val displayCurrency = if (calc.monedaDetectada == "VES") {
                settings.secondaryCurrency
            } else {
                if (textInput.lowercase().contains("usdt")) "USDT" else "USD"
            }
            val kind = detectTxKind(textInput, preferredKind)
            val category = detectCategory(textInput, kind)
            val isAnt = kind == TxKind.EXPENSE && isLikelyAntExpense(textInput, category, calc.montoUsd)
            val pocket = suggestPocket(kind, textInput, category)
            return listOf(
                ParsedCaptureItem(
                    title = cleanTitle(textInput, category),
                    amount = round2(fallbackAmount),
                    currency = displayCurrency,
                    convertedAmountPrimary = calc.montoUsd,
                    category = category,
                    pocketKindSuggestion = pocket,
                    isAntExpense = isAnt,
                    merchantRef = null,
                    dateIso = dateIso,
                    kind = kind,
                    monedaDetectada = calc.monedaDetectada,
                    montoBs = calc.montoBs,
                    montoUsd = calc.montoUsd,
                    tasaAplicada = calc.tasaAplicada
                )
            )
        }

        throw IllegalArgumentException(
            "No encontramos un monto válido. Ejemplo: \"Gasté \$8.50 en almuerzo y 1.500 Bs en café\"."
        )
    }

    suspend fun parseReceiptOrTransferImage(
        bitmap: Bitmap,
        settings: UserSettings,
        todayIso: String,
        rateHistory: List<DailyRate> = emptyList(),
        preferredKind: TxKind? = null
    ): List<ParsedCaptureItem> {
        val text = recognizeText(bitmap)
        val rawText = text.text.trim()
        if (rawText.isBlank()) {
            throw IllegalStateException("No se detectó texto legible en la imagen. Intenta con más luz o usa Texto.")
        }
        return parseReceiptTextLines(rawText, settings, todayIso, rateHistory, preferredKind)
    }

    internal fun parseReceiptTextLines(
        rawText: String,
        settings: UserSettings,
        todayIso: String,
        rateHistory: List<DailyRate> = emptyList(),
        preferredKind: TxKind? = null
    ): List<ParsedCaptureItem> {
        val lines = rawText.lines().map { normalizeOcrNumberSpacing(it.trim()) }.filter { it.isNotEmpty() }
        val (amount, monedaDetectada) = extractReceiptAmountAndCurrency(lines, rawText)
            ?: throw IllegalStateException("Leímos el texto pero no encontramos el monto total. Usa Texto o Manual.")

        val dateIso = extractDateIso(rawText, todayIso) ?: todayIso
        val appliedRate = resolveRateForDate(dateIso, rateHistory, settings.exchangeRate)
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = amount,
            monedaDetectada = monedaDetectada,
            tasaDelDia = appliedRate
        )
        val displayCurrency = if (calc.monedaDetectada == "VES") {
            settings.secondaryCurrency
        } else {
            if (rawText.lowercase().contains("usdt")) "USDT" else "USD"
        }
        val ref = extractReference(lines)
        val merchant = extractMerchantTitle(lines)
        val lowerRaw = normalizeAccents(rawText.lowercase())
        val kind = when {
            preferredKind != null -> preferredKind
            listOf("recibido", "abono", "transferencia recibida", "pago recibido", "deposito").any { it in lowerRaw } -> TxKind.INCOME
            else -> TxKind.EXPENSE
        }
        val category = detectCategory(rawText, kind)
        val isAnt = kind == TxKind.EXPENSE && isLikelyAntExpense(rawText, category, calc.montoUsd)
        val pocket = suggestPocket(kind, rawText, category)

        return listOf(
            ParsedCaptureItem(
                title = merchant,
                amount = round2(amount),
                currency = displayCurrency,
                convertedAmountPrimary = calc.montoUsd,
                category = category,
                pocketKindSuggestion = pocket,
                isAntExpense = isAnt,
                merchantRef = ref,
                dateIso = dateIso,
                kind = kind,
                monedaDetectada = calc.monedaDetectada,
                montoBs = calc.montoBs,
                montoUsd = calc.montoUsd,
                tasaAplicada = calc.tasaAplicada
            )
        )
    }

    suspend fun extractPriceTagFromImage(
        bitmap: Bitmap,
        defaultCurrency: String
    ): Triple<String, Double, String> {
        val text = recognizeText(bitmap)
        val rawText = text.text.trim()
        if (rawText.isBlank()) {
            throw IllegalStateException("No pudimos leer la etiqueta. Escribe el nombre y precio manualmente.")
        }
        val lines = rawText.lines().map { normalizeOcrNumberSpacing(it.trim()) }.filter { it.isNotEmpty() }
        val extraction = extractReceiptAmountAndCurrency(lines, rawText)
            ?: throw IllegalStateException("No encontramos un precio claro en la foto.")
        val currency = if (extraction.second == "VES") "VES" else {
            if (rawText.lowercase().contains("usdt")) "USDT" else "USD"
        }
        val productName = lines.firstOrNull { line ->
            line.any { it.isLetter() } &&
                !line.lowercase().contains("total") &&
                !line.lowercase().contains("precio") &&
                !line.lowercase().contains("iva")
        }?.take(48) ?: "Artículo"

        return Triple(productName, round2(extraction.first), currency)
    }

    fun simulateImpulsePurchase(
        productName: String,
        priceInput: Double,
        currencyInput: String,
        needLevel: NeedLevel,
        primaryGoal: Goal?,
        freePocketBalancePrimary: Double,
        weeklyFreeBudgetPrimary: Double,
        settings: UserSettings
    ): ImpulseAnalysisResult {
        val rate = ExactCurrencyMath.roundRate(settings.exchangeRate)
        val pricePrimary = if (currencyInput.equals(settings.secondaryCurrency, ignoreCase = true)) {
            ExactCurrencyMath.convertBsToUsd(priceInput, rate)
        } else {
            ExactCurrencyMath.roundMoney(priceInput)
        }

        val goalRemaining = primaryGoal?.let { (it.targetPrimary - it.savedPrimary).coerceAtLeast(0.0) } ?: 500.0
        val dailySavingPace = ExactCurrencyMath.multiply(settings.dailyLimitPrimary, 0.25).coerceAtLeast(5.0)
        val delayDays = if (goalRemaining <= 0.0) 0L else ceil(pricePrimary / dailySavingPace).toLong().coerceAtLeast(1L)

        val safeWeeklyBudget = weeklyFreeBudgetPrimary.coerceAtLeast(1.0)
        val weeklyBudgetPercent = ExactCurrencyMath.percentage(pricePrimary, safeWeeklyBudget)

        // 24 months projected value with 6% annual equivalent savings rate
        val futureValuePrimary = ExactCurrencyMath.multiply(pricePrimary, 1.06.pow(2.0))

        val pctOfFreePocket = if (freePocketBalancePrimary > 0.0) {
            ExactCurrencyMath.percentage(pricePrimary, freePocketBalancePrimary)
        } else 100.0

        val goalLabel = primaryGoal?.title ?: "tu meta principal"
        val verdict = when (needLevel) {
            NeedLevel.LOW -> "Este capricho consume el $weeklyBudgetPercent% de tu presupuesto libre semanal ($pctOfFreePocket% de tu Fondo Libre) y retrasa $delayDays días \"$goalLabel\". Enfriarlo 48h suele evitar la compra impulsiva."
            NeedLevel.MEDIUM -> "Aunque puede ser útil, representa el $weeklyBudgetPercent% de tu semana libre y aplaza $delayDays días \"$goalLabel\". Si esperas 48h confirmarás si realmente lo necesitas."
            NeedLevel.HIGH -> "Es un gasto necesario, pero impacta $delayDays días en \"$goalLabel\". Revisa si puedes cubrirlo con tu Fondo Libre sin tocar tu Ahorro Intocable."
        }

        val formulaBreakdown = buildString {
            appendLine("• Conversión exacta: ${round2(priceInput)} $currencyInput = $pricePrimary ${settings.primaryCurrency} (tasa $rate)")
            appendLine("• Ritmo de ahorro estimado: $dailySavingPace ${settings.primaryCurrency}/día")
            appendLine("• Retraso a meta: ceil($pricePrimary / $dailySavingPace) = $delayDays días")
            appendLine("• Impacto semanal: ($pricePrimary / $safeWeeklyBudget) × 100 = $weeklyBudgetPercent%")
            append("• Valor ahorrado a 2 años (6% anual): $pricePrimary × 1.06² = $futureValuePrimary ${settings.primaryCurrency}")
        }

        return ImpulseAnalysisResult(
            productName = productName,
            pricePrimary = pricePrimary,
            delayDays = delayDays,
            weeklyBudgetPercent = weeklyBudgetPercent,
            futureValuePrimary = futureValuePrimary,
            verdict = verdict,
            pythonCodeUsed = formulaBreakdown
        )
    }

    fun runWeeklyAudit(
        transactions: List<TransactionItem>,
        settings: UserSettings
    ): WeeklyAuditReport {
        val expenses = transactions.filter { it.kindEnum == TxKind.EXPENSE }
        if (expenses.isEmpty()) {
            return WeeklyAuditReport(
                headline = "Aún no tienes gastos registrados para analizar.",
                total30DaysPrimary = 0.0,
                antExpenseTotalPrimary = 0.0,
                antExpensePercent = 0.0,
                leaks = listOf(
                    MoneyLeak(
                        title = "Registra tus primeros movimientos",
                        detail = "Usa el botón + para anotar tus gastos diarios en USD o Bolívares.",
                        impactPrimary = 0.0
                    )
                ),
                categories = emptyList(),
                microChallengeTitle = "Reto de inicio: 3 días sin gastos hormiga",
                microChallengeDescription = "Anota cada café, snack o traslado durante 3 días para detectar tus primeros patrones.",
                estimatedWeeklySavingsPrimary = ExactCurrencyMath.multiply(settings.dailyLimitPrimary, 0.2)
            )
        }

        // Strict frozen USD calculation rule: always sum historical montoUsd
        val total = ExactCurrencyMath.sumAmounts(expenses.map { it.frozenUsd })
        val antExpenses = expenses.filter { it.antExpense }
        val antTotal = ExactCurrencyMath.sumAmounts(antExpenses.map { it.frozenUsd })
        val antPercent = ExactCurrencyMath.percentage(antTotal, total)

        val byCategory = expenses.groupBy { it.category }.map { (cat, list) ->
            val catSum = ExactCurrencyMath.sumAmounts(list.map { it.frozenUsd })
            val pct = ExactCurrencyMath.percentage(catSum, total)
            CategoryBreakdownItem(
                category = cat,
                totalPrimary = catSum,
                percentage = pct,
                antCount = list.count { it.antExpense }
            )
        }.sortedByDescending { it.totalPrimary }

        val topCat = byCategory.first()
        val topAntCat = antExpenses.groupBy { it.category }
            .maxByOrNull { (_, list) -> ExactCurrencyMath.sumAmounts(list.map { it.frozenUsd }) }

        val nightExpenses = expenses.filter { it.hourOfDay >= 19 || it.hourOfDay <= 4 }
        val nightSum = ExactCurrencyMath.sumAmounts(nightExpenses.map { it.frozenUsd })

        val leaks = buildList {
            if (topAntCat != null) {
                val sum = ExactCurrencyMath.sumAmounts(topAntCat.value.map { it.frozenUsd })
                add(
                    MoneyLeak(
                        title = "Fuga hormiga en ${topAntCat.key}",
                        detail = "${topAntCat.value.size} compras pequeñas suman $sum ${settings.primaryCurrency}.",
                        impactPrimary = sum
                    )
                )
            }
            if (nightSum > 0.0) {
                add(
                    MoneyLeak(
                        title = "Compras nocturnas (después de las 7 PM)",
                        detail = "${nightExpenses.size} movimientos nocturnos equivalen a $nightSum ${settings.primaryCurrency}.",
                        impactPrimary = nightSum
                    )
                )
            }
            add(
                MoneyLeak(
                    title = "Categoría dominante: ${topCat.category}",
                    detail = "Concentra el ${topCat.percentage}% de tus gastos recientes.",
                    impactPrimary = topCat.totalPrimary
                )
            )
        }.take(3)

        val weeklySavingEst = if (antTotal > 0.0) {
            ExactCurrencyMath.multiply(ExactCurrencyMath.divide(antTotal, 4.0), 0.5).coerceAtLeast(3.0)
        } else {
            ExactCurrencyMath.multiply(ExactCurrencyMath.divide(total, 4.0), 0.1).coerceAtLeast(5.0)
        }

        val headline = if (antPercent >= 25.0) {
            "Tus gastos hormiga representan el $antPercent% de tus salidas."
        } else {
            "Tu categoría principal es ${topCat.category} (${topCat.percentage}% del total)."
        }

        val microTitle = if (topAntCat != null) {
            "Semana sin impulsos en ${topAntCat.key}"
        } else {
            "Tope de ahorro en ${topCat.category}"
        }
        val microDesc = if (topAntCat != null) {
            "Reduce a la mitad tus compras de ${topAntCat.key} esta semana y envía lo ahorrado directo a tu meta principal."
        } else {
            "Reserva un 10% extra antes de gastar en ${topCat.category} y mantén tu gasto diario debajo de ${round2(settings.dailyLimitPrimary)} ${settings.primaryCurrency}."
        }

        return WeeklyAuditReport(
            headline = headline,
            total30DaysPrimary = total,
            antExpenseTotalPrimary = antTotal,
            antExpensePercent = antPercent,
            leaks = leaks,
            categories = byCategory,
            microChallengeTitle = microTitle,
            microChallengeDescription = microDesc,
            estimatedWeeklySavingsPrimary = weeklySavingEst
        )
    }

    // --- On-Device OCR Helpers ---

    private suspend fun recognizeText(bitmap: Bitmap): Text {
        val scaled = scaleBitmapIfNeeded(bitmap)
        val image = InputImage.fromBitmap(scaled, 0)
        return withContext(Dispatchers.Default) {
            recognizer.process(image).awaitTask()
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int = 1280): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    // --- Parsing Helpers ---

    private fun splitClauses(input: String): List<String> {
        val firstPass = input.split(Regex("[\n;]+"))
        val result = mutableListOf<String>()
        val andSplit = Regex("\\s+(?:y|e)\\s+(?=[^0-9]*\\d)", RegexOption.IGNORE_CASE)
        val commaSplit = Regex(",\\s+(?=[^0-9]*\\d)")
        firstPass.forEach { block ->
            block.split(andSplit).forEach { sub ->
                sub.split(commaSplit).forEach { piece ->
                    val trimmed = piece.trim()
                    if (trimmed.isNotEmpty()) result.add(trimmed)
                }
            }
        }
        return result
    }

    private fun parseSingleClause(
        clause: String,
        settings: UserSettings,
        todayIso: String,
        rateHistory: List<DailyRate>,
        preferredKind: TxKind? = null
    ): ParsedCaptureItem? {
        val monedaDetectada = detectMonedaDetectada(clause, isReceiptOrTransfer = false)
        val amount = extractFirstNumber(clause, preferVenezuelanFormat = monedaDetectada == "VES") ?: return null
        if (amount <= 0.0) return null
        val dateIso = extractDateIso(clause, todayIso) ?: todayIso
        val appliedRate = resolveRateForDate(dateIso, rateHistory, settings.exchangeRate)
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = amount,
            monedaDetectada = monedaDetectada,
            tasaDelDia = appliedRate
        )
        val displayCurrency = if (calc.monedaDetectada == "VES") {
            settings.secondaryCurrency
        } else {
            if (clause.lowercase().contains("usdt")) "USDT" else "USD"
        }
        val kind = detectTxKind(clause, preferredKind)
        val category = detectCategory(clause, kind)
        val isAnt = kind == TxKind.EXPENSE && isLikelyAntExpense(clause, category, calc.montoUsd)
        val pocket = suggestPocket(kind, clause, category)

        return ParsedCaptureItem(
            title = cleanTitle(clause, category),
            amount = round2(amount),
            currency = displayCurrency,
            convertedAmountPrimary = calc.montoUsd,
            category = category,
            pocketKindSuggestion = pocket,
            isAntExpense = isAnt,
            merchantRef = null,
            dateIso = dateIso,
            kind = kind,
            monedaDetectada = calc.monedaDetectada,
            montoBs = calc.montoBs,
            montoUsd = calc.montoUsd,
            tasaAplicada = calc.tasaAplicada
        )
    }

    private fun normalizeOcrNumberSpacing(line: String): String {
        // Fix OCR spacing inside Venezuelan numbers like "6. 304, 81" -> "6.304,81"
        return line.replace(Regex("""(\d)\s*([.,])\s*(\d)"""), "$1$2$3")
    }

    private fun extractFirstNumber(text: String, preferVenezuelanFormat: Boolean): Double? {
        val clean = normalizeOcrNumberSpacing(text)
        val match = Regex("""\d+(?:[.,]\d{1,3})*(?:[.,]\d{1,2})?""").find(clean) ?: return null
        return parseFlexibleNumber(match.value, preferVenezuelanFormat)
    }

    private fun extractReceiptAmountAndCurrency(
        lines: List<String>,
        fullRawText: String
    ): Pair<Double, String>? {
        val docCurrency = detectMonedaDetectada(fullRawText, isReceiptOrTransfer = true)

        val tier1Total = mutableListOf<Pair<Double, String>>()
        val tier2Monto = mutableListOf<Pair<Double, String>>()
        val tier3CurrencyLine = mutableListOf<Pair<Double, String>>()
        val tier4Other = mutableListOf<Pair<Double, String>>()

        val metadataSkipRegex = Regex(
            """\b(rif|nit|c\.?i\.?|cedula|tlf|telf|telefono|fecha|hora|lote|terminal|term|afiliado|autoriz|aprob|tarjeta|cuenta|referencia|nro\.?\s*ref)\b"""
        )

        lines.forEach { rawLine ->
            val lower = normalizeAccents(rawLine.lowercase())
            val hasTotalWord = lower.contains("total") && !lower.contains("subtotal")
            val hasMontoWord = listOf("monto", "importe", "a pagar", "pagar", "valor").any { it in lower }

            // Skip pure metadata lines (RIF, date, card, ref, etc.) unless they explicitly hold total/monto
            if (metadataSkipRegex.containsMatchIn(lower) && !hasTotalWord && !hasMontoWord) {
                return@forEach
            }

            // Strip dates, RIF numbers, and percentage markers like "IVA 16%" before extracting amounts
            val sanitizedLine = rawLine
                .replace(Regex("""\b[JVGECjvgce]-?\s*\d{6,10}(?:-\d)?\b"""), " ")
                .replace(Regex("""\b\d{1,4}[/-]\d{1,2}[/-]\d{2,4}\b"""), " ")
                .replace(Regex("""\d+(?:[.,]\d+)?\s*%"""), " ")

            val lineHasExplicitUsd = hasExplicitUsdMarker(rawLine)
            val lineHasExplicitVes = hasExplicitVesMarker(rawLine)
            val lineCurrency = when {
                lineHasExplicitVes && !lineHasExplicitUsd -> "VES"
                lineHasExplicitUsd && !lineHasExplicitVes -> "USD"
                lineHasExplicitVes && lineHasExplicitUsd -> {
                    // Prefer whichever appears right before a number or default to docCurrency
                    if (Regex("""(bs\.?|ves)\s*\d""", RegexOption.IGNORE_CASE).containsMatchIn(rawLine)) "VES"
                    else if (Regex("""(\$|usd|usdt)\s*\d""", RegexOption.IGNORE_CASE).containsMatchIn(rawLine)) "USD"
                    else docCurrency
                }
                else -> docCurrency
            }

            val numbers = Regex("""\d+(?:[.,]\d{3})*(?:[.,]\d{1,2})?""").findAll(sanitizedLine)
                .mapNotNull { m ->
                    val raw = m.value
                    val digitsOnly = raw.filter { it.isDigit() }
                    if (digitsOnly.length >= 9 && !raw.contains('.') && !raw.contains(',')) null
                    else parseFlexibleNumber(raw, preferVenezuelanFormat = lineCurrency == "VES")
                }
                .filter { it in 0.01..500_000_000.0 }
                .toList()

            if (numbers.isNotEmpty()) {
                val maxInLine = numbers.max()
                val pair = maxInLine to lineCurrency
                when {
                    hasTotalWord -> tier1Total.add(pair)
                    hasMontoWord -> tier2Monto.add(pair)
                    lineHasExplicitVes || lineHasExplicitUsd -> tier3CurrencyLine.add(pair)
                    else -> tier4Other.add(pair)
                }
            }
        }

        return tier1Total.maxByOrNull { it.first }
            ?: tier2Monto.maxByOrNull { it.first }
            ?: tier3CurrencyLine.maxByOrNull { it.first }
            ?: tier4Other.maxByOrNull { it.first }
    }

    /**
     * Normalizes Venezuelan numeric formatting (`.` for thousands, `,` for decimals -> e.g. `6.304,81` => `6304.81`)
     * as well as standard dot-decimal numbers (`939.00` => `939.00`).
     */
    private fun parseFlexibleNumber(raw: String, preferVenezuelanFormat: Boolean = true): Double? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val normalized = when {
            // Both '.' and ',' present -> whichever comes last is the decimal separator
            clean.contains(',') && clean.contains('.') -> {
                if (clean.lastIndexOf(',') > clean.lastIndexOf('.')) {
                    // Venezuelan/European: 6.304,81 -> 6304.81
                    clean.replace(".", "").replace(',', '.')
                } else {
                    // US: 6,304.81 -> 6304.81
                    clean.replace(",", "")
                }
            }
            // Only ',' present -> 6304,81 -> 6304.81 (or thousands if > 2 digits after comma)
            clean.contains(',') -> {
                val afterComma = clean.substringAfterLast(',')
                if (afterComma.length <= 2) clean.replace(',', '.')
                else clean.replace(",", "")
            }
            // Multiple '.' present (e.g. 1.250.000) -> always thousands separators
            clean.count { it == '.' } > 1 -> clean.replace(".", "")
            // Single '.' with exactly 3 trailing digits (e.g. 6.304 or 1.500) in VES context -> thousands
            clean.contains('.') -> {
                val afterDot = clean.substringAfterLast('.')
                if (preferVenezuelanFormat && afterDot.length == 3) clean.replace(".", "")
                else clean
            }
            else -> clean
        }
        return normalized.toDoubleOrNull()
    }

    private fun hasExplicitUsdMarker(text: String): Boolean {
        val lower = normalizeAccents(text.lowercase())
        return text.contains("$") ||
            Regex("""\b(usd|usdt|zelle|binance|dolar|dolares)\b""").containsMatchIn(lower)
    }

    private fun hasExplicitVesMarker(text: String): Boolean {
        val lower = normalizeAccents(text.lowercase())
        return lower.contains("bs.") ||
            lower.contains("bs.s") ||
            lower.contains("bs.d") ||
            Regex("""\b(bs|bss|bsd|ves|bolivar|bolivares)\b""").containsMatchIn(lower) ||
            Regex("""\b[jvgec]-?\s*\d{6,10}\b""").containsMatchIn(lower) ||
            Regex("""\brif\b""").containsMatchIn(lower) ||
            Regex("""\biva\s*16\s*%?\b""").containsMatchIn(lower) ||
            Regex("""\b(seniat|pago movil|punto de venta|pos|tdc|tdd|banesco|mercantil|bdv|banco de venezuela|provincial|bbva|bancamiga|bnc|bicentenario|tesoro|banplus|bancaribe|exterior|plaza|caroni|sofitasa|lote|afiliado|terminal)\b""")
                .containsMatchIn(lower)
    }

    /**
     * Strict smart currency classification ("VES" or "USD"):
     * - "VES" if it mentions Bs/Bs./Bs.S/Bs.D/VES/Bolívares, RIF (J-/V-/G-), IVA 16%, or POS / Pago Móvil / national transfer without explicit `$`.
     * - "USD" ONLY if `$`, `USD`, `USDT`, `Zelle` or `Binance` (or dólares) is explicitly present.
     * - Default rule: Tickets, bank slips, or inputs without a clear `$`/USD marker default to "VES".
     */
    private fun detectMonedaDetectada(text: String, isReceiptOrTransfer: Boolean): String {
        val explicitUsd = hasExplicitUsdMarker(text)
        val explicitVes = hasExplicitVesMarker(text)
        return when {
            explicitVes && !explicitUsd -> "VES"
            explicitUsd && !explicitVes -> "USD"
            explicitVes && explicitUsd -> {
                // If receipt has both (e.g. RIF + $ total vs Bs total), prefer explicit $ only if paired with amount and not Bs
                val bsPairedWithNumber = Regex("""(bs\.?s?\.?d?|ves)\s*\d""", RegexOption.IGNORE_CASE).containsMatchIn(text)
                if (bsPairedWithNumber) "VES" else "USD"
            }
            // No clear symbol: default to VES (covers tickets, POS, bank slips, and ambiguous amounts)
            else -> if (isReceiptOrTransfer) "VES" else "VES"
        }
    }

    private fun resolveRateForDate(
        dateIso: String,
        rateHistory: List<DailyRate>,
        fallbackRate: Double
    ): Double {
        val exact = rateHistory.firstOrNull { it.dateIso == dateIso }?.rate
        if (exact != null && exact > 0.0) return ExactCurrencyMath.roundRate(exact)
        val prior = rateHistory
            .filter { it.dateIso <= dateIso && it.rate > 0.0 }
            .maxByOrNull { it.dateIso }
            ?.rate
        return ExactCurrencyMath.roundRate(prior ?: fallbackRate)
    }

    private fun detectTxKind(text: String, preferredKind: TxKind? = null): TxKind {
        val lower = normalizeAccents(text.lowercase())
        val incomeHints = listOf(
            "recibi", "cobre", "ingreso", "sueldo", "nomina", "quincena",
            "me pagaron", "gane", "deposito", "venta", "vendi", "abono",
            "pago recibido", "transferencia recibida", "honorarios", "freelance"
        )
        val expenseHints = listOf(
            "gaste", "pague", "compre", "almuerzo", "cena", "cafe",
            "transporte", "pasaje", "farmacia", "supermercado", "factura"
        )
        return when {
            incomeHints.any { it in lower } -> TxKind.INCOME
            expenseHints.any { it in lower } -> TxKind.EXPENSE
            else -> preferredKind ?: TxKind.EXPENSE
        }
    }

    private fun detectCategory(text: String, kind: TxKind = TxKind.EXPENSE): String {
        val lower = normalizeAccents(text.lowercase())
        if (kind != TxKind.EXPENSE) {
            return when {
                listOf("pago", "cobre", "cobro", "transferencia", "recibi", "reembolso", "devolucion")
                    .any { it in lower } -> "Pago recibido"
                listOf("ahorro", "extra", "bono", "propina", "interes", "premio", "rendimiento")
                    .any { it in lower } -> "Ahorro extra"
                listOf("sueldo", "nomina", "quincena", "salario", "venta", "vendi", "cliente", "trabajo", "proyecto", "freelance", "honorarios")
                    .any { it in lower } -> "Trabajo/Ventas"
                else -> "Trabajo/Ventas"
            }
        }
        return when {
            listOf("cafe", "café", "espresso", "latte", "helado", "dulce", "snack", "galleta", "refresco", "chucheria", "empanada", "delivery", "pedidosya", "yummy", "domicilio", "antojo", "cerveza", "netflix", "spotify", "streaming", "suscripcion", "gusto", "hormiga")
                .any { it in lower } -> "Gustos/Hormiga"
            listOf("almuerzo", "cena", "desayuno", "comida", "restaurante", "pizza", "hamburguesa", "arepa", "mercado", "supermercado", "panaderia")
                .any { it in lower } -> "Comida"
            listOf("pasaje", "taxi", "ridery", "yummy rides", "metro", "gasolina", "autobus", "transporte", "estacionamiento", "uber")
                .any { it in lower } -> "Transporte"
            listOf("alquiler", "renta", "luz", "agua", "internet", "condominio", "telefono", "cantv", "fibex", "inter", "servicio", "gas")
                .any { it in lower } -> "Servicios"
            listOf("farmacia", "farmatodo", "locatel", "medico", "consulta", "medicina", "pastilla", "salud", "laboratorio")
                .any { it in lower } -> "Salud"
            listOf("ropa", "zapatos", "tienda", "camisa", "regalo", "compra")
                .any { it in lower } -> "Compras"
            else -> "Otros"
        }
    }

    private fun isLikelyAntExpense(text: String, category: String, amountPrimary: Double): Boolean {
        val lower = normalizeAccents(text.lowercase())
        if (category == "Gustos/Hormiga") return true
        if (listOf("antojo", "dulce", "propina", "cerveza", "snack", "cafe").any { it in lower }) return true
        return amountPrimary <= 8.0 && category != "Servicios" && category != "Salud"
    }

    private fun suggestPocket(kind: TxKind, text: String, category: String): PocketKind {
        val lower = normalizeAccents(text.lowercase())
        if (listOf("preste", "prestamo", "por cobrar", "me debe").any { it in lower }) {
            return PocketKind.RECEIVABLE
        }
        if (kind == TxKind.INCOME) return PocketKind.FREE
        return when (category) {
            "Servicios", "Salud" -> PocketKind.FIXED
            else -> PocketKind.FREE
        }
    }

    private fun cleanTitle(clause: String, fallbackCategory: String): String {
        var cleaned = clause
            .replace(Regex("""\b(gast[eé]|pagu[eé]|compr[eé]|recib[ií]|cobr[eé]|en|de|por|para|un|una|el|la|los|las|usd|usdt|bs\.?|ves|d[oó]lares|bol[ií]vares)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\$\s*\d+(?:[.,]\d+)?"""), " ")
            .replace(Regex("""\d+(?:[.,]\d+)?"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        if (cleaned.length < 2) cleaned = fallbackCategory
        return cleaned.take(48)
    }

    private fun extractDateIso(text: String, todayIso: String): String? {
        Regex("""(\d{4})-(\d{2})-(\d{2})""").find(text)?.let { m ->
            return m.value
        }
        Regex("""(\d{2})/(\d{2})/(\d{4})""").find(text)?.let { m ->
            val (dd, mm, yyyy) = m.destructured
            return "$yyyy-$mm-$dd"
        }
        val lower = normalizeAccents(text.lowercase())
        if (Regex("""\banteayer\b""").containsMatchIn(lower)) {
            return shiftIsoDate(todayIso, -2)
        }
        if (Regex("""\bayer\b""").containsMatchIn(lower)) {
            return shiftIsoDate(todayIso, -1)
        }
        return null
    }

    private fun shiftIsoDate(baseIso: String, daysOffset: Int): String {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = fmt.parse(baseIso) ?: return baseIso
            val cal = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.DAY_OF_YEAR, daysOffset)
            }
            fmt.format(cal.time)
        } catch (_: Exception) {
            baseIso
        }
    }

    private fun extractReference(lines: List<String>): String? {
        lines.forEach { line ->
            val lower = line.lowercase()
            if ("ref" in lower || "comprobante" in lower || "operaci" in lower) {
                return line.take(60)
            }
        }
        return null
    }

    private fun extractMerchantTitle(lines: List<String>): String {
        val candidate = lines.firstOrNull { line ->
            val lower = line.lowercase()
            line.any { it.isLetter() } &&
                line.length >= 3 &&
                !lower.contains("rif") &&
                !lower.contains("seniat") &&
                !lower.contains("factura") &&
                !lower.contains("comprobante")
        }
        return candidate?.take(44) ?: "Comprobante escaneado"
    }

    private fun normalizeAccents(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD).replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    private fun round2(v: Double): Double = ExactCurrencyMath.roundMoney(v)
}
