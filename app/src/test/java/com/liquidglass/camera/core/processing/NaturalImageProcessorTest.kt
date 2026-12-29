package com.liquidglass.camera.core.processing

import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.QualityPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class NaturalImageProcessorTest {

    private val analyzer = SceneAnalyzer()
    private val processor = NaturalImageProcessor(analyzer)

    private fun packArgb(r: Int, g: Int, b: Int, a: Int = 0xFF): Int {
        return (a.coerceIn(0, 255) shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
    }

    private fun lumaOf(argb: Int): Double {
        val r = argb ushr 16 and 0xFF
        val g = argb ushr 8 and 0xFF
        val b = argb and 0xFF
        return 0.299 * r + 0.587 * g + 0.114 * b
    }

    private fun chromaSpread(argb: Int): Double {
        val r = argb ushr 16 and 0xFF
        val b = argb and 0xFF
        return abs(r - b).toDouble()
    }

    private fun variance(pixels: IntArray): Double {
        val lumas = pixels.map(::lumaOf)
        val mean = lumas.average()
        return lumas.sumOf { (it - mean) * (it - mean) } / lumas.size
    }

    @Test
    fun `luma denoise reduces flat-area noise variance`() {
        val width = 20
        val height = 20
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val noise = if ((x + y) % 2 == 0) 14 else -14
                val v = 120 + noise
                pixels[y * width + x] = packArgb(v, v, v)
            }
        }

        val input = ImageBuffer(width, height, pixels)
        val result = processor.enhance(
            input,
            EnhancementParams(
                chromaDenoiseStrength = 0f,
                lumaDenoiseStrength = 0.85f,
                edgeSensitivity = 35f,
                bilateralRadius = 1,
                clarityAmount = 0f,
                autoWhiteBalanceStrength = 0f,
                contrastStrength = 0f,
                shadowLift = 0f,
                highlightRollOff = 0f,
                vibrance = 0f
            )
        )

        val beforeVar = variance(input.argbPixels)
        val afterVar = variance(result.image.argbPixels)
        assertTrue(
            "Expected luma noise variance to decrease (before=$beforeVar, after=$afterVar)",
            afterVar < beforeVar * 0.45
        )
        assertTrue(result.metrics.noiseReductionPercent > 30.0)
    }

    @Test
    fun `chroma denoise removes color speckles without altering average brightness`() {
        val width = 20
        val height = 20
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                // Opposite R/B speckles centered around neutral gray 128
                val shift = if ((x + y) % 2 == 0) 22 else -22
                pixels[y * width + x] = packArgb(128 + shift, 128, 128 - shift)
            }
        }

        val input = ImageBuffer(width, height, pixels)
        val result = processor.enhance(
            input,
            EnhancementParams(
                chromaDenoiseStrength = 0.95f,
                lumaDenoiseStrength = 0f,
                edgeSensitivity = 25f,
                bilateralRadius = 2,
                clarityAmount = 0f,
                autoWhiteBalanceStrength = 0f,
                contrastStrength = 0f,
                shadowLift = 0f,
                highlightRollOff = 0f,
                vibrance = 0f
            )
        )

        val beforeSpread = input.argbPixels.map(::chromaSpread).average()
        val afterSpread = result.image.argbPixels.map(::chromaSpread).average()
        assertTrue(
            "Expected chroma speckles to drop sharply (before=$beforeSpread, after=$afterSpread)",
            afterSpread < beforeSpread * 0.35
        )
        assertTrue(
            abs(result.metrics.averageInputLuma - result.metrics.averageOutputLuma) < 3.0
        )
    }

    @Test
    fun `edge-preserving pipeline keeps strong vertical edge crisp and avoids halos`() {
        val width = 20
        val height = 20
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = if (x < 10) 40 else 210
                pixels[y * width + x] = packArgb(v, v, v)
            }
        }

        val result = processor.enhance(ImageBuffer(width, height, pixels))
        val left = lumaOf(result.image.argbPixels[10 * width + 9])
        val right = lumaOf(result.image.argbPixels[10 * width + 10])
        assertTrue(
            "Expected strong edge contrast to be preserved (left=$left, right=$right)",
            abs(right - left) > 130.0
        )
        // Bright side must not blow out to pure 255
        assertTrue("Expected highlight halo to stay controlled (right=$right)", right < 245.0)
    }

    @Test
    fun `shadow lift brightens dark midtones while protecting deep blacks`() {
        val width = 8
        val height = 8
        val darkMid = IntArray(width * height) { packArgb(48, 48, 48) }
        val deepBlack = IntArray(width * height) { packArgb(4, 4, 4) }

        val toneParams = EnhancementParams(
            chromaDenoiseStrength = 0f,
            lumaDenoiseStrength = 0f,
            clarityAmount = 0f,
            autoWhiteBalanceStrength = 0f,
            shadowLift = 0.25f,
            highlightRollOff = 0f,
            contrastStrength = 0f,
            vibrance = 0f
        )

        val liftedMid = lumaOf(processor.enhance(ImageBuffer(width, height, darkMid), toneParams).image.argbPixels[0])
        val keptBlack = lumaOf(processor.enhance(ImageBuffer(width, height, deepBlack), toneParams).image.argbPixels[0])

        assertTrue("Expected dark midtone lift (48 -> $liftedMid)", liftedMid > 62.0)
        assertTrue("Expected true black to stay grounded (4 -> $keptBlack)", keptBlack < 8.0)
    }

    @Test
    fun `scene analyzer classifies low light and adaptive policy selects wider radius on upper mid`() {
        val width = 24
        val height = 24
        val darkNoisy = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val n = if ((x * 3 + y * 5) % 2 == 0) 10 else -10
                darkNoisy[y * width + x] = packArgb(42 + n, 40 + n, 44 + n)
            }
        }
        val scene = analyzer.analyze(ImageBuffer(width, height, darkNoisy))
        assertEquals(SceneCategory.LOW_LIGHT, scene.category)

        val upperMidParams = AdaptiveEnhancementPolicy.selectParams(
            preset = EnhancementPreset.AUTO_ADAPTIVE,
            scene = scene,
            tier = DeviceTier.UPPER_MID,
            qualityPreference = QualityPreference.BALANCED
        )
        val economyParams = AdaptiveEnhancementPolicy.selectParams(
            preset = EnhancementPreset.AUTO_ADAPTIVE,
            scene = scene,
            tier = DeviceTier.ECONOMY,
            qualityPreference = QualityPreference.BALANCED
        )
        val fastParams = AdaptiveEnhancementPolicy.selectParams(
            preset = EnhancementPreset.AUTO_ADAPTIVE,
            scene = scene,
            tier = DeviceTier.UPPER_MID,
            qualityPreference = QualityPreference.FAST
        )

        assertEquals(2, upperMidParams.bilateralRadius)
        assertEquals(1, economyParams.bilateralRadius)
        assertEquals(1, fastParams.bilateralRadius)
        assertTrue(upperMidParams.chromaDenoiseStrength > 0.6f)
    }

    @Test
    fun `dampened white balance reduces strong warm cast gently without inverting it`() {
        val width = 12
        val height = 12
        val warmPixels = IntArray(width * height) { packArgb(170, 120, 80) }
        val result = processor.enhance(
            ImageBuffer(width, height, warmPixels),
            EnhancementParams(
                chromaDenoiseStrength = 0f,
                lumaDenoiseStrength = 0f,
                clarityAmount = 0f,
                autoWhiteBalanceStrength = 0.35f,
                shadowLift = 0f,
                highlightRollOff = 0f,
                contrastStrength = 0f,
                vibrance = 0f
            )
        )
        val out = result.image.argbPixels[0]
        val r = out ushr 16 and 0xFF
        val b = out and 0xFF
        assertTrue("Expected R-B cast to shrink (before=90, after=${r - b})", (r - b) < 88)
        assertTrue("Expected warm scene to remain gently warm (r=$r, b=$b)", r > b)
    }
}
