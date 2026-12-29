package com.liquidglass.camera.core.processing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Android Bitmap <-> pure-Kotlin ImageBuffer bridge hardened for HyperOS / Photo Picker
 * content URIs, HEIC/HEIF, UltraHDR, and high-resolution (200MP) sensors.
 * Zero storage permissions required on Android 10+.
 */
object BitmapImageBridge {

    fun loadScaledBitmapResult(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 960
    ): Result<Bitmap> {
        var lastError: Throwable? = null

        // Strategy 1: Android 9+ ImageDecoder (native HEIF/UltraHDR/EXIF + software allocator)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val decoded = decodeWithImageDecoder(context, uri, maxDimensionPx)
                return Result.success(ensureSoftwareArgb(decoded))
            } catch (t: Throwable) {
                lastError = t
            }
        }

        // Strategy 2: Single-read copy to app cache file, then BitmapFactory + EXIF
        // Avoids opening one-shot Photo Picker content:// streams multiple times.
        val tempFile = File(context.cacheDir, "lab_import_${System.nanoTime()}.img")
        try {
            val copied = copyUriToTempFile(context, uri, tempFile)
            if (copied) {
                // Retry ImageDecoder from the local temp file first on API 28+ (works on non-seekable streams)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    try {
                        val source = ImageDecoder.createSource(tempFile)
                        val decoded = decodeFromSource(source, maxDimensionPx)
                        return Result.success(ensureSoftwareArgb(decoded))
                    } catch (t: Throwable) {
                        lastError = t
                    }
                }

                val decoded = decodeFromFile(tempFile, maxDimensionPx)
                if (decoded != null) {
                    return Result.success(ensureSoftwareArgb(decoded))
                }
            }
        } catch (t: Throwable) {
            lastError = t
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }

        // Strategy 3: Direct ParcelFileDescriptor fallback
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val fd = pfd.fileDescriptor
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(fd, null, bounds)
                val srcMax = max(bounds.outWidth, bounds.outHeight)
                if (srcMax > 0) {
                    val sampleSize = computeSampleSize(srcMax, maxDimensionPx)
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val bmp = BitmapFactory.decodeFileDescriptor(fd, null, opts)
                    if (bmp != null) {
                        val scaled = downscaleIfNeeded(bmp, maxDimensionPx)
                        return Result.success(ensureSoftwareArgb(scaled))
                    }
                }
            }
        } catch (t: Throwable) {
            lastError = t
        }

        return Result.failure(
            lastError ?: IllegalStateException("Could not decode image from URI: $uri")
        )
    }

    private fun decodeWithImageDecoder(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            error("ImageDecoder requires API 28+")
        }
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return decodeFromSource(source, maxDimensionPx)
    }

    private fun decodeFromSource(
        source: ImageDecoder.Source,
        maxDimensionPx: Int
    ): Bitmap {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            error("ImageDecoder requires API 28+")
        }
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            val w = info.size.width
            val h = info.size.height
            val srcMax = max(w, h)
            if (srcMax > maxDimensionPx && srcMax > 0) {
                val scale = maxDimensionPx.toFloat() / srcMax.toFloat()
                val targetW = (w * scale).toInt().coerceAtLeast(1)
                val targetH = (h * scale).toInt().coerceAtLeast(1)
                decoder.setTargetSize(targetW, targetH)
            }
        }
    }

    private fun copyUriToTempFile(context: Context, uri: Uri, dest: File): Boolean {
        val input = context.contentResolver.openInputStream(uri) ?: return false
        input.use { src ->
            FileOutputStream(dest).use { out ->
                src.copyTo(out, bufferSize = 32 * 1024)
                out.flush()
            }
        }
        return dest.exists() && dest.length() > 0L
    }

    private fun decodeFromFile(file: File, maxDimensionPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val srcMax = max(bounds.outWidth, bounds.outHeight)
        if (srcMax <= 0) return null

        val sampleSize = computeSampleSize(srcMax, maxDimensionPx)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotated = applyExifOrientation(decoded, orientation)
        val result = downscaleIfNeeded(rotated, maxDimensionPx)
        if (rotated !== decoded && result !== rotated) {
            rotated.recycle()
        }
        return result
    }

    private fun computeSampleSize(srcMax: Int, maxDimensionPx: Int): Int {
        var sampleSize = 1
        while (srcMax / (sampleSize * 2) >= maxDimensionPx) {
            sampleSize *= 2
        }
        return max(1, sampleSize)
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val scaledMax = max(bitmap.width, bitmap.height)
        if (scaledMax <= maxDimensionPx) return bitmap

        val ratio = maxDimensionPx.toFloat() / scaledMax.toFloat()
        val targetW = min(maxDimensionPx, (bitmap.width * ratio).toInt().coerceAtLeast(1))
        val targetH = min(maxDimensionPx, (bitmap.height * ratio).toInt().coerceAtLeast(1))
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        return scaled
    }

    private fun ensureSoftwareArgb(bitmap: Bitmap): Bitmap {
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bitmap.config == Bitmap.Config.HARDWARE
        if (!isHardware && bitmap.config == Bitmap.Config.ARGB_8888) {
            return bitmap
        }
        return bitmap.copy(Bitmap.Config.ARGB_8888, false)
            ?: throw IllegalStateException("Failed to convert bitmap to software ARGB_8888")
    }

    fun toImageBuffer(bitmap: Bitmap): ImageBuffer {
        val argbBitmap = ensureSoftwareArgb(bitmap)
        val pixels = IntArray(argbBitmap.width * argbBitmap.height)
        argbBitmap.getPixels(pixels, 0, argbBitmap.width, 0, 0, argbBitmap.width, argbBitmap.height)
        return ImageBuffer(argbBitmap.width, argbBitmap.height, pixels)
    }

    fun toBitmap(buffer: ImageBuffer): Bitmap {
        return Bitmap.createBitmap(
            buffer.argbPixels,
            buffer.width,
            buffer.height,
            Bitmap.Config.ARGB_8888
        )
    }

    fun saveEnhancedJpeg(context: Context, bitmap: Bitmap): Uri? {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "LiquidGlass_$timestamp.jpg"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/LiquidGlassCamera"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null

        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                    throw IllegalStateException("JPEG compression failed")
                }
            } ?: throw IllegalStateException("Output stream unavailable")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrElse {
            resolver.delete(uri, null, null)
            null
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }
}
