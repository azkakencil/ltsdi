package com.example.ui.camera

import com.example.camera.MicOptions
import com.example.camera.CustomZoomCurve
import com.example.camera.WatermarkStyle
import com.example.camera.StabilizerMode
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraMetadata
import android.os.Build
import android.util.Size
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.ZoomCurve
import com.example.camera.CameraAspectRatio
import com.example.camera.CameraCaptureMode
import com.example.camera.CameraExtensionMode
import com.example.camera.CameraFlashMode
import com.example.camera.CameraGalleryItem
import com.example.camera.CameraGalleryRepository
import com.example.camera.CameraLensDetector
import com.example.camera.CameraLutFilterTab
import com.example.camera.CameraMediaSaver
import com.example.camera.CameraPhotoFormat
import com.example.camera.CameraQuickControl
import com.example.camera.CameraResolutionTier
import com.example.camera.CameraSaveMode
import com.example.camera.CameraUiState
import com.example.camera.LivePhotoQuality
import com.example.camera.LivePhotoStatus
import com.example.camera.PhysicalLensInfo
import com.example.camera.ZoomPresetOption
import com.example.domain.lut.CubeLut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        CameraUiState(
            topBarControls = loadSavedTopBarControls(),
            livePhotoDurationSec = prefs.getInt(KEY_LIVE_DURATION, 3).coerceIn(2, 4),
            livePhotoAudioEnabled = prefs.getBoolean(KEY_LIVE_AUDIO, true),
            livePhotoQuality = runCatching {
                LivePhotoQuality.valueOf(prefs.getString(KEY_LIVE_QUALITY, LivePhotoQuality.HIGH.name) ?: LivePhotoQuality.HIGH.name)
            }.getOrDefault(LivePhotoQuality.HIGH),
            livePhotoSaveAsLive = prefs.getBoolean(KEY_LIVE_SAVE_AS_LIVE, true),
            livePhotoBatterySaver = prefs.getBoolean(KEY_LIVE_BATTERY_SAVER, false),
            zoomSpeedMs = prefs.getInt("zoom_speed_ms", 600),
            watermarkScale = prefs.getFloat("watermark_scale", 1f).also { com.example.camera.PhotoWatermark.scale = it },
            stylePalette = prefs.getFloat("style_palette", 1f).also { com.example.camera.ColorStyle.fade = 1f - it },
            glassClarity = prefs.getFloat("glass_clarity", 0.5f),
            styleTone = prefs.getFloat("style_tone", 0f).also { com.example.camera.ColorStyle.tone = it },
            styleWarm = prefs.getFloat("style_warm", 0f).also { com.example.camera.ColorStyle.warm = it },
            zoomCurve = com.example.camera.ZoomCurve.values()
                .firstOrNull { it.name == prefs.getString("zoom_curve", null) }
                ?: com.example.camera.ZoomCurve.SMOOTH
        ).let(::restoreSettings)
    )
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _rollDegrees = MutableStateFlow(0f)
    val rollDegrees: StateFlow<Float> = _rollDegrees.asStateFlow()

    private val _galleryItems = MutableStateFlow<List<CameraGalleryItem>>(emptyList())
    val galleryItems: StateFlow<List<CameraGalleryItem>> = _galleryItems.asStateFlow()

    private var timerJob: Job? = null
    private var recordingTickerJob: Job? = null
    private var focusHideJob: Job? = null
    private var toastJob: Job? = null
    private var crossfadeJob: Job? = null
    private var flyAnimJob: Job? = null
    private var pendingLiveExpectedPath: String? = null
    private var pendingLiveStillUris: List<android.net.Uri>? = null
    private var pendingLiveRecordedFile: File? = null
    private var pendingLiveClipSuccess: Boolean = false
    private var pendingLiveKeyOffsetMs: Long = 1500L
    private var liveSavedResetJob: Job? = null

    init {
        refreshGalleryItems()
        viewModelScope.launch {
            var last: List<Any>? = null
            _uiState.collect { state ->
                val now = listOf<Any>(
                    state.showGrid, state.showLevel, state.showCrosshair, state.showHistogram,
                    state.showHud, state.focusPeaking, state.mirrorFrontCamera, state.shutterHaptic,
                    state.volumeShutterEnabled, state.antibandingMode, state.flashPulseMs,
                    state.flashBlinks, state.videoShortSide, state.watermarkStyle,
                    state.stabilizerMode, state.saveMode, state.zoomY1, state.zoomY2,
                    state.liveStabilization, state.screenFlash, state.noiseSuppression, state.glassPanel
                )
                if (now != last) {
                    last = now
                    saveSettings(state)
                }
            }
        }
    }

    private fun restoreSettings(d: CameraUiState): CameraUiState {
        val stabilizer = StabilizerMode.entries
            .firstOrNull { it.name == prefs.getString("set_stabilizer", null) } ?: d.stabilizerMode
        CustomZoomCurve.y1 = prefs.getFloat("set_zoom_y1", d.zoomY1)
        CustomZoomCurve.y2 = prefs.getFloat("set_zoom_y2", d.zoomY2)
        MicOptions.noiseSuppression = prefs.getBoolean("set_noise", d.noiseSuppression)
        return d.copy(
            zoomY1 = CustomZoomCurve.y1,
            zoomY2 = CustomZoomCurve.y2,
            liveStabilization = prefs.getBoolean("set_live_stab", d.liveStabilization),
            screenFlash = prefs.getInt("set_screen_flash", d.screenFlash),
            noiseSuppression = MicOptions.noiseSuppression,
            glassPanel = prefs.getBoolean("set_glass", d.glassPanel),
            showGrid = prefs.getBoolean("set_grid", d.showGrid),
            showLevel = prefs.getBoolean("set_level", d.showLevel),
            showCrosshair = prefs.getBoolean("set_crosshair", d.showCrosshair),
            showHistogram = prefs.getBoolean("set_histogram", d.showHistogram),
            showHud = prefs.getBoolean("set_hud", d.showHud),
            focusPeaking = prefs.getBoolean("set_peaking", d.focusPeaking),
            mirrorFrontCamera = prefs.getBoolean("set_mirror", d.mirrorFrontCamera),
            shutterHaptic = prefs.getBoolean("set_haptic", d.shutterHaptic),
            volumeShutterEnabled = prefs.getBoolean("set_volume", d.volumeShutterEnabled),
            antibandingMode = prefs.getInt("set_antibanding", d.antibandingMode),
            flashPulseMs = prefs.getInt("set_flash_ms", d.flashPulseMs),
            flashBlinks = prefs.getInt("set_flash_blinks", d.flashBlinks),
            videoShortSide = prefs.getInt("set_video_size", d.videoShortSide),
            watermarkStyle = WatermarkStyle.entries
                .firstOrNull { it.name == prefs.getString("set_watermark", null) } ?: d.watermarkStyle,
            stabilizerMode = stabilizer,
            isStabilizationEnabled = stabilizer != StabilizerMode.OFF,
            saveMode = CameraSaveMode.entries
                .firstOrNull { it.name == prefs.getString("set_save_mode", null) } ?: d.saveMode
        )
    }

    private fun saveSettings(s: CameraUiState) {
        prefs.edit()
            .putFloat("set_zoom_y1", s.zoomY1)
            .putFloat("set_zoom_y2", s.zoomY2)
            .putBoolean("set_live_stab", s.liveStabilization)
            .putInt("set_screen_flash", s.screenFlash)
            .putBoolean("set_noise", s.noiseSuppression)
            .putBoolean("set_glass", s.glassPanel)
            .putBoolean("set_grid", s.showGrid)
            .putBoolean("set_level", s.showLevel)
            .putBoolean("set_crosshair", s.showCrosshair)
            .putBoolean("set_histogram", s.showHistogram)
            .putBoolean("set_hud", s.showHud)
            .putBoolean("set_peaking", s.focusPeaking)
            .putBoolean("set_mirror", s.mirrorFrontCamera)
            .putBoolean("set_haptic", s.shutterHaptic)
            .putBoolean("set_volume", s.volumeShutterEnabled)
            .putInt("set_antibanding", s.antibandingMode)
            .putInt("set_flash_ms", s.flashPulseMs)
            .putInt("set_flash_blinks", s.flashBlinks)
            .putInt("set_video_size", s.videoShortSide)
            .putString("set_watermark", s.watermarkStyle.name)
            .putString("set_stabilizer", s.stabilizerMode.name)
            .putString("set_save_mode", s.saveMode.name)
            .apply()
    }

    fun detectHardwareIfNeeded() {
        if (_uiState.value.hardwareReport != null) return
        viewModelScope.launch {
            val report = CameraLensDetector.detectAsync(getApplication())
            val initialLens = report.primaryBackLens ?: report.primaryFrontLens
            val isFront = initialLens != null &&
                initialLens == report.primaryFrontLens &&
                report.primaryBackLens == null
            val (presets, minZ, maxZ) = CameraLensDetector.buildZoomPresets(report, isFront)
            _uiState.update { state ->
                val targetFps = if (initialLens?.availableFpsRates?.contains(state.frameRateFps) == true) {
                    state.frameRateFps
                } else {
                    30
                }
                val validFormat = if (state.photoFormat == CameraPhotoFormat.HEIF && !report.supportsHeifEncoding) {
                    CameraPhotoFormat.JPEG
                } else {
                    state.photoFormat
                }
                val validMode = if (state.captureMode == CameraCaptureMode.PORTRAIT && !report.supportsPortraitMode) {
                    CameraCaptureMode.PHOTO
                } else {
                    state.captureMode
                }
                state.copy(
                    hardwareReport = report,
                    selectedLens = state.selectedLens ?: initialLens,
                    isUsingFront = isFront,
                    zoomPresets = presets,
                    minEffectiveZoom = minZ,
                    maxEffectiveZoom = maxZ,
                    currentZoomRatio = 1.0f,
                    activeLensZoomRatio = 1.0f,
                    frameRateFps = targetFps,
                    photoFormat = validFormat,
                    captureMode = validMode
                )
            }
        }
    }

    fun refreshGalleryItems() {
        viewModelScope.launch {
            val loaded = CameraGalleryRepository.loadItems(getApplication())
            _galleryItems.value = loaded
            val latest = loaded.firstOrNull()
            if (latest != null) {
                val needThumb = _uiState.value.lastCaptureUri != latest.uri ||
                    _uiState.value.lastCaptureThumbnail == null
                val thumb = if (needThumb) loadCompactUriThumb(latest.uri, latest.isVideo) else _uiState.value.lastCaptureThumbnail
                _uiState.update { state ->
                    state.copy(
                        lastCaptureUri = latest.uri,
                        lastCaptureThumbnail = thumb ?: state.lastCaptureThumbnail,
                        lastCaptureIsVideo = latest.isVideo
                    )
                }
            }
        }
    }

    private suspend fun loadCompactUriThumb(uri: android.net.Uri, isVideo: Boolean): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val ctx = getApplication<Application>()
                if (isVideo) {
                    val retriever = android.media.MediaMetadataRetriever()
                    retriever.setDataSource(ctx, uri)
                    val frame = retriever.getFrameAtTime(0L)
                    retriever.release()
                    frame
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ctx.contentResolver.loadThumbnail(uri, Size(180, 180), null)
                } else {
                    ctx.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }
            }.getOrNull()
        }

    fun selectLens(
        lens: PhysicalLensInfo,
        snapshotBeforeSwitch: Bitmap? = null,
        displayZoom: Float = lens.relativeZoom,
        lensZoomRatio: Float = 1.0f
    ) {
        if (snapshotBeforeSwitch != null && !snapshotBeforeSwitch.isRecycled) {
            triggerLensCrossfade(snapshotBeforeSwitch)
        }
        _uiState.update { state ->
            val nextFront = lens.facing == CameraMetadata.LENS_FACING_FRONT
            val (presets, minZ, maxZ) = if (nextFront != state.isUsingFront) {
                CameraLensDetector.buildZoomPresets(state.hardwareReport, nextFront)
            } else {
                Triple(state.zoomPresets, state.minEffectiveZoom, state.maxEffectiveZoom)
            }
            val nextFlash = if (!lens.hasFlash) CameraFlashMode.OFF else state.flashMode
            val clampedEv = state.exposureSteps.coerceIn(
                lens.aeCompensationRange.lower,
                lens.aeCompensationRange.upper
            )
            val nextFps = if (lens.availableFpsRates.contains(state.frameRateFps)) state.frameRateFps else 30
            state.copy(
                selectedLens = lens,
                isUsingFront = nextFront,
                zoomPresets = presets,
                minEffectiveZoom = minZ,
                maxEffectiveZoom = maxZ,
                currentZoomRatio = displayZoom,
                activeLensZoomRatio = lensZoomRatio.coerceIn(lens.minZoomRatio, lens.maxZoomRatio),
                flashMode = nextFlash,
                aeAfLocked = false,
                exposureSteps = clampedEv,
                frameRateFps = nextFps,
                focusIndicatorVisible = false,
                cameraError = null,
                cameraInUseBusy = false
            )
        }
    }

    /**
     * Applies a continuous hardware zoom update without reopening the camera session when staying
     * on the same lens, keeping zoom buttons, slider, and pinch-to-zoom synchronized in real time.
     */
    fun applyZoomOnActiveLens(displayZoom: Float, lensZoomRatio: Float) {
        _uiState.update { state ->
            val clampedDisplay = displayZoom.coerceIn(state.minEffectiveZoom, state.maxEffectiveZoom)
            val lens = state.selectedLens
            val clampedLensZoom = if (lens != null) {
                lensZoomRatio.coerceIn(lens.minZoomRatio, lens.maxZoomRatio)
            } else {
                1.0f
            }
            state.copy(
                currentZoomRatio = clampedDisplay,
                activeLensZoomRatio = clampedLensZoom
            )
        }
    }

    fun cycleZoomCurve() {
        val all = com.example.camera.ZoomCurve.values()
        val next = all[(_uiState.value.zoomCurve.ordinal + 1) % all.size]
        prefs.edit().putString("zoom_curve", next.name).apply()
        _uiState.update { it.copy(zoomCurve = next) }
    }

    fun toggleZoomSlider() {
        _uiState.update { it.copy(showZoomSlider = !it.showZoomSlider) }
    }

    fun setShowZoomSlider(show: Boolean) {
        _uiState.update { it.copy(showZoomSlider = show) }
    }

    private fun triggerLensCrossfade(snapshot: Bitmap) {
        crossfadeJob?.cancel()
        _uiState.update { it.copy(lensCrossfadeBitmap = snapshot, lensCrossfadeAlpha = 1f) }
        crossfadeJob = viewModelScope.launch {
            delay(80L)
            _uiState.update { it.copy(lensCrossfadeAlpha = 0f) }
            delay(320L)
            _uiState.update { state ->
                val bmp = state.lensCrossfadeBitmap
                if (bmp != null && !bmp.isRecycled) bmp.recycle()
                state.copy(lensCrossfadeBitmap = null, lensCrossfadeAlpha = 0f)
            }
        }
    }

    fun flipFrontBack(snapshotBeforeSwitch: Bitmap? = null) {
        val report = _uiState.value.hardwareReport ?: return
        val currentlyFront = _uiState.value.isUsingFront
        val nextLens = if (currentlyFront) report.primaryBackLens else report.primaryFrontLens
        if (nextLens != null) {
            selectLens(nextLens, snapshotBeforeSwitch, displayZoom = 1.0f, lensZoomRatio = 1.0f)
        }
    }

    fun setCaptureMode(mode: CameraCaptureMode) {
        val report = _uiState.value.hardwareReport
        if (mode == CameraCaptureMode.PORTRAIT && report?.supportsPortraitMode != true) {
            return
        }
        _uiState.update { state ->
            val adjustedFlash = when {
                mode != CameraCaptureMode.VIDEO && state.flashMode == CameraFlashMode.TORCH -> CameraFlashMode.OFF
                mode == CameraCaptureMode.VIDEO && state.flashMode == CameraFlashMode.ON -> CameraFlashMode.TORCH
                mode == CameraCaptureMode.VIDEO && state.flashMode == CameraFlashMode.AUTO -> CameraFlashMode.OFF
                else -> state.flashMode
            }
            val nextExt = if (mode != CameraCaptureMode.PHOTO) CameraExtensionMode.OFF else state.extensionMode
            state.copy(
                captureMode = mode,
                flashMode = adjustedFlash,
                extensionMode = nextExt,
                micPermissionDeniedNotice = if (mode != CameraCaptureMode.VIDEO) false else state.micPermissionDeniedNotice
            )
        }
    }

    fun cycleFlashMode(isIndonesian: Boolean = true) {
        val state = _uiState.value
        val hasFlash = state.selectedLens?.hasFlash == true
        if (!hasFlash) {
            postStatus(if (isIndonesian) "Flash tidak tersedia pada lensa ini" else "Flash unavailable on this lens")
            return
        }
        val next = if (state.captureMode == CameraCaptureMode.VIDEO) {
            if (state.flashMode == CameraFlashMode.TORCH) CameraFlashMode.OFF else CameraFlashMode.TORCH
        } else {
            when (state.flashMode) {
                CameraFlashMode.OFF -> CameraFlashMode.AUTO
                CameraFlashMode.AUTO -> CameraFlashMode.ON
                CameraFlashMode.ON -> CameraFlashMode.TORCH
                CameraFlashMode.TORCH -> CameraFlashMode.OFF
            }
        }
        _uiState.update { it.copy(flashMode = next) }
    }

    fun setFlashMode(mode: CameraFlashMode, isIndonesian: Boolean = true) {
        if (mode != CameraFlashMode.OFF && _uiState.value.selectedLens?.hasFlash != true) {
            postStatus(if (isIndonesian) "Flash tidak tersedia pada lensa ini" else "Flash unavailable on this lens")
            return
        }
        _uiState.update { it.copy(flashMode = mode) }
    }

    fun setTimerSeconds(seconds: Int) {
        _uiState.update { it.copy(timerSeconds = seconds) }
    }

    fun setZoomCurve(curve: ZoomCurve) {
        prefs.edit().putString("zoom_curve", curve.name).apply()
        _uiState.update { it.copy(zoomCurve = curve) }
    }

    fun cycleTimer() {
        _uiState.update { state ->
            val next = when (state.timerSeconds) {
                0 -> 3
                3 -> 10
                else -> 0
            }
            state.copy(timerSeconds = next)
        }
    }

    fun cycleAspectRatio() {
        _uiState.update { state -> state.copy(aspectRatio = state.aspectRatio.next()) }
    }

    fun setAspectRatio(ratio: CameraAspectRatio) {
        _uiState.update { it.copy(aspectRatio = ratio) }
    }

    fun cycleResolutionTier() {
        _uiState.update { state ->
            val next = if (state.resolutionTier == CameraResolutionTier.MAX) {
                CameraResolutionTier.BALANCED
            } else {
                CameraResolutionTier.MAX
            }
            state.copy(resolutionTier = next)
        }
    }

    fun togglePhotoFormat(isIndonesian: Boolean = true) {
        val report = _uiState.value.hardwareReport
        val current = _uiState.value.photoFormat
        if (current == CameraPhotoFormat.JPEG) {
            if (report?.supportsHeifEncoding == true) {
                _uiState.update { it.copy(photoFormat = CameraPhotoFormat.HEIF) }
            } else {
                postStatus(if (isIndonesian) "HEIF tidak didukung perangkat ini" else "HEIF unavailable on this device")
            }
        } else {
            _uiState.update { it.copy(photoFormat = CameraPhotoFormat.JPEG) }
        }
    }

    fun toggleFrameRateFps(isIndonesian: Boolean = true) {
        val available = _uiState.value.selectedLens?.availableFpsRates ?: listOf(30)
        val current = _uiState.value.frameRateFps
        if (current == 30) {
            if (available.contains(60)) {
                _uiState.update { it.copy(frameRateFps = 60) }
            } else {
                postStatus(if (isIndonesian) "60 FPS tidak didukung lensa ini" else "60 FPS unavailable on this lens")
            }
        } else {
            _uiState.update { it.copy(frameRateFps = 30) }
        }
    }

    fun setExtensionMode(mode: CameraExtensionMode) {
        _uiState.update { it.copy(extensionMode = mode) }
    }

    fun toggleNightMode() {
        _uiState.update { state ->
            val next = if (state.extensionMode == CameraExtensionMode.NIGHT) {
                CameraExtensionMode.OFF
            } else {
                CameraExtensionMode.NIGHT
            }
            state.copy(extensionMode = next)
        }
    }

    fun toggleHdrMode() {
        _uiState.update { state ->
            val next = if (state.extensionMode == CameraExtensionMode.HDR) {
                CameraExtensionMode.OFF
            } else {
                CameraExtensionMode.HDR
            }
            state.copy(extensionMode = next)
        }
    }

    fun toggleLivePhoto() {
        _uiState.update { state ->
            val nextEnabled = !state.isLivePhotoEnabled
            state.copy(
                isLivePhotoEnabled = nextEnabled,
                livePhotoStatus = if (nextEnabled) LivePhotoStatus.ON else LivePhotoStatus.OFF
            )
        }
    }

    fun setLivePhotoStatus(status: LivePhotoStatus) {
        _uiState.update { state ->
            if (!state.isLivePhotoEnabled && status != LivePhotoStatus.OFF) state
            else state.copy(livePhotoStatus = status)
        }
        if (status == LivePhotoStatus.SAVED) {
            liveSavedResetJob?.cancel()
            liveSavedResetJob = viewModelScope.launch {
                delay(1800L)
                _uiState.update { st ->
                    if (st.isLivePhotoEnabled && st.livePhotoStatus == LivePhotoStatus.SAVED) {
                        st.copy(livePhotoStatus = LivePhotoStatus.READY)
                    } else st
                }
            }
        }
    }

    fun setLivePhotoDurationSec(sec: Int) {
        val clamped = sec.coerceIn(2, 4)
        prefs.edit().putInt(KEY_LIVE_DURATION, clamped).apply()
        _uiState.update { it.copy(livePhotoDurationSec = clamped) }
    }

    fun toggleLivePhotoAudio() {
        _uiState.update { state ->
            val next = !state.livePhotoAudioEnabled
            prefs.edit().putBoolean(KEY_LIVE_AUDIO, next).apply()
            state.copy(livePhotoAudioEnabled = next)
        }
    }

    fun setLivePhotoQuality(quality: LivePhotoQuality) {
        prefs.edit().putString(KEY_LIVE_QUALITY, quality.name).apply()
        _uiState.update { it.copy(livePhotoQuality = quality) }
    }

    fun toggleLivePhotoSaveAsLive() {
        _uiState.update { state ->
            val next = !state.livePhotoSaveAsLive
            prefs.edit().putBoolean(KEY_LIVE_SAVE_AS_LIVE, next).apply()
            state.copy(livePhotoSaveAsLive = next)
        }
    }

    fun toggleLivePhotoBatterySaver() {
        _uiState.update { state ->
            val next = !state.livePhotoBatterySaver
            prefs.edit().putBoolean(KEY_LIVE_BATTERY_SAVER, next).apply()
            state.copy(livePhotoBatterySaver = next)
        }
    }

    fun toggleStabilizer() {
        _uiState.update {
            val next = if (it.isStabilizationEnabled) StabilizerMode.OFF else StabilizerMode.SUPER
            it.copy(stabilizerMode = next, isStabilizationEnabled = next != StabilizerMode.OFF)
        }
    }

    fun setColorStyle(tone: Float, warm: Float) {
        com.example.camera.ColorStyle.tone = tone
        com.example.camera.ColorStyle.warm = warm
        prefs.edit().putFloat("style_tone", tone).putFloat("style_warm", warm).apply()
        _uiState.update { it.copy(styleTone = tone, styleWarm = warm) }
    }

    fun setWatermarkScale(scale: Float) {
        com.example.camera.PhotoWatermark.scale = scale
        prefs.edit().putFloat("watermark_scale", scale).apply()
        _uiState.update { it.copy(watermarkScale = scale) }
    }

    fun setStylePalette(value: Float) {
        com.example.camera.ColorStyle.fade = 1f - value
        prefs.edit().putFloat("style_palette", value).apply()
        _uiState.update { it.copy(stylePalette = value) }
    }

    fun setGlassClarity(value: Float) {
        prefs.edit().putFloat("glass_clarity", value).apply()
        _uiState.update { it.copy(glassClarity = value) }
    }

    fun setZoomSpeed(ms: Int) {
        prefs.edit().putInt("zoom_speed_ms", ms).apply()
        _uiState.update { it.copy(zoomSpeedMs = ms) }
    }

    fun setCustomZoomCurve(y1: Float, y2: Float) {
        CustomZoomCurve.y1 = y1
        CustomZoomCurve.y2 = y2
        _uiState.update { it.copy(zoomY1 = y1, zoomY2 = y2) }
    }

    fun setEisSessionType(type: Int) {
        _uiState.update { it.copy(eisSessionType = type) }
    }

    fun toggleLiveStabilization() {
        _uiState.update { it.copy(liveStabilization = !it.liveStabilization) }
    }

    fun setScreenFlash(mode: Int) {
        _uiState.update { it.copy(screenFlash = mode) }
    }

    fun toggleNoiseSuppression() {
        MicOptions.noiseSuppression = !_uiState.value.noiseSuppression
        _uiState.update { it.copy(noiseSuppression = MicOptions.noiseSuppression) }
    }

    fun toggleGlassPanel() {
        _uiState.update { it.copy(glassPanel = !it.glassPanel) }
    }

    /** Semua pengaturan tersimpan sebagai JSON. */
    fun exportConfig(): String {
        val json = org.json.JSONObject()
        prefs.all.forEach { (key, value) -> if (key.startsWith("set_")) json.put(key, value) }
        return json.toString(2)
    }

    /** Mengembalikan false bila berkas bukan config yang valid. */
    fun importConfig(text: String): Boolean = runCatching {
        val json = org.json.JSONObject(text)
        val defaults = CameraUiState()
        val editor = prefs.edit()
        val floatKeys = setOf("set_zoom_y1", "set_zoom_y2")
        val intKeys = setOf("set_antibanding", "set_flash_ms", "set_flash_blinks", "set_video_size", "set_screen_flash")
        val stringKeys = setOf("set_watermark", "set_stabilizer", "set_save_mode")
        var count = 0
        json.keys().forEach { key ->
            if (!key.startsWith("set_")) return@forEach
            when (key) {
                in floatKeys -> editor.putFloat(key, json.getDouble(key).toFloat().coerceIn(-0.5f, 1.5f))
                in intKeys -> editor.putInt(key, json.getInt(key))
                in stringKeys -> editor.putString(key, json.getString(key))
                else -> editor.putBoolean(key, json.getBoolean(key))
            }
            count++
        }
        require(count > 0 && defaults.videoShortSide > 0)
        editor.apply()
        _uiState.update { restoreSettings(it) }
        true
    }.getOrDefault(false)

    fun toggleFocusPeaking() {
        _uiState.update { it.copy(focusPeaking = !it.focusPeaking) }
    }

    fun setVideoShortSide(size: Int) {
        _uiState.update { it.copy(videoShortSide = size) }
    }

    fun toggleHud() {
        _uiState.update { it.copy(showHud = !it.showHud) }
    }

    fun toggleMirrorFront() {
        _uiState.update { it.copy(mirrorFrontCamera = !it.mirrorFrontCamera) }
    }

    fun toggleShutterHaptic() {
        _uiState.update { it.copy(shutterHaptic = !it.shutterHaptic) }
    }

    fun setAntibandingMode(mode: Int) {
        _uiState.update { it.copy(antibandingMode = mode) }
    }

    fun setFlashPulseMs(ms: Int) {
        _uiState.update { it.copy(flashPulseMs = ms) }
    }

    fun setFlashBlinks(count: Int) {
        _uiState.update { it.copy(flashBlinks = count) }
    }

    fun toggleCrosshair() {
        _uiState.update { it.copy(showCrosshair = !it.showCrosshair) }
    }

    fun toggleHistogram() {
        _uiState.update { it.copy(showHistogram = !it.showHistogram) }
    }

    fun setWatermarkStyle(style: WatermarkStyle) {
        _uiState.update { it.copy(watermarkStyle = style) }
    }

    fun setStabilizerMode(mode: StabilizerMode) {
        _uiState.update { it.copy(stabilizerMode = mode, isStabilizationEnabled = mode != StabilizerMode.OFF) }
    }

    fun toggleLogProfile() {
        _uiState.update { it.copy(isLogProfileEnabled = !it.isLogProfileEnabled) }
    }

    fun setSaveMode(mode: CameraSaveMode) {
        _uiState.update { it.copy(saveMode = mode) }
    }

    fun toggleSaveOriginalWithLut() {
        _uiState.update { state ->
            val next = if (state.saveMode == CameraSaveMode.LUT_AND_ORIGINAL) {
                CameraSaveMode.LUT_ONLY
            } else {
                CameraSaveMode.LUT_AND_ORIGINAL
            }
            state.copy(saveMode = next)
        }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleLevel() {
        _uiState.update { it.copy(showLevel = !it.showLevel) }
    }

    fun toggleVolumeShutter() {
        _uiState.update { it.copy(volumeShutterEnabled = !it.volumeShutterEnabled) }
    }

    fun toggleSkinToneProtection() {
        _uiState.update { it.copy(skinToneProtection = !it.skinToneProtection) }
    }

    fun setShowControlsTray(show: Boolean) {
        _uiState.update {
            it.copy(
                showControlsTray = show,
                showLutPanel = if (show) false else it.showLutPanel
            )
        }
    }

    fun setShowGalleryOverlay(show: Boolean) {
        _uiState.update {
            it.copy(
                showGalleryOverlay = show,
                showControlsTray = if (show) false else it.showControlsTray,
                showLutPanel = if (show) false else it.showLutPanel
            )
        }
        if (show) refreshGalleryItems()
    }

    fun toggleLutPanel() {
        _uiState.update {
            it.copy(
                showLutPanel = !it.showLutPanel,
                showControlsTray = false
            )
        }
    }

    fun setShowLutPanel(show: Boolean) {
        _uiState.update { it.copy(showLutPanel = show) }
    }

    fun setLutPanelFilter(tab: CameraLutFilterTab) {
        _uiState.update { it.copy(lutPanelFilter = tab) }
    }

    fun selectLut(lutId: String?) {
        _uiState.update { it.copy(selectedLutId = lutId) }
    }

    fun setLutIntensity(value: Float) {
        _uiState.update { it.copy(lutIntensity = value.coerceIn(0f, 1f)) }
    }

    fun setShowExposureControlPill(show: Boolean) {
        _uiState.update { it.copy(showExposureControlPill = show) }
    }

    fun updateRollDegrees(deg: Float) {
        _rollDegrees.value = deg
    }

    fun reorderTopBarControl(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            val list = state.topBarControls.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return@update state
            }
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            saveTopBarControls(list)
            state.copy(topBarControls = list)
        }
    }

    fun removeTopBarControl(control: CameraQuickControl) {
        _uiState.update { state ->
            val next = state.topBarControls.filterNot { it == control }
            saveTopBarControls(next)
            state.copy(topBarControls = next)
        }
    }

    fun addOrToggleTopBarControl(control: CameraQuickControl, isIndonesian: Boolean = true) {
        _uiState.update { state ->
            val exists = control in state.topBarControls
            val next = if (exists) {
                state.topBarControls.filterNot { it == control }
            } else {
                (state.topBarControls + control).take(7)
            }
            saveTopBarControls(next)
            state.copy(topBarControls = next)
        }
        val label = if (isIndonesian) control.labelId else control.labelEn
        val added = control in _uiState.value.topBarControls
        postStatus(
            if (added) {
                if (isIndonesian) "$label ditambahkan ke bar atas" else "$label pinned to top bar"
            } else {
                if (isIndonesian) "$label dihapus dari bar atas" else "$label removed from top bar"
            },
            durationMs = 1500L
        )
    }

    fun pinToTopBar(control: CameraQuickControl, isIndonesian: Boolean = true) {
        _uiState.update { state ->
            if (control in state.topBarControls) return@update state
            val next = (state.topBarControls + control).take(7)
            saveTopBarControls(next)
            state.copy(topBarControls = next)
        }
        val label = if (isIndonesian) control.labelId else control.labelEn
        postStatus(
            if (isIndonesian) "$label dipasang di bar atas" else "$label pinned to top bar",
            durationMs = 1400L
        )
    }

    fun onTapFocus(point: Offset, lock: Boolean) {
        _uiState.update {
            it.copy(
                focusPoint = point,
                focusIndicatorVisible = true,
                aeAfLocked = lock
            )
        }
        focusHideJob?.cancel()
        if (!lock) {
            focusHideJob = viewModelScope.launch {
                delay(3600L)
                _uiState.update { it.copy(focusIndicatorVisible = false) }
            }
        }
    }

    fun extendFocusIndicatorTimeout() {
        if (_uiState.value.aeAfLocked) return
        focusHideJob?.cancel()
        focusHideJob = viewModelScope.launch {
            delay(3600L)
            _uiState.update { it.copy(focusIndicatorVisible = false) }
        }
    }

    fun unlockAeAf() {
        _uiState.update { it.copy(aeAfLocked = false, focusIndicatorVisible = false) }
    }

    fun setExposureSteps(steps: Int) {
        val range = _uiState.value.selectedLens?.aeCompensationRange
        val clamped = if (range != null) steps.coerceIn(range.lower, range.upper) else 0
        _uiState.update { it.copy(exposureSteps = clamped) }
        extendFocusIndicatorTimeout()
    }

    fun setCameraError(message: String?, cameraInUse: Boolean = false) {
        _uiState.update { it.copy(cameraError = message, cameraInUseBusy = cameraInUse) }
    }

    fun setMicPermissionDeniedNotice(show: Boolean) {
        _uiState.update { it.copy(micPermissionDeniedNotice = show) }
    }

    fun setThermalThrottled(throttled: Boolean) {
        _uiState.update { it.copy(isThermalThrottled = throttled) }
    }

    fun setLensSmudgeWarning(show: Boolean) {
        _uiState.update { it.copy(lensSmudgeWarning = show) }
    }

    fun startCountdown(onFinish: () -> Unit) {
        val seconds = _uiState.value.timerSeconds
        if (seconds <= 0) {
            onFinish()
            return
        }
        if (_uiState.value.countdownRemaining > 0) {
            timerJob?.cancel()
            _uiState.update { it.copy(countdownRemaining = 0) }
            return
        }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (sec in seconds downTo 1) {
                _uiState.update { it.copy(countdownRemaining = sec) }
                delay(1000L)
            }
            _uiState.update { it.copy(countdownRemaining = 0) }
            onFinish()
        }
    }

    fun triggerShutterFlash() {
        viewModelScope.launch {
            _uiState.update { it.copy(showShutterFlash = true) }
            delay(90L)
            _uiState.update { it.copy(showShutterFlash = false) }
        }
    }

    fun triggerCaptureFlyAnimation(previewBitmap: Bitmap) {
        if (previewBitmap.isRecycled) return
        flyAnimJob?.cancel()
        _uiState.update { it.copy(flyCaptureBitmap = previewBitmap) }
        flyAnimJob = viewModelScope.launch {
            delay(460L)
            _uiState.update { state ->
                state.copy(flyCaptureBitmap = null)
            }
        }
    }

    fun beginLivePhotoBurst(tempFilePath: String) {
        pendingLiveExpectedPath = tempFilePath
        pendingLiveStillUris = null
        pendingLiveRecordedFile = null
        pendingLiveClipSuccess = false
        pendingLiveKeyOffsetMs = (_uiState.value.livePhotoDurationSec * 500L)
        setLivePhotoStatus(LivePhotoStatus.PROCESSING)
        val recordMs = _uiState.value.livePhotoDurationSec * 500L + 110L
        _uiState.update { it.copy(liveProcessingMs = recordMs) }
        // Pengaman: jangan biarkan loading macet bila kamera gagal mengirim hasil.
        viewModelScope.launch {
            delay(recordMs + 15_000L)
            if (pendingLiveExpectedPath == tempFilePath) endLiveProcessing()
        }
    }

    private fun endLiveProcessing() {
        _uiState.update { it.copy(liveProcessingMs = 0L) }
    }

    fun onLivePhotoRingMuxed(file: File, success: Boolean, keyOffsetMs: Long, isIndonesian: Boolean) {
        if (!isPendingLiveBurstFile(file)) {
            if (!success) runCatching { file.delete() }
            return
        }
        pendingLiveRecordedFile = file
        pendingLiveClipSuccess = success
        pendingLiveKeyOffsetMs = keyOffsetMs
        if (!success) {
            setLivePhotoStatus(if (_uiState.value.isLivePhotoEnabled) LivePhotoStatus.READY else LivePhotoStatus.OFF)
            postStatus(
                if (isIndonesian) "Foto utama tersimpan (klip Foto Live gagal digabung)"
                else "Main photo saved (Live Photo clip failed)"
            )
        }
        tryFinalizePairedLivePhoto(isIndonesian)
    }

    fun isPendingLiveBurstFile(file: File): Boolean =
        pendingLiveExpectedPath != null && file.absolutePath == pendingLiveExpectedPath

    private fun tryFinalizePairedLivePhoto(isIndonesian: Boolean = true) {
        val uris = pendingLiveStillUris ?: return
        val file = pendingLiveRecordedFile ?: return
        val ok = pendingLiveClipSuccess
        val keyOffset = pendingLiveKeyOffsetMs
        pendingLiveExpectedPath = null
        pendingLiveStillUris = null
        pendingLiveRecordedFile = null
        pendingLiveClipSuccess = false
        if (!ok || uris.isEmpty()) {
            endLiveProcessing()
            runCatching { file.delete() }
            if (_uiState.value.isLivePhotoEnabled) {
                setLivePhotoStatus(LivePhotoStatus.READY)
            }
            return
        }
        viewModelScope.launch {
            val savedPath = runCatching {
                CameraMediaSaver.saveLivePhotoClip(getApplication(), uris, file, keyOffset)
            }.getOrNull()
            endLiveProcessing()
            if (savedPath != null) {
                setLivePhotoStatus(LivePhotoStatus.SAVED)
                postStatus(if (isIndonesian) "Foto Live tersimpan" else "Live Photo saved")
            } else if (_uiState.value.isLivePhotoEnabled) {
                setLivePhotoStatus(LivePhotoStatus.READY)
            }
            refreshGalleryItems()
        }
    }

    fun saveCapturedPhotoBytes(
        jpegBytes: ByteArray,
        lut: CubeLut?,
        fullViewportAspect: Float,
        isIndonesian: Boolean,
        nightToneBoost: Float = 0f,
        hdrToneBoost: Float = 0f,
        hasLiveBurst: Boolean = false
    ) {
        val snapshot = _uiState.value
        _uiState.update { it.copy(isCapturing = true) }
        viewModelScope.launch {
            val result = CameraMediaSaver.saveCapturedPhoto(
                context = getApplication(),
                jpegBytes = jpegBytes,
                lut = lut,
                lutIntensity = snapshot.lutIntensity,
                skinToneProtection = snapshot.skinToneProtection,
                saveMode = snapshot.saveMode,
                aspectRatio = snapshot.aspectRatio,
                fullViewportAspect = fullViewportAspect,
                photoFormat = snapshot.photoFormat,
                isFrontMirrored = snapshot.isUsingFront && snapshot.mirrorFrontCamera,
                nightToneBoost = nightToneBoost,
                hdrToneBoost = hdrToneBoost,
                ultraDetailClarity = snapshot.resolutionTier == CameraResolutionTier.MAX,
                watermark = snapshot.watermarkStyle
            )
            if (hasLiveBurst) {
                val savedUris = listOfNotNull(result.primaryUri, result.secondaryUri)
                pendingLiveStillUris = savedUris
                tryFinalizePairedLivePhoto(isIndonesian)
            }
            val msg = when {
                result.lowStorage ->
                    if (isIndonesian) "Penyimpanan penuh! Kosongkan ruang terlebih dahulu." else "Storage full! Free up space first."
                hasLiveBurst && (result.savedLut || result.savedOriginal) ->
                    if (isIndonesian) "Tersimpan: FotoLive" else "Saved: Live Photo"
                result.savedLut && result.savedOriginal ->
                    if (isIndonesian) "Tersimpan: Foto Asli + Versi LUT" else "Saved: Original + LUT photo"
                result.savedLut ->
                    if (isIndonesian) "Tersimpan: Foto dengan LUT" else "Saved: LUT-graded photo"
                result.savedOriginal ->
                    if (isIndonesian) "Tersimpan: Foto Asli" else "Saved: Original photo"
                else ->
                    if (isIndonesian) "Gagal menyimpan foto" else "Failed to save photo"
            }
            _uiState.update { state ->
                state.copy(
                    isCapturing = false,
                    lowStorageWarning = result.lowStorage,
                    lastCaptureUri = result.primaryUri ?: state.lastCaptureUri,
                    lastCaptureThumbnail = result.thumbnail ?: state.lastCaptureThumbnail,
                    lastCaptureIsVideo = false
                )
            }
            postStatus(msg)
            if (!result.lowStorage) {
                refreshGalleryItems()
            }
        }
    }

    fun onVideoRecordingStarted(hasAudio: Boolean) {
        _uiState.update {
            it.copy(
                isRecording = true,
                recordingDurationSec = 0,
                recordingHasAudio = hasAudio,
                showControlsTray = false
            )
        }
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { it.copy(recordingDurationSec = it.recordingDurationSec + 1) }
            }
        }
    }

    fun onVideoRecordingFinalized(tempFile: File, success: Boolean, isIndonesian: Boolean) {
        if (isPendingLiveBurstFile(tempFile)) {
            pendingLiveRecordedFile = tempFile
            pendingLiveClipSuccess = success
            tryFinalizePairedLivePhoto(isIndonesian)
            return
        }
        recordingTickerJob?.cancel()
        _uiState.update { it.copy(isRecording = false, recordingDurationSec = 0) }
        if (!success) {
            runCatching { tempFile.delete() }
            postStatus(if (isIndonesian) "Gagal merekam video" else "Video recording failed")
            return
        }
        viewModelScope.launch {
            val (uri, thumb) = CameraMediaSaver.saveRecordedVideo(getApplication(), tempFile)
            _uiState.update { state ->
                state.copy(
                    lastCaptureUri = uri ?: state.lastCaptureUri,
                    lastCaptureThumbnail = thumb ?: state.lastCaptureThumbnail,
                    lastCaptureIsVideo = uri != null
                )
            }
            postStatus(
                if (uri != null) {
                    if (isIndonesian) "Video LUT tersimpan ke galeri" else "LUT video saved to gallery"
                } else {
                    if (isIndonesian) "Gagal menyimpan video" else "Failed to save video"
                }
            )
            if (uri != null) {
                refreshGalleryItems()
            }
        }
    }

    fun postStatus(message: String, durationMs: Long = 2200L) {
        toastJob?.cancel()
        _uiState.update { it.copy(statusMessage = message) }
        toastJob = viewModelScope.launch {
            delay(durationMs)
            _uiState.update { it.copy(statusMessage = null) }
        }
    }

    private fun loadSavedTopBarControls(): List<CameraQuickControl> {
        val raw = prefs.getString(KEY_TOP_BAR_CONTROLS, null) ?: return CameraQuickControl.DEFAULT_TOP_BAR
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { name -> runCatching { CameraQuickControl.valueOf(name.trim()) }.getOrNull() }
            .distinct()
    }

    private fun saveTopBarControls(list: List<CameraQuickControl>) {
        prefs.edit().putString(KEY_TOP_BAR_CONTROLS, list.joinToString(",") { it.name }).apply()
    }

    override fun onCleared() {
        timerJob?.cancel()
        recordingTickerJob?.cancel()
        focusHideJob?.cancel()
        toastJob?.cancel()
        crossfadeJob?.cancel()
        flyAnimJob?.cancel()
        liveSavedResetJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val PREFS_NAME = "lutstudio_camera_ui_prefs"
        private const val KEY_TOP_BAR_CONTROLS = "top_bar_controls_v1"
        private const val KEY_LIVE_DURATION = "live_photo_duration_sec"
        private const val KEY_LIVE_AUDIO = "live_photo_audio_enabled"
        private const val KEY_LIVE_QUALITY = "live_photo_quality"
        private const val KEY_LIVE_SAVE_AS_LIVE = "live_photo_save_as_live"
        private const val KEY_LIVE_BATTERY_SAVER = "live_photo_battery_saver"
    }
}
