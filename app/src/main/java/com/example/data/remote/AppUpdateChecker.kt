package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Versión interna actual de MetaClara para detección ligera de actualizaciones por APK.
 */
const val APP_VERSION = "1.0.0"

/**
 * URL pública del archivo version.json alojado en GitHub.
 * Reemplaza TU_USUARIO y TU_REPO por tu usuario y repositorio real de GitHub.
 */
const val VERSION_CHECK_URL =
    "https://raw.githubusercontent.com/TU_USUARIO/TU_REPO/main/public/version.json"

data class AppUpdateInfo(
    val version: String,
    val url: String,
    val notas: String
)

/**
 * Comprueba silenciosamente si existe una versión más reciente en [VERSION_CHECK_URL].
 * Ante cualquier fallo de red, timeout o formato inválido devuelve null sin interrumpir la app.
 */
class AppUpdateChecker(
    private val versionCheckUrl: String = VERSION_CHECK_URL,
    private val currentVersion: String = APP_VERSION,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val httpGet: suspend (String) -> String = ::defaultUpdateHttpGet
) {
    companion object {
        private const val REQUEST_TIMEOUT_MS = 4_500L

        private suspend fun defaultUpdateHttpGet(urlString: String): String = withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(urlString)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    useCaches = false
                    connectTimeout = REQUEST_TIMEOUT_MS.toInt()
                    readTimeout = REQUEST_TIMEOUT_MS.toInt()
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("User-Agent", "MetaClara-Android/$APP_VERSION")
                }
                val status = connection.responseCode
                if (status !in 200..299) {
                    throw IllegalStateException("HTTP $status")
                }
                BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun checkForUpdate(postponedVersions: Set<String> = emptySet()): AppUpdateInfo? {
        return withTimeoutOrNull(REQUEST_TIMEOUT_MS) {
            runCatching {
                val separator = if (versionCheckUrl.contains('?')) '&' else '?'
                val cacheBustedUrl = "${versionCheckUrl}${separator}t=${nowMillis()}"
                val rawJson = httpGet(cacheBustedUrl)
                val info = parseVersionJson(rawJson) ?: return@runCatching null
                val normalizedRemote = normalizeVersionTag(info.version)
                if (normalizedRemote.isBlank()) return@runCatching null
                if (postponedVersions.any { normalizeVersionTag(it) == normalizedRemote }) {
                    return@runCatching null
                }
                if (isRemoteVersionNewer(normalizedRemote, currentVersion)) {
                    info.copy(version = normalizedRemote)
                } else {
                    null
                }
            }.getOrNull()
        }
    }

    internal fun parseVersionJson(rawJson: String): AppUpdateInfo? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
        val fields = parseTopLevelJsonStrings(trimmed)
        val version = fields["version"]?.trim().orEmpty()
        val url = fields["url"]?.trim().orEmpty()
        val notas = fields["notas"]?.trim().orEmpty()
        if (version.isBlank() || !isValidHttpUrl(url)) return null
        return AppUpdateInfo(
            version = version,
            url = url,
            notas = notas
        )
    }
}

private fun parseTopLevelJsonStrings(json: String): Map<String, String> {
    val result = mutableMapOf<String, String>()
    var i = 0
    val n = json.length
    while (i < n && json[i].isWhitespace()) i++
    if (i >= n || json[i] != '{') return emptyMap()
    i++

    while (i < n) {
        while (i < n && (json[i].isWhitespace() || json[i] == ',')) i++
        if (i >= n || json[i] == '}') break
        if (json[i] != '"') break
        val (key, afterKey) = readJsonString(json, i) ?: break
        i = afterKey
        while (i < n && json[i].isWhitespace()) i++
        if (i >= n || json[i] != ':') break
        i++
        while (i < n && json[i].isWhitespace()) i++
        if (i >= n) break
        if (json[i] == '"') {
            val (value, afterValue) = readJsonString(json, i) ?: break
            result[key] = value
            i = afterValue
        } else {
            // Skip non-string values (numbers, booleans, nested objects/arrays) safely
            i = skipJsonValue(json, i)
        }
    }
    return result
}

