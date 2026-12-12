package dev.hermes.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class TimestampFormatTest {

    private val utc = ZoneOffset.UTC
    private val nowMillis = Instant.parse("2026-12-12T19:45:00Z").toEpochMilli()

    @Test
    fun `returns blank for missing or fake placeholder timestamps`() {
        assertEquals("", TimestampFormat.formatSmartTimestamp(null, nowMillis, utc))
        assertEquals("", TimestampFormat.formatSmartTimestamp("", nowMillis, utc))
        assertEquals("", TimestampFormat.formatSmartTimestamp("Now", nowMillis, utc))
        assertEquals("", TimestampFormat.formatSmartTimestamp("Recent", nowMillis, utc))
    }

    @Test
    fun `formats today yesterday weekday and older dates honestly`() {
        assertEquals(
            "18:52",
            TimestampFormat.formatSmartTimestamp("2026-12-12T18:52:10Z", nowMillis, utc),
        )
        assertEquals(
            "Yesterday",
            TimestampFormat.formatSmartTimestamp("2026-12-11T09:15:00Z", nowMillis, utc),
        )
        assertEquals(
            "Wed",
            TimestampFormat.formatSmartTimestamp("2026-12-09T14:00:00Z", nowMillis, utc),
        )
        assertEquals(
            "Dec 4",
            TimestampFormat.formatSmartTimestamp("2026-12-04T11:30:00Z", nowMillis, utc),
        )
    }

    @Test
    fun `formats numeric epoch seconds and millis`() {
        val todayEpochSec = Instant.parse("2026-12-12T08:05:00Z").epochSecond.toString()
        assertEquals("08:05", TimestampFormat.formatSmartTimestamp(todayEpochSec, nowMillis, utc))
    }

    @Test
    fun `formatClockTime returns HH mm`() {
        assertEquals("19:45", TimestampFormat.formatClockTime(nowMillis, utc))
    }
}
