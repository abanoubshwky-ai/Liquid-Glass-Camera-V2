package com.liquidglass.camera.core.policy

import com.liquidglass.camera.core.capability.CameraHardwareLevel
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier

/**
 * Pure Kotlin decision engine that maps real hardware capabilities and
 * explicit user consent into a deterministic, language-neutral processing plan.
 */
class AdaptiveProcessingEngine {

    fun buildPlan(
        report: DeviceCapabilityReport,
        preferences: UserProcessingPreferences
    ): ProcessingPlan {
        val cameraScore = scoreCamera(report)
        val computeScore = scoreCompute(report)
        val totalScore = (cameraScore + computeScore).coerceIn(0, 100)
        val tier = classifyTier(report, cameraScore, computeScore, totalScore)

        val gpuAvailable = report.processor.vulkanHardwareLevel >= 0 ||
            report.processor.hasOpenGlEsExtensionPack

        val cloudAllowedNow = preferences.cloudProcessingEnabled &&
            report.network.isConnected &&
            (!preferences.wifiOnlyForCloud || report.network.isUnmeteredWifi)

        val cloudStatusKey = when {
            !preferences.cloudProcessingEnabled -> CloudStatusKey.DISABLED_BY_USER
            !report.network.isConnected -> CloudStatusKey.NO_NETWORK
            preferences.wifiOnlyForCloud && !report.network.isUnmeteredWifi -> CloudStatusKey.WAITING_FOR_WIFI
            else -> CloudStatusKey.READY
        }

        val decisions = buildList {
            add(decideDenoise(tier, gpuAvailable, preferences))
            add(decideClarity(tier, gpuAvailable))
            add(decideToneBalance(tier, gpuAvailable))
            add(decideColorContrast(gpuAvailable))
            add(decideMultiFrame(tier, gpuAvailable, report, preferences))
            add(decideRawPipeline(report, gpuAvailable))
            add(decideDeepAiDenoise(tier, gpuAvailable, report, preferences))
        }

        return ProcessingPlan(
            tier = tier,
            totalScore = totalScore,
            cameraScore = cameraScore,
            computeScore = computeScore,
            cloudAllowedNow = cloudAllowedNow,
            cloudStatusKey = cloudStatusKey,
            decisions = decisions
        )
    }

    private fun scoreCamera(report: DeviceCapabilityReport): Int {
        var score = 0
        score += when (report.bestCameraHardwareLevel) {
            CameraHardwareLevel.LEVEL_3 -> 25
            CameraHardwareLevel.FULL -> 20
            CameraHardwareLevel.LIMITED, CameraHardwareLevel.EXTERNAL -> 12
            CameraHardwareLevel.LEGACY -> 5
            CameraHardwareLevel.UNKNOWN -> 0
        }
        if (report.anyRearSupportsRaw) score += 10
        if (report.anyRearSupportsManual) score += 8
        if (report.anyRearHasOis) score += 7
        return score.coerceIn(0, 50)
    }

    private fun scoreCompute(report: DeviceCapabilityReport): Int {
        val p = report.processor
        var score = 0
        score += when {
            p.totalRamMb >= 11_000L -> 22
            p.totalRamMb >= 7_200L -> 18
            p.totalRamMb >= 5_200L -> 12
            p.totalRamMb >= 3_500L -> 7
            else -> 3
        }
        score += when {
            p.cpuCores >= 8 -> 12
            p.cpuCores >= 6 -> 9
            p.cpuCores >= 4 -> 5
            else -> 2
        }
        score += when {
            p.hasVulkan11 -> 12
            p.vulkanHardwareLevel >= 1 -> 10
            p.vulkanHardwareLevel == 0 -> 8
            p.hasOpenGlEsExtensionPack -> 6
            else -> 2
        }
        if (!p.isLowRamDevice) score += 4
        return score.coerceIn(0, 50)
    }

    private fun classifyTier(
        report: DeviceCapabilityReport,
        cameraScore: Int,
        computeScore: Int,
        totalScore: Int
    ): DeviceTier {
        val ramMb = report.processor.totalRamMb
        return when {
            report.processor.isLowRamDevice || ramMb < 3_500L || totalScore < 42 ->
                DeviceTier.ECONOMY
            totalScore >= 86 && ramMb >= 10_500L && report.anyRearSupportsRaw &&
                report.bestCameraHardwareLevel == CameraHardwareLevel.LEVEL_3 ->
                DeviceTier.FLAGSHIP
            totalScore >= 68 && computeScore >= 34 && ramMb >= 7_000L && cameraScore >= 24 ->
                DeviceTier.UPPER_MID
            else ->
                DeviceTier.MID_RANGE
        }
    }

