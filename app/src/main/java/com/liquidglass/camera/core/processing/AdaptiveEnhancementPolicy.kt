package com.liquidglass.camera.core.processing

import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.QualityPreference

/**
 * Selects natural, eye-pleasing enhancement parameters tailored to both the phone's
 * hardware tier (from AdaptiveProcessingEngine) and the actual photo's scene analysis.
 */
object AdaptiveEnhancementPolicy {

    fun selectParams(
        preset: EnhancementPreset,
        scene: SceneAnalysis,
        tier: DeviceTier,
        qualityPreference: QualityPreference = QualityPreference.BALANCED
    ): EnhancementParams {
        val canUseWideRadius = tier != DeviceTier.ECONOMY && qualityPreference != QualityPreference.FAST
        val preferStrongQuality =
            (tier == DeviceTier.UPPER_MID || tier == DeviceTier.FLAGSHIP) &&
                qualityPreference != QualityPreference.FAST

        val base = when (preset) {
            EnhancementPreset.AUTO_ADAPTIVE -> buildAutoParams(scene, canUseWideRadius, preferStrongQuality)
            EnhancementPreset.NATURAL_BALANCED -> EnhancementParams(
                chromaDenoiseStrength = 0.62f,
                lumaDenoiseStrength = 0.36f,
                edgeSensitivity = 20f,
                bilateralRadius = if (preferStrongQuality && scene.estimatedNoiseSigma >= 2.5) 2 else 1,
                clarityAmount = 0.26f,
                clarityCoringThreshold = 6f,
                haloLimit = 20f,
                autoWhiteBalanceStrength = 0.18f,
                shadowLift = 0.08f,
                highlightRollOff = 0.07f,
                contrastStrength = 0.13f,
                vibrance = 0.12f
            )
            EnhancementPreset.LOW_LIGHT_CLEAN -> EnhancementParams(
                chromaDenoiseStrength = 0.90f,
                lumaDenoiseStrength = 0.68f,
                edgeSensitivity = 28f,
                bilateralRadius = if (canUseWideRadius) 2 else 1,
                clarityAmount = 0.18f,
                clarityCoringThreshold = 9f,
                haloLimit = 16f,
                autoWhiteBalanceStrength = 0.22f,
                shadowLift = 0.18f,
                highlightRollOff = 0.12f,
                contrastStrength = 0.10f,
                vibrance = 0.14f
            )
            EnhancementPreset.HIGH_CLARITY -> EnhancementParams(
                chromaDenoiseStrength = 0.55f,
                lumaDenoiseStrength = 0.28f,
                edgeSensitivity = 18f,
                bilateralRadius = 1,
                clarityAmount = 0.52f,
                clarityCoringThreshold = 5f,
                haloLimit = 24f,
                autoWhiteBalanceStrength = 0.15f,
                shadowLift = 0.06f,
                highlightRollOff = 0.08f,
                contrastStrength = 0.18f,
                vibrance = 0.15f
            )
            EnhancementPreset.CUSTOM -> EnhancementParams()
        }

        // Slightly restrain heavy work on economy devices or FAST mode
        return if (tier == DeviceTier.ECONOMY || qualityPreference == QualityPreference.FAST) {
            base.copy(bilateralRadius = 1)
        } else {
            base
        }.clamped()
    }

    private fun buildAutoParams(
        scene: SceneAnalysis,
        canUseWideRadius: Boolean,
        preferStrongQuality: Boolean
    ): EnhancementParams {
        val noiseNorm = (scene.estimatedNoiseSigma / 8.0).toFloat().coerceIn(0f, 1f)

        val chromaDenoise = (0.45f + noiseNorm * 0.45f).coerceIn(0.42f, 0.92f)
        val lumaDenoise = (0.20f + noiseNorm * 0.48f).coerceIn(0.18f, 0.72f)
        val edgeSensitivity = 16f + noiseNorm * 14f
        val radius = if (canUseWideRadius && (noiseNorm > 0.32f || scene.category == SceneCategory.LOW_LIGHT)) {
            2
        } else if (preferStrongQuality && scene.category == SceneCategory.BACKLIT_HIGH_CONTRAST) {
            2
        } else {
            1
        }

        // Keep coring higher when noise is elevated so sharpening never amplifies grain
        val coring = 4.5f + noiseNorm * 6.5f
        val clarity = when (scene.category) {
            SceneCategory.LOW_LIGHT -> 0.18f
            SceneCategory.FLAT_HAZY -> 0.40f
            SceneCategory.BACKLIT_HIGH_CONTRAST -> 0.28f
            SceneCategory.BALANCED_DAYLIGHT -> 0.30f
        }

        val shadowLift = when (scene.category) {
            SceneCategory.LOW_LIGHT -> (0.14f + scene.shadowRatio.toFloat() * 0.20f).coerceAtMost(0.28f)
            SceneCategory.BACKLIT_HIGH_CONTRAST -> (0.15f + scene.shadowRatio.toFloat() * 0.18f).coerceAtMost(0.28f)
            SceneCategory.FLAT_HAZY -> 0.05f
            SceneCategory.BALANCED_DAYLIGHT -> (0.04f + scene.shadowRatio.toFloat() * 0.10f).coerceAtMost(0.14f)
        }

        val highlightRoll = if (scene.highlightRatio > 0.06) {
            (0.08f + scene.highlightRatio.toFloat() * 0.35f).coerceAtMost(0.24f)
        } else {
            0.05f
        }

        val contrast = when (scene.category) {
            SceneCategory.FLAT_HAZY -> 0.24f
            SceneCategory.LOW_LIGHT -> 0.10f
            SceneCategory.BACKLIT_HIGH_CONTRAST -> 0.12f
            SceneCategory.BALANCED_DAYLIGHT -> 0.14f
        }

        val vibrance = when {
            scene.averageSaturation < 0.22 -> 0.22f
            scene.averageSaturation < 0.38 -> 0.14f
            else -> 0.08f
        }

        return EnhancementParams(
            chromaDenoiseStrength = chromaDenoise,
            lumaDenoiseStrength = lumaDenoise,
            edgeSensitivity = edgeSensitivity,
            bilateralRadius = radius,
            clarityAmount = clarity,
            clarityCoringThreshold = coring,
            haloLimit = 22f,
            autoWhiteBalanceStrength = 0.20f,
            shadowLift = shadowLift,
            highlightRollOff = highlightRoll,
            contrastStrength = contrast,
            vibrance = vibrance
        )
    }
}
