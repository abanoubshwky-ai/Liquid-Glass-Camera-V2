package com.liquidglass.camera.core.processing

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class NaturalImageProcessorTest {

    private val processor = NaturalImageProcessor()

    private fun packArgb(r: Int, g: Int, b: Int): Int {
        return (0xFF shl 24) or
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

    private fun variance(pixels: IntArray): Double {
        val lumas = pixels.map(::lumaOf)
        val mean = lumas.average()
        return lumas.sumOf { (it - mean) * (it - mean) } / lumas.size
    }

    @Test
    fun `denoise reduces flat-area noise variance`() {
        val width = 16
        val height = 16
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
                denoiseStrength = 0.85f,
                edgeSensitivity = 35f,
                clarityAmount = 0f,
                contrastStrength = 0f,
                shadowLift = 0f,
                highlightRollOff = 0f,
                vibrance = 0f
            )
        )

        val beforeVar = variance(input.argbPixels)
        val afterVar = variance(result.image.argbPixels)
        assertTrue(
            "Expected noise variance to decrease (before=$beforeVar, after=$afterVar)",
            afterVar < beforeVar * 0.4
        )
    }

    @Test
    fun `edge-preserving pipeline keeps strong vertical edge crisp`() {
        val width = 16
        val height = 16
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = if (x < 8) 40 else 210
                pixels[y * width + x] = packArgb(v, v, v)
            }
        }

        val result = processor.enhance(ImageBuffer(width, height, pixels))
        val left = lumaOf(result.image.argbPixels[8 * width + 7])
        val right = lumaOf(result.image.argbPixels[8 * width + 8])
        assertTrue(
            "Expected strong edge contrast to be preserved (left=$left, right=$right)",
            abs(right - left) > 130.0
        )
    }
}
