package io.github.jiangyuyi.lightnovel.core.offline

import io.github.jiangyuyi.lightnovel.core.network.ApiException
import io.github.jiangyuyi.lightnovel.core.source.SourceErrorKind
import io.github.jiangyuyi.lightnovel.core.source.isRetryableDownloadError
import io.github.jiangyuyi.lightnovel.core.source.toSourceErrorKind

/** User-facing download messages. Transient failures say the task will resume automatically. */
internal fun Throwable.downloadFailureMessage(retrying: Boolean): String = when (toSourceErrorKind()) {
    SourceErrorKind.RATE_LIMITED ->
        if (retrying) "来源请求过于频繁，稍后自动重试" else "来源请求过于频繁，请稍后再试"
    SourceErrorKind.TIMEOUT ->
        if (retrying) "请求超时，稍后自动重试" else "请求超时，请检查网络后重试"
    SourceErrorKind.NETWORK ->
        if (retrying) "网络连接中断，稍后自动重试" else "网络连接失败，请检查网络后重试"
    SourceErrorKind.SERVER ->
        if (retrying) "来源服务暂时不可用，稍后自动重试" else "来源服务暂时不可用，请稍后重试"
    SourceErrorKind.AUTHENTICATION -> "登录状态已失效，请重新登录该来源"
    SourceErrorKind.PARSING -> "来源数据格式异常，暂时无法下载"
    SourceErrorKind.UNKNOWN -> unknownFailureMessage()
}

private fun Throwable.unknownFailureMessage(): String {
    val httpCode = (this as? ApiException)?.httpCode
    return when {
        httpCode == 404 || httpCode == 410 -> "章节不存在或已下架"
        httpCode != null && httpCode in 400..499 -> "来源拒绝了下载请求"
        else -> message
            ?.lineSequence()
            ?.firstOrNull()
            ?.take(160)
            ?.takeIf(String::isNotBlank)
            ?: "下载失败"
    }
}

internal fun Throwable.isRetryableDownloadFailure(): Boolean =
    toSourceErrorKind().isRetryableDownloadError()
