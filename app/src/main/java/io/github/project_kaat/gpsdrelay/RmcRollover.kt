package io.github.project_kaat.gpsdrelay

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val GPS_ROLLOVER_MS = 1024L * 7 * 24 * 60 * 60 * 1000
private val rmcHeader = Regex("""[$](?:G[ABINLPQ]|BD|QZ)RMC,""")

internal fun getChecksumString(message : String) : String {
    var checksum = 0
    for (char in message) {
        when (char) {
            '$' -> continue
            '*' -> break
            else -> {
                checksum = checksum.xor(char.code)
            }
        }
    }

    return String.format(Locale.US, "%02X", checksum)
}

/**
 * Only rewrite a complete RMC sentence whose date is one GPS week-number cycle
 * behind the device's UTC date. Never give a damaged input a fresh checksum.
 */
internal fun correctRmcRollover(message: String, nowMs: Long): String {
    if (!rmcHeader.matchesAt(message, 0)) return message

    val line = message.trimEnd('\r', '\n')
    val star = line.indexOf('*')
    if (star != line.length - 3 || line.any { it !in ' '..'~' } || line.indexOf('$', 1) >= 0) {
        return message
    }
    val fields = line.substring(0, star).split(',').toMutableList()
    if (fields.size !in 12..14 || fields[2] != "A" || fields[9].length != 6) return message

    // Format the expected dates in UTC instead of guessing the century of ddMMyy.
    val utc = SimpleDateFormat("ddMMyy", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    if (fields[9] != utc.format(Date(nowMs - GPS_ROLLOVER_MS))) return message
    if (!line.takeLast(2).equals(getChecksumString(line), ignoreCase = true)) return message

    fields[9] = utc.format(Date(nowMs))
    val corrected = fields.joinToString(",") + "*"
    return corrected + getChecksumString(corrected) + message.substring(line.length)
}
