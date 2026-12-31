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
import java.io.File

/**
 * Inspects actual runtime hardware capabilities (every Camera2 lens individually,
 * exact factory model identifiers, multi-source SoC/RAM detection, Vulkan GPU support,
 * and network type) without hardcoding assumptions or reading user-editable device nicknames.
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

        val (socManufacturer, socModel) = resolveSocInfo()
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
     * Resolves real SoC manufacturer and commercial model name across all Android vendors:
     * 1) Android 12+ Build.SOC_MANUFACTURER / Build.SOC_MODEL
     * 2) Read-only system properties (ro.soc.*, ro.hardware.chipname, ro.board.platform, etc.)
     * 3) /proc/cpuinfo (Hardware / model name / Processor)
     * 4) Build.HARDWARE / Build.BOARD fallback
     * Maps known silicon part numbers to commercial names when available, otherwise keeps the
     * unmodified hardware identifier.
     */
    private fun resolveSocInfo(): Pair<String, String> {
        val rawApiManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            cleanValue(Build.SOC_MANUFACTURER)
        } else {
            ""
        }
        val rawApiModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            cleanValue(Build.SOC_MODEL)
        } else {
            ""
        }

        val propManufacturer = firstValidProperty(SOC_MANUFACTURER_PROPERTIES)
        val propModel = firstValidProperty(SOC_MODEL_PROPERTIES)
        val cpuInfoHardware = readCpuInfoHardware()
        val buildHardware = cleanValue(Build.HARDWARE)
        val buildBoard = cleanValue(Build.BOARD)

        val candidateModel = listOf(
            rawApiModel,
            propModel,
            cpuInfoHardware,
            buildHardware,
            buildBoard
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        val inferredManufacturer = rawApiManufacturer
            .ifBlank { propManufacturer }
            .ifBlank { inferSocManufacturer(candidateModel) }

        val displayModel = formatSocDisplayName(candidateModel, inferredManufacturer)
        val displayManufacturer = normalizeManufacturerName(inferredManufacturer)

        return displayManufacturer to displayModel
    }

    private fun firstValidProperty(keys: List<String>): String {
        for (key in keys) {
            val cleaned = cleanValue(readSystemProperty(key))
            if (cleaned.isNotBlank()) return cleaned
        }
        return ""
    }

    private fun cleanValue(raw: String?): String {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        return if (lower in INVALID_PLACEHOLDER_VALUES) "" else trimmed
    }

    private fun readCpuInfoHardware(): String = runCatching {
        val file = File("/proc/cpuinfo")
        if (!file.exists() || !file.canRead()) return@runCatching ""
        var fallback = ""
        file.useLines { lines ->
            for (line in lines) {
                val sep = line.indexOf(':')
                if (sep <= 0) continue
                val key = line.substring(0, sep).trim().lowercase()
                val value = cleanValue(line.substring(sep + 1))
                if (value.isBlank()) continue
                when (key) {
                    "hardware" -> return@useLines run { fallback = value }
                    "model name" -> if (fallback.isBlank()) fallback = value
                    "processor" -> if (fallback.isBlank() && !value.all { it.isDigit() }) {
                        fallback = value
                    }
                }
            }
        }
        fallback
    }.getOrDefault("")

    private fun inferSocManufacturer(modelCode: String): String {
        val upper = modelCode.uppercase()
        return when {
            upper.startsWith("SM") || upper.startsWith("SDM") ||
                upper.startsWith("MSM") || upper.startsWith("APQ") ||
                upper.startsWith("QCM") || upper.contains("SNAPDRAGON") ||
                upper.contains("QUALCOMM") || upper.contains("QTI") -> "Qualcomm"
            upper.startsWith("MT") || upper.contains("DIMENSITY") ||
                upper.contains("HELIO") || upper.contains("MEDIATEK") -> "MediaTek"
            upper.startsWith("S5E") || upper.contains("EXYNOS") ||
                upper.startsWith("UNIVERSAL") -> "Samsung"
            upper.contains("TENSOR") || upper.startsWith("GS101") ||
                upper.startsWith("GS201") || upper.startsWith("ZUMA") ||
                upper.startsWith("TOKAY") -> "Google"
            upper.contains("KIRIN") || upper.startsWith("HI3") ||
                upper.startsWith("HI6") -> "HiSilicon"
            upper.startsWith("UMS") || upper.startsWith("SC9") ||
                upper.startsWith("SP9") || upper.contains("UNISOC") ||
                upper.contains("TIGER") -> "UNISOC"
            else -> ""
        }
    }

    private fun normalizeManufacturerName(raw: String): String {
        val cleaned = cleanValue(raw)
        if (cleaned.isBlank()) return ""
        return when (cleaned.lowercase()) {
            "qti", "qualcomm", "qualcomm technologies, inc." -> "Qualcomm"
            "mtk", "mediatek" -> "MediaTek"
            "samsung", "s.lsi", "exynos" -> "Samsung"
            "google" -> "Google"
            "hisilicon", "huawei" -> "HiSilicon"
            "unisoc", "sprd", "spreadtrum" -> "UNISOC"
            else -> cleaned
        }
    }

    private fun formatSocDisplayName(rawModel: String, manufacturer: String): String {
        val cleaned = cleanValue(rawModel)
        if (cleaned.isBlank()) return ""

        val normalizedKey = cleaned.uppercase()
            .replace("QUALCOMM TECHNOLOGIES, INC ", "")
            .replace("QUALCOMM ", "")
            .replace("MEDIATEK ", "")
            .replace("SAMSUNG ", "")
            .trim()

        val mapped = SOC_MARKETING_NAMES[normalizedKey]
            ?: SOC_MARKETING_NAMES.entries.firstOrNull { (code, _) ->
                normalizedKey.startsWith(code)
            }?.value

        if (mapped != null) return mapped

        // Keep exact hardware identifier if not in the lookup table
        val normVendor = normalizeManufacturerName(manufacturer)
        return if (normVendor.isNotBlank() && !cleaned.contains(normVendor, ignoreCase = true)) {
            "$normVendor $cleaned"
        } else {
            cleaned
        }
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

        private val INVALID_PLACEHOLDER_VALUES = setOf(
            "unknown",
            "n/a",
            "none",
            "null",
            "android",
            "generic"
        )

        private val MARKET_NAME_PROPERTIES = listOf(
            "ro.product.marketname",
            "ro.product.odm.marketname",
            "ro.product.vendor.marketname",
            "ro.product.product.marketname",
            "ro.config.marketing_name",
            "ro.vendor.oplus.market.name",
            "ro.vivo.market.name"
        )

        private val SOC_MANUFACTURER_PROPERTIES = listOf(
            "ro.soc.manufacturer",
            "ro.hardware.chipname"
        )

        private val SOC_MODEL_PROPERTIES = listOf(
            "ro.soc.model",
            "ro.hardware.chipname",
            "ro.mediatek.platform",
            "ro.board.platform",
            "ro.chipname",
            "ro.product.board"
        )

        /**
         * Common Android SoC silicon codes mapped to commercial names.
         * Any code not listed here is still returned verbatim (unmodified).
         */
        private val SOC_MARKETING_NAMES = mapOf(
            // Qualcomm Snapdragon 8 series
            "SM8750" to "Snapdragon 8 Elite",
            "SM8650" to "Snapdragon 8 Gen 3",
            "SM8635" to "Snapdragon 8s Gen 3",
            "SM8550" to "Snapdragon 8 Gen 2",
            "SM8475" to "Snapdragon 8+ Gen 1",
            "SM8450" to "Snapdragon 8 Gen 1",
            "SM8350" to "Snapdragon 888",
            // Qualcomm Snapdragon 7 series
            "SM7675" to "Snapdragon 7+ Gen 3",
            "SM7635" to "Snapdragon 7s Gen 3",
            "SM7550" to "Snapdragon 7 Gen 3",
            "SM7475" to "Snapdragon 7+ Gen 2",
            "SM7435" to "Snapdragon 7s Gen 2",
            "SM7325" to "Snapdragon 778G",
            // Qualcomm Snapdragon 6 / 4 series
            "SM6450" to "Snapdragon 6 Gen 1",
            "SM6375" to "Snapdragon 695 5G",
            "SM4450" to "Snapdragon 4 Gen 2",
            // MediaTek Dimensity / Helio
            "MT6991" to "Dimensity 9400",
            "MT6989" to "Dimensity 9300",
            "MT6985" to "Dimensity 9200",
            "MT6983" to "Dimensity 9000",
            "MT6897" to "Dimensity 8300",
            "MT6895" to "Dimensity 8100",
            "MT6878" to "Dimensity 7300",
            "MT6877" to "Dimensity 7050 / 1080",
            "MT6835" to "Dimensity 6100+",
            "MT6789" to "Helio G99",
            // Samsung Exynos
            "S5E9945" to "Exynos 2400",
            "S5E9925" to "Exynos 2200",
            "S5E8845" to "Exynos 1480",
            "S5E8835" to "Exynos 1380",
            "S5E8825" to "Exynos 1280",
            // Google Tensor
            "GS101" to "Google Tensor",
            "GS201" to "Google Tensor G2",
            "ZUMA" to "Google Tensor G3",
            "ZUMAPRO" to "Google Tensor G4",
            // UNISOC
            "UMS9620" to "UNISOC T760",
            "UMS9230" to "UNISOC T606 / T616"
        )
    }
}
