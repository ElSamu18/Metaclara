package com.example

import com.example.data.model.RateOrigin
import com.example.data.remote.ExchangeRateService
import com.example.data.remote.FetchRatesResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeRateServiceTest {

    private val sampleDolarApiPayload = """
        [
          {
            "fuente": "oficial",
            "nombre": "Oficial",
            "compra": null,
            "venta": null,
            "promedio": 939.56,
            "fechaActualizacion": "2026-12-14T14:00:00.000Z"
          },
          {
            "fuente": "paralelo",
            "nombre": "Paralelo",
            "compra": null,
            "venta": null,
            "promedio": 965.20,
            "fechaActualizacion": "2026-12-14T14:00:00.000Z"
          }
        ]
    """.trimIndent()

    private val sampleBcvTodayPayload = """
        {"USD": 939.56, "EUR": 988.10}
    """.trimIndent()

    @Test
    fun primaryDolarApiSelectsOfficialForUsdAndParallelForUsdt() = runBlocking {
        val service = ExchangeRateService { url ->
            assertEquals(ExchangeRateService.DOLAR_API_URL, url)
            sampleDolarApiPayload
        }

        val usdResult = service.fetchExchangeRates("USD") as FetchRatesResult.Success
        assertEquals(939.56, usdResult.appliedRate, 0.0001)
        assertEquals(RateOrigin.AUTO_BCV, usdResult.origin)
        assertEquals(939.56, usdResult.officialBcvRate!!, 0.0001)
        assertEquals(965.20, usdResult.parallelUsdtRate!!, 0.0001)

        val usdtResult = service.fetchExchangeRates("USDT") as FetchRatesResult.Success
        assertEquals(965.20, usdtResult.appliedRate, 0.0001)
        assertEquals(RateOrigin.AUTO_USDT, usdtResult.origin)
    }

    @Test
    fun primaryFallsBackToBitcoinWhenParaleloMissing() = runBlocking {
        val payloadWithBitcoin = """
            [
              {"fuente": "oficial", "promedio": 939.56},
              {"fuente": "bitcoin", "promedio": 958.40}
            ]
        """.trimIndent()
        val service = ExchangeRateService { payloadWithBitcoin }

        val usdtResult = service.fetchExchangeRates("USDT") as FetchRatesResult.Success
        assertEquals(958.40, usdtResult.appliedRate, 0.0001)
        assertEquals(RateOrigin.AUTO_USDT, usdtResult.origin)
    }

    @Test
    fun fallsBackToBcvTodayWhenDolarApiFailsOrTimesOut() = runBlocking {
        val calledUrls = mutableListOf<String>()
        val serviceAfterError = ExchangeRateService { url ->
            calledUrls.add(url)
            if (url == ExchangeRateService.DOLAR_API_URL) {
                throw IllegalStateException("Network error")
            }
            sampleBcvTodayPayload
        }

        val fallbackOnError = serviceAfterError.fetchExchangeRates("USD") as FetchRatesResult.Success
        assertEquals(939.56, fallbackOnError.appliedRate, 0.0001)
        assertEquals(RateOrigin.AUTO_BCV, fallbackOnError.origin)
        assertEquals(listOf(ExchangeRateService.DOLAR_API_URL, ExchangeRateService.BCV_TODAY_URL), calledUrls)

        val serviceAfterTimeout = ExchangeRateService { url ->
            if (url == ExchangeRateService.DOLAR_API_URL) {
                delay(4_500L)
                sampleDolarApiPayload
            } else {
                sampleBcvTodayPayload
            }
        }
        val fallbackOnTimeout = serviceAfterTimeout.fetchExchangeRates("USD") as FetchRatesResult.Success
        assertEquals(939.56, fallbackOnTimeout.appliedRate, 0.0001)
        assertEquals(RateOrigin.AUTO_BCV, fallbackOnTimeout.origin)
    }

    @Test
    fun returnsOfflineWhenBothSourcesFail() = runBlocking {
        val offlineService = ExchangeRateService {
            throw IllegalStateException("No internet")
        }
        val result = offlineService.fetchExchangeRates("USD")
        assertTrue(result is FetchRatesResult.Offline)
    }
}
