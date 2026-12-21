package com.omni.loud

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.IntegrationInstructions
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IntegrationInstructions
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.omni.loud.ui.screens.ConsoleScreen
import com.omni.loud.ui.screens.EqRackScreen
import com.omni.loud.ui.screens.MessengerReportScreen
import com.omni.loud.ui.theme.OmniColors
import com.omni.loud.ui.theme.OmniLoudTheme

private enum class OmniTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CONSOLE("Console", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "tab_console"),
    EQ("EQ & DSP", Icons.Rounded.Tune, Icons.Outlined.Tune, "tab_eq"),
    MESSENGER("Messenger", Icons.Rounded.IntegrationInstructions, Icons.Outlined.IntegrationInstructions, "tab_messenger")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            OmniLoudTheme {
                OmniLoudApp()
            }
        }
    }
}

@Composable
private fun OmniLoudApp(vm: OmniViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val state by vm.settingsState.collectAsStateWithLifecycle()
    val overlayRunning by vm.overlayRunning.collectAsStateWithLifecycle()
    val monitor by vm.monitorSnapshot.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(OmniTab.CONSOLE) }

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    // Refresh permission states when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }
            } else if (event == Lifecycle.Event.ON_STOP && monitor.mode == MonitorMode.LIVE_MIC) {
                vm.stopMonitor()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            vm.startLiveMicTest()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    }

    fun startOverlayWithChecks() {
        if (!Settings.canDrawOverlays(context)) {
            requestOverlayPermission()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.startOverlay()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OmniColors.Obsidian)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = OmniColors.Obsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = OmniColors.RackSurface,
                        tonalElevation = 0.dp
                    ) {
                        OmniTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OmniColors.Cyan,
                                    selectedTextColor = OmniColors.Cyan,
                                    unselectedIconColor = OmniColors.TextMuted,
                                    unselectedTextColor = OmniColors.TextMuted,
                                    indicatorColor = OmniColors.CyanDim
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = OmniColors.RackSurface) {
                        OmniTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = OmniColors.Cyan,
                                    selectedTextColor = OmniColors.Cyan,
                                    unselectedIconColor = OmniColors.TextMuted,
                                    unselectedTextColor = OmniColors.TextMuted,
                                    indicatorColor = OmniColors.CyanDim
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 720.dp)) {
                        when (currentTab) {
                            OmniTab.CONSOLE -> ConsoleScreen(
                                state = state,
                                monitor = monitor,
                                overlayRunning = overlayRunning,
                                hasOverlayPermission = hasOverlayPermission,
                                hasMicPermission = hasMicPermission,
                                hasNotificationPermission = hasNotificationPermission,
                                onToggleMaster = vm::setMasterEnabled,
                                onSelectPreset = vm::applyPreset,
                                onRequestOverlayPermission = ::requestOverlayPermission,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onStartOverlay = ::startOverlayWithChecks,
                                onStopOverlay = vm::stopOverlay,
                                onStartSyntheticTest = vm::startSyntheticTest,
                                onStartMicTest = {
                                    if (hasMicPermission) {
                                        vm.startLiveMicTest()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onStopMonitor = vm::stopMonitor
                            )
                            OmniTab.EQ -> EqRackScreen(
                                state = state,
                                onSelectPreset = vm::applyPreset,
                                onGainChange = vm::setGain,
                                onEqBandChange = vm::setEqBand,
                                onVoiceChange = vm::setVoiceEnhance,
                                onBassChange = vm::setBassBoost,
                                onGateChange = vm::setNoiseGate,
                                onDeEssChange = vm::setDeEsser,
                                onToggleAgc = vm::setAgcEnabled,
                                onToggleClipGuard = vm::setClippingProtection,
                                onCeilingChange = vm::setLimiterCeiling,
                                onResetDefaults = vm::resetDefaults
                            )
                            OmniTab.MESSENGER -> MessengerReportScreen()
                        }
                    }
                }
            }
        }
    }
}
