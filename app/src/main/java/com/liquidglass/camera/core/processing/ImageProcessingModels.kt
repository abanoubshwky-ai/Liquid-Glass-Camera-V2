package com.liquidglass.camera.core.processing

/**
 * Pure Kotlin ARGB_8888 image buffer so all image-processing algorithms remain
 * platform-independent, unit-testable via JUnit, and ready to mirror in GPU shaders.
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

enum class EnhancementPreset {
    AUTO_ADAPTIVE,
    NATURAL_BALANCED,
    LOW_LIGHT_CLEAN,
    HIGH_CLARITY,
    CUSTOM
}

enum class SceneCategory {
    LOW_LIGHT,
    BACKLIT_HIGH_CONTRAST,
    FLAT_HAZY,
    BALANCED_DAYLIGHT
}

data class SceneAnalysis(
    val averageLuma: Double,
    val p05Luma: Int,
    val p95Luma: Int,
    val dynamicRange: Int,
    val shadowRatio: Double,
    val highlightRatio: Double,
    val averageSaturation: Double,
    val estimatedNoiseSigma: Double,
    val meanR: Double,
    val meanG: Double,
    val meanB: Double,
    val category: SceneCategory
)

data class EnhancementParams(
    val chromaDenoiseStrength: Float = 0.65f,
    val lumaDenoiseStrength: Float = 0.40f,
    val edgeSensitivity: Float = 22f,
    val bilateralRadius: Int = 1,
    val clarityAmount: Float = 0.28f,
    val clarityCoringThreshold: Float = 6f,
    val haloLimit: Float = 22f,
    val autoWhiteBalanceStrength: Float = 0.22f,
    val shadowLift: Float = 0.10f,
    val highlightRollOff: Float = 0.08f,
    val contrastStrength: Float = 0.14f,
    val vibrance: Float = 0.14f
) {
    fun clamped(): EnhancementParams = copy(
        chromaDenoiseStrength = chromaDenoiseStrength.coerceIn(0f, 1f),
        lumaDenoiseStrength = lumaDenoiseStrength.coerceIn(0f, 1f),
        edgeSensitivity = edgeSensitivity.coerceIn(4f, 60f),
        bilateralRadius = bilateralRadius.coerceIn(1, 2),
        clarityAmount = clarityAmount.coerceIn(0f, 1f),
        clarityCoringThreshold = clarityCoringThreshold.coerceIn(0f, 25f),
        haloLimit = haloLimit.coerceIn(4f, 48f),
        autoWhiteBalanceStrength = autoWhiteBalanceStrength.coerceIn(0f, 0.65f),
        shadowLift = shadowLift.coerceIn(0f, 0.35f),
        highlightRollOff = highlightRollOff.coerceIn(0f, 0.35f),
        contrastStrength = contrastStrength.coerceIn(0f, 0.45f),
        vibrance = vibrance.coerceIn(0f, 0.45f)
    )
}

data class ProcessingMetrics(
    val durationMs: Long,
    val averageInputLuma: Double,
    val averageOutputLuma: Double,
    val beforeNoiseEstimate: Double,
    val afterNoiseEstimate: Double,
    val noiseReductionPercent: Double,
    val sceneAnalysis: SceneAnalysis,
    val appliedParams: EnhancementParams
)

data class EnhancementResult(
    val image: ImageBuffer,
    val metrics: ProcessingMetrics
)

interface ImageEnhancer {
    fun enhance(
        input: ImageBuffer,
        params: EnhancementParams = EnhancementParams()
    ): EnhancementResult
}
