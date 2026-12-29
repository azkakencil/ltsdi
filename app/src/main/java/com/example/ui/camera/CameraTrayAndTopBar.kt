package com.example.ui.camera

import androidx.compose.foundation.layout.statusBarsPadding
import com.example.camera.PhotoWatermark
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.HdrOff
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Apps
import com.example.camera.WatermarkStyle
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Add
import com.example.camera.StabilizerMode
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.Info
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.VideoStable
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.CameraAspectRatio
import com.example.camera.CameraCaptureMode
import com.example.camera.CameraExtensionMode
import com.example.camera.CameraFlashMode
import com.example.camera.CameraPhotoFormat
import com.example.camera.CameraQuickControl
import com.example.camera.CameraResolutionTier
import com.example.camera.CameraSaveMode
import com.example.camera.CameraUiState
import com.example.camera.LivePhotoQuality
import com.example.camera.LivePhotoStatus
import com.example.camera.ZoomCurve
import com.example.ui.theme.LocalReduceMotion
import kotlin.math.roundToInt

private val TopActiveBlue = Color(0xFF8FA9FF)
private val LiveGold = Color(0xFFFFD60A)
private val LiveSavedGreen = Color(0xFF34C759)
private val IosSheetGlass = Color(0xEE11141F)
private val IosSheetLite = Color(0xF811141F)
private val IosCardSurface = Color(0x16FFFFFF)

/**
 * Single Unified iOS 27 Top Navigation Bar:
 * - Left: 44.dp Liquid Glass Back circle.
 * - Right: ONE single compact translucent Liquid Glass capsule containing all mode-specific
 *   quick controls + divider + 6-dot (2x3) Settings button at the far right end.
 */
@Composable
fun CameraTopBar(
    state: CameraUiState,
    isIndonesian: Boolean,
    reduceBlur: Boolean,
    onBack: () -> Unit,
    onControlClick: (CameraQuickControl) -> Unit,
    onOpenSettingsTray: () -> Unit,
    onStabilizerHold: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTopControls = remember(state.captureMode) {
        if (state.captureMode == CameraCaptureMode.VIDEO) {
            CameraQuickControl.VIDEO_TOP_BAR
        } else {
            CameraQuickControl.PHOTO_TOP_BAR
        }
    }

    val reduceMotion = LocalReduceMotion.current
    val shouldPulseLive = !reduceMotion &&
        state.isLivePhotoEnabled &&
        state.livePhotoStatus == LivePhotoStatus.ON &&
        state.captureMode != CameraCaptureMode.VIDEO
    val pulseAlpha = if (shouldPulseLive) {
        rememberInfiniteTransition(label = "live_nav_pulse").animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
            label = "live_pulse_alpha"
        ).value
    } else 1.0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val modeName = when (state.captureMode) {
            CameraCaptureMode.VIDEO -> "VIDEO"
            CameraCaptureMode.PORTRAIT -> if (isIndonesian) "POTRET" else "PORTRAIT"
            else -> if (isIndonesian) "FOTO" else "PHOTO"
        }
        val recordTime = String.format("%02d:%02d", state.recordingDurationSec / 60, state.recordingDurationSec % 60)
        Surface(
            onClick = { if (!state.isRecording) onControlClick(CameraQuickControl.RATIO) },
            shape = CircleShape,
            color = if (state.isRecording) Color(0xD4B3261E) else Color(0xCC141416),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
            modifier = Modifier.testTag("camera_mode_ratio_pill")
        ) {
            Text(
                text = if (state.isRecording) recordTime else "$modeName   ${state.aspectRatio.label}",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
        if (!state.isRecording) {
            TopNavCapsule(state, isIndonesian, onControlClick, onOpenSettingsTray, onStabilizerHold)
        }
    }
}

