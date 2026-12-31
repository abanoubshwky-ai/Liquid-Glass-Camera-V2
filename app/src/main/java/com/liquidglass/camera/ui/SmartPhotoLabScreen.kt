package com.liquidglass.camera.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.QualityPreference
import com.liquidglass.camera.ui.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PhotoAdjustments(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val sharpness: Float = 0f,
    val noiseReduction: Float = 0f
)

private data class PhotoQualityReport(
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val noiseScore: Float,
    val sharpnessScore: Float,
    val isGreatAsIs: Boolean,
    val summaryAr: String,
    val summaryEn: String,
    val issuesAr: List<String>,
    val issuesEn: List<String>,
    val recommended: PhotoAdjustments
)

@Composable
fun SmartPhotoLabScreen(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    deviceTier: DeviceTier,
    qualityPreference: QualityPreference,
    initialPhotoUri: Uri?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isArabic = language == AppLanguage.ARABIC
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var selectedUri by remember(initialPhotoUri) { mutableStateOf(initialPhotoUri) }
    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qualityReport by remember { mutableStateOf<PhotoQualityReport?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showOriginal by remember { mutableStateOf(false) }
    var showLabMode by remember { mutableStateOf(false) }
    var galleryUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    LaunchedEffect(initialPhotoUri) {
        val found = withContext(Dispatchers.IO) {
            val list = mutableListOf<Uri>()
            if (initialPhotoUri != null) list.add(initialPhotoUri)
            runCatching {
                val proj = arrayOf(MediaStore.Images.Media._ID)
                val sort = "${MediaStore.Images.Media.DATE_ADDED} DESC"
                context.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    proj, null, null, sort
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    while (cursor.moveToNext() && list.size < 25) {
                        val id = cursor.getLong(idCol)
                        val uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString())
                        if (!list.contains(uri)) list.add(uri)
                    }
                }
            }
            list
        }
        galleryUris = found
        if (selectedUri == null && found.isNotEmpty()) {
            selectedUri = found.first()
        }
    }

    var exposure by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(0f) }
    var sharpness by remember { mutableFloatStateOf(0f) }
    var noiseReduction by remember { mutableFloatStateOf(0f) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            statusMessage = null
        }
    }

    LaunchedEffect(selectedUri) {
        val uri = selectedUri ?: run {
            sourceBitmap = null
            previewBitmap = null
            qualityReport = null
            return@LaunchedEffect
        }
        isAnalyzing = true
        statusMessage = null
        exposure = 0f
        contrast = 0f
        saturation = 0f
        sharpness = 0f
        noiseReduction = 0f

        val loaded = withContext(Dispatchers.IO) { loadOrientedBitmap(context, uri, 1280) }
        sourceBitmap = loaded
        previewBitmap = loaded
        qualityReport = loaded?.let { bmp ->
            withContext(Dispatchers.Default) { analyzePhotoQuality(bmp) }
        }
        isAnalyzing = false
    }

    LaunchedEffect(sourceBitmap, exposure, contrast, saturation, sharpness, noiseReduction) {
        val base = sourceBitmap ?: return@LaunchedEffect
        val adj = PhotoAdjustments(exposure, contrast, saturation, sharpness, noiseReduction)
        if (adj == PhotoAdjustments()) {
            previewBitmap = base
            return@LaunchedEffect
        }
        previewBitmap = withContext(Dispatchers.Default) {
            applyPhotoAdjustments(base, adj)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0A101B),
                            Color(0xFF0F192A),
                            Color(0xFF090E17)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showLabMode) {
                                if (isArabic) "المختبر الذكي" else "Smart Photo Lab"
                            } else {
                                if (isArabic) "معرض الصور" else "Photo Gallery"
                            },
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (showLabMode) {
                                if (isArabic) "يفحص جودة الصورة ويتيح التعديل اليدوي" else "Analyze & adjust photo quality"
                            } else {
                                if (isArabic) "تصفح الصور بسلاسة دون أدوات تعديل" else "Clean photo view with smooth swiping"
                            },
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp
                        )
                    }

                    GlassPillButton(
                        label = if (isArabic) "اختر صورة" else "Pick Photo",
                        accent = Color(0xFF38BDF8),
                        onClick = {
                            pickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }

                // Switcher pills: clean Gallery vs Smart Lab
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPillButton(
                        label = if (isArabic) "المعرض" else "Gallery",
                        accent = if (!showLabMode) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.weight(1f),
                        onClick = { showLabMode = false }
                    )
                    GlassPillButton(
                        label = if (isArabic) "المختبر والتعديل" else "Lab & Edit",
                        accent = if (showLabMode) Color(0xFF34D399) else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.weight(1f),
                        onClick = { showLabMode = true }
                    )
                }

                if (!showLabMode) {
                    if (galleryUris.isEmpty()) {
                        GlassLabCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "لا توجد صور للعرض حاليًا" else "No photos to display yet",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isArabic) {
                                        "التقط صورة بالكاميرا أو اختر صورة من الجهاز لعرضها هنا."
                                    } else {
                                        "Capture a photo or pick one to browse smoothly here."
                                    },
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        val pagerState = rememberPagerState(pageCount = { galleryUris.size })
                        LaunchedEffect(pagerState.currentPage, galleryUris) {
                            galleryUris.getOrNull(pagerState.currentPage)?.let { current ->
                                if (current != selectedUri) selectedUri = current
                            }
                        }
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(24.dp))
                        ) { page ->
                            val pageUri = galleryUris[page]
                            var pageBmp by remember(pageUri) { mutableStateOf<Bitmap?>(null) }
                            LaunchedEffect(pageUri) {
                                pageBmp = withContext(Dispatchers.IO) { loadOrientedBitmap(context, pageUri, 1280) }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.White.copy(alpha = 0.04f)),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = pageBmp
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        }
                    }
                } else {
                GlassLabCard(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.05f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val shown = if (showOriginal) sourceBitmap else previewBitmap
                        if (shown != null) {
                            Image(
                                bitmap = shown.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { showOriginal = !showOriginal },
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = if (showOriginal) {
                                        if (isArabic) "الأصلية" else "Original"
                                    } else {
                                        if (isArabic) "قبل / بعد" else "Before / After"
                                    },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else if (isAnalyzing) {
                            CircularProgressIndicator(color = Color.White)
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = if (isArabic) "لا توجد صورة مفتوحة بعد" else "No photo selected yet",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isArabic) {
                                        "التقط صورة بالكاميرا أو اختر صورة من المعرض ليتم فحصها."
                                    } else {
                                        "Capture a shot in Camera or pick one from your gallery to analyze it."
                                    },
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = qualityReport != null) {
                    qualityReport?.let { report ->
                        GlassLabCard(
                            modifier = Modifier.fillMaxWidth(),
                            tint = if (report.isGreatAsIs) Color(0x2810B981) else Color(0x24F59E0B)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (report.isGreatAsIs) {
                                            if (isArabic) "الصورة ممتازة" else "Looks Great"
                                        } else {
                                            if (isArabic) "مقترحات التحسين" else "Improvement Notes"
                                        },
                                        color = if (report.isGreatAsIs) Color(0xFF6EE7B7) else Color(0xFFFCD34D),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!report.isGreatAsIs) {
                                        GlassPillButton(
                                            label = if (isArabic) "تعديل تلقائي" else "Auto Fix",
                                            accent = Color(0xFF34D399),
                                            onClick = {
                                                exposure = report.recommended.exposure
                                                contrast = report.recommended.contrast
                                                saturation = report.recommended.saturation
                                                sharpness = report.recommended.sharpness
                                                noiseReduction = report.recommended.noiseReduction
                                            }
                                        )
                                    }
                                }

                                Text(
                                    text = if (isArabic) report.summaryAr else report.summaryEn,
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )

                                val issues = if (isArabic) report.issuesAr else report.issuesEn
                                if (issues.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        issues.forEach { issue ->
                                            Text(
                                                text = "• $issue",
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MetricChip(
                                        label = if (isArabic) "الإضاءة" else "Light",
                                        value = "${(report.brightness * 100).roundToInt()}%",
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricChip(
                                        label = if (isArabic) "التشويش" else "Noise",
                                        value = "${((1f - report.noiseScore) * 100).roundToInt()}%",
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricChip(
                                        label = if (isArabic) "الوضوح" else "Sharp",
                                        value = "${(report.sharpnessScore * 100).roundToInt()}%",
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricChip(
                                        label = if (isArabic) "الألوان" else "Color",
                                        value = "${(report.saturation * 100).roundToInt()}%",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (sourceBitmap != null) {
                    GlassLabCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "أدوات التعديل اليدوي" else "Manual Adjustments",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isArabic) "إعادة ضبط" else "Reset",
                                    color = Color(0xFF7DD3FC),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            exposure = 0f
                                            contrast = 0f
                                            saturation = 0f
                                            sharpness = 0f
                                            noiseReduction = 0f
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            GlassSliderRow(
                                label = if (isArabic) "الإضاءة" else "Exposure",
                                value = exposure,
                                range = -1f..1f,
                                onValueChange = { exposure = it }
                            )
                            GlassSliderRow(
                                label = if (isArabic) "التباين" else "Contrast",
                                value = contrast,
                                range = -1f..1f,
                                onValueChange = { contrast = it }
                            )
                            GlassSliderRow(
                                label = if (isArabic) "الألوان" else "Colors",
                                value = saturation,
                                range = -1f..1f,
                                onValueChange = { saturation = it }
                            )
                            GlassSliderRow(
                                label = if (isArabic) "الوضوح والحدة" else "Sharpness",
                                value = sharpness,
                                range = 0f..1f,
                                onValueChange = { sharpness = it }
                            )
                            GlassSliderRow(
                                label = if (isArabic) "تقليل التشويش" else "Noise Reduction",
                                value = noiseReduction,
                                range = 0f..1f,
                                onValueChange = { noiseReduction = it }
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            GlassPillButton(
                                label = when {
                                    isSaving && isArabic -> "جاري الحفظ..."
                                    isSaving -> "Saving..."
                                    isArabic -> "حفظ الصورة المعدّلة في المعرض"
                                    else -> "Save Edited Photo"
                                },
                                accent = Color(0xFF38BDF8),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val baseUri = selectedUri ?: return@GlassPillButton
                                    if (isSaving) return@GlassPillButton
                                    isSaving = true
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            val full = loadOrientedBitmap(context, baseUri, 2048) ?: return@withContext false
                                            val edited = applyPhotoAdjustments(
                                                full,
                                                PhotoAdjustments(exposure, contrast, saturation, sharpness, noiseReduction)
                                            )
                                            saveBitmapToGallery(context, edited, "LGC_LAB") != null
                                        }
                                        isSaving = false
                                        statusMessage = if (ok) {
                                            if (isArabic) "تم حفظ النسخة المعدّلة في المعرض بنجاح." else "Edited photo saved to gallery."
                                        } else {
                                            if (isArabic) "حدث خطأ أثناء الحفظ." else "Could not save photo."
                                        }
                                    }
                                }
                            )

                            statusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    color = Color(0xFF6EE7B7),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun GlassLabCard(
    modifier: Modifier = Modifier,
    tint: Color = Color.White.copy(alpha = 0.08f),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = tint,
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.12f),
                    Color(0xFF38BDF8).copy(alpha = 0.25f)
                )
            )
        )
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun GlassPillButton(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "labBtnScale"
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
        color = accent.copy(alpha = if (pressed) 0.42f else 0.26f),
        border = BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.72f),
                    accent.copy(alpha = 0.65f)
                )
            )
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp)
            Text(text = value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GlassSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp)
            Text(
                text = "${(value * 100).roundToInt()}",
                color = Color(0xFF7DD3FC),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFF38BDF8),
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            )
        )
    }
}