    private fun decideDenoise(
        tier: DeviceTier,
        gpuAvailable: Boolean,
        preferences: UserProcessingPreferences
    ): AlgorithmDecision {
        val target = when {
            tier == DeviceTier.ECONOMY && preferences.qualityPreference == QualityPreference.MAX_QUALITY ->
                ExecutionTarget.ON_DEVICE_CPU
            gpuAvailable -> ExecutionTarget.ON_DEVICE_GPU
            else -> ExecutionTarget.ON_DEVICE_CPU
        }
        val reason = if (target == ExecutionTarget.ON_DEVICE_GPU) {
            DecisionReasonKey.DENOISE_GPU_LOCAL
        } else {
            DecisionReasonKey.DENOISE_CPU_LOCAL
        }
        return AlgorithmDecision(AlgorithmId.LUMA_CHROMA_DENOISE, target, reason)
    }

    private fun decideClarity(tier: DeviceTier, gpuAvailable: Boolean): AlgorithmDecision {
        val target = if (gpuAvailable && tier != DeviceTier.ECONOMY) {
            ExecutionTarget.ON_DEVICE_GPU
        } else {
            ExecutionTarget.ON_DEVICE_CPU
        }
        return AlgorithmDecision(
            AlgorithmId.EDGE_PRESERVING_CLARITY,
            target,
            DecisionReasonKey.CLARITY_LOCAL
        )
    }

    private fun decideToneBalance(tier: DeviceTier, gpuAvailable: Boolean): AlgorithmDecision {
        val target = if (gpuAvailable && tier != DeviceTier.ECONOMY) {
            ExecutionTarget.ON_DEVICE_GPU
        } else {
            ExecutionTarget.ON_DEVICE_CPU
        }
        return AlgorithmDecision(
            AlgorithmId.ADAPTIVE_TONE_BALANCE,
            target,
            DecisionReasonKey.TONE_BALANCE_LOCAL
        )
    }

    private fun decideColorContrast(gpuAvailable: Boolean): AlgorithmDecision {
        val target = if (gpuAvailable) ExecutionTarget.ON_DEVICE_GPU else ExecutionTarget.ON_DEVICE_CPU
        return AlgorithmDecision(
            AlgorithmId.NATURAL_COLOR_CONTRAST,
            target,
            DecisionReasonKey.COLOR_CONTRAST_LOCAL
        )
    }

    private fun decideMultiFrame(
        tier: DeviceTier,
        gpuAvailable: Boolean,
        report: DeviceCapabilityReport,
        preferences: UserProcessingPreferences
    ): AlgorithmDecision {
        val supportsBurst = report.bestRearCamera?.supportsBurstCapture == true
        if (!supportsBurst && tier == DeviceTier.ECONOMY) {
            return cloudOrFallbackDecision(
                algorithm = AlgorithmId.MULTI_FRAME_LOW_LIGHT,
                report = report,
                preferences = preferences,
                cloudReason = DecisionReasonKey.MULTI_FRAME_CLOUD_RECOMMENDED,
                optOutReason = DecisionReasonKey.MULTI_FRAME_OPTED_OUT
            )
        }
        val target = if (gpuAvailable) ExecutionTarget.ON_DEVICE_GPU else ExecutionTarget.ON_DEVICE_CPU
        return AlgorithmDecision(
            AlgorithmId.MULTI_FRAME_LOW_LIGHT,
            target,
            DecisionReasonKey.MULTI_FRAME_LOCAL
        )
    }

    private fun decideRawPipeline(
        report: DeviceCapabilityReport,
        gpuAvailable: Boolean
    ): AlgorithmDecision {
        if (!report.anyRearSupportsRaw) {
            return AlgorithmDecision(
                AlgorithmId.RAW_COMPUTATIONAL_PIPELINE,
                ExecutionTarget.UNSUPPORTED,
                DecisionReasonKey.RAW_UNSUPPORTED
            )
        }
        val target = if (gpuAvailable) ExecutionTarget.ON_DEVICE_GPU else ExecutionTarget.ON_DEVICE_CPU
        return AlgorithmDecision(
            AlgorithmId.RAW_COMPUTATIONAL_PIPELINE,
            target,
            DecisionReasonKey.RAW_LOCAL
        )
    }

