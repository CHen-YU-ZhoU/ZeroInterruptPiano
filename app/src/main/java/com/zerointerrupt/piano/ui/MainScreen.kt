package com.zerointerrupt.piano.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerointerrupt.piano.model.AppThemeMode
import com.zerointerrupt.piano.model.CalibrationGrid
import com.zerointerrupt.piano.model.CalibrationProfile
import com.zerointerrupt.piano.model.KeyboardMode
import com.zerointerrupt.piano.model.PianoScore
import com.zerointerrupt.piano.model.PianoSettings
import com.zerointerrupt.piano.model.TrashedCalibrationProfileEntry
import com.zerointerrupt.piano.model.TrashedScoreEntry
import com.zerointerrupt.piano.player.OverlayMode
import com.zerointerrupt.piano.player.PlaybackSnapshot
import com.zerointerrupt.piano.rpc.RpcConnectionProbe
import com.zerointerrupt.piano.ui.components.AnimatedPianoTabIcon
import com.zerointerrupt.piano.ui.tabs.CalibrationTab
import com.zerointerrupt.piano.ui.tabs.HomeTab
import com.zerointerrupt.piano.ui.tabs.PianoSetupWizardBottomSheet
import com.zerointerrupt.piano.ui.tabs.ScoresTab
import com.zerointerrupt.piano.ui.tabs.TuningTab

private val NavPillExpandEasing = CubicBezierEasing(0.18f, 0.88f, 0.24f, 1f)

enum class PianoMainTab(val label: String) {
    HOME("启动"),
    SCORES("曲目"),
    CALIBRATION("校准"),
    TUNING("连接调优")
}

data class PianoUiCallbacks(
    val onSelectScore: (String) -> Unit,
    val onDeleteScore: (String) -> Unit,
    val onImportFile: (KeyboardMode) -> Unit,
    val onRestoreTrashedScore: (TrashedScoreEntry) -> Unit = {},
    val onPermanentlyDeleteTrashedScore: (TrashedScoreEntry) -> Unit = {},
    val onEmptyScoreTrash: () -> Unit = {},
    val onTogglePlayPause: () -> Unit,
    val onStopPlayback: () -> Unit,
    val onSeek: (Long) -> Unit,
    val onSpeedChange: (Float) -> Unit,
    val onOpenCalibrationOverlay: () -> Unit,
    val onOpenManualCalibrationOverlay: () -> Unit,
    val onSelectCalibrationProfile: (String) -> Unit,
    val onCreateCalibrationProfile: (name: String, copyCurrent: Boolean, keyboardMode: KeyboardMode) -> Unit,
    val onRenameCalibrationProfile: (profileId: String, newName: String) -> Unit,
    val onDeleteCalibrationProfile: (profileId: String) -> Unit,
    val onRestoreTrashedCalibrationProfile: (TrashedCalibrationProfileEntry) -> Unit = {},
    val onPermanentlyDeleteTrashedCalibrationProfile: (TrashedCalibrationProfileEntry) -> Unit = {},
    val onEmptyCalibrationProfileTrash: () -> Unit = {},
    val onGrantOverlay: () -> Unit = {},
    val onGrantBatteryOpt: () -> Unit = {},
    val onTogglePlayerOverlay: () -> Unit,
    val onExportBundleJson: () -> Unit,
    val onProbeRpc: () -> Unit,
    val onUpdateToken: (String) -> Unit,
    val onPasteToken: () -> Unit,
    val onOpenClickerApp: () -> Unit,
    val onMinPressChange: (Long) -> Unit,
    val onMinGapChange: (Long) -> Unit,
    val onMaxPolyChange: (Int) -> Unit,
    val onMaxHoldChange: (Long) -> Unit,
    val onResetDefaults: () -> Unit,
    val onResetCalibration: () -> Unit,
    val onThemeModeChange: (AppThemeMode) -> Unit,
    val onDynamicColorChange: (Boolean) -> Unit,
    val onKeyboardModeChange: (KeyboardMode) -> Unit,
    val onCheckUpdate: () -> Unit = {}
)

