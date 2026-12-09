package io.github.jiangyuyi.lightnovel.core.offline

import io.github.jiangyuyi.lightnovel.core.source.SourceErrorKind
import io.github.jiangyuyi.lightnovel.core.source.retryAfterMillisOf
import io.github.jiangyuyi.lightnovel.core.source.toSourceErrorKind
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serializes and spaces requests per source across all per-book download workers.
 * One instance is owned by [OfflineLibrary] so a rate-limit cooldown observed by one
 * book also pauses the other books downloading from the same site.
 */
internal class OfflineRequestPacer(
    private val spacingMillis: Long = DEFAULT_SPACING_MILLIS,
    private val defaultCooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
    private val serverCooldownMillis: Long = SERVER_COOLDOWN_MILLIS,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
) {
    private class SourceGate {
        val mutex = Mutex()
        var hasRequested = false
    }

    private val gates = ConcurrentHashMap<String, SourceGate>()
    private val lastRequestAt = ConcurrentHashMap<String, Long>()
    private val cooldownUntil = ConcurrentHashMap<String, Long>()

    suspend fun <T> run(sourceId: String, block: suspend () -> T): T {
        val gate = gates.computeIfAbsent(sourceId) { SourceGate() }
        return gate.mutex.withLock {
            val wait = waitMillis(sourceId, gate.hasRequested)
            if (wait > 0L) sleep(wait)
            gate.hasRequested = true
            lastRequestAt[sourceId] = nowMillis()
            try {
                block()
            } catch (error: Throwable) {
                // Record the pause before releasing the gate: a queued worker must not
                // slip one more request in between the response and the cooldown.
                val retryAfter = error.retryAfterMillisOf()
                when {
                    retryAfter != null -> recordCooldown(sourceId, retryAfter)
                    error.toSourceErrorKind() == SourceErrorKind.RATE_LIMITED ->
                        recordCooldown(sourceId, defaultCooldownMillis)
                    error.toSourceErrorKind() == SourceErrorKind.SERVER ->
                        recordCooldown(sourceId, serverCooldownMillis)
                }
                throw error
            }
        }
    }

    private fun recordCooldown(sourceId: String, millis: Long) {
        if (millis <= 0L) return
        val now = nowMillis()
        val until = if (millis > Long.MAX_VALUE - now) Long.MAX_VALUE else now + millis
        cooldownUntil.merge(sourceId, until) { previous, value -> maxOf(previous, value) }
    }

    private fun waitMillis(sourceId: String, hasRequested: Boolean): Long {
        val now = nowMillis()
        val cooldown = ((cooldownUntil[sourceId] ?: 0L) - now).coerceAtLeast(0L)
        val spacing = if (hasRequested) {
            ((lastRequestAt[sourceId] ?: now) + spacingMillis - now).coerceAtLeast(0L)
        } else {
            0L
        }
        return maxOf(spacing, cooldown)
    }

    internal companion object {
        const val DEFAULT_SPACING_MILLIS = 500L
        const val DEFAULT_COOLDOWN_MILLIS = 30_000L
        const val SERVER_COOLDOWN_MILLIS = 2_000L
    }
}
