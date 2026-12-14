package com.example.data.remote

import com.example.data.model.RateOrigin
import com.example.util.ExactCurrencyMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ExchangeRatesSnapshot(
    val officialBcvRate: Double? = null,
    val parallelUsdtRate: Double? = null,
    val providerName: String = ""
)

sealed interface FetchRatesResult {
    data class Success(
        val appliedRate: Double,
        val officialBcvRate: Double?,
        val parallelUsdtRate: Double?,
        val origin: RateOrigin,
        val fetchedAtMillis: Long
    ) : FetchRatesResult

    data class Offline(val reason: String) : FetchRatesResult
}

/**
 * Fetches public Venezuelan USD (BCV) and USDT/Paralelo rates without API keys:
 * 1. Primary: https://ve.dolarapi.com/v1/dolares (4s timeout)
 * 2. Fallback: https://bcv.today/api/v1/rate.json (4s timeout)
 */
class ExchangeRateService(
    private val httpGet: suspend (String) -> String = ::defaultHttpGet
) {
    companion object {
        const val DOLAR_API_URL = "https://ve.dolarapi.com/v1/dolares"
        const val BCV_TODAY_URL = "https://bcv.today/api/v1/rate.json"
        const val REQUEST_TIMEOUT_MS = 4_000L

        private suspend fun defaultHttpGet(urlString: String): String = withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(urlString)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = REQUEST_TIMEOUT_MS.toInt()
                    readTimeout = REQUEST_TIMEOUT_MS.toInt()
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "MetaClara-Android/1.0")
                }
                val status = connection.responseCode
                if (status !in 200..299) {
                    throw IllegalStateException("HTTP $status from $urlString")
                }
                BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun fetchExchangeRates(primaryCurrency: String): FetchRatesResult {
        val wantsUsdt = primaryCurrency.equals("USDT", ignoreCase = true)

        // 1. Primary source: ve.dolarapi.com (strict 4s timeout)
        val primarySnapshot = withTimeoutOrNull(REQUEST_TIMEOUT_MS) {
            runCatching {
                val raw = httpGet(DOLAR_API_URL)
                parseDolarApiJson(raw)
            }.getOrNull()
        }

        if (primarySnapshot != null) {
            val selectedRate = if (wantsUsdt) {
                primarySnapshot.parallelUsdtRate ?: primarySnapshot.officialBcvRate
            } else {
                primarySnapshot.officialBcvRate
            }
            if (selectedRate != null && selectedRate > 0.0) {
                val origin = if (wantsUsdt && primarySnapshot.parallelUsdtRate != null) {
                    RateOrigin.AUTO_USDT
                } else {
                    RateOrigin.AUTO_BCV
                }
                return FetchRatesResult.Success(
                    appliedRate = ExactCurrencyMath.roundRate(selectedRate),
                    officialBcvRate = primarySnapshot.officialBcvRate?.let { ExactCurrencyMath.roundRate(it) },
                    parallelUsdtRate = primarySnapshot.parallelUsdtRate?.let { ExactCurrencyMath.roundRate(it) },
                    origin = origin,
                    fetchedAtMillis = System.currentTimeMillis()
                )
            }
        }

        // 2. Fallback source: bcv.today (strict 4s timeout)
        val fallbackSnapshot = withTimeoutOrNull(REQUEST_TIMEOUT_MS) {
            runCatching {
                val raw = httpGet(BCV_TODAY_URL)
                parseBcvTodayJson(raw)
            }.getOrNull()
        }

        val fallbackUsdRate = fallbackSnapshot?.officialBcvRate
        if (fallbackUsdRate != null && fallbackUsdRate > 0.0) {
            // bcv.today returns the official BCV USD rate; apply directly for USD, or if USDT has no parallel rate
            return FetchRatesResult.Success(
                appliedRate = ExactCurrencyMath.roundRate(fallbackUsdRate),
                officialBcvRate = ExactCurrencyMath.roundRate(fallbackUsdRate),
                parallelUsdtRate = fallbackSnapshot.parallelUsdtRate?.let { ExactCurrencyMath.roundRate(it) },
                origin = RateOrigin.AUTO_BCV,
                fetchedAtMillis = System.currentTimeMillis()
            )
        }

        return FetchRatesResult.Offline("Sin conexión o servidores no disponibles")
    }

    internal fun parseDolarApiJson(rawJson: String): ExchangeRatesSnapshot {
        val objects = splitJsonArrayObjects(rawJson)
        var official: Double? = null
        var parallel: Double? = null
        var bitcoin: Double? = null

        for (obj in objects) {
            val fuente = extractJsonStringField(obj, "fuente")?.lowercase() ?: continue
            val promedio = extractJsonDoubleField(obj, "promedio")
                ?: extractJsonDoubleField(obj, "venta")
                ?: extractJsonDoubleField(obj, "compra")
            if (promedio == null || promedio <= 0.0) continue

            when (fuente) {
                "oficial" -> official = promedio
                "paralelo" -> parallel = promedio
                "bitcoin" -> bitcoin = promedio
            }
        }

        return ExchangeRatesSnapshot(
            officialBcvRate = official,
            parallelUsdtRate = parallel ?: bitcoin,
            providerName = "DolarApi"
        )
    }

    internal fun parseBcvTodayJson(rawJson: String): ExchangeRatesSnapshot {
        val usd = extractJsonDoubleField(rawJson, "USD")
            ?: extractJsonDoubleField(rawJson, "usd")
        val usdt = extractJsonDoubleField(rawJson, "USDT")
            ?: extractJsonDoubleField(rawJson, "paralelo")
        return ExchangeRatesSnapshot(
            officialBcvRate = usd?.takeIf { it > 0.0 },
            parallelUsdtRate = usdt?.takeIf { it > 0.0 },
            providerName = "BCV.Today"
        )
    }

    private fun splitJsonArrayObjects(json: String): List<String> {
        val objects = mutableListOf<String>()
        var depth = 0
        var inQuotes = false
        var escaped = false
        var startIdx = -1

        for (i in json.indices) {
            val ch = json[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inQuotes) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inQuotes = !inQuotes
                continue
            }
            if (inQuotes) continue

            if (ch == '{') {
                if (depth == 0) startIdx = i
                depth++
            } else if (ch == '}') {
                depth--
                if (depth == 0 && startIdx >= 0) {
                    objects.add(json.substring(startIdx, i + 1))
                    startIdx = -1
                }
            }
        }
        return objects
    }

    private fun extractJsonStringField(objJson: String, key: String): String? {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"([^"]*)"""")
        return regex.find(objJson)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun extractJsonDoubleField(objJson: String, key: String): Double? {
        val numericRegex = Regex(""""${Regex.escape(key)}"\s*:\s*([0-9]+(?:[.,][0-9]+)?)""")
        numericRegex.find(objJson)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()?.let {
            return it
        }
        val quotedRegex = Regex(""""${Regex.escape(key)}"\s*:\s*"([0-9]+(?:[.,][0-9]+)?)"""")
        return quotedRegex.find(objJson)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
    }
}
