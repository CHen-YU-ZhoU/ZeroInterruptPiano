package com.zerointerrupt.piano.ui.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerointerrupt.piano.model.KeyboardMode
import com.zerointerrupt.piano.model.PianoScore
import com.zerointerrupt.piano.model.PianoSettings
import com.zerointerrupt.piano.model.TrashedScoreEntry
import com.zerointerrupt.piano.model.formatRecycleRemainingLabel
import com.zerointerrupt.piano.player.PlaybackSnapshot
import com.zerointerrupt.piano.player.PlaybackStatus
import com.zerointerrupt.piano.ui.PianoUiCallbacks
import com.zerointerrupt.piano.ui.components.ExpressiveCard
import com.zerointerrupt.piano.ui.components.ExpressiveConnectedGroup
import com.zerointerrupt.piano.ui.components.ExpressiveOption
import com.zerointerrupt.piano.ui.components.ExpressiveSlider
import com.zerointerrupt.piano.ui.components.OverflowMenuAction
import com.zerointerrupt.piano.ui.components.RecycleBinDialog
import com.zerointerrupt.piano.ui.components.RecycleBinDisplayItem
import com.zerointerrupt.piano.ui.components.SelectableSegmentedRow
import com.zerointerrupt.piano.ui.components.StickyBlurredPageHeader
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ScoresTab(
    scores: List<PianoScore>,
    trashedScores: List<TrashedScoreEntry>,
    selectedScore: PianoScore?,
    settings: PianoSettings,
    playback: PlaybackSnapshot,
    isLandscape: Boolean,
    callbacks: PianoUiCallbacks,
    modifier: Modifier = Modifier
) {
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showRecycleBinDialog by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredScores = remember(scores, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            scores
        } else {
            scores.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.composer.contains(q, ignoreCase = true)
            }
        }
    }

    val menuActions = listOf(
        OverflowMenuAction(
            label = "导出 JSON",
            enabled = selectedScore != null,
            onClick = callbacks.onExportBundleJson
        ),
        OverflowMenuAction(
            label = "回收站",
            badge = if (trashedScores.isNotEmpty()) "${trashedScores.size}" else null,
            onClick = { showRecycleBinDialog = true }
        )
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Spacer(Modifier.height(74.dp))
                    KeyboardModeSwitcher(
                        keyboardMode = settings.keyboardMode,
                        onKeyboardModeChange = callbacks.onKeyboardModeChange
                    )
                    if (selectedScore != null) {
                        ActiveScorePlayerCard(
                            score = selectedScore,
                            playback = playback,
                            speed = settings.speedMultiplier,
                            showVisualizerAndPresets = true,
                            callbacks = callbacks
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .padding(top = 74.dp, bottom = 14.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ScoreLibraryCard(
                        keyboardMode = settings.keyboardMode,
                        scores = filteredScores,
                        totalCount = scores.size,
                        selectedScoreId = selectedScore?.id,
                        speed = settings.speedMultiplier,
                        searchExpanded = searchExpanded,
                        searchQuery = searchQuery,
                        startMargin = 0.dp,
                        endMargin = 20.dp,
                        onToggleSearch = {
                            if (searchExpanded) {
                                searchExpanded = false
                                searchQuery = ""
                            } else {
                                searchExpanded = true
                            }
                        },
                        onSearchQueryChange = { searchQuery = it },
                        onSelectScore = callbacks.onSelectScore,
                        onDeleteScore = callbacks.onDeleteScore,
                        onOpenImportDialog = { showImportDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(Modifier.height(62.dp))
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    KeyboardModeSwitcher(
                        keyboardMode = settings.keyboardMode,
                        onKeyboardModeChange = callbacks.onKeyboardModeChange
                    )
                }
                if (selectedScore != null) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ActiveScorePlayerCard(
                            score = selectedScore,
                            playback = playback,
                            speed = settings.speedMultiplier,
                            showVisualizerAndPresets = false,
                            callbacks = callbacks
                        )
                    }
                }
                ScoreLibraryCard(
                    keyboardMode = settings.keyboardMode,
                    scores = filteredScores,
                    totalCount = scores.size,
                    selectedScoreId = selectedScore?.id,
                    speed = settings.speedMultiplier,
                    searchExpanded = searchExpanded,
                    searchQuery = searchQuery,
                    startMargin = 20.dp,
                    endMargin = 20.dp,
                    onToggleSearch = {
                        if (searchExpanded) {
                            searchExpanded = false
                            searchQuery = ""
                        } else {
                            searchExpanded = true
                        }
                    },
                    onSearchQueryChange = { searchQuery = it },
                    onSelectScore = callbacks.onSelectScore,
                    onDeleteScore = callbacks.onDeleteScore,
                    onOpenImportDialog = { showImportDialog = true },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }
        }

        StickyBlurredPageHeader(
            title = "曲目",
            menuActions = menuActions,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showImportDialog) {
        ImportModeSelectionDialog(
            currentMode = settings.keyboardMode,
            onDismiss = { showImportDialog = false },
            onConfirmMode = { chosenMode ->
                showImportDialog = false
                callbacks.onImportFile(chosenMode)
            }
        )
    }

    if (showRecycleBinDialog) {
        val nowMs = System.currentTimeMillis()
        val displayItems = remember(trashedScores, nowMs) {
            trashedScores.map { entry ->
                RecycleBinDisplayItem(
                    key = entry.storageKey,
                    title = entry.score.title,
                    subtitle = "${entry.mode.label} · ${formatRecycleRemainingLabel(entry.deletedAtMs, nowMs)}",
                    payload = entry
                )
            }
        }
        RecycleBinDialog(
            title = "曲目回收站",
            emptyText = "回收站为空",
            items = displayItems,
            onRestore = callbacks.onRestoreTrashedScore,
            onPermanentDelete = callbacks.onPermanentlyDeleteTrashedScore,
            onEmptyAll = callbacks.onEmptyScoreTrash,
            onDismiss = { showRecycleBinDialog = false }
        )
    }
}

@Composable
private fun KeyboardModeSwitcher(
    keyboardMode: KeyboardMode,
    onKeyboardModeChange: (KeyboardMode) -> Unit
) {
    ExpressiveConnectedGroup(
        options = listOf(
            ExpressiveOption(KeyboardMode.KEYS_21, "21键"),
            ExpressiveOption(KeyboardMode.KEYS_36, "36键")
        ),
        selectedValue = keyboardMode,
        onSelect = onKeyboardModeChange,
        height = 42.dp
    )
}

@Composable
private fun ActiveScorePlayerCard(
    score: PianoScore,
    playback: PlaybackSnapshot,
    speed: Float,
    showVisualizerAndPresets: Boolean,
    callbacks: PianoUiCallbacks
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val compact = !showVisualizerAndPresets

    ExpressiveCard {
        Column(
            modifier = Modifier.padding(
                horizontal = 18.dp,
                vertical = if (compact) 14.dp else 18.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = score.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "契合度",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    FitBadge(score.diatonicPct)
                }
            }

            if (showVisualizerAndPresets) {
                MiniKeyboardMonitor(activeKeys = playback.activeKeys)
            }

            val curSec = ((playback.positionMs / speed) / 1000f).roundToInt().coerceAtLeast(0)
            val totSec = ((playback.durationMs / speed) / 1000f).roundToInt().coerceAtLeast(0)
            val curTimeLabel = "%d:%02d".format(curSec / 60, curSec % 60)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveSlider(
                    value = if (playback.durationMs > 0) playback.positionMs.toFloat() / playback.durationMs else 0f,
                    valueRange = 0f..1f,
                    onValueChange = { frac ->
                        callbacks.onSeek((frac * playback.durationMs).toLong())
                    },
                    floatingLabel = curTimeLabel,
                    compact = compact,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = curTimeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = "${playback.eventIndex}/${playback.totalEvents} 拍",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = "%d:%02d".format(totSec / 60, totSec % 60),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            val speedLabel = "${"%.2f".format(speed)}x"
            if (showVisualizerAndPresets) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "演奏倍速",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                shape = CircleShape,
                                color = cs.surfaceContainerHigh
                            ) {
                                Text(
                                    text = speedLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        ExpressiveSlider(
                            value = speed,
                            valueRange = PianoSettings.MIN_SPEED..PianoSettings.MAX_SPEED,
                            onValueChange = { raw ->
                                val snapped = ((raw * 20f).roundToInt() / 20f)
                                    .coerceIn(PianoSettings.MIN_SPEED, PianoSettings.MAX_SPEED)
                                if (abs(snapped - speed) >= 0.01f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    callbacks.onSpeedChange(snapped)
                                }
                            },
                            floatingLabel = speedLabel,
                            compact = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val speedPresets = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
                    val matchedPreset = speedPresets.firstOrNull { abs(speed - it) < 0.03f }
                    ExpressiveConnectedGroup(
                        options = speedPresets.map { p -> ExpressiveOption(p, "${p}x") },
                        selectedValue = matchedPreset,
                        onSelect = callbacks.onSpeedChange,
                        height = 36.dp
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "倍速",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    ExpressiveSlider(
                        value = speed,
                        valueRange = PianoSettings.MIN_SPEED..PianoSettings.MAX_SPEED,
                        onValueChange = { raw ->
                            val snapped = ((raw * 20f).roundToInt() / 20f)
                                .coerceIn(PianoSettings.MIN_SPEED, PianoSettings.MAX_SPEED)
                            if (abs(snapped - speed) >= 0.01f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                callbacks.onSpeedChange(snapped)
                            }
                        },
                        floatingLabel = speedLabel,
                        compact = true,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh
                    ) {
                        Text(
                            text = speedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (playback.status == PlaybackStatus.ERROR && playback.message.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = playback.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniKeyboardMonitor(
    activeKeys: Set<String>
) {
    val cs = MaterialTheme.colorScheme
    val rows = remember { listOf("H", "M", "L") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { r ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (1..7).forEach { c ->
                    val k = "$r$c"
                    val on = k in activeKeys
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (on) cs.primary else cs.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = k,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (on) cs.onPrimary else cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreLibraryCard(
    keyboardMode: KeyboardMode,
    scores: List<PianoScore>,
    totalCount: Int,
    selectedScoreId: String?,
    speed: Float,
    searchExpanded: Boolean,
    searchQuery: String,
    startMargin: Dp,
    endMargin: Dp,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectScore: (String) -> Unit,
    onDeleteScore: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val libraryTitle = if (searchQuery.isNotBlank()) {
        "${keyboardMode.label}曲库 (${scores.size}/$totalCount)"
    } else {
        "${keyboardMode.label}曲库 (${scores.size})"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startMargin + 4.dp, end = endMargin, top = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = libraryTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onToggleSearch,
                    colors = if (searchExpanded || searchQuery.isNotBlank()) {
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary
                        )
                    } else {
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer
                        )
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "搜索曲目",
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledTonalButton(
                    onClick = onOpenImportDialog,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "导入 MIDI / MXL",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = searchExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("搜索曲名或作曲") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清空",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = startMargin, end = endMargin, bottom = 10.dp)
            )
        }

        if (scores.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = startMargin, end = endMargin)
            ) {
                Text(
                    text = if (searchQuery.isNotBlank()) "未找到匹配曲目" else "暂无曲目",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(0.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val lastIdx = scores.lastIndex
                itemsIndexed(
                    items = scores,
                    key = { _, item -> item.id }
                ) { idx, score ->
                    val subtitle = buildString {
                        if (score.composer.isNotBlank()) {
                            append(score.composer)
                            append(" · ")
                        }
                        append(score.formattedDuration(speed))
                    }
                    SelectableSegmentedRow(
                        indexNumber = idx + 1,
                        title = score.title,
                        subtitle = subtitle,
                        selected = score.id == selectedScoreId,
                        isFirst = idx == 0,
                        isLast = idx == lastIdx,
                        onSelect = { onSelectScore(score.id) },
                        listState = listState,
                        listIndex = idx,
                        itemHeight = 60.dp,
                        startMargin = startMargin,
                        endMargin = endMargin,
                        onDelete = { onDeleteScore(score.id) },
                        trailing = {
                            FitBadge(score.diatonicPct)
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun FitBadge(pct: Float) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when {
        pct >= 93f -> cs.tertiaryContainer to cs.onTertiaryContainer
        pct >= 88f -> cs.secondaryContainer to cs.onSecondaryContainer
        else -> cs.errorContainer to cs.onErrorContainer
    }
    Surface(shape = CircleShape, color = bg) {
        Text(
            text = "${pct}%",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ImportModeSelectionDialog(
    currentMode: KeyboardMode,
    onDismiss: () -> Unit,
    onConfirmMode: (KeyboardMode) -> Unit
) {
    var selectedMode by remember { mutableStateOf(currentMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "导入 MIDI / MXL",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveConnectedGroup(
                    options = listOf(
                        ExpressiveOption(KeyboardMode.KEYS_21, "21 键"),
                        ExpressiveOption(KeyboardMode.KEYS_36, "36 键")
                    ),
                    selectedValue = selectedMode,
                    onSelect = { selectedMode = it },
                    height = 46.dp
                )
                Text(
                    text = if (selectedMode == KeyboardMode.KEYS_36) {
                        "存入36键曲库目录"
                    } else {
                        "存入21键曲库目录"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmMode(selectedMode) },
                shape = CircleShape
            ) {
                Text("选择文件", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
