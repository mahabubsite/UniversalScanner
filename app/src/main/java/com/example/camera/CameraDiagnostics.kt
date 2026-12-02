package com.example.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Privacy-safe real-time CameraX diagnostic snapshot.
 * Intentionally excludes sensitive device identifiers (serials, build fingerprints,
 * camera IDs, MAC addresses, or user file paths).
 */
data class CameraDiagnosticsState(
    val platformLabel: String = "Native Android (Kotlin + Jetpack Compose)",
    val isEmulatorEnvironment: Boolean = false,
    val environmentLabel: String = "Checking environment...",
    val cameraApiStatus: String = "CameraX (Camera2) Idle",
    val permissionStatus: String = "Checking...",
    val cameraAvailability: String = "Checking...",
    val initializationStatus: String = "Not Started",
    val previewStatus: String = "Idle",
    val detectionEngineStatus: String = "Idle (ML Kit + YUV_420_888)",
    val lastCameraError: String = "None",
    val hasBackCamera: Boolean = false,
    val hasFrontCamera: Boolean = false,
    val framesAnalyzed: Long = 0L,
    val lastFrameFormat: String = "YUV_420_888",
    val lastFrameRotationDegrees: Int = 0
)

data class HardwareProbeResult(
    val isEmulator: Boolean,
    val environmentLabel: String,
    val permissionGranted: Boolean,
    val permissionStatus: String,
    val hasCameraFeature: Boolean,
    val hasBackCamera: Boolean,
    val hasFrontCamera: Boolean,
    val cameraAvailabilityLabel: String,
    val cameraApiStatus: String,
    val probeError: String? = null
)

object CameraDiagnosticsInspector {

    /**
     * Detects standard Android emulators (including cloud/browser-streamed Android emulators
     * such as Cuttlefish, Goldfish, and Ranchu) without exposing raw Build properties.
     */
    fun isEmulatorEnvironment(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()

        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("test-keys") && (hardware.contains("ranchu") || hardware.contains("goldfish") || hardware.contains("cutf")) ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            model.contains("cuttlefish") ||
            manufacturer.contains("genymotion") ||
            (brand.startsWith("generic") && device.startsWith("generic")) ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            product.contains("simulator") ||
            product.contains("vsoc") ||
            product.contains("aosp_cf") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("cutf")
    }

    fun probeHardware(context: Context): HardwareProbeResult {
        val emulator = isEmulatorEnvironment()
        val permissionGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val permissionStatus = if (permissionGranted) "Granted" else "Not Granted / Denied"
        val hasCameraFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

        var hasBack = false
        var hasFront = false
        var probeError: String? = null

        try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (cameraManager != null) {
                for (id in cameraManager.cameraIdList) {
                    val chars = cameraManager.getCameraCharacteristics(id)
                    when (chars.get(CameraCharacteristics.LENS_FACING)) {
                        CameraCharacteristics.LENS_FACING_BACK -> hasBack = true
                        CameraCharacteristics.LENS_FACING_FRONT -> hasFront = true
                    }
                }
            }
        } catch (e: Exception) {
            probeError = sanitizeErrorMessage(e)
        }

        val availabilityLabel = when {
            emulator && (hasBack || hasFront) -> "Virtual Emulator Camera Only (No Physical Lens)"
            emulator -> "Unavailable in Browser Emulator"
            hasBack && hasFront -> "Rear & Front Cameras Available"
            hasBack -> "Rear Camera Available"
            hasFront -> "Front Camera Available"
            hasCameraFeature -> "Camera Feature Present (No Active Lens Reported)"
            else -> "No Camera Hardware Detected"
        }

        val apiStatus = when {
            probeError != null -> "Camera2 Query Error"
            emulator -> "CameraX Present (Emulator Camera Unsupported)"
            hasBack || hasFront -> "CameraX + Camera2 Ready"
            else -> "CameraX Present (No Physical Camera)"
        }

        val environmentLabel = if (emulator) {
            "Android Emulator (Live Camera Unsupported)"
        } else {
            "Physical Android Device"
        }

        return HardwareProbeResult(
            isEmulator = emulator,
            environmentLabel = environmentLabel,
            permissionGranted = permissionGranted,
            permissionStatus = permissionStatus,
            hasCameraFeature = hasCameraFeature,
            hasBackCamera = hasBack,
            hasFrontCamera = hasFront,
            cameraAvailabilityLabel = availabilityLabel,
            cameraApiStatus = apiStatus,
            probeError = probeError
        )
    }

    fun sanitizeErrorMessage(throwable: Throwable): String {
        val raw = throwable.localizedMessage?.trim().orEmpty()
        val simpleName = throwable::class.java.simpleName
        if (raw.isBlank()) return simpleName
        // Strip file paths or overly verbose stack details so no sensitive paths leak
        val cleaned = raw
            .replace(Regex("/[\\w./-]+"), "[path]")
            .take(140)
        return "$simpleName: $cleaned"
    }
}
