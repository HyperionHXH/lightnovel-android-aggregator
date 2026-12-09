package io.github.jiangyuyi.lightnovel.core.source

import io.github.jiangyuyi.lightnovel.core.network.ApiException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceErrorMappingTest {
    @Test
    fun `http 429 maps to retryable rate limit and keeps retry after`() {
        val error = ApiException("slow down", httpCode = 429, retryAfterMillis = 45_000)

        assertEquals(SourceErrorKind.RATE_LIMITED, error.toSourceErrorKind())
        assertTrue(error.toSourceErrorKind().isRetryableDownloadError())
        assertEquals(45_000L, error.retryAfterMillisOf())
    }

    @Test
    fun `http 200 business rate limit is still retryable`() {
        val error = ApiException("slow down", httpCode = 200, businessCode = 429)

        assertEquals(SourceErrorKind.RATE_LIMITED, error.toSourceErrorKind())
        assertTrue(error.toSourceErrorKind().isRetryableDownloadError())
    }

    @Test
    fun `login required business code and http denial are permanent authentication errors`() {
        val loginRequired = ApiException("请先登录", httpCode = 200, businessCode = 20)
        val forbidden = ApiException("forbidden", httpCode = 403)

        assertEquals(SourceErrorKind.AUTHENTICATION, loginRequired.toSourceErrorKind())
        assertEquals(SourceErrorKind.AUTHENTICATION, forbidden.toSourceErrorKind())
        assertFalse(loginRequired.toSourceErrorKind().isRetryableDownloadError())
        assertFalse(forbidden.toSourceErrorKind().isRetryableDownloadError())
    }

    @Test
    fun `network io is retryable while client errors are permanent`() {
        val network = IOException("reset")
        val missing = ApiException("not found", httpCode = 404)

        assertEquals(SourceErrorKind.NETWORK, network.toSourceErrorKind())
        assertTrue(network.toSourceErrorKind().isRetryableDownloadError())
        assertEquals(SourceErrorKind.UNKNOWN, missing.toSourceErrorKind())
        assertFalse(missing.toSourceErrorKind().isRetryableDownloadError())
    }

    @Test
    fun `source exception keeps its explicit kind and retry after`() {
        val error = SourceException(SourceErrorKind.RATE_LIMITED, "slow", retryAfterMillis = 3_000)

        assertEquals(SourceErrorKind.RATE_LIMITED, error.toSourceErrorKind())
        assertEquals(3_000L, error.retryAfterMillisOf())
    }
}
