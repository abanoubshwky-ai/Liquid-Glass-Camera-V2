package com.liquidglass.camera.core.processing

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure Kotlin image buffer (ARGB_8888 IntArray) so core enhancement math
 * stays portable, testable via JUnit, and ready to be mirrored in GPU shaders in Phase 3.
 */
data class ImageBuffer(
    val width: Int,
    val height: Int,
    val argbPixels: IntArray
) {
    init {
        require(width > 0 && height > 0) { "Image dimensions must be positive." }
        require(argbPixels.size == width * height) {
            "Pixel buffer size (${argbPixels.size}) must match width * height (${width * height})."
        }
    }
}

data class EnhancementParams(
    val denoiseStrength: Float = 0.45f,
    val edgeSensitivity: Float = 22f,
    val clarityAmount: Float = 0.28f,
    val clarityCoringThreshold: Float = 6f,
    val contrastStrength: Float = 0.14f,
    val shadowLift: Float = 0.08f,
    val highlightRollOff: Float = 0.06f,
    val vibrance: Float = 0.12f
)

data class ProcessingMetrics(
    val durationMs: Long,
    val averageInputLuma: Double,
    val averageOutputLuma: Double
)

data class EnhancementResult(
    val image: ImageBuffer,
    val metrics: ProcessingMetrics
)

interface ImageEnhancer {
    fun enhance(input: ImageBuffer, params: EnhancementParams = EnhancementParams()): EnhancementResult
}

/**
 * Baseline CPU enhancer targeting natural, eye-pleasing photos:
 * 1) Edge-preserving bilateral denoise (removes flat-area grain without smudging edges).
 * 2) Coring-gated clarity / unsharp mask (enhances real structure without harsh halos).
 * 3) Soft shadow lift, highlight protection, gentle S-curve contrast, and natural vibrance.
 */
class NaturalImageProcessor : ImageEnhancer {

    override fun enhance(input: ImageBuffer, params: EnhancementParams): EnhancementResult {
        val startNs = System.nanoTime()
        val width = input.width
        val height = input.height
        val size = width * height

        val srcR = FloatArray(size)
        val srcG = FloatArray(size)
        val srcB = FloatArray(size)
        val srcA = IntArray(size)
        val luma = FloatArray(size)

        var inputLumaSum = 0.0
        for (i in 0 until size) {
            val px = input.argbPixels[i]
            srcA[i] = px ushr 24 and 0xFF
            val r = (px ushr 16 and 0xFF).toFloat()
            val g = (px ushr 8 and 0xFF).toFloat()
            val b = (px and 0xFF).toFloat()
            srcR[i] = r
            srcG[i] = g
            srcB[i] = b
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            luma[i] = y
            inputLumaSum += y
        }

        // Stage 1: 3x3 edge-preserving bilateral denoise
        val denR = FloatArray(size)
        val denG = FloatArray(size)
        val denB = FloatArray(size)
        val denLuma = FloatArray(size)
        val sigmaRangeSq2 = 2f * max(params.edgeSensitivity, 1f).pow(2)
        val denoiseMix = params.denoiseStrength.coerceIn(0f, 1f)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                val cR = srcR[idx]
                val cG = srcG[idx]
                val cB = srcB[idx]
                val cY = luma[idx]

                var sumW = 0f
                var accR = 0f
                var accG = 0f
                var accB = 0f

                for (dy in -1..1) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    for (dx in -1..1) {
                        val nx = (x + dx).coerceIn(0, width - 1)
                        val nIdx = ny * width + nx
                        val spatialW = if (dx == 0 && dy == 0) 1.0f else if (dx == 0 || dy == 0) 0.72f else 0.5f
                        val diffY = luma[nIdx] - cY
                        val rangeW = exp(-(diffY * diffY) / sigmaRangeSq2)
                        val w = spatialW * rangeW
                        sumW += w
                        accR += srcR[nIdx] * w
                        accG += srcG[nIdx] * w
                        accB += srcB[nIdx] * w
                    }
                }

