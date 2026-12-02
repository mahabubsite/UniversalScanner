package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.camera.CameraDiagnosticsInspector
import com.example.camera.CameraDiagnosticsState
import com.example.core.NetworkMonitor
import com.example.core.VoiceCommand
import com.example.core.VoiceController
import com.example.data.ai.AiIntelligenceService
import com.example.data.model.AssistantMessage
import com.example.data.model.DetectedOverlayObject
import com.example.data.model.ObjectComparison
import com.example.data.model.OcrTranslationResult
import com.example.data.model.PowerMode
import com.example.data.model.ScanMode
import com.example.data.model.ScanRecord
import com.example.data.model.UserProfile
import com.example.data.repository.FirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "ScannerViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class ScannerUiState(
    val scanMode: ScanMode = ScanMode.AUTO,
    val isPaused: Boolean = false,
    val isFlashOn: Boolean = false,
    val isFrontCamera: Boolean = false,
    val isAiAnalyzing: Boolean = false,
    val showObjectListDrawer: Boolean = false,
    val detectedObjects: List<DetectedOverlayObject> = emptyList(),
    val selectedTrackingId: String? = null,
    val liveMlKitText: String = "",
    val ocrTargetLanguage: String = "bn",
    val ocrResult: OcrTranslationResult? = null,
    val isTranslatingOcr: Boolean = false,
    val activeDetailScan: ScanRecord? = null,
    val isLoadingDetail: Boolean = false,
    val isRefreshingPrices: Boolean = false,
    val detailFollowUpAnswer: String = "",
    val isDetailAsking: Boolean = false,
    val isComparing: Boolean = false,
    val activeComparison: ObjectComparison? = null,
    val assistantContextScan: ScanRecord? = null,
    val streamingAssistantText: String = "",
    val isAssistantStreaming: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null
) {
    val selectedOverlay: DetectedOverlayObject?
        get() = detectedObjects.firstOrNull { it.trackingId == selectedTrackingId }
            ?: detectedObjects.firstOrNull()
}

