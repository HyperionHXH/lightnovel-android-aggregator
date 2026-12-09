package io.github.jiangyuyi.lightnovel.core.network

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RetryAfterTest {
    @Test
    fun `delta seconds are converted to millis`() {
        assertEquals(7_000L, parseRetryAfterMillis("7", nowMillis = 0))
        assertEquals(0L, parseRetryAfterMillis("0", nowMillis = 0))
        assertEquals(0L, parseRetryAfterMillis("-5", nowMillis = 0))
    }

    @Test
    fun `http date is honored relative to now`() {
        val now = ZonedDateTime.parse(
            "Wed, 21 Oct 2015 07:28:00 GMT",
            DateTimeFormatter.RFC_1123_DATE_TIME,
        ).toInstant().toEpochMilli()

        assertEquals(60_000L, parseRetryAfterMillis("Wed, 21 Oct 2015 07:29:00 GMT", now))
        assertEquals(0L, parseRetryAfterMillis("Wed, 21 Oct 2015 07:27:00 GMT", now))
    }

    @Test
    fun `long server values are not truncated`() {
        assertEquals(3_600_000L, parseRetryAfterMillis("3600", nowMillis = 0))
    }

    @Test
    fun `invalid values are ignored`() {
        assertNull(parseRetryAfterMillis(null))
        assertNull(parseRetryAfterMillis("not-a-date"))
    }
}
