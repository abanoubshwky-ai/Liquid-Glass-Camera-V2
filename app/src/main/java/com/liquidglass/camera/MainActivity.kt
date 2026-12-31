package com.liquidglass.camera

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import com.liquidglass.camera.ui.OnboardingScreen
import com.liquidglass.camera.ui.ScanStepId
import com.liquidglass.camera.ui.ScanStepState
import com.liquidglass.camera.ui.SmartPhotoLabScreen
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
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val uiPrefs = getSharedPreferences("lgc_ui_prefs", Context.MODE_PRIVATE)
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

                var showOnboarding by remember {
                    mutableStateOf(!uiPrefs.getBoolean("onboarding_done", false))
                }
                var activeTab by rememberSaveable { mutableStateOf(AppTab.CAMERA) }
                var lastCapturedUri by remember { mutableStateOf<Uri?>(null) }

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
                        delay(420L)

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
                        delay(150L)
                    }

                    probeJob.join()
                    report = collected
                    delay(180L)
                    isScanComplete = true
                }

                val plan = remember(report, preferences) {
                    report?.let { engine.buildPlan(report = it, preferences = preferences) }
                }

                if (showOnboarding) {
                    OnboardingScreen(
                        language = language,
                        onFinish = {
                            uiPrefs.edit().putBoolean("onboarding_done", true).apply()
                            showOnboarding = false
                        }
                    )
                } else {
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
                                cloudProcessingEnabled = preferences.cloudProcessingEnabled,
                                onToggleCloudProcessing = { enabled ->
                                    scope.launch { preferencesStore.setCloudProcessingEnabled(enabled) }
                                },
                                lastCapturedUri = lastCapturedUri,
                                onPhotoCaptured = { uri ->
                                    lastCapturedUri = uri
                                },
                                onOpenImageLab = { uri ->
                                    if (uri != null) lastCapturedUri = uri
                                    activeTab = AppTab.IMAGE_LAB
                                }
                            )

                            AppTab.IMAGE_LAB -> SmartPhotoLabScreen(
                                language = language,
                                onLanguageChange = { newLanguage ->
                                    scope.launch { preferencesStore.setLanguage(newLanguage) }
                                },
                                deviceTier = plan?.tier ?: DeviceTier.MID_RANGE,
                                qualityPreference = preferences.qualityPreference,
                                initialPhotoUri = lastCapturedUri
                            )
                        }

                        val darkSurface = true
                        val cameraLabel = if (language == AppLanguage.ARABIC) "الكاميرا" else "Camera"
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            FloatingGlassTabBar(
                                activeTab = activeTab,
                                scanLabel = strings.tabDeviceScan,
                                cameraLabel = cameraLabel,
                                labLabel = strings.tabImageLab,
                                darkSurface = darkSurface,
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
}

@Composable
private fun FloatingGlassTabBar(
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
                elevation = 10.dp,
                shape = RoundedCornerShape(50),
                ambientColor = ComposeColor(0x28000000),
                spotColor = ComposeColor(0x28000000)
            ),
        shape = RoundedCornerShape(50),
        color = if (darkSurface) ComposeColor.White.copy(alpha = 0.14f) else ComposeColor(0xDDF8FAFC),
        border = BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                listOf(
                    ComposeColor.White.copy(alpha = if (darkSurface) 0.58f else 0.90f),
                    ComposeColor.White.copy(alpha = if (darkSurface) 0.18f else 0.45f),
                    ComposeColor(0xFF38BDF8).copy(alpha = 0.35f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ComposeColor.White.copy(alpha = if (darkSurface) 0.08f else 0.25f),
                            ComposeColor.Transparent,
                            ComposeColor.White.copy(alpha = if (darkSurface) 0.06f else 0.15f)
                        )
                    )
                )
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlassTabPillButton(
                label = scanLabel,
                selected = activeTab == AppTab.DEVICE_SCAN,
                darkSurface = darkSurface,
                onClick = { onSelect(AppTab.DEVICE_SCAN) },
                modifier = Modifier.weight(1f)
            )
            GlassTabPillButton(
                label = cameraLabel,
                selected = activeTab == AppTab.CAMERA,
                darkSurface = darkSurface,
                onClick = { onSelect(AppTab.CAMERA) },
                modifier = Modifier.weight(1f)
            )
            GlassTabPillButton(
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
private fun GlassTabPillButton(
    label: String,
    selected: Boolean,
    darkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "tabPressScale"
    )
    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(50),
        color = when {
            selected && darkSurface -> ComposeColor.White.copy(alpha = 0.26f)
            selected -> GlassPalette.AccentPrimary
            pressed && darkSurface -> ComposeColor.White.copy(alpha = 0.14f)
            pressed -> ComposeColor.Black.copy(alpha = 0.06f)
            else -> ComposeColor.Transparent
        },
        border = if (selected || pressed) {
            BorderStroke(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        ComposeColor.White.copy(alpha = 0.72f),
                        ComposeColor.White.copy(alpha = 0.20f)
                    )
                )
            )
        } else null
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = when {
                    selected -> ComposeColor.White
                    darkSurface -> ComposeColor.White.copy(alpha = 0.80f)
                    else -> GlassPalette.TextSecondary
                },
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
