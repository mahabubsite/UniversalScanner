package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.camera.CameraDiagnosticsState
import com.example.ui.theme.ReticleAmber
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.ReticleEmerald

/**
 * Shown on unsupported Android emulators (such as Google AI Studio's browser-based
 * Android preview emulator) where physical camera hardware is unavailable and the
 * virtual camera HAL only outputs synthetic colored-block test frames.
 */
@Composable
fun EmulatorCameraTestingScreen(
    diagnostics: CameraDiagnosticsState,
    isOnline: Boolean,
    lang: String,
    onPickImageForAi: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAssistant: () -> Unit,
    onInspectRawCameraFeed: () -> Unit
) {
    val isBn = lang == "bn"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1224),
                        Color(0xFF0F1D36),
                        Color(0xFF09101E)
                    )
                )
            )
            .padding(top = 126.dp, bottom = 92.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    RoundedCornerShape(20.dp)
                )
                .testTag("emulator_camera_testing_card")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ReticleAmber.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneAndroid,
                            contentDescription = null,
                            tint = ReticleAmber,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "ইমুলেটর ক্যামেরা সমর্থিত নয়" else "Emulator Camera Unsupported",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBn) "নেটিভ অ্যান্ড্রয়েড CameraX — বাস্তব ফোনের জন্য প্রস্তুত"
                            else "Native Android CameraX — Ready for Physical Phone",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = if (isBn) {
                        "Google AI Studio-এর ব্রাউজার-ভিত্তিক অ্যান্ড্রয়েড ইমুলেটরে বাস্তব ক্যামেরা ও ফটো ক্যাপচার সাপোর্ট নেই। ইমুলেটরে রঙিন ব্লক বা চেকারবোর্ড দেখা গেলে তা ভার্চুয়াল ক্যামেরা টেস্ট প্যাটার্ন—অ্যাপের রেন্ডারিং বাগ নয়।"
                    } else {
                        "Google AI Studio's browser-based Android emulator does not support physical camera hardware or live capture. Any colored blocks or checkerboard come from the emulator's virtual camera HAL, not a UI rendering bug."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Compact live status strip
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DiagnosticCompactRow(
                            label = if (isBn) "প্ল্যাটফর্ম" else "Platform",
                            value = diagnostics.platformLabel
                        )
                        DiagnosticCompactRow(
                            label = if (isBn) "ক্যামেরা API" else "Camera API",
                            value = diagnostics.cameraApiStatus
                        )
                        DiagnosticCompactRow(
                            label = if (isBn) "ক্যামেরা অনুমতি" else "Permission",
                            value = diagnostics.permissionStatus
                        )
                        DiagnosticCompactRow(
                            label = if (isBn) "Gemini AI" else "Gemini AI",
                            value = if (isOnline) {
                                if (isBn) "স্বাধীনভাবে সক্রিয়" else "Independent & Ready"
                            } else {
                                if (isBn) "অফলাইন" else "Offline"
                            }
                        )
                    }
                }

                // Primary action: test real Gemini visual analysis with Photo Picker
                Button(
                    onClick = onPickImageForAi,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("emulator_pick_photo_ai_btn")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isBn) "ছবি বেছে Gemini AI পরীক্ষা করুন"
                        else "Pick Photo to Test Gemini AI"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenDiagnostics,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("emulator_open_diagnostics_btn")
                    ) {
                        Icon(Icons.Default.Troubleshoot, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBn) "ডায়াগনস্টিকস" else "Diagnostics", maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = onOpenAssistant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("emulator_open_assistant_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBn) "AI সহায়ক" else "AI Assistant", maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = onInspectRawCameraFeed,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("emulator_inspect_raw_feed_btn")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isBn) "ভার্চুয়াল CameraX ফিড দেখুন (টেস্ট)"
                        else "Inspect Raw Virtual CameraX Feed"
                    )
                }

                Text(
                    text = if (isBn) {
                        "বাস্তব অ্যান্ড্রয়েড ফোনে টেস্ট করতে: AI Studio মেনু বা GitHub Actions থেকে APK এক্সপোর্ট করে ফোনে ইনস্টল করুন এবং ক্যামেরা অনুমতি দিন।"
                    } else {
                        "To test on a physical Android phone: export the APK from AI Studio or GitHub Actions, install on your phone, and grant Camera permission."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DiagnosticCompactRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Full Camera Diagnostics Card displaying all 8 required status readings without
 * exposing any sensitive device identifiers. Reusable in Settings and Scanner Sheet.
 */
@Composable
fun CameraDiagnosticsCard(
    diagnostics: CameraDiagnosticsState,
    isOnline: Boolean,
    lang: String,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = lang == "bn"
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .testTag("camera_diagnostics_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Troubleshoot,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "ক্যামেরা ডায়াগনস্টিকস" else "Camera Diagnostics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                FilledTonalButton(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("refresh_camera_diagnostics_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isBn) "রিফ্রেশ" else "Recheck")
                }
            }

            if (diagnostics.isEmulatorEnvironment) {
                Surface(
                    color = ReticleAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ReticleAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = ReticleAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBn) {
                                "ইমুলেটর শনাক্ত হয়েছে: লাইভ ক্যামেরা ও ক্যাপচার বাস্তব অ্যান্ড্রয়েড ফোনে APK ইনস্টল করে পরীক্ষা করতে হবে।"
                            } else {
                                "Emulator detected: live physical camera & capture require installing the APK on a real Android phone."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HorizontalDivider()

            DiagnosticItemRow(
                label = if (isBn) "অ্যাপ্লিকেশন প্ল্যাটফর্ম" else "Application Platform",
                value = "${diagnostics.platformLabel} • ${diagnostics.environmentLabel}",
                isHealthy = !diagnostics.isEmulatorEnvironment
            )
            DiagnosticItemRow(
                label = if (isBn) "ক্যামেরা API স্ট্যাটাস" else "Camera API Status",
                value = diagnostics.cameraApiStatus,
                isHealthy = !diagnostics.cameraApiStatus.contains("Error", ignoreCase = true)
            )
            DiagnosticItemRow(
                label = if (isBn) "ক্যামেরা অনুমতি স্ট্যাটাস" else "Camera Permission Status",
                value = diagnostics.permissionStatus,
                isHealthy = diagnostics.permissionStatus.equals("Granted", ignoreCase = true)
            )
            DiagnosticItemRow(
                label = if (isBn) "ক্যামেরা প্রাপ্যতা" else "Camera Availability",
                value = diagnostics.cameraAvailability,
                isHealthy = (diagnostics.hasBackCamera || diagnostics.hasFrontCamera) && !diagnostics.isEmulatorEnvironment
            )
            DiagnosticItemRow(
                label = if (isBn) "ক্যামেরা ইনিশিয়ালাইজেশন" else "Camera Initialization Status",
                value = diagnostics.initializationStatus,
                isHealthy = diagnostics.initializationStatus.startsWith("Initialized", ignoreCase = true)
            )
            DiagnosticItemRow(
                label = if (isBn) "প্রিভিউ স্ট্যাটাস" else "Preview Status",
                value = diagnostics.previewStatus,
                isHealthy = diagnostics.previewStatus.equals("Streaming Live", ignoreCase = true)
            )
            DiagnosticItemRow(
                label = if (isBn) "ডিটেকশন ইঞ্জিন স্ট্যাটাস" else "Detection Engine Status",
                value = diagnostics.detectionEngineStatus,
                isHealthy = diagnostics.detectionEngineStatus.startsWith("Active", ignoreCase = true)
            )
            DiagnosticItemRow(
                label = if (isBn) "সর্বশেষ ক্যামেরা ত্রুটি" else "Last Camera Error",
                value = diagnostics.lastCameraError,
                isHealthy = diagnostics.lastCameraError.equals("None", ignoreCase = true)
            )

            HorizontalDivider()

            DiagnosticItemRow(
                label = if (isBn) "Gemini AI ইঞ্জিন (স্বাধীন)" else "Gemini AI Engine (Independent)",
                value = if (isOnline) "Ready via Firebase AI Logic (No Camera Required)" else "Offline",
                isHealthy = isOnline
            )

            Text(
                text = if (isBn) {
                    "গোপনীয়তা নোট: কোনো সংবেদনশীল ডিভাইস আইডি, সিরিয়াল বা হার্ডওয়্যার ফিঙ্গারপ্রিন্ট এখানে দেখানো হয় না।"
                } else {
                    "Privacy note: No sensitive device identifiers, serial numbers, or hardware fingerprints are exposed."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DiagnosticItemRow(
    label: String,
    value: String,
    isHealthy: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isHealthy) Icons.Default.CheckCircle else Icons.Default.Info,
            contentDescription = null,
            tint = if (isHealthy) ReticleEmerald else ReticleAmber,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Full-screen overlay dialog invoked from LiveScannerScreen's HUD diagnostics button.
 */
@Composable
fun CameraDiagnosticsOverlay(
    diagnostics: CameraDiagnosticsState,
    isOnline: Boolean,
    lang: String,
    onRefresh: () -> Unit,
    onPickImageForAi: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val isBn = lang == "bn"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050B16))
            .statusBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = ReticleCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "ক্যামেরা টেস্ট ও ডায়াগনস্টিকস" else "Camera Testing & Diagnostics",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_diagnostics_overlay_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Diagnostics", tint = Color.White)
                }
            }

            CameraDiagnosticsCard(
                diagnostics = diagnostics,
                isOnline = isOnline,
                lang = lang,
                onRefresh = onRefresh
            )

            Button(
                onClick = {
                    onClose()
                    onPickImageForAi()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("diagnostics_pick_photo_btn")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (isBn) "গ্যালারি থেকে ছবি দিয়ে Gemini AI টেস্ট করুন"
                    else "Test Gemini AI Using Device Photo"
                )
            }
        }
    }
}
