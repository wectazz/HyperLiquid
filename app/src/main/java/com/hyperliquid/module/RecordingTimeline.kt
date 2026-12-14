package com.hyperliquid.module

/** One timeline per MediaMuxer. Keep encoder timestamps intact outside the output file. */
internal class RecordingTimeline(val videoTrack: Int) {
    private var lastVideo = -1L
    private var offset = 0L
    private var cut = -1L
    private var resumeAt = -1L
    private val last = mutableMapOf<Int,Long>()
    @Volatile var pausedAt = 0L
        private set
    @Volatile var excludedMs = 0L
        private set
    @Volatile var waitingForSync = false
        private set

    @Synchronized fun pause(now: Long) {
        if (lastVideo < 0 || pausedAt != 0L) return
        pausedAt = now
        cut = lastVideo
    }

    @Synchronized fun resume() {
        if (pausedAt != 0L) waitingForSync = true
    }

    @Synchronized fun timestamp(track: Int, pts: Long, sync: Boolean, now: Long): Long? {
        if (pausedAt != 0L) {
            if (!waitingForSync || track != videoTrack || !sync || pts <= cut) return null
            offset += (pts - cut - 16_667L).coerceAtLeast(0)
            resumeAt = pts
            excludedMs += (now - pausedAt).coerceAtLeast(0)
            pausedAt = 0
            waitingForSync = false
        }
        if (track == videoTrack) lastVideo = pts
        if (resumeAt >= 0 && pts < resumeAt) return null
        val result = if (resumeAt < 0) pts else maxOf(pts - offset, (last[track] ?: -1L) + 1)
        last[track] = result
        return result
    }
}