/**
 * Kapsul navigasi kanan atas.
 * Video: Flash, Stabilizer, LUT, LOG, Kontrol. Foto/Potret: Malam, Flash, Live, HDR, LUT, Kontrol.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopNavCapsule(
    state: CameraUiState,
    isIndonesian: Boolean,
    onControlClick: (CameraQuickControl) -> Unit,
    onOpenSettingsTray: () -> Unit,
    onStabilizerHold: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color(0xD91A1D24),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(modifier = Modifier.padding(horizontal = 6.dp)) {
            val item: @Composable (String, () -> Unit, @Composable () -> Unit) -> Unit = { name, action, content ->
                androidx.compose.foundation.layout.Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 30.dp, height = 32.dp)
                        .clip(CircleShape)
                        .clickable(onClickLabel = name, onClick = action)
                        .testTag("top_nav_$name")
                ) { content() }
            }
            val isVideo = state.captureMode == CameraCaptureMode.VIDEO
            val slash = Modifier.drawWithContent {
                drawContent()
                val from = androidx.compose.ui.geometry.Offset(0f, 0f)
                val to = androidx.compose.ui.geometry.Offset(size.width, size.height)
                drawLine(Color.White, from, to, strokeWidth = 1.8.dp.toPx())
            }
            val boxed: @Composable (String, Boolean, Modifier) -> Unit = { label, active, extra ->
                val tint = if (active) LiveGold else Color.White
                Text(
                    label,
                    color = tint,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Black,
                    modifier = extra
                        .border(1.5.dp, tint, androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
            if (!isVideo) {
                item("Night", { onControlClick(CameraQuickControl.NIGHT_MODE) }) {
                    val night = resolveControlVisual(CameraQuickControl.NIGHT_MODE, state, isIndonesian)
                    Icon(night.icon, "Night", tint = if (night.isActive) LiveGold else Color.White, modifier = Modifier.size(18.dp))
                }
            }
            item("Flash", { onControlClick(CameraQuickControl.FLASH) }) {
                val flash = resolveControlVisual(CameraQuickControl.FLASH, state, isIndonesian)
                Icon(flash.icon, "Flash", tint = if (flash.isActive) LiveGold else Color.White, modifier = Modifier.size(18.dp))
            }
            if (isVideo) {
                // Ketuk: nyala/mati. Tahan: pilih mode.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 30.dp, height = 32.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClickLabel = "Stabilizer",
                            onLongClick = onStabilizerHold,
                            onClick = { onControlClick(CameraQuickControl.STABILIZER) }
                        )
                        .testTag("top_nav_Stabilizer")
                ) {
                    val tint = if (state.isStabilizationEnabled) LiveGold else Color.White
                    androidx.compose.foundation.Canvas(Modifier.size(width = 20.dp, height = 14.dp)) {
                        val line = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx())
                        val w = size.width
                        val h = size.height
                        drawRoundRect(
                            tint,
                            topLeft = androidx.compose.ui.geometry.Offset(w * 0.22f, h * 0.12f),
                            size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.76f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                            style = line
                        )
                        drawCircle(tint, radius = 1.8.dp.toPx())
                        val arc = androidx.compose.ui.geometry.Size(w * 0.24f, h)
                        drawArc(tint, 110f, 140f, false, androidx.compose.ui.geometry.Offset.Zero, arc, style = line)
                        drawArc(tint, -70f, 140f, false, androidx.compose.ui.geometry.Offset(w * 0.76f, 0f), arc, style = line)
                    }
                }
            } else {
                item("Live", { onControlClick(CameraQuickControl.LIVE_PHOTO) }) {
                    val on = state.isLivePhotoEnabled
                    Icon(
                        Icons.Rounded.MotionPhotosOn,
                        "Live",
                        tint = if (on) LiveGold else Color.White,
                        modifier = Modifier.size(19.dp).then(if (on) Modifier else slash)
                    )
                }
                item("HDR", { onControlClick(CameraQuickControl.HDR_MODE) }) {
                    val on = resolveControlVisual(CameraQuickControl.HDR_MODE, state, isIndonesian).isActive
                    boxed("HDR", on, if (on) Modifier else slash)
                }
            }
            item("LUT", { onControlClick(CameraQuickControl.COLOR_FILTER) }) {
                boxed("LUT", resolveControlVisual(CameraQuickControl.COLOR_FILTER, state, isIndonesian).isActive, Modifier)
            }
            if (isVideo) {
                item("LOG", { onControlClick(CameraQuickControl.LOG_PROFILE) }) {
                    boxed("LOG", state.isLogProfileEnabled, Modifier)
                }
            }
            item(if (isIndonesian) "Kontrol" else "Controls", onOpenSettingsTray) {
                androidx.compose.foundation.Canvas(Modifier.size(width = 14.dp, height = 9.dp)) {
                    for (column in 0..2) for (row in 0..1) {
                        drawCircle(
                            Color.White,
                            radius = 1.7.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(
                                size.width * (0.12f + column * 0.38f),
                                size.height * (0.2f + row * 0.6f)
                            )
                        )
                    }
                }
            }
        }
    }
}

/** Tampilan satu kontrol cepat: ikon, label, nilai saat ini, dan status aktif. */
private data class ControlVisual(
    val icon: ImageVector,
    val label: String,
    val value: String,
    val isActive: Boolean
)

