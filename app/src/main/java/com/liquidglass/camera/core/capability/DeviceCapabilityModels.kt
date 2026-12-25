package com.liquidglass.camera.core.capability

enum class CameraFacing {
    BACK,
    FRONT,
    EXTERNAL,
    UNKNOWN
}

enum class CameraHardwareLevel(val rank: Int, val labelAr: String) {
    UNKNOWN(0, "غير معروف"),
    LEGACY(1, "Legacy (أساسي جداً)"),
    LIMITED(2, "Limited (محدود)"),
    FULL(3, "Full (كامل)"),
    LEVEL_3(4, "Level 3 (احترافي)"),
    EXTERNAL(2, "External (خارجية)")
}

enum class DeviceTier(val labelAr: String, val summaryAr: String) {
    ECONOMY(
        labelAr = "فئة اقتصادية",
        summaryAr = "معالجة محلية خفيفة للحفاظ على السرعة، مع اقتراح السحابة اختيارياً للصور الصعبة."
    ),
    MID_RANGE(
        labelAr = "فئة متوسطة",
        summaryAr = "معالجة ذكية متوازنة محلياً، مع خيار سحابي لتحسين الإضاءة المنخفضة والتنقية العميقة."
    ),
    UPPER_MID(
        labelAr = "فئة متوسطة عليا (قوية)",
        summaryAr = "أغلب خوارزميات التنقية والوضوح وتوازن الألوان تعمل محلياً بكفاءة عالية جداً."
    ),
    FLAGSHIP(
        labelAr = "فئة رائدة",
        summaryAr = "كامل خط المعالجة المتقدم يعمل محلياً بأعلى جودة وسرعة بدون حاجة غالباً للإنترنت."
    )
}

data class CameraLensCapability(
    val cameraId: String,
    val facing: CameraFacing,
    val hardwareLevel: CameraHardwareLevel,
    val supportsRaw: Boolean,
    val supportsManualSensor: Boolean,
    val supportsManualPostProcessing: Boolean,
    val supportsBurstCapture: Boolean,
    val supportsYuvReprocessing: Boolean,
    val isLogicalMultiCamera: Boolean,
    val hasOis: Boolean,
    val hasFlash: Boolean,
    val maxJpegWidth: Int,
    val maxJpegHeight: Int,
    val focalLengthsMm: List<Float>,
    val apertures: List<Float>
) {
    val maxMegapixels: Double
        get() = (maxJpegWidth.toLong() * maxJpegHeight.toLong()) / 1_000_000.0
}

data class ProcessorCapability(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val androidVersion: String,
    val sdkInt: Int,
    val socManufacturer: String,
    val socModel: String,
    val supportedAbis: List<String>,
    val cpuCores: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val isLowRamDevice: Boolean,
    val vulkanHardwareLevel: Int,
    val hasVulkan11: Boolean,
    val hasOpenGlEsExtensionPack: Boolean
) {
    val totalRamGb: Double
        get() = totalRamMb / 1024.0
}

data class NetworkStatus(
    val isConnected: Boolean,
    val isUnmeteredWifi: Boolean
)

data class DeviceCapabilityReport(
    val processor: ProcessorCapability,
    val cameras: List<CameraLensCapability>,
    val network: NetworkStatus,
    val probeError: String? = null
) {
    val bestRearCamera: CameraLensCapability?
        get() = cameras
            .filter { it.facing == CameraFacing.BACK }
            .maxWithOrNull(
                compareBy<CameraLensCapability> { it.hardwareLevel.rank }
                    .thenBy { it.supportsRaw }
                    .thenBy { it.maxMegapixels }
            )

    val bestCameraHardwareLevel: CameraHardwareLevel
        get() = bestRearCamera?.hardwareLevel
            ?: cameras.maxByOrNull { it.hardwareLevel.rank }?.hardwareLevel
            ?: CameraHardwareLevel.UNKNOWN

    val anyRearSupportsRaw: Boolean
        get() = cameras.any { it.facing == CameraFacing.BACK && it.supportsRaw }

    val anyRearSupportsManual: Boolean
        get() = cameras.any { it.facing == CameraFacing.BACK && it.supportsManualSensor }

    val anyRearHasOis: Boolean
        get() = cameras.any { it.facing == CameraFacing.BACK && it.hasOis }
}
