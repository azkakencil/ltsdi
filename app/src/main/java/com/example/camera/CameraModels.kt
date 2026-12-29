package com.example.camera

import android.graphics.Bitmap
import android.graphics.Rect
import android.hardware.camera2.CameraMetadata
import android.net.Uri
import android.util.Range
import android.util.Rational
import android.util.Size
import androidx.compose.ui.geometry.Offset

enum class CameraCaptureMode {
    PHOTO,
    VIDEO,
    PORTRAIT
}

enum class CameraFlashMode {
    OFF,
    AUTO,
    ON,
    TORCH
}

enum class CameraAspectRatio(val label: String, val widthRatio: Int, val heightRatio: Int) {
    RATIO_4_3("4:3", 3, 4),
    RATIO_16_9("16:9", 9, 16),
    RATIO_1_1("1:1", 1, 1),
    RATIO_FULL("Full", 9, 20);

    fun next(): CameraAspectRatio = when (this) {
        RATIO_4_3 -> RATIO_16_9
        RATIO_16_9 -> RATIO_1_1
        RATIO_1_1 -> RATIO_FULL
        RATIO_FULL -> RATIO_4_3
    }
}

enum class StabilizerMode(val labelId: String, val labelEn: String) {
    OFF("Mati", "Off"),
    STANDARD("EIS", "EIS"),
    SUPER("Super", "Super"),
    GYRO("Halus (Gyro)", "Smooth (Gyro)"),
    HORIZON_45("Horizon ±45°", "Horizon ±45°"),
    HORIZON_360("Kunci 360°", "360° Lock");

    val isHorizonLock: Boolean get() = this == HORIZON_45 || this == HORIZON_360
}

enum class CameraSaveMode {
    LUT_AND_ORIGINAL,
    LUT_ONLY,
    ORIGINAL_ONLY
}

enum class CameraPhotoFormat(val label: String) {
    JPEG("JPEG"),
    HEIF("HEIF")
}

enum class CameraResolutionTier(val labelId: String, val labelEn: String) {
    MAX("Maks", "Max"),
    BALANCED("12MP", "12MP")
}

enum class CameraExtensionMode(val labelId: String, val labelEn: String) {
    OFF("Standar", "Standard"),
    AUTO("Auto AI", "Auto"),
    HDR("HDR", "HDR"),
    NIGHT("Malam", "Night")
}

enum class CameraLutFilterTab {
    ALL,
    FAVORITES
}

enum class LivePhotoStatus {
    OFF,
    ON,
    READY,
    PROCESSING,
    SAVED
}

enum class LivePhotoQuality(val labelId: String, val labelEn: String) {
    STANDARD("Standar", "Standard"),
    HIGH("Tinggi", "High")
}

/**
 * Represents a smart zoom preset button (e.g., 0.5x, 1x, 2x, 5x) mapped to the best physical
 * lens or hardware zoom ratio supported by the device.
 */
data class ZoomPresetOption(
    val label: String,
    val displayZoom: Float,
    val targetLens: PhysicalLensInfo,
    val lensZoomRatio: Float,
    val isOptical: Boolean
)

/**
 * All quick-access controls shared between the Top Bar and the iOS 27 Settings Sheet.
 */
/** Kurva percepatan untuk animasi zoom. [ease] memetakan waktu 0..1 ke progres 0..1. */
/** Titik kendali kurva zoom buatan pengguna (Bezier 0 → y1 → y2 → 1). */
object CustomZoomCurve {
    @Volatile var y1: Float = 0f
    @Volatile var y2: Float = 1f
    fun ease(t: Float): Float {
        val u = 1f - t
        return (3f * u * u * t * y1 + 3f * u * t * t * y2 + t * t * t).coerceIn(0f, 1f)
    }
}

enum class ZoomCurve(val labelId: String, val labelEn: String, val ease: (Float) -> Float) {
    SMOOTH("Halus", "Smooth", { t -> t * t * t * (t * (t * 6f - 15f) + 10f) }),
    LINEAR("Linear", "Linear", { t -> t }),
    CINEMATIC("Sinema", "Cinematic", { t -> if (t < 0.5f) 4f * t * t * t else 1f - 4f * (1f - t) * (1f - t) * (1f - t) }),
    SNAPPY("Cepat", "Snappy", { t -> 1f - (1f - t) * (1f - t) * (1f - t) }),
    CUSTOM("Kustom", "Custom", { t -> CustomZoomCurve.ease(t) })
}