class ScannerViewModel(
    private val repository: FirestoreRepository,
    private val aiService: AiIntelligenceService,
    networkMonitor: NetworkMonitor,
    val voiceController: VoiceController
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private val _cameraDiagnostics = MutableStateFlow(CameraDiagnosticsState())
    val cameraDiagnostics: StateFlow<CameraDiagnosticsState> = _cameraDiagnostics.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val userProfile: StateFlow<UserProfile> = repository.observeUserProfile()
        .map { it ?: UserProfile() }
        .catch { error ->
            unwrapFirestoreOrRethrow(error)
            emit(UserProfile())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserProfile())

    val scansState: StateFlow<DataUiState<List<ScanRecord>>> = repository.observeScans()
        .map<List<ScanRecord>, DataUiState<List<ScanRecord>>> { DataUiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrRethrow(error)
            emit(DataUiState.Error(root.message ?: "Failed to load scan history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val comparisonsState: StateFlow<DataUiState<List<ObjectComparison>>> = repository.observeComparisons()
        .map<List<ObjectComparison>, DataUiState<List<ObjectComparison>>> { DataUiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrRethrow(error)
            emit(DataUiState.Error(root.message ?: "Failed to load comparisons"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val conversationsState: StateFlow<DataUiState<List<AssistantMessage>>> = repository.observeConversations()
        .map<List<AssistantMessage>, DataUiState<List<AssistantMessage>>> { DataUiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrRethrow(error)
            emit(DataUiState.Error(root.message ?: "Failed to load conversation history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    // Latest live frame kept strictly in memory (never written to disk or continuously uploaded)
    private val latestFrameRef = AtomicReference<Bitmap?>(null)
    private var lastAutoAiScanAtMs = 0L
    private var aiFrameJob: Job? = null
    private var assistantStreamJob: Job? = null

    // Cache of AI-enriched labels so we don't re-query Gemini for the same live tracked box
    private val enrichedOverlayCache = mutableMapOf<String, DetectedOverlayObject>()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    fun currentLang(): String = userProfile.value.preferredLanguage.ifBlank { "bn" }
    fun currentPowerMode(): PowerMode = PowerMode.fromCode(userProfile.value.powerMode)
    fun currentCurrency(): String = userProfile.value.currency.ifBlank { "BDT" }

    // --- Camera Diagnostics Hooks (Privacy-Safe, Real Runtime State) ---

    fun refreshCameraDiagnostics(context: Context) {
        val probe = CameraDiagnosticsInspector.probeHardware(context)
        _cameraDiagnostics.update { current ->
            current.copy(
                isEmulatorEnvironment = probe.isEmulator,
                environmentLabel = probe.environmentLabel,
                cameraApiStatus = probe.cameraApiStatus,
                permissionStatus = probe.permissionStatus,
                cameraAvailability = probe.cameraAvailabilityLabel,
                hasBackCamera = probe.hasBackCamera,
                hasFrontCamera = probe.hasFrontCamera,
                lastCameraError = probe.probeError ?: current.lastCameraError
            )
        }
    }

    fun updateCameraPermissionStatus(granted: Boolean) {
        _cameraDiagnostics.update { current ->
            current.copy(
                permissionStatus = if (granted) "Granted" else "Denied",
                initializationStatus = if (!granted) "Waiting for Permission" else current.initializationStatus,
                previewStatus = if (!granted) "Blocked (No Permission)" else current.previewStatus
            )
        }
    }

    fun updateCameraBindingState(
        apiStatus: String,
        initStatus: String,
        detectionStatus: String? = null,
        clearError: Boolean = false
    ) {
        _cameraDiagnostics.update { current ->
            current.copy(
                cameraApiStatus = apiStatus,
                initializationStatus = initStatus,
                detectionEngineStatus = detectionStatus ?: current.detectionEngineStatus,
                lastCameraError = if (clearError) "None" else current.lastCameraError
            )
        }
    }

    fun updatePreviewStreamState(isStreaming: Boolean, isEmulatorOverlayShowing: Boolean = false) {
        _cameraDiagnostics.update { current ->
            val status = when {
                isStreaming && isEmulatorOverlayShowing -> "Virtual Emulator Stream (Hidden by Notice)"
                isStreaming -> "Streaming Live"
                else -> "Idle (Waiting for Surface)"
            }
            current.copy(previewStatus = status)
        }
    }

    fun onCameraReleased() {
        _cameraDiagnostics.update { current ->
            current.copy(
                initializationStatus = "Released (Lifecycle Inactive)",
                previewStatus = "Stopped",
                detectionEngineStatus = "Idle (Analyzer Cleared)"
            )
        }
    }

    fun onCameraBindingError(throwable: Throwable) {
        val sanitized = CameraDiagnosticsInspector.sanitizeErrorMessage(throwable)
        _cameraDiagnostics.update { current ->
            current.copy(
                cameraApiStatus = "CameraX Bind Error",
                initializationStatus = "Failed",
                previewStatus = "Unavailable",
                detectionEngineStatus = "Stopped",
                lastCameraError = sanitized
            )
        }
    }

    fun onAnalyzerFrameDiagnostics(formatName: String, rotationDegrees: Int) {
        _cameraDiagnostics.update { current ->
            val nextCount = current.framesAnalyzed + 1L
            current.copy(
                framesAnalyzed = nextCount,
                lastFrameFormat = formatName,
                lastFrameRotationDegrees = rotationDegrees,
                detectionEngineStatus = if (_uiState.value.isPaused) {
                    "Paused"
                } else {
                    "Active (ML Kit $formatName, ${rotationDegrees}°, #$nextCount)"
                }
            )
        }
    }

    fun onAnalyzerError(sanitizedError: String) {
        _cameraDiagnostics.update { current ->
            current.copy(
                detectionEngineStatus = "Analyzer Warning (Preview Unaffected)",
                lastCameraError = sanitizedError
            )
        }
    }

    /**
     * Runs real Gemini visual object identification on a user-selected photo
     * completely independently of live CameraX initialization (works on emulators too).
     */
    fun analyzePickedBitmap(bitmap: Bitmap) {
        latestFrameRef.set(bitmap)
        enrichedOverlayCache.clear()
        triggerMultiObjectAiScan(isManual = true)
    }

    // --- Live Camera Frame & On-Device Tracking Hooks ---

    fun onLiveFrameAvailable(bitmap: Bitmap) {
        latestFrameRef.set(bitmap)

        // Smart throttled AI identification — NEVER sends every frame to Gemini!
        // Also avoid auto-calling Gemini on synthetic emulator virtual-camera frames.
        val state = _uiState.value
        if (state.isPaused || state.scanMode == ScanMode.TEXT || !isOnline.value) return
        if (_cameraDiagnostics.value.isEmulatorEnvironment) return
        val interval = currentPowerMode().aiIntervalMs
        val now = System.currentTimeMillis()
        val hasUnenriched = state.detectedObjects.any { !it.enrichedByAi }

        // Automatically run smart Gemini multi-object enrichment when new unenriched objects appear or interval passes
        if (!state.isAiAnalyzing && (now - lastAutoAiScanAtMs >= interval) && (hasUnenriched || state.detectedObjects.isEmpty())) {
            if (currentPowerMode() != PowerMode.BATTERY || state.detectedObjects.isEmpty()) {
                triggerMultiObjectAiScan(isManual = false)
            }
        }
    }

    fun onLocalMlKitObjectsDetected(localObjects: List<DetectedOverlayObject>) {
        if (_uiState.value.isPaused || _uiState.value.scanMode == ScanMode.TEXT) return
        val now = System.currentTimeMillis()

        _uiState.update { current ->
            // Merge local ML Kit moving bounding boxes with cached AI identities + keep recent AI-only detections briefly
            val aiOnlyRecent = current.detectedObjects.filter {
                it.trackingId.startsWith("ai_") && (now - it.lastSeenAtMs) < 9000L
            }

            if (localObjects.isEmpty() && aiOnlyRecent.isNotEmpty()) {
                return@update current.copy(detectedObjects = aiOnlyRecent)
            }

            val merged = localObjects.map { mlObj ->
                val cached = enrichedOverlayCache[mlObj.trackingId]
                    ?: aiOnlyRecent.firstOrNull { iou(it.normalizedBox, mlObj.normalizedBox) > 0.35f }
                if (cached != null) {
                    mlObj.copy(
                        name = cached.name,
                        category = cached.category,
                        shortDescription = cached.shortDescription,
                        confidence = maxOf(mlObj.confidence, cached.confidence),
                        brand = cached.brand,
                        requiresVerification = cached.requiresVerification,
                        enrichedByAi = true,
                        linkedScanId = cached.linkedScanId
                    )
                } else mlObj
            }

            val combined = if (merged.isNotEmpty()) merged else aiOnlyRecent
            val selectedId = current.selectedTrackingId?.takeIf { id ->
                combined.any { it.trackingId == id }
            } ?: combined.firstOrNull()?.trackingId

            current.copy(
                detectedObjects = combined,
                selectedTrackingId = selectedId
            )
        }
    }

    fun onLocalOcrTextDetected(text: String) {
        if (_uiState.value.isPaused) return
        _uiState.update { state ->
            if (state.liveMlKitText == text) state
            else state.copy(liveMlKitText = text)
        }
    }

    /**
     * Triggers Gemini multimodal multi-object identification on the current live frame.
     */
    fun triggerMultiObjectAiScan(isManual: Boolean = true) {
        if (!isOnline.value) {
            if (isManual) {
                val msg = if (currentLang() == "bn") {
                    "ইন্টারনেট সংযোগ নেই। অফলাইনে লোকাল অবজেক্ট ট্র্যাকিং ও বেসিক OCR চালু আছে।"
                } else {
                    "Offline: local object tracking and basic OCR remain active. Reconnect for Gemini deep analysis."
                }
                _uiState.update { it.copy(bannerMessage = msg) }
            }
            return
        }
        val frame = latestFrameRef.get()
        if (frame == null) {
            if (isManual) {
                _uiState.update {
                    it.copy(
                        bannerMessage = if (currentLang() == "bn") "ক্যামেরা ফ্রেম প্রস্তুত হচ্ছে..."
                        else "Camera frame is initializing..."
                    )
                }
            }
            return
        }
        if (aiFrameJob?.isActive == true) return

        lastAutoAiScanAtMs = System.currentTimeMillis()
        aiFrameJob = viewModelScope.launch {
            _uiState.update { it.copy(isAiAnalyzing = true, errorMessage = null) }
            try {
                val identified = withContext(Dispatchers.IO) {
                    aiService.identifyObjectsInFrame(
                        frame = frame,
                        scanMode = _uiState.value.scanMode,
                        languageCode = currentLang()
                    )
                }
                if (identified.isNotEmpty()) {
                    identified.forEach { enrichedOverlayCache[it.trackingId] = it }
                    _uiState.update { state ->
                        val nextSelected = state.selectedTrackingId
                            ?.takeIf { id -> identified.any { it.trackingId == id } }
                            ?: identified.first().trackingId
                        state.copy(
                            detectedObjects = identified,
                            selectedTrackingId = nextSelected,
                            isAiAnalyzing = false
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isAiAnalyzing = false,
                            bannerMessage = if (isManual) {
                                if (currentLang() == "bn") "কোনো স্পষ্ট বস্তু পাওয়া যায়নি। ক্যামেরা কাছাকাছি নিন।"
                                else "No distinct object clearly visible. Move closer or improve lighting."
                            } else null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live multi-object AI scan failed", e)
                _uiState.update {
                    it.copy(
                        isAiAnalyzing = false,
                        errorMessage = if (isManual) (e.localizedMessage ?: "AI analysis failed") else null
                    )
                }
            }
        }
    }

    // --- Scanner Controls ---

    fun setScanMode(mode: ScanMode) {
        enrichedOverlayCache.clear()
        _uiState.update {
            it.copy(
                scanMode = mode,
                ocrResult = if (mode == ScanMode.TEXT) it.ocrResult else null,
                errorMessage = null
            )
        }
        if (mode != ScanMode.TEXT) {
            lastAutoAiScanAtMs = 0L
        }
    }

    fun togglePause() = _uiState.update { it.copy(isPaused = !it.isPaused) }
    fun setPaused(paused: Boolean) = _uiState.update { it.copy(isPaused = paused) }
    fun toggleFlash() = _uiState.update { it.copy(isFlashOn = !it.isFlashOn) }
    fun switchCamera() = _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera, isFlashOn = false) }
    fun toggleObjectDrawer() = _uiState.update { it.copy(showObjectListDrawer = !it.showObjectListDrawer) }
    fun selectDetectedObject(trackingId: String) = _uiState.update { it.copy(selectedTrackingId = trackingId) }
    fun setOcrTargetLanguage(code: String) = _uiState.update { it.copy(ocrTargetLanguage = code) }
    fun dismissBanner() = _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }

    // --- Live OCR & Translation ---

    fun translateCurrentOcr(saveToHistory: Boolean = true) {
        val state = _uiState.value
        val frame = latestFrameRef.get()
        val hint = state.liveMlKitText

        if (!isOnline.value) {
            if (hint.isNotBlank()) {
                _uiState.update {
                    it.copy(
                        ocrResult = OcrTranslationResult(
                            detectedLanguage = "On-Device OCR",
                            originalText = hint,
                            translatedText = if (currentLang() == "bn") "অফলাইনে অনুবাদ উপলব্ধ নয়। মূল লেখা নিচে দেখানো হলো।"
                            else "Translation requires internet. Original on-device OCR text is available.",
                            targetLanguage = state.ocrTargetLanguage,
                            fromOfflineMlKit = true
                        )
                    )
                }
            }
            return
        }

        if (frame == null && hint.isBlank()) {
            _uiState.update {
                it.copy(
                    bannerMessage = if (currentLang() == "bn") "কোনো লেখা শনাক্ত হয়নি। ক্যামেরা লেখার দিকে ধরুন।"
                    else "No text detected yet. Point camera at text or label."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isTranslatingOcr = true, errorMessage = null) }
            try {
                val result = withContext(Dispatchers.IO) {
                    aiService.extractAndTranslateText(
                        frame = frame,
                        onDeviceTextHint = hint,
                        targetLanguage = _uiState.value.ocrTargetLanguage
                    )
                }
                _uiState.update { it.copy(ocrResult = result, isTranslatingOcr = false) }
                if (saveToHistory && result.originalText.isNotBlank()) {
                    val scan = ScanRecord(
                        name = result.originalText.lines().firstOrNull()?.take(80) ?: "Scanned Text",
                        category = "TEXT",
                        scanMode = ScanMode.TEXT.code,
                        shortDescription = result.translatedText.take(280),
                        overview = result.sentenceExplanation,
                        extractedText = result.originalText,
                        translatedText = result.translatedText,
                        detectedLanguage = result.detectedLanguage,
                        confidence = 0.92,
                        requiresVerification = false
                    )
                    repository.createScan(scan)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "OCR translation failed", e)
                _uiState.update {
                    it.copy(
                        isTranslatingOcr = false,
                        errorMessage = e.localizedMessage ?: "Translation failed."
                    )
                }
            }
        }
    }

    // --- Progressive Object Detail & Deep Analysis ---

    fun openDetailForOverlay(overlay: DetectedOverlayObject, onReadyToNavigate: () -> Unit) {
        val prelim = ScanRecord(
            id = overlay.linkedScanId.orEmpty(),
            name = overlay.name,
            brand = overlay.brand,
            category = overlay.category.code,
            scanMode = _uiState.value.scanMode.code,
            shortDescription = overlay.shortDescription,
            confidence = overlay.confidence.toDouble(),
            requiresVerification = overlay.requiresVerification
        )
        _uiState.update {
            it.copy(
                activeDetailScan = prelim,
                assistantContextScan = prelim,
                detailFollowUpAnswer = "",
                isLoadingDetail = isOnline.value,
                errorMessage = null
            )
        }
        onReadyToNavigate()

        if (!isOnline.value) {
            _uiState.update {
                it.copy(
                    isLoadingDetail = false,
                    bannerMessage = if (currentLang() == "bn") "অফলাইন মোড: প্রাথমিক তথ্য দেখানো হচ্ছে।"
                    else "Offline mode: showing local preliminary identification."
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                val cropOrFrame = overlay.cropBitmap ?: latestFrameRef.get()
                val deep = withContext(Dispatchers.IO) {
                    aiService.analyzeObjectDeeply(
                        imageBitmap = cropOrFrame,
                        preliminaryName = overlay.name,
                        scanMode = _uiState.value.scanMode,
                        languageCode = currentLang(),
                        currency = currentCurrency()
                    )
                }
                val saveRes = repository.createScan(deep)
                val persisted = deep.copy(id = saveRes.getOrDefault(""))
                enrichedOverlayCache[overlay.trackingId] = overlay.copy(
                    name = persisted.name,
                    brand = persisted.brand,
                    shortDescription = persisted.shortDescription,
                    enrichedByAi = true,
                    linkedScanId = persisted.id.takeIf { it.isNotBlank() }
                )
                _uiState.update {
                    it.copy(
                        activeDetailScan = persisted,
                        assistantContextScan = persisted,
                        isLoadingDetail = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Deep object analysis failed", e)
                _uiState.update {
                    it.copy(
                        isLoadingDetail = false,
                        errorMessage = e.localizedMessage ?: "Deep analysis failed."
                    )
                }
            }
        }
    }

    fun openDetailForHistoryScan(scan: ScanRecord) {
        _uiState.update {
            it.copy(
                activeDetailScan = scan,
                assistantContextScan = scan,
                detailFollowUpAnswer = "",
                isLoadingDetail = false,
                errorMessage = null
            )
        }
    }

    fun refreshLivePricesForActiveDetail() {
        val scan = _uiState.value.activeDetailScan ?: return
        if (!isOnline.value) {
            _uiState.update {
                it.copy(
                    bannerMessage = if (currentLang() == "bn") "দাম খুঁজতে ইন্টারনেট সংযোগ প্রয়োজন।"
                    else "Internet connection is required for live price discovery."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingPrices = true, errorMessage = null) }
            try {
                val research = withContext(Dispatchers.IO) {
                    aiService.researchProductAndPrices(
                        name = scan.name,
                        brand = scan.brand,
                        model = scan.model,
                        currency = currentCurrency(),
                        languageCode = currentLang()
                    )
                }
                val updated = scan.copy(
                    estimatedPriceBdt = research.estimatedPriceRange,
                    priceSummary = research.priceSummary,
                    priceListings = research.listings.map { it.toFirestoreMap() },
                    alternatives = if (research.alternatives.isNotEmpty()) research.alternatives else scan.alternatives
                )
                _uiState.update {
                    it.copy(
                        activeDetailScan = updated,
                        assistantContextScan = updated,
                        isRefreshingPrices = false
                    )
                }
                if (updated.id.isNotBlank()) {
                    repository.updateScanEnrichment(updated.id, updated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live price discovery failed", e)
                _uiState.update {
                    it.copy(
                        isRefreshingPrices = false,
                        errorMessage = e.localizedMessage ?: "Price lookup failed."
                    )
                }
            }
        }
    }

    fun askAboutActiveObject(question: String) {
        val scan = _uiState.value.activeDetailScan ?: return
        if (question.isBlank() || !isOnline.value) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDetailAsking = true, detailFollowUpAnswer = "", errorMessage = null) }
            try {
                aiService.streamAssistantAnswer(
                    question = question,
                    activeObject = scan,
                    history = emptyList(),
                    languageCode = currentLang(),
                    currency = currentCurrency()
                ).collect { chunk ->
                    _uiState.update { it.copy(detailFollowUpAnswer = chunk) }
                }
                _uiState.update { it.copy(isDetailAsking = false) }
                if (userProfile.value.voiceAutoSpeak && _uiState.value.detailFollowUpAnswer.isNotBlank()) {
                    voiceController.speak(_uiState.value.detailFollowUpAnswer, currentLang())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Detail follow-up failed", e)
                _uiState.update {
                    it.copy(
                        isDetailAsking = false,
                        errorMessage = e.localizedMessage ?: "Failed to answer question."
                    )
                }
            }
        }
    }

    fun toggleSavedScan(scan: ScanRecord) {
        val nextSaved = !scan.saved
        viewModelScope.launch {
            if (scan.id.isBlank()) {
                val created = repository.createScan(scan.copy(saved = true))
                created.onSuccess { newId ->
                    _uiState.update { state ->
                        if (state.activeDetailScan?.name == scan.name) {
                            state.copy(activeDetailScan = scan.copy(id = newId, saved = true))
                        } else state
                    }
                }.onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage) }
                }
            } else {
                val res = repository.toggleScanSaved(scan.id, nextSaved)
                res.onSuccess {
                    _uiState.update { state ->
                        if (state.activeDetailScan?.id == scan.id) {
                            state.copy(activeDetailScan = state.activeDetailScan.copy(saved = nextSaved))
                        } else state
                    }
                }.onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage) }
                }
            }
        }
    }

    fun deleteScan(scanId: String) {
        viewModelScope.launch {
            repository.deleteScan(scanId).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    // --- Object Comparison ---

    fun compareScans(scans: List<ScanRecord>) {
        if (scans.size !in 2..4) return
        if (!isOnline.value) {
            _uiState.update {
                it.copy(
                    bannerMessage = if (currentLang() == "bn") "তুলনা করতে ইন্টারনেট সংযোগ প্রয়োজন।"
                    else "Internet connection is required to generate AI comparison."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isComparing = true, errorMessage = null) }
            try {
                val result = withContext(Dispatchers.IO) {
                    aiService.compareObjects(
                        scans = scans,
                        languageCode = currentLang(),
                        currency = currentCurrency()
                    )
                }
                val model = ObjectComparison(
                    title = result.title,
                    objectIds = scans.map { it.id.ifBlank { it.name.take(30) } },
                    objectNames = scans.map { it.name },
                    summary = result.summary,
                    winnerVerdict = result.winnerVerdict,
                    dimensions = result.dimensions.map { it.toFirestoreMap() }
                )
                val savedId = repository.createComparison(model).getOrDefault("")
                _uiState.update {
                    it.copy(
                        isComparing = false,
                        activeComparison = model.copy(id = savedId)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Comparison failed", e)
                _uiState.update {
                    it.copy(
                        isComparing = false,
                        errorMessage = e.localizedMessage ?: "Comparison failed."
                    )
                }
            }
        }
    }

    fun openComparison(comparison: ObjectComparison) =
        _uiState.update { it.copy(activeComparison = comparison) }

    fun closeComparison() = _uiState.update { it.copy(activeComparison = null) }

    fun deleteComparison(id: String) {
        viewModelScope.launch {
            repository.deleteComparison(id)
        }
    }

    // --- Conversational AI Assistant ---

    fun setAssistantContext(scan: ScanRecord?) =
        _uiState.update { it.copy(assistantContextScan = scan) }

    fun sendAssistantMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        if (!isOnline.value) {
            _uiState.update {
                it.copy(
                    bannerMessage = if (currentLang() == "bn") "AI সহায়ক ব্যবহার করতে ইন্টারনেট সংযোগ প্রয়োজন।"
                    else "Internet connection is required for AI Assistant."
                )
            }
            return
        }

        assistantStreamJob?.cancel()
        assistantStreamJob = viewModelScope.launch {
            val lang = currentLang()
            val ctx = _uiState.value.assistantContextScan
            val existingHistory = (conversationsState.value as? DataUiState.Success)?.data.orEmpty()

            repository.addConversationMessage(
                role = "user",
                text = trimmed,
                language = lang,
                contextObjectId = ctx?.id,
                contextObjectName = ctx?.name
            )

            _uiState.update {
                it.copy(
                    isAssistantStreaming = true,
                    streamingAssistantText = "",
                    errorMessage = null
                )
            }

            try {
                var finalAnswer = ""
                aiService.streamAssistantAnswer(
                    question = trimmed,
                    activeObject = ctx,
                    history = existingHistory,
                    languageCode = lang,
                    currency = currentCurrency()
                ).collect { chunk ->
                    finalAnswer = chunk
                    _uiState.update { it.copy(streamingAssistantText = chunk) }
                }

                if (finalAnswer.isNotBlank()) {
                    repository.addConversationMessage(
                        role = "model",
                        text = finalAnswer,
                        language = lang,
                        contextObjectId = ctx?.id,
                        contextObjectName = ctx?.name
                    )
                    if (userProfile.value.voiceAutoSpeak) {
                        voiceController.speak(finalAnswer, lang)
                    }
                }
                _uiState.update {
                    it.copy(isAssistantStreaming = false, streamingAssistantText = "")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant send failed", e)
                _uiState.update {
                    it.copy(
                        isAssistantStreaming = false,
                        streamingAssistantText = "",
                        errorMessage = e.localizedMessage ?: "Assistant failed to respond."
                    )
                }
            }
        }
    }

    fun clearAssistantHistory() {
        viewModelScope.launch {
            repository.clearConversations()
        }
    }

    // --- Voice Command Dispatcher ---

    fun handleVoiceTranscriptOnScanner(
        transcript: String,
        onNavigateToDetail: () -> Unit,
        onNavigateToAssistant: () -> Unit,
        onNavigateToHistory: () -> Unit
    ) {
        when (val cmd = VoiceController.parseCommand(transcript)) {
            VoiceCommand.StartScanning -> setPaused(false)
            VoiceCommand.StopScanning -> setPaused(true)
            VoiceCommand.TranslateText -> {
                setScanMode(ScanMode.TEXT)
                translateCurrentOcr()
            }
            VoiceCommand.WhatIsThis -> triggerMultiObjectAiScan(isManual = true)
            VoiceCommand.ExplainObject -> {
                val sel = _uiState.value.selectedOverlay
                if (sel != null) openDetailForOverlay(sel, onNavigateToDetail)
                else triggerMultiObjectAiScan(isManual = true)
            }
            VoiceCommand.FindPrice -> {
                val sel = _uiState.value.selectedOverlay
                if (sel != null) {
                    openDetailForOverlay(sel) {
                        onNavigateToDetail()
                        refreshLivePricesForActiveDetail()
                    }
                } else {
                    triggerMultiObjectAiScan(isManual = true)
                }
            }
            VoiceCommand.SaveObject -> {
                val sel = _uiState.value.selectedOverlay
                if (sel != null) {
                    viewModelScope.launch {
                        repository.createScan(
                            ScanRecord(
                                name = sel.name,
                                brand = sel.brand,
                                category = sel.category.code,
                                scanMode = _uiState.value.scanMode.code,
                                shortDescription = sel.shortDescription,
                                confidence = sel.confidence.toDouble(),
                                requiresVerification = sel.requiresVerification,
                                saved = true
                            )
                        ).onSuccess {
                            _uiState.update {
                                it.copy(
                                    bannerMessage = if (currentLang() == "bn") "'${sel.name}' সংরক্ষিত হয়েছে!"
                                    else "Saved '${sel.name}' to knowledge base!"
                                )
                            }
                        }
                    }
                }
            }
            VoiceCommand.CompareProducts -> onNavigateToHistory()
            is VoiceCommand.FreeQuery -> {
                val sel = _uiState.value.selectedOverlay
                if (sel != null && _uiState.value.assistantContextScan == null) {
                    setAssistantContext(
                        ScanRecord(
                            name = sel.name,
                            brand = sel.brand,
                            category = sel.category.code,
                            shortDescription = sel.shortDescription,
                            confidence = sel.confidence.toDouble()
                        )
                    )
                }
                onNavigateToAssistant()
                sendAssistantMessage(cmd.query)
            }
        }
    }

    // --- User Preferences & Privacy Controls ---

    fun updateLanguage(lang: String) {
        viewModelScope.launch {
            repository.updatePreferences(preferredLanguage = lang)
            _uiState.update { it.copy(ocrTargetLanguage = lang) }
        }
    }

    fun updateTheme(theme: String) {
        viewModelScope.launch { repository.updatePreferences(themeMode = theme) }
    }

    fun updatePowerMode(power: String) {
        viewModelScope.launch { repository.updatePreferences(powerMode = power) }
    }

    fun updateCurrency(currency: String) {
        viewModelScope.launch { repository.updatePreferences(currency = currency) }
    }

    fun updateVoiceAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { repository.updatePreferences(voiceAutoSpeak = enabled) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllScans().onSuccess {
                _uiState.update {
                    it.copy(
                        bannerMessage = if (currentLang() == "bn") "সব স্ক্যান ইতিহাস মুছে ফেলা হয়েছে।"
                        else "All scan history cleared."
                    )
                }
            }
        }
    }

    fun deleteAllCloudData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData().onSuccess {
                onDone()
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    private fun unwrapFirestoreOrRethrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private fun iou(a: RectF, b: RectF): Float {
        val interLeft = maxOf(a.left, b.left)
        val interTop = maxOf(a.top, b.top)
        val interRight = minOf(a.right, b.right)
        val interBottom = minOf(a.bottom, b.bottom)
        val interW = (interRight - interLeft).coerceAtLeast(0f)
        val interH = (interBottom - interTop).coerceAtLeast(0f)
        val interArea = interW * interH
        val unionArea = (a.width() * a.height()) + (b.width() * b.height()) - interArea
        return if (unionArea <= 0f) 0f else interArea / unionArea
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                ScannerViewModel(
                    repository = FirestoreRepository(appCtx),
                    aiService = AiIntelligenceService(),
                    networkMonitor = NetworkMonitor(appCtx),
                    voiceController = VoiceController(appCtx)
                )
            }
        }
    }
}