    private fun decideDeepAiDenoise(
        tier: DeviceTier,
        gpuAvailable: Boolean,
        report: DeviceCapabilityReport,
        preferences: UserProcessingPreferences
    ): AlgorithmDecision {
        if (tier == DeviceTier.FLAGSHIP ||
            (tier == DeviceTier.UPPER_MID && gpuAvailable &&
                preferences.qualityPreference != QualityPreference.MAX_QUALITY)
        ) {
            return AlgorithmDecision(
                AlgorithmId.DEEP_AI_DENOISE,
                ExecutionTarget.ON_DEVICE_GPU,
                DecisionReasonKey.DEEP_AI_LOCAL
            )
        }

        val cloudReason = if (tier == DeviceTier.UPPER_MID) {
            DecisionReasonKey.DEEP_AI_CLOUD_UPPER_MID_MAX
        } else {
            DecisionReasonKey.DEEP_AI_CLOUD_RECOMMENDED
        }
        return cloudOrFallbackDecision(
            algorithm = AlgorithmId.DEEP_AI_DENOISE,
            report = report,
            preferences = preferences,
            cloudReason = cloudReason,
            optOutReason = DecisionReasonKey.DEEP_AI_OPTED_OUT
        )
    }

    private fun cloudOrFallbackDecision(
        algorithm: AlgorithmId,
        report: DeviceCapabilityReport,
        preferences: UserProcessingPreferences,
        cloudReason: DecisionReasonKey,
        optOutReason: DecisionReasonKey
    ): AlgorithmDecision {
        return when {
            !preferences.cloudProcessingEnabled ->
                AlgorithmDecision(algorithm, ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK, optOutReason)
            !report.network.isConnected ->
                AlgorithmDecision(
                    algorithm,
                    ExecutionTarget.WAITING_FOR_NETWORK,
                    DecisionReasonKey.CLOUD_WAITING_FOR_NETWORK
                )
            preferences.wifiOnlyForCloud && !report.network.isUnmeteredWifi ->
                AlgorithmDecision(
                    algorithm,
                    ExecutionTarget.WAITING_FOR_WIFI,
                    DecisionReasonKey.CLOUD_WAITING_FOR_WIFI
                )
            else ->
                AlgorithmDecision(algorithm, ExecutionTarget.CLOUD_OPTIONAL, cloudReason)
        }
    }

    fun formatShareableReport(
        report: DeviceCapabilityReport,
        plan: ProcessingPlan,
        preferences: UserProcessingPreferences
    ): String = buildString {
        val p = report.processor
        appendLine("=== Liquid Glass Camera Capability Report ===")
        if (p.marketName.isNotBlank()) {
            appendLine("Official Market Name: ${p.marketName}")
        }
        appendLine("Manufacturer: ${p.manufacturer} | Brand: ${p.brand} | Model: ${p.model} | Device: ${p.device}")
        appendLine("Android: ${p.androidVersion} (SDK ${p.sdkInt})")
        appendLine("SoC: ${p.socManufacturer.ifBlank { "N/A" }} ${p.socModel.ifBlank { "N/A" }} | Cores: ${p.cpuCores} | RAM: ${p.totalRamMb} MB (avail ${p.availableRamMb} MB)")
        appendLine("Vulkan level: ${p.vulkanHardwareLevel} | Vulkan 1.1: ${p.hasVulkan11} | GLES Ext: ${p.hasOpenGlEsExtensionPack}")
        appendLine("ABIs: ${p.supportedAbis.joinToString()}")
        appendLine("Network: connected=${report.network.isConnected}, unmeteredWifi=${report.network.isUnmeteredWifi}")
        appendLine("Tier: ${plan.tier.name} | Score: ${plan.totalScore}/100 (cam=${plan.cameraScore}, compute=${plan.computeScore})")
        appendLine("Cloud Opt-In: ${preferences.cloudProcessingEnabled} (wifiOnly=${preferences.wifiOnlyForCloud}, quality=${preferences.qualityPreference.name})")
        report.probeError?.let {
            appendLine("Probe Error: ${it.name}${report.probeErrorDetail?.let { d -> " ($d)" } ?: ""}")
        }
        appendLine("Cameras (${report.cameras.size}):")
        report.cameras.forEach { lens ->
            appendLine(
                "  - ID ${lens.cameraId} [${lens.facing}] level=${lens.hardwareLevel.name} " +
                    "RAW=${lens.supportsRaw} MANUAL=${lens.supportsManualSensor} " +
                    "BURST=${lens.supportsBurstCapture} YUV_REPROC=${lens.supportsYuvReprocessing} " +
                    "OIS=${lens.hasOis} LOGICAL=${lens.isLogicalMultiCamera} " +
                    "MAX_JPEG=${lens.maxJpegWidth}x${lens.maxJpegHeight} " +
                    "f=${lens.apertures.joinToString()} focal=${lens.focalLengthsMm.joinToString()}"
            )
        }
        appendLine("Decisions:")
        plan.decisions.forEach { d ->
            appendLine("  - ${d.algorithm.name}: ${d.target.name}")
        }
    }
}
