package com.velo.spend.data.util

import androidx.compose.runtime.Immutable

@Immutable
data class ReleaseInfo(
    val tagName: String,
    val version: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String?
)

/**
 * Pure-Kotlin GitHub Releases JSON parser and semantic version comparator.
 * Has zero Android framework or third-party dependencies so unit tests exercise
 * the exact same parsing code used on-device.
 */
object AppUpdateChecker {

    const val REPO_OWNER = "vytr09"
    const val REPO_NAME = "velo"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    const val RELEASES_WEB_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val SHA256_PREFIX_REGEX = Regex("""(?i)sha-?256\s*[:=]?\s*`?([0-9a-f]{64})`?""")
    private val RAW_HEX64_REGEX = Regex("""(?i)\b([0-9a-f]{64})\b""")

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean =
        compareVersions(remoteVersion, currentVersion) > 0

    fun compareVersions(a: String, b: String): Int {
        val normA = normalizeVersion(a)
        val normB = normalizeVersion(b)
        if (normA == normB) return 0
        if (normA.isBlank()) return -1
        if (normB.isBlank()) return 1

        val (coreA, preA) = splitCoreAndPrerelease(normA)
        val (coreB, preB) = splitCoreAndPrerelease(normB)

        val partsA = coreA.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = coreB.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)

        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }

        // Release beats prerelease of the same core version (e.g. 1.2.2 > 1.2.2-rc1)
        return when {
            preA == null && preB == null -> 0
            preA == null -> 1
            preB == null -> -1
            else -> preA.lowercase().compareTo(preB.lowercase())
        }
    }

    private fun splitCoreAndPrerelease(version: String): Pair<String, String?> {
        val withoutBuild = version.substringBefore('+')
        val dashIdx = withoutBuild.indexOf('-')
        return if (dashIdx >= 0) {
            withoutBuild.substring(0, dashIdx) to withoutBuild.substring(dashIdx + 1).ifBlank { null }
        } else {
            withoutBuild to null
        }
    }

    fun extractSha256FromDigestOrNotes(assetDigest: String?, releaseNotes: String): String? {
        if (!assetDigest.isNullOrBlank()) {
            val trimmed = assetDigest.trim()
            val afterColon = trimmed.substringAfter("sha256:", missingDelimiterValue = "").trim()
            if (afterColon.length == 64 && afterColon.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                return afterColon.lowercase()
            }
        }
        val explicit = SHA256_PREFIX_REGEX.find(releaseNotes)?.groupValues?.getOrNull(1)
        if (!explicit.isNullOrBlank()) return explicit.lowercase()
        // Fallback: if the release body mentions sha256 anywhere and includes a 64-char hex token
        if (releaseNotes.contains("sha", ignoreCase = true)) {
            val hex = RAW_HEX64_REGEX.find(releaseNotes)?.groupValues?.getOrNull(1)
            if (!hex.isNullOrBlank()) return hex.lowercase()
        }
        return null
    }

    fun isTrustedDownloadUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        if (!lower.startsWith("https://")) return false
        val host = lower.removePrefix("https://").substringBefore('/').substringBefore(':')
        return host == "github.com" ||
            host.endsWith(".github.com") ||
            host == "githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    fun parseReleaseJson(rawJson: String): ReleaseInfo? {
        val root = runCatching { MiniJsonParser(rawJson).parse() as? Map<*, *> }.getOrNull() ?: return null
        val isDraft = root["draft"] as? Boolean ?: false
        val isPrerelease = root["prerelease"] as? Boolean ?: false
        if (isDraft || isPrerelease) return null

        val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
        val version = normalizeVersion(tagName)
        if (version.isBlank()) return null

        val title = (root["name"] as? String)?.trim().orEmpty().ifBlank { tagName }
        val body = (root["body"] as? String)?.trim().orEmpty()
        val htmlUrl = (root["html_url"] as? String)?.trim().orEmpty().ifBlank { RELEASES_WEB_URL }

        val assets = (root["assets"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
        val apkAssets = assets.filter { asset ->
            val name = (asset["name"] as? String)?.trim().orEmpty()
            val url = (asset["browser_download_url"] as? String)?.trim().orEmpty()
            name.endsWith(".apk", ignoreCase = true) && isTrustedDownloadUrl(url)
        }
        val chosenAsset = apkAssets.firstOrNull {
            ((it["name"] as? String)?.trim().orEmpty()).startsWith("velo", ignoreCase = true)
        } ?: apkAssets.firstOrNull() ?: return null

        val apkName = (chosenAsset["name"] as? String)?.trim().orEmpty()
        val apkUrl = (chosenAsset["browser_download_url"] as? String)?.trim().orEmpty()
        val apkSize = (chosenAsset["size"] as? Number)?.toLong() ?: 0L
        val digest = chosenAsset["digest"] as? String

        return ReleaseInfo(
            tagName = tagName,
            version = version,
            title = title,
            notes = body,
            htmlUrl = htmlUrl,
            apkName = apkName,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            expectedSha256 = extractSha256FromDigestOrNotes(digest, body)
        )
    }

    /**
     * Minimal RFC 8259 JSON parser (pure Kotlin) for GitHub Releases payloads.
     */
    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWhitespace()
            return parseValue()
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char '${src[pos]}' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (pos >= src.length || src[pos] != ':') error("Expected ':' at $pos")
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                    continue
                }
                if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                }
                error("Expected ',' or '}' at $pos")
            }
            error("Unterminated object")
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                    continue
                }
                if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                }
                error("Expected ',' or ']' at $pos")
            }
            error("Unterminated array")
        }

        private fun parseString(): String {
            if (src[pos] != '"') error("Expected '\"' at $pos")
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                if (c == '"') return sb.toString()
                if (c == '\\') {
                    if (pos >= src.length) error("Unterminated escape")
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(pos, (pos + 4).coerceAtMost(src.length))
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            error("Unterminated string")
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                error("Invalid boolean at $pos")
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            error("Invalid null at $pos")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
