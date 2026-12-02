package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.StringsProvider
import com.example.core.configureAppCheck
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveScannerScreen
import com.example.ui.screens.ObjectDetailScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.theme.UniversalScannerTheme
import com.example.ui.viewmodel.ScannerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class MainTab(
    val routeId: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SCAN("scan", Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt),
    EXPLORE("explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    HISTORY("history", Icons.Filled.History, Icons.Outlined.History),
    ASSISTANT("assistant", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    PROFILE("profile", Icons.Filled.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before any UI, ViewModel, or Firebase call.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            AppRoot()
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        UniversalScannerTheme(themeMode = "light", isBengali = true) {
            Surface(modifier = Modifier.fillMaxSize()) {
                AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
            }
        }
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedUniversalScannerApp(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedUniversalScannerApp(currentUserId: String) {
    val context = LocalContext.current
    val viewModel: ScannerViewModel = viewModel(
        key = currentUserId,
        factory = ScannerViewModel.provideFactory(context)
    )

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val lang = profile.preferredLanguage.ifBlank { "bn" }
    val strings = StringsProvider.forLanguage(lang)

    var activeTab by remember { mutableStateOf(MainTab.SCAN) }
    var showingDetail by remember { mutableStateOf(false) }

    fun labelForTab(tab: MainTab): String = when (tab) {
        MainTab.SCAN -> strings.navScan
        MainTab.EXPLORE -> strings.navExplore
        MainTab.HISTORY -> strings.navHistory
        MainTab.ASSISTANT -> strings.navAssistant
        MainTab.PROFILE -> strings.navProfile
    }

    UniversalScannerTheme(
        themeMode = profile.themeMode,
        isBengali = lang == "bn"
    ) {
        if (showingDetail) {
            ObjectDetailScreen(
                viewModel = viewModel,
                onBack = { showingDetail = false },
                onOpenInAssistant = {
                    showingDetail = false
                    activeTab = MainTab.ASSISTANT
                }
            )
            return@UniversalScannerTheme
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            if (useNavigationRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = labelForTab(tab)
                                    )
                                },
                                label = { Text(labelForTab(tab), maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.routeId}")
                            )
                        }
                    }
                    Scaffold(
                        contentWindowInsets = if (activeTab == MainTab.SCAN) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            ActiveTabContent(
                                activeTab = activeTab,
                                viewModel = viewModel,
                                onOpenDetail = { showingDetail = true },
                                onSelectTab = { activeTab = it }
                            )
                        }
                    }
                }
            } else {
                Scaffold(
                    contentWindowInsets = if (activeTab == MainTab.SCAN) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                    bottomBar = {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = labelForTab(tab)
                                        )
                                    },
                                    label = { Text(labelForTab(tab), maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${tab.routeId}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        ActiveTabContent(
                            activeTab = activeTab,
                            viewModel = viewModel,
                            onOpenDetail = { showingDetail = true },
                            onSelectTab = { activeTab = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTabContent(
    activeTab: MainTab,
    viewModel: ScannerViewModel,
    onOpenDetail: () -> Unit,
    onSelectTab: (MainTab) -> Unit
) {
    when (activeTab) {
        MainTab.SCAN -> LiveScannerScreen(
            viewModel = viewModel,
            onOpenDetail = onOpenDetail,
            onOpenAssistant = { onSelectTab(MainTab.ASSISTANT) },
            onOpenHistory = { onSelectTab(MainTab.HISTORY) },
            onOpenProfile = { onSelectTab(MainTab.PROFILE) }
        )
        MainTab.EXPLORE -> ExploreScreen(
            viewModel = viewModel,
            onLaunchScanMode = { mode ->
                viewModel.setScanMode(mode)
                onSelectTab(MainTab.SCAN)
            },
            onOpenScanDetail = { scan ->
                viewModel.openDetailForHistoryScan(scan)
                onOpenDetail()
            }
        )
        MainTab.HISTORY -> HistoryScreen(
            viewModel = viewModel,
            onOpenScanDetail = { scan ->
                viewModel.openDetailForHistoryScan(scan)
                onOpenDetail()
            }
        )
        MainTab.ASSISTANT -> AssistantScreen(viewModel = viewModel)
        MainTab.PROFILE -> ProfileSettingsScreen(viewModel = viewModel)
    }
}
