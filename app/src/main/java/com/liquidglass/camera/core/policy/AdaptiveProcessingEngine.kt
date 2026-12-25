package com.liquidglass.camera.core.policy

import com.liquidglass.camera.core.capability.CameraHardwareLevel
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier

/**
 * Pure Kotlin decision engine that maps real hardware capabilities and
 * explicit user consent into a deterministic on-device vs. cloud plan.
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

        val cloudStatusSummary = when {
            !preferences.cloudProcessingEnabled ->
                "المعالجة السحابية مغلقة (خصوصية كاملة • بدون استهلاك إنترنت)."
            !report.network.isConnected ->
                "المعالجة السحابية مفعلة، لكن لا يوجد اتصال حالياً — سيعتمد التطبيق على المعالجة المحلية."
            preferences.wifiOnlyForCloud && !report.network.isUnmeteredWifi ->
                "المعالجة السحابية تنتظر اتصال Wi-Fi لحماية باقة البيانات."
            else ->
                "المعالجة السحابية جاهزة للخوارزميات الثقيلة عند الحاجة."
        }

        val decisions = buildList {
            // 1. Noise Reduction
            add(decideDenoise(tier, gpuAvailable, preferences))

            // 2. Edge-preserving Clarity
            add(decideClarity(tier, gpuAvailable))

            // 3. Adaptive Tone Balance
            add(decideToneBalance(tier, gpuAvailable))

            // 4. Natural Color Contrast
            add(decideColorContrast(gpuAvailable))

            // 5. Multi-frame Low Light / HDR
            add(decideMultiFrame(tier, gpuAvailable, report, preferences))

            // 6. RAW Computational Pipeline
            add(decideRawPipeline(report, gpuAvailable))

            // 7. Deep AI Denoise (heaviest workload)
            add(decideDeepAiDenoise(tier, gpuAvailable, report, preferences))
        }

        return ProcessingPlan(
            tier = tier,
            totalScore = totalScore,
            cameraScore = cameraScore,
            computeScore = computeScore,
            cloudAllowedNow = cloudAllowedNow,
            cloudStatusSummaryAr = cloudStatusSummary,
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
        val reason = when (target) {
            ExecutionTarget.ON_DEVICE_GPU ->
                "يعمل محلياً عبر معالج الرسوميات لتقليل التشويش بسرعة وبدون استهلاك إنترنت."
            else ->
                "يعمل محلياً بنسخة خفيفة على المعالج للحفاظ على سرعة الالتقاط."
        }
        return AlgorithmDecision(AlgorithmId.LUMA_CHROMA_DENOISE, target, reason)
    }

    private fun decideClarity(tier: DeviceTier, gpuAvailable: Boolean): AlgorithmDecision {
        val target = if (gpuAvailable && tier != DeviceTier.ECONOMY) {
            ExecutionTarget.ON_DEVICE_GPU
        } else {
            ExecutionTarget.ON_DEVICE_CPU
        }
        val reason = "تحسين وضوح الحواف الحقيقية فقط (بدون هالات مزعجة) محلياً بالكامل."
        return AlgorithmDecision(AlgorithmId.EDGE_PRESERVING_CLARITY, target, reason)
    }

    private fun decideToneBalance(tier: DeviceTier, gpuAvailable: Boolean): AlgorithmDecision {
        val target = if (gpuAvailable && tier != DeviceTier.ECONOMY) {
            ExecutionTarget.ON_DEVICE_GPU
        } else {
            ExecutionTarget.ON_DEVICE_CPU
        }
        val reason = "موازنة الإضاءة والظلال محلياً لإخراج صورة نقية ومريحة للعين."
        return AlgorithmDecision(AlgorithmId.ADAPTIVE_TONE_BALANCE, target, reason)
    }

    private fun decideColorContrast(gpuAvailable: Boolean): AlgorithmDecision {
        val target = if (gpuAvailable) ExecutionTarget.ON_DEVICE_GPU else ExecutionTarget.ON_DEVICE_CPU
        return AlgorithmDecision(
            algorithm = AlgorithmId.NATURAL_COLOR_CONTRAST,
            target = target,
            reasonAr = "ضبط تباين الألوان والتشبع الطبيعي لحظياً على الجهاز."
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
                cloudReason = "الكاميرا لا تدعم التقاط متتابع قوي — يمكن تحسين اللقطات الليلية سحابياً بموافقتك.",
                optOutReason = "تم اختيار المعالجة المحلية: سيُستخدم تحسين إضاءة فردي بدون دمج ثقيل."
            )
        }
        val target = if (gpuAvailable) ExecutionTarget.ON_DEVICE_GPU else ExecutionTarget.ON_DEVICE_CPU
        return AlgorithmDecision(
            algorithm = AlgorithmId.MULTI_FRAME_LOW_LIGHT,
            target = target,
            reasonAr = "جهازك يدعم دمج إطارات محلياً لرفع جودة الإضاءة الضعيفة وتقليل التشويش."
        )
    }

    private fun decideRawPipeline(
        report: DeviceCapabilityReport,
        gpuAvailable: Boolean
    ): AlgorithmDecision {
        if (!report.anyRearSupportsRaw) {
            return AlgorithmDecision(
                algorithm = AlgorithmId.RAW_COMPUTATIONAL_PIPELINE,
                target = ExecutionTarget.UNSUPPORTED,
                reasonAr = "النظام لا يتيح التصوير بصيغة RAW لتطبيقات الطرف الثالث — سيعتمد التطبيق على YUV/JPEG."
            )
        }
        val target = if (gpuAvailable) ExecutionTarget.ON_DEVICE_GPU else ExecutionTarget.ON_DEVICE_CPU
        return AlgorithmDecision(
            algorithm = AlgorithmId.RAW_COMPUTATIONAL_PIPELINE,
            target = target,
            reasonAr = "الحساس يتيح RAW عبر Camera2 — تدرج لوني وتفاصيل أعلى محلياً."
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
                algorithm = AlgorithmId.DEEP_AI_DENOISE,
                target = ExecutionTarget.ON_DEVICE_GPU,
                reasonAr = "قوة المعالج والذاكرة كافية لتشغيل نموذج تنقية AI خفيف محلياً بدون إنترنت."
            )
        }

        val cloudReason = when (tier) {
            DeviceTier.UPPER_MID ->
                "في وضع «أعلى جودة» يمكنك الاستعانة بالمعالجة السحابية لنموذج AI الأعمق."
            else ->
                "المعالجة العميقة بالذكاء الاصطناعي ثقيلة على العتاد — الأفضل تشغيلها سحابياً بموافقتك."
        }
        return cloudOrFallbackDecision(
            algorithm = AlgorithmId.DEEP_AI_DENOISE,
            report = report,
            preferences = preferences,
            cloudReason = cloudReason,
            optOutReason = "بما أن المعالجة السحابية مغلقة، سيستخدم التطبيق تنقية محلية متوازنة."
        )
    }

    private fun cloudOrFallbackDecision(
        algorithm: AlgorithmId,
        report: DeviceCapabilityReport,
        preferences: UserProcessingPreferences,
        cloudReason: String,
        optOutReason: String
    ): AlgorithmDecision {
        return when {
            !preferences.cloudProcessingEnabled ->
                AlgorithmDecision(algorithm, ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK, optOutReason)
            !report.network.isConnected ->
                AlgorithmDecision(
                    algorithm,
                    ExecutionTarget.WAITING_FOR_NETWORK,
                    "لا يوجد اتصال بالإنترنت حالياً — سيعمل التطبيق محلياً حتى يتوفر اتصال."
                )
            preferences.wifiOnlyForCloud && !report.network.isUnmeteredWifi ->
                AlgorithmDecision(
                    algorithm,
                    ExecutionTarget.WAITING_FOR_WIFI,
                    "مفعّل خيار «Wi-Fi فقط» لحماية باقتك — سيعمل محلياً مؤقتاً."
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
        appendLine("Device: ${p.brand} ${p.model} (${p.device}) | Android ${p.androidVersion} (SDK ${p.sdkInt})")
        appendLine("SoC: ${p.socManufacturer} ${p.socModel} | Cores: ${p.cpuCores} | RAM: ${p.totalRamMb} MB (avail ${p.availableRamMb} MB)")
        appendLine("Vulkan level: ${p.vulkanHardwareLevel} | Vulkan 1.1: ${p.hasVulkan11} | GLES Ext: ${p.hasOpenGlEsExtensionPack}")
        appendLine("ABIs: ${p.supportedAbis.joinToString()}")
        appendLine("Network: connected=${report.network.isConnected}, unmeteredWifi=${report.network.isUnmeteredWifi}")
        appendLine("Tier: ${plan.tier.name} | Score: ${plan.totalScore}/100 (cam=${plan.cameraScore}, compute=${plan.computeScore})")
        appendLine("Cloud Opt-In: ${preferences.cloudProcessingEnabled} (wifiOnly=${preferences.wifiOnlyForCloud}, quality=${preferences.qualityPreference.name})")
        report.probeError?.let { appendLine("Probe Error: $it") }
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
