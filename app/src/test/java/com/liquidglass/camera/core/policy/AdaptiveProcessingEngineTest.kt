package com.liquidglass.camera.core.policy

import com.liquidglass.camera.core.capability.CameraFacing
import com.liquidglass.camera.core.capability.CameraHardwareLevel
import com.liquidglass.camera.core.capability.CameraLensCapability
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.capability.NetworkStatus
import com.liquidglass.camera.core.capability.ProcessorCapability
import com.liquidglass.camera.ui.i18n.AppLanguage
import com.liquidglass.camera.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveProcessingEngineTest {

    private val engine = AdaptiveProcessingEngine()

    private fun redmiNote14ProPlusReport(
        ramMb: Long = 11_500L,
        marketName: String = "Redmi Note 14 Pro+ 5G",
        level: CameraHardwareLevel = CameraHardwareLevel.FULL,
        supportsRaw: Boolean = true,
        network: NetworkStatus = NetworkStatus(isConnected = true, isUnmeteredWifi = true)
    ) = DeviceCapabilityReport(
        processor = ProcessorCapability(
            manufacturer = "Xiaomi",
            brand = "Redmi",
            model = "24115RA8EG",
            marketName = marketName,
            device = "amethyst",
            androidVersion = "15",
            sdkInt = 35,
            socManufacturer = "QTI",
            socModel = "SM7635",
            supportedAbis = listOf("arm64-v8a"),
            cpuCores = 8,
            totalRamMb = ramMb,
            availableRamMb = ramMb / 2,
            isLowRamDevice = false,
            vulkanHardwareLevel = 1,
            hasVulkan11 = true,
            hasOpenGlEsExtensionPack = true
        ),
        cameras = listOf(
            CameraLensCapability(
                cameraId = "0",
                facing = CameraFacing.BACK,
                hardwareLevel = level,
                supportsRaw = supportsRaw,
                supportsManualSensor = true,
                supportsManualPostProcessing = true,
                supportsBurstCapture = true,
                supportsYuvReprocessing = level == CameraHardwareLevel.LEVEL_3,
                isLogicalMultiCamera = true,
                hasOis = true,
                hasFlash = true,
                maxJpegWidth = 4080,
                maxJpegHeight = 3072,
                focalLengthsMm = listOf(6.14f),
                apertures = listOf(1.65f)
            )
        ),
        network = network
    )

    private fun economyPhoneReport(
        network: NetworkStatus = NetworkStatus(isConnected = true, isUnmeteredWifi = true)
    ) = DeviceCapabilityReport(
        processor = ProcessorCapability(
            manufacturer = "Generic",
            brand = "Budget",
            model = "Lite1",
            marketName = "",
            device = "lite1",
            androidVersion = "12",
            sdkInt = 31,
            socManufacturer = "MTK",
            socModel = "MT6762",
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
            cpuCores = 4,
            totalRamMb = 2_800L,
            availableRamMb = 900L,
            isLowRamDevice = true,
            vulkanHardwareLevel = -1,
            hasVulkan11 = false,
            hasOpenGlEsExtensionPack = false
        ),
        cameras = listOf(
            CameraLensCapability(
                cameraId = "0",
                facing = CameraFacing.BACK,
                hardwareLevel = CameraHardwareLevel.LIMITED,
                supportsRaw = false,
                supportsManualSensor = false,
                supportsManualPostProcessing = false,
                supportsBurstCapture = false,
                supportsYuvReprocessing = false,
                isLogicalMultiCamera = false,
                hasOis = false,
                hasFlash = true,
                maxJpegWidth = 4000,
                maxJpegHeight = 3000,
                focalLengthsMm = listOf(3.8f),
                apertures = listOf(2.2f)
            )
        ),
        network = network
    )

    @Test
    fun `officialDisplayName prefers unmodified marketName and preserves raw model`() {
        val withMarket = redmiNote14ProPlusReport(marketName = "Redmi Note 14 Pro+ 5G")
        assertEquals("Redmi Note 14 Pro+ 5G", withMarket.processor.officialDisplayName)
        assertEquals("24115RA8EG", withMarket.processor.model)

        val withoutMarket = redmiNote14ProPlusReport(marketName = "")
        assertEquals("Redmi 24115RA8EG", withoutMarket.processor.officialDisplayName)
    }

    @Test
    fun `cloud processing is strictly off by default`() {
        val prefs = UserProcessingPreferences()
        assertFalse(prefs.cloudProcessingEnabled)
        assertTrue(prefs.wifiOnlyForCloud)

        val plan = engine.buildPlan(economyPhoneReport(), prefs)
        assertFalse(plan.cloudAllowedNow)
        assertEquals(CloudStatusKey.DISABLED_BY_USER, plan.cloudStatusKey)
        val deepAi = plan.decisions.first { it.algorithm == AlgorithmId.DEEP_AI_DENOISE }
        assertEquals(ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK, deepAi.target)
    }

    @Test
    fun `economy phone routes deep ai to cloud only when user opts in on wifi`() {
        val prefs = UserProcessingPreferences(
            cloudProcessingEnabled = true,
            wifiOnlyForCloud = true
        )
        val wifiPlan = engine.buildPlan(
            economyPhoneReport(NetworkStatus(isConnected = true, isUnmeteredWifi = true)),
            prefs
        )
        assertEquals(DeviceTier.ECONOMY, wifiPlan.tier)
        assertTrue(wifiPlan.cloudAllowedNow)
        assertEquals(
            ExecutionTarget.CLOUD_OPTIONAL,
            wifiPlan.decisions.first { it.algorithm == AlgorithmId.DEEP_AI_DENOISE }.target
        )

        val mobileDataPlan = engine.buildPlan(
            economyPhoneReport(NetworkStatus(isConnected = true, isUnmeteredWifi = false)),
            prefs
        )
        assertFalse(mobileDataPlan.cloudAllowedNow)
        assertEquals(
            ExecutionTarget.WAITING_FOR_WIFI,
            mobileDataPlan.decisions.first { it.algorithm == AlgorithmId.DEEP_AI_DENOISE }.target
        )
    }

    @Test
    fun `redmi note 14 pro plus profile runs core pipeline locally on GPU`() {
        val report = redmiNote14ProPlusReport(
            ramMb = 7_800L,
            level = CameraHardwareLevel.FULL,
            supportsRaw = true
        )
        val plan = engine.buildPlan(report, UserProcessingPreferences())
        assertEquals(DeviceTier.UPPER_MID, plan.tier)
        assertEquals(
            ExecutionTarget.ON_DEVICE_GPU,
            plan.decisions.first { it.algorithm == AlgorithmId.LUMA_CHROMA_DENOISE }.target
        )
        assertEquals(
            ExecutionTarget.ON_DEVICE_GPU,
            plan.decisions.first { it.algorithm == AlgorithmId.DEEP_AI_DENOISE }.target
        )
        assertEquals(
            ExecutionTarget.ON_DEVICE_GPU,
            plan.decisions.first { it.algorithm == AlgorithmId.RAW_COMPUTATIONAL_PIPELINE }.target
        )
    }

    @Test
    fun `upper mid max quality offers optional cloud when enabled`() {
        val report = redmiNote14ProPlusReport(
            ramMb = 7_800L,
            level = CameraHardwareLevel.FULL,
            supportsRaw = true
        )
        val prefs = UserProcessingPreferences(
            cloudProcessingEnabled = true,
            wifiOnlyForCloud = true,
            qualityPreference = QualityPreference.MAX_QUALITY
        )
        val plan = engine.buildPlan(report, prefs)
        assertEquals(
            ExecutionTarget.CLOUD_OPTIONAL,
            plan.decisions.first { it.algorithm == AlgorithmId.DEEP_AI_DENOISE }.target
        )
    }

    @Test
    fun `missing raw is reported as unsupported instead of failing`() {
        val report = redmiNote14ProPlusReport(supportsRaw = false)
        val plan = engine.buildPlan(report, UserProcessingPreferences())
        assertEquals(
            ExecutionTarget.UNSUPPORTED,
            plan.decisions.first { it.algorithm == AlgorithmId.RAW_COMPUTATIONAL_PIPELINE }.target
        )
    }

    @Test
    fun `both arabic fusha and english strings provide non-blank translations`() {
        val ar = stringsFor(AppLanguage.ARABIC)
        val en = stringsFor(AppLanguage.ENGLISH)
        assertTrue(ar.language.isRtl)
        assertFalse(en.language.isRtl)
        DecisionReasonKey.entries.forEach { key ->
            assertTrue(ar.decisionReason(key).isNotBlank())
            assertTrue(en.decisionReason(key).isNotBlank())
        }
        CloudStatusKey.entries.forEach { key ->
            assertTrue(ar.cloudStatusMessage(key).isNotBlank())
            assertTrue(en.cloudStatusMessage(key).isNotBlank())
        }
        com.liquidglass.camera.core.processing.EnhancementPreset.entries.forEach { preset ->
            assertTrue(ar.presetLabel(preset).isNotBlank())
            assertTrue(en.presetLabel(preset).isNotBlank())
        }
        com.liquidglass.camera.core.processing.SceneCategory.entries.forEach { category ->
            assertTrue(ar.sceneCategoryLabel(category).isNotBlank())
            assertTrue(en.sceneCategoryLabel(category).isNotBlank())
        }
    }
}
