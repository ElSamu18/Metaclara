package com.example

import com.example.data.remote.APP_VERSION
import com.example.data.remote.AppUpdateChecker
import com.example.data.remote.VERSION_CHECK_URL
import com.example.data.remote.isRemoteVersionNewer
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `semantic version comparison detects strictly newer versions`() {
        assertTrue(isRemoteVersionNewer("1.0.1", "1.0.0"))
        assertTrue(isRemoteVersionNewer("1.1.0", "1.0.9"))
        assertTrue(isRemoteVersionNewer("2.0.0", "1.9.9"))
        assertTrue(isRemoteVersionNewer("v1.2.0", "1.1.5"))
        assertTrue(isRemoteVersionNewer("1.0.1", "1.0"))
        assertTrue(isRemoteVersionNewer("1.0.0", "1.0.0-beta"))

        assertFalse(isRemoteVersionNewer("1.0.0", "1.0.0"))
        assertFalse(isRemoteVersionNewer("v1.0.0", "1.0.0"))
        assertFalse(isRemoteVersionNewer("1.0", "1.0.0"))
        assertFalse(isRemoteVersionNewer("0.9.9", "1.0.0"))
        assertFalse(isRemoteVersionNewer("1.0.0-beta", "1.0.0"))
        assertFalse(isRemoteVersionNewer("invalid", "1.0.0"))
    }

    @Test
    fun `checkForUpdate appends cache busting timestamp and returns update when newer`() = runTest {
        var requestedUrl = ""
        val checker = AppUpdateChecker(
            versionCheckUrl = VERSION_CHECK_URL,
            currentVersion = APP_VERSION,
            nowMillis = { 1765840000123L },
            httpGet = { url ->
                requestedUrl = url
                """
                {
                  "version": "1.1.0",
                  "url": "https://metaclara-ahorro-inteligente.ai.studio/",
                  "notas": "Mejoras de rendimiento y estabilidad."
                }
                """.trimIndent()
            }
        )

        val result = checker.checkForUpdate()
        assertNotNull(result)
        assertEquals("1.1.0", result?.version)
        assertEquals("https://metaclara-ahorro-inteligente.ai.studio/", result?.url)
        assertEquals("Mejoras de rendimiento y estabilidad.", result?.notas)
        assertTrue(requestedUrl.endsWith("?t=1765840000123"))
    }

    @Test
    fun `checkForUpdate suppresses postponed version in current session but surfaces newer one`() = runTest {
        var remoteVersion = "1.1.0"
        val checker = AppUpdateChecker(
            currentVersion = "1.0.0",
            nowMillis = { 1000L },
            httpGet = {
                """
                {
                  "version": "$remoteVersion",
                  "url": "https://example.com/metaclara.apk",
                  "notas": "Novedades"
                }
                """.trimIndent()
            }
        )

        assertNull(checker.checkForUpdate(postponedVersions = setOf("1.1.0")))

        remoteVersion = "1.2.0"
        val next = checker.checkForUpdate(postponedVersions = setOf("1.1.0"))
        assertNotNull(next)
        assertEquals("1.2.0", next?.version)
    }

    @Test
    fun `checkForUpdate fails silently when offline, malformed json, or timeout`() = runTest {
        val offlineChecker = AppUpdateChecker(
            httpGet = { throw java.net.UnknownHostException("offline") }
        )
        assertNull(offlineChecker.checkForUpdate())

        val invalidJsonChecker = AppUpdateChecker(
            httpGet = { "<html>404 Not Found</html>" }
        )
        assertNull(invalidJsonChecker.checkForUpdate())

        val invalidUrlChecker = AppUpdateChecker(
            httpGet = { """{"version":"2.0.0","url":"javascript:alert(1)","notas":"bad"}""" }
        )
        assertNull(invalidUrlChecker.checkForUpdate())

        val slowChecker = AppUpdateChecker(
            httpGet = {
                delay(6_000L)
                """{"version":"2.0.0","url":"https://example.com","notas":"slow"}"""
            }
        )
        assertNull(slowChecker.checkForUpdate())
    }
}
