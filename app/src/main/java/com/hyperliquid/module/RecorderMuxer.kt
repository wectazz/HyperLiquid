package com.hyperliquid.module

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.SystemClock
import io.github.libxposed.api.XposedModule
import java.nio.ByteBuffer

/** Installed only inside the stock screen recorder process. */
internal object RecorderMuxer {
    private class Session(val muxer: MediaMuxer, val timeline: RecordingTimeline)
    @Volatile private var session: Session? = null
    val current get() = session?.timeline

    fun install(module: XposedModule) {
        val type = MediaMuxer::class.java
        val write = type.getDeclaredMethod("writeSampleData",Int::class.javaPrimitiveType,
            ByteBuffer::class.java,MediaCodec.BufferInfo::class.java)
        module.hook(write).intercept { chain ->
            val recording = session
            if (recording == null || recording.muxer !== chain.thisObject) return@intercept chain.proceed()
            val info = chain.getArg(2) as MediaCodec.BufferInfo
            val pts = recording.timeline.timestamp(chain.getArg(0) as Int,info.presentationTimeUs,
                info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0,SystemClock.elapsedRealtime())
                ?: return@intercept null
            if (pts == info.presentationTimeUs) return@intercept chain.proceed()
            val args = chain.args.toTypedArray()
            args[2] = MediaCodec.BufferInfo().apply { set(info.offset,info.size,pts,info.flags) }
            chain.proceed(args)
        }
        module.hook(type.getDeclaredMethod("release")).intercept { chain ->
            if (session?.muxer === chain.thisObject) session = null
            chain.proceed()
        }
        module.hook(type.getDeclaredMethod("addTrack", MediaFormat::class.java)).intercept { chain ->
            val format = chain.getArg(0) as MediaFormat
            val muxer = chain.thisObject as MediaMuxer
            val track = chain.proceed() as Int
            if (format.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                session = Session(muxer,RecordingTimeline(track))
                module.log(4,"HyperLiquid","Recorder video track ready")
            }
            track
        }
    }
}