                val filtR = accR / sumW
                val filtG = accG / sumW
                val filtB = accB / sumW

                val outR = cR + (filtR - cR) * denoiseMix
                val outG = cG + (filtG - cG) * denoiseMix
                val outB = cB + (filtB - cB) * denoiseMix

                denR[idx] = outR
                denG[idx] = outG
                denB[idx] = outB
                denLuma[idx] = 0.299f * outR + 0.587f * outG + 0.114f * outB
            }
        }

        // Stage 2 & 3: Coring-gated clarity + balanced tone curve + gentle vibrance
        val outputPixels = IntArray(size)
        var outputLumaSum = 0.0

        val clarity = params.clarityAmount.coerceIn(0f, 1f)
        val coring = max(params.clarityCoringThreshold, 0f)
        val contrast = params.contrastStrength.coerceIn(0f, 0.5f)
        val shadowLift = params.shadowLift.coerceIn(0f, 0.3f)
        val highlightRoll = params.highlightRollOff.coerceIn(0f, 0.3f)
        val vibrance = params.vibrance.coerceIn(0f, 0.5f)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                val cY = denLuma[idx]

                // Local 3x3 average luma for gentle unsharp mask
                var blurY = 0f
                for (dy in -1..1) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    for (dx in -1..1) {
                        val nx = (x + dx).coerceIn(0, width - 1)
                        blurY += denLuma[ny * width + nx]
                    }
                }
                blurY /= 9f

                val detail = cY - blurY
                val absDetail = abs(detail)
                val gatedDetail = if (absDetail > coring) {
                    val sign = if (detail >= 0f) 1f else -1f
                    // Soft clamp prevents harsh white halos on high-contrast edges
                    sign * min(absDetail - coring, 24f)
                } else {
                    0f
                }

                var targetY = (cY + gatedDetail * clarity) / 255f
                targetY = targetY.coerceIn(0f, 1f)

                // Soft shadow lift & highlight protection
                targetY += shadowLift * (1f - targetY) * (1f - targetY) * targetY
                targetY -= highlightRoll * targetY * targetY * (1f - targetY)

                // Gentle natural S-curve contrast around midpoint
                val sCurve = targetY * targetY * (3f - 2f * targetY)
                targetY = targetY + (sCurve - targetY) * contrast
                targetY = targetY.coerceIn(0f, 1f)

                val lumaDelta = (targetY * 255f) - cY
                var r = (denR[idx] + lumaDelta).coerceIn(0f, 255f)
                var g = (denG[idx] + lumaDelta).coerceIn(0f, 255f)
                var b = (denB[idx] + lumaDelta).coerceIn(0f, 255f)

                // Natural vibrance: boosts muted colors slightly more than already vivid ones
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val sat = if (maxCh > 0f) (maxCh - minCh) / maxCh else 0f
                val boost = vibrance * (1f - sat)
                val finalY = 0.299f * r + 0.587f * g + 0.114f * b

                r = (finalY + (r - finalY) * (1f + boost)).coerceIn(0f, 255f)
                g = (finalY + (g - finalY) * (1f + boost)).coerceIn(0f, 255f)
                b = (finalY + (b - finalY) * (1f + boost)).coerceIn(0f, 255f)

                outputLumaSum += 0.299f * r + 0.587f * g + 0.114f * b

                val packed = (srcA[idx] shl 24) or
                    (r.roundToInt().coerceIn(0, 255) shl 16) or
                    (g.roundToInt().coerceIn(0, 255) shl 8) or
                    b.roundToInt().coerceIn(0, 255)
                outputPixels[idx] = packed
            }
        }

        val durationMs = (System.nanoTime() - startNs) / 1_000_000L
        return EnhancementResult(
            image = ImageBuffer(width, height, outputPixels),
            metrics = ProcessingMetrics(
                durationMs = durationMs,
                averageInputLuma = inputLumaSum / size,
                averageOutputLuma = outputLumaSum / size
            )
        )
    }
}
