package io.github.project_kaat.gpsdrelay

import org.junit.Assert.assertEquals
import org.junit.Test

class RmcRolloverTest {
    private val now = 1796180335000L // 2026-12-02 02:58:55 UTC
    private val old = "\$GPRMC,025855.00,A,4412.3456,N,09123.4567,W,1.25,87.0,180407,,,A,V*34"
    private val current = "\$GPRMC,025855.00,A,4412.3456,N,09123.4567,W,1.25,87.0,021226,,,A,V*3B"

    @Test
    fun fixesGeneratedRmcOnceAndPreservesLineEndings() {
        for (ending in listOf("", "\r\n", "\n", "\r")) {
            val result = correctRmcRollover(old + ending, now)
            assertEquals(current + ending, result)
            assertEquals(result, correctRmcRollover(result, now))
        }
    }

    @Test
    fun fixesRelayedRmcWithEmptyCourseAndLowercaseChecksum() {
        val sentence = "\$GNRMC,025855,A,4412.3456,N,09123.4567,W,1.25,,180407,,,A*6f\r\n"
        val expected = "\$GNRMC,025855,A,4412.3456,N,09123.4567,W,1.25,,021226,,,A*60\r\n"
        assertEquals(expected, correctRmcRollover(sentence, now))
    }

    @Test
    fun usesUtcCalendarDatesAcrossCenturiesAndLeapDays() {
        val midnight = 1554595200000L // 2019-04-07 00:00:00 UTC
        val first = "\$GPRMC,000000,A,0100.00,N,00100.00,E,0,0,220899,,*15"
        assertEquals(first, correctRmcRollover(first, midnight - 1))
        assertEquals(
            "\$GPRMC,000000,A,0100.00,N,00100.00,E,0,0,070419,,*16",
            correctRmcRollover(first, midnight)
        )
        assertEquals(
            "\$GPRMC,235959,A,0100.00,N,00100.00,E,0,0,290224,,*13",
            correctRmcRollover("\$GPRMC,235959,A,0100.00,N,00100.00,E,0,0,150704,,*1B", 1709251199000L)
        )
    }

    @Test
    fun leavesOtherDatesAndMessagesAlone() {
        for (sentence in listOf(
            current,
            old.replace("180407", "170407").replace("*34", "*3B"),
            old.replace("180407", "190407").replace("*34", "*35"),
            old.replace("180407", "031226").replace("*34", "*3A"),
            old.replace(",A,", ",V,").replace("*34", "*23"),
            old.replace("GPRMC", "PXRMC").replace("*34", "*2B"),
            old.replace("GPRMC", "GPGGA").replace("*34", "*29"),
            old.replace("*34", "*00"),
            old.substringBefore('*'),
            old + "\r\n" + old,
            "\$GPRMC,",
            ""
        )) {
            assertEquals(sentence, correctRmcRollover(sentence, now))
        }
    }
}
