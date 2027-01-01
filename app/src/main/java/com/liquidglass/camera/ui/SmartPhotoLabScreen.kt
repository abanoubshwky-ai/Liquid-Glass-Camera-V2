package com.liquidglass.camera.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import java.util.Date
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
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
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
private enum class LabSubMode { LAB, EDIT }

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
    var autoFixSummary by remember { mutableStateOf<String?>(null) }
    var showOriginal by remember { mutableStateOf(false) }
    var showLabMode by remember { mutableStateOf(false) }
    var labSubMode by remember { mutableStateOf(LabSubMode.LAB) }
    var galleryUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showGalleryChrome by remember { mutableStateOf(false) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var favoriteUris by remember { mutableStateOf(context.getSharedPreferences("lgc_favorites", Context.MODE_PRIVATE).getStringSet("favorite_uris", emptySet())?.toSet() ?: emptySet()) }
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
        if (!showLabMode) {
            val pagerState = rememberPagerState(pageCount = { galleryUris.size.coerceAtLeast(1) })
            val currentUri = galleryUris.getOrNull(pagerState.currentPage)
            val isFavorite = currentUri != null && favoriteUris.contains(currentUri.toString())
            val animRot by animateFloatAsState(targetValue = rotationDegrees.toFloat(), animationSpec = tween(220), label = "galleryRot")
            var currentDateLabel by remember(currentUri) { mutableStateOf("") }
            var activePageZoomed by remember { mutableStateOf(false) }
            LaunchedEffect(pagerState.currentPage, galleryUris) {
                rotationDegrees = 0
                activePageZoomed = false
                galleryUris.getOrNull(pagerState.currentPage)?.let { current ->
                    if (current != selectedUri) selectedUri = current
                }
            }
            LaunchedEffect(currentUri, isArabic) {
                currentDateLabel = if (currentUri == null) "" else withContext(Dispatchers.IO) {
                    val tsMs = runCatching {
                        context.contentResolver.query(
                            currentUri,
                            arrayOf(MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_ADDED),
                            null, null, null
                        )?.use { c ->
                            if (c.moveToFirst()) {
                                val taken = c.getLong(0)
                                val added = c.getLong(1)
                                if (taken > 0L) taken else if (added > 0L) added * 1000L else 0L
                            } else 0L
                        } ?: 0L
                    }.getOrDefault(0L)
                    val dateObj = if (tsMs > 0L) Date(tsMs) else Date()
                    val locale = if (isArabic) Locale("ar") else Locale.US
                    SimpleDateFormat("dd MMM yyyy • HH:mm", locale).format(dateObj)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showGalleryChrome = !showGalleryChrome }
            ) {
                if (galleryUris.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isArabic) "لا توجد صور للعرض حاليًا" else "No photos to display yet",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isArabic) "التقط صورة بالكاميرا أو اختر صورة من الجهاز لعرضها هنا." else "Capture a photo or pick one from your device.",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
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
                } else {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !activePageZoomed,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val pageUri = galleryUris.getOrNull(page)
                        var pageBmp by remember(pageUri) { mutableStateOf<Bitmap?>(null) }
                        var zoomScale by remember(pageUri, pagerState.currentPage) { mutableFloatStateOf(1f) }
                        var panX by remember(pageUri, pagerState.currentPage) { mutableFloatStateOf(0f) }
                        var panY by remember(pageUri, pagerState.currentPage) { mutableFloatStateOf(0f) }
                        LaunchedEffect(zoomScale, pagerState.currentPage, page) { if (page == pagerState.currentPage) activePageZoomed = zoomScale > 1.05f }
                        LaunchedEffect(pageUri) {
                            if (pageUri != null) {
                                pageBmp = withContext(Dispatchers.IO) { loadOrientedBitmap(context, pageUri, 1280) }
                            }
                        }
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = pageBmp
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(pageUri) { detectTapGestures(onTap = { showGalleryChrome = !showGalleryChrome }, onDoubleTap = { if (zoomScale > 1.2f) { zoomScale = 1f; panX = 0f; panY = 0f } else { zoomScale = 2.6f } }) }
                                        .pointerInput(pageUri) { detectTransformGestures { _, pan, zoom, _ -> val next = (zoomScale * zoom).coerceIn(1f, 4.5f); zoomScale = next; if (next > 1.02f) { panX = (panX + pan.x).coerceIn(-600f * (next - 1f), 600f * (next - 1f)); panY = (panY + pan.y).coerceIn(-600f * (next - 1f), 600f * (next - 1f)) } else { panX = 0f; panY = 0f } } }
                                        .graphicsLayer { rotationZ = animRot; scaleX = zoomScale; scaleY = zoomScale; translationX = panX; translationY = panY }
                                )
                            } else {
                                CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showGalleryChrome,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.68f))
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { showGalleryChrome = false }) {
                            GalleryGlyph(kind = "back", color = Color.White)
                        }
                        Text(
                            text = currentDateLabel,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { rotationDegrees = (rotationDegrees + 90) % 360 }) {
                            GalleryGlyph(kind = "rotate", color = Color.White)
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showGalleryChrome && currentUri != null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.68f))
                            .navigationBarsPadding()
                            .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 92.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GalleryToolItem(
                            kind = "lab",
                            label = if (isArabic) "المختبر" else "Lab",
                            tint = Color(0xFF34D399),
                            onClick = {
                                selectedUri = currentUri
                                labSubMode = LabSubMode.LAB
                                showLabMode = true
                            }
                        )
                        GalleryToolItem(
                            kind = "edit",
                            label = if (isArabic) "تعديل" else "Edit",
                            tint = Color(0xFF38BDF8),
                            onClick = {
                                selectedUri = currentUri
                                labSubMode = LabSubMode.EDIT
                                showLabMode = true
                            }
                        )
                        GalleryToolItem(
                            kind = if (isFavorite) "fav_filled" else "fav",
                            label = if (isArabic) "المفضلة" else "Favorite",
                            tint = if (isFavorite) Color(0xFFF43F5E) else Color.White,
                            onClick = {
                                val uriStr = currentUri?.toString() ?: return@GalleryToolItem
                                val updated = if (favoriteUris.contains(uriStr)) favoriteUris - uriStr else favoriteUris + uriStr
                                favoriteUris = updated
                                context.getSharedPreferences("lgc_favorites", Context.MODE_PRIVATE)
                                    .edit()
                                    .putStringSet("favorite_uris", updated)
                                    .apply()
                            }
                        )
                        GalleryToolItem(
                            kind = "delete",
                            label = if (isArabic) "حذف" else "Delete",
                            tint = Color(0xFFF87171),
                            onClick = { showDeleteConfirm = true }
                        )
                        GalleryToolItem(
                            kind = "share",
                            label = if (isArabic) "مشاركة" else "Share",
                            tint = Color.White,
                            onClick = {
                                val uri = currentUri ?: return@GalleryToolItem
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/*"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, if (isArabic) "مشاركة الصورة" else "Share photo")
                                    )
                                }
                            }
                        )
                    }
                }
            }
            if (showDeleteConfirm && currentUri != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    title = { Text(if (isArabic) "حذف الصورة" else "Delete Photo") },
                    text = { Text(if (isArabic) "هل أنت متأكد أنك تريد حذف هذه الصورة؟" else "Are you sure you want to delete this photo?") },
                    confirmButton = {
                        TextButton(onClick = {
                            val uriToDelete = currentUri
                            showDeleteConfirm = false
                            scope.launch {
                                val deleted = withContext(Dispatchers.IO) {
                                    runCatching { context.contentResolver.delete(uriToDelete, null, null) > 0 }.getOrDefault(false)
                                }
                                if (deleted) {
                                    val updatedList = galleryUris.filterNot { it == uriToDelete }
                                    galleryUris = updatedList
                                    selectedUri = updatedList.firstOrNull()
                                    val uriStr = uriToDelete.toString()
                                    if (favoriteUris.contains(uriStr)) {
                                        val updatedFav = favoriteUris - uriStr
                                        favoriteUris = updatedFav
                                        context.getSharedPreferences("lgc_favorites", Context.MODE_PRIVATE)
                                            .edit()
                                            .putStringSet("favorite_uris", updatedFav)
                                            .apply()
                                    }
                                }
                            }
                        }) {
                            Text(if (isArabic) "حذف" else "Delete", color = Color(0xFFEF4444))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirm = false }) {
                            Text(if (isArabic) "إلغاء" else "Cancel")
                        }
                    }
                )
            }
        } else {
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
                        label = if (isArabic) "المختبر" else "Lab",
                        accent = if (showLabMode && labSubMode == LabSubMode.LAB) Color(0xFF34D399) else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.weight(1f),
                        onClick = { showLabMode = true ; labSubMode = LabSubMode.LAB}
                    )
                    GlassPillButton(label = if (isArabic) "تعديل" else "Edit", accent = if (labSubMode == LabSubMode.EDIT) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.35f), modifier = Modifier.weight(1f), onClick = { showLabMode = true; labSubMode = LabSubMode.EDIT })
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
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (!showOriginal &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                            (abs(exposure) > 0.01f || abs(contrast) > 0.01f || abs(saturation) > 0.01f)
                                        ) {
                                            val expScale = (1f + exposure * 0.45f).coerceIn(0.45f, 1.85f)
                                            val conScale = (1f + contrast * 0.55f).coerceIn(0.4f, 1.9f)
                                            val conTranslate = (1f - conScale) * 127.5f
                                            val satVal = (1f + saturation * 0.85f).coerceIn(0f, 2.2f)
                                            val cm = ColorMatrix().apply { setSaturation(satVal) }
                                            val tone = ColorMatrix(
                                                floatArrayOf(
                                                    expScale * conScale, 0f, 0f, 0f, conTranslate,
                                                    0f, expScale * conScale, 0f, 0f, conTranslate,
                                                    0f, 0f, expScale * conScale, 0f, conTranslate,
                                                    0f, 0f, 0f, 1f, 0f
                                                )
                                            )
                                            cm.postConcat(tone)
                                            renderEffect = RenderEffect
                                                .createColorFilterEffect(ColorMatrixColorFilter(cm))
                                                .asComposeRenderEffect()
                                        }
                                    }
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
                                            if (isArabic) "الأصلية (اضغط للمعدّلة)" else "Original (tap for Edited)"
                                        } else {
                                            if (isArabic) "المعدّلة (اضغط للأصلية)" else "Edited (tap for Original)"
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

                AnimatedVisibility(visible = labSubMode == LabSubMode.LAB && qualityReport != null) {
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
                                    GlassPillButton(
                                label = if (isArabic) "تحسين تلقائي ذكي" else "Smart Enhance",
                                accent = Color(0xFF34D399),
                                onClick = {
                                    exposure = report.recommended.exposure
                                    contrast = report.recommended.contrast
                                    saturation = report.recommended.saturation
                                    sharpness = report.recommended.sharpness
                                    noiseReduction = report.recommended.noiseReduction
                                    showOriginal = false
                                    autoFixSummary = buildAutoFixSummary(report.recommended, isArabic)
                                }
                            )
                                }

                                Text(
                                    text = if (isArabic) report.summaryAr else report.summaryEn,
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                    )

                    autoFixSummary?.let { summary ->
                        Text(
                            text = summary,
                            color = Color(0xFF6EE7B7),
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }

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

                if (labSubMode == LabSubMode.LAB && sourceBitmap != null) {
                        GlassPillButton(
                            label = when {
                                isSaving -> "Saving..."
                                isArabic -> "حفظ الصورة المعدّلة في المعرض"
                                else -> "Save Edited Photo"
                            },
                            accent = Color(0xFF34D399),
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

                    if (labSubMode == LabSubMode.EDIT && sourceBitmap != null) {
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
}

@Composable
private fun GalleryToolItem(
    kind: String,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            GalleryGlyph(kind = kind, color = tint, modifier = Modifier.size(20.dp))
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun GalleryGlyph(
    kind: String,
    color: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            "back" -> {
                val path = Path().apply {
                    moveTo(w * 0.62f, h * 0.2f)
                    lineTo(w * 0.3f, h * 0.5f)
                    lineTo(w * 0.62f, h * 0.8f)
                }
                drawPath(path, color = color, style = stroke)
            }
            "rotate" -> {
                drawArc(
                    color = color,
                    startAngle = -55f,
                    sweepAngle = 285f,
                    useCenter = false,
                    topLeft = Offset(w * 0.15f, h * 0.15f),
                    size = Size(w * 0.7f, h * 0.7f),
                    style = stroke
                )
                val arrow = Path().apply {
                    moveTo(w * 0.68f, h * 0.12f)
                    lineTo(w * 0.82f, h * 0.26f)
                    lineTo(w * 0.63f, h * 0.32f)
                }
                drawPath(arrow, color = color, style = stroke)
            }
            "lab" -> {
                val flask = Path().apply {
                    moveTo(w * 0.38f, h * 0.18f)
                    lineTo(w * 0.62f, h * 0.18f)
                    lineTo(w * 0.56f, h * 0.44f)
                    lineTo(w * 0.82f, h * 0.82f)
                    lineTo(w * 0.18f, h * 0.82f)
                    lineTo(w * 0.44f, h * 0.44f)
                    close()
                }
                drawPath(flask, color = color, style = stroke)
                drawLine(color, Offset(w * 0.32f, h * 0.65f), Offset(w * 0.68f, h * 0.65f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
            "edit" -> {
                val pencil = Path().apply {
                    moveTo(w * 0.22f, h * 0.78f)
                    lineTo(w * 0.28f, h * 0.58f)
                    lineTo(w * 0.68f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.32f)
                    lineTo(w * 0.42f, h * 0.72f)
                    close()
                }
                drawPath(pencil, color = color, style = stroke)
                drawLine(color, Offset(w * 0.6f, h * 0.26f), Offset(w * 0.74f, h * 0.4f), strokeWidth = w * 0.09f)
            }
            "fav", "fav_filled" -> {
                val heart = Path().apply {
                    moveTo(w * 0.5f, h * 0.82f)
                    cubicTo(w * 0.16f, h * 0.6f, w * 0.12f, h * 0.34f, w * 0.28f, h * 0.23f)
                    cubicTo(w * 0.4f, h * 0.15f, w * 0.48f, h * 0.24f, w * 0.5f, h * 0.3f)
                    cubicTo(w * 0.52f, h * 0.24f, w * 0.6f, h * 0.15f, w * 0.72f, h * 0.23f)
                    cubicTo(w * 0.88f, h * 0.34f, w * 0.84f, h * 0.6f, w * 0.5f, h * 0.82f)
                    close()
                }
                drawPath(heart, color = color, style = if (kind == "fav_filled") Fill else stroke)
            }
            "delete" -> {
                drawLine(color, Offset(w * 0.2f, h * 0.26f), Offset(w * 0.8f, h * 0.26f), strokeWidth = w * 0.1f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), strokeWidth = w * 0.1f, cap = StrokeCap.Round)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.26f, h * 0.28f),
                    size = Size(w * 0.48f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.42f, h * 0.44f), Offset(w * 0.42f, h * 0.68f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.58f, h * 0.44f), Offset(w * 0.58f, h * 0.68f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
            "share" -> {
                val top = Offset(w * 0.74f, h * 0.22f)
                val mid = Offset(w * 0.24f, h * 0.5f)
                val bot = Offset(w * 0.74f, h * 0.78f)
                drawLine(color, mid, top, strokeWidth = w * 0.1f, cap = StrokeCap.Round)
                drawLine(color, mid, bot, strokeWidth = w * 0.1f, cap = StrokeCap.Round)
                drawCircle(color = color, radius = w * 0.11f, center = top)
                drawCircle(color = color, radius = w * 0.11f, center = mid)
                drawCircle(color = color, radius = w * 0.11f, center = bot)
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

    if (sharpnessScore < 0.38f) {
        issuesAr.add("الوضوح والحدة يحتاجان إلى زيادة طفيفة.")
        issuesEn.add("Detail clarity looks slightly soft.")
        recSharp = 0.46f
    }

    if (meanSat < 0.24f) {
        issuesAr.add("الألوان باهتة قليلًا ويمكن تعزيز تشبّعها.")
        issuesEn.add("Colors look a little muted.")
        recSat = 0.34f
    }

    if (contrastNorm < 0.52f) {
        issuesAr.add("التباين منخفض نسبيًا بين المناطق الفاتحة والداكنة.")
        issuesEn.add("Contrast is a bit flat.")
        recCon = 0.32f
    }

    val isGreat = issuesAr.isEmpty()
    if (isGreat) {
        recExp = 0.16f
        recCon = 0.28f
        recSat = 0.30f
        recSharp = 0.42f
        recDenoise = 0.22f
    }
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

private fun buildAutoFixSummary(adj: PhotoAdjustments, isArabic: Boolean): String {
    val parts = mutableListOf<String>()
    fun fmt(v: Float): String {
        val p = (v * 100).roundToInt()
        return if (p > 0) "+$p%" else "$p%"
    }
    if (abs(adj.exposure) >= 0.03f) parts.add(if (isArabic) "الإضاءة ${fmt(adj.exposure)}" else "Exposure ${fmt(adj.exposure)}")
    if (abs(adj.contrast) >= 0.03f) parts.add(if (isArabic) "التباين ${fmt(adj.contrast)}" else "Contrast ${fmt(adj.contrast)}")
    if (abs(adj.saturation) >= 0.03f) parts.add(if (isArabic) "الألوان ${fmt(adj.saturation)}" else "Colors ${fmt(adj.saturation)}")
    if (adj.sharpness >= 0.03f) parts.add(if (isArabic) "الحدة ${fmt(adj.sharpness)}" else "Clarity ${fmt(adj.sharpness)}")
    if (adj.noiseReduction >= 0.03f) parts.add(if (isArabic) "تقليل التشويش ${fmt(adj.noiseReduction)}" else "Denoise ${fmt(adj.noiseReduction)}")
    return if (isArabic) {
        "تم تطبيق التحسين الذكي: ${parts.joinToString(" • ")}"
    } else {
        "Smart Enhance applied: ${parts.joinToString(" • ")}"
    }
}

internal fun applyPhotoAdjustments(src: Bitmap, adj: PhotoAdjustments): Bitmap {
    val w = src.width
    val h = src.height
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)

    var wbR = 1f
    var wbG = 1f
    var wbB = 1f
    if (abs(adj.exposure) > 0.05f || abs(adj.contrast) > 0.05f || abs(adj.saturation) > 0.05f) {
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sampleCount = 0
        var idx = 0
        while (idx < pixels.size) {
            val c = pixels[idx]
            sumR += ((c shr 16) and 0xFF)
            sumG += ((c shr 8) and 0xFF)
            sumB += (c and 0xFF)
            sampleCount++
            idx += 8
        }
        if (sampleCount > 0) {
            val avgR = (sumR / sampleCount).toFloat()
            val avgG = (sumG / sampleCount).toFloat()
            val avgB = (sumB / sampleCount).toFloat()
            val avgGray = (avgR + avgG + avgB) / 3f
            val strength = 0.28f
            if (avgR > 1f) wbR = 1f + ((avgGray / avgR) - 1f) * strength
            if (avgG > 1f) wbG = 1f + ((avgGray / avgG) - 1f) * strength
            if (avgB > 1f) wbB = 1f + ((avgGray / avgB) - 1f) * strength
        }
    }

    val gamma = (1.0 - adj.exposure * 0.62).coerceIn(0.42, 1.75)
    val contrastAmt = adj.contrast * 1.15f
    val lut = IntArray(256) { i ->
        var x = (i / 255.0).pow(gamma).toFloat()
        if (abs(contrastAmt) > 0.005f) {
            val s = x * x * (3f - 2f * x)
            x = (x + (s - x) * contrastAmt).coerceIn(0f, 1f)
        }
        if (adj.exposure > 0.05f && x > 0.78f) {
            val t = (x - 0.78f) / 0.22f
            x = 0.78f + 0.22f * (1f - (1f - t) * (1f - t) * 0.85f)
        }
        (x * 255f).roundToInt().coerceIn(0, 255)
    }

    val satBoost = adj.saturation * 1.18f
    val out = IntArray(w * h)
    for (i in pixels.indices) {
        val c = pixels[i]
        var r = lut[(((c shr 16) and 0xFF) * wbR).roundToInt().coerceIn(0, 255)].toFloat()
        var g = lut[(((c shr 8) and 0xFF) * wbG).roundToInt().coerceIn(0, 255)].toFloat()
        var b = lut[((c and 0xFF) * wbB).roundToInt().coerceIn(0, 255)].toFloat()
        if (abs(satBoost) > 0.005f) {
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val currentSat = if (maxC > 1f) (maxC - minC) / maxC else 0f
            val factor = if (satBoost > 0f) 1f + satBoost * (1f - currentSat * 0.55f) else (1f + satBoost).coerceAtLeast(0f)
            r = (y + (r - y) * factor).coerceIn(0f, 255f)
            g = (y + (g - y) * factor).coerceIn(0f, 255f)
            b = (y + (b - y) * factor).coerceIn(0f, 255f)
        }
        out[i] = (0xFF shl 24) or (r.roundToInt() shl 16) or (g.roundToInt() shl 8) or b.roundToInt()
    }

    var current = out
    if (adj.noiseReduction > 0.05f) current = applyEdgePreservingDenoise(current, w, h, adj.noiseReduction)
    if (adj.sharpness > 0.05f) current = applyUnsharpMask(current, w, h, adj.sharpness)
    return Bitmap.createBitmap(current, w, h, Bitmap.Config.ARGB_8888)
}

private fun applyEdgePreservingDenoise(pixels: IntArray, w: Int, h: Int, amount: Float): IntArray {
    val out = IntArray(pixels.size)
    val strength = amount.coerceIn(0f, 1f)
    val threshold = 16f + strength * 38f
    val threshSq = threshold * threshold
    val offsets = intArrayOf(-2, -1, 1, 2)
    for (y in 0 until h) {
        for (x in 0 until w) {
            val idx = y * w + x
            val c = pixels[idx]
            val rC = (c shr 16) and 0xFF
            val gC = (c shr 8) and 0xFF
            val bC = c and 0xFF
            var rSum = rC * 2f; var gSum = gC * 2f; var bSum = bC * 2f; var wSum = 2f
            for (d in offsets) {
                val p1 = pixels[y * w + (x + d).coerceIn(0, w - 1)]
                val p2 = pixels[(y + d).coerceIn(0, h - 1) * w + x]
                for (p in intArrayOf(p1, p2)) {
                    val rN = (p shr 16) and 0xFF; val gN = (p shr 8) and 0xFF; val bN = p and 0xFF
                    val dr = (rN - rC).toFloat(); val dg = (gN - gC).toFloat(); val db = (bN - bC).toFloat()
                    val distSq = dr * dr + dg * dg + db * db
                    if (distSq < threshSq * 2.2f) {
                        val wt = (1f - distSq / (threshSq * 2.2f)) * (if (abs(d) == 1) 1.0f else 0.55f)
                        rSum += rN * wt; gSum += gN * wt; bSum += bN * wt; wSum += wt
                    }
                }
            }
            val mix = (strength * 0.85f).coerceIn(0f, 0.85f)
            val r = (rC * (1f - mix) + (rSum / wSum) * mix).roundToInt().coerceIn(0, 255)
            val g = (gC * (1f - mix) + (gSum / wSum) * mix).roundToInt().coerceIn(0, 255)
            val b = (bC * (1f - mix) + (bSum / wSum) * mix).roundToInt().coerceIn(0, 255)
            out[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
    return out
}

private fun applyUnsharpMask(pixels: IntArray, w: Int, h: Int, amount: Float): IntArray {
    val out = IntArray(pixels.size)
    val gain = (amount * 1.85f).coerceIn(0f, 1.85f)
    for (y in 0 until h) {
        val yUp = (y - 1).coerceAtLeast(0) * w; val yMid = y * w; val yDn = (y + 1).coerceAtMost(h - 1) * w
        for (x in 0 until w) {
            val xL = (x - 1).coerceAtLeast(0); val xR = (x + 1).coerceAtMost(w - 1); val idx = yMid + x
            val c = pixels[idx]
            val p1 = pixels[yMid + xL]; val p2 = pixels[yMid + xR]; val p3 = pixels[yUp + x]; val p4 = pixels[yDn + x]
            val p5 = pixels[yUp + xL]; val p6 = pixels[yUp + xR]; val p7 = pixels[yDn + xL]; val p8 = pixels[yDn + xR]
            val rC = (c shr 16) and 0xFF; val gC = (c shr 8) and 0xFF; val bC = c and 0xFF
            val rBlur = (4 * rC + 2 * (((p1 shr 16) and 0xFF) + ((p2 shr 16) and 0xFF) + ((p3 shr 16) and 0xFF) + ((p4 shr 16) and 0xFF)) + (((p5 shr 16) and 0xFF) + ((p6 shr 16) and 0xFF) + ((p7 shr 16) and 0xFF) + ((p8 shr 16) and 0xFF))) / 16f
            val gBlur = (4 * gC + 2 * (((p1 shr 8) and 0xFF) + ((p2 shr 8) and 0xFF) + ((p3 shr 8) and 0xFF) + ((p4 shr 8) and 0xFF)) + (((p5 shr 8) and 0xFF) + ((p6 shr 8) and 0xFF) + ((p7 shr 8) and 0xFF) + ((p8 shr 8) and 0xFF))) / 16f
            val bBlur = (4 * bC + 2 * ((p1 and 0xFF) + (p2 and 0xFF) + (p3 and 0xFF) + (p4 and 0xFF)) + ((p5 and 0xFF) + (p6 and 0xFF) + (p7 and 0xFF) + (p8 and 0xFF))) / 16f
            val r = (rC + (rC - rBlur) * gain).roundToInt().coerceIn(0, 255)
            val g = (gC + (gC - gBlur) * gain).roundToInt().coerceIn(0, 255)
            val b = (bC + (bC - bBlur) * gain).roundToInt().coerceIn(0, 255)
            out[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
    return out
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