enum class CameraQuickControl(
    val labelId: String,
    val labelEn: String
) {
    NIGHT_MODE("Malam", "Night"),
    FLASH("Flash", "Flash"),
    HDR_MODE("HDR", "HDR"),
    LIVE_PHOTO("FotoLive", "Live"),
    STABILIZER("Stabil", "Stabilizer"),
    COLOR_FILTER("LUT", "LUT"),
    LOG_PROFILE("Log", "Log"),
    TIMER("Timer", "Timer"),
    EXPOSURE("Exposure", "Exposure"),
    RATIO("Rasio", "Ratio"),
    RESOLUTION("Resolusi", "Resolution"),
    GRID("Grid", "Grid"),
    LEVEL("Level", "Level"),
    FOCUS_LOCK("Kunci Fokus", "Focus Lock"),
    FORMAT("Format", "Format"),
    FRAME_RATE("FPS", "FPS"),
    ZOOM_CURVE("Kurva Zoom", "Zoom Curve");

    companion object {
        val PHOTO_TOP_BAR = listOf(
            NIGHT_MODE,
            FLASH,
            HDR_MODE,
            LIVE_PHOTO,
            COLOR_FILTER
        )

        val VIDEO_TOP_BAR = listOf(
            FLASH,
            STABILIZER,
            COLOR_FILTER,
            LOG_PROFILE
        )

        val DEFAULT_TOP_BAR = PHOTO_TOP_BAR

        val ALL_TRAY_CONTROLS = listOf(
            FLASH,
            LIVE_PHOTO,
            TIMER,
            GRID,
            EXPOSURE,
            COLOR_FILTER,
            RATIO,
            STABILIZER,
            RESOLUTION,
            ZOOM_CURVE,
            NIGHT_MODE,
            HDR_MODE,
            LOG_PROFILE,
            LEVEL,
            FOCUS_LOCK,
            FORMAT,
            FRAME_RATE
        )
    }
}

enum class CameraWhiteBalanceMode(
    val awbMode: Int,
    val shortLabel: String,
    val labelId: String,
    val labelEn: String
) {
    AUTO(CameraMetadata.CONTROL_AWB_MODE_AUTO, "AWB", "Otomatis", "Auto"),
    DAYLIGHT(CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT, "5500K", "Siang", "Daylight"),
    CLOUDY(CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT, "6500K", "Mendung", "Cloudy"),
    SHADE(CameraMetadata.CONTROL_AWB_MODE_SHADE, "7500K", "Teduh", "Shade"),
    INCANDESCENT(CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT, "3200K", "Hangat", "Tungsten"),
    FLUORESCENT(CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT, "4200K", "Neon", "Fluor.")
}

/**
 * Describes a single physically detected camera lens (never hardcoded), including its real hardware
 * zoom ratio range from CameraCharacteristics.
 */
data class PhysicalLensInfo(
    val key: String,
    val cameraId: String,
    val physicalCameraId: String?,
    val facing: Int,
    val focalLengthMm: Float,
    val equiv35mm: Float,
    val relativeZoom: Float,
    val label: String,
    val hasFlash: Boolean,
    val sensorOrientation: Int,
    val activeArraySize: Rect,
    val isDirectOpen: Boolean,
    val supportsPhysicalIdPinning: Boolean,
    val aeCompensationRange: Range<Int>,
    val aeCompensationStep: Rational,
    val supportsAf: Boolean,
    val supportsAeLock: Boolean,
    val supportsAwLock: Boolean,
    val supportsOis: Boolean = false,
    val supportsVideoStabilization: Boolean = false,
    val supportsFaceDetect: Boolean = false,
    val maxPhotoSize: Size = Size(4000, 3000),
    val availableFpsRates: List<Int> = listOf(30),
    val supportsPortraitDepth: Boolean = false,
    val minZoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 1.0f
) {
    val isUltraWide: Boolean get() = relativeZoom < 0.85f
    val isTelephoto: Boolean get() = relativeZoom > 1.35f
    val megapixelLabel: String
        get() {
            val mp = (maxPhotoSize.width.toLong() * maxPhotoSize.height.toLong()) / 1_000_000.0
            return if (mp >= 1.0) "${kotlin.math.round(mp).toInt()}MP" else "HD"
        }
}

/**
 * Full runtime hardware inspection report for Camera2 + CameraX Extensions.
 */
data class CameraHardwareReport(
    val backLenses: List<PhysicalLensInfo>,
    val frontLenses: List<PhysicalLensInfo>,
    val primaryBackLens: PhysicalLensInfo?,
    val primaryFrontLens: PhysicalLensInfo?,
    val restrictedAuxIdsCount: Int = 0,
    val supportsHdrExtension: Boolean = false,
    val supportsNightExtension: Boolean = false,
    val supportsAutoExtension: Boolean = false,
    val supportsPortraitExtension: Boolean = false,
    val supportsHeifEncoding: Boolean = false,
    val noteId: String? = null,
    val noteEn: String? = null
) {
    val hasMultipleBackLenses: Boolean get() = backLenses.size > 1
    val supportsPortraitMode: Boolean
        get() = supportsPortraitExtension || backLenses.any { it.supportsPortraitDepth }
    val supportsAnyPhotoExtension: Boolean
        get() = supportsHdrExtension || supportsNightExtension || supportsAutoExtension
}

/**
 * Immutable UI state for the iOS 27 camera screen.
 */
