package com.liquidglass.camera.core.policy

import com.liquidglass.camera.core.capability.DeviceTier

enum class AlgorithmId {
    LUMA_CHROMA_DENOISE,
    EDGE_PRESERVING_CLARITY,
    ADAPTIVE_TONE_BALANCE,
    NATURAL_COLOR_CONTRAST,
    MULTI_FRAME_LOW_LIGHT,
    RAW_COMPUTATIONAL_PIPELINE,
    DEEP_AI_DENOISE
}

enum class ExecutionTarget {
    ON_DEVICE_CPU,
    ON_DEVICE_GPU,
    CLOUD_OPTIONAL,
    WAITING_FOR_WIFI,
    WAITING_FOR_NETWORK,
    OPTED_OUT_LOCAL_FALLBACK,
    UNSUPPORTED
}

enum class QualityPreference {
    FAST,
    BALANCED,
    MAX_QUALITY
}

enum class CloudStatusKey {
    DISABLED_BY_USER,
    NO_NETWORK,
    WAITING_FOR_WIFI,
    READY
}

enum class DecisionReasonKey {
    DENOISE_GPU_LOCAL,
    DENOISE_CPU_LOCAL,
    CLARITY_LOCAL,
    TONE_BALANCE_LOCAL,
    COLOR_CONTRAST_LOCAL,
    MULTI_FRAME_LOCAL,
    MULTI_FRAME_CLOUD_RECOMMENDED,
    MULTI_FRAME_OPTED_OUT,
    RAW_UNSUPPORTED,
    RAW_LOCAL,
    DEEP_AI_LOCAL,
    DEEP_AI_CLOUD_UPPER_MID_MAX,
    DEEP_AI_CLOUD_RECOMMENDED,
    DEEP_AI_OPTED_OUT,
    CLOUD_WAITING_FOR_NETWORK,
    CLOUD_WAITING_FOR_WIFI
}

data class UserProcessingPreferences(
    val cloudProcessingEnabled: Boolean = false,
    val wifiOnlyForCloud: Boolean = true,
    val qualityPreference: QualityPreference = QualityPreference.BALANCED
)

data class AlgorithmDecision(
    val algorithm: AlgorithmId,
    val target: ExecutionTarget,
    val reasonKey: DecisionReasonKey
)

data class ProcessingPlan(
    val tier: DeviceTier,
    val totalScore: Int,
    val cameraScore: Int,
    val computeScore: Int,
    val cloudAllowedNow: Boolean,
    val cloudStatusKey: CloudStatusKey,
    val decisions: List<AlgorithmDecision>
)