internal fun loadOrientedBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@runCatching null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            else -> return@runCatching raw
        }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }.getOrNull()
}

private fun analyzePhotoQuality(bitmap: Bitmap): PhotoQualityReport {
    val w = 160
    val h = max(1, (bitmap.height.toFloat() / bitmap.width.toFloat() * w).roundToInt())
    val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
    val pixels = IntArray(w * h)
    scaled.getPixels(pixels, 0, w, 0, 0, w, h)

    val luma = FloatArray(pixels.size)
    var sumLuma = 0f
    var sumSat = 0f

    for (i in pixels.indices) {
        val c = pixels[i]
        val r = ((c shr 16) and 0xFF) / 255f
        val g = ((c shr 8) and 0xFF) / 255f
        val b = (c and 0xFF) / 255f
        val y = 0.299f * r + 0.587f * g + 0.114f * b
        luma[i] = y
        sumLuma += y
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        sumSat += if (maxC > 0.01f) (maxC - minC) / maxC else 0f
    }

    val meanLuma = sumLuma / pixels.size
    val meanSat = sumSat / pixels.size

    var variance = 0f
    for (y in luma) {
        val d = y - meanLuma
        variance += d * d
    }
    val stdDev = sqrt(variance / pixels.size)
    val contrastNorm = (stdDev / 0.28f).coerceIn(0f, 1f)

    var edgeEnergy = 0f
    var noiseEnergy = 0f
    var count = 0
    var smoothCount = 0
    for (y in 1 until h - 1) {
        for (x in 1 until w - 1) {
            val idx = y * w + x
            val gx = abs(luma[idx + 1] - luma[idx - 1])
            val gy = abs(luma[idx + w] - luma[idx - w])
            val grad = gx + gy
            edgeEnergy += grad
            count++
            if (grad < 0.06f) {
                val lap = abs(4f * luma[idx] - luma[idx - 1] - luma[idx + 1] - luma[idx - w] - luma[idx + w])
                noiseEnergy += lap
                smoothCount++
            }
        }
    }
    val sharpnessScore = ((edgeEnergy / max(1, count)) / 0.20f).coerceIn(0f, 1f)
    val noiseScore = ((noiseEnergy / max(1, smoothCount)) / 0.05f).coerceIn(0f, 1f)

    val issuesAr = mutableListOf<String>()
    val issuesEn = mutableListOf<String>()
    var recExp = 0f
    var recCon = 0f
    var recSat = 0f
    var recSharp = 0f
    var recDenoise = 0f

    if (meanLuma < 0.34f) {
        issuesAr.add("الإضاءة منخفضة قليلًا وتحتاج إلى تفتيح خفيف.")
        issuesEn.add("Lighting is a bit dim and could use a gentle boost.")
        recExp = ((0.46f - meanLuma) * 1.4f).coerceIn(0.12f, 0.45f)
    } else if (meanLuma > 0.78f) {
        issuesAr.add("الإضاءة مرتفعة قليلًا ويُفضّل خفضها بدرجة بسيطة.")
        issuesEn.add("Highlights look slightly overexposed.")
        recExp = -((meanLuma - 0.65f) * 1.2f).coerceIn(0.10f, 0.35f)
    }

    if (noiseScore > 0.48f) {
        issuesAr.add("يوجد تشويش ملحوظ نسبيًا؛ يُنصح بتفعيل تقليل التشويش.")
        issuesEn.add("Noticeable grain detected; light noise reduction recommended.")
        recDenoise = ((noiseScore - 0.25f) * 0.8f).coerceIn(0.2f, 0.7f)
    }

    if (sharpnessScore < 0.32f) {
        issuesAr.add("الوضوح والحدة يحتاجان إلى زيادة طفيفة.")
        issuesEn.add("Detail clarity looks slightly soft.")
        recSharp = 0.35f
    }

    if (meanSat < 0.20f) {
        issuesAr.add("الألوان باهتة قليلًا ويمكن تعزيز تشبّعها.")
        issuesEn.add("Colors look a little muted.")
        recSat = 0.22f
    }

    if (contrastNorm < 0.45f) {
        issuesAr.add("التباين منخفض نسبيًا بين المناطق الفاتحة والداكنة.")
        issuesEn.add("Contrast is a bit flat.")
        recCon = 0.20f
    }

    val isGreat = issuesAr.isEmpty()
    val summaryAr = if (isGreat) {
        "الصورة ممتازة ونقية بإضاءة متوازنة وألوان طبيعية، ولا تحتاج إلى تعديلات كبيرة. ويمكنك استخدام أدوات التعديل اليدوي متى شئت."
    } else {
        "أظهر الفحص بعض الجوانب التي يمكن تحسينها:"
    }
    val summaryEn = if (isGreat) {
        "This photo is clean, well-balanced, and has good colors—no heavy processing needed. Manual tools remain available anytime."
    } else {
        "We analyzed this photo and found a few areas that can be polished:"
    }

    return PhotoQualityReport(
        brightness = meanLuma,
        contrast = contrastNorm,
        saturation = meanSat,
        noiseScore = noiseScore,
        sharpnessScore = sharpnessScore,
        isGreatAsIs = isGreat,
        summaryAr = summaryAr,
        summaryEn = summaryEn,
        issuesAr = issuesAr,
        issuesEn = issuesEn,
        recommended = PhotoAdjustments(recExp, recCon, recSat, recSharp, recDenoise)
    )
}