data class CameraUiState(
    val hardwareReport: CameraHardwareReport? = null,
    val selectedLens: PhysicalLensInfo? = null,
    val isUsingFront: Boolean = false,
    val captureMode: CameraCaptureMode = CameraCaptureMode.PHOTO,
    val flashMode: CameraFlashMode = CameraFlashMode.OFF,
    val timerSeconds: Int = 0,
    val aspectRatio: CameraAspectRatio = CameraAspectRatio.RATIO_4_3,
    val resolutionTier: CameraResolutionTier = CameraResolutionTier.MAX,
    val photoFormat: CameraPhotoFormat = CameraPhotoFormat.JPEG,
    val frameRateFps: Int = 30,
    val saveMode: CameraSaveMode = CameraSaveMode.LUT_AND_ORIGINAL,
    val extensionMode: CameraExtensionMode = CameraExtensionMode.OFF,
    // Live Photo state & settings
    val isLivePhotoEnabled: Boolean = false,
    val livePhotoStatus: LivePhotoStatus = LivePhotoStatus.OFF,
    val livePhotoDurationSec: Int = 3,
    val livePhotoAudioEnabled: Boolean = true,
    val livePhotoQuality: LivePhotoQuality = LivePhotoQuality.HIGH,
    val livePhotoSaveAsLive: Boolean = true,
    val livePhotoBatterySaver: Boolean = false,
    // Smart Zoom state
    val currentZoomRatio: Float = 1.0f,
    val zoomCurve: ZoomCurve = ZoomCurve.SMOOTH,
    val activeLensZoomRatio: Float = 1.0f,
    val zoomPresets: List<ZoomPresetOption> = emptyList(),
    val minEffectiveZoom: Float = 1.0f,
    val maxEffectiveZoom: Float = 1.0f,
    val showZoomSlider: Boolean = false,
    // Other controls
    val isStabilizationEnabled: Boolean = true,
    val stabilizerMode: StabilizerMode = StabilizerMode.SUPER,
    val isLogProfileEnabled: Boolean = false,
    val showGrid: Boolean = false,
    val showCrosshair: Boolean = false,
    val showHud: Boolean = false,
    val focusPeaking: Boolean = false,
    val zoomY1: Float = 0f,
    val zoomY2: Float = 1f,
    val zoomSpeedMs: Int = 600,
    val styleTone: Float = 0f,
    val styleWarm: Float = 0f,
    val stylePalette: Float = 1f,
    val glassClarity: Float = 0.5f,
    val watermarkScale: Float = 1f,
    /** 0 = sesi standar. Nilai lain adalah ID sesi khusus vendor. */
    val eisSessionType: Int = 0,
    val liveStabilization: Boolean = false,
    /** Flash layar kamera depan: 0 = mati, 1 = putih, 2 = hangat. */
    val screenFlash: Int = 0,
    val noiseSuppression: Boolean = false,
    val glassPanel: Boolean = true,
    /** Sisi pendek video rekaman dalam piksel. */
    val videoShortSide: Int = 1080,
    val mirrorFrontCamera: Boolean = true,
    val shutterHaptic: Boolean = true,
    /** Sama dengan nilai CONTROL_AE_ANTIBANDING_MODE: 1 = 50 Hz, 2 = 60 Hz, 3 = Auto. */
    val antibandingMode: Int = 3,
    /** Lama senter menyala sebelum jepret saat flash "Nyala". 0 = flash biasa. */
    val flashPulseMs: Int = 0,
    val flashBlinks: Int = 1,
    val showHistogram: Boolean = false,
    val watermarkStyle: WatermarkStyle = WatermarkStyle.OFF,
    val showLevel: Boolean = false,
    val volumeShutterEnabled: Boolean = true,
    val selectedLutId: String? = null,
    val lutIntensity: Float = 0.85f,
    val skinToneProtection: Boolean = true,
    val showLutPanel: Boolean = false,
    val lutPanelFilter: CameraLutFilterTab = CameraLutFilterTab.ALL,
    val aeAfLocked: Boolean = false,
    val exposureSteps: Int = 0,
    val showExposureControlPill: Boolean = false,
    val focusPoint: Offset? = null,
    val focusIndicatorVisible: Boolean = false,
    val countdownRemaining: Int = 0,
    val isCapturing: Boolean = false,
    val liveProcessingMs: Long = 0L,
    val isRecording: Boolean = false,
    val recordingDurationSec: Int = 0,
    val recordingHasAudio: Boolean = true,
    val micPermissionDeniedNotice: Boolean = false,
    val lastCaptureUri: Uri? = null,
    val lastCaptureThumbnail: Bitmap? = null,
    val lastCaptureIsVideo: Boolean = false,
    val flyCaptureBitmap: Bitmap? = null,
    val lensCrossfadeBitmap: Bitmap? = null,
    val lensCrossfadeAlpha: Float = 0f,
    val statusMessage: String? = null,
    val cameraError: String? = null,
    val cameraInUseBusy: Boolean = false,
    val lowStorageWarning: Boolean = false,
    val lensSmudgeWarning: Boolean = false,
    val isThermalThrottled: Boolean = false,
    val showShutterFlash: Boolean = false,
    val showControlsTray: Boolean = false,
    val showGalleryOverlay: Boolean = false,
    val topBarControls: List<CameraQuickControl> = CameraQuickControl.DEFAULT_TOP_BAR
)
