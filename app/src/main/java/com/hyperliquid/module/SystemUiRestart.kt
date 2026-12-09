package com.hyperliquid.module

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Called only after the user confirms the action; never from an Xposed hook. */
object SystemUiRestart {
    enum class Result { COMMAND_SENT, DENIED_OR_FAILED, TIMED_OUT, ROOT_UNAVAILABLE }

    fun execute(
        cacheDir: File,
        start: (File) -> Process = { output ->
            ProcessBuilder("su", "-c", "killall com.android.systemui")
                .redirectErrorStream(true).redirectOutput(output).start()
        },
    ): Result {
        var process: Process? = null
        var output: File? = null
        return try {
            output = File.createTempFile("restart-systemui-", ".log", cacheDir)
            process = start(output)
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                Result.TIMED_OUT
            } else if (process.exitValue() == 0) Result.COMMAND_SENT else Result.DENIED_OR_FAILED
        } catch (_: IOException) {
            Result.ROOT_UNAVAILABLE
        } catch (_: SecurityException) {
            Result.ROOT_UNAVAILABLE
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            Result.DENIED_OR_FAILED
        } finally {
            process?.destroy()
            output?.delete()
        }
    }
}