internal fun applyPhotoAdjustments(src: Bitmap, adj: PhotoAdjustments): Bitmap {
    val working = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(working)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    val exposureScale = 1f + adj.exposure * 0.45f
    val contrastScale = 1f + adj.contrast * 0.45f
    val translate = (-0.5f * contrastScale + 0.5f) * 255f

    val brightnessMatrix = ColorMatrix(
        floatArrayOf(
            exposureScale * contrastScale, 0f, 0f, 0f, translate,
            0f, exposureScale * contrastScale, 0f, 0f, translate,
            0f, 0f, exposureScale * contrastScale, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    )
    val satMatrix = ColorMatrix().apply { setSaturation((1f + adj.saturation * 0.7f).coerceIn(0f, 2f)) }
    satMatrix.postConcat(brightnessMatrix)
    paint.colorFilter = ColorMatrixColorFilter(satMatrix)
    canvas.drawBitmap(src, 0f, 0f, paint)

    var result = working
    if (adj.noiseReduction > 0.05f) {
        result = applyMildSmoothing(result, adj.noiseReduction)
    }
    if (adj.sharpness > 0.05f) {
        result = applyMildSharpen(result, adj.sharpness)
    }
    return result
}

private fun applyMildSmoothing(src: Bitmap, amount: Float): Bitmap {
    val w = src.width
    val h = src.height
    val blend = (amount * 0.55f).coerceIn(0f, 0.55f)
    val inv = 1f - blend
    val pixels = IntArray(w * h)
    val out = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    for (y in 0 until h) {
        for (x in 0 until w) {
            val idx = y * w + x
            if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                out[idx] = pixels[idx]
                continue
            }
            val c = pixels[idx]
            val n1 = pixels[idx - 1]
            val n2 = pixels[idx + 1]
            val n3 = pixels[idx - w]
            val n4 = pixels[idx + w]
            val rAvg = (((n1 shr 16) and 0xFF) + ((n2 shr 16) and 0xFF) + ((n3 shr 16) and 0xFF) + ((n4 shr 16) and 0xFF)) / 4
            val gAvg = (((n1 shr 8) and 0xFF) + ((n2 shr 8) and 0xFF) + ((n3 shr 8) and 0xFF) + ((n4 shr 8) and 0xFF)) / 4
            val bAvg = ((n1 and 0xFF) + (n2 and 0xFF) + (n3 and 0xFF) + (n4 and 0xFF)) / 4
            val r = (((c shr 16) and 0xFF) * inv + rAvg * blend).roundToInt().coerceIn(0, 255)
            val g = (((c shr 8) and 0xFF) * inv + gAvg * blend).roundToInt().coerceIn(0, 255)
            val b = ((c and 0xFF) * inv + bAvg * blend).roundToInt().coerceIn(0, 255)
            out[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

private fun applyMildSharpen(src: Bitmap, amount: Float): Bitmap {
    val w = src.width
    val h = src.height
    val k = (amount * 0.65f).coerceIn(0f, 0.65f)
    val pixels = IntArray(w * h)
    val out = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    for (y in 0 until h) {
        for (x in 0 until w) {
            val idx = y * w + x
            if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                out[idx] = pixels[idx]
                continue
            }
            val c = pixels[idx]
            val n1 = pixels[idx - 1]
            val n2 = pixels[idx + 1]
            val n3 = pixels[idx - w]
            val n4 = pixels[idx + w]
            val rC = (c shr 16) and 0xFF
            val gC = (c shr 8) and 0xFF
            val bC = c and 0xFF
            val rL = 4 * rC - ((n1 shr 16) and 0xFF) - ((n2 shr 16) and 0xFF) - ((n3 shr 16) and 0xFF) - ((n4 shr 16) and 0xFF)
            val gL = 4 * gC - ((n1 shr 8) and 0xFF) - ((n2 shr 8) and 0xFF) - ((n3 shr 8) and 0xFF) - ((n4 shr 8) and 0xFF)
            val bL = 4 * bC - (n1 and 0xFF) - (n2 and 0xFF) - (n3 and 0xFF) - (n4 and 0xFF)
            val r = (rC + k * rL).roundToInt().coerceIn(0, 255)
            val g = (gC + k * gL).roundToInt().coerceIn(0, 255)
            val b = (bC + k * bL).roundToInt().coerceIn(0, 255)
            out[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

internal fun saveBitmapToGallery(context: Context, bitmap: Bitmap, prefix: String): Uri? {
    return runCatching {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${prefix}_$timestamp")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LiquidGlassCamera")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return@runCatching null
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)
        }
        uri
    }.getOrNull()
}
