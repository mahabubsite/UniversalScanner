package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.StringsProvider
import com.example.core.signOutUser
import com.example.data.model.PowerMode
import com.example.ui.viewmodel.ScannerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun ProfileSettingsScreen(
    viewModel: ScannerViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val diagnostics by viewModel.cameraDiagnostics.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val user = Firebase.auth.currentUser

    LaunchedEffect(Unit) {
        viewModel.refreshCameraDiagnostics(context)
    }

    val lang = profile.preferredLanguage.ifBlank { "bn" }
    val strings = StringsProvider.forLanguage(lang)

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.settingsTitle,
            style = MaterialTheme.typography.headlineMedium
        )

        // Account Card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.displayName?.takeIf { it.isNotBlank() } ?: profile.displayName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!user?.email.isNullOrBlank()) {
                        Text(
                            text = user?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (isOnline) strings.onlineMode else strings.offlineMode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Language Preference (Bengali default / English)
        SettingCard(title = strings.languageLabel) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = lang == "bn",
                    onClick = { viewModel.updateLanguage("bn") },
                    label = { Text("বাংলা (Bangladesh)") },
                    modifier = Modifier.testTag("settings_lang_bn")
                )
                FilterChip(
                    selected = lang == "en",
                    onClick = { viewModel.updateLanguage("en") },
                    label = { Text("English") },
                    modifier = Modifier.testTag("settings_lang_en")
                )
            }
        }

        // Theme Preference (Light default / Dark / System)
        SettingCard(title = strings.themeLabel) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "light" to (if (lang == "bn") "লাইট" else "Light"),
                    "dark" to (if (lang == "bn") "ডার্ক" else "Dark"),
                    "system" to (if (lang == "bn") "সিস্টেম" else "System")
                ).forEach { (code, label) ->
                    FilterChip(
                        selected = profile.themeMode == code,
                        onClick = { viewModel.updateTheme(code) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_theme_$code")
                    )
                }
            }
        }

        // Scanning Power / Accuracy Mode
        SettingCard(title = strings.powerModeLabel) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PowerMode.entries.forEach { pm ->
                    FilterChip(
                        selected = profile.powerMode == pm.code,
                        onClick = { viewModel.updatePowerMode(pm.code) },
                        label = { Text(pm.displayName(lang), style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("settings_power_${pm.code}")
                    )
                }
            }
        }

        // Currency Preference (BDT default / USD)
        SettingCard(title = strings.currencyLabel) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = profile.currency == "BDT",
                    onClick = { viewModel.updateCurrency("BDT") },
                    label = { Text("BDT (৳)") },
                    modifier = Modifier.testTag("settings_currency_bdt")
                )
                FilterChip(
                    selected = profile.currency == "USD",
                    onClick = { viewModel.updateCurrency("USD") },
                    label = { Text("USD ($)") },
                    modifier = Modifier.testTag("settings_currency_usd")
                )
            }
        }

        // Voice Auto-Speak Toggle
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.voiceAutoSpeakLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = profile.voiceAutoSpeak,
                    onCheckedChange = { viewModel.updateVoiceAutoSpeak(it) },
                    modifier = Modifier.testTag("settings_voice_auto_speak")
                )
            }
        }

        // Privacy & On-Device vs Cloud Transparency Card
        SettingCard(title = strings.privacyAndDataTitle) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.onDeviceVsCloudNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showClearHistoryDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_clear_history_btn")
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.clearAllHistory)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showDeleteAllDialog = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_delete_data_btn")
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.deleteAccountData)
            }
        }

        // Live Camera Diagnostics & Real Device Readiness Card
        CameraDiagnosticsCard(
            diagnostics = diagnostics,
            isOnline = isOnline,
            lang = lang,
            onRefresh = { viewModel.refreshCameraDiagnostics(context) }
        )

        // Cloud APK Build Info Card
        SettingCard(title = strings.cloudBuildTitle) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Default.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.cloudBuildInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Sign Out Button
        Button(
            onClick = {
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope
                )
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("settings_sign_out_btn")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.signOut)
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(strings.clearAllHistory) },
            text = {
                Text(
                    if (lang == "bn") "আপনার সব স্ক্যান ইতিহাস ও সংরক্ষিত বস্তু মুছে ফেলা হবে। নিশ্চিত কি?"
                    else "This permanently deletes all scan history and saved objects from your cloud account. Continue?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllHistory()
                        showClearHistoryDialog = false
                    }
                ) {
                    Text(if (lang == "bn") "মুছুন" else "Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(if (lang == "bn") "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text(strings.deleteAccountData) },
            text = {
                Text(
                    if (lang == "bn") "আপনার প্রোফাইল, স্ক্যান ইতিহাস, তুলনা ও AI কথোপকথন সব মুছে সাইন আউট করা হবে।"
                    else "This deletes your profile, scans, comparisons, and conversation history from Cloud Firestore and signs you out."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        viewModel.deleteAllCloudData {
                            signOutUser(credentialManager, scope)
                        }
                    }
                ) {
                    Text(if (lang == "bn") "সব মুছুন" else "Delete All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(if (lang == "bn") "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}
