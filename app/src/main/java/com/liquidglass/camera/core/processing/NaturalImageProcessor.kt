package com.liquidglass.camera.core.processing

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Multi-stage pure-Kotlin computational image enhancement pipeline targeting clean,
 * natural, eye-pleasing photos:
 * 1) Scene analysis (histogram, dynamic range, color cast, median Laplacian noise).
 * 2) RGB -> YCbCr separation so color noise and brightness grain are treated independently.
 * 3) Edge-guided chroma denoising (strongly removes color speckles without color bleeding).
 * 4) LUT-accelerated edge-preserving bilateral luma denoising (radius 1 or 2).
 * 5) Coring-gated, halo-limited clarity enhancement (sharpens real structure, not noise).
 * 6) Natural adaptive tone curve (shadow lift preserving true blacks, highlight roll-off, soft S-curve).
 * 7) Dampened auto white balance + skin-tone-safe vibrance.
 */
class NaturalImageProcessor(
    private val sceneAnalyzer: SceneAnalyzer = SceneAnalyzer()
) : ImageEnhancer {

    override fun enhance(input: ImageBuffer, params: EnhancementParams): EnhancementResult {
        val startNs = System.nanoTime()
        val p = params.clamped()
        val width = input.width
        val height = input.height
        val size = width * height

        val scene = sceneAnalyzer.analyze(input)

        val alpha = IntArray(size)
        val yBuf = FloatArray(size)
        val cbBuf = FloatArray(size)
        val crBuf = FloatArray(size)

        for (i in 0 until size) {
            val px = input.argbPixels[i]
            alpha[i] = px ushr 24 and 0xFF
            val r = (px ushr 16 and 0xFF).toFloat()
            val g = (px ushr 8 and 0xFF).toFloat()
            val b = (px and 0xFF).toFloat()

            yBuf[i] = 0.299f * r + 0.587f * g + 0.114f * b
            cbBuf[i] = -0.168736f * r - 0.331264f * g + 0.5f * b
            crBuf[i] = 0.5f * r - 0.418688f * g - 0.081312f * b
        }

        val radius = p.bilateralRadius
        val spatialWeights = buildSpatialWeights(radius)
        val lumaLut = buildGaussianLut(p.edgeSensitivity)
        // Slightly tighter luma guide for chroma avoids color bleeding across strong edges
        val chromaGuideLut = buildGaussianLut(max(p.edgeSensitivity * 0.85f, 8f))

        val outY = FloatArray(size)
        val outCb = FloatArray(size)
        val outCr = FloatArray(size)

        val chromaMix = p.chromaDenoiseStrength
        val lumaMix = p.lumaDenoiseStrength

        // Stage 2 & 3: Joint edge-preserving chroma + luma bilateral denoising
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                val cY = yBuf[idx]
                val cCb = cbBuf[idx]
                val cCr = crBuf[idx]

                var sumLumaW = 0f
                var accY = 0f
                var sumChromaW = 0f
                var accCb = 0f
                var accCr = 0f

                var k = 0
                for (dy in -radius..radius) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    val nRow = ny * width
                    for (dx in -radius..radius) {
                        val nx = (x + dx).coerceIn(0, width - 1)
                        val nIdx = nRow + nx
                        val spW = spatialWeights[k++]

                        val diffY = abs(yBuf[nIdx] - cY).toInt().coerceIn(0, 255)

                        val wLuma = spW * lumaLut[diffY]
                        sumLumaW += wLuma
                        accY += yBuf[nIdx] * wLuma

                        // Chroma tolerates slightly wider averaging as long as luma edge is similar
                        val wChroma = spW * chromaGuideLut[diffY]
                        sumChromaW += wChroma
                        accCb += cbBuf[nIdx] * wChroma
                        accCr += crBuf[nIdx] * wChroma
                    }
                }

                val filtY = if (sumLumaW > 0f) accY / sumLumaW else cY
                val filtCb = if (sumChromaW > 0f) accCb / sumChromaW else cCb
                val filtCr = if (sumChromaW > 0f) accCr / sumChromaW else cCr

                outY[idx] = cY + (filtY - cY) * lumaMix
                outCb[idx] = cCb + (filtCb - cCb) * chromaMix
                outCr[idx] = cCr + (filtCr - cCr) * chromaMix
            }
        }

        // Compute dampened white-balance channel gains (never destroys warm golden scenes)
        val (gainR, gainG, gainB) = computeDampenedAwbGains(scene, p.autoWhiteBalanceStrength)

        val outputPixels = IntArray(size)
        var outputLumaSum = 0.0

        val clarity = p.clarityAmount
        val coring = p.clarityCoringThreshold
        val haloLimit = p.haloLimit
        val contrast = p.contrastStrength
        val shadowLift = p.shadowLift
        val highlightRoll = p.highlightRollOff
        val vibrance = p.vibrance

        // Stage 4, 5 & 6: Coring-gated clarity + natural tone curve + AWB + skin-safe vibrance
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                val cY = outY[idx]

                // 3x3 local luminance average for micro-contrast / clarity
                var blurY = 0f
                for (dy in -1..1) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    val nRow = ny * width
                    for (dx in -1..1) {
                        val nx = (x + dx).coerceIn(0, width - 1)
                        blurY += outY[nRow + nx]
                    }
                }
                blurY /= 9f

                val detail = cY - blurY
                val absDetail = abs(detail)
                val gatedDetail = if (absDetail > coring && clarity > 0f) {
                    val sign = if (detail >= 0f) 1f else -1f
                    sign * min(absDetail - coring, haloLimit)
                } else {
                    0f
                }

                var tY = ((cY + gatedDetail * clarity) / 255f).coerceIn(0f, 1f)

                // Soft shadow lift that protects rich true blacks (smooth fade near 0)
                if (shadowLift > 0f) {
                    val blackGuard = smoothStep(0.02f, 0.22f, tY)
                    val shadowMask = (1f - tY).pow(2.1f) * blackGuard
                    tY += shadowLift * shadowMask
                }

                // Highlight roll-off protects bright skies and lamps from blowing out
                if (highlightRoll > 0f) {
                    val highlightMask = tY.pow(2.2f) * (1f - tY)
                    tY -= highlightRoll * highlightMask * 1.4f
                }

                // Gentle S-curve contrast around midtones
                if (contrast > 0f) {
                    val sCurve = tY * tY * (3f - 2f * tY)
                    tY += (sCurve - tY) * contrast
                }

                val finalY = (tY * 255f).coerceIn(0f, 255f)
                val cb = outCb[idx]
                val cr = outCr[idx]

                // YCbCr -> RGB with dampened white balance
                var r = ((finalY + 1.402f * cr) * gainR).coerceIn(0f, 255f)
                var g = ((finalY - 0.344136f * cb - 0.714136f * cr) * gainG).coerceIn(0f, 255f)
                var b = ((finalY + 1.772f * cb) * gainB).coerceIn(0f, 255f)

                // Natural vibrance with skin-tone protection
                if (vibrance > 0f) {
                    val maxCh = max(r, max(g, b))
                    val minCh = min(r, min(g, b))
                    val sat = if (maxCh > 0f) (maxCh - minCh) / maxCh else 0f
                    val skinFactor = skinToneProtectionFactor(cb, cr)
                    val boost = vibrance * (1f - sat) * skinFactor
                    val postY = 0.299f * r + 0.587f * g + 0.114f * b
                    r = (postY + (r - postY) * (1f + boost)).coerceIn(0f, 255f)
                    g = (postY + (g - postY) * (1f + boost)).coerceIn(0f, 255f)
                    b = (postY + (b - postY) * (1f + boost)).coerceIn(0f, 255f)
                }

                outputLumaSum += 0.299f * r + 0.587f * g + 0.114f * b

                outputPixels[idx] = (alpha[idx] shl 24) or
                    (r.roundToInt().coerceIn(0, 255) shl 16) or
                    (g.roundToInt().coerceIn(0, 255) shl 8) or
                    b.roundToInt().coerceIn(0, 255)
            }
        }

        val outputBuffer = ImageBuffer(width, height, outputPixels)
        val afterNoise = sceneAnalyzer.estimateNoiseSigma(outputPixels, width, height)
        val beforeNoise = scene.estimatedNoiseSigma
        val reductionPct = if (beforeNoise > 0.01) {
            (((beforeNoise - afterNoise) / beforeNoise) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val durationMs = (System.nanoTime() - startNs) / 1_000_000L

        return EnhancementResult(
            image = outputBuffer,
            metrics = ProcessingMetrics(
                durationMs = durationMs,
                averageInputLuma = scene.averageLuma,
                averageOutputLuma = outputLumaSum / size,
                beforeNoiseEstimate = beforeNoise,
                afterNoiseEstimate = afterNoise,
                noiseReductionPercent = reductionPct,
                sceneAnalysis = scene,
                appliedParams = p
            )
        )
    }

    private fun computeDampenedAwbGains(
        scene: SceneAnalysis,
        strength: Float
    ): Triple<Float, Float, Float> {
        if (strength <= 0f) return Triple(1f, 1f, 1f)
        val avgMean = (scene.meanR + scene.meanG + scene.meanB) / 3.0
        if (avgMean < 25.0 || scene.meanR < 5.0 || scene.meanG < 5.0 || scene.meanB < 5.0) {
            return Triple(1f, 1f, 1f)
        }
        val maxDiff = max(
            abs(scene.meanR - avgMean),
            max(abs(scene.meanG - avgMean), abs(scene.meanB - avgMean))
        )
        // Skip correction on nearly neutral scenes
        if (maxDiff < 3.5) return Triple(1f, 1f, 1f)

        val rawR = (avgMean / scene.meanR).toFloat().coerceIn(0.86f, 1.16f)
        val rawG = (avgMean / scene.meanG).toFloat().coerceIn(0.92f, 1.08f)
        val rawB = (avgMean / scene.meanB).toFloat().coerceIn(0.86f, 1.16f)

        val gR = 1f + (rawR - 1f) * strength
        val gG = 1f + (rawG - 1f) * strength
        val gB = 1f + (rawB - 1f) * strength

        // Normalize to preserve overall scene brightness
        val lumaScale = 1f / (0.299f * gR + 0.587f * gG + 0.114f * gB)
        return Triple(gR * lumaScale, gG * lumaScale, gB * lumaScale)
    }

    /**
     * Returns 0.35 inside typical human skin chroma cluster (keeps portraits natural),
     * transitioning smoothly to 1.0 outside.
     */
    private fun skinToneProtectionFactor(cb: Float, cr: Float): Float {
        return if (cb in -34f..-2f && cr in 8f..44f) 0.35f else 1.0f
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun buildSpatialWeights(radius: Int): FloatArray {
        val side = radius * 2 + 1
        val weights = FloatArray(side * side)
        val sigmaSpatial = if (radius == 1) 1.1f else 1.75f
        val denom = 2f * sigmaSpatial * sigmaSpatial
        var k = 0
        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                weights[k++] = exp(-((dx * dx + dy * dy).toFloat()) / denom)
            }
        }
        return weights
    }

    private fun buildGaussianLut(sigma: Float): FloatArray {
        val safeSigma = max(sigma, 1f)
        val denom = 2f * safeSigma * safeSigma
        return FloatArray(256) { d -> exp(-(d * d).toFloat() / denom) }
    }
}
