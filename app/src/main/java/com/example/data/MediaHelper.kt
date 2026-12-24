package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object MediaHelper {
    private val bitmapCache = object : LruCache<Int, Bitmap>(40) {}

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        val key = base64.hashCode()
        bitmapCache.get(key)?.let { return it }
        return try {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also {
                bitmapCache.put(key, it)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int,
        maxBase64Chars: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Could not read selected image."))

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimension * 2 || bounds.outHeight / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return@withContext Result.failure(IllegalStateException("Unsupported image format."))

            val ratio = minOf(
                maxDimension.toFloat() / original.width.coerceAtLeast(1),
                maxDimension.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true).also {
                    if (it !== original) original.recycle()
                }
            } else {
                original
            }

            var quality = 80
            var encoded = ""
            val out = ByteArrayOutputStream()
            while (quality >= 25) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxBase64Chars) break
                quality -= 12
            }
            scaled.recycle()

            if (encoded.length > maxBase64Chars) {
                Result.failure(IllegalArgumentException("Selected image is too large to send."))
            } else {
                Result.success(encoded)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    fun start(): Result<Unit> = try {
        stopAndDiscard()
        val file = File.createTempFile("connectly_voice_", ".m4a", context.cacheDir)
        outputFile = file
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(24000)
            setAudioSamplingRate(16000)
            setMaxDuration(60_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        startTimeMs = System.currentTimeMillis()
        Result.success(Unit)
    } catch (e: Exception) {
        stopAndDiscard()
        Result.failure(e)
    }

    suspend fun stopAndEncodeBase64(maxChars: Int = 440_000): Result<Pair<String, Int>> =
        withContext(Dispatchers.IO) {
            val file = outputFile ?: return@withContext Result.failure(IllegalStateException("No recording active."))
            val durationSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceIn(1, 120)
            try {
                recorder?.apply {
                    stop()
                    release()
                }
                recorder = null
                val bytes = file.readBytes()
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (encoded.length > maxChars) {
                    Result.failure(IllegalArgumentException("Voice note is too long. Please keep it under 60 seconds."))
                } else {
                    Result.success(encoded to durationSec)
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                file.delete()
                outputFile = null
                recorder = null
            }
        }

    fun stopAndDiscard() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}

class VoiceNotePlayer(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null
    var activeMessageId: String? = null
        private set

    fun playOrStop(
        messageId: String,
        base64Audio: String,
        onStateChange: (playingId: String?) -> Unit
    ) {
        if (activeMessageId == messageId) {
            stop()
            onStateChange(null)
            return
        }
        stop()
        try {
            val bytes = Base64.decode(base64Audio, Base64.DEFAULT)
            val file = File.createTempFile("connectly_play_", ".m4a", context.cacheDir)
            FileOutputStream(file).use { it.write(bytes) }
            tempFile = file
            activeMessageId = messageId
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stop()
                    onStateChange(null)
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onStateChange(null)
                    true
                }
                start()
            }
            onStateChange(messageId)
        } catch (_: Exception) {
            stop()
            onStateChange(null)
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        tempFile?.delete()
        tempFile = null
        activeMessageId = null
    }
}
