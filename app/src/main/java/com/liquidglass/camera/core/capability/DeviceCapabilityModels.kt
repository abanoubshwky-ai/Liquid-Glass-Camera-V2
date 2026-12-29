package com.liquidglass.camera.core.capability

enum class CameraFacing {
    BACK,
    FRONT,
    EXTERNAL,
    UNKNOWN
}

enum class CameraHardwareLevel(val rank: Int) {
    UNKNOWN(0),
    LEGACY(1),
    LIMITED(2),
    FULL(3),
    LEVEL_3(4),
    EXTERNAL(2)
}

enum class DeviceTier {
    ECONOMY,
    MID_RANGE,
    UPPER_MID,
    FLAGSHIP
}

enum class CameraProbeError {
    MANAGER_UNAVAILABLE,
    ACCESS_FAILED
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
    val marketName: String = "",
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

    /**
     * Exact unmodified factory device name: prefers read-only manufacturer market name
     * (never user-editable device_name settings), falling back to raw Build values untouched.
     */
    val officialDisplayName: String
        get() = when {
            marketName.isNotBlank() -> marketName
            brand.isNotBlank() && model.isNotBlank() &&
                !model.startsWith(brand, ignoreCase = true) -> "$brand $model"
            model.isNotBlank() -> model
            else -> manufacturer
        }
}

data class NetworkStatus(
    val isConnected: Boolean,
    val isUnmeteredWifi: Boolean
)

data class DeviceCapabilityReport(
    val processor: ProcessorCapability,
    val cameras: List<CameraLensCapability>,
    val network: NetworkStatus,
    val probeError: CameraProbeError? = null,
    val probeErrorDetail: String? = null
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
