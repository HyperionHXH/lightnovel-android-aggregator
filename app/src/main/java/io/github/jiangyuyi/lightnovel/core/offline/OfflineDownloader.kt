package io.github.jiangyuyi.lightnovel.core.offline

import io.github.jiangyuyi.lightnovel.core.reader.ChapterFontAccess
import io.github.jiangyuyi.lightnovel.core.reader.EmptyChapterFontAccess
import io.github.jiangyuyi.lightnovel.core.source.ChapterSummary
import io.github.jiangyuyi.lightnovel.core.source.NovelKey
import io.github.jiangyuyi.lightnovel.core.source.SourceErrorKind
import io.github.jiangyuyi.lightnovel.core.source.SourceException
import io.github.jiangyuyi.lightnovel.core.source.SourceRegistry
import io.github.jiangyuyi.lightnovel.core.source.isRetryableDownloadError
import io.github.jiangyuyi.lightnovel.core.source.retryAfterMillisOf
import io.github.jiangyuyi.lightnovel.core.source.toSourceErrorKind
import io.github.jiangyuyi.lightnovel.core.source.VolumeSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal class OfflineDownloader(
    private val registry: SourceRegistry,
    private val store: OfflineBookStore,
    private val chapterFonts: ChapterFontAccess = EmptyChapterFontAccess,
    private val onUpdated: (OfflineBookRecord) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
    private val pacer: OfflineRequestPacer = OfflineRequestPacer(),
) {
    suspend fun download(novelKey: NovelKey, selectedVolumeId: String? = null): OfflineBookRecord {
        val detailProvider = registry.detailProvider(novelKey.sourceId)
            ?: throw SourceException(SourceErrorKind.UNKNOWN, "该来源不支持书籍详情")
        val readerProvider = registry.readerProvider(novelKey.sourceId)
            ?: throw SourceException(SourceErrorKind.UNKNOWN, "该来源不支持离线阅读")
        val detail = request(novelKey.sourceId) { detailProvider.getNovelDetail(novelKey) }
        val allVolumes = loadAllVolumes(novelKey)
        val targetVolumes = selectedVolumeId?.let { remoteId ->
            allVolumes.filter { it.key.remoteId == remoteId }.ifEmpty {
                throw SourceException(SourceErrorKind.UNKNOWN, "找不到要下载的分卷")
            }
        } ?: allVolumes
        // Keep the full directory for offline management, even for a single-volume request.
        val remoteDirectory = allVolumes.flatMap { volume -> loadAllChapters(novelKey, volume) }
        val targetKeys = targetVolumes.map { it.key }.toSet()
        val existing = store.readBook(novelKey)
        val knownChapters = (existing?.chapters.orEmpty() + remoteDirectory).associateBy { it.key }.values
        val validDownloadedIds = buildSet {
            knownChapters.forEach { chapter ->
                if (store.readChapter(novelKey, chapter.key)?.chapter?.let {
                        it.key == chapter.key && it.novelKey == novelKey
                    } == true
                ) add(chapter.key.remoteId)
            }
        }
        // Remote removals and account locks never revoke user-owned valid checkpoints.
        val remoteKeys = remoteDirectory.map { it.key }.toSet()
        val retained = existing?.chapters.orEmpty().filter {
            it.key !in remoteKeys && it.key.remoteId in validDownloadedIds
        }
        val directory = (remoteDirectory + retained).map { chapter ->
            if (chapter.key.remoteId in validDownloadedIds || chapter.key.remoteId in existing?.unlockedChapterIds.orEmpty()) chapter.copy(locked = false) else chapter
        }
        val retainedVolumeKeys = retained.map { it.volumeKey }.toSet()
        val volumes = (existing?.volumes.orEmpty().filter { it.key in retainedVolumeKeys } + allVolumes)
            .associateBy { it.key }.values.toList()
        val targetChapters = directory.filter { it.volumeKey in targetKeys }
        var record = OfflineBookRecord(
            novel = detail.novel.copy(inRemoteShelf = detail.novel.inRemoteShelf),
            selectedVolumeId = selectedVolumeId,
            volumes = volumes,
            chapters = directory,
            downloadedChapterIds = validDownloadedIds,
            failedChapters = existing?.failedChapters.orEmpty()
                .filterKeys { id -> directory.any { it.key.remoteId == id && !it.locked } } - validDownloadedIds,
            status = OfflineDownloadStatus.DOWNLOADING,
            updatedAtMillis = now(),
            completeDirectoryVolumeIds = existing?.completeDirectoryVolumeIds.orEmpty() + allVolumes.map { it.key.remoteId },
            requestId = existing?.requestId.orEmpty(),
            unlockedChapterIds = existing?.unlockedChapterIds.orEmpty(),
        )
        record = persist(record)

        targetChapters.filterNot(ChapterSummary::locked).forEach { chapter ->
            coroutineContext.ensureActive()
            if (chapter.key.remoteId in record.downloadedChapterIds) return@forEach
            try {
                val content = request(novelKey.sourceId) {
                    readerProvider.getChapter(novelKey, chapter.key)
                }
                if (!content.fontUrl.isNullOrBlank()) {
                    request(novelKey.sourceId) { chapterFonts.retainForOffline(content.fontUrl) }
                }
                coroutineContext.ensureActive()
                store.writeChapter(novelKey, content)
                record = persist(
                    record.copy(
                        downloadedChapterIds = record.downloadedChapterIds + chapter.key.remoteId,
                        failedChapters = record.failedChapters - chapter.key.remoteId,
                        updatedAtMillis = now(),
                    ),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val retryable = error.isRetryableDownloadFailure()
                val message = error.downloadFailureMessage(retrying = retryable)
                record = persist(
                    record.copy(
                        failedChapters = record.failedChapters +
                            (chapter.key.remoteId to message),
                        status = if (retryable) {
                            OfflineDownloadStatus.QUEUED
                        } else {
                            OfflineDownloadStatus.FAILED
                        },
                        error = message,
                        updatedAtMillis = now(),
                    ),
                )
                throw error
            }
        }

        return persist(
            record.copy(
                status = if (record.failedChapters.isEmpty()) OfflineDownloadStatus.COMPLETE else OfflineDownloadStatus.FAILED,
                error = record.failedChapters.values.firstOrNull(),
                updatedAtMillis = now(),
            ),
        )
    }

    private suspend fun loadAllVolumes(novelKey: NovelKey): List<VolumeSummary> {
        val provider = requireNotNull(registry.readerProvider(novelKey.sourceId))
        return buildList {
            var pageNumber = 1
            do {
                val page = request(novelKey.sourceId) {
                    provider.getVolumes(novelKey, pageNumber, PAGE_SIZE)
                }
                addAll(page.items)
                pageNumber += 1
                if (pageNumber > MAX_PAGES) {
                    throw SourceException(SourceErrorKind.PARSING, "分卷分页数量异常")
                }
            } while (page.hasMore)
        }.distinctBy { it.key }
    }

    private suspend fun loadAllChapters(
        novelKey: NovelKey,
        volume: VolumeSummary,
    ): List<ChapterSummary> {
        val provider = requireNotNull(registry.readerProvider(novelKey.sourceId))
        return buildList {
            var pageNumber = 1
            do {
                val page = request(novelKey.sourceId) {
                    provider.getChapters(novelKey, volume.key, pageNumber, PAGE_SIZE)
                }
                addAll(page.items)
                pageNumber += 1
                if (pageNumber > MAX_PAGES) {
                    throw SourceException(SourceErrorKind.PARSING, "章节分页数量异常")
                }
            } while (page.hasMore)
        }.distinctBy { it.key }
    }

    private suspend fun persist(record: OfflineBookRecord): OfflineBookRecord {
        coroutineContext.ensureActive()
        store.writeBook(record)
        onUpdated(record)
        return record
    }

    private suspend fun <T> request(sourceId: String, block: suspend () -> T): T {
        var retries = 0
        while (true) {
            coroutineContext.ensureActive()
            try {
                return pacer.run(sourceId, block)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val kind = error.toSourceErrorKind()
                if (!kind.isRetryableDownloadError() || retries >= MAX_REQUEST_RETRIES) throw error
                val retryAfter = error.retryAfterMillisOf()
                // Long server-requested pauses are retried by WorkManager instead of
                // blocking this worker; the shared pacer still holds the cooldown.
                if (retryAfter != null && retryAfter > MAX_INLINE_RETRY_AFTER_MILLIS) throw error
                retries += 1
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 50
        const val MAX_PAGES = 1_000
        const val MAX_REQUEST_RETRIES = 2
        const val MAX_INLINE_RETRY_AFTER_MILLIS = 30_000L
    }
}
