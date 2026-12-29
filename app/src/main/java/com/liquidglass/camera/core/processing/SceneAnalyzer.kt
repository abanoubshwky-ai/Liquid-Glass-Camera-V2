package com.liquidglass.camera.core.processing

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Fast, pure-Kotlin scene analyzer that inspects luminance distribution, dynamic range,
 * color cast, average saturation, and median Laplacian noise estimate.
 * Subsamples large frames so even 12MP buffers analyze quickly.
 */
class SceneAnalyzer {

    fun analyze(buffer: ImageBuffer): SceneAnalysis {
        val width = buffer.width
        val height = buffer.height
        val pixels = buffer.argbPixels

        val totalPixels = width.toLong() * height.toLong()
        val stride = max(1, sqrt(totalPixels / TARGET_SAMPLES.toDouble()).toInt())

        val lumaHistogram = IntArray(256)
        var sampleCount = 0
        var sumLuma = 0.0
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumSat = 0.0
        var shadowCount = 0
        var highlightCount = 0

        for (y in 0 until height step stride) {
            val rowOffset = y * width
            for (x in 0 until width step stride) {
                val px = pixels[rowOffset + x]
                val r = px ushr 16 and 0xFF
                val g = px ushr 8 and 0xFF
                val b = px and 0xFF
                val luma = (0.299 * r + 0.587 * g + 0.114 * b)
                val lumaBin = luma.toInt().coerceIn(0, 255)

                lumaHistogram[lumaBin]++
                sumLuma += luma
                sumR += r
                sumG += g
                sumB += b

                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                sumSat += if (maxCh > 0) (maxCh - minCh).toDouble() / maxCh else 0.0

                if (lumaBin < SHADOW_LUMA_THRESHOLD) shadowCount++
                if (lumaBin > HIGHLIGHT_LUMA_THRESHOLD) highlightCount++
                sampleCount++
            }
        }

        val safeCount = max(sampleCount, 1)
        val avgLuma = sumLuma / safeCount
        val p05 = percentile(lumaHistogram, safeCount, 0.05)
        val p95 = percentile(lumaHistogram, safeCount, 0.95)
        val dynamicRange = max(0, p95 - p05)
        val shadowRatio = shadowCount.toDouble() / safeCount
        val highlightRatio = highlightCount.toDouble() / safeCount
        val avgSat = sumSat / safeCount
        val noiseSigma = estimateNoiseSigma(pixels, width, height, stride)

        val category = when {
            avgLuma < 82.0 || (shadowRatio > 0.45 && noiseSigma >= 3.0) -> SceneCategory.LOW_LIGHT
            shadowRatio > 0.24 && highlightRatio > 0.10 -> SceneCategory.BACKLIT_HIGH_CONTRAST
            dynamicRange < 95 -> SceneCategory.FLAT_HAZY
            else -> SceneCategory.BALANCED_DAYLIGHT
        }

        return SceneAnalysis(
            averageLuma = avgLuma,
            p05Luma = p05,
            p95Luma = p95,
            dynamicRange = dynamicRange,
            shadowRatio = shadowRatio,
            highlightRatio = highlightRatio,
            averageSaturation = avgSat,
            estimatedNoiseSigma = noiseSigma,
            meanR = sumR / safeCount,
            meanG = sumG / safeCount,
            meanB = sumB / safeCount,
            category = category
        )
    }

    /**
     * Robust Immerkaer-inspired Laplacian median noise estimator.
     * Using the median of |4*center - neighbors| makes it resistant to sharp real edges.
     */
    fun estimateNoiseSigma(
        pixels: IntArray,
        width: Int,
        height: Int,
        stride: Int = max(1, sqrt((width.toLong() * height.toLong()) / TARGET_SAMPLES.toDouble()).toInt())
    ): Double {
        if (width < 3 || height < 3) return 0.0
        val lapHist = IntArray(256)
        var count = 0

        for (y in 1 until height - 1 step stride) {
            val row = y * width
            for (x in 1 until width - 1 step stride) {
                val c = fastLuma(pixels[row + x])
                val l = fastLuma(pixels[row + x - 1])
                val r = fastLuma(pixels[row + x + 1])
                val u = fastLuma(pixels[row - width + x])
                val d = fastLuma(pixels[row + width + x])

                val lap = abs(4.0 * c - l - r - u - d)
                val bin = lap.toInt().coerceIn(0, 255)
                lapHist[bin]++
                count++
            }
        }

        if (count == 0) return 0.0
        val medianLap = percentile(lapHist, count, 0.50)
        // Scale factor approximating sigma from 4-neighbor Laplacian absolute median
        return medianLap * 0.25
    }

    private fun fastLuma(argb: Int): Double {
        val r = argb ushr 16 and 0xFF
        val g = argb ushr 8 and 0xFF
        val b = argb and 0xFF
        return 0.299 * r + 0.587 * g + 0.114 * b
    }

    private fun percentile(histogram: IntArray, total: Int, p: Double): Int {
        val target = (total * p).toInt().coerceAtLeast(1)
        var running = 0
        for (i in histogram.indices) {
            running += histogram[i]
            if (running >= target) return i
        }
        return histogram.lastIndex
    }

    companion object {
        private const val TARGET_SAMPLES = 36_000
        private const val SHADOW_LUMA_THRESHOLD = 48
        private const val HIGHLIGHT_LUMA_THRESHOLD = 215
    }
}