private fun resolveControlVisual(
    control: CameraQuickControl,
    state: CameraUiState,
    isIndonesian: Boolean
): ControlVisual {
    fun text(id: String, en: String) = if (isIndonesian) id else en
    fun onOff(on: Boolean) = if (on) text("Aktif", "On") else text("Mati", "Off")
    val label = text(control.labelId, control.labelEn)
    fun toggle(icon: ImageVector, on: Boolean) = ControlVisual(icon, label, onOff(on), on)
    fun choice(icon: ImageVector, value: String, active: Boolean = false) =
        ControlVisual(icon, label, value, active)

    return when (control) {
        CameraQuickControl.NIGHT_MODE ->
            toggle(Icons.Rounded.NightsStay, state.extensionMode == CameraExtensionMode.NIGHT)
        CameraQuickControl.FLASH -> when (state.flashMode) {
            CameraFlashMode.OFF -> choice(Icons.Rounded.FlashOff, onOff(false))
            CameraFlashMode.AUTO -> choice(Icons.Rounded.FlashAuto, "Auto", true)
            CameraFlashMode.ON -> choice(Icons.Rounded.FlashOn, onOff(true), true)
            CameraFlashMode.TORCH -> choice(Icons.Rounded.FlashlightOn, text("Senter", "Torch"), true)
        }
        CameraQuickControl.HDR_MODE ->
            toggle(Icons.Rounded.HdrOn, state.extensionMode == CameraExtensionMode.HDR)
        CameraQuickControl.LIVE_PHOTO ->
            toggle(Icons.Rounded.MotionPhotosOn, state.isLivePhotoEnabled)
        CameraQuickControl.STABILIZER ->
            toggle(Icons.Rounded.VideoStable, state.isStabilizationEnabled)
        CameraQuickControl.COLOR_FILTER ->
            toggle(Icons.Rounded.Tonality, state.selectedLutId != null)
        CameraQuickControl.LOG_PROFILE ->
            toggle(Icons.Rounded.ShowChart, state.isLogProfileEnabled)
        CameraQuickControl.TIMER -> choice(
            Icons.Rounded.Timer,
            if (state.timerSeconds == 0) onOff(false) else "${state.timerSeconds}s",
            state.timerSeconds > 0
        )
        CameraQuickControl.EXPOSURE -> choice(
            Icons.Rounded.Exposure,
            if (state.exposureSteps > 0) "+${state.exposureSteps}" else "${state.exposureSteps}",
            state.exposureSteps != 0
        )
        CameraQuickControl.RATIO -> choice(Icons.Rounded.AspectRatio, state.aspectRatio.label)
        CameraQuickControl.RESOLUTION -> choice(
            Icons.Rounded.PhotoSizeSelectLarge,
            text(state.resolutionTier.labelId, state.resolutionTier.labelEn)
        )
        CameraQuickControl.GRID -> toggle(Icons.Rounded.GridOn, state.showGrid)
        CameraQuickControl.LEVEL -> toggle(Icons.Rounded.Straighten, state.showLevel)
        CameraQuickControl.FOCUS_LOCK ->
            toggle(if (state.aeAfLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, state.aeAfLocked)
        CameraQuickControl.FORMAT -> choice(Icons.Rounded.HighQuality, state.photoFormat.label)
        CameraQuickControl.FRAME_RATE -> choice(Icons.Rounded.Speed, "${state.frameRateFps} fps")
        CameraQuickControl.ZOOM_CURVE -> choice(
            Icons.Rounded.AutoFixHigh,
            text(state.zoomCurve.labelId, state.zoomCurve.labelEn)
        )
    }
}

private enum class TrayPage(val labelId: String, val labelEn: String) {
    HOME("Kontrol", "Controls"),
    FLASH("Flash", "Flash"),
    LIVE("Live", "Live"),
    RATIO("Rasio", "Ratio"),
    HDR("HDR", "HDR"),
    EXPOSURE("Eksposur", "Exposure"),
    GUIDE("Panduan", "Guides"),
    TOOLS("Alat", "Tools"),
    SETTINGS("Pengaturan", "Settings"),
    QUALITY("Kualitas", "Quality"),
    ABOUT("Tentang", "About"),
    STABILIZER("Stabilisasi", "Stabilizer"),
    WATERMARK("Watermark", "Watermark"),
    LIQUID("Liquid Glass", "Liquid Glass"),
    STYLE("Gaya", "Style")
}

/** Panel kontrol: grid tombol bulat, tiap tombol membuka halaman pengaturannya sendiri. */
@Composable
fun CameraControlsTraySheet(
    state: CameraUiState,
    isIndonesian: Boolean,
    reduceBlur: Boolean,
    onControlClick: (CameraQuickControl) -> Unit,
    startAtStabilizer: Boolean,
    onStabilizerModeChange: (StabilizerMode) -> Unit,
    onToggleCrosshair: () -> Unit,
    onToggleHud: () -> Unit,
    onTogglePeaking: () -> Unit,
    onCustomZoomChange: (Float, Float) -> Unit,
    onZoomSpeedChange: (Int) -> Unit = {},
    onTestZoom: () -> Unit = {},
    onStylePaletteChange: (Float) -> Unit = {},
    onGlassClarityChange: (Float) -> Unit = {},
    onWatermarkScaleChange: (Float) -> Unit = {},
    onColorStyleChange: (Float, Float) -> Unit = { _, _ -> },
    onEisSessionChange: (Int) -> Unit,
    onToggleLiveStab: () -> Unit,
    onScreenFlashChange: (Int) -> Unit,
    onToggleNoise: () -> Unit,
    onToggleGlass: () -> Unit,
    onExportConfig: () -> Unit,
    onImportConfig: () -> Unit,
    onVideoSizeChange: (Int) -> Unit,
    onToggleMirrorFront: () -> Unit,
    onToggleShutterHaptic: () -> Unit,
    onAntibandingChange: (Int) -> Unit,
    onFlashPulseChange: (Int) -> Unit,
    onFlashBlinksChange: (Int) -> Unit,
    onToggleHistogram: () -> Unit,
    onWatermarkChange: (WatermarkStyle) -> Unit,
    onFlashModeChange: (CameraFlashMode) -> Unit,
    onTimerChange: (Int) -> Unit,
    onAspectRatioChange: (CameraAspectRatio) -> Unit,
    onZoomCurveChange: (ZoomCurve) -> Unit,
    onExposureStepsChange: (Int) -> Unit,
    onExtensionModeChange: (CameraExtensionMode) -> Unit,
    onSaveModeChange: (CameraSaveMode) -> Unit,
    onToggleVolumeShutter: () -> Unit,
    onToggleLivePhotoAudio: () -> Unit,
    onLivePhotoDurationChange: (Int) -> Unit,
    onLivePhotoQualityChange: (LivePhotoQuality) -> Unit,
    onToggleLivePhotoSaveAsLive: () -> Unit,
    onToggleLivePhotoBatterySaver: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun text(id: String, en: String) = if (isIndonesian) id else en
    fun visual(control: CameraQuickControl) = resolveControlVisual(control, state, isIndonesian)
    val page = remember { mutableStateOf(if (startAtStabilizer) TrayPage.STABILIZER else TrayPage.HOME) }
    val current = page.value
    val isVideo = state.captureMode == CameraCaptureMode.VIDEO

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().clickable(onClick = onDismiss))
        val fullPage = page.value == TrayPage.SETTINGS
        Surface(
            shape = RoundedCornerShape(if (fullPage) 0.dp else 30.dp),
            color = if (fullPage) Color.Black else if (state.glassPanel && !reduceBlur) Color(0xFF121318).copy(alpha = 0.85f - state.glassClarity * 0.6f) else IosSheetLite,
            border = if (state.glassPanel) BorderStroke(1.2.dp, liquidEdge) else BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = (if (fullPage) {
                Modifier.fillMaxSize()
            } else {
                Modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth().heightIn(max = 540.dp)
            }).testTag("camera_controls_tray")
        ) {
            Column(
                modifier = Modifier
                    .background(if (state.glassPanel && !reduceBlur) liquidSheen else androidx.compose.ui.graphics.SolidColor(Color.Transparent))
                    .then(if (fullPage) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (current != TrayPage.HOME) {
                    Box(Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { page.value = TrayPage.HOME },
                            shape = CircleShape,
                            color = IosCardSurface,
                            modifier = Modifier.size(40.dp).align(Alignment.CenterStart)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, text("Kembali", "Back"), tint = Color.White)
                            }
                        }
                        Text(
                            text(current.labelId, current.labelEn).uppercase(),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                val context = androidx.compose.ui.platform.LocalContext.current
                when (current) {
                    TrayPage.HOME -> {
                        fun entry(target: TrayPage, icon: ImageVector, active: Boolean = false) =
                            TrayEntry(text(target.labelId, target.labelEn), icon, active) { page.value = target }
                        fun direct(control: CameraQuickControl) = visual(control).let {
                            TrayEntry(it.label, it.icon, it.isActive) { onControlClick(control) }
                        }
                        fun soon(label: String, icon: ImageVector) = TrayEntry(label, icon, false) {
                            android.widget.Toast.makeText(context, "$label belum tersedia", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        val entries = buildList {
                            val flash = visual(CameraQuickControl.FLASH)
                            add(entry(TrayPage.FLASH, flash.icon, flash.isActive))
                            if (isVideo) {
                                val stabilizer = visual(CameraQuickControl.STABILIZER)
                                add(TrayEntry(text("Stabilisasi", "Stabilizer"), stabilizer.icon, stabilizer.isActive) {
                                    page.value = TrayPage.STABILIZER
                                })
                            }
                            if (!isVideo) add(entry(TrayPage.LIVE, if (state.isLivePhotoEnabled) Icons.Rounded.MotionPhotosOn else Icons.Rounded.MotionPhotosOff, state.isLivePhotoEnabled))
                            add(entry(TrayPage.RATIO, Icons.Rounded.AspectRatio).also {
                                it.corners = true
                                it.badge = when (val ratio = state.aspectRatio.label) {
                                    "4:3" -> "3:4"
                                    "16:9" -> "9:16"
                                    else -> ratio
                                }
                            })
                            if (!isVideo) add(entry(TrayPage.HDR, Icons.Rounded.HdrOn, state.extensionMode != CameraExtensionMode.OFF).also {
                                it.badge = "HDR"
                                it.slashed = state.extensionMode == CameraExtensionMode.OFF
                            })
                            if (isVideo) add(entry(TrayPage.QUALITY, Icons.Rounded.HighQuality))
                            add(entry(TrayPage.EXPOSURE, Icons.Rounded.Exposure, state.exposureSteps != 0))
                            add(entry(TrayPage.GUIDE, if (state.showGrid || state.showLevel) Icons.Rounded.GridOn else Icons.Rounded.GridOff, state.showGrid || state.showLevel))
                            if (!isVideo) {
                                add(TrayEntry("Gaya", Icons.Rounded.Apps, state.styleTone != 0f || state.styleWarm != 0f) { page.value = TrayPage.STYLE })
                                val filter = visual(CameraQuickControl.COLOR_FILTER)
                                add(TrayEntry("Filter / LCH", filter.icon, filter.isActive) { onControlClick(CameraQuickControl.COLOR_FILTER) })
                                add(TrayEntry("Liquid Glass", filter.icon, state.glassPanel) { page.value = TrayPage.LIQUID })
                            }
                            add(entry(TrayPage.TOOLS, Icons.Rounded.AutoFixHigh))
                            if (!isVideo) add(entry(TrayPage.WATERMARK, Icons.Rounded.BrandingWatermark, state.watermarkStyle != WatermarkStyle.OFF))
                            add(entry(TrayPage.SETTINGS, Icons.Rounded.Settings))
                            if (!isVideo) {
                                val resolution = visual(CameraQuickControl.RESOLUTION)
                                add(TrayEntry("Full Res", resolution.icon, resolution.isActive) { onControlClick(CameraQuickControl.RESOLUTION) }.also { it.badge = "12MP" })
                            }
                            add(entry(TrayPage.ABOUT, Icons.Rounded.Info))
                        }
                        TrayGrid(entries)
                    }
                    TrayPage.FLASH -> {
                        TrayValue(visual(CameraQuickControl.FLASH).value)
                        val modes = if (isVideo) {
                            listOf(CameraFlashMode.OFF, CameraFlashMode.TORCH)
                        } else {
                            CameraFlashMode.entries.toList()
                        }
                        TrayGlyphs(modes, state.flashMode, onFlashModeChange, { it.name }) {
                            when (it) {
                                CameraFlashMode.OFF -> Icons.Rounded.FlashOff
                                CameraFlashMode.AUTO -> Icons.Rounded.FlashAuto
                                CameraFlashMode.ON -> Icons.Rounded.FlashOn
                                CameraFlashMode.TORCH -> Icons.Rounded.FlashlightOn
                            }
                        }
                        Text("TIMER", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        TrayGlyphs(listOf(0, 3, 5, 10), state.timerSeconds, onTimerChange, { "${it}s" }) {
                            if (it == 0) Icons.Rounded.TimerOff else null
                        }
                        if (!isVideo) {
                            TrayOptions(
                                title = text("Flash layar (kamera depan)", "Screen flash (front)"),
                                options = listOf(0 to text("Mati", "Off"), 1 to text("Putih", "White"), 2 to text("Hangat", "Warm")),
                                selected = state.screenFlash,
                                onSelect = onScreenFlashChange
                            )
                        }
                        if (!isVideo) {
                            Text(
                                text("Durasi Flash", "Flash duration") + " · " +
                                    if (state.flashPulseMs == 0) text("Biasa", "Normal") else "${state.flashPulseMs} ms",
                                color = Color.White, fontSize = 12.sp
                            )
                            Slider(
                                value = state.flashPulseMs.toFloat(),
                                onValueChange = { onFlashPulseChange((it / 100f).roundToInt() * 100) },
                                valueRange = 0f..2000f,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = LiveGold)
                            )
                            if (state.flashPulseMs > 0) {
                                TrayOptions(
                                    title = text("Kedip", "Blink"),
                                    options = listOf(1 to "1×", 2 to "2×"),
                                    selected = state.flashBlinks,
                                    onSelect = onFlashBlinksChange
                                )
                            }
                        }
                    }
                    TrayPage.LIVE -> {
                        TrayValue(visual(CameraQuickControl.LIVE_PHOTO).value)
                        TrayToggle(text("Stabilisasi Live (gyro)", "Live stabilization (gyro)"), state.liveStabilization, isIndonesian, onToggleLiveStab)
                        TrayGlyphs(
                            listOf(true, false), state.isLivePhotoEnabled,
                            { if (it != state.isLivePhotoEnabled) onControlClick(CameraQuickControl.LIVE_PHOTO) },
                            { if (it) "Live" else "Off" }
                        ) { if (it) Icons.Rounded.MotionPhotosOn else Icons.Rounded.MotionPhotosOff }
                        Text(
                            text("Durasi Klip", "Clip length") + ": ${state.livePhotoDurationSec}.0 d",
                            color = Color.White, fontSize = 12.sp
                        )
                        Slider(
                            value = state.livePhotoDurationSec.toFloat(),
                            onValueChange = { onLivePhotoDurationChange(it.roundToInt()) },
                            valueRange = 2f..4f,
                            steps = 1,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = LiveGold)
                        )
                        TrayOptions(
                            title = text("Kualitas", "Quality"),
                            options = LivePhotoQuality.entries.map { it to text(it.labelId, it.labelEn) },
                            selected = state.livePhotoQuality,
                            onSelect = onLivePhotoQualityChange
                        )
                        TrayToggle(text("Rekam suara", "Record audio"), state.livePhotoAudioEnabled, isIndonesian, onToggleLivePhotoAudio)
                        TrayToggle(text("Simpan sebagai Live", "Save as Live"), state.livePhotoSaveAsLive, isIndonesian, onToggleLivePhotoSaveAsLive)
                        TrayToggle(text("Hemat baterai", "Battery saver"), state.livePhotoBatterySaver, isIndonesian, onToggleLivePhotoBatterySaver)
                    }
                    TrayPage.RATIO -> {
                        TrayValue(state.aspectRatio.label)
                        TrayGlyphs(CameraAspectRatio.entries.toList(), state.aspectRatio, onAspectRatioChange, { it.label }) { null }
                    }
                    TrayPage.HDR -> {
                        TrayValue(text(state.extensionMode.labelId, state.extensionMode.labelEn))
                        TrayGlyphs(
                            CameraExtensionMode.entries.toList(), state.extensionMode, onExtensionModeChange,
                            { text(it.labelId, it.labelEn) }
                        ) {
                            when (it) {
                                CameraExtensionMode.OFF -> Icons.Rounded.HdrOff
                                CameraExtensionMode.HDR -> Icons.Rounded.HdrOn
                                CameraExtensionMode.NIGHT -> Icons.Rounded.NightsStay
                                else -> null
                            }
                        }
                    }
                    TrayPage.EXPOSURE -> {
                        TrayValue(visual(CameraQuickControl.EXPOSURE).value)
                        val range = state.selectedLens?.aeCompensationRange
                        if (range != null && range.lower < range.upper) {
                            Slider(
                                value = state.exposureSteps.toFloat(),
                                onValueChange = { onExposureStepsChange(it.roundToInt()) },
                                valueRange = range.lower.toFloat()..range.upper.toFloat(),
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = LiveGold)
                            )
                            Text(
                                "RESET", color = LiveGold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onExposureStepsChange(0) }.padding(10.dp)
                            )
                        } else {
                            Text(text("Tidak didukung lensa ini", "Unsupported on this lens"), color = Color.White, fontSize = 12.sp)
                        }
                    }
                    TrayPage.WATERMARK -> {
                        TrayValue(text(state.watermarkStyle.labelId, state.watermarkStyle.labelEn))
                        WatermarkCards(state.watermarkStyle, isIndonesian, onWatermarkChange)
                        Text(
                            text("UKURAN", "SIZE") + "  ${(state.watermarkScale * 100).roundToInt()}%",
                            color = Color.White, fontSize = 12.sp
                        )
                        Slider(
                            value = state.watermarkScale,
                            onValueChange = onWatermarkScaleChange,
                            valueRange = 0.6f..1.6f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = LiveGold)
                        )
                    }
                    TrayPage.GUIDE -> {
                        TrayValue(if (state.showGrid) "Grid" else text("Mati", "Off"))
                        TrayGlyphs(
                            listOf(false, true), state.showGrid,
                            { if (it != state.showGrid) onControlClick(CameraQuickControl.GRID) },
                            { if (it) "Grid" else "Off" }
                        ) { if (it) Icons.Rounded.GridOn else Icons.Rounded.GridOff }
                        TrayGrid(
                            listOf(CameraQuickControl.LEVEL, CameraQuickControl.FOCUS_LOCK).map { control ->
                                val item = visual(control)
                                TrayEntry(item.label, item.icon, item.isActive) { onControlClick(control) }
                            } + TrayEntry("Crosshair", Icons.Rounded.Add, state.showCrosshair, onToggleCrosshair) +
                                TrayEntry("Fokus Peaking", Icons.Rounded.AutoFixHigh, state.focusPeaking, onTogglePeaking)
                        )
                    }
                    TrayPage.STYLE -> {
                        TrayValue("TONA ${(state.styleTone * 100).roundToInt()}   WARNA ${(state.styleWarm * 100).roundToInt()}")
                        // Preset gaya, geser menyamping
                        TrayOptions(
                            title = "",
                            options = listOf(
                                Triple(0f, 0f, 1f) to "STANDAR",
                                Triple(0.1f, 0f, 0f) to "MONO",
                                Triple(0.05f, 0.5f, 1f) to "HANGAT",
                                Triple(0f, -0.5f, 1f) to "SEJUK",
                                Triple(0.15f, 0.15f, 1f) to "CERAH",
                                Triple(-0.2f, 0.2f, 0.75f) to "SINEMA"
                            ),
                            selected = Triple(state.styleTone, state.styleWarm, state.stylePalette),
                            onSelect = { (tone, warm, palette) ->
                                onColorStyleChange(tone, warm)
                                onStylePaletteChange(palette)
                            }
                        )
                        StylePad(state.styleTone, state.styleWarm, onColorStyleChange)
                        Text("PALET ${(state.stylePalette * 100).roundToInt()}", color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = state.stylePalette,
                            onValueChange = onStylePaletteChange,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White)
                        )
                        Text(
                            "↺ Reset", color = LiveGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(CircleShape).clickable { onColorStyleChange(0f, 0f); onStylePaletteChange(1f) }.padding(12.dp)
                        )
                    }
                    TrayPage.LIQUID -> {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(Color(0xFF5B9BDC), Color(0xFFE6E3D2), Color(0xFF2F6AA8))
                                    )
                                )
                                .padding(14.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (state.glassPanel) Color(0x66555A66) else Color(0xFF2A2C33))
                                    .border(1.dp, liquidEdge, CircleShape)
                                    .padding(horizontal = 22.dp, vertical = 10.dp)
                            ) {
                                listOf("VIDEO", "PHOTO", "PRO").forEach {
                                    Text(it, color = if (it == "PHOTO") LiveGold else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Slider(
                            value = state.glassClarity,
                            onValueChange = onGlassClarityChange,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = LiveGold)
                        )
                        Text(
                            text("Kejernihan", "Clarity") + " ${(state.glassClarity * 100).roundToInt()}%",
                            color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp
                        )
                        TrayOptions(
                            title = "",
                            options = listOf(true to "Liquid Glass", false to text("Mati", "Off")),
                            selected = state.glassPanel,
                            onSelect = { if (it != state.glassPanel) onToggleGlass() }
                        )
                    }
                    TrayPage.TOOLS -> {
                        TrayOptions(
                            title = text("Kurva zoom", "Zoom curve"),
                            options = ZoomCurve.entries.map { it to text(it.labelId, it.labelEn) },
                            selected = state.zoomCurve,
                            onSelect = onZoomCurveChange
                        )
                        if (state.zoomCurve == ZoomCurve.CUSTOM) {
                            ZoomCurveEditor(state.zoomY1, state.zoomY2, onCustomZoomChange)
                        }
                        // Preset kurva + tombol uji
                        TrayOptions(
                            title = "",
                            options = listOf(
                                (0.333f to 0.667f) to "Linear",
                                (0f to 0.35f) to text("Awal Lambat", "Slow start"),
                                (0.65f to 1f) to text("Akhir Lambat", "Slow end"),
                                (0f to 1f) to text("Halus Ganda", "Ease both")
                            ),
                            selected = state.zoomY1 to state.zoomY2,
                            onSelect = {
                                onZoomCurveChange(ZoomCurve.CUSTOM)
                                onCustomZoomChange(it.first, it.second)
                            }
                        )
                        Text(
                            "▶▶ " + text("Tes", "Test"), color = LiveGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(CircleShape).clickable(onClick = onTestZoom).padding(12.dp)
                        )
                        Text("Speed · ${state.zoomSpeedMs} ms / 2×", color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = state.zoomSpeedMs.toFloat(),
                            onValueChange = { onZoomSpeedChange(it.roundToInt()) },
                            valueRange = 200f..1500f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = LiveGold)
                        )
                        val shareContext = androidx.compose.ui.platform.LocalContext.current
                        fun share(title: String, body: String) {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(android.content.Intent.EXTRA_SUBJECT, title)
                                .putExtra(android.content.Intent.EXTRA_TEXT, body)
                            runCatching { shareContext.startActivity(android.content.Intent.createChooser(send, title)) }
                        }
                        TrayOptions(
                            title = "",
                            options = listOf(0 to text("Laporan  ›", "Report  ›"), 1 to text("Bagikan Log  ›", "Share log  ›")),
                            selected = -1,
                            onSelect = { choice ->
                                val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, " +
                                    "Android ${android.os.Build.VERSION.RELEASE}"
                                if (choice == 0) {
                                    share("Laporan LutStudio", "$device\nRasio ${state.aspectRatio.label}, zoom ${state.currentZoomRatio}x")
                                } else {
                                    // Hanya log milik aplikasi ini yang bisa dibaca.
                                    val log = runCatching {
                                        ProcessBuilder("logcat", "-d", "-t", "300").start()
                                            .inputStream.bufferedReader().use { it.readText() }
                                    }.getOrDefault("Log tidak tersedia")
                                    share("Log LutStudio", "$device\n\n$log")
                                }
                            }
                        )
                        TrayToggle("Histogram", state.showHistogram, isIndonesian, onToggleHistogram)
                        TrayToggle("HUD", state.showHud, isIndonesian, onToggleHud)
                    }
                    TrayPage.STABILIZER -> {
                        TrayValue(text(state.stabilizerMode.labelId, state.stabilizerMode.labelEn))
                        val selected = state.stabilizerMode
                        fun mode(value: StabilizerMode, label: String, icon: ImageVector) =
                            TrayEntry(label, icon, selected == value) { onStabilizerModeChange(value) }
                        TrayGrid(
                            listOf(
                                mode(StabilizerMode.STANDARD, "EIS", Icons.Rounded.VideoStable),
                                mode(StabilizerMode.SUPER, "Super", Icons.Rounded.AutoAwesome),
                                mode(StabilizerMode.GYRO, text("Halus", "Smooth"), Icons.Rounded.Speed),
                                TrayEntry("Horizon", Icons.Rounded.Straighten, selected.isHorizonLock) {
                                    onStabilizerModeChange(StabilizerMode.HORIZON_45)
                                },
                                mode(StabilizerMode.OFF, text("Mati", "Off"), Icons.Rounded.Close)
                            )
                        )
                        TrayOptions(
                            title = text("ID sesi EIS (eksperimen)", "EIS session ID (experimental)"),
                            options = listOf(0 to "Std", 0x8004 to "0x8004", 0x8021 to "0x8021", 0xF004 to "0xF004"),
                            selected = state.eisSessionType,
                            onSelect = onEisSessionChange
                        )
                        if (selected.isHorizonLock) {
                            TrayOptions(
                                title = "Horizon",
                                options = listOf(
                                    StabilizerMode.HORIZON_45 to "Level ±45°",
                                    StabilizerMode.HORIZON_360 to text("Kunci 360°", "360° Lock")
                                ),
                                selected = selected,
                                onSelect = onStabilizerModeChange
                            )
                            Text(
                                text("Gambar di-crop besar agar horizon tetap lurus.", "Heavy crop keeps the horizon level."),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp
                            )
                        }
                    }
                    TrayPage.QUALITY -> {
                        TrayValue("${state.videoShortSide}p · ${state.frameRateFps} fps")
                        TrayOptions(
                            title = text("Ukuran rekaman", "Recording size"),
                            options = listOf(720 to "720p", 1080 to "1080p"),
                            selected = state.videoShortSide,
                            onSelect = onVideoSizeChange
                        )
                        TrayOptions(
                            title = "FPS",
                            options = listOf(30 to "30", 60 to "60"),
                            selected = state.frameRateFps,
                            onSelect = { if (it != state.frameRateFps) onControlClick(CameraQuickControl.FRAME_RATE) }
                        )
                    }
                    TrayPage.ABOUT -> {
                        val context = LocalContext.current
                        val version = remember {
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
                        }
                        TrayValue(context.applicationInfo.loadLabel(context.packageManager).toString())
                        Text(text("Versi $version", "Version $version"), color = Color.White, fontSize = 13.sp)
                    }
                    TrayPage.SETTINGS -> {
                        TrayOptions(
                            title = text("Anti kedip", "Anti-banding"),
                            options = listOf(3 to "Auto", 1 to "50 Hz", 2 to "60 Hz"),
                            selected = state.antibandingMode,
                            onSelect = onAntibandingChange
                        )
                        TrayToggle(text("Cermin kamera depan", "Mirror front camera"), state.mirrorFrontCamera, isIndonesian, onToggleMirrorFront)
                        TrayToggle(text("Getaran shutter", "Shutter haptic"), state.shutterHaptic, isIndonesian, onToggleShutterHaptic)
                        TrayToggle(text("Peredam bising mic", "Mic noise suppression"), state.noiseSuppression, isIndonesian, onToggleNoise)
                        TrayToggle(text("Panel kaca transparan", "Glass panel"), state.glassPanel, isIndonesian, onToggleGlass)
                        TrayOptions(
                            title = "Config",
                            options = listOf(1 to text("Ekspor", "Export"), 2 to text("Impor", "Import")),
                            selected = 0,
                            onSelect = { if (it == 1) onExportConfig() else onImportConfig() }
                        )
                        TrayOptions(
                            title = text("Simpan", "Save"),
                            options = listOf(
                                CameraSaveMode.LUT_AND_ORIGINAL to text("LUT + Asli", "LUT + Original"),
                                CameraSaveMode.LUT_ONLY to text("LUT saja", "LUT only"),
                                CameraSaveMode.ORIGINAL_ONLY to text("Asli saja", "Original only")
                            ),
                            selected = state.saveMode,
                            onSelect = onSaveModeChange
                        )
                        TrayToggle(text("Tombol volume sebagai shutter", "Volume button shutter"), state.volumeShutterEnabled, isIndonesian, onToggleVolumeShutter)
                        TrayOptions(
                            title = "Format",
                            options = CameraPhotoFormat.entries.map { it to it.label },
                            selected = state.photoFormat,
                            onSelect = { if (it != state.photoFormat) onControlClick(CameraQuickControl.FORMAT) }
                        )
                    }
                }
            }
        }
    }
}

