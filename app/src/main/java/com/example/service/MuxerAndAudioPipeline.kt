package com.example.service

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import com.example.data.model.AudioSourceMode
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class ThreadSafeMuxer(outputPath: String, private val expectedTrackCount: Int) {
    private val muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val lock = Object()
    private var addedTracks = 0
    @Volatile
    private var started = false
    @Volatile
    private var stopped = false

    fun addTrack(format: MediaFormat): Int {
        synchronized(lock) {
            if (stopped) return -1
            val trackIndex = muxer.addTrack(format)
            addedTracks++
            if (addedTracks >= expectedTrackCount && !started) {
                muxer.start()
                started = true
                lock.notifyAll()
            }
            return trackIndex
        }
    }

    fun isStarted(): Boolean = started

    fun waitForStart(timeoutMs: Long = 2000L): Boolean {
        synchronized(lock) {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!started && !stopped && System.currentTimeMillis() < deadline) {
                runCatching { lock.wait(100L) }
            }
            return started
        }
    }

    fun writeSampleData(trackIndex: Int, buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (trackIndex < 0) return
        synchronized(lock) {
            if (!started || stopped) return
            runCatching {
                muxer.writeSampleData(trackIndex, buffer, info)
            }.onFailure {
                Log.w("ThreadSafeMuxer", "writeSampleData failed: ${it.message}")
            }
        }
    }

    fun stopAndRelease() {
        synchronized(lock) {
            if (stopped) return
            stopped = true
            lock.notifyAll()
            if (started) {
                runCatching { muxer.stop() }.onFailure {
                    Log.w("ThreadSafeMuxer", "muxer.stop failed: ${it.message}")
                }
            }
            runCatching { muxer.release() }
        }
    }
}

class AudioCaptureEncoder(
    private val muxer: ThreadSafeMuxer,
    private val mode: AudioSourceMode,
    private val mediaProjection: MediaProjection?,
    private val hasMicPermission: Boolean
) {
    companion object {
        private const val TAG = "AudioCaptureEncoder"
        private const val SAMPLE_RATE = 44100
        private const val CHANNEL_COUNT = 1
        private const val BITRATE = 128_000
    }

    private val running = AtomicBoolean(false)
    @Volatile
    var isPaused: Boolean = false

    private var encoder: MediaCodec? = null
    private var micRecord: AudioRecord? = null
    private var internalRecord: AudioRecord? = null
    private var captureThread: Thread? = null
    private var trackIndex: Int = -1

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        val effectiveMode = mode.resolveForApi()
        if (effectiveMode == AudioSourceMode.MUTE) return false

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        val bufferSize = minBuf * 2

        val useMic = effectiveMode.isMicRequired() && hasMicPermission
        val useInternal = effectiveMode.isInternalRequired() &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            mediaProjection != null &&
            hasMicPermission

        if (!useMic && !useInternal) {
            Log.w(TAG, "No permitted audio source available for mode=$mode")
            return false
        }

        if (useMic) {
            micRecord = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            }.getOrNull()
        }

        val projection = mediaProjection
        if (useInternal && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && projection != null) {
            internalRecord = runCatching {
                val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .build()
                AudioRecord.Builder()
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferSize)
                    .setAudioPlaybackCaptureConfig(config)
                    .build()
                    .takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            }.getOrNull()
        }

        if (micRecord == null && internalRecord == null) {
            Log.w(TAG, "AudioRecord initialization failed")
            releaseRecords()
            return false
        }

        val audioFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            SAMPLE_RATE,
            CHANNEL_COUNT
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, bufferSize)
        }

        encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }

        micRecord?.startRecording()
        internalRecord?.startRecording()
        running.set(true)

        captureThread = thread(name = "SRPDMT-AudioLoop") {
            runEncodingLoop(minBuf)
        }
        return true
    }

    private fun runEncodingLoop(chunkBytes: Int) {
        val samplesPerChunk = (chunkBytes / 2).coerceAtLeast(1024)
        val micShorts = ShortArray(samplesPerChunk)
        val internalShorts = ShortArray(samplesPerChunk)
        val mixedBytes = ByteArray(samplesPerChunk * 2)
        val bufferInfo = MediaCodec.BufferInfo()
        var totalSamplesEncoded = 0L

        while (running.get()) {
            val micRead = micRecord?.read(micShorts, 0, samplesPerChunk) ?: 0
            val intRead = internalRecord?.read(internalShorts, 0, samplesPerChunk) ?: 0
            val sampleCount = maxOf(micRead, intRead)
            if (sampleCount <= 0) continue
            if (isPaused) continue

            for (i in 0 until sampleCount) {
                val m = if (i < micRead) micShorts[i].toInt() else 0
                val g = if (i < intRead) internalShorts[i].toInt() else 0
                val mixed = (m + g).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                mixedBytes[i * 2] = (mixed and 0xFF).toByte()
                mixedBytes[i * 2 + 1] = ((mixed shr 8) and 0xFF).toByte()
            }

            val codec = encoder ?: break
            val inIdx = runCatching { codec.dequeueInputBuffer(10_000L) }.getOrDefault(-1)
            if (inIdx >= 0) {
                val inputBuffer = codec.getInputBuffer(inIdx)
                inputBuffer?.clear()
                val byteLen = sampleCount * 2
                inputBuffer?.put(mixedBytes, 0, byteLen)
                val ptsUs = (totalSamplesEncoded * 1_000_000L) / SAMPLE_RATE
                totalSamplesEncoded += sampleCount
                codec.queueInputBuffer(inIdx, 0, byteLen, ptsUs, 0)
            }
            drainOutput(codec, bufferInfo, endOfStream = false)
        }

        val codec = encoder
        if (codec != null) {
            val inIdx = runCatching { codec.dequeueInputBuffer(10_000L) }.getOrDefault(-1)
            if (inIdx >= 0) {
                val ptsUs = (totalSamplesEncoded * 1_000_000L) / SAMPLE_RATE
                codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainOutput(codec, bufferInfo, endOfStream = true)
        }
    }

    private fun drainOutput(
        codec: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean
    ) {
        var attempts = 0
        while (attempts < 32) {
            attempts++
            val outIdx = runCatching { codec.dequeueOutputBuffer(bufferInfo, 2_000L) }.getOrDefault(-1)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (trackIndex < 0) {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                    }
                }
                outIdx >= 0 -> {
                    val outBuffer = codec.getOutputBuffer(outIdx)
                    if (outBuffer != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                        if (muxer.isStarted() || muxer.waitForStart(500L)) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuffer, bufferInfo)
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    fun stopAndRelease() {
        running.set(false)
        runCatching { captureThread?.join(1500L) }
        captureThread = null
        releaseRecords()
        runCatching { encoder?.stop() }
        runCatching { encoder?.release() }
        encoder = null
    }

    private fun releaseRecords() {
        runCatching { micRecord?.stop() }
        runCatching { micRecord?.release() }
        micRecord = null
        runCatching { internalRecord?.stop() }
        runCatching { internalRecord?.release() }
        internalRecord = null
    }
}
