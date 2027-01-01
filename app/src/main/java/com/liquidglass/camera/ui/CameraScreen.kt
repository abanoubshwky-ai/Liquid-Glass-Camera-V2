package com.liquidglass.camera.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.Face
import android.media.AudioManager
import android.media.MediaActionSound
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.FocusMeteringAction
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import java.util.concurrent.TimeUnit
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.draw.blur
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class ShootingMode(val labelAr: String, val labelEn: String) {
    PHOTO("صورة", "Photo"),
    NIGHT("ليلي", "Night"),
    PORTRAIT("بورتريه", "Portrait"),
    PRO("احترافي", "Pro"),
    VIDEO("فيديو", "Video")
}

private enum class FlashState {
    OFF,
    AUTO,
    ON
}

private enum class PhotoAspect(val label: String, val ratioW: Float, val ratioH: Float) {
    R_3_4("3:4", 3f, 4f),
    R_9_16("9:16", 9f, 16f),
    R_16_9("16:9", 16f, 9f),
    R_1_1("1:1", 1f, 1f)
}

@OptIn(ExperimentalCamera2Interop::class)
@SuppressLint("MissingPermission")
@Composable
fun CameraScreen(
    language: AppLanguage,
    report: DeviceCapabilityReport?,
    deviceTier: DeviceTier,
    cloudProcessingEnabled: Boolean,
    onToggleCloudProcessing: (Boolean) -> Unit,
    lastCapturedUri: Uri?,
    onPhotoCaptured: (Uri) -> Unit,
    onOpenImageLab: (Uri?) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val isArabic = language == AppLanguage.ARABIC
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] == true || hasCameraPermission
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] == true || hasAudioPermission
    }

    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (!hasCameraPermission) needed.add(Manifest.permission.CAMERA)
        if (!hasAudioPermission) needed.add(Manifest.permission.RECORD_AUDIO)
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    var selectedMode by remember { mutableStateOf(ShootingMode.PHOTO) }
    var activeFacing by remember { mutableStateOf(CameraFacing.BACK) }
    var showGrid by remember { mutableStateOf(true) }
    var flashState by remember { mutableStateOf(FlashState.AUTO) }
    var selectedAspect by remember { mutableStateOf(PhotoAspect.R_3_4) }
    var macroEnabled by remember { mutableStateOf(false) }
    var selectedBackCameraId by remember { mutableStateOf<String?>(null) }
    val physicalBackLenses = remember(context) {
        runCatching {
            val mgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val logicalIds = mgr.cameraIdList.toSet()
            val parentByPhysicalId = mutableMapOf<String, String>()
            val candidateIds = linkedSetOf<String>()
            candidateIds.addAll(logicalIds)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                logicalIds.forEach { id ->
                    runCatching {
                        mgr.getCameraCharacteristics(id).physicalCameraIds.forEach { pid ->
                            parentByPhysicalId.putIfAbsent(pid, id)
                            candidateIds.add(pid)
                        }
                    }
                }
            }
            (0..7).forEach { candidateIds.add(it.toString()) }
            candidateIds.mapNotNull { id ->
                runCatching {
                    val c = mgr.getCameraCharacteristics(id)
                    val facing = c.get(CameraCharacteristics.LENS_FACING)
                    if (facing != CameraCharacteristics.LENS_FACING_BACK) return@mapNotNull null
                    val fl = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 99f
                    val minFocus = c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
                    BackLensInfo(id, fl, minFocus, isLogicalPublic = id in logicalIds, parentLogicalId = parentByPhysicalId[id])
                }.getOrNull()
            }.sortedBy { it.focalLength }
        }.getOrDefault(emptyList())
    }
    val ultraWideBackLens = remember(physicalBackLenses) {
        if (physicalBackLenses.size >= 2) {
            physicalBackLenses.firstOrNull { it.parentLogicalId != null || it.isLogicalPublic }
        } else null
    }
    val macroBackLens = remember(physicalBackLenses) {
        physicalBackLenses
            .filter { it.parentLogicalId != null || it.isLogicalPublic }
            .maxByOrNull { it.minFocusDistance }
            ?.takeIf { physicalBackLenses.size >= 2 && it.minFocusDistance > 8f }
    }
    val ultraWideBackId = ultraWideBackLens?.id
    val macroBackId = macroBackLens?.id

    // Pro mode real adjustments
    var proExposure by remember { mutableFloatStateOf(0f) }
    var proContrast by remember { mutableFloatStateOf(0f) }
    var proSaturation by remember { mutableFloatStateOf(0f) }
    var proSharpness by remember { mutableFloatStateOf(0f) }
    var proNoiseReduction by remember { mutableFloatStateOf(0f) }

    var isCapturing by remember { mutableStateOf(false) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var screenFlashActive by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var thumbBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var thumbPulse by remember { mutableStateOf(false) }

    var minZoom by remember { mutableFloatStateOf(0.6f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var selectedZoom by remember { mutableFloatStateOf(1f) }
    var lensSwitching by remember { mutableStateOf(false) }
    var lensBlurToken by remember { mutableIntStateOf(0) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var showZoomArc by remember { mutableStateOf(false) }
    var zoomArcToken by remember { mutableIntStateOf(0) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusToken by remember { mutableIntStateOf(0) }
    var detectedFaces by remember { mutableStateOf<List<Face>>(emptyList()) }
    val animatedZoom by animateFloatAsState(
        targetValue = selectedZoom.coerceIn(minZoom, maxZoom),
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "smoothZoom"
    )
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val shutterSound = remember {
        runCatching { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) } }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { shutterSound?.release() } }
    }
    LaunchedEffect(zoomArcToken) {
        if (zoomArcToken > 0) {
            showZoomArc = true
            delay(2100)
            showZoomArc = false
        }
    }
    LaunchedEffect(focusToken) {
        if (focusToken > 0) {
            delay(1600)
            focusPoint = null
        }
    }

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

    // Update live corner thumbnail whenever a new photo is captured
    LaunchedEffect(lastCapturedUri) {
        val uri = lastCapturedUri ?: return@LaunchedEffect
        thumbBitmap = withContext(Dispatchers.IO) { loadOrientedBitmap(context, uri, 200) }
        thumbPulse = true
        delay(260)
        thumbPulse = false
    }

    // Recording timer ticker
    LaunchedEffect(activeRecording != null) {
        if (activeRecording == null) {
            recordingSeconds = 0
            return@LaunchedEffect
        }
        while (activeRecording != null) {
            delay(1000)
            recordingSeconds += 1
        }
    }

    // Trigger brief silky blur transition when switching lenses or front/rear
    LaunchedEffect(lensBlurToken) {
        if (lensBlurToken == 0) return@LaunchedEffect
        lensSwitching = true
        delay(260)
        lensSwitching = false
    }

    val lensBlurRadius by animateDpAsState(
        targetValue = if (lensSwitching) 18.dp else 0.dp,
        animationSpec = tween(durationMillis = if (lensSwitching) 110 else 220, easing = FastOutSlowInEasing),
        label = "lensBlurRadius"
    )
    val lensScalePulse by animateFloatAsState(
        targetValue = if (lensSwitching) 1.045f else 1f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "lensScalePulse"
    )

    LaunchedEffect(boundCamera, animatedZoom, activeFacing) {
        val camera = boundCamera ?: return@LaunchedEffect
        val ratio = if (activeFacing == CameraFacing.FRONT && minZoom >= 0.96f) {
            if (animatedZoom <= 0.85f) minZoom else (minZoom * 1.25f).coerceAtMost(maxZoom)
        } else {
            animatedZoom.coerceIn(minZoom, maxZoom)
        }
        runCatching { camera.cameraControl.setZoomRatio(ratio) }
    }

    // Smoothly apply front wide (0.8x = full widest sensor FOV) vs standard (1x)
    fun applyZoomSelection(targetPreset: Float, triggerBlur: Boolean = true) {
        selectedZoom = targetPreset
        zoomArcToken++
        val camera = boundCamera ?: return
        val hardwareRatio = if (activeFacing == CameraFacing.FRONT) {
            if (minZoom < 0.96f) {
                targetPreset.coerceIn(minZoom, maxZoom)
            } else {
                // On devices whose front camera reports minZoom=1.0f, map 0.8x to full wide FOV (1.0f)
                // and 1x to a natural portrait framing (~1.25f) so 0.8x visibly widens the view.
                if (targetPreset <= 0.85f) minZoom else (minZoom * 1.25f).coerceAtMost(maxZoom)
            }
        } else {
            targetPreset.coerceIn(minZoom, maxZoom)
        }
        // Smooth zoom ratio is applied via animatedZoom LaunchedEffect
        if (triggerBlur) lensBlurToken += 1
    }

    // Update rear camera hardware flashMode instantly without full rebind
    LaunchedEffect(flashState, activeFacing) {
        val cap = imageCapture ?: return@LaunchedEffect
        if (activeFacing == CameraFacing.BACK) {
            cap.flashMode = when (flashState) {
                FlashState.ON -> ImageCapture.FLASH_MODE_ON
                FlashState.AUTO -> ImageCapture.FLASH_MODE_AUTO
                FlashState.OFF -> ImageCapture.FLASH_MODE_OFF
            }
        } else {
            cap.flashMode = ImageCapture.FLASH_MODE_OFF
        }
    }

    // Update hardware exposure compensation when Night or Pro mode changes
    LaunchedEffect(boundCamera, selectedMode, proExposure) {
        val camera = boundCamera ?: return@LaunchedEffect
        val expState = camera.cameraInfo.exposureState
        if (!expState.isExposureCompensationSupported) return@LaunchedEffect
        val range = expState.exposureCompensationRange
        val targetIndex = when (selectedMode) {
            ShootingMode.NIGHT -> 0
            ShootingMode.PRO -> (proExposure * (range.upper / 2f)).roundToInt().coerceIn(range.lower, range.upper)
            else -> 0
        }
        camera.cameraControl.setExposureCompensationIndex(targetIndex)
    }

    // Show the wide oval front screen flash while Flash is ON on the Front camera
    val showFrontOvalScreenFlash =
        activeFacing == CameraFacing.FRONT && (flashState == FlashState.ON || screenFlashActive)

    DisposableEffect(showFrontOvalScreenFlash) {
        var c: Context? = context
        while (c is ContextWrapper) {
            if (c is Activity) break
            c = c.baseContext
        }
        val window = (c as? Activity)?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: -1f
        if (showFrontOvalScreenFlash && window != null) {
            val lp = window.attributes
            lp.screenBrightness = 1f
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = prevBrightness
                window.attributes = lp
            }
        }
    }

    val zoomPresets = remember(activeFacing, minZoom, maxZoom) {
        if (activeFacing == CameraFacing.FRONT) {
            listOf(0.8f, 1f)
        } else {
            val base = mutableListOf(0.6f, 1f, 2f, 3f, 4f)
            base.filter { preset ->
                when (preset) {
                    0.6f -> minZoom <= 0.85f || true
                    else -> preset <= maxZoom || preset <= 4f
                }
            }.distinct()
        }
    }

    // Bind CameraX whenever permission, facing, or Video vs Photo mode changes
    LaunchedEffect(hasCameraPermission, activeFacing, selectedMode == ShootingMode.VIDEO, selectedBackCameraId) {
        if (!hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                val previewBuilder = Preview.Builder()
                    runCatching {
                        Camera2Interop.Extender(previewBuilder)
                            .setCaptureRequestOption(
                                CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                            )
                            .setCaptureRequestOption(
                                CaptureRequest.STATISTICS_FACE_DETECT_MODE,
                                CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE
                            )
                            .setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                                override fun onCaptureCompleted(
                                    session: CameraCaptureSession,
                                    request: CaptureRequest,
                                    result: TotalCaptureResult
                                ) {
                                    val faces = result.get(CaptureResult.STATISTICS_FACES)
                                    detectedFaces = faces?.toList().orEmpty()
                                }
                            })
                    }
                    val preview = previewBuilder.build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val captureBuilder = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(
                        if (activeFacing == CameraFacing.BACK) {
                            when (flashState) {
                                FlashState.ON -> ImageCapture.FLASH_MODE_ON
                                FlashState.AUTO -> ImageCapture.FLASH_MODE_AUTO
                                FlashState.OFF -> ImageCapture.FLASH_MODE_OFF
                            }
                        } else ImageCapture.FLASH_MODE_OFF
                    )
                runCatching {
                    Camera2Interop.Extender(captureBuilder)
                        .setCaptureRequestOption(
                            CaptureRequest.CONTROL_AF_MODE,
                            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                        )
                }
                val capture = captureBuilder.build()

                val selector = if (activeFacing == CameraFacing.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else if (selectedBackCameraId != null) {
                    CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                        .addCameraFilter { infos ->
                            val matched = infos.filter {
                                runCatching { Camera2CameraInfo.from(it).cameraId == selectedBackCameraId }.getOrDefault(false)
                            }
                            matched.ifEmpty { infos }
                        }
                        .build()
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.unbindAll()
                activeRecording?.stop()
                activeRecording = null

                val camera = if (selectedMode == ShootingMode.VIDEO) {
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
                        .build()
                    val vCapture = VideoCapture.withOutput(recorder)
                    videoCapture = vCapture
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, vCapture)
                } else {
                    videoCapture = null
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                }

                boundCamera = camera
                imageCapture = capture
                errorMessage = null

                val zoomState = camera.cameraInfo.zoomState.value
                minZoom = zoomState?.minZoomRatio ?: 0.6f
                maxZoom = zoomState?.maxZoomRatio ?: 4f
                selectedZoom = 1f.coerceIn(minZoom, maxZoom)
                camera.cameraControl.setZoomRatio(selectedZoom)
            }.onFailure { ex ->
                errorMessage = ex.localizedMessage ?: if (isArabic) {
                    "تعذّر تشغيل الكاميرا على هذا الجهاز."
                } else {
                    "Unable to start camera on this device."
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A111D))) {
            // Full-bleed live camera viewfinder
            if (hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(lensScalePulse)
                        .then(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.blur(lensBlurRadius)
                            } else Modifier
                        )
                        .pointerInput(boundCamera, minZoom, maxZoom, activeFacing) {
                            detectTransformGestures { _, _, zoomChange, _ ->
                                if (abs(zoomChange - 1f) > 0.005f) {
                                    val maxCap = maxZoom.coerceAtMost(8f).coerceAtLeast(4f)
                                    val next = (selectedZoom * zoomChange).coerceIn(
                                        if (activeFacing == CameraFacing.FRONT) 0.8f else minZoom.coerceAtMost(0.6f),
                                        maxCap
                                    )
                                    applyZoomSelection(next, triggerBlur = false)
                                }
                            }
                        }
                        .pointerInput(selectedMode, isArabic) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragAccumulator = 0f },
                                onDragEnd = {
                                    val threshold = 90f
                                    val modes = ShootingMode.entries
                                    val idx = modes.indexOf(selectedMode)
                                    val stepDir = if (isArabic) -1 else 1
                                    if (dragAccumulator > threshold) {
                                        val nextIdx = (idx - stepDir).coerceIn(0, modes.lastIndex)
                                        selectedMode = modes[nextIdx]
                                    } else if (dragAccumulator < -threshold) {
                                        val nextIdx = (idx + stepDir).coerceIn(0, modes.lastIndex)
                                        selectedMode = modes[nextIdx]
                                    }
                                    dragAccumulator = 0f
                                }
                            ) { _, dragAmount ->
                                dragAccumulator += dragAmount
                            }
                        }
                ) {
                    AndroidView(
                        factory = { previewView },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (selectedMode == ShootingMode.PRO && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val brightness = proExposure * 60f
                                val contrast = 1f + proContrast * 0.6f
                                val sat = 1f + proSaturation * 0.9f
                                val t = (-0.5f * contrast + 0.5f) * 255f + brightness
                                val cm = ColorMatrix().apply {
                                    setSaturation(sat.coerceAtLeast(0f))
                                    postConcat(ColorMatrix(floatArrayOf(
                                        contrast, 0f, 0f, 0f, t,
                                        0f, contrast, 0f, 0f, t,
                                        0f, 0f, contrast, 0f, t,
                                        0f, 0f, 0f, 1f, 0f
                                    )))
                                }
                                renderEffect = RenderEffect.createColorFilterEffect(
                                    ColorMatrixColorFilter(cm)
                                ).asComposeRenderEffect()
                            } else {
                                renderEffect = null
                            }
                        }
                        .pointerInput(boundCamera, previewView) {
                            detectTapGestures { offset ->
                                val camera = boundCamera ?: return@detectTapGestures
                                focusPoint = offset
                                focusToken++
                                val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                                val action = FocusMeteringAction.Builder(
                                    point,
                                    FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                                runCatching { camera.cameraControl.startFocusAndMetering(action) }
                            }
                        }
                )
                    // Subtle frosted veil fallback during lens switch on Android < 12
                    if (lensSwitching && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CameraPermissionCard(
                        isArabic = isArabic,
                        onRequest = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        }
                    )
                }
            }

            if (hasCameraPermission && showGrid && !showFrontOvalScreenFlash) {
                RuleOfThirdsGridOverlay()
        }
        if (hasCameraPermission && detectedFaces.isNotEmpty() && !showFrontOvalScreenFlash) {
            FaceTrackingOverlay(faces = detectedFaces, isFront = activeFacing == CameraFacing.FRONT)
        }
        focusPoint?.let { pt ->
            FocusReticleOverlay(point = pt)
        }
        if (hasCameraPermission && showZoomArc) {
            CurvedZoomArcOverlay(
                zoom = animatedZoom,
                minZoom = minZoom,
                maxZoom = maxZoom,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 232.dp)
            )
            }

            // Wide oval white screen flash overlay for Front Camera
            val flashAlpha by animateFloatAsState(
            targetValue = if (showFrontOvalScreenFlash) 1f else 0f,
            animationSpec = tween(280, easing = FastOutSlowInEasing),
            label = "frontOvalScreenFlashAlpha"
        )
        if (flashAlpha > 0.01f) {
            FrontOvalScreenFlashOverlay(
                isCapturing = screenFlashActive,
                alpha = flashAlpha,
                modifier = Modifier.fillMaxSize()
            )
        }

            // Floating translucent Liquid Glass UI controls over live camera
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = 84.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top refractive glass toolbar
                CameraGlassTopBar(
                    isArabic = isArabic,
                    deviceTier = deviceTier,
                    cloudProcessingEnabled = cloudProcessingEnabled,
                    onToggleCloudProcessing = { onToggleCloudProcessing(!cloudProcessingEnabled) },
                    flashState = flashState,
                    activeFacing = activeFacing,
                    showGrid = showGrid,
                    isRecording = activeRecording != null,
                    recordingSeconds = recordingSeconds,
                    onToggleFlash = {
                        flashState = when (flashState) {
                            FlashState.OFF -> FlashState.ON
                            FlashState.ON -> if (activeFacing == CameraFacing.BACK) FlashState.AUTO else FlashState.OFF
                            FlashState.AUTO -> FlashState.OFF
                        }
                    },
                    onToggleGrid = { showGrid = !showGrid },
                    selectedAspect = selectedAspect,
                    onCycleAspect = {
                        val values = PhotoAspect.values()
                        selectedAspect = values[(selectedAspect.ordinal + 1) % values.size]
                    }
                )

                // Error toast pill (only if something goes wrong)
                if (errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x997F1D1D),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = Color.White,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                // Pro Mode collapsible glass slider panel
                AnimatedVisibility(
                    visible = selectedMode == ShootingMode.PRO && hasCameraPermission,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut() + slideOutVertically { it / 3 }
                ) {
                    ProModeGlassPanel(
                        isArabic = isArabic,
                        exposure = proExposure,
                        contrast = proContrast,
                        saturation = proSaturation,
                        sharpness = proSharpness,
                        noiseReduction = proNoiseReduction,
                        onExposure = { proExposure = it },
                        onContrast = { proContrast = it },
                        onSaturation = { proSaturation = it },
                        onSharpness = { proSharpness = it },
                        onNoiseReduction = { proNoiseReduction = it },
                        onReset = {
                            proExposure = 0f
                            proContrast = 0f
                            proSaturation = 0f
                            proSharpness = 0f
                            proNoiseReduction = 0f
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Lens & Zoom refractive glass pill + Macro toggle on rear camera
                if (hasCameraPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LensGlassZoomPill(
                            presets = zoomPresets,
                            selectedZoom = selectedZoom,
                            onSelect = { zoom ->
                                macroEnabled = false
                                if (activeFacing == CameraFacing.BACK) {
                                    val targetId = if (zoom <= 0.7f && ultraWideBackId != null) ultraWideBackId else null
                                    if (targetId != selectedBackCameraId) {
                                        selectedBackCameraId = targetId
                                        selectedZoom = zoom
                                        lensBlurToken += 1
                                        return@LensGlassZoomPill
                                    }
                                }
                                applyZoomSelection(zoom, triggerBlur = true)
                            }
                        )
                        if (activeFacing == CameraFacing.BACK) {
                            Spacer(modifier = Modifier.width(8.dp))
                            GlassOvalPillButton(
                                label = if (isArabic) "ماكرو" else "Macro",
                                active = macroEnabled,
                                onClick = {
                                    macroEnabled = !macroEnabled
                                    if (macroEnabled && macroBackId != null) {
                                        selectedBackCameraId = macroBackId
                                        lensBlurToken += 1
                                    } else {
                                        selectedBackCameraId = null
                                        val target = if (macroEnabled) minZoom.coerceAtLeast(0.6f) else 1f
                                        applyZoomSelection(target, triggerBlur = true)
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Shooting modes with smooth sliding translucent glass oval indicator
                ShootingModesGlassBar(
                    selectedMode = selectedMode,
                    isArabic = isArabic,
                    onSelectMode = { selectedMode = it }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Shutter controls row with live last-photo thumbnail (NO popup!)
                ShutterGlassControlsRow(
                    isArabic = isArabic,
                    isVideoMode = selectedMode == ShootingMode.VIDEO,
                    isRecording = activeRecording != null,
                    isCapturing = false,
                    enabled = hasCameraPermission,
                    thumbBitmap = thumbBitmap,
                    thumbPulse = thumbPulse,
                    onOpenLab = { onOpenImageLab(lastCapturedUri) },
                    onFlipCamera = {
                        activeFacing = if (activeFacing == CameraFacing.BACK) {
                            CameraFacing.FRONT
                        } else {
                            CameraFacing.BACK
                        }
                        macroEnabled = false
                        selectedBackCameraId = null
                        lensBlurToken += 1
                    },
                    onCapture = {
                        errorMessage = null
                        if (selectedMode == ShootingMode.VIDEO) {
                            val existing = activeRecording
                            if (existing != null) {
                                existing.stop()
                                activeRecording = null
                                return@ShutterGlassControlsRow
                            }
                            val vCapture = videoCapture ?: return@ShutterGlassControlsRow
                            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                                .format(System.currentTimeMillis())
                            val contentValues = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, "LGC_VID_$timestamp")
                                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/LiquidGlassCamera")
                                }
                            }
                            val outputOptions = MediaStoreOutputOptions.Builder(
                                context.contentResolver,
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            ).setContentValues(contentValues).build()

                            val pending = vCapture.output.prepareRecording(context, outputOptions).apply {
                                if (hasAudioPermission) withAudioEnabled()
                            }
                            activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                                if (event is VideoRecordEvent.Finalize) {
                                    activeRecording = null
                                    if (event.hasError()) {
                                        errorMessage = if (isArabic) {
                                            "تعذّر حفظ الفيديو."
                                        } else {
                                            "Could not save video."
                                        }
                                    }
                                }
                            }
                            return@ShutterGlassControlsRow
                        }

                        // Photo capture (silent save to gallery — NO popup dialog!)
                        val capture = imageCapture ?: return@ShutterGlassControlsRow
                                    if (audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                                        runCatching { shutterSound?.play(MediaActionSound.SHUTTER_CLICK) }
                                    }
                        isCapturing = true
                        val useScreenFlash = activeFacing == CameraFacing.FRONT && flashState == FlashState.ON
                        if (useScreenFlash) screenFlashActive = true

                        scope.launch {
                            if (useScreenFlash) delay(160)
                            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                                .format(System.currentTimeMillis())
                            val contentValues = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, "LGC_$timestamp")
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

                            capture.takePicture(
                                outputOptions,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                                        val savedUri = results.savedUri
                                        screenFlashActive = false
                                        if (savedUri == null) {
                                            isCapturing = false
                                            return
                                        }

                                        // Apply mode-specific real processing silently on background thread
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                val modeAdj = when (selectedMode) {
                                                    ShootingMode.NIGHT -> PhotoAdjustments(
                                                        exposure = 0.34f,
                                                        contrast = 0.28f,
                                                        saturation = 0.22f,
                                                        sharpness = 0.42f,
                                                        noiseReduction = 0.72f
                                                    )
                                                    ShootingMode.PORTRAIT -> PhotoAdjustments(
                                                        exposure = 0.06f,
                                                        contrast = 0.16f,
                                                        saturation = 0.10f,
                                                        sharpness = 0.18f,
                                                        noiseReduction = 0.18f
                                                    )
                                                    ShootingMode.PRO -> PhotoAdjustments(
                                                        exposure = proExposure,
                                                        contrast = proContrast,
                                                        saturation = proSaturation,
                                                        sharpness = proSharpness,
                                                        noiseReduction = proNoiseReduction
                                                    )
                                                    else -> PhotoAdjustments()
                                                }
                                                val needsCrop = selectedAspect != PhotoAspect.R_3_4
                                                if (modeAdj != PhotoAdjustments() || selectedMode == ShootingMode.PORTRAIT || needsCrop) {
                                                    val original = loadOrientedBitmap(context, savedUri, 2048)
                                                    if (original != null) {
                                                        var processed = if (modeAdj != PhotoAdjustments()) {
                                                            applyPhotoAdjustments(original, modeAdj)
                                                        } else {
                                                            original
                                                        }
                                                        if (selectedMode == ShootingMode.PORTRAIT) {
                                                            processed = applySoftPortraitBokeh(processed)
                                                        }
                                                        if (needsCrop) {
                                                            processed = cropBitmapToAspect(processed, selectedAspect.ratioW, selectedAspect.ratioH)
                                                        }
                                                        context.contentResolver.openOutputStream(savedUri)?.use { out ->
                                                            processed.compress(Bitmap.CompressFormat.JPEG, 94, out)
                                                        }
                                                    }
                                                }
                                            }
                                            isCapturing = false
                                            onPhotoCaptured(savedUri)
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        screenFlashActive = false
                                        isCapturing = false
                                        errorMessage = exception.localizedMessage ?: if (isArabic) {
                                            "تعذّر التقاط الصورة."
                                        } else {
                                            "Failed to capture photo."
                                        }
                                    }
                                }
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun FrontOvalScreenFlashOverlay(
    isCapturing: Boolean,
    alpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val ovalWidth = size.width * 0.62f
        val ovalHeight = size.height * 0.48f
        val left = (size.width - ovalWidth) / 2f
        val top = (size.height - ovalHeight) / 2f - size.height * 0.04f
        val ovalRect = Rect(Offset(left, top), Size(ovalWidth, ovalHeight))

        val cutout = Path().apply {
            addOval(ovalRect)
        }

        // Fill everything OUTSIDE the wide oval with glowing white screen light
        clipPath(cutout, clipOp = ClipOp.Difference) {
            drawRect(
                color = Color.White.copy(alpha = (if (isCapturing) 1f else 0.90f) * alpha)
            )
        }

        // Wide soft white halo around the oval cutout
        drawOval(
            color = Color.White.copy(alpha = 0.55f * alpha),
            topLeft = Offset(left, top),
            size = Size(ovalWidth, ovalHeight),
            style = Stroke(width = 24f)
        )

        // Crisp white border around the oval viewfinder window
        drawOval(
            color = Color.White.copy(alpha = 0.96f * alpha),
            topLeft = Offset(left, top),
            size = Size(ovalWidth, ovalHeight),
            style = Stroke(width = 8f)
        )
    }
}

@Composable
private fun CameraGlassTopBar(
    isArabic: Boolean,
    deviceTier: DeviceTier,
    cloudProcessingEnabled: Boolean,
    onToggleCloudProcessing: () -> Unit,
    flashState: FlashState,
    activeFacing: CameraFacing,
    showGrid: Boolean,
    isRecording: Boolean,
    recordingSeconds: Int,
    onToggleFlash: () -> Unit,
    onToggleGrid: () -> Unit,
    selectedAspect: PhotoAspect,
    onCycleAspect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isRecording) {
            val mins = recordingSeconds / 60
            val secs = recordingSeconds % 60
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xAAE11D48),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.50f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", mins, secs),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            GlassOvalPillButton(
                label = if (cloudProcessingEnabled) {
                    if (isArabic) "سحابي" else "Cloud"
                } else {
                    if (isArabic) "محلي" else "Local"
                },
                active = cloudProcessingEnabled,
                onClick = onToggleCloudProcessing
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val flashLabel = when (flashState) {
                FlashState.ON -> if (activeFacing == CameraFacing.FRONT) {
                    if (isArabic) "فلاش شاشة" else "Screen Flash"
                } else {
                    if (isArabic) "فلاش: يعمل" else "Flash ON"
                }
                FlashState.AUTO -> if (isArabic) "فلاش: تلقائي" else "Flash Auto"
                FlashState.OFF -> if (isArabic) "فلاش: إيقاف" else "Flash OFF"
            }
            GlassOvalPillButton(
                label = flashLabel,
                active = flashState != FlashState.OFF,
                onClick = onToggleFlash
            )
            GlassOvalPillButton(
                label = selectedAspect.label,
                active = selectedAspect != PhotoAspect.R_3_4,
                onClick = onCycleAspect
            )
            GlassOvalPillButton(
                label = if (isArabic) "شبكة" else "Grid",
                active = showGrid,
                onClick = onToggleGrid
            )
        }
    }
}

@Composable
private fun GlassOvalPillButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "pillScale"
    )
    Surface(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(50),
        color = when {
            active -> Color.White.copy(alpha = 0.28f)
            pressed -> Color.White.copy(alpha = 0.24f)
            else -> Color.White.copy(alpha = 0.14f)
        },
        border = BorderStroke(
            width = if (pressed || active) 1.4.dp else 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (pressed || active) 0.85f else 0.55f),
                    Color(0xFF38BDF8).copy(alpha = if (active) 0.65f else 0.18f),
                    Color.White.copy(alpha = 0.18f)
                )
            )
        )
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun LensGlassZoomPill(
    presets: List<Float>,
    selectedZoom: Float,
    onSelect: (Float) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { zoom ->
            val selected = abs(selectedZoom - zoom) < 0.08f
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = when {
                    pressed -> 0.86f
                    selected -> 1.08f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 420f),
                label = "zoomCircleScale"
            )
            Surface(
                modifier = Modifier
                    .size(if (selected) 40.dp else 36.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interaction,
                        indication = null
                    ) { onSelect(zoom) },
                shape = CircleShape,
                color = when {
                    selected -> Color.White.copy(alpha = 0.30f)
                    pressed -> Color.White.copy(alpha = 0.24f)
                    else -> Color.White.copy(alpha = 0.12f)
                },
                border = BorderStroke(
                    width = if (selected || pressed) 1.5.dp else 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (selected || pressed) 0.90f else 0.58f),
                            Color(0xFF38BDF8).copy(alpha = if (selected) 0.65f else 0.20f),
                            Color.White.copy(alpha = 0.22f)
                        )
                    )
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = formatZoomLabel(zoom),
                        color = Color.White,
                        fontSize = if (selected) 11.5.sp else 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun ShootingModesGlassBar(
    selectedMode: ShootingMode,
    isArabic: Boolean,
    onSelectMode: (ShootingMode) -> Unit
) {
    val modes = ShootingMode.entries
    val selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .pointerInput(selectedMode, isArabic) {
                var barDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { barDrag = 0f },
                    onDragEnd = {
                        val all = ShootingMode.entries
                        val idx = all.indexOf(selectedMode)
                        val dir = if (isArabic) -1 else 1
                        if (barDrag > 60f) {
                            onSelectMode(all[(idx - dir).coerceIn(0, all.lastIndex)])
                        } else if (barDrag < -60f) {
                            onSelectMode(all[(idx + dir).coerceIn(0, all.lastIndex)])
                        }
                        barDrag = 0f
                    }
                ) { _, dragAmount -> barDrag += dragAmount }
            }
            .padding(vertical = 4.dp)
    ) {
        val itemWidth = maxWidth / modes.size
        val indicatorOffset by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.74f, stiffness = 175f),
            label = "modeDropletOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(itemWidth)
                .height(36.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.24f))
                .border(
                    width = 1.3.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.88f),
                            Color(0xFF7DD3FC).copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.26f)
                        )
                    ),
                    shape = RoundedCornerShape(50)
                )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            modes.forEach { mode ->
                val selected = mode == selectedMode
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val textScale by animateFloatAsState(
                    targetValue = when {
                        pressed -> 0.90f
                        selected -> 1.06f
                        else -> 1f
                    },
                    animationSpec = spring(dampingRatio = 0.60f),
                    label = "modeTextScale"
                )
                Box(
                    modifier = Modifier
                        .width(itemWidth)
                        .height(36.dp)
                        .scale(textScale)
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) {
                            onSelectMode(mode)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isArabic) mode.labelAr else mode.labelEn,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                        fontSize = if (selected) 12.5.sp else 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ProModeGlassPanel(
    isArabic: Boolean,
    exposure: Float,
    contrast: Float,
    saturation: Float,
    sharpness: Float,
    noiseReduction: Float,
    onExposure: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onSaturation: (Float) -> Unit,
    onSharpness: (Float) -> Unit,
    onNoiseReduction: (Float) -> Unit,
    onReset: () -> Unit
) {
    var activeProToolIndex by remember { mutableIntStateOf(0) }
    val tools = listOf(
        if (isArabic) "إضاءة" else "Light",
        if (isArabic) "تباين" else "Contrast",
        if (isArabic) "ألوان" else "Colors",
        if (isArabic) "حدة" else "Sharp",
        if (isArabic) "تشويش" else "Denoise"
    )
    val activeValue = when (activeProToolIndex) {
        0 -> exposure
        1 -> contrast
        2 -> saturation
        3 -> sharpness
        else -> noiseReduction
    }
    val activeRange = if (activeProToolIndex <= 2) -1f..1f else 0f..1f
    val activeOnChange: (Float) -> Unit = when (activeProToolIndex) {
        0 -> onExposure
        1 -> onContrast
        2 -> onSaturation
        3 -> onSharpness
        else -> onNoiseReduction
    }
    val intVal = kotlin.math.round(activeValue * 100f).toInt()
    val formattedValue = if (activeProToolIndex <= 2 && intVal > 0) "+$intVal" else "$intVal"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.65f),
                    Color.White.copy(alpha = 0.16f),
                    Color(0xFF38BDF8).copy(alpha = 0.35f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tools.forEachIndexed { index, label ->
                    val selected = activeProToolIndex == index
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) Color.White.copy(alpha = 0.28f) else Color.Transparent
                            )
                            .clickable { activeProToolIndex = index }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = if (isArabic) "ضبط" else "Reset",
                    color = Color(0xFFBAE6FD),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onReset)
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                )
            }

            Text(
                text = formattedValue,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (activeProToolIndex <= 2) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(16.dp)
                            .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(1.dp))
                    )
                }
                Slider(
                    value = activeValue,
                    onValueChange = activeOnChange,
                    valueRange = activeRange,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CompactProSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            modifier = Modifier.width(58.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier
                .weight(1f)
                .height(28.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFF38BDF8),
                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
            )
        )
    }
}

