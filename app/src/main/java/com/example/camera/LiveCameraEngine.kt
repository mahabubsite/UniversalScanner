package com.example.camera

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.RectF
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.data.model.DetectedOverlayObject
import com.example.data.model.PowerMode
import com.example.data.model.ScanCategory
import com.example.data.model.ScanMode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "LiveCameraAnalyzer"
private const val MAX_SNAPSHOT_DIMENSION = 1024

/**
 * Real-time on-device CameraX ImageAnalysis.Analyzer combining:
 * 1. Native YUV_420_888 frame validation + image rotation handling
 * 2. ML Kit STREAM_MODE multi-object detection & tracking (0 cloud cost, smooth tracking IDs)
 * 3. ML Kit live on-device OCR text recognition (works offline)
 * 4. Adaptive frame throttling based on PowerMode + downscaled upright Bitmap delivery for Gemini.
 *
 * Kept strictly decoupled from CameraX Preview so any analysis error never breaks the live preview.
 */
class LiveVisionAnalyzer(
    private val getScanMode: () -> ScanMode,
    private val getPowerMode: () -> PowerMode,
    private val isPaused: () -> Boolean,
    private val isFrontCamera: () -> Boolean,
    private val onLocalObjectsDetected: (List<DetectedOverlayObject>) -> Unit,
    private val onLocalOcrDetected: (String) -> Unit,
    private val onFrameSnapshotAvailable: (Bitmap) -> Unit,
    private val onFrameDiagnostics: (formatName: String, rotationDegrees: Int) -> Unit = { _, _ -> },
    private val onAnalyzerError: (String) -> Unit = {}
) : ImageAnalysis.Analyzer {

    private val objectDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )

    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private val isClosed = AtomicBoolean(false)
    private val isProcessing = AtomicBoolean(false)
    private val lastFrameProcessedAt = AtomicLong(0L)
    private val lastSnapshotCapturedAt = AtomicLong(0L)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed.get() || isPaused()) {
            imageProxy.close()
            return
        }

        val now = System.currentTimeMillis()
        val throttleMs = getPowerMode().localFrameThrottleMs
        if (now - lastFrameProcessedAt.get() < throttleMs || !isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        lastFrameProcessedAt.set(now)
        val rotation = imageProxy.imageInfo.rotationDegrees
        val formatName = when (imageProxy.format) {
            ImageFormat.YUV_420_888 -> "YUV_420_888"
            ImageFormat.NV21 -> "NV21"
            else -> "Format(${imageProxy.format})"
        }
        onFrameDiagnostics(formatName, rotation)

        // Capture a lightweight upright & downscaled Bitmap periodically for Gemini deep analysis
        if (now - lastSnapshotCapturedAt.get() >= 950L) {
            lastSnapshotCapturedAt.set(now)
            runCatching {
                val rawBitmap = imageProxy.toBitmap()
                val upright = transformAndScaleBitmap(
                    source = rawBitmap,
                    degrees = rotation,
                    flipHorizontal = isFrontCamera(),
                    maxDimension = MAX_SNAPSHOT_DIMENSION
                )
                if (upright !== rawBitmap && !rawBitmap.isRecycled) {
                    rawBitmap.recycle()
                }
                onFrameSnapshotAvailable(upright)
            }.onFailure { err ->
                Log.w(TAG, "Frame bitmap conversion skipped: ${err.message}")
            }
        }

        val inputImage = try {
            InputImage.fromMediaImage(mediaImage, rotation)
        } catch (e: Exception) {
            Log.e(TAG, "InputImage creation failed", e)
            onAnalyzerError(CameraDiagnosticsInspector.sanitizeErrorMessage(e))
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        val uprightWidth = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
        val uprightHeight = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
        val mode = getScanMode()

        if (mode == ScanMode.TEXT) {
            textRecognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    if (isClosed.get()) return@addOnSuccessListener
                    val cleaned = visionText.text.trim()
                    if (cleaned.isNotBlank()) {
                        onLocalOcrDetected(cleaned)
                    }
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Local ML Kit OCR error: ${e.message}")
                    onAnalyzerError(CameraDiagnosticsInspector.sanitizeErrorMessage(e))
                }
                .addOnCompleteListener {
                    isProcessing.set(false)
                    imageProxy.close()
                }
        } else {
            objectDetector.process(inputImage)
                .addOnSuccessListener { detected ->
                    if (isClosed.get()) return@addOnSuccessListener
                    val mapped = mapMlKitObjects(
                        detected = detected,
                        imageWidth = uprightWidth.coerceAtLeast(1),
                        imageHeight = uprightHeight.coerceAtLeast(1),
                        mirrorX = isFrontCamera(),
                        timestamp = now
                    )
                    onLocalObjectsDetected(mapped)
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Local ML Kit object detection error: ${e.message}")
                    onAnalyzerError(CameraDiagnosticsInspector.sanitizeErrorMessage(e))
                }
                .addOnCompleteListener {
                    isProcessing.set(false)
                    imageProxy.close()
                }
        }
    }

    private fun mapMlKitObjects(
        detected: List<DetectedObject>,
        imageWidth: Int,
        imageHeight: Int,
        mirrorX: Boolean,
        timestamp: Long
    ): List<DetectedOverlayObject> {
        return detected.mapIndexed { idx, obj ->
            val rect = obj.boundingBox
            var left = (rect.left.toFloat() / imageWidth).coerceIn(0f, 1f)
            val top = (rect.top.toFloat() / imageHeight).coerceIn(0f, 1f)
            var right = (rect.right.toFloat() / imageWidth).coerceIn(0f, 1f)
            val bottom = (rect.bottom.toFloat() / imageHeight).coerceIn(0f, 1f)
            if (mirrorX) {
                val newLeft = 1f - right
                val newRight = 1f - left
                left = newLeft.coerceIn(0f, 1f)
                right = newRight.coerceIn(0f, 1f)
            }

            val topLabel = obj.labels.maxByOrNull { it.confidence }
            val rawLabelText = topLabel?.text?.takeIf { it.isNotBlank() } ?: "Detected Object"
            val mappedCategory = when (rawLabelText.lowercase()) {
                "fashion good" -> ScanCategory.FASHION
                "food" -> ScanCategory.FOOD
                "home good" -> ScanCategory.PRODUCT
                "plant" -> ScanCategory.NATURE
                else -> ScanCategory.OTHER
            }
            val trackKey = obj.trackingId?.let { "ml_$it" } ?: "ml_tmp_$idx"

            DetectedOverlayObject(
                trackingId = trackKey,
                normalizedBox = RectF(left, top, right, bottom),
                name = rawLabelText,
                category = mappedCategory,
                shortDescription = "Tap for AI Deep Identification",
                confidence = topLabel?.confidence ?: 0.55f,
                enrichedByAi = false,
                lastSeenAtMs = timestamp
            )
        }
    }

    private fun transformAndScaleBitmap(
        source: Bitmap,
        degrees: Int,
        flipHorizontal: Boolean,
        maxDimension: Int
    ): Bitmap {
        val largestSide = maxOf(source.width, source.height)
        val scale = if (largestSide > maxDimension) {
            maxDimension.toFloat() / largestSide.toFloat()
        } else {
            1f
        }
        if (degrees == 0 && !flipHorizontal && scale == 1f) return source

        val matrix = Matrix().apply {
            if (scale != 1f) postScale(scale, scale)
            if (degrees != 0) postRotate(degrees.toFloat())
            if (flipHorizontal) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun close() {
        isClosed.set(true)
        runCatching { objectDetector.close() }
        runCatching { textRecognizer.close() }
    }
}