private fun readJsonString(json: String, startQuoteIdx: Int): Pair<String, Int>? {
    if (startQuoteIdx >= json.length || json[startQuoteIdx] != '"') return null
    val sb = StringBuilder()
    var i = startQuoteIdx + 1
    while (i < json.length) {
        val ch = json[i]
        when {
            ch == '"' -> return sb.toString() to (i + 1)
            ch == '\\' -> {
                i++
                if (i >= json.length) return null
                when (val esc = json[i]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 4 >= json.length) return null
                        val code = json.substring(i + 1, i + 5).toIntOrNull(16) ?: return null
                        sb.append(code.toChar())
                        i += 4
                    }
                    else -> sb.append(esc)
                }
            }
            else -> sb.append(ch)
        }
        i++
    }
    return null
}

private fun skipJsonValue(json: String, startIdx: Int): Int {
    var i = startIdx
    var depth = 0
    var inQuotes = false
    var escaped = false
    while (i < json.length) {
        val ch = json[i]
        if (inQuotes) {
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '"') {
                inQuotes = false
            }
        } else {
            when (ch) {
                '"' -> inQuotes = true
                '{', '[' -> depth++
                '}', ']' -> {
                    if (depth == 0) return i
                    depth--
                    if (depth == 0) return i + 1
                }
                ',' -> if (depth == 0) return i
            }
        }
        i++
    }
    return i
}

internal fun isValidHttpUrl(url: String): Boolean {
    val lower = url.trim().lowercase()
    return lower.startsWith("https://") || lower.startsWith("http://")
}

internal fun normalizeVersionTag(version: String): String {
    return version.trim().removePrefix("v").removePrefix("V").trim()
}

/**
 * Compara versiones semánticas (ej. "1.0.1" > "1.0.0", "1.2.0" > "1.10.0" == false).
 * Devuelve true únicamente si [remoteVersion] es estrictamente mayor que [currentVersion].
 */
internal fun isRemoteVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
    val remoteClean = normalizeVersionTag(remoteVersion)
    val currentClean = normalizeVersionTag(currentVersion)
    if (remoteClean.isBlank() || currentClean.isBlank()) return false

    val remoteParts = parseSemVer(remoteClean) ?: return false
    val currentParts = parseSemVer(currentClean) ?: return false

    val maxSegments = maxOf(remoteParts.numbers.size, currentParts.numbers.size)
    for (i in 0 until maxSegments) {
        val r = remoteParts.numbers.getOrElse(i) { 0 }
        val c = currentParts.numbers.getOrElse(i) { 0 }
        if (r != c) return r > c
    }

    // Si los números son iguales, una versión estable (sin sufijo) es mayor que una pre-release (con sufijo).
    if (remoteParts.preRelease == null && currentParts.preRelease != null) return true
    if (remoteParts.preRelease != null && currentParts.preRelease == null) return false
    if (remoteParts.preRelease != null && currentParts.preRelease != null) {
        return remoteParts.preRelease > currentParts.preRelease
    }
    return false
}

private data class ParsedSemVer(
    val numbers: List<Int>,
    val preRelease: String?
)

private fun parseSemVer(raw: String): ParsedSemVer? {
    val withoutBuildMeta = raw.substringBefore('+').trim()
    if (withoutBuildMeta.isEmpty()) return null
    val core = withoutBuildMeta.substringBefore('-')
    val preRelease = if (withoutBuildMeta.contains('-')) {
        withoutBuildMeta.substringAfter('-').takeIf { it.isNotBlank() }
    } else {
        null
    }
    val segments = core.split('.')
    if (segments.isEmpty()) return null
    val numbers = segments.map { seg ->
        seg.toIntOrNull() ?: return null
    }
    return ParsedSemVer(numbers = numbers, preRelease = preRelease)
}
