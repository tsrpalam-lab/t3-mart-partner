package com.t3entreprises.partner.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.util.Base64
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

data class StudioResult(
    val success: Boolean,
    val photoData: String = "",
    val message: String = ""
)

object PhotoStudio {
    // Soft cool ice-gray studio backdrop (#EAF1F6) matching Blinkit-style catalog cards
    val STUDIO_BG_COLOR: Int = Color.rgb(234, 241, 246)

    private val segmenter by lazy {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        SubjectSegmentation.getClient(options)
    }

    suspend fun processUri(context: Context, uri: Uri): StudioResult = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext StudioResult(false, message = "Could not open image.")
            val original = BitmapFactory.decodeStream(stream)
            stream.close()
            if (original == null) {
                return@withContext StudioResult(false, message = "Invalid image file.")
            }
            processBitmap(original)
        } catch (e: Exception) {
            StudioResult(false, message = e.localizedMessage ?: "Failed to read photo.")
        }
    }

    suspend fun processBitmap(source: Bitmap): StudioResult = withContext(Dispatchers.IO) {
        try {
            val scaled = scaleDownIfNeeded(source, 900)
            val foreground = runSubjectCutout(scaled) ?: scaled
            val studioSquare = composeStudioSquare(foreground, 480)
            val dataUrl = encodeToBase64Jpeg(studioSquare, 80)
            StudioResult(true, photoData = dataUrl, message = "Clean studio cutout ready!")
        } catch (e: Exception) {
            StudioResult(false, message = e.localizedMessage ?: "Studio cutout failed.")
        }
    }

    private suspend fun runSubjectCutout(bitmap: Bitmap): Bitmap? =
        suspendCancellableCoroutine { cont ->
            try {
                val input = InputImage.fromBitmap(bitmap, 0)
                segmenter.process(input)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result.foregroundBitmap)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val longest = max(w, h)
        if (longest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / longest.toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, nw, nh, true)
    }

    private fun composeStudioSquare(fg: Bitmap, targetSize: Int): Bitmap {
        val bounds = findNonTransparentBounds(fg)
        val cropped = if (bounds != null && bounds.width() > 8 && bounds.height() > 8) {
            Bitmap.createBitmap(fg, bounds.left, bounds.top, bounds.width(), bounds.height())
        } else {
            fg
        }

        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(STUDIO_BG_COLOR)

        val pad = (targetSize * 0.08f)
        val avail = targetSize - pad * 2f
        val scale = min(avail / cropped.width.toFloat(), avail / cropped.height.toFloat())
        val dw = cropped.width * scale
        val dh = cropped.height * scale
        val left = (targetSize - dw) / 2f
        val top = (targetSize - dh) / 2f

        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(left, top)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(cropped, matrix, paint)
        return out
    }

    private fun findNonTransparentBounds(bmp: Bitmap): Rect? {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val alpha = (pixels[row + x] ushr 24) and 0xFF
                if (alpha > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return Rect(minX, minY, maxX + 1, maxY + 1)
    }

    private fun encodeToBase64Jpeg(bmp: Bitmap, quality: Int): String {
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }

    fun decodePhotoString(photoData: String): Bitmap? {
        if (photoData.isBlank()) return null
        return try {
            if (photoData.startsWith("data:image")) {
                val comma = photoData.indexOf(',')
                if (comma > 0) {
                    val bytes = Base64.decode(photoData.substring(comma + 1), Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } else null
            } else {
                BitmapFactory.decodeFile(photoData)
            }
        } catch (_: Exception) {
            null
        }
    }
}
