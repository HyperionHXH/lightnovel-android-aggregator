package io.github.jiangyuyi.lightnovel.core.source

import io.github.jiangyuyi.lightnovel.core.network.ApiException
import io.github.jiangyuyi.lightnovel.core.reader.ChapterFontException
import java.io.IOException
import kotlinx.coroutines.TimeoutCancellationException

/**
 * Maps transport-level failures to the source error kinds used by UI and retry policy.
 * ApiException is an IOException, so it must be classified before generic IO failures.
 */
internal fun Throwable.toSourceErrorKind(): SourceErrorKind = when (this) {
    is SourceException -> kind
    is ApiException -> when {
        httpCode == 429 || businessCode == 429 -> SourceErrorKind.RATE_LIMITED
        businessCode == 20 -> SourceErrorKind.AUTHENTICATION
        httpCode == 401 || httpCode == 403 -> SourceErrorKind.AUTHENTICATION
        httpCode == 408 -> SourceErrorKind.TIMEOUT
        httpCode != null && httpCode in 500..599 -> SourceErrorKind.SERVER
        else -> SourceErrorKind.UNKNOWN
    }
    is ChapterFontException -> (cause as? IOException)?.toSourceErrorKind() ?: SourceErrorKind.UNKNOWN
    is TimeoutCancellationException -> SourceErrorKind.TIMEOUT
    is IOException -> SourceErrorKind.NETWORK
    else -> SourceErrorKind.UNKNOWN
}

/** Only these kinds can recover without the user changing account state or content. */
internal fun SourceErrorKind.isRetryableDownloadError(): Boolean =
    this == SourceErrorKind.TIMEOUT ||
        this == SourceErrorKind.RATE_LIMITED ||
        this == SourceErrorKind.NETWORK ||
        this == SourceErrorKind.SERVER

internal fun Throwable.retryAfterMillisOf(): Long? = when (this) {
    is SourceException -> retryAfterMillis
    is ApiException -> retryAfterMillis
    is ChapterFontException -> (cause as? ApiException)?.retryAfterMillis
    else -> null
}
