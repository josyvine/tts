package com.example.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

object AudioUtils {

    private val RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)

    fun decodeMulawSample(raw: Int): Short {
        val u = (raw.inv()) and 0xFF
        val sign = u and 0x80
        val exp = (u shr 4) and 0x07
        val mant = u and 0x0F
        var sample = ((mant shl 3) + 0x84) shl exp
        sample -= 0x84
        return (if (sign != 0) -sample else sample).coerceIn(-32768, 32767).toShort()
    }

    fun decodeAlawSample(raw: Int): Short {
        val a = (raw and 0xFF) xor 0x55
        val sign = a and 0x80
        val exp = (a shr 4) and 0x07
        val mant = a and 0x0F
        val sample = if (exp == 0) {
            (mant shl 4) + 8
        } else {
            ((mant shl 4) + 0x108) shl (exp - 1)
        }
        return (if (sign != 0) sample else -sample).coerceIn(-32768, 32767).toShort()
    }

    fun wrapPcmBytesAsWav(pcmBytes: ByteArray, sampleRate: Int): ByteArray {
        val numChannels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * numChannels * (bitsPerSample / 8)
        val blockAlign = numChannels * (bitsPerSample / 8)
        val buffer = ByteBuffer.allocate(44 + pcmBytes.size).order(ByteOrder.LITTLE_ENDIAN)

        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + pcmBytes.size)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1.toShort()) // PCM
        buffer.putShort(numChannels.toShort())
        buffer.putInt(sampleRate)
        buffer.putInt(byteRate)
        buffer.putShort(blockAlign.toShort())
        buffer.putShort(bitsPerSample.toShort())
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(pcmBytes.size)
        buffer.put(pcmBytes)
        return buffer.array()
    }

    fun base64ToPlayableWavBytes(base64Data: String, mimeType: String): ByteArray {
        val bytes = Base64.decode(base64Data, Base64.DEFAULT)

        val hasRiff = bytes.size >= 12 &&
            bytes[0] == 0x52.toByte() &&
            bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte() &&
            bytes[3] == 0x46.toByte()
        if (hasRiff || mimeType.contains("wav", ignoreCase = true)) {
            return bytes
        }

        val rateMatch = RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()

        if (mimeType.contains("mulaw", ignoreCase = true)) {
            val out = ByteBuffer.allocate(bytes.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (b in bytes) {
                out.putShort(decodeMulawSample(b.toInt() and 0xFF))
            }
            return wrapPcmBytesAsWav(out.array(), rateMatch ?: 8000)
        }

        if (mimeType.contains("alaw", ignoreCase = true)) {
            val out = ByteBuffer.allocate(bytes.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (b in bytes) {
                out.putShort(decodeAlawSample(b.toInt() and 0xFF))
            }
            return wrapPcmBytesAsWav(out.array(), rateMatch ?: 8000)
        }

        return wrapPcmBytesAsWav(bytes, rateMatch ?: 24000)
    }

    fun writeTempWav(context: Context, prefix: String, wavBytes: ByteArray): File {
        val dir = File(context.cacheDir, "tts_audio").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.wav")
        file.writeBytes(wavBytes)
        return file
    }

    /**
     * Generates normalized amplitude bars (0.15f..1.0f) from 16-bit PCM WAV bytes for the native player visual.
     */
    fun extractWaveformBars(wavBytes: ByteArray, barCount: Int = 44): List<Float> {
        val dataOffset = findDataChunkOffset(wavBytes) ?: 44
        if (wavBytes.size <= dataOffset + 2) {
            return List(barCount) { 0.2f }
        }
        val totalSamples = (wavBytes.size - dataOffset) / 2
        if (totalSamples <= 0) return List(barCount) { 0.2f }
        val samplesPerBar = maxOf(1, totalSamples / barCount)
        val rawPeaks = FloatArray(barCount)
        var maxPeak = 1f

        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until barCount) {
            val startSample = i * samplesPerBar
            if (startSample >= totalSamples) {
                rawPeaks[i] = 0f
                continue
            }
            val endSample = minOf(totalSamples, startSample + samplesPerBar)
            val step = maxOf(1, (endSample - startSample) / 64)
            var peak = 0
            var s = startSample
            while (s < endSample) {
                val byteIdx = dataOffset + s * 2
                if (byteIdx + 1 < wavBytes.size) {
                    val v = abs(buf.getShort(byteIdx).toInt())
                    if (v > peak) peak = v
                }
                s += step
            }
            rawPeaks[i] = peak.toFloat()
            if (rawPeaks[i] > maxPeak) maxPeak = rawPeaks[i]
        }

        return rawPeaks.map { peak ->
            (0.16f + 0.84f * (peak / maxPeak)).coerceIn(0.16f, 1.0f)
        }
    }

    private fun findDataChunkOffset(wavBytes: ByteArray): Int? {
        if (wavBytes.size < 44) return null
        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12
        while (offset + 8 <= wavBytes.size) {
            val id = String(wavBytes, offset, 4, Charsets.US_ASCII)
            val size = buf.getInt(offset + 4)
            if (id == "data") return offset + 8
            if (size < 0) break
            offset += 8 + size
        }
        return 44
    }

    /**
     * Saves WAV directly to Downloads on Android 10+ (zero runtime permissions required).
     * Returns true if saved via MediaStore, false if caller should launch SAF CreateDocument (API < 29).
     */
    fun saveWavViaMediaStore(context: Context, filename: String, wavBytes: ByteArray): Result<String?> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return Result.success(null) // Signal SAF fallback
        }
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, filename)
                put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create file in Downloads.")
            resolver.openOutputStream(uri)?.use { out ->
                out.write(wavBytes)
            } ?: throw IllegalStateException("Could not write audio bytes.")

            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to Downloads/$filename"
        }
    }

    fun formatDurationMs(ms: Int): String {
        val totalSeconds = maxOf(0, ms / 1000)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
    }
}
