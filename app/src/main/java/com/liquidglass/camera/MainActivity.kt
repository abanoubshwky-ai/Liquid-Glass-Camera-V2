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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.liquidglass.camera.ui.theme.LiquidGlassTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab {
    DEVICE_SCAN,
    CAMERA,
    GALLERY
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

                    // Calm, luxurious pacing so each card enters smoothly one by one
                    for (step in ScanStepId.entries) {
                        freshStates[step] = ScanStepState.SCANNING
                        scanStates = freshStates.toMap()
                        delay(820L)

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
                        delay(420L)
                    }

                    probeJob.join()
                    report = collected
                    delay(480L)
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
                    Box(modifier = Modifier.fillMaxSize().background(ComposeColor(0xFF070C14))) {
                        // Smooth directional slide + fade transition between the 3 tabs
                        val isRtl = language.isRtl
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                val forward = targetState.ordinal > initialState.ordinal
                                val dir = if (isRtl) (if (forward) -1 else 1) else (if (forward) 1 else -1)
                                (slideInHorizontally(
                                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                                ) { width -> dir * (width / 3) } +
                                    fadeIn(tween(durationMillis = 300, easing = FastOutSlowInEasing)))
                                    .togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                                        ) { width -> -dir * (width / 4) } +
                                            fadeOut(tween(durationMillis = 220))
                                    )
                            },
                            label = "tabSlideTransition",
                            modifier = Modifier.fillMaxSize()
                        ) { tab ->
                            when (tab) {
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
                                        activeTab = AppTab.GALLERY
                                    }
                                )

                                AppTab.GALLERY -> SmartPhotoLabScreen(
                                    language = language,
                                    onLanguageChange = { newLanguage ->
                                        scope.launch { preferencesStore.setLanguage(newLanguage) }
                                    },
                                    deviceTier = plan?.tier ?: DeviceTier.MID_RANGE,
                                    qualityPreference = preferences.qualityPreference,
                                    initialPhotoUri = lastCapturedUri
                                )
                            }
                        }

                        // Translucent refractive Liquid Glass bottom navigation pill with persistent smooth sliding bubble
                        val cameraLabel = if (language == AppLanguage.ARABIC) "الكاميرا" else "Camera"
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            FloatingGlassTabBar(
                                activeTab = activeTab,
                                scanLabel = strings.tabDeviceScan,
                                cameraLabel = cameraLabel,
                                galleryLabel = if (language == AppLanguage.ARABIC) "المعرض" else "Gallery",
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
    galleryLabel: String,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = AppTab.entries
    val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)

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
        color = ComposeColor.White.copy(alpha = 0.14f),
        border = BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                listOf(
                    ComposeColor.White.copy(alpha = 0.58f),
                    ComposeColor.White.copy(alpha = 0.18f),
                    ComposeColor(0xFF38BDF8).copy(alpha = 0.35f)
                )
            )
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ComposeColor.White.copy(alpha = 0.08f),
                            ComposeColor.Transparent,
                            ComposeColor.White.copy(alpha = 0.06f)
                        )
                    )
                )
                .padding(5.dp)
        ) {
            val slotWidth = maxWidth / 3
            // Balanced, smooth liquid bubble speed (neither snapping too fast nor dragging)
            val bubbleOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = 175f),
                label = "navGlassBubbleOffset"
            )

            // Persistent floating liquid glass bubble around ONLY the active tab
            Box(
                modifier = Modifier
                    .offset(x = bubbleOffset)
                    .width(slotWidth)
                    .height(40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ComposeColor.White.copy(alpha = 0.24f))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                ComposeColor.White.copy(alpha = 0.80f),
                                ComposeColor(0xFF7DD3FC).copy(alpha = 0.45f),
                                ComposeColor.White.copy(alpha = 0.22f)
                            )
                        ),
                        shape = RoundedCornerShape(50)
                    )
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                GlassTabPillButton(
                    label = scanLabel,
                    selected = activeTab == AppTab.DEVICE_SCAN,
                    onClick = { onSelect(AppTab.DEVICE_SCAN) },
                    modifier = Modifier.weight(1f)
                )
                GlassTabPillButton(
                    label = cameraLabel,
                    selected = activeTab == AppTab.CAMERA,
                    onClick = { onSelect(AppTab.CAMERA) },
                    modifier = Modifier.weight(1f)
                )
                GlassTabPillButton(
                    label = galleryLabel,
                    selected = activeTab == AppTab.GALLERY,
                    onClick = { onSelect(AppTab.GALLERY) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GlassTabPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "tabPressScale"
    )
    Box(
        modifier = modifier
            .height(40.dp)
            .scale(scale)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) ComposeColor.White else ComposeColor.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
