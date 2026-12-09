package io.github.jiangyuyi.lightnovel.core.offline

import io.github.jiangyuyi.lightnovel.core.source.SourceErrorKind
import io.github.jiangyuyi.lightnovel.core.source.SourceException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineRequestPacerTest {
    @Test
    fun `requests from one source are spaced and other sources are independent`() = runTest {
        val clock = FakeClock()

        clock.pacer.run("a") {}
        clock.pacer.run("a") {}
        clock.pacer.run("b") {}

        assertEquals(listOf(500L), clock.sleeps)
    }

    @Test
    fun `rate limit records cooldown before the gate is released`() = runTest {
        val clock = FakeClock()
        val error = runCatching {
            clock.pacer.run("a") {
                throw SourceException(
                    SourceErrorKind.RATE_LIMITED,
                    "slow",
                    retryAfterMillis = 90_000,
                )
            }
        }.exceptionOrNull()

        clock.pacer.run("a") {}

        assertTrue(error is SourceException)
        assertEquals(90_000L, clock.sleeps.single())
    }

    @Test
    fun `server errors use the short shared cooldown`() = runTest {
        val clock = FakeClock()

        runCatching {
            clock.pacer.run("a") { throw SourceException(SourceErrorKind.SERVER, "down") }
        }
        clock.pacer.run("a") {}

        assertEquals(OfflineRequestPacer.SERVER_COOLDOWN_MILLIS, clock.sleeps.single())
    }

    private class FakeClock {
        var now = 0L
        val sleeps = mutableListOf<Long>()
        val pacer = OfflineRequestPacer(
            spacingMillis = 500L,
            defaultCooldownMillis = 30_000L,
            serverCooldownMillis = 2_000L,
            nowMillis = { now },
            sleep = { wait ->
                sleeps += wait
                now += wait
            },
        )
    }
}
