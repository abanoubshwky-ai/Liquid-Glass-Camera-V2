package com.liquidglass.camera.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.liquidglass.camera.core.capability.CameraFacing
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.ui.i18n.AppLanguage
import com.liquidglass.camera.ui.theme.GlassPalette
import java.text.SimpleDateFormat
import java.util.Locale

enum class ShootingMode(val labelAr: String, val labelEn: String) {
    PHOTO("صورة", "Photo"),
    NIGHT("ليلي", "Night"),
    PORTRAIT("بورتريه", "Portrait"),
    PRO("احترافي", "Pro"),
    VIDEO("فيديو", "Video")
}

private data class CapturedShotResult(
    val uri: Uri?,
    val mode: ShootingMode,
    val zoomLabel: String,
    val facing: CameraFacing,
    val savedMessage: String
)

/**
 * Liquid Glass CameraX live preview & capture screen:
 * - Runtime CAMERA permission handling
 * - Live CameraX PreviewView + ImageCapture wired to MediaStore
 * - Real lens facing switch (Front/Rear) and zoom ratio selector clamped to device hardware
 * - Shooting mode selector, flash/grid toggles, liquid-glass/silver/red shutter button
 * - Post-capture preview overlay with Retake and Open in Photo Lab actions
 */
@Composable
fun CameraScreen(
    language: AppLanguage,
    report: DeviceCapabilityReport?,
    deviceTier: DeviceTier,
    onOpenImageLab: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isArabic = language == AppLanguage.ARABIC
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var selectedMode by remember { mutableStateOf(ShootingMode.PHOTO) }
    var activeFacing by remember { mutableStateOf(CameraFacing.BACK) }
    var showGrid by remember { mutableStateOf(true) }
    var flashEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var capturedShot by remember { mutableStateOf<CapturedShotResult?>(null) }

    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var selectedZoom by remember { mutableFloatStateOf(1f) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val zoomPresets = remember(minZoom, maxZoom, activeFacing) {
        buildZoomPresets(minZoom, maxZoom, activeFacing)
    }

    // Bind / rebind CameraX when permission, facing, or flash changes
    LaunchedEffect(hasCameraPermission, activeFacing, flashEnabled) {
        if (!hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(
                        if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                    )
                    .build()

                val selector = if (activeFacing == CameraFacing.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    capture
                )
                boundCamera = camera
                imageCapture = capture
                errorMessage = null

                val zoomState = camera.cameraInfo.zoomState.value
                minZoom = zoomState?.minZoomRatio ?: 1f
                maxZoom = zoomState?.maxZoomRatio ?: 4f
                selectedZoom = 1f.coerceIn(minZoom, maxZoom)
                camera.cameraControl.setZoomRatio(selectedZoom)
            }.onFailure { ex ->
                errorMessage = ex.localizedMessage ?: if (isArabic) {
                    "تعذّر تشغيل الكاميرا على هذا الجهاز."
                } else {
                    "Unable to start CameraX on this device."
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0A0E14),
                            Color(0xFF101620),
                            Color(0xFF070A0F)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = 86.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                CameraTopBar(
                    isArabic = isArabic,
                    deviceTier = deviceTier,
                    flashEnabled = flashEnabled,
                    showGrid = showGrid,
                    onToggleFlash = { flashEnabled = !flashEnabled },
                    onToggleGrid = { showGrid = !showGrid }
                )

                // Viewfinder Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF090D13))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(28.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission) {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (showGrid) {
                            RuleOfThirdsGridOverlay()
                        }
                        LensZoomPill(
                            presets = zoomPresets,
                            selectedZoom = selectedZoom,
                            onSelect = { zoom ->
                                val clamped = zoom.coerceIn(minZoom, maxZoom)
                                selectedZoom = clamped
                                boundCamera?.cameraControl?.setZoomRatio(clamped)
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp)
                        )
                    } else {
                        CameraPermissionCard(
                            isArabic = isArabic,
                            onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                        )
                    }

                    if (errorMessage != null) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xCC7F1D1D)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = Color.White,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (isCapturing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                ShootingModeRow(
                    selectedMode = selectedMode,
                    isArabic = isArabic,
                    onSelectMode = { selectedMode = it }
                )

                Spacer(modifier = Modifier.height(14.dp))

                ShutterControlsRow(
                    isArabic = isArabic,
                    isVideoMode = selectedMode == ShootingMode.VIDEO,
                    enabled = hasCameraPermission && !isCapturing,
                    onOpenGallery = onOpenImageLab,
                    onCapture = {
                        val capture = imageCapture ?: return@ShutterControlsRow
                        if (selectedMode == ShootingMode.VIDEO) {
                            errorMessage = if (isArabic) {
                                "تسجيل الفيديو عبر CameraX سيتم إضافته في المرحلة القادمة."
                            } else {
                                "CameraX video recording will be wired in the next milestone."
                            }
                            return@ShutterControlsRow
                        }
                        isCapturing = true
                        errorMessage = null
                        capturePhotoToGallery(
                            context = context,
                            imageCapture = capture,
                            isArabic = isArabic,
                            onSuccess = { savedUri, message ->
                                isCapturing = false
                                capturedShot = CapturedShotResult(
                                    uri = savedUri,
                                    mode = selectedMode,
                                    zoomLabel = formatZoomLabel(selectedZoom),
                                    facing = activeFacing,
                                    savedMessage = message
                                )
                            },
                            onError = { err ->
                                isCapturing = false
                                errorMessage = err
                            }
                        )
                    },
                    onFlipCamera = {
                        activeFacing = if (activeFacing == CameraFacing.BACK) {
                            CameraFacing.FRONT
                        } else {
                            CameraFacing.BACK
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = capturedShot != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                capturedShot?.let { shot ->
                    PostCapturePreviewOverlay(
                        shot = shot,
                        isArabic = isArabic,
                        onRetake = { capturedShot = null },
                        onOpenLab = {
                            capturedShot = null
                            onOpenImageLab()
                        }
                    )
                }
            }
        }
    }
}

private fun capturePhotoToGallery(
    context: Context,
    imageCapture: ImageCapture,
    isArabic: Boolean,
    onSuccess: (Uri?, String) -> Unit,
    onError: (String) -> Unit
) {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
    val fileName = "LGC_$timestamp"
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LiquidGlassCamera")
        }
    }

    val outputOptions = ImageCapture.OutputFileOptions.Builder(
        context.contentResolver,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        contentValues
    ).build()

    imageCapture.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                val msg = if (isArabic) {
                    "تم حفظ الصورة في المعرض: Pictures/LiquidGlassCamera"
                } else {
                    "Saved to gallery: Pictures/LiquidGlassCamera"
                }
                onSuccess(outputFileResults.savedUri, msg)
            }

            override fun onError(exception: ImageCaptureException) {
                val err = exception.localizedMessage ?: if (isArabic) {
                    "تعذّر التقاط الصورة."
                } else {
                    "Failed to capture photo."
                }
                onError(err)
            }
        }
    )
}

