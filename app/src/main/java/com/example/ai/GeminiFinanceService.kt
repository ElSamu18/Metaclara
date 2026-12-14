package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CategoryBreakdownItem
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
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.CodeExecutionResultPart
import com.google.firebase.ai.type.ExecutableCodePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import com.google.firebase.ai.type.thinkingConfig as buildThinkingConfig

private const val TAG = "GeminiFinanceService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiFinanceService {

    // Schema for multimodal / text / voice transaction extraction
    private val captureSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Nombre corto del gasto o ingreso en español"),
                        "amount" to Schema.double(description = "Monto numérico positivo extraído tal cual aparece"),
                        "currency" to Schema.string(description = "Código de moneda ISO: USD, USDT o VES (Bolívares)"),
                        "category" to Schema.string(description = "Categoría: Café y Snacks, Comida, Delivery, Transporte, Suscripciones, Vivienda y Servicios, Compras, Salud, Ingreso, Otros"),
                        "pocket_suggestion" to Schema.enumeration(
                            values = listOf("SAVINGS", "FIXED", "FREE", "RECEIVABLE"),
                            description = "Bolsillo sugerido"
                        ),
                        "is_ant_expense" to Schema.boolean(description = "true si es gasto hormiga evitable (café, snack, delivery, antojo pequeño, suscripción ociosa)"),
                        "tx_kind" to Schema.enumeration(
                            values = listOf("EXPENSE", "INCOME"),
                            description = "EXPENSE si es gasto, INCOME si es ingreso"
                        ),
                        "merchant_ref" to Schema.string(description = "Comercio, referencia bancaria o nota breve", nullable = true),
                        "date_iso" to Schema.string(description = "Fecha YYYY-MM-DD")
                    ),
                    optionalProperties = listOf("merchant_ref")
                ),
                description = "Lista de movimientos extraídos"
            )
        )
    )

    private val priceTagSchema = Schema.obj(
        properties = mapOf(
            "product_name" to Schema.string(description = "Nombre del producto en la etiqueta o foto"),
            "price" to Schema.double(description = "Precio numérico encontrado"),
            "currency" to Schema.string(description = "Código de moneda detectado")
        )
    )

    private fun captureConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = captureSchema
        maxOutputTokens = 8192
        thinkingConfig = buildThinkingConfig {
            thinkingLevel = level
        }
    }

    private fun priceTagConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = priceTagSchema
        maxOutputTokens = 2048
        thinkingConfig = buildThinkingConfig {
            thinkingLevel = level
        }
    }

    private fun codeExecConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 8192
        thinkingConfig = buildThinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryCaptureModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = captureConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCaptureModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = captureConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryPriceTagModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = priceTagConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPriceTagModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = priceTagConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryCodeExecModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = codeExecConfig(ThinkingLevel.LOW),
            tools = listOf(Tool.codeExecution())
        )
    }

    private val fallbackCodeExecModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = codeExecConfig(ThinkingLevel.MINIMAL),
            tools = listOf(Tool.codeExecution())
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun parseNaturalText(
        textInput: String,
        settings: UserSettings,
        todayIso: String
    ): List<ParsedCaptureItem> {
        val prompt = """
            Eres el motor extractor financiero de MetaClara.
            Fecha de hoy: $todayIso
            Moneda principal del usuario: ${settings.primaryCurrency}
            Moneda secundaria del usuario: ${settings.secondaryCurrency} (1 ${settings.primaryCurrency} = ${settings.exchangeRate} ${settings.secondaryCurrency})
            
            Extrae TODOS los gastos o ingresos mencionados en este texto del usuario (si menciona varios ítems, devuélvelos todos por separado en el array `items`):
            "$textInput"
            
            Reglas:
            - Si no especifica moneda, asume ${settings.primaryCurrency}.
            - Clasifica `is_ant_expense = true` para gastos pequeños, impulsivos o evitables (café, snacks, bebidas, delivery, propinas extra, suscripciones de entretenimiento).
            - Devuelve títulos claros en español.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryCaptureModel, fallbackCaptureModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseAndConvertCaptureItems(jsonStr, settings, todayIso)
    }

    suspend fun parseVoiceAudio(
        audioBytes: ByteArray,
        mimeType: String,
        settings: UserSettings,
        todayIso: String
    ): List<ParsedCaptureItem> {
        val promptContent = content {
            inlineData(audioBytes, mimeType)
            text(
                """
                Escucha esta nota de voz financiera en español.
                Fecha de hoy: $todayIso
                Moneda principal: ${settings.primaryCurrency}
                Moneda secundaria: ${settings.secondaryCurrency}
                Extrae todos los gastos o ingresos mencionados en `items`, con su monto, moneda, categoría, bolsillo sugerido y si es gasto hormiga (`is_ant_expense`).
                """.trimIndent()
            )
        }

        val jsonStr = runWithFallback(primaryCaptureModel, fallbackCaptureModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseAndConvertCaptureItems(jsonStr, settings, todayIso)
    }

    suspend fun parseReceiptOrTransferImage(
        bitmap: Bitmap,
        settings: UserSettings,
        todayIso: String
    ): List<ParsedCaptureItem> {
        val scaled = scaleBitmapIfNeeded(bitmap)
        val promptContent = content {
            image(scaled)
            text(
                """
                Analiza esta imagen (puede ser un ticket de compra físico o una captura de pantalla de transferencia bancaria / pago móvil).
                Fecha de hoy por defecto: $todayIso
                Moneda principal del usuario: ${settings.primaryCurrency}
                Moneda secundaria: ${settings.secondaryCurrency}
                
                Extrae el monto total, la moneda, la fecha en YYYY-MM-DD, el comercio o número de referencia en `merchant_ref`, la categoría más precisa, el bolsillo sugerido y clasifica `is_ant_expense` (`true` si es gasto hormiga como café, snack, comida rápida, recarga pequeña, etc.).
                """.trimIndent()
            )
        }

        val jsonStr = runWithFallback(primaryCaptureModel, fallbackCaptureModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseAndConvertCaptureItems(jsonStr, settings, todayIso)
    }

    suspend fun extractPriceTagFromImage(
        bitmap: Bitmap,
        defaultCurrency: String
    ): Triple<String, Double, String> {
        val scaled = scaleBitmapIfNeeded(bitmap)
        val promptContent = content {
            image(scaled)
            text(
                "Lee la etiqueta de precio o producto en esta foto. Devuelve el nombre del producto, el precio numérico y la moneda (por defecto $defaultCurrency)."
            )
        }
        val jsonStr = runWithFallback(primaryPriceTagModel, fallbackPriceTagModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val obj = JSONObject(jsonStr)
        val name = obj.optString("product_name", "Artículo")
        val price = obj.optDouble("price", 0.0).coerceAtLeast(0.01)
        val curr = obj.optString("currency", defaultCurrency).uppercase().take(6).ifBlank { defaultCurrency }
        return Triple(name, price, curr)
    }

    /**
     * Converts any non-primary currency amounts using mandatory Gemini Python Code Execution.
     */
    private suspend fun parseAndConvertCaptureItems(
        jsonString: String,
        settings: UserSettings,
        todayIso: String
    ): List<ParsedCaptureItem> {
        if (jsonString.isBlank()) throw IllegalStateException("La IA devolvió una respuesta vacía.")
        val root = JSONObject(jsonString)
        val array = root.optJSONArray("items") ?: JSONArray()
        if (array.length() == 0) {
            throw IllegalStateException("No se detectaron montos o conceptos válidos.")
        }

        val rawItems = (0 until array.length()).map { idx ->
            val o = array.getJSONObject(idx)
            val curr = o.optString("currency", settings.primaryCurrency).uppercase().take(6)
                .ifBlank { settings.primaryCurrency }
            val amt = o.optDouble("amount", 0.0).coerceAtLeast(0.01)
            val pocketStr = o.optString("pocket_suggestion", "FREE")
            val kindStr = o.optString("tx_kind", "EXPENSE")
            ParsedCaptureItem(
                title = o.optString("title", "Movimiento").take(100),
                amount = amt,
                currency = curr,
                convertedAmountPrimary = amt,
                category = o.optString("category", "Otros").take(40),
                pocketKindSuggestion = PocketKind.entries.firstOrNull { it.name == pocketStr } ?: PocketKind.FREE,
                isAntExpense = o.optBoolean("is_ant_expense", false),
                merchantRef = o.optString("merchant_ref", "").takeIf { it.isNotBlank() && it != "null" },
                dateIso = o.optString("date_iso", todayIso).take(20).ifBlank { todayIso },
                kind = TxKind.entries.firstOrNull { it.name == kindStr } ?: TxKind.EXPENSE
            )
        }

        val needsConversion = rawItems.any { !it.currency.equals(settings.primaryCurrency, ignoreCase = true) }
        if (!needsConversion || settings.exchangeRate <= 0.0) {
            return rawItems
        }

        // Mandatory Code Execution for exact currency conversion math
        val inputsList = rawItems.mapIndexed { index, item ->
            mapOf(
                "index" to index,
                "amount" to item.amount,
                "currency" to item.currency
            )
        }
        val convPrompt = """
            Usa tu herramienta de ejecución de código Python (code_execution) obligatoriamente para convertir cada monto a ${settings.primaryCurrency}.
            Reglas de conversión:
            - Tasa activa: 1 ${settings.primaryCurrency} = ${settings.exchangeRate} ${settings.secondaryCurrency}.
            - Si currency == "${settings.primaryCurrency}", el resultado es amount redondeado a 2 decimales.
            - Si currency == "${settings.secondaryCurrency}", calcula round(amount / ${settings.exchangeRate}, 2).
            - Para cualquier otra moneda distinta, usa tasa aproximada en Python y redondea a 2 decimales.
            
            Datos de entrada: ${JSONArray(inputsList)}
            
            Al final de tu respuesta, escribe ÚNICAMENTE un bloque JSON delimitado por:
            RESULT_JSON_START
            {"converted": [monto0, monto1, ...]}
            RESULT_JSON_END
        """.trimIndent()

        val response = runWithFallback(primaryCodeExecModel, fallbackCodeExecModel) { model ->
            model.generateContent(convPrompt)
        }
        val fullText = extractTextFromCandidates(response)
        val jsonPayload = extractDelimitedJson(fullText)
        val convertedArr = JSONObject(jsonPayload).optJSONArray("converted")
        return rawItems.mapIndexed { idx, item ->
            val conv = convertedArr?.optDouble(idx, item.amount) ?: item.amount
            item.copy(convertedAmountPrimary = conv.coerceAtLeast(0.01))
        }
    }

    /**
     * Anti-Impulse Simulator ("¿Me lo compro?") using mandatory Code Execution for every math metric.
     */
    suspend fun simulateImpulsePurchase(
        productName: String,
        priceInput: Double,
        currencyInput: String,
        needLevel: NeedLevel,
        primaryGoal: Goal?,
        freePocketBalancePrimary: Double,
        weeklyFreeBudgetPrimary: Double,
        settings: UserSettings
    ): ImpulseAnalysisResult {
        val goalTitle = primaryGoal?.title ?: "Meta de Ahorro"
        val goalRemaining = ((primaryGoal?.targetPrimary ?: 2000.0) - (primaryGoal?.savedPrimary ?: 0.0)).coerceAtLeast(0.0)
        val dailySavingPace = (settings.dailyLimitPrimary * 0.35).coerceAtLeast(5.0)

        val prompt = """
            Eres el simulador anti-impulsos de MetaClara.
            DEBES usar la herramienta de ejecución de código Python (code_execution) para calcular TODOS los valores numéricos exactos (prohibido estimar mentalmente).
            
            Datos del usuario:
            - Producto: "$productName"
            - Precio ingresado: $priceInput $currencyInput
            - Nivel de necesidad: ${needLevel.labelEs} (${needLevel.name})
            - Moneda principal: ${settings.primaryCurrency}
            - Moneda secundaria: ${settings.secondaryCurrency} (1 ${settings.primaryCurrency} = ${settings.exchangeRate} ${settings.secondaryCurrency})
            - Meta principal: "$goalTitle", faltan $goalRemaining ${settings.primaryCurrency}
            - Ritmo de ahorro diario estimado: $dailySavingPace ${settings.primaryCurrency}/día
            - Presupuesto libre semanal: $weeklyFreeBudgetPrimary ${settings.primaryCurrency}
            - Saldo actual en Fondo Libre: $freePocketBalancePrimary ${settings.primaryCurrency}
            
            Calcula en Python:
            1. `price_primary`: si currencyInput == "${settings.secondaryCurrency}", priceInput / ${settings.exchangeRate}; si es "${settings.primaryCurrency}", priceInput. Redondea a 2 decimales.
            2. `delay_days`: int(math.ceil(price_primary / $dailySavingPace)) si falta dinero para la meta (mínimo 1 si price_primary > 0).
            3. `weekly_budget_percent`: round((price_primary / max($weeklyFreeBudgetPrimary, 1.0)) * 100, 1).
            4. `future_value_primary`: valor si ahorra e invierte ese monto al 8% anual por 2 años: round(price_primary * (1.08 ** 2), 2).
            
            Redacta un veredicto breve, claro y empático en español (máximo 220 caracteres) considerando el nivel de necesidad (${needLevel.labelEs}) y los números reales calculados por Python.
            
            Devuelve al final el JSON exacto delimitado por:
            RESULT_JSON_START
            {
              "price_primary": 0.0,
              "delay_days": 0,
              "weekly_budget_percent": 0.0,
              "future_value_primary": 0.0,
              "verdict": "..."
            }
            RESULT_JSON_END
        """.trimIndent()

        val response = runWithFallback(primaryCodeExecModel, fallbackCodeExecModel) { model ->
            model.generateContent(prompt)
        }

        val fullText = extractTextFromCandidates(response)
        val codeExecuted = extractExecutedCode(response)
        val obj = JSONObject(extractDelimitedJson(fullText))

        return ImpulseAnalysisResult(
            productName = productName,
            pricePrimary = obj.optDouble("price_primary", priceInput).coerceAtLeast(0.01),
            delayDays = obj.optLong("delay_days", 1L).coerceAtLeast(0L),
            weeklyBudgetPercent = obj.optDouble("weekly_budget_percent", 0.0).coerceAtLeast(0.0),
            futureValuePrimary = obj.optDouble("future_value_primary", priceInput).coerceAtLeast(0.0),
            verdict = obj.optString("verdict", "Evalúa esperar 48 horas antes de decidir."),
            pythonCodeUsed = codeExecuted
        )
    }

    /**
     * Weekly AI Auditor: uses mandatory Python Code Execution to analyze 30 days of transactions.
     */
    suspend fun runWeeklyAudit(
        transactions: List<TransactionItem>,
        settings: UserSettings
    ): WeeklyAuditReport {
        val compactTx = transactions.take(80).map { tx ->
            mapOf(
                "title" to tx.title,
                "kind" to tx.kind,
                "amount" to tx.amountPrimary,
                "category" to tx.category,
                "ant" to tx.antExpense,
                "hour" to tx.hourOfDay,
                "date" to tx.dateIso
            )
        }

        val prompt = """
            Eres el Auditor Financiero IA de MetaClara.
            DEBES ejecutar código Python con la herramienta `code_execution` para procesar el historial de movimientos de los últimos 30 días (sumas, porcentajes, agrupación por categoría y detección de las 3 fugas principales por categoría o franja horaria). Prohibido calcular cifras a ojo.
            
            Moneda principal: ${settings.primaryCurrency}
            Movimientos: ${JSONArray(compactTx)}
            
            Calcula en Python (filtrando solo `kind == "EXPENSE"`):
            1. `total_30_days`: suma total de gastos en ${settings.primaryCurrency} (redondeado a 2 decimales).
            2. `ant_total`: suma de gastos con `ant == True` (redondeado a 2 decimales).
            3. `ant_percent`: porcentaje de `ant_total` sobre `total_30_days` (1 decimal).
            4. `categories`: lista ordenada de mayor a menor gasto con `{"category": str, "total": float, "percent": float, "ant_count": int}`.
            5. `leaks`: las 3 principales fugas de dinero detectadas (por ejemplo horario nocturno >= 20h, categoría repetitiva o gastos hormiga) con `{"title": str, "detail": str, "impact": float}`.
            6. Propón 1 micro-reto accionable para esta semana (`micro_challenge_title`, `micro_challenge_description`, `estimated_weekly_savings`).
            
            Devuelve el resultado final en español delimitado exactamente por:
            RESULT_JSON_START
            {
              "headline": "Diagnóstico breve de 1 frase",
              "total_30_days": 0.0,
              "ant_total": 0.0,
              "ant_percent": 0.0,
              "leaks": [
                {"title": "...", "detail": "...", "impact": 0.0}
              ],
              "categories": [
                {"category": "...", "total": 0.0, "percent": 0.0, "ant_count": 0}
              ],
              "micro_challenge_title": "...",
              "micro_challenge_description": "...",
              "estimated_weekly_savings": 0.0
            }
            RESULT_JSON_END
        """.trimIndent()

        val response = runWithFallback(primaryCodeExecModel, fallbackCodeExecModel) { model ->
            model.generateContent(prompt)
        }

        val fullText = extractTextFromCandidates(response)
        val obj = JSONObject(extractDelimitedJson(fullText))

        val leaksArr = obj.optJSONArray("leaks") ?: JSONArray()
        val leaks = (0 until leaksArr.length()).map { i ->
            val l = leaksArr.getJSONObject(i)
            MoneyLeak(
                title = l.optString("title", "Fuga detectada"),
                detail = l.optString("detail", ""),
                impactPrimary = l.optDouble("impact", 0.0)
            )
        }

        val catArr = obj.optJSONArray("categories") ?: JSONArray()
        val categories = (0 until catArr.length()).map { i ->
            val c = catArr.getJSONObject(i)
            CategoryBreakdownItem(
                category = c.optString("category", "Otros"),
                totalPrimary = c.optDouble("total", 0.0),
                percentage = c.optDouble("percent", 0.0),
                antCount = c.optInt("ant_count", 0)
            )
        }

        return WeeklyAuditReport(
            headline = obj.optString("headline", "Resumen de los últimos 30 días"),
            total30DaysPrimary = obj.optDouble("total_30_days", 0.0),
            antExpenseTotalPrimary = obj.optDouble("ant_total", 0.0),
            antExpensePercent = obj.optDouble("ant_percent", 0.0),
            leaks = leaks,
            categories = categories,
            microChallengeTitle = obj.optString("micro_challenge_title", "Semana sin gastos hormiga"),
            microChallengeDescription = obj.optString("micro_challenge_description", "Evita compras impulsivas durante 5 días."),
            estimatedWeeklySavingsPrimary = obj.optDouble("estimated_weekly_savings", 15.0)
        )
    }

    private fun extractTextFromCandidates(response: com.google.firebase.ai.type.GenerateContentResponse): String {
        val sb = StringBuilder()
        response.candidates.firstOrNull()?.content?.parts?.forEach { part ->
            if (part is TextPart) {
                sb.append(part.text)
            }
        }
        val combined = sb.toString()
        return if (combined.isNotBlank()) combined else response.text.orEmpty()
    }

    private fun extractExecutedCode(response: com.google.firebase.ai.type.GenerateContentResponse): String {
        val parts = response.candidates.firstOrNull()?.content?.parts ?: return ""
        val exec = parts.filterIsInstance<ExecutableCodePart>().joinToString("\n") { it.code }
        val res = parts.filterIsInstance<CodeExecutionResultPart>().joinToString("\n") { it.output }
        return listOf(exec, res).filter { it.isNotBlank() }.joinToString("\n---\n")
    }

    private fun extractDelimitedJson(raw: String): String {
        val startMarker = "RESULT_JSON_START"
        val endMarker = "RESULT_JSON_END"
        val startIdx = raw.indexOf(startMarker)
        val endIdx = raw.indexOf(endMarker)
        val slice = if (startIdx != -1 && endIdx > startIdx) {
            raw.substring(startIdx + startMarker.length, endIdx).trim()
        } else {
            val firstBrace = raw.indexOf('{')
            val lastBrace = raw.lastIndexOf('}')
            if (firstBrace != -1 && lastBrace > firstBrace) {
                raw.substring(firstBrace, lastBrace + 1)
            } else {
                throw IllegalStateException("No se pudo interpretar el resultado numérico de la IA.")
            }
        }
        return slice.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int = 1440): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