@Composable
fun MainScreen(
    scores: List<PianoScore>,
    trashedScores: List<TrashedScoreEntry>,
    selectedScore: PianoScore?,
    settings: PianoSettings,
    calibration: CalibrationGrid,
    calibrationProfiles: List<CalibrationProfile>,
    trashedCalibrationProfiles: List<TrashedCalibrationProfileEntry>,
    activeCalibrationProfileId: String,
    playback: PlaybackSnapshot,
    probe: RpcConnectionProbe?,
    overlayMode: OverlayMode,
    overlayPermGranted: Boolean,
    batteryOptIgnored: Boolean,
    snackbarHostState: SnackbarHostState,
    callbacks: PianoUiCallbacks
) {
    var selectedTab by rememberSaveable { mutableStateOf(PianoMainTab.HOME) }
    var showWizardSheet by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    val onSelectTab: (PianoMainTab) -> Unit = { tab ->
        if (tab != selectedTab) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selectedTab = tab
        }
    }

    val styledSnackbarHost: @Composable () -> Unit = {
        SnackbarHost(hostState = snackbarHostState) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(14.dp),
                containerColor = cs.inverseSurface,
                contentColor = cs.inverseOnSurface,
                actionColor = cs.inversePrimary
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp
        val isLandscapeTwoColumn = maxWidth >= 600.dp && maxWidth > maxHeight

        if (isWide) {
            Scaffold(
                containerColor = cs.background,
                snackbarHost = styledSnackbarHost,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = cs.surfaceContainer,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        Spacer(Modifier.weight(1f))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PianoMainTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                ClassicM3NavBarItem(
                                    tab = tab,
                                    selected = selected,
                                    onClick = { onSelectTab(tab) },
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(56.dp)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        MainTabHost(
                            selectedTab = selectedTab,
                            scores = scores,
                            trashedScores = trashedScores,
                            selectedScore = selectedScore,
                            settings = settings,
                            calibration = calibration,
                            calibrationProfiles = calibrationProfiles,
                            trashedCalibrationProfiles = trashedCalibrationProfiles,
                            activeCalibrationProfileId = activeCalibrationProfileId,
                            playback = playback,
                            probe = probe,
                            overlayMode = overlayMode,
                            overlayPermGranted = overlayPermGranted,
                            batteryOptIgnored = batteryOptIgnored,
                            isLandscape = isLandscapeTwoColumn,
                            onOpenSetupWizard = { showWizardSheet = true },
                            callbacks = callbacks
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = cs.background,
                snackbarHost = styledSnackbarHost,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    ClassicM3NavigationBar(
                        currentTab = selectedTab,
                        onSelectTab = onSelectTab
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding()
                        )
                        .statusBarsPadding()
                ) {
                    MainTabHost(
                        selectedTab = selectedTab,
                        scores = scores,
                        trashedScores = trashedScores,
                        selectedScore = selectedScore,
                        settings = settings,
                        calibration = calibration,
                        calibrationProfiles = calibrationProfiles,
                        trashedCalibrationProfiles = trashedCalibrationProfiles,
                        activeCalibrationProfileId = activeCalibrationProfileId,
                        playback = playback,
                        probe = probe,
                        overlayMode = overlayMode,
                        overlayPermGranted = overlayPermGranted,
                        batteryOptIgnored = batteryOptIgnored,
                        isLandscape = isLandscapeTwoColumn,
                        onOpenSetupWizard = { showWizardSheet = true },
                        callbacks = callbacks
                    )
                }
            }
        }
    }

    if (showWizardSheet) {
        PianoSetupWizardBottomSheet(
            settings = settings,
            probe = probe,
            overlayPermGranted = overlayPermGranted,
            batteryOptIgnored = batteryOptIgnored,
            callbacks = callbacks,
            onDismiss = { showWizardSheet = false }
        )
    }
}