private class TrayEntry(
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val onClick: () -> Unit
) {
    var badge: String? = null      // teks pengganti ikon, mis. "HDR" atau "3:4"
    var corners: Boolean = false   // bingkai sudut (Rasio), bukan kotak penuh
    var slashed: Boolean = false   // dicoret saat mati
}

@Composable
private fun TrayBadge(entry: TrayEntry, badge: String) {
    val tint = if (entry.active) LiveGold else Color.White
    androidx.compose.foundation.Canvas(Modifier.size(28.dp)) {
        val line = 1.8.dp.toPx()
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(line, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        fun at(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(size.width * x, size.height * y)
        if (entry.corners) {
            for (x in listOf(0.08f, 0.92f)) for (y in listOf(0.08f, 0.92f)) {
                drawLine(tint, at(x, y), at(if (x < 0.5f) x + 0.22f else x - 0.22f, y), line, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(tint, at(x, y), at(x, if (y < 0.5f) y + 0.22f else y - 0.22f), line, androidx.compose.ui.graphics.StrokeCap.Round)
            }
        } else {
            drawRoundRect(
                tint,
                topLeft = at(0.02f, 0.18f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.96f, size.height * 0.64f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                style = stroke
            )
        }
    }
    Text(badge, color = tint, fontSize = 8.sp, lineHeight = 9.sp, fontWeight = FontWeight.Black, maxLines = 1)
    if (entry.slashed) {
        androidx.compose.foundation.Canvas(Modifier.size(28.dp)) {
            drawLine(
                tint,
                androidx.compose.ui.geometry.Offset(size.width * 0.1f, size.height * 0.05f),
                androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.95f),
                2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

@Composable
private fun TrayGrid(entries: List<TrayEntry>) {
    entries.chunked(3).forEach { rowEntries ->
        Row(modifier = Modifier.fillMaxWidth()) {
            rowEntries.forEach { entry ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = entry.onClick,
                        shape = CircleShape,
                        color = Color(0x66101116),
                        border = BorderStroke(1.dp, liquidEdge),
                        modifier = Modifier.size(52.dp).testTag("tray_${entry.label}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val badge = entry.badge
                            if (badge != null) {
                                TrayBadge(entry, badge)
                            } else {
                                Icon(entry.icon, entry.label, tint = if (entry.active) LiveGold else Color.White, modifier = Modifier.size(25.dp))
                            }
                        }
                    }
                    Text(entry.label.uppercase(), color = if (entry.active) LiveGold else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            repeat(3 - rowEntries.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun TrayValue(value: String) {
    Text(value, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun <T> TrayOptions(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title.isNotEmpty()) Text(title.uppercase(), color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = if (options.size <= 3) Modifier.fillMaxWidth() else Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, label) ->
                Surface(
                    onClick = { onSelect(value) },
                    shape = CircleShape,
                    color = if (value == selected) Color(0x332A3A66) else Color(0x66101116),
                    modifier = if (options.size <= 3) Modifier.weight(1f) else Modifier,
                    border = BorderStroke(1.dp, liquidEdge)
                ) {
                    Text(
                        label,
                        color = if (value == selected) LiveGold else Color.White,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrayToggle(title: String, checked: Boolean, isIndonesian: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(IosCardSurface)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 13.sp)
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = null,
            colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759), checkedThumbColor = Color.White)
        )
    }
}

/** Tepi dan kilau bergaya liquid glass (tanpa blur latar, karena preview kamera memakai GL surface). */
private val liquidEdge = androidx.compose.ui.graphics.Brush.linearGradient(
    listOf(Color(0x80FFFFFF), Color(0x14FFFFFF), Color(0x0AFFFFFF), Color(0x40FFFFFF))
)
private val liquidSheen = androidx.compose.ui.graphics.Brush.verticalGradient(
    listOf(Color(0x24FFFFFF), Color(0x08FFFFFF), Color(0x00FFFFFF))
)

/** Deretan ikon pilihan; yang aktif berwarna kuning. Tanpa ikon, label ditampilkan dalam bingkai. */
@Composable
private fun <T> TrayGlyphs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    icon: (T) -> ImageVector?
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        options.forEach { value ->
            val tint = if (value == selected) LiveGold else Color.White
            val glyph = icon(value)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable { onSelect(value) }
            ) {
                if (glyph != null) {
                    Icon(glyph, label(value), tint = tint, modifier = Modifier.size(28.dp))
                } else {
                    Text(
                        label(value), color = tint, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier
                            .border(1.8.dp, tint, RoundedCornerShape(7.dp))
                            .padding(horizontal = 5.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/** Kurva zoom kustom: geser setengah kiri untuk titik awal, setengah kanan untuk titik akhir. */
@Composable
private fun ZoomCurveEditor(y1: Float, y2: Float, onChange: (Float, Float) -> Unit) {
    val start by androidx.compose.runtime.rememberUpdatedState(y1)
    val end by androidx.compose.runtime.rememberUpdatedState(y2)
    var editingStart by remember { androidx.compose.runtime.mutableStateOf(true) }
    androidx.compose.foundation.Canvas(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x22FFFFFF))
            .pointerInput(Unit) {
                detectDragGestures(onDragStart = { editingStart = it.x < size.width / 2 }) { change, _ ->
                    change.consume()
                    val pad = 14.dp.toPx()
                    val unit = (size.height - 2 * pad) / 1.6f
                    val value = ((size.height - pad - change.position.y) / unit - 0.3f).coerceIn(-0.3f, 1.3f)
                    if (editingStart) onChange(value, end) else onChange(start, value)
                }
            }
    ) {
        val pad = 14.dp.toPx()
        val unit = (size.height - 2 * pad) / 1.6f
        fun y(v: Float) = size.height - pad - (v + 0.3f) * unit
        val right = size.width - pad
        val curve = androidx.compose.ui.graphics.Path().apply {
            moveTo(pad, y(0f))
            cubicTo(pad, y(y1), right, y(y2), right, y(1f))
        }
        drawLine(
            Color.White.copy(alpha = 0.4f),
            androidx.compose.ui.geometry.Offset(pad, y(0f)),
            androidx.compose.ui.geometry.Offset(right, y(1f)),
            strokeWidth = 1.dp.toPx()
        )
        drawPath(curve, LiveGold, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        drawCircle(Color.White, 9.dp.toPx(), androidx.compose.ui.geometry.Offset(pad, y(y1)))
        drawCircle(Color.White, 9.dp.toPx(), androidx.compose.ui.geometry.Offset(right, y(y2)))
    }
}

/** Kartu watermark dengan contoh asli hasil [PhotoWatermark.render]. */
@Composable
private fun WatermarkCards(
    selected: WatermarkStyle,
    isIndonesian: Boolean,
    onSelect: (WatermarkStyle) -> Unit
) {
    val sample = remember {
        android.graphics.Bitmap.createBitmap(160, 200, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
            val paint = android.graphics.Paint()
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, 0f, 200f, 0xFF41566E.toInt(), 0xFF9A6E4C.toInt(), android.graphics.Shader.TileMode.CLAMP
            )
            android.graphics.Canvas(bitmap).drawRect(0f, 0f, 160f, 200f, paint)
        }
    }
    WatermarkStyle.entries.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { style ->
                val preview by androidx.compose.runtime.produceState(sample.asImageBitmap(), style) {
                    value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        (PhotoWatermark.render(sample, style) ?: sample).asImageBitmap()
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).clickable { onSelect(style) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = preview,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .border(
                                2.dp,
                                if (style == selected) LiveGold else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(3.dp)
                    )
                    Text(
                        if (isIndonesian) style.labelId else style.labelEn,
                        color = if (style == selected) LiveGold else Color.White,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Pad titik-titik: kiri/kanan = sejuk/hangat, atas/bawah = terang/gelap. */
@Composable
private fun StylePad(tone: Float, warm: Float, onChange: (Float, Float) -> Unit) {
    fun send(x: Float, y: Float, width: Int, height: Int) =
        onChange((1f - 2f * y / height).coerceIn(-1f, 1f), (2f * x / width - 1f).coerceIn(-1f, 1f))
    androidx.compose.foundation.Canvas(
        Modifier
            .size(150.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Color(0xFF8D929C), Color(0xFF8A8580), Color(0xFF111418))
                )
            )
            .border(1.dp, liquidEdge, RoundedCornerShape(28.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    send(change.position.x, change.position.y, size.width, size.height)
                }
            }
    ) {
        for (column in 1..8) for (row in 1..8) {
            drawCircle(
                Color.White.copy(alpha = 0.55f), 1.5.dp.toPx(),
                androidx.compose.ui.geometry.Offset(size.width * column / 9f, size.height * row / 9f)
            )
        }
        drawCircle(
            Color.White, 10.dp.toPx(),
            androidx.compose.ui.geometry.Offset(size.width * (warm + 1f) / 2f, size.height * (1f - tone) / 2f)
        )
    }
}
