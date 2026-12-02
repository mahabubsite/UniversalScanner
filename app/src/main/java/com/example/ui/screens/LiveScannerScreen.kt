package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.util.Size
import android.view.MotionEvent
import android.view.Surface as AndroidSurface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.camera.LiveVisionAnalyzer
import com.example.core.AppStrings
import com.example.core.StringsProvider
import com.example.data.model.DetectedOverlayObject
import com.example.data.model.PowerMode
import com.example.data.model.ScanMode
import com.example.data.model.ScanRecord
import com.example.ui.theme.GlassDarkScrim
import com.example.ui.theme.ReticleAmber
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.ReticleEmerald
import com.example.ui.viewmodel.ScannerUiState
import com.example.ui.viewmodel.ScannerViewModel
import java.util.concurrent.Executors
import kotlin.math.roundToInt

private const val TAG = "LiveScannerScreen"

@Composable
fun LiveScannerScreen(
    viewModel: ScannerViewModel,
    onOpenDetail: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val diagnostics by viewModel.cameraDiagnostics.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceController.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceController.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceController.partialTranscript.collectAsStateWithLifecycle()

    val lang = profile.preferredLanguage.ifBlank { "bn" }
    val strings = StringsProvider.forLanguage(lang)
    val powerMode = PowerMode.fromCode(profile.powerMode)

    var showDiagnosticsOverlay by remember { mutableStateOf(false) }
    var showRawEmulatorFeed by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        viewModel.updateCameraPermissionStatus(granted)
        viewModel.refreshCameraDiagnostics(context)
    }

    // Zero-permission Android Photo Picker so Gemini vision works independently of live camera
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
                }
                if (bitmap != null) {
                    viewModel.analyzePickedBitmap(bitmap)
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.voiceController.startListening(
                languageCode = lang,
                onResult = { transcript ->
                    viewModel.handleVoiceTranscriptOnScanner(
                        transcript = transcript,
                        onNavigateToDetail = onOpenDetail,
                        onNavigateToAssistant = onOpenAssistant,
                        onNavigateToHistory = onOpenHistory
                    )
                },
                onError = {}
            )
        }
    }

    // Probe camera hardware/emulator status and refresh permission when returning from Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val grantedNow = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                hasCameraPermission = grantedNow
                viewModel.updateCameraPermissionStatus(grantedNow)
                viewModel.refreshCameraDiagnostics(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Initial diagnostic probe + seamless camera permission request on physical devices
    LaunchedEffect(Unit) {
        viewModel.refreshCameraDiagnostics(context)
        viewModel.updateCameraPermissionStatus(hasCameraPermission)
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val isShowingEmulatorNotice = diagnostics.isEmulatorEnvironment && !showRawEmulatorFeed

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070C18))
    ) {
        if (hasCameraPermission) {
            // Keep native CameraX viewport active on physical devices (or when user opts to inspect raw emulator feed)
            if (!isShowingEmulatorNotice) {
                LiveCameraViewport(
                    viewModel = viewModel,
                    uiState = uiState,
                    powerMode = powerMode,
                    isEmulatorOverlayShowing = false
                )

                // Separate Compose layer for real-time AR Multi-Object Bounding Boxes & Floating Labels
                if (uiState.scanMode != ScanMode.TEXT && uiState.detectedObjects.isNotEmpty()) {
                    ArObjectOverlayLayer(
                        objects = uiState.detectedObjects,
                        selectedId = uiState.selectedTrackingId,
                        lang = lang,
                        onSelect = { viewModel.selectDetectedObject(it) }
                    )
                }
            } else {
                // Clear emulator camera testing screen explaining why browser emulator cannot access physical camera
                EmulatorCameraTestingScreen(
                    diagnostics = diagnostics,
                    isOnline = isOnline,
                    lang = lang,
                    onPickImageForAi = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenDiagnostics = {
                        viewModel.refreshCameraDiagnostics(context)
                        showDiagnosticsOverlay = true
                    },
                    onOpenAssistant = onOpenAssistant,
                    onInspectRawCameraFeed = { showRawEmulatorFeed = true }
                )
            }
        } else {
            CameraPermissionPrompt(
                strings = strings,
                lang = lang,
                onRequest = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenAppSettings = {
                    val settingsIntent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    runCatching { context.startActivity(settingsIntent) }
                },
                onOpenDiagnostics = {
                    viewModel.refreshCameraDiagnostics(context)
                    showDiagnosticsOverlay = true
                }
            )
        }

        // Top HUD: App emblem, title, live status, detected counter, Profile & Settings shortcuts
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = GlassDarkScrim,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.border(
                        1.dp,
                        Color.White.copy(alpha = 0.14f),
                        RoundedCornerShape(14.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_universal_scanner_fg_1796210528030),
                            contentDescription = strings.appTitle,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                !isOnline -> ReticleAmber
                                                uiState.isPaused -> Color.LightGray
                                                else -> ReticleEmerald
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = when {
                                        !isOnline -> strings.offlineMode
                                        uiState.isPaused -> strings.paused
                                        uiState.isAiAnalyzing -> strings.analyzing
                                        else -> strings.scanningLive
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (uiState.detectedObjects.isNotEmpty() && uiState.scanMode != ScanMode.TEXT) {
                        Surface(
                            color = ReticleCyan.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .border(1.dp, ReticleCyan.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                .clickable { viewModel.toggleObjectDrawer() }
                                .testTag("detected_counter_pill")
                        ) {
                            Text(
                                text = strings.objectsDetected(uiState.detectedObjects.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            viewModel.refreshCameraDiagnostics(context)
                            showDiagnosticsOverlay = true
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = GlassDarkScrim,
                            contentColor = ReticleCyan
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scanner_diagnostics_shortcut")
                    ) {
                        Icon(
                            Icons.Default.Troubleshoot,
                            contentDescription = if (lang == "bn") "ক্যামেরা ডায়াগনস্টিকস" else "Camera Diagnostics"
                        )
                    }

                    IconButton(
                        onClick = onOpenProfile,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = GlassDarkScrim,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scanner_settings_shortcut")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Selectable Scan Modes Rail (Auto Scan default)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(ScanMode.entries) { mode ->
                    val selected = uiState.scanMode == mode
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else GlassDarkScrim,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = if (selected) ReticleCyan else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { viewModel.setScanMode(mode) }
                            .testTag("scan_mode_${mode.code.lowercase()}")
                    ) {
                        Text(
                            text = mode.displayName(lang),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Offline / Error / Voice listening status pills
            if (!isOnline) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = Color(0xCC92400E),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.offlineMode,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }

            if (isListening) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (partialTranscript.isNotBlank()) partialTranscript else strings.listeningVoice,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            val toastMsg = uiState.errorMessage ?: uiState.bannerMessage
            if (toastMsg != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = if (uiState.errorMessage != null) Color(0xD9991B1B) else GlassDarkScrim,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable { viewModel.dismissBanner() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = toastMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Right-side Floating Scanner Controls Dock (hidden when Emulator Notice card fills center)
        if (hasCameraPermission && !isShowingEmulatorNotice) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ScannerControlFab(
                    icon = if (uiState.isFlashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = "Toggle Flash",
                    active = uiState.isFlashOn,
                    testTag = "control_flash",
                    onClick = { viewModel.toggleFlash() }
                )
                ScannerControlFab(
                    icon = Icons.Default.Cameraswitch,
                    contentDescription = "Switch Camera",
                    active = uiState.isFrontCamera,
                    testTag = "control_camera_switch",
                    onClick = { viewModel.switchCamera() }
                )
                ScannerControlFab(
                    icon = if (uiState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (uiState.isPaused) "Resume Scan" else "Pause Scan",
                    active = uiState.isPaused,
                    testTag = "control_pause_resume",
                    onClick = { viewModel.togglePause() }
                )
                ScannerControlFab(
                    icon = Icons.Default.FormatListBulleted,
                    contentDescription = "Detected Objects List",
                    active = uiState.showObjectListDrawer,
                    testTag = "control_object_list",
                    onClick = { viewModel.toggleObjectDrawer() }
                )
                ScannerControlFab(
                    icon = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = "Voice Command",
                    active = isListening,
                    testTag = "control_voice_cmd",
                    onClick = {
                        if (isListening) {
                            viewModel.voiceController.stopListening()
                        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            viewModel.voiceController.startListening(
                                languageCode = lang,
                                onResult = { transcript ->
                                    viewModel.handleVoiceTranscriptOnScanner(
                                        transcript = transcript,
                                        onNavigateToDetail = onOpenDetail,
                                        onNavigateToAssistant = onOpenAssistant,
                                        onNavigateToHistory = onOpenHistory
                                    )
                                },
                                onError = {}
                            )
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )
                // Power / Quality quick cycler pill
                Surface(
                    color = GlassDarkScrim,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                        .clickable {
                            val next = when (powerMode) {
                                PowerMode.BATTERY -> PowerMode.BALANCED
                                PowerMode.BALANCED -> PowerMode.ACCURATE
                                PowerMode.ACCURATE -> PowerMode.BATTERY
                            }
                            viewModel.updatePowerMode(next.code)
                        }
                        .testTag("control_power_mode")
                ) {
                    Text(
                        text = when (powerMode) {
                            PowerMode.BATTERY -> "ECO"
                            PowerMode.BALANCED -> "BAL"
                            PowerMode.ACCURATE -> "PRO"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ReticleCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Interactive Layer: Text/OCR Panel OR Selected Object Quick Card + Deep Scan Trigger
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.scanMode == ScanMode.TEXT) {
                LiveOcrTranslationPanel(
                    uiState = uiState,
                    strings = strings,
                    lang = lang,
                    isSpeaking = isSpeaking,
                    onSelectTargetLang = { viewModel.setOcrTargetLanguage(it) },
                    onTranslate = { viewModel.translateCurrentOcr() },
                    onSpeak = { text, targetLang -> viewModel.voiceController.speak(text, targetLang) },
                    onStopSpeak = { viewModel.voiceController.stopSpeaking() },
                    onCopy = { text ->
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Universal Scanner Translation", text))
                    }
                )
            } else {
                // Expandable Detected Objects Multi-Select Drawer
                AnimatedVisibility(
                    visible = uiState.showObjectListDrawer && uiState.detectedObjects.isNotEmpty(),
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut()
                ) {
                    DetectedObjectsDrawer(
                        objects = uiState.detectedObjects,
                        selectedId = uiState.selectedTrackingId,
                        lang = lang,
                        onSelect = { viewModel.selectDetectedObject(it) },
                        onOpenDetail = { obj -> viewModel.openDetailForOverlay(obj, onOpenDetail) },
                        onClose = { viewModel.toggleObjectDrawer() }
                    )
                }

                // Selected Object Quick Info Card
                val selected = uiState.selectedOverlay
                if (selected != null) {
                    QuickObjectInfoCard(
                        obj = selected,
                        allObjects = uiState.detectedObjects,
                        strings = strings,
                        lang = lang,
                        isAiAnalyzing = uiState.isAiAnalyzing,
                        onSelectObject = { viewModel.selectDetectedObject(it) },
                        onViewDetails = { viewModel.openDetailForOverlay(selected, onOpenDetail) },
                        onAskAi = {
                            viewModel.setAssistantContext(
                                ScanRecord(
                                    id = selected.linkedScanId.orEmpty(),
                                    name = selected.name,
                                    brand = selected.brand,
                                    category = selected.category.code,
                                    shortDescription = selected.shortDescription,
                                    confidence = selected.confidence.toDouble()
                                )
                            )
                            onOpenAssistant()
                        },
                        onSaveQuick = {
                            viewModel.toggleSavedScan(
                                ScanRecord(
                                    id = selected.linkedScanId.orEmpty(),
                                    name = selected.name,
                                    brand = selected.brand,
                                    category = selected.category.code,
                                    scanMode = uiState.scanMode.code,
                                    shortDescription = selected.shortDescription,
                                    confidence = selected.confidence.toDouble(),
                                    requiresVerification = selected.requiresVerification,
                                    saved = false
                                )
                            )
                        },
                        onDeepScan = { viewModel.triggerMultiObjectAiScan(isManual = true) }
                    )
                } else if (hasCameraPermission && !isShowingEmulatorNotice) {
                    // Clean minimal action bar when viewfinder is searching
                    Surface(
                        color = GlassDarkScrim,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.isAiAnalyzing) strings.analyzing else strings.tapObjectHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = { viewModel.triggerMultiObjectAiScan(isManual = true) },
                                enabled = !uiState.isAiAnalyzing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("deep_scan_button")
                            ) {
                                if (uiState.isAiAnalyzing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.deepScan)
                            }
                        }
                    }
                }
            }
        }

        // Subtle pill when viewing raw virtual emulator feed so user can return to emulator testing screen
        if (diagnostics.isEmulatorEnvironment && showRawEmulatorFeed && hasCameraPermission) {
            Surface(
                color = ReticleAmber.copy(alpha = 0.92f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 104.dp)
                    .clickable { showRawEmulatorFeed = false }
                    .testTag("emulator_raw_feed_banner")
            ) {
                Text(
                    text = if (lang == "bn") "ভার্চুয়াল ইমুলেটর ফিড (ফিরে যেতে ট্যাপ করুন)"
                    else "Virtual Emulator Feed — Tap to return to Testing Guide",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        if (showDiagnosticsOverlay) {
            CameraDiagnosticsOverlay(
                diagnostics = diagnostics,
                isOnline = isOnline,
                lang = lang,
                onRefresh = { viewModel.refreshCameraDiagnostics(context) },
                onPickImageForAi = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onClose = { showDiagnosticsOverlay = false }
            )
        }
    }
}

@Composable
private fun LiveCameraViewport(
    viewModel: ScannerViewModel,
    uiState: ScannerUiState,
    powerMode: PowerMode,
    isEmulatorOverlayShowing: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var boundCameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var boundImageAnalysis by remember { mutableStateOf<ImageAnalysis?>(null) }

    val analyzer = remember {
        LiveVisionAnalyzer(
            getScanMode = { viewModel.uiState.value.scanMode },
            getPowerMode = { viewModel.currentPowerMode() },
            isPaused = { viewModel.uiState.value.isPaused },
            isFrontCamera = { viewModel.uiState.value.isFrontCamera },
            onLocalObjectsDetected = { viewModel.onLocalMlKitObjectsDetected(it) },
            onLocalOcrDetected = { viewModel.onLocalOcrTextDetected(it) },
            onFrameSnapshotAvailable = { viewModel.onLiveFrameAvailable(it) },
            onFrameDiagnostics = { formatName, rotation ->
                viewModel.onAnalyzerFrameDiagnostics(formatName, rotation)
            },
            onAnalyzerError = { sanitizedError ->
                viewModel.onAnalyzerError(sanitizedError)
            }
        )
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // PERFORMANCE uses hardware-composited SurfaceView on real devices with automatic fallback
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        }
    }

    // Observe real PreviewView stream state for live diagnostics
    DisposableEffect(previewView, isEmulatorOverlayShowing) {
        val streamObserver = Observer<PreviewView.StreamState> { state ->
            viewModel.updatePreviewStreamState(
                isStreaming = state == PreviewView.StreamState.STREAMING,
                isEmulatorOverlayShowing = isEmulatorOverlayShowing
            )
        }
        previewView.previewStreamState.observeForever(streamObserver)
        onDispose {
            previewView.previewStreamState.removeObserver(streamObserver)
        }
    }

    // Strict CameraX lifecycle cleanup when leaving the scanner viewport
    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundImageAnalysis?.clearAnalyzer() }
            runCatching { boundCameraProvider?.unbindAll() }
            boundCamera = null
            boundImageAnalysis = null
            analyzer.close()
            cameraExecutor.shutdown()
            viewModel.onCameraReleased()
        }
    }

    // Apply torch state dynamically when supported by the active physical lens
    LaunchedEffect(uiState.isFlashOn, boundCamera) {
        runCatching {
            if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                boundCamera?.cameraControl?.enableTorch(uiState.isFlashOn)
            }
        }
    }

    LaunchedEffect(uiState.isFrontCamera, lifecycleOwner) {
        viewModel.updateCameraBindingState(
            apiStatus = "CameraX Initializing...",
            initStatus = "Binding Preview & ImageAnalysis...",
            clearError = false
        )
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                try {
                    val cameraProvider = providerFuture.get()
                    boundCameraProvider = cameraProvider

                    val targetRotation = previewView.display?.rotation ?: AndroidSurface.ROTATION_0

                    // 1. Dedicated Preview use case (decoupled from ImageAnalysis)
                    val preview = Preview.Builder()
                        .setTargetRotation(targetRotation)
                        .build()
                        .also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }

                    // 2. Separate ImageAnalysis use case using native YUV_420_888 & 720p resolution strategy
                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setTargetRotation(targetRotation)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also {
                            it.setAnalyzer(cameraExecutor, analyzer)
                        }
                    boundImageAnalysis = imageAnalysis

                    // 3. Verify lens availability with graceful rear <-> front fallback
                    val preferredSelector = if (uiState.isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val fallbackSelector = if (uiState.isFrontCamera) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }

                    val activeSelector = when {
                        cameraProvider.hasCamera(preferredSelector) -> preferredSelector
                        cameraProvider.hasCamera(fallbackSelector) -> fallbackSelector
                        else -> throw IllegalStateException("No available camera lens reported by CameraX.")
                    }

                    val lensLabel = if (activeSelector == CameraSelector.DEFAULT_FRONT_CAMERA) {
                        "Front Camera"
                    } else {
                        "Rear Camera"
                    }

                    cameraProvider.unbindAll()
                    boundCamera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        activeSelector,
                        preview,
                        imageAnalysis
                    )

                    viewModel.updateCameraBindingState(
                        apiStatus = "CameraX Ready (Camera2)",
                        initStatus = "Initialized ($lensLabel)",
                        detectionStatus = "Active (ML Kit YUV_420_888)",
                        clearError = true
                    )

                    // Tap-to-focus on live camera preview
                    previewView.setOnTouchListener { _, event ->
                        if (event.action == MotionEvent.ACTION_UP) {
                            val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                            val action = FocusMeteringAction.Builder(point).build()
                            runCatching { boundCamera?.cameraControl?.startFocusAndMetering(action) }
                        }
                        false
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "CameraX bind failed", e)
                    viewModel.onCameraBindingError(e)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun ArObjectOverlayLayer(
    objects: List<DetectedOverlayObject>,
    selectedId: String?,
    lang: String,
    onSelect: (String) -> Unit
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // Corner reticle bounding boxes drawn smoothly in Compose Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            objects.forEach { obj ->
                val isSelected = obj.trackingId == selectedId
                val left = (obj.normalizedBox.left * size.width).coerceIn(8f, size.width - 20f)
                val top = (obj.normalizedBox.top * size.height).coerceIn(8f, size.height - 20f)
                val right = (obj.normalizedBox.right * size.width).coerceIn(left + 20f, size.width - 8f)
                val bottom = (obj.normalizedBox.bottom * size.height).coerceIn(top + 20f, size.height - 8f)

                val color = when {
                    isSelected -> ReticleCyan
                    obj.requiresVerification -> ReticleAmber
                    else -> ReticleEmerald
                }
                drawOpticalReticle(
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    color = color,
                    strokeWidth = if (isSelected) 6f else 3.5f
                )
            }
        }

        // Smart non-overlapping floating pill labels
        val placedYs = mutableListOf<Float>()
        objects.forEach { obj ->
            val isSelected = obj.trackingId == selectedId
            val rawX = (obj.normalizedBox.left * widthPx).coerceIn(16f, (widthPx - 260f).coerceAtLeast(16f))
            var rawY = (obj.normalizedBox.top * heightPx - 46f).coerceIn(140f, (heightPx - 260f).coerceAtLeast(140f))
            while (placedYs.any { kotlin.math.abs(it - rawY) < 62f }) {
                rawY = (rawY + 64f).coerceAtMost(heightPx - 220f)
            }
            placedYs.add(rawY)

            Surface(
                color = if (isSelected) Color(0xEB0077B6) else GlassDarkScrim,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .offset { IntOffset(rawX.roundToInt(), rawY.roundToInt()) }
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) ReticleCyan else Color.White.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelect(obj.trackingId) }
                    .testTag("overlay_label_${obj.trackingId}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (obj.requiresVerification) ReticleAmber else ReticleEmerald)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = obj.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${(obj.confidence * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = ReticleCyan
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawOpticalReticle(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
    strokeWidth: Float
) {
    val corner = minOf((right - left) * 0.22f, (bottom - top) * 0.22f, 44f).coerceAtLeast(16f)
    // Top-left
    drawLine(color, Offset(left, top), Offset(left + corner, top), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(left, top), Offset(left, top + corner), strokeWidth, StrokeCap.Round)
    // Top-right
    drawLine(color, Offset(right - corner, top), Offset(right, top), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(right, top), Offset(right, top + corner), strokeWidth, StrokeCap.Round)
    // Bottom-left
    drawLine(color, Offset(left, bottom), Offset(left + corner, bottom), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(left, bottom - corner), Offset(left, bottom), strokeWidth, StrokeCap.Round)
    // Bottom-right
    drawLine(color, Offset(right - corner, bottom), Offset(right, bottom), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(right, bottom - corner), Offset(right, bottom), strokeWidth, StrokeCap.Round)
}

@Composable
private fun QuickObjectInfoCard(
    obj: DetectedOverlayObject,
    allObjects: List<DetectedOverlayObject>,
    strings: AppStrings,
    lang: String,
    isAiAnalyzing: Boolean,
    onSelectObject: (String) -> Unit,
    onViewDetails: () -> Unit,
    onAskAi: () -> Unit,
    onSaveQuick: () -> Unit,
    onDeepScan: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                RoundedCornerShape(18.dp)
            )
            .testTag("quick_object_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Multi-object switcher chips when 2+ objects are detected simultaneously
            if (allObjects.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(allObjects) { item ->
                        FilterChip(
                            selected = item.trackingId == obj.trackingId,
                            onClick = { onSelectObject(item.trackingId) },
                            label = {
                                Text(
                                    text = item.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = obj.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (obj.requiresVerification) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = strings.requiresVerificationBadge,
                                tint = ReticleAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(obj.category.displayName(lang))
                            if (!obj.brand.isNullOrBlank()) append(" • ${obj.brand}")
                            append(" • ${(obj.confidence * 100).roundToInt()}%")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onSaveQuick,
                    modifier = Modifier.testTag("quick_card_save_btn")
                ) {
                    Icon(
                        imageVector = if (obj.linkedScanId != null) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = strings.saveKnowledge,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (obj.shortDescription.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = obj.shortDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onViewDetails,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("view_details_button")
                ) {
                    Text(strings.viewDetails, maxLines = 1)
                }

                FilledTonalButton(
                    onClick = onAskAi,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("quick_ask_ai_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.askAi, maxLines = 1)
                }

                FilledTonalIconButton(
                    onClick = onDeepScan,
                    enabled = !isAiAnalyzing,
                    modifier = Modifier.testTag("rescan_scene_button")
                ) {
                    if (isAiAnalyzing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CameraAlt, contentDescription = strings.deepScan)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectedObjectsDrawer(
    objects: List<DetectedOverlayObject>,
    selectedId: String?,
    lang: String,
    onSelect: (String) -> Unit,
    onOpenDetail: (DetectedOverlayObject) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (lang == "bn") "শনাক্তকৃত বস্তুসমূহ (${objects.size})" else "Detected Objects (${objects.size})",
                    style = MaterialTheme.typography.titleSmall
                )
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(objects, key = { it.trackingId }) { obj ->
                    val isSelected = obj.trackingId == selectedId
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(obj.trackingId)
                                onOpenDetail(obj)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(obj.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    "${obj.category.displayName(lang)} • ${(obj.confidence * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (lang == "bn") "বিস্তারিত →" else "Details →",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveOcrTranslationPanel(
    uiState: ScannerUiState,
    strings: AppStrings,
    lang: String,
    isSpeaking: Boolean,
    onSelectTargetLang: (String) -> Unit,
    onTranslate: () -> Unit,
    onSpeak: (String, String) -> Unit,
    onStopSpeak: () -> Unit,
    onCopy: (String) -> Unit
) {
    val languages = listOf(
        "bn" to "বাংলা",
        "en" to "English",
        "ar" to "العربية",
        "hi" to "हिन्दी",
        "ja" to "日本語",
        "ko" to "한국어",
        "zh" to "中文",
        "fr" to "Français",
        "es" to "Español"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .testTag("live_ocr_panel")
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.sectionOcrTranslation,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Button(
                    onClick = onTranslate,
                    enabled = !uiState.isTranslatingOcr,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("translate_ocr_button")
                ) {
                    if (uiState.isTranslatingOcr) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(strings.translateNow)
                    }
                }
            }

            // Target output language selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(languages) { (code, label) ->
                    FilterChip(
                        selected = uiState.ocrTargetLanguage == code,
                        onClick = { onSelectTargetLang(code) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            val result = uiState.ocrResult
            if (result != null) {
                Text(
                    text = "${if (lang == "bn") "শনাক্ত ভাষা" else "Detected"}: ${result.detectedLanguage}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (lang == "bn") "মূল লেখা:" else "Original Text:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(text = result.originalText, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (lang == "bn") "অনুবাদ:" else "Translation:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = result.translatedText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (result.pronunciation.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${if (lang == "bn") "উচ্চারণ" else "Pronunciation"}: ${result.pronunciation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (result.sentenceExplanation.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = result.sentenceExplanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Word-by-word breakdown
                if (result.wordMeanings.isNotEmpty()) {
                    Text(
                        text = if (lang == "bn") "শব্দার্থ (Word-by-Word)" else "Word-by-Word Meanings",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    result.wordMeanings.take(6).forEach { wm ->
                        Text(
                            text = "• ${wm.word} → ${wm.meaning}" +
                                if (wm.pronunciation.isNotBlank()) " (${wm.pronunciation})" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onCopy(result.translatedText) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("copy_translation_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.copyText)
                    }
                    FilledTonalButton(
                        onClick = {
                            if (isSpeaking) onStopSpeak()
                            else onSpeak(result.translatedText, result.targetLanguage)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("speak_translation_button")
                    ) {
                        Icon(
                            if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isSpeaking) strings.stopSpeaking else strings.speakText)
                    }
                }
            } else {
                Text(
                    text = if (uiState.liveMlKitText.isNotBlank()) {
                        uiState.liveMlKitText.take(260)
                    } else if (lang == "bn") {
                        "যেকোনো সাইনবোর্ড, প্যাকেট, বই বা বিদেশি লেখার দিকে ক্যামেরা ধরুন। অফলাইন OCR তাৎক্ষণিক লেখা পড়বে এবং অনুবাদ বাটনে ট্যাপ করলে বাংলা/ইংরেজি অনুবাদ পাবেন।"
                    } else {
                        "Point camera at any signboard, label, document, or foreign packaging. On-device OCR captures text live; tap Translate for full multilingual translation & word meanings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ScannerControlFab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (active) MaterialTheme.colorScheme.primary else GlassDarkScrim,
            contentColor = Color.White
        ),
        modifier = Modifier
            .size(48.dp)
            .border(
                width = 1.dp,
                color = if (active) ReticleCyan else Color.White.copy(alpha = 0.22f),
                shape = CircleShape
            )
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun CameraPermissionPrompt(
    strings: AppStrings,
    lang: String,
    onRequest: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = strings.cameraPermissionTitle,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.cameraPermissionBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onRequest,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("grant_camera_permission_button")
                ) {
                    Text(strings.grantCameraPermission)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_app_settings_button")
                ) {
                    Text(if (lang == "bn") "অ্যাপ সেটিংস খুলুন" else "Open App Settings")
                }
                Spacer(modifier = Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = onOpenDiagnostics,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("permission_screen_diagnostics_button")
                ) {
                    Icon(Icons.Default.Troubleshoot, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (lang == "bn") "ক্যামেরা ডায়াগনস্টিকস দেখুন" else "View Camera Diagnostics")
                }
            }
        }
    }
}
