package com.liquidglass.camera.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.QualityPreference
import com.liquidglass.camera.core.processing.AdaptiveEnhancementPolicy
import com.liquidglass.camera.core.processing.BitmapImageBridge
import com.liquidglass.camera.core.processing.EnhancementParams
import com.liquidglass.camera.core.processing.EnhancementPreset
import com.liquidglass.camera.core.processing.ImageBuffer
import com.liquidglass.camera.core.processing.NaturalImageProcessor
import com.liquidglass.camera.core.processing.ProcessingMetrics
import com.liquidglass.camera.core.processing.SceneAnalysis
import com.liquidglass.camera.core.processing.SceneAnalyzer
import com.liquidglass.camera.ui.i18n.AppLanguage
import com.liquidglass.camera.ui.i18n.AppStrings
import com.liquidglass.camera.ui.i18n.stringsFor
import com.liquidglass.camera.ui.theme.GlassPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun ImageLabScreen(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    deviceTier: DeviceTier,
    qualityPreference: QualityPreference
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = remember(language) { stringsFor(language) }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val sceneAnalyzer = remember { SceneAnalyzer() }
    val processor = remember { NaturalImageProcessor(sceneAnalyzer) }

    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sourceBuffer by remember { mutableStateOf<ImageBuffer?>(null) }
    var sceneAnalysis by remember { mutableStateOf<SceneAnalysis?>(null) }
    var enhancedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var metrics by remember { mutableStateOf<ProcessingMetrics?>(null) }
    var selectedPreset by remember { mutableStateOf(EnhancementPreset.AUTO_ADAPTIVE) }
    var params by remember { mutableStateOf(EnhancementParams()) }
    var isProcessing by remember { mutableStateOf(false) }
    var isLoadingUri by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }

    fun runEnhancement(
        buffer: ImageBuffer,
        preset: EnhancementPreset,
        activeParams: EnhancementParams,
        scene: SceneAnalysis?
    ) {
        scope.launch {
            isProcessing = true
            errorMessage = null
            saveFeedback = null
            try {
                val resolvedParams = if (preset == EnhancementPreset.CUSTOM || scene == null) {
                    activeParams.clamped()
                } else {
                    AdaptiveEnhancementPolicy.selectParams(
                        preset = preset,
                        scene = scene,
                        tier = deviceTier,
                        qualityPreference = qualityPreference
                    )
                }
                val result = withContext(Dispatchers.Default) {
                    val res = processor.enhance(buffer, resolvedParams)
                    res to BitmapImageBridge.toBitmap(res.image)
                }
                params = resolvedParams
                metrics = result.first.metrics
                sceneAnalysis = result.first.metrics.sceneAnalysis
                enhancedBitmap = result.second
            } catch (t: Throwable) {
                val detail = t.localizedMessage ?: t.javaClass.simpleName
                errorMessage = "${strings.labProcessErrorPrefix}: $detail"
            } finally {
                isProcessing = false
            }
        }
    }

    fun handleSelectedUri(uri: android.net.Uri?) {
        if (uri == null) {
            if (originalBitmap == null) {
                errorMessage = strings.labNoImageSelected
            }
            return
        }
        scope.launch {
            isLoadingUri = true
            errorMessage = null
            saveFeedback = null
            try {
                val loadedResult = withContext(Dispatchers.Default) {
                    val bmpResult = BitmapImageBridge.loadScaledBitmapResult(
                        context = context,
                        uri = uri,
                        maxDimensionPx = 960
                    )
                    bmpResult.mapCatching { bmp ->
                        val buffer = BitmapImageBridge.toImageBuffer(bmp)
                        val scene = sceneAnalyzer.analyze(buffer)
                        Triple(bmp, buffer, scene)
                    }
                }
                loadedResult.fold(
                    onSuccess = { (bmp, buffer, scene) ->
                        originalBitmap = bmp
                        sourceBuffer = buffer
                        sceneAnalysis = scene
                        enhancedBitmap = bmp
                        selectedPreset = EnhancementPreset.AUTO_ADAPTIVE
                        splitFraction = 0.5f
                        isLoadingUri = false
                        runEnhancement(buffer, EnhancementPreset.AUTO_ADAPTIVE, params, scene)
                    },
                    onFailure = { err ->
                        val detail = err.localizedMessage ?: err.javaClass.simpleName
                        errorMessage = "${strings.labLoadErrorPrefix}: $detail"
                    }
                )
            } catch (t: Throwable) {
                val detail = t.localizedMessage ?: t.javaClass.simpleName
                errorMessage = "${strings.labLoadErrorPrefix}: $detail"
            } finally {
                isLoadingUri = false
            }
        }
    }

    val filePickerFallback = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        handleSelectedUri(uri)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        handleSelectedUri(uri)
    }

    fun launchPhotoPicker() {
        errorMessage = null
        val launched = runCatching {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        if (launched.isFailure) {
            runCatching { filePickerFallback.launch("image/*") }.onFailure { err ->
                errorMessage = "${strings.labLoadErrorPrefix}: ${err.localizedMessage ?: err.javaClass.simpleName}"
            }
        }
    }

    fun launchFilePicker() {
        errorMessage = null
        runCatching { filePickerFallback.launch("image/*") }.onFailure { err ->
            errorMessage = "${strings.labLoadErrorPrefix}: ${err.localizedMessage ?: err.javaClass.simpleName}"
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            GlassPalette.BackgroundTop,
                            GlassPalette.BackgroundMid,
                            GlassPalette.BackgroundBottom
                        )
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x28BAE6FD), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.15f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x22A7F3D0), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.82f),
                        radius = size.width * 0.55f
                    ),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.88f, size.height * 0.82f)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.labTitle,
                                color = GlassPalette.TextPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.labSubtitle,
                                color = GlassPalette.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onLanguageChange(language.toggled()) },
                            shape = RoundedCornerShape(50),
                            color = Color.White,
                            border = BorderStroke(1.dp, GlassPalette.GlassBorderStrong)
                        ) {
                            Text(
                                text = strings.switchLanguageButtonLabel,
                                color = GlassPalette.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                errorMessage?.let { msg ->
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = GlassPalette.AccentWarningSoft,
                            border = BorderStroke(1.dp, Color(0xFFFCD9A8))
                        ) {
                            Text(
                                text = msg,
                                color = GlassPalette.AccentWarning,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (originalBitmap == null) {
                    item {
                        LabGlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (isLoadingUri) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(34.dp),
                                        color = GlassPalette.AccentPrimary,
                                        trackColor = GlassPalette.AccentPrimarySoft,
                                        strokeWidth = 3.dp
                                    )
                                    Text(
                                        text = strings.labLoadingImage,
                                        color = GlassPalette.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                } else {
                                    Text(
                                        text = strings.labEmptyTitle,
                                        color = GlassPalette.TextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.labEmptyDescription,
                                        color = GlassPalette.TextSecondary,
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = { launchPhotoPicker() },
                                        modifier = Modifier.fillMaxWidth(0.85f),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GlassPalette.AccentPrimary,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text(
                                            text = strings.labPickPhoto,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { launchFilePicker() },
                                        modifier = Modifier.fillMaxWidth(0.85f),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, GlassPalette.GlassBorderStrong),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White,
                                            contentColor = GlassPalette.TextPrimary
                                        )
                                    ) {
                                        Text(text = strings.labPickFromFiles)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val orig = originalBitmap!!
                    val enh = enhancedBitmap

                    item {
                        BeforeAfterComparisonCard(
                            strings = strings,
                            original = orig,
                            enhanced = enh,
                            splitFraction = splitFraction,
                            isProcessing = isProcessing,
                            onSplitChange = { splitFraction = it }
                        )
                    }

                    item {
                        PresetSelectorRow(
                            strings = strings,
                            selected = selectedPreset,
                            onSelect = { preset ->
                                selectedPreset = preset
                                val buffer = sourceBuffer
                                if (buffer != null && preset != EnhancementPreset.CUSTOM) {
                                    runEnhancement(buffer, preset, params, sceneAnalysis)
                                }
                            }
                        )
                    }

                    metrics?.let { m ->
                        item {
                            MetricsSummaryCard(strings = strings, metrics = m)
                        }
                    }

                    item {
                        TuningSlidersCard(
                            strings = strings,
                            params = params,
                            isProcessing = isProcessing,
                            onParamsChange = { updated ->
                                selectedPreset = EnhancementPreset.CUSTOM
                                params = updated
                            },
                            onApply = {
                                val buffer = sourceBuffer
                                if (buffer != null) {
                                    runEnhancement(buffer, EnhancementPreset.CUSTOM, params, sceneAnalysis)
                                }
                            }
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val bmpToSave = enhancedBitmap ?: return@Button
                                        scope.launch {
                                            val savedUri = withContext(Dispatchers.IO) {
                                                BitmapImageBridge.saveEnhancedJpeg(context, bmpToSave)
                                            }
                                            saveFeedback = if (savedUri != null) {
                                                strings.labSavedSuccess
                                            } else {
                                                strings.labSavedError
                                            }
                                        }
                                    },
                                    enabled = enhancedBitmap != null && !isProcessing,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GlassPalette.AccentPrimary,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(
                                        text = strings.labSavePhoto,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                OutlinedButton(
                                    onClick = { launchPhotoPicker() },
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, GlassPalette.GlassBorderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = GlassPalette.TextPrimary
                                    )
                                ) {
                                    Text(text = strings.labAnotherPhoto)
                                }
                            }

                            saveFeedback?.let { msg ->
                                Text(
                                    text = msg,
                                    color = if (msg == strings.labSavedSuccess) {
                                        GlassPalette.AccentSuccess
                                    } else {
                                        GlassPalette.AccentWarning
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BeforeAfterComparisonCard(
    strings: AppStrings,
    original: Bitmap,
    enhanced: Bitmap?,
    splitFraction: Float,
    isProcessing: Boolean,
    onSplitChange: (Float) -> Unit
) {
    val ratio = (original.width.toFloat() / original.height.toFloat()).coerceIn(0.65f, 1.85f)

    LabGlassCard {
        Text(
            text = strings.labDragHint,
            color = GlassPalette.TextMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Force LTR geometry inside the comparison canvas so finger drag always tracks the divider line accurately
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFE2E8F0))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val next = (change.position.x / size.width.toFloat()).coerceIn(0.04f, 0.96f)
                            onSplitChange(next)
                        }
                    }
            ) {
                // Enhanced (After) underneath
                val displayAfter = enhanced ?: original
                Image(
                    bitmap = displayAfter.asImageBitmap(),
                    contentDescription = strings.labAfterLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Original (Before) clipped to the left side of the divider
                Image(
                    bitmap = original.asImageBitmap(),
                    contentDescription = strings.labBeforeLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            clipRect(right = size.width * splitFraction) {
                                this@drawWithContent.drawContent()
                            }
                        }
                )

                // Divider line
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val x = size.width * splitFraction
                    drawLine(
                        color = Color.White,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.5.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 12.dp.toPx(),
                        center = Offset(x, size.height / 2f)
                    )
                    drawCircle(
                        color = GlassPalette.AccentPrimary,
                        radius = 5.dp.toPx(),
                        center = Offset(x, size.height / 2f)
                    )
                }

                // Corner Labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ComparisonBadge(strings.labBeforeLabel)
                    ComparisonBadge(strings.labAfterLabel)
                }

                // Processing overlay pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = isProcessing,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xE6FFFFFF),
                        border = BorderStroke(1.dp, GlassPalette.GlassBorderStrong)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = GlassPalette.AccentPrimary,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = strings.labProcessing,
                                color = GlassPalette.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xB30F172A)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PresetSelectorRow(
    strings: AppStrings,
    selected: EnhancementPreset,
    onSelect: (EnhancementPreset) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EnhancementPreset.entries.forEach { preset ->
            val isSelected = selected == preset
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(preset) },
                shape = RoundedCornerShape(50),
                color = if (isSelected) GlassPalette.AccentPrimary else Color.White,
                border = BorderStroke(
                    1.dp,
                    if (isSelected) GlassPalette.AccentPrimary else GlassPalette.GlassBorder
                )
            ) {
                Text(
                    text = strings.presetLabel(preset),
                    color = if (isSelected) Color.White else GlassPalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun MetricsSummaryCard(
    strings: AppStrings,
    metrics: ProcessingMetrics
) {
    LabGlassCard {
        Text(
            text = strings.labMetricsTitle,
            color = GlassPalette.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricCell(
                label = strings.labSceneLabel,
                value = strings.sceneCategoryLabel(metrics.sceneAnalysis.category),
                valueColor = GlassPalette.AccentPrimary
            )
            MetricCell(
                label = strings.labNoiseReductionLabel,
                value = String.format(Locale.US, "%.0f%%", metrics.noiseReductionPercent),
                valueColor = GlassPalette.AccentSuccess
            )
            MetricCell(
                label = strings.labDurationLabel,
                value = "${metrics.durationMs} ms",
                valueColor = GlassPalette.TextPrimary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = GlassPalette.Divider)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.labBrightnessLabel,
                color = GlassPalette.TextMuted,
                fontSize = 11.sp
            )
            Text(
                text = String.format(
                    Locale.US,
                    "%.0f → %.0f",
                    metrics.averageInputLuma,
                    metrics.averageOutputLuma
                ),
                color = GlassPalette.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = GlassPalette.TextMuted, fontSize = 10.sp)
    }
}

@Composable
private fun TuningSlidersCard(
    strings: AppStrings,
    params: EnhancementParams,
    isProcessing: Boolean,
    onParamsChange: (EnhancementParams) -> Unit,
    onApply: () -> Unit
) {
    LabGlassCard {
        Text(
            text = strings.labTuningTitle,
            color = GlassPalette.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))

        ParameterSlider(
            label = strings.sliderChromaDenoise,
            value = params.chromaDenoiseStrength,
            valueRange = 0f..1f,
            onValueChange = { onParamsChange(params.copy(chromaDenoiseStrength = it)) }
        )
        ParameterSlider(
            label = strings.sliderLumaDenoise,
            value = params.lumaDenoiseStrength,
            valueRange = 0f..1f,
            onValueChange = { onParamsChange(params.copy(lumaDenoiseStrength = it)) }
        )
        ParameterSlider(
            label = strings.sliderClarity,
            value = params.clarityAmount,
            valueRange = 0f..0.8f,
            onValueChange = { onParamsChange(params.copy(clarityAmount = it)) }
        )
        ParameterSlider(
            label = strings.sliderShadowLift,
            value = params.shadowLift,
            valueRange = 0f..0.32f,
            onValueChange = { onParamsChange(params.copy(shadowLift = it)) }
        )
        ParameterSlider(
            label = strings.sliderVibrance,
            value = params.vibrance,
            valueRange = 0f..0.35f,
            onValueChange = { onParamsChange(params.copy(vibrance = it)) }
        )

        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = onApply,
            enabled = !isProcessing,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, GlassPalette.AccentPrimary.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = GlassPalette.AccentPrimarySoft,
                contentColor = GlassPalette.AccentPrimary
            )
        ) {
            Text(text = strings.labApplyChanges, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ParameterSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = GlassPalette.TextSecondary, fontSize = 12.sp)
            Text(
                text = "${((value / valueRange.endInclusive) * 100f).toInt()}%",
                color = GlassPalette.AccentPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = GlassPalette.AccentPrimary,
                activeTrackColor = GlassPalette.AccentPrimary,
                inactiveTrackColor = Color(0xFFE2ECF5)
            )
        )
    }
}

@Composable
private fun LabGlassCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0x140F172A),
                spotColor = Color(0x140F172A)
            ),
        shape = RoundedCornerShape(22.dp),
        color = GlassPalette.GlassCard,
        border = BorderStroke(1.dp, GlassPalette.GlassBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}
