package com.liquidglass.camera

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.camera.core.capability.DeviceCapabilityProfiler
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.AdaptiveProcessingEngine
import com.liquidglass.camera.core.policy.UserProcessingPreferences
import com.liquidglass.camera.core.preferences.ProcessingPreferencesStore
import com.liquidglass.camera.ui.CameraScreen
import com.liquidglass.camera.ui.CapabilityDashboardScreen
import com.liquidglass.camera.ui.ImageLabScreen
import com.liquidglass.camera.ui.ScanStepId
import com.liquidglass.camera.ui.ScanStepState
import com.liquidglass.camera.ui.i18n.AppLanguage
import com.liquidglass.camera.ui.i18n.stringsFor
import com.liquidglass.camera.ui.theme.GlassPalette
import com.liquidglass.camera.ui.theme.LiquidGlassTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab {
    DEVICE_SCAN,
    CAMERA,
    IMAGE_LAB
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val profiler = DeviceCapabilityProfiler(applicationContext)
        val engine = AdaptiveProcessingEngine()
        val preferencesStore = ProcessingPreferencesStore(applicationContext)

        setContent {
            LiquidGlassTheme {
                val scope = rememberCoroutineScope()
                val preferences by preferencesStore.preferencesFlow.collectAsState(
                    initial = UserProcessingPreferences()
                )
                val language by preferencesStore.languageFlow.collectAsState(
                    initial = AppLanguage.ARABIC
                )
                val strings = remember(language) { stringsFor(language) }

                var activeTab by rememberSaveable { mutableStateOf(AppTab.DEVICE_SCAN) }
                var scanRunId by remember { mutableIntStateOf(0) }
                var report by remember { mutableStateOf<DeviceCapabilityReport?>(null) }
                var scanStates by remember {
                    mutableStateOf(ScanStepId.entries.associateWith { ScanStepState.PENDING })
                }
                var isScanComplete by remember { mutableStateOf(false) }

                LaunchedEffect(scanRunId) {
                    isScanComplete = false
                    report = null
                    val freshStates = ScanStepId.entries.associateWith { ScanStepState.PENDING }.toMutableMap()
                    scanStates = freshStates.toMap()

                    var collected: DeviceCapabilityReport? = null
                    val probeJob = launch {
                        collected = withContext(Dispatchers.Default) {
                            profiler.collectReport()
                        }
                    }

                    for (step in ScanStepId.entries) {
                        freshStates[step] = ScanStepState.SCANNING
                        scanStates = freshStates.toMap()
                        delay(480L)

                        if (step == ScanStepId.CAMERAS) {
                            probeJob.join()
                        }

                        val currentReport = collected
                        val stepState = when {
                            step == ScanStepId.CAMERAS &&
                                (currentReport?.probeError != null || currentReport?.cameras.isNullOrEmpty()) ->
                                ScanStepState.WARNING
                            else -> ScanStepState.DONE
                        }
                        freshStates[step] = stepState
                        scanStates = freshStates.toMap()
                        delay(180L)
                    }

                    probeJob.join()
                    report = collected
                    delay(220L)
                    isScanComplete = true
                }

                val plan = remember(report, preferences) {
                    report?.let { engine.buildPlan(report = it, preferences = preferences) }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (activeTab) {
                        AppTab.DEVICE_SCAN -> CapabilityDashboardScreen(
                            language = language,
                            onLanguageChange = { newLanguage ->
                                scope.launch { preferencesStore.setLanguage(newLanguage) }
                            },
                            scanStates = scanStates,
                            isScanComplete = isScanComplete,
                            report = report,
                            plan = plan,
                            preferences = preferences,
                            onCloudToggle = { enabled ->
                                scope.launch { preferencesStore.setCloudProcessingEnabled(enabled) }
                            },
                            onWifiOnlyToggle = { wifiOnly ->
                                scope.launch { preferencesStore.setWifiOnlyForCloud(wifiOnly) }
                            },
                            onQualityChange = { quality ->
                                scope.launch { preferencesStore.setQualityPreference(quality) }
                            },
                            onRescan = {
                                scanRunId += 1
                            },
                            onCopyReport = {
                                val currentReport = report
                                val currentPlan = plan
                                if (currentReport != null && currentPlan != null) {
                                    val text = engine.formatShareableReport(currentReport, currentPlan, preferences)
                                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Liquid Glass Report", text))
                                }
                            }
                        )

                        AppTab.CAMERA -> CameraScreen(
                            language = language,
                            report = report,
                            deviceTier = plan?.tier ?: DeviceTier.MID_RANGE,
                            onOpenImageLab = { activeTab = AppTab.IMAGE_LAB }
                        )

                        AppTab.IMAGE_LAB -> ImageLabScreen(
                            language = language,
                            onLanguageChange = { newLanguage ->
                                scope.launch { preferencesStore.setLanguage(newLanguage) }
                            },
                            deviceTier = plan?.tier ?: DeviceTier.MID_RANGE,
                            qualityPreference = preferences.qualityPreference
                        )
                    }

                    // Floating Liquid Glass bottom navigation pill
                    val isCameraTab = activeTab == AppTab.CAMERA
                    val cameraLabel = if (language == AppLanguage.ARABIC) "الكاميرا" else "Camera"
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        FloatingTabBar(
                            activeTab = activeTab,
                            scanLabel = strings.tabDeviceScan,
                            cameraLabel = cameraLabel,
                            labLabel = strings.tabImageLab,
                            darkSurface = isCameraTab,
                            onSelect = { activeTab = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingTabBar(
    activeTab: AppTab,
    scanLabel: String,
    cameraLabel: String,
    labLabel: String,
    darkSurface: Boolean,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(50),
                ambientColor = ComposeColor(0x1E0F172A),
                spotColor = ComposeColor(0x1E0F172A)
            ),
        shape = RoundedCornerShape(50),
        color = if (darkSurface) ComposeColor(0xD9121822) else ComposeColor(0xF0FFFFFF),
        border = BorderStroke(
            1.dp,
            if (darkSurface) ComposeColor.White.copy(alpha = 0.16f) else GlassPalette.GlassBorderStrong
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TabPillButton(
                label = scanLabel,
                selected = activeTab == AppTab.DEVICE_SCAN,
                darkSurface = darkSurface,
                onClick = { onSelect(AppTab.DEVICE_SCAN) },
                modifier = Modifier.weight(1f)
            )
            TabPillButton(
                label = cameraLabel,
                selected = activeTab == AppTab.CAMERA,
                darkSurface = darkSurface,
                onClick = { onSelect(AppTab.CAMERA) },
                modifier = Modifier.weight(1f)
            )
            TabPillButton(
                label = labLabel,
                selected = activeTab == AppTab.IMAGE_LAB,
                darkSurface = darkSurface,
                onClick = { onSelect(AppTab.IMAGE_LAB) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TabPillButton(
    label: String,
    selected: Boolean,
    darkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) GlassPalette.AccentPrimary else ComposeColor.Transparent
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = when {
                    selected -> ComposeColor.White
                    darkSurface -> ComposeColor.White.copy(alpha = 0.72f)
                    else -> GlassPalette.TextSecondary
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