@Composable
private fun ClassicM3NavigationBar(
    currentTab: PianoMainTab,
    onSelectTab: (PianoMainTab) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .height(62.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PianoMainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                ClassicM3NavBarItem(
                    tab = tab,
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ClassicM3NavBarItem(
    tab: PianoMainTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }

    val indicatorProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(
            durationMillis = 420,
            easing = NavPillExpandEasing
        ),
        label = "navIndicatorProgress_${tab.name}"
    )

    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "navPressScale_${tab.name}"
    )

    val selectBounce = remember { Animatable(1f) }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            selectBounce.snapTo(0.92f)
            selectBounce.animateTo(
                targetValue = 1.06f,
                animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing)
            )
            selectBounce.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.56f,
                    stiffness = 460f
                )
            )
        } else if (!selected) {
            selectBounce.snapTo(1f)
        }
        wasSelected = selected
    }

    val iconColor by animateColorAsState(
        targetValue = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
        animationSpec = tween(durationMillis = 240),
        label = "navIconColor_${tab.name}"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) cs.onSurface else cs.onSurfaceVariant,
        animationSpec = tween(durationMillis = 240),
        label = "navLabelColor_${tab.name}"
    )
    val indicatorColor = cs.secondaryContainer

    Box(
        modifier = modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(30.dp)
                    .clip(CircleShape)
                    .drawBehind {
                        val p = indicatorProgress
                        if (p > 0.005f) {
                            val pillW = size.width * (0.20f + 0.80f * p)
                            val pillH = size.height
                            val left = (size.width - pillW) * 0.5f
                            val cornerR = pillH * 0.5f
                            val pillAlpha = (p * 1.8f).coerceIn(0f, 1f)
                            drawRoundRect(
                                color = indicatorColor.copy(alpha = indicatorColor.alpha * pillAlpha),
                                topLeft = Offset(left, 0f),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(cornerR, cornerR)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        val s = pressScale * selectBounce.value
                        scaleX = s
                        scaleY = s
                    }
                ) {
                    CompositionLocalProvider(LocalContentColor provides iconColor) {
                        AnimatedPianoTabIcon(tab = tab, selected = selected, sizeDp = 21)
                    }
                }
            }
            Text(
                text = tab.label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = labelColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MainTabHost(
    selectedTab: PianoMainTab,
    scores: List<PianoScore>,
    trashedScores: List<TrashedScoreEntry>,
    selectedScore: PianoScore?,
    settings: PianoSettings,
    calibration: CalibrationGrid,
    calibrationProfiles: List<CalibrationProfile>,
    trashedCalibrationProfiles: List<TrashedCalibrationProfileEntry>,
    activeCalibrationProfileId: String,
    playback: PlaybackSnapshot,
    probe: RpcConnectionProbe?,
    overlayMode: OverlayMode,
    overlayPermGranted: Boolean,
    batteryOptIgnored: Boolean,
    isLandscape: Boolean,
    onOpenSetupWizard: () -> Unit,
    callbacks: PianoUiCallbacks
) {
    Crossfade(
        targetState = selectedTab,
        animationSpec = tween(durationMillis = 180),
        label = "mainTabCrossfade",
        modifier = Modifier.fillMaxSize()
    ) { tab ->
        when (tab) {
            PianoMainTab.HOME -> HomeTab(
                hasToken = settings.rpcToken.isNotBlank(),
                overlayMode = overlayMode,
                overlayPermGranted = overlayPermGranted,
                batteryOptIgnored = batteryOptIgnored,
                playback = playback,
                probe = probe,
                onOpenSetupWizard = onOpenSetupWizard,
                callbacks = callbacks,
                modifier = Modifier.fillMaxSize()
            )
            PianoMainTab.SCORES -> ScoresTab(
                scores = scores,
                trashedScores = trashedScores,
                selectedScore = selectedScore,
                settings = settings,
                playback = playback,
                isLandscape = isLandscape,
                callbacks = callbacks,
                modifier = Modifier.fillMaxSize()
            )
            PianoMainTab.CALIBRATION -> CalibrationTab(
                keyboardMode = settings.keyboardMode,
                calibration = calibration,
                profiles = calibrationProfiles,
                trashedProfiles = trashedCalibrationProfiles,
                activeProfileId = activeCalibrationProfileId,
                isLandscape = isLandscape,
                callbacks = callbacks,
                modifier = Modifier.fillMaxSize()
            )
            PianoMainTab.TUNING -> TuningTab(
                settings = settings,
                probe = probe,
                isLandscape = isLandscape,
                callbacks = callbacks,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