@Composable
private fun CameraPermissionCard(
    isArabic: Boolean,
    onRequest: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isArabic) "السماح بالوصول للكاميرا" else "Camera Permission Needed",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isArabic) {
                "يرجى منح إذن الكاميرا لتشغيل المعاينة الحية والتقاط الصور عبر CameraX."
            } else {
                "Please grant camera permission to start live preview and capture photos via CameraX."
            },
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onRequest),
            shape = RoundedCornerShape(50),
            color = GlassPalette.AccentPrimary
        ) {
            Text(
                text = if (isArabic) "منح الإذن" else "Grant Permission",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun CameraTopBar(
    isArabic: Boolean,
    deviceTier: DeviceTier,
    flashEnabled: Boolean,
    showGrid: Boolean,
    onToggleFlash: () -> Unit,
    onToggleGrid: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
        ) {
            Text(
                text = when (deviceTier) {
                    DeviceTier.FLAGSHIP -> if (isArabic) "معالجة فائقة" else "Flagship AI"
                    DeviceTier.UPPER_MID -> if (isArabic) "معالجة متقدمة" else "Enhanced"
                    DeviceTier.MID_RANGE -> if (isArabic) "معالجة متوازنة" else "Balanced"
                    DeviceTier.ECONOMY -> if (isArabic) "معالجة خفيفة" else "Lite"
                },
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TopTogglePill(
                label = if (flashEnabled) {
                    if (isArabic) "فلاش: يعمل" else "Flash ON"
                } else {
                    if (isArabic) "فلاش: إيقاف" else "Flash OFF"
                },
                active = flashEnabled,
                onClick = onToggleFlash
            )
            TopTogglePill(
                label = if (isArabic) "شبكة" else "Grid",
                active = showGrid,
                onClick = onToggleGrid
            )
        }
    }
}

@Composable
private fun TopTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (active) Color(0xFFE11D48).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (active) 0.35f else 0.14f))
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun RuleOfThirdsGridOverlay() {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(Color.White.copy(alpha = 0.22f))
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(Color.White.copy(alpha = 0.22f))
            )
            Spacer(modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.22f))
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.22f))
            )
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun LensZoomPill(
    presets: List<Float>,
    selectedZoom: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { zoom ->
                val selected = kotlin.math.abs(selectedZoom - zoom) < 0.08f
                Box(
                    modifier = Modifier
                        .size(if (selected) 38.dp else 34.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else Color.Transparent)
                        .clickable { onSelect(zoom) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatZoomLabel(zoom),
                        color = if (selected) Color(0xFF0F172A) else Color.White,
                        fontSize = if (selected) 12.sp else 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun ShootingModeRow(
    selectedMode: ShootingMode,
    isArabic: Boolean,
    onSelectMode: (ShootingMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShootingMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelectMode(mode) },
                shape = RoundedCornerShape(50),
                color = if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent,
                border = if (selected) BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)) else null
            ) {
                Text(
                    text = if (isArabic) mode.labelAr else mode.labelEn,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.58f),
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun ShutterControlsRow(
    isArabic: Boolean,
    isVideoMode: Boolean,
    enabled: Boolean,
    onOpenGallery: () -> Unit,
    onCapture: () -> Unit,
    onFlipCamera: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        label = "shutterScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenGallery),
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (isArabic) "المختبر" else "Lab",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Box(
            modifier = Modifier
                .size(80.dp)
                .scale(scale)
                .clip(CircleShape)
                .border(
                    width = 3.dp,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFE5E7EB), Color(0xFF94A3B8), Color(0xFFF8FAFC))
                    ),
                    shape = CircleShape
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onCapture
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        if (isVideoMode) {
                            Brush.linearGradient(listOf(Color(0xFFEF4444), Color(0xFFBE123C)))
                        } else {
                            Brush.linearGradient(listOf(Color.White, Color(0xFFE2E8F0)))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!isVideoMode) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE11D48).copy(alpha = if (enabled) 0.92f else 0.4f))
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .clickable(onClick = onFlipCamera),
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (isArabic) "تبديل" else "Flip",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PostCapturePreviewOverlay(
    shot: CapturedShotResult,
    isArabic: Boolean,
    onRetake: () -> Unit,
    onOpenLab: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF006090F))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF131B27),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isArabic) "تم الالتقاط والحفظ" else "Captured & Saved",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isArabic) {
                        "${shot.mode.labelAr} • ${shot.zoomLabel} • ${
                            if (shot.facing == CameraFacing.BACK) "خلفية" else "أمامية"
                        }"
                    } else {
                        "${shot.mode.labelEn} • ${shot.zoomLabel} • ${
                            if (shot.facing == CameraFacing.BACK) "Rear" else "Front"
                        }"
                    },
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp
                )
                Text(
                    text = shot.savedMessage,
                    color = Color(0xFF6EE7B7),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onRetake),
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "إعادة التصوير" else "Retake",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenLab),
                        shape = RoundedCornerShape(50),
                        color = GlassPalette.AccentPrimary
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "فتح في المختبر" else "Open in Lab",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildZoomPresets(minZoom: Float, maxZoom: Float, facing: CameraFacing): List<Float> {
    if (facing == CameraFacing.FRONT) return listOf(1f)
    val candidates = mutableListOf<Float>()
    if (minZoom <= 0.7f) candidates.add(0.6f)
    candidates.add(1f)
    if (maxZoom >= 2f) candidates.add(2f)
    if (maxZoom >= 3f) candidates.add(3f)
    return candidates.distinct()
}

private fun formatZoomLabel(zoom: Float): String {
    return if (kotlin.math.abs(zoom - zoom.toInt()) < 0.08f) {
        "${zoom.toInt()}x"
    } else {
        String.format(Locale.US, "%.1fx", zoom)
    }
}
