package com.liquidglass.camera.core.capability

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

/**
 * Inspects actual runtime hardware capabilities (every Camera2 lens individually,
 * exact factory model identifiers, SoC/RAM, Vulkan GPU support, and network type)
 * without hardcoding assumptions or reading user-editable device nicknames.
 * Reading CameraCharacteristics does not require CAMERA permission.
 */
class DeviceCapabilityProfiler(private val context: Context) {

    fun collectReport(): DeviceCapabilityReport {
        val processor = inspectProcessor()
        val network = inspectNetwork()
        val (cameras, error, errorDetail) = inspectCameras()
        return DeviceCapabilityReport(
            processor = processor,
            cameras = cameras,
            network = network,
            probeError = error,
            probeErrorDetail = errorDetail
        )
    }

    private fun inspectProcessor(): ProcessorCapability {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val packageManager = context.packageManager
        val vulkanLevel = when {
            packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL, 1) -> 1
            packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL, 0) -> 0
            else -> -1
        }
        val hasVulkan11 = packageManager.hasSystemFeature(
            PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,
            VULKAN_VERSION_1_1
        )
        val hasGlesPack = packageManager.hasSystemFeature(
            PackageManager.FEATURE_OPENGLES_EXTENSION_PACK
        )

        val socManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.orEmpty()
        } else {
            ""
        }
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }

        val factoryMarketName = readFactoryMarketName()

        return ProcessorCapability(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            model = Build.MODEL.orEmpty(),
            marketName = factoryMarketName,
            device = Build.DEVICE.orEmpty(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            socManufacturer = socManufacturer,
            socModel = socModel,
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalRamMb = memoryInfo.totalMem / BYTES_PER_MB,
            availableRamMb = memoryInfo.availMem / BYTES_PER_MB,
            isLowRamDevice = activityManager.isLowRamDevice,
            vulkanHardwareLevel = vulkanLevel,
            hasVulkan11 = hasVulkan11,
            hasOpenGlEsExtensionPack = hasGlesPack
        )
    }

    /**
     * Reads official read-only factory marketing name properties (e.g., Xiaomi HyperOS
     * ro.product.marketname = "Redmi Note 14 Pro+ 5G"). Never reads user-editable device_name.
     */
    private fun readFactoryMarketName(): String {
        for (key in MARKET_NAME_PROPERTIES) {
            val value = readSystemProperty(key)
            if (value.isNotBlank() && !value.equals("unknown", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun readSystemProperty(key: String): String {
        val viaReflection = runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            val get = cls.getMethod("get", String::class.java, String::class.java)
            (get.invoke(null, key, "") as? String).orEmpty().trim()
        }.getOrDefault("")
        if (viaReflection.isNotBlank()) return viaReflection

        return runCatching {
            val process = ProcessBuilder("/system/bin/getprop", key)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            process.waitFor()
            process.destroy()
            output
        }.getOrDefault("")
    }

    private data class CameraInspectionResult(
        val cameras: List<CameraLensCapability>,
        val error: CameraProbeError?,
        val detail: String?
    )

    private fun inspectCameras(): CameraInspectionResult {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return CameraInspectionResult(
                cameras = emptyList(),
                error = CameraProbeError.MANAGER_UNAVAILABLE,
                detail = null
            )

        return try {
            val cameraIds = cameraManager.cameraIdList
            val lenses = cameraIds.mapNotNull { id ->
                runCatching { readSingleCamera(cameraManager, id) }.getOrNull()
            }
            CameraInspectionResult(lenses, null, null)
        } catch (ex: Exception) {
            CameraInspectionResult(
                cameras = emptyList(),
                error = CameraProbeError.ACCESS_FAILED,
                detail = ex.message
            )
        }
    }

    private fun readSingleCamera(cameraManager: CameraManager, cameraId: String): CameraLensCapability {
        val characteristics = cameraManager.getCameraCharacteristics(cameraId)

        val facing = when (characteristics.get(CameraCharacteristics.LENS_FACING)) {
            CameraCharacteristics.LENS_FACING_BACK -> CameraFacing.BACK
            CameraCharacteristics.LENS_FACING_FRONT -> CameraFacing.FRONT
            CameraCharacteristics.LENS_FACING_EXTERNAL -> CameraFacing.EXTERNAL
            else -> CameraFacing.UNKNOWN
        }

        val hardwareLevel = when (characteristics.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> CameraHardwareLevel.LEGACY
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> CameraHardwareLevel.LIMITED
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> CameraHardwareLevel.FULL
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> CameraHardwareLevel.LEVEL_3
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    characteristics.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL) ==
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL
                ) {
                    CameraHardwareLevel.EXTERNAL
                } else {
                    CameraHardwareLevel.UNKNOWN
                }
            }
        }

        val capabilities = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?: IntArray(0)

        val supportsRaw = capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)
        val supportsManualSensor =
            capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
        val supportsManualPost =
            capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING)
        val supportsBurst =
            capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BURST_CAPTURE)
        val supportsYuvReprocessing =
            capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_YUV_REPROCESSING)
        val isLogicalMulti = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA)
        } else {
            false
        }

        val oisModes = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
            ?: IntArray(0)
        val hasOis = oisModes.contains(CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON)

        val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

        val streamConfig = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val jpegSizes = streamConfig?.getOutputSizes(ImageFormat.JPEG).orEmpty()
        val largestJpeg = jpegSizes.maxByOrNull { it.width.toLong() * it.height.toLong() }

        val focalLengths = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.toList().orEmpty()
        val apertures = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            ?.toList().orEmpty()

        return CameraLensCapability(
            cameraId = cameraId,
            facing = facing,
            hardwareLevel = hardwareLevel,
            supportsRaw = supportsRaw,
            supportsManualSensor = supportsManualSensor,
            supportsManualPostProcessing = supportsManualPost,
            supportsBurstCapture = supportsBurst,
            supportsYuvReprocessing = supportsYuvReprocessing,
            isLogicalMultiCamera = isLogicalMulti,
            hasOis = hasOis,
            hasFlash = hasFlash,
            maxJpegWidth = largestJpeg?.width ?: 0,
            maxJpegHeight = largestJpeg?.height ?: 0,
            focalLengthsMm = focalLengths,
            apertures = apertures
        )
    }

    private fun inspectNetwork(): NetworkStatus {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return NetworkStatus(isConnected = false, isUnmeteredWifi = false)

        val activeNetwork = connectivityManager.activeNetwork
            ?: return NetworkStatus(isConnected = false, isUnmeteredWifi = false)
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return NetworkStatus(isConnected = false, isUnmeteredWifi = false)

        val isConnected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isUnmeteredWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

        return NetworkStatus(isConnected = isConnected, isUnmeteredWifi = isUnmeteredWifi)
    }

    companion object {
        private const val BYTES_PER_MB = 1024L * 1024L
        private const val VULKAN_VERSION_1_1 = 0x00401000

        private val MARKET_NAME_PROPERTIES = listOf(
            "ro.product.marketname",
            "ro.product.odm.marketname",
            "ro.product.vendor.marketname",
            "ro.product.product.marketname",
            "ro.config.marketing_name",
            "ro.vendor.oplus.market.name",
            "ro.vivo.market.name"
        )
    }
}
