package io.github.jiangyuyi.lightnovel.core.offline

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.jiangyuyi.lightnovel.LightNovelApplication
import io.github.jiangyuyi.lightnovel.core.source.NovelKey
import io.github.jiangyuyi.lightnovel.core.source.isRetryableDownloadError
import io.github.jiangyuyi.lightnovel.core.source.toSourceErrorKind
import kotlinx.coroutines.CancellationException

class OfflineDownloadWorker(
    appContext: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val sourceId = inputData.getString(KEY_SOURCE_ID).orEmpty()
        val novelId = inputData.getString(KEY_NOVEL_ID).orEmpty()
        if (sourceId.isBlank() || novelId.isBlank()) return Result.failure()
        val library = (applicationContext as LightNovelApplication).container.offlineLibrary
        return try {
            library.executeDownload(
                novelKey = NovelKey(sourceId, novelId),
                selectedVolumeId = inputData.getString(KEY_VOLUME_ID),
                requestId = inputData.getString(KEY_REQUEST_ID).orEmpty(),
                attempt = runAttemptCount,
            )
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            val retryable = error.toSourceErrorKind().isRetryableDownloadError()
            if (retryable && runAttemptCount + 1 < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_SOURCE_ID = "source_id"
        const val KEY_NOVEL_ID = "novel_id"
        const val KEY_VOLUME_ID = "volume_id"
        const val KEY_REQUEST_ID = "request_id"
        const val MAX_ATTEMPTS = 3
    }
}
