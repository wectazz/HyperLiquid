package com.hyperliquid.module

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SystemUiRestartTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun reportsCommandExitWithoutClaimingProcessRestarted() {
        assertEquals(SystemUiRestart.Result.COMMAND_SENT, SystemUiRestart.execute(folder.root) { FakeProcess(0) })
        assertEquals(SystemUiRestart.Result.DENIED_OR_FAILED, SystemUiRestart.execute(folder.root) { FakeProcess(1) })
        assertTrue(folder.root.listFiles()!!.isEmpty())
    }

    @Test fun timesOutAndDoesNotRetry() {
        val process = FakeProcess(0, finishes = false)
        var calls = 0
        assertEquals(SystemUiRestart.Result.TIMED_OUT, SystemUiRestart.execute(folder.root) { calls++; process })
        assertEquals(1, calls)
        assertEquals(1, process.forcedStops)
        assertTrue(folder.root.listFiles()!!.isEmpty())
    }

    @Test fun missingSuReturnsErrorAndCleansOutput() {
        assertEquals(SystemUiRestart.Result.ROOT_UNAVAILABLE, SystemUiRestart.execute(folder.root) { throw IOException("no su") })
        assertTrue(folder.root.listFiles()!!.isEmpty())
    }

    private class FakeProcess(private val code: Int, private val finishes: Boolean = true) : Process() {
        var forcedStops = 0
        override fun getOutputStream() = ByteArrayOutputStream()
        override fun getInputStream() = ByteArrayInputStream(byteArrayOf())
        override fun getErrorStream() = ByteArrayInputStream(byteArrayOf())
        override fun waitFor() = code
        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean {
            assertEquals(30L, timeout)
            assertEquals(TimeUnit.SECONDS, unit)
            return finishes
        }
        override fun exitValue() = code
        override fun destroy() {}
        override fun destroyForcibly(): Process { forcedStops++; return this }
    }
}
