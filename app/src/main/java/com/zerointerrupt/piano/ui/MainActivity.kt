package com.zerointerrupt.piano.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.zerointerrupt.piano.BuildConfig
import com.zerointerrupt.piano.model.KeyboardMode
import com.zerointerrupt.piano.model.PianoSettings
import com.zerointerrupt.piano.overlay.PianoOverlayService
import com.zerointerrupt.piano.player.OverlayMode
import com.zerointerrupt.piano.player.PianoPlayerEngine
import com.zerointerrupt.piano.ui.theme.ZeroInterruptPianoTheme
import com.zerointerrupt.piano.ui.theme.resolveIsDarkTheme
import com.zerointerrupt.piano.update.GitHubReleaseInfo
import com.zerointerrupt.piano.update.GitHubUpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var overlayPermGranted by mutableStateOf(false)
    private var batteryOptIgnored by mutableStateOf(true)
    private var pendingUpdateRelease by mutableStateOf<GitHubReleaseInfo?>(null)
    private lateinit var snackbarHostState: SnackbarHostState
    private var pendingImportMode: KeyboardMode = KeyboardMode.KEYS_21

    private val overlayPermLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshSystemPermissions()
    }

    private val batteryOptLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshSystemPermissions()
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val openDocLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            handleImportUri(uri, pendingImportMode)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PianoPlayerEngine.initialize(this)
        refreshSystemPermissions()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val scores by PianoPlayerEngine.scores.collectAsState()
            val trashedScores by PianoPlayerEngine.trashedScores.collectAsState()
            val selectedScore by PianoPlayerEngine.selectedScore.collectAsState()
            val settings by PianoPlayerEngine.settings.collectAsState()
            val calibration by PianoPlayerEngine.calibration.collectAsState()
            val calibrationProfiles by PianoPlayerEngine.calibrationProfiles.collectAsState()
            val trashedCalibrationProfiles by PianoPlayerEngine.trashedCalibrationProfiles.collectAsState()
            val activeCalibrationProfileId by PianoPlayerEngine.activeCalibrationProfileId.collectAsState()
            val playback by PianoPlayerEngine.playback.collectAsState()
            val probe by PianoPlayerEngine.probeState.collectAsState()
            val overlayMode by PianoPlayerEngine.overlayMode.collectAsState()

            val scope = rememberCoroutineScope()
            snackbarHostState = remember { SnackbarHostState() }

            val callbacks = remember(scope) {
                PianoUiCallbacks(
                    onSelectScore = { id -> PianoPlayerEngine.selectScore(id) },
                    onDeleteScore = { id ->
                        val deleted = PianoPlayerEngine.deleteScore(id)
                        if (deleted != null) {
                            showUndoSnackbar(
                                scope = scope,
                                message = "已移入回收站「${deleted.score.title}」",
                                onUndo = { PianoPlayerEngine.restoreDeletedScore(deleted) }
                            )
                        }
                    },
                    onImportFile = { targetMode ->
                        pendingImportMode = targetMode
                        openDocLauncher.launch(arrayOf("*/*"))
                    },
                    onRestoreTrashedScore = { entry ->
                        PianoPlayerEngine.restoreScoreFromTrash(entry)
                        showUndoSnackbar(
                            scope = scope,
                            message = "已恢复「${entry.score.title}」",
                            onUndo = { PianoPlayerEngine.undoRestoreScoreFromTrash(entry) }
                        )
                    },
                    onPermanentlyDeleteTrashedScore = { entry ->
                        PianoPlayerEngine.permanentlyDeleteTrashedScore(entry)
                        showUndoSnackbar(
                            scope = scope,
                            message = "已彻底删除「${entry.score.title}」",
                            onUndo = { PianoPlayerEngine.reinsertTrashedScore(entry) }
                        )
                    },
                    onEmptyScoreTrash = {
                        val snapshot = PianoPlayerEngine.emptyScoreTrash()
                        if (snapshot.isNotEmpty()) {
                            showUndoSnackbar(
                                scope = scope,
                                message = "已清空曲目回收站 (${snapshot.size})",
                                onUndo = { PianoPlayerEngine.restoreScoreTrashSnapshot(snapshot) }
                            )
                        }
                    },
                    onTogglePlayPause = { PianoPlayerEngine.togglePlayPause() },
                    onStopPlayback = { PianoPlayerEngine.stop() },
                    onSeek = { pos -> PianoPlayerEngine.seekTo(pos) },
                    onSpeedChange = { sp -> PianoPlayerEngine.setSpeed(sp) },
                    onOpenCalibrationOverlay = { launchOverlayAction(PianoOverlayService.ACTION_SHOW_CALIBRATION) },
                    onOpenManualCalibrationOverlay = { launchOverlayAction(PianoOverlayService.ACTION_SHOW_MANUAL_CALIBRATION) },
                    onSelectCalibrationProfile = { profileId ->
                        PianoPlayerEngine.selectCalibrationProfile(profileId)
                    },
                    onCreateCalibrationProfile = { name, copyCurrent, chosenMode ->
                        val prevActiveId = PianoPlayerEngine.activeCalibrationProfileId.value
                        val prevMode = PianoPlayerEngine.settings.value.keyboardMode
                        val created = PianoPlayerEngine.createCalibrationProfile(
                            name = name,
                            copyFromActive = copyCurrent,
                            keyboardMode = chosenMode
                        )
                        if (PianoPlayerEngine.settings.value.keyboardMode != chosenMode) {
                            PianoPlayerEngine.setKeyboardMode(chosenMode)
                        }
                        showUndoSnackbar(
                            scope = scope,
                            message = "已创建「${created.name}」(${chosenMode.label})",
                            onUndo = {
                                PianoPlayerEngine.undoCreateCalibrationProfile(
                                    createdProfileId = created.id,
                                    previousActiveId = prevActiveId,
                                    previousKeyboardMode = prevMode
                                )
                            }
                        )
                    },
                    onRenameCalibrationProfile = { profileId, newName ->
                        val trimmed = newName.trim().take(24)
                        val oldName = PianoPlayerEngine.renameCalibrationProfile(profileId, trimmed)
                        if (oldName != null) {
                            showUndoSnackbar(
                                scope = scope,
                                message = "已重命名为「$trimmed」",
                                onUndo = {
                                    PianoPlayerEngine.renameCalibrationProfile(profileId, oldName)
                                }
                            )
                        }
                    },
                    onDeleteCalibrationProfile = { profileId ->
                        val deleted = PianoPlayerEngine.deleteCalibrationProfile(profileId)
                        if (deleted != null) {
                            showUndoSnackbar(
                                scope = scope,
                                message = "已移入回收站「${deleted.profile.name}」",
                                onUndo = { PianoPlayerEngine.restoreDeletedCalibrationProfile(deleted) }
                            )
                        }
                    },
                    onRestoreTrashedCalibrationProfile = { entry ->
                        if (PianoPlayerEngine.restoreCalibrationProfileFromTrash(entry)) {
                            showUndoSnackbar(
                                scope = scope,
                                message = "已恢复「${entry.profile.name}」",
                                onUndo = { PianoPlayerEngine.undoRestoreCalibrationProfileFromTrash(entry) }
                            )
                        }
                    },
                    onPermanentlyDeleteTrashedCalibrationProfile = { entry ->
                        PianoPlayerEngine.permanentlyDeleteTrashedCalibrationProfile(entry)
                        showUndoSnackbar(
                            scope = scope,
                            message = "已彻底删除「${entry.profile.name}」",
                            onUndo = { PianoPlayerEngine.reinsertTrashedCalibrationProfile(entry) }
                        )
                    },
                    onEmptyCalibrationProfileTrash = {
                        val snapshot = PianoPlayerEngine.emptyCalibrationProfileTrash()
                        if (snapshot.isNotEmpty()) {
                            showUndoSnackbar(
                                scope = scope,
                                message = "已清空校准回收站 (${snapshot.size})",
                                onUndo = { PianoPlayerEngine.restoreCalibrationProfileTrashSnapshot(snapshot) }
                            )
                        }
                    },
                    onGrantOverlay = { openOverlayPermissionSettings() },
                    onGrantBatteryOpt = { openBatteryOptimizationSettings(scope) },
                    onTogglePlayerOverlay = {
                        if (PianoPlayerEngine.overlayMode.value == OverlayMode.OFF) {
                            launchOverlayAction(PianoOverlayService.ACTION_SHOW_PLAYER)
                        } else {
                            startService(
                                Intent(this, PianoOverlayService::class.java).apply {
                                    action = PianoOverlayService.ACTION_STOP_ALL
                                }
                            )
                        }
                    },
                    onExportBundleJson = {
                        val summary = PianoPlayerEngine.exportSelectedScoreBundle()
                        if (summary == null) {
                            scope.launch { snackbarHostState.showSnackbar("请先选择一首乐谱") }
                        } else {
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("ZeroInterruptPiano Bundle", summary.json))
                            scope.launch {
                                snackbarHostState.showSnackbar("已复制 JSON（${summary.stepCount} 步）")
                            }
                        }
                    },
                    onProbeRpc = {
                        PianoPlayerEngine.probeRpcAsync { res ->
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (res.ok) "已连接 (${res.latencyMs}ms)" else res.error
                                )
                            }
                        }
                    },
                    onUpdateToken = { token ->
                        PianoPlayerEngine.updateSettings { it.copy(rpcToken = token.trim()) }
                    },
                    onPasteToken = {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
                        if (pasted.isNotEmpty()) {
                            val prevToken = PianoPlayerEngine.settings.value.rpcToken
                            PianoPlayerEngine.updateSettings { it.copy(rpcToken = pasted) }
                            PianoPlayerEngine.probeRpcAsync()
                            showUndoSnackbar(
                                scope = scope,
                                message = "已粘贴并测试连接",
                                onUndo = {
                                    PianoPlayerEngine.updateSettings { it.copy(rpcToken = prevToken) }
                                }
                            )
                        } else {
                            scope.launch { snackbarHostState.showSnackbar("剪贴板为空") }
                        }
                    },
                    onOpenClickerApp = {
                        val launchIntent = packageManager.getLaunchIntentForPackage("com.zerointerrupt.clicker")
                        if (launchIntent != null) {
                            startActivity(launchIntent)
                        } else {
                            scope.launch { snackbarHostState.showSnackbar("未检测到零断触连点器") }
                        }
                    },
                    onMinPressChange = { v -> PianoPlayerEngine.updateSettings { it.copy(minPressMs = v) } },
                    onMinGapChange = { v -> PianoPlayerEngine.updateSettings { it.copy(minRestrikeGapMs = v) } },
                    onMaxPolyChange = { v -> PianoPlayerEngine.updateSettings { it.copy(maxPolyphony = v) } },
                    onMaxHoldChange = { v -> PianoPlayerEngine.updateSettings { it.copy(maxTapHoldMs = v) } },
                    onResetDefaults = {
                        val prev = PianoPlayerEngine.settings.value
                        PianoPlayerEngine.updateSettings {
                            it.copy(
                                minPressMs = PianoSettings.DEFAULT_MIN_PRESS_MS,
                                minRestrikeGapMs = PianoSettings.DEFAULT_MIN_RESTRIKE_GAP_MS,
                                maxPolyphony = PianoSettings.DEFAULT_MAX_POLYPHONY,
                                maxTapHoldMs = PianoSettings.DEFAULT_MAX_TAP_HOLD_MS
                            )
                        }
                        showUndoSnackbar(
                            scope = scope,
                            message = "已恢复默认参数",
                            onUndo = {
                                PianoPlayerEngine.updateSettings {
                                    it.copy(
                                        minPressMs = prev.minPressMs,
                                        minRestrikeGapMs = prev.minRestrikeGapMs,
                                        maxPolyphony = prev.maxPolyphony,
                                        maxTapHoldMs = prev.maxTapHoldMs
                                    )
                                }
                            }
                        )
                    },
                    onResetCalibration = {
                        val prevSnapshot = PianoPlayerEngine.resetCalibration()
                        showUndoSnackbar(
                            scope = scope,
                            message = "已重置为默认网格",
                            onUndo = { PianoPlayerEngine.restoreCalibrationProfileSnapshot(prevSnapshot) }
                        )
                    },
                    onThemeModeChange = { mode ->
                        PianoPlayerEngine.updateSettings { it.copy(themeMode = mode) }
                    },
                    onDynamicColorChange = { enabled ->
                        PianoPlayerEngine.updateSettings { it.copy(dynamicColor = enabled) }
                    },
                    onKeyboardModeChange = { mode ->
                        PianoPlayerEngine.setKeyboardMode(mode)
                    },
                    onCheckUpdate = {
                        scope.launch {
                            snackbarHostState.showSnackbar("正在检查更新…")
                            val result = GitHubUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                            result.onSuccess { release ->
                                if (release != null) {
                                    pendingUpdateRelease = release
                                } else {
                                    snackbarHostState.showSnackbar("已是最新版本 (v${BuildConfig.VERSION_NAME})")
                                }
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar("检查失败：${err.message ?: "网络异常"}")
                            }
                        }
                    }
                )
            }

            LaunchedEffect(Unit) {
                val result = GitHubUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                val release = result.getOrNull()
                if (release != null && release.tagName != GitHubUpdateChecker.getIgnoredTag(this@MainActivity)) {
                    pendingUpdateRelease = release
                }
            }

            val darkTheme = resolveIsDarkTheme(settings.themeMode)
            SideEffect {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            ZeroInterruptPianoTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor
            ) {
                MainScreen(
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
                    snackbarHostState = snackbarHostState,
                    callbacks = callbacks
                )

                pendingUpdateRelease?.let { release ->
                    val cs = MaterialTheme.colorScheme
                    AlertDialog(
                        onDismissRequest = { pendingUpdateRelease = null },
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "发现新版本 ${release.tagName}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = cs.secondaryContainer
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME} → ${release.tagName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (release.releaseName.isNotBlank() && release.releaseName != release.tagName) {
                                    Text(
                                        text = release.releaseName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = release.body.ifBlank { "包含最新优化与问题修复。" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val targetUrl = release.apkDownloadUrl ?: release.htmlUrl
                                    pendingUpdateRelease = null
                                    openExternalUrl(targetUrl)
                                },
                                shape = CircleShape
                            ) {
                                Text(
                                    text = if (release.apkDownloadUrl != null) "下载 APK" else "前往下载",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        dismissButton = {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = {
                                        GitHubUpdateChecker.setIgnoredTag(this@MainActivity, release.tagName)
                                        pendingUpdateRelease = null
                                    }
                                ) {
                                    Text("忽略")
                                }
                                TextButton(onClick = { pendingUpdateRelease = null }) {
                                    Text("稍后")
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSystemPermissions()
        PianoPlayerEngine.purgeExpiredTrash()
        if (PianoPlayerEngine.settings.value.rpcToken.isNotBlank()) {
            PianoPlayerEngine.probeRpcAsync()
        }
    }

    private fun showUndoSnackbar(
        scope: CoroutineScope,
        message: String,
        onUndo: () -> Unit
    ) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "撤销",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        }
    }

    private fun refreshSystemPermissions() {
        overlayPermGranted = Settings.canDrawOverlays(this)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        batteryOptIgnored = pm?.isIgnoringBatteryOptimizations(packageName) ?: true
    }

    private fun openOverlayPermissionSettings() {
        overlayPermLauncher.launch(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings(scope: CoroutineScope) {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            )
            batteryOptLauncher.launch(intent)
        } catch (_: Throwable) {
            try {
                batteryOptLauncher.launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Throwable) {
                scope.launch {
                    snackbarHostState.showSnackbar("请在系统应用信息中将本应用设为「无限制」省电策略")
                }
            }
        }
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            if (::snackbarHostState.isInitialized) {
                lifecycleScope.launch { snackbarHostState.showSnackbar("无法打开下载链接") }
            }
        }
    }

    private fun launchOverlayAction(actionName: String) {
        if (!Settings.canDrawOverlays(this)) {
            openOverlayPermissionSettings()
            return
        }
        ContextCompat.startForegroundService(
            this,
            Intent(this, PianoOverlayService::class.java).apply { action = actionName }
        )
    }

    private fun handleImportUri(uri: Uri, mode: KeyboardMode) {
        val name = resolveFileName(uri)
        val stream = contentResolver.openInputStream(uri)
        if (stream == null) {
            if (::snackbarHostState.isInitialized) {
                lifecycleScope.launch { snackbarHostState.showSnackbar("无法读取所选文件") }
            }
            return
        }
        val prevMode = PianoPlayerEngine.settings.value.keyboardMode
        val prevSelectedId = PianoPlayerEngine.selectedScore.value?.id
        PianoPlayerEngine.importScore(name, stream, mode) { res ->
            runOnUiThread {
                if (!::snackbarHostState.isInitialized) return@runOnUiThread
                if (res.isSuccess) {
                    val s = res.getOrThrow()
                    showUndoSnackbar(
                        scope = lifecycleScope,
                        message = "已导入「${s.title}」(${s.diatonicPct}%)",
                        onUndo = {
                            PianoPlayerEngine.undoImportScore(
                                scoreId = s.id,
                                importedMode = mode,
                                previousMode = prevMode,
                                previousSelectedScoreId = prevSelectedId
                            )
                        }
                    )
                } else {
                    lifecycleScope.launch {
                        snackbarHostState.showSnackbar(
                            "导入失败：${res.exceptionOrNull()?.message ?: "格式错误"}"
                        )
                    }
                }
            }
        }
    }

    private fun resolveFileName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val n = c.getString(idx)
                    if (!n.isNullOrBlank()) return n
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "score.mid"
    }
}