@Composable
private fun ShutterGlassControlsRow(
    isArabic: Boolean,
    isVideoMode: Boolean,
    isRecording: Boolean,
    isCapturing: Boolean,
    enabled: Boolean,
    thumbBitmap: Bitmap?,
    thumbPulse: Boolean,
    onOpenLab: () -> Unit,
    onFlipCamera: () -> Unit,
    onCapture: () -> Unit
) {
    val shutterInteraction = remember { MutableInteractionSource() }
    val shutterPressed by shutterInteraction.collectIsPressedAsState()
    val shutterScale by animateFloatAsState(
        targetValue = if (shutterPressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "shutterScale"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (thumbPulse) 1.14f else 1f,
        animationSpec = spring(dampingRatio = 0.55f),
        label = "thumbPulse"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Last-photo live thumbnail (opens Smart Photo Lab when user taps)
        val labInteraction = remember { MutableInteractionSource() }
        val labPressed by labInteraction.collectIsPressedAsState()
        Surface(
            modifier = Modifier
                .size(54.dp)
                .scale(if (labPressed) 0.90f else thumbScale)
                .clip(RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = labInteraction,
                    indication = null,
                    onClick = onOpenLab
                ),
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.16f),
            border = BorderStroke(
                1.4.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.22f))
                )
            )
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isArabic) "المختبر" else "Lab",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Liquid glass / brushed silver / crimson shutter button
        Box(
            modifier = Modifier
                .size(82.dp)
                .scale(shutterScale)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (shutterPressed) 0.26f else 0.14f))
                .border(
                    width = 2.8.dp,
                    brush = Brush.linearGradient(
                        listOf(Color.White, Color(0xFFCBD5E1), Color.White)
                    ),
                    shape = CircleShape
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = shutterInteraction,
                    indication = null,
                    onClick = onCapture
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(34.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(if (isRecording) 30.dp else 62.dp)
                        .clip(if (isRecording) RoundedCornerShape(8.dp) else CircleShape)
                        .background(
                            if (isVideoMode) {
                                Brush.linearGradient(listOf(Color(0xFFEF4444), Color(0xFFBE123C)))
                            } else {
                                Brush.linearGradient(listOf(Color.White, Color.White))
                            }
                        )
                )
            }
        }

        // Flip camera button with glass oval press feedback
        val flipInteraction = remember { MutableInteractionSource() }
        val flipPressed by flipInteraction.collectIsPressedAsState()
        val flipScale by animateFloatAsState(
            targetValue = if (flipPressed) 0.90f else 1f,
            animationSpec = spring(dampingRatio = 0.62f),
            label = "flipScale"
        )
        Surface(
            modifier = Modifier
                .size(54.dp)
                .scale(flipScale)
                .clip(CircleShape)
                .clickable(
                    interactionSource = flipInteraction,
                    indication = null,
                    onClick = onFlipCamera
                ),
            shape = CircleShape,
            color = Color.White.copy(alpha = if (flipPressed) 0.28f else 0.16f),
            border = BorderStroke(
                1.4.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.22f))
                )
            )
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
private fun CameraPermissionCard(
    isArabic: Boolean,
    onRequest: () -> Unit
) {
    Surface(
        modifier = Modifier.padding(horizontal = 28.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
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
                    "يرجى منح إذن الوصول إلى الكاميرا والميكروفون لتفعيل جميع أوضاع الصور والفيديو."
                } else {
                    "Allow camera and microphone access to enable all photo and video modes."
                },
                color = Color.White.copy(alpha = 0.78f),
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
}

private fun cropBitmapToAspect(src: Bitmap, ratioW: Float, ratioH: Float): Bitmap {
    val targetRatio = ratioW / ratioH
    val srcW = src.width
    val srcH = src.height
    if (srcW <= 0 || srcH <= 0) return src
    val srcRatio = srcW.toFloat() / srcH.toFloat()
    val (cropW, cropH) = if (srcRatio > targetRatio) {
        val w = (srcH * targetRatio).toInt().coerceIn(1, srcW)
        w to srcH
    } else {
        val h = (srcW / targetRatio).toInt().coerceIn(1, srcH)
        srcW to h
    }
    if (cropW == srcW && cropH == srcH) return src
    val x = ((srcW - cropW) / 2).coerceAtLeast(0)
    val y = ((srcH - cropH) / 2).coerceAtLeast(0)
    return runCatching { Bitmap.createBitmap(src, x, y, cropW, cropH) }.getOrDefault(src)
}

private data class BackLensInfo(
    val id: String,
    val focalLength: Float,
    val minFocusDistance: Float,
    val isLogicalPublic: Boolean,
    val parentLogicalId: String? = null
)

@Composable
private fun CurvedZoomArcOverlay(
    zoom: Float,
    minZoom: Float,
    maxZoom: Float,
    modifier: Modifier = Modifier
) {
    val range = (maxZoom - minZoom).coerceAtLeast(0.1f)
    val progress = ((zoom - minZoom) / range).coerceIn(0f, 1f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = String.format(Locale.US, "%.1fx", zoom),
            color = Color(0xFFFFD60A),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(modifier = Modifier.width(200.dp).height(44.dp)) {
            val ticks = 29
            val cx = size.width / 2f
            val radius = size.width * 0.9f
            val cy = size.height + radius - 14.dp.toPx()
            val startAngle = -112f
            val sweepAngle = 44f
            for (i in 0 until ticks) {
                val frac = i / (ticks - 1f)
                val angleDeg = startAngle + frac * sweepAngle
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 7 == 0
                val innerR = radius - if (isMajor) 14.dp.toPx() else 8.dp.toPx()
                val start = Offset(
                    cx + (innerR * kotlin.math.cos(angleRad)).toFloat(),
                    cy + (innerR * kotlin.math.sin(angleRad)).toFloat()
                )
                val end = Offset(
                    cx + (radius * kotlin.math.cos(angleRad)).toFloat(),
                    cy + (radius * kotlin.math.sin(angleRad)).toFloat()
                )
                drawLine(
                    color = Color.White.copy(alpha = if (isMajor) 0.95f else 0.55f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            val activeAngleRad = Math.toRadians((startAngle + progress * sweepAngle).toDouble())
            val pStart = Offset(
                cx + ((radius - 18.dp.toPx()) * kotlin.math.cos(activeAngleRad)).toFloat(),
                cy + ((radius - 18.dp.toPx()) * kotlin.math.sin(activeAngleRad)).toFloat()
            )
            val pEnd = Offset(
                cx + ((radius + 2.dp.toPx()) * kotlin.math.cos(activeAngleRad)).toFloat(),
                cy + ((radius + 2.dp.toPx()) * kotlin.math.sin(activeAngleRad)).toFloat()
            )
            drawLine(
                color = Color(0xFFFFD60A),
                start = pStart,
                end = pEnd,
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun FocusReticleOverlay(point: Offset) {
    var shrunk by remember(point) { mutableStateOf(false) }
    LaunchedEffect(point) { shrunk = true }
    val scale by animateFloatAsState(
        targetValue = if (shrunk) 1f else 1.35f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "focusReticleScale"
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val half = 34.dp.toPx() * scale
        val corner = 12.dp.toPx()
        val stroke = 2.2.dp.toPx()
        val col = Color(0xFFFFD60A)
        val l = point.x - half
        val t = point.y - half
        val r = point.x + half
        val b = point.y + half
        drawLine(col, Offset(l, t), Offset(l + corner, t), stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(l, t), Offset(l, t + corner), stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(r, t), Offset(r - corner, t), stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(r, t), Offset(r, t + corner), stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(l, b), Offset(l + corner, b), stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(l, b), Offset(l, b - corner), stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(r, b), Offset(r - corner, b), stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(r, b), Offset(r, b - corner), stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun FaceTrackingOverlay(
    faces: List<Face>,
    isFront: Boolean
) {
    val alpha by animateFloatAsState(
        targetValue = if (faces.isNotEmpty()) 0.85f else 0f,
        animationSpec = tween(220),
        label = "faceTrackingAlpha"
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val col = Color.White.copy(alpha = alpha)
        val stroke = 2.dp.toPx()
        faces.take(3).forEach { face ->
            val b = face.bounds
            val cx = size.width * (if (isFront) 1f - ((b.exactCenterY() + 1000f) / 2000f) else ((b.exactCenterY() + 1000f) / 2000f))
            val cy = size.height * ((b.exactCenterX() + 1000f) / 2000f)
            val boxHalf = (minOf(size.width, size.height) * 0.14f).coerceAtLeast(36.dp.toPx())
            val corner = 16.dp.toPx()
            val l = (cx - boxHalf).coerceIn(12f, size.width - 12f)
            val t = (cy - boxHalf).coerceIn(12f, size.height - 12f)
            val r = (cx + boxHalf).coerceIn(12f, size.width - 12f)
            val bt = (cy + boxHalf).coerceIn(12f, size.height - 12f)
            drawLine(col, Offset(l, t), Offset(l + corner, t), stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(l, t), Offset(l, t + corner), stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(r, t), Offset(r - corner, t), stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(r, t), Offset(r, t + corner), stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(l, bt), Offset(l + corner, bt), stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(l, bt), Offset(l, bt - corner), stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(r, bt), Offset(r - corner, bt), stroke, cap = StrokeCap.Round)
            drawLine(col, Offset(r, bt), Offset(r, bt - corner), stroke, cap = StrokeCap.Round)
        }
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
                    .height(0.9.dp)
                    .background(Color.White.copy(alpha = 0.42f))
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.9.dp)
                    .background(Color.White.copy(alpha = 0.42f))
            )
            Spacer(modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(0.9.dp)
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.22f))
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(0.9.dp)
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.22f))
            )
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

private fun applySoftPortraitBokeh(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    val tiny = Bitmap.createScaledBitmap(src, (w / 10).coerceAtLeast(1), (h / 10).coerceAtLeast(1), true)
    val blurred = Bitmap.createScaledBitmap(tiny, w, h, true)

    val out = IntArray(w * h)
    val sharpPx = IntArray(w * h)
    val blurPx = IntArray(w * h)
    src.getPixels(sharpPx, 0, w, 0, 0, w, h)
    blurred.getPixels(blurPx, 0, w, 0, 0, w, h)

    val cx = w / 2f
    val cy = h / 2f
    val rx = w * 0.36f
    val ry = h * 0.42f

    for (y in 0 until h) {
        for (x in 0 until w) {
            val dx = (x - cx) / rx
            val dy = (y - cy) / ry
            val dist = sqrt(dx * dx + dy * dy)
            val blurMix = ((dist - 0.72f) / 0.60f).coerceIn(0f, 1f)
            val sharpMix = 1f - blurMix
            val idx = y * w + x
            val s = sharpPx[idx]
            val b = blurPx[idx]
            val r = (((s shr 16) and 0xFF) * sharpMix + ((b shr 16) and 0xFF) * blurMix).roundToInt()
            val g = (((s shr 8) and 0xFF) * sharpMix + ((b shr 8) and 0xFF) * blurMix).roundToInt()
            val bl = ((s and 0xFF) * sharpMix + (b and 0xFF) * blurMix).roundToInt()
            out[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

private fun formatZoomLabel(zoom: Float): String {
    return if (abs(zoom - zoom.toInt()) < 0.08f) {
        "${zoom.toInt()}x"
    } else {
        String.format(Locale.US, "%.1fx", zoom)
    }
}
