package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class MediaSafetyResult(
    val isSafe: Boolean,
    val reason: String
)

object ModerationService {
    private const val TAG = "ModerationService"

    private val blockedWords = listOf(
        "abuse",
        "gaali",
        "idiot",
        "stupid",
        "fuck",
        "shit",
        "bitch",
        "bastard"
    )

    private val safetySchema = Schema.obj(
        properties = mapOf(
            "safe" to Schema.boolean(description = "True if family-friendly and free of explicit nudity or graphic violence."),
            "reason" to Schema.string(description = "Short explanation when flagged, or OK.")
        )
    )

    private val moderationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = safetySchema
            }
        )
    }

    fun validateText(
        text: String,
        maxLength: Int = 300,
        fieldName: String = "Text"
    ): String? {
        val trimmed = text.trim()
        if (trimmed.length > maxLength) {
            return "$fieldName must be $maxLength characters or fewer."
        }
        val lower = trimmed.lowercase()
        for (word in blockedWords) {
            val wordRegex = Regex("\\b${Regex.escape(word)}\\b")
            if (wordRegex.containsMatchIn(lower) || lower.contains(word)) {
                return "Abusive language is not allowed in $fieldName."
            }
        }
        return null
    }

    fun validateUsername(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 14) {
            return "Username must be 1 to 14 characters."
        }
        if (!Regex("^[a-zA-Z0-9._]+$").matches(trimmed)) {
            return "Username can only use letters, numbers, . and _."
        }
        return validateText(trimmed, maxLength = 14, fieldName = "username")
    }

    suspend fun checkImageSafetyWithAI(bitmap: Bitmap): Result<MediaSafetyResult> {
        return try {
            val response = withTimeout(45_000L) {
                moderationModel.generateContent(
                    content {
                        image(bitmap)
                        text(
                            "Evaluate whether this image is safe for a family-friendly social media community. " +
                                "Return safe=false ONLY if it contains explicit nudity, sexual content, or graphic violence."
                        )
                    }
                )
            }
            val jsonStr = response.text
                ?: return Result.failure(IllegalStateException("AI safety returned empty response."))
            val json = JSONObject(jsonStr)
            val isSafe = json.optBoolean("safe", true)
            val reason = json.optString("reason", "Checked by AI Safety")
            Result.success(MediaSafetyResult(isSafe = isSafe, reason = reason))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI safety check timed out", e)
            Result.failure(IllegalStateException("AI safety check timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI safety check failed", e)
            Result.failure(e)
        }
    }
}

object MediaUtils {
    private const val TAG = "MediaUtils"

    suspend fun loadCompressedImage(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        quality: Int = 72
    ): Pair<Bitmap, String>? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val scaled = scaleDownBitmap(decoded, maxDimension)
            val dataUri = bitmapToDataUri(scaled, quality)
            Pair(scaled, dataUri)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode image from URI", e)
            null
        }
    }

    suspend fun extractVideoThumbnailDataUri(
        context: Context,
        uri: Uri
    ): Pair<Bitmap, String>? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0) ?: return@withContext null
            val scaled = scaleDownBitmap(frame, 540)
            Pair(scaled, bitmapToDataUri(scaled, 68))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract video thumbnail", e)
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
    }

    suspend fun copyVideoToAppStorage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val reelsDir = File(context.filesDir, "local_reels").apply { mkdirs() }
            val target = File(reelsDir, "reel_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            target.toURI().toString()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy video locally", e)
            null
        }
    }

    fun decodeBase64DataUri(dataUri: String): Bitmap? {
        if (!dataUri.startsWith("data:image")) return null
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex == -1 || commaIndex + 1 >= dataUri.length) return null
        return try {
            val bytes = Base64.decode(dataUri.substring(commaIndex + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownBitmap(source: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val w = (source.width * ratio).toInt().coerceAtLeast(1)
        val h = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun bitmapToDataUri(bitmap: Bitmap, initialQuality: Int): String {
        var quality = initialQuality
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > 260_000 && quality >= 30)
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$encoded"
    }
}
