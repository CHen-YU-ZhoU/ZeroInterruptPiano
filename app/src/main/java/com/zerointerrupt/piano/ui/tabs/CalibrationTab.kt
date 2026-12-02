package com.zerointerrupt.piano.ui.tabs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerointerrupt.piano.model.CalibrationGrid
import com.zerointerrupt.piano.model.CalibrationMethod
import com.zerointerrupt.piano.model.CalibrationProfile
import com.zerointerrupt.piano.model.KeyboardMode
import com.zerointerrupt.piano.model.TrashedCalibrationProfileEntry
import com.zerointerrupt.piano.model.formatRecycleRemainingLabel
import com.zerointerrupt.piano.ui.PianoUiCallbacks
import com.zerointerrupt.piano.ui.components.CheckSwitch
import com.zerointerrupt.piano.ui.components.ExpressiveConnectedGroup
import com.zerointerrupt.piano.ui.components.ExpressiveOption
import com.zerointerrupt.piano.ui.components.OverflowMenuAction
import com.zerointerrupt.piano.ui.components.RecycleBinDialog
import com.zerointerrupt.piano.ui.components.RecycleBinDisplayItem
import com.zerointerrupt.piano.ui.components.SelectableSegmentedRow
import com.zerointerrupt.piano.ui.components.SmoothRoundedCornerShape
import com.zerointerrupt.piano.ui.components.StickyBlurredPageHeader

@Composable
fun CalibrationTab(
    keyboardMode: KeyboardMode,
    calibration: CalibrationGrid,
    profiles: List<CalibrationProfile>,
    trashedProfiles: List<TrashedCalibrationProfileEntry>,
    activeProfileId: String,
    isLandscape: Boolean,
    callbacks: PianoUiCallbacks,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showRecycleBinDialog by rememberSaveable { mutableStateOf(false) }
    var renamingProfile by remember { mutableStateOf<CalibrationProfile?>(null) }

    val activeProfile = remember(profiles, activeProfileId, calibration, keyboardMode) {
        profiles.firstOrNull { it.id == activeProfileId }
            ?: profiles.firstOrNull()
            ?: CalibrationProfile(
                id = CalibrationProfile.DEFAULT_PROFILE_ID,
                name = CalibrationProfile.DEFAULT_PROFILE_NAME,
                keyboardMode = keyboardMode,
                grid = calibration
            )
    }

    val headerMenuActions = listOf(
        OverflowMenuAction(
            label = "回收站",
            badge = if (trashedProfiles.isNotEmpty()) "${trashedProfiles.size}" else null,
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
                        .weight(0.45f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Spacer(Modifier.height(74.dp))
                    CalibrationOverviewSection(
                        profile = activeProfile,
                        keyboardMode = keyboardMode,
                        canDelete = profiles.size > 1,
                        onOpenGridCalibration = callbacks.onOpenCalibrationOverlay,
                        onOpenManualCalibration = callbacks.onOpenManualCalibrationOverlay,
                        onRename = { renamingProfile = activeProfile },
                        onResetGrid = callbacks.onResetCalibration,
                        onDelete = { callbacks.onDeleteCalibrationProfile(activeProfile.id) }
                    )
                    Spacer(Modifier.height(14.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .padding(top = 74.dp, bottom = 14.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    CalibrationProfilesCard(
                        profiles = profiles,
                        activeProfileId = activeProfile.id,
                        startMargin = 0.dp,
                        endMargin = 20.dp,
                        onSelectProfile = callbacks.onSelectCalibrationProfile,
                        onCreateNew = { showCreateDialog = true },
                        onDeleteProfile = callbacks.onDeleteCalibrationProfile,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(Modifier.height(62.dp))
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    CalibrationOverviewSection(
                        profile = activeProfile,
                        keyboardMode = keyboardMode,
                        canDelete = profiles.size > 1,
                        onOpenGridCalibration = callbacks.onOpenCalibrationOverlay,
                        onOpenManualCalibration = callbacks.onOpenManualCalibrationOverlay,
                        onRename = { renamingProfile = activeProfile },
                        onResetGrid = callbacks.onResetCalibration,
                        onDelete = { callbacks.onDeleteCalibrationProfile(activeProfile.id) }
                    )
                }
                CalibrationProfilesCard(
                    profiles = profiles,
                    activeProfileId = activeProfile.id,
                    startMargin = 20.dp,
                    endMargin = 20.dp,
                    onSelectProfile = callbacks.onSelectCalibrationProfile,
                    onCreateNew = { showCreateDialog = true },
                    onDeleteProfile = callbacks.onDeleteCalibrationProfile,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }
        }

        StickyBlurredPageHeader(
            title = "校准",
            menuActions = headerMenuActions,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showCreateDialog) {
        CalibrationProfileNameDialog(
            title = "新建校准方案",
            initialName = "",
            initialKeyboardMode = keyboardMode,
            confirmLabel = "创建",
            showModeSelector = true,
            showCopySwitch = true,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, copyCurrent, chosenMode ->
                showCreateDialog = false
                callbacks.onCreateCalibrationProfile(name, copyCurrent, chosenMode)
            }
        )
    }

    renamingProfile?.let { target ->
        CalibrationProfileNameDialog(
            title = "重命名方案",
            initialName = target.name,
            initialKeyboardMode = target.keyboardMode,
            confirmLabel = "保存",
            showModeSelector = false,
            showCopySwitch = false,
            onDismiss = { renamingProfile = null },
            onConfirm = { newName, _, _ ->
                renamingProfile = null
                callbacks.onRenameCalibrationProfile(target.id, newName)
            }
        )
    }

    if (showRecycleBinDialog) {
        val nowMs = System.currentTimeMillis()
        val displayItems = remember(trashedProfiles, nowMs) {
            trashedProfiles.map { entry ->
                RecycleBinDisplayItem(
                    key = entry.profile.id,
                    title = entry.profile.name,
                    subtitle = "${entry.profile.keyboardMode.label} · ${formatRecycleRemainingLabel(entry.deletedAtMs, nowMs)}",
                    payload = entry
                )
            }
        }
        RecycleBinDialog(
            title = "校准方案回收站",
            emptyText = "回收站为空",
            items = displayItems,
            onRestore = callbacks.onRestoreTrashedCalibrationProfile,
            onPermanentDelete = callbacks.onPermanentlyDeleteTrashedCalibrationProfile,
            onEmptyAll = callbacks.onEmptyCalibrationProfileTrash,
            onDismiss = { showRecycleBinDialog = false }
        )
    }
}

@Composable
private fun CalibrationOverviewSection(
    profile: CalibrationProfile,
    keyboardMode: KeyboardMode,
    canDelete: Boolean,
    onOpenGridCalibration: () -> Unit,
    onOpenManualCalibration: () -> Unit,
    onRename: () -> Unit,
    onResetGrid: () -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var cardMenuExpanded by remember { mutableStateOf(false) }

    val isDarkSurface = cs.surface.luminance() < 0.5f
    val softBadgeBg = if (isDarkSurface) {
        lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.34f)
    } else {
        lerp(cs.surfaceContainerLowest, cs.primaryContainer, 0.50f)
    }
    val softBadgeFg = lerp(cs.onPrimaryContainer, cs.onSurfaceVariant, 0.42f)
    val overviewShape = SmoothRoundedCornerShape(30.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.05f)
                .clip(overviewShape)
                .background(cs.secondaryContainer)
        ) {
            CalibrationPreviewCanvas(
                grid = profile.grid,
                keyboardMode = profile.keyboardMode,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = softBadgeBg,
                    contentColor = softBadgeFg,
                    modifier = Modifier
                        .width(24.dp)
                        .height(30.dp)
                        .clip(CircleShape)
                        .clickable { cardMenuExpanded = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "方案操作",
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = cardMenuExpanded,
                    onDismissRequest = { cardMenuExpanded = false },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = cs.surfaceContainerHigh
                ) {
                    DropdownMenuItem(
                        text = { Text("重命名") },
                        onClick = {
                            cardMenuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("重置默认网格") },
                        onClick = {
                            cardMenuExpanded = false
                            onResetGrid()
                        }
                    )
                    if (canDelete) {
                        DropdownMenuItem(
                            text = { Text("删除方案", color = cs.error) },
                            onClick = {
                                cardMenuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = softBadgeBg,
                contentColor = softBadgeFg,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                    .heightIn(min = 28.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${profile.name} · ${profile.keyboardMode.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onOpenGridCalibration,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Text(
                    text = if (keyboardMode == KeyboardMode.KEYS_36) "36键 网格校准" else "3×7 网格校准",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onOpenManualCalibration,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Text(
                    text = "手动逐音拾取",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CalibrationProfilesCard(
    profiles: List<CalibrationProfile>,
    activeProfileId: String,
    startMargin: Dp,
    endMargin: Dp,
    onSelectProfile: (String) -> Unit,
    onCreateNew: () -> Unit,
    onDeleteProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startMargin + 4.dp, end = endMargin, top = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "校准方案 (${profiles.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onCreateNew,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("新建", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth(),
            contentPadding = PaddingValues(0.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val lastIdx = profiles.lastIndex
            val canDelete = profiles.size > 1
            itemsIndexed(
                items = profiles,
                key = { _, item -> item.id }
            ) { idx, profile ->
                val isSelected = profile.id == activeProfileId
                SelectableSegmentedRow(
                    indexNumber = idx + 1,
                    title = profile.name,
                    subtitle = compactProfileSubtitle(profile),
                    selected = isSelected,
                    isFirst = idx == 0,
                    isLast = idx == lastIdx,
                    onSelect = { onSelectProfile(profile.id) },
                    listState = listState,
                    listIndex = idx,
                    itemHeight = 60.dp,
                    startMargin = startMargin,
                    endMargin = endMargin,
                    onDelete = if (canDelete) ({ onDeleteProfile(profile.id) }) else null
                )
            }
        }
    }
}

private fun compactProfileSubtitle(profile: CalibrationProfile): String {
    return if (profile.grid.calibrationMethod == CalibrationMethod.MANUAL_PICK) {
        val expected = profile.keyboardMode.keyCount
        val picked = profile.grid.manualPoints.keys.count {
            it in CalibrationGrid.pickOrderFor(profile.keyboardMode)
        }
        "${profile.keyboardMode.label} · 手动 $picked/$expected"
    } else {
        "${profile.keyboardMode.label} · ${profile.grid.calibrationMethod.label}"
    }
}

@Composable
private fun CalibrationPreviewCanvas(
    grid: CalibrationGrid,
    keyboardMode: KeyboardMode,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val keys = remember(keyboardMode) { CalibrationGrid.pickOrderFor(keyboardMode) }
    val diamondPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawLine(
            color = cs.outlineVariant.copy(alpha = 0.24f),
            start = Offset(w * 0.5f, 0f),
            end = Offset(w * 0.5f, h),
            strokeWidth = 1f
        )
        drawLine(
            color = cs.outlineVariant.copy(alpha = 0.24f),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 1f
        )

        val isManual = grid.calibrationMethod == CalibrationMethod.MANUAL_PICK
        val whiteRadius = 4.2.dp.toPx()
        val sharpRadius = 3.4.dp.toPx()

        for (keyId in keys) {
            val (nx, ny) = grid.keyNorm(keyId)
            val cx = nx * w
            val cy = ny * h
            val sharp = CalibrationGrid.isSharpKey(keyId)
            val isPicked = !isManual || grid.manualPoints.containsKey(keyId)

            if (sharp) {
                val r = sharpRadius
                diamondPath.reset()
                diamondPath.moveTo(cx, cy - r)
                diamondPath.lineTo(cx + r, cy)
                diamondPath.lineTo(cx, cy + r)
                diamondPath.lineTo(cx - r, cy)
                diamondPath.close()
                if (isPicked) {
                    drawPath(path = diamondPath, color = cs.tertiary)
                } else {
                    drawPath(
                        path = diamondPath,
                        color = cs.outline.copy(alpha = 0.45f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            } else {
                if (isPicked) {
                    drawCircle(
                        color = cs.primary.copy(alpha = 0.18f),
                        radius = whiteRadius * 1.55f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (isManual) cs.tertiary else cs.primary,
                        radius = whiteRadius,
                        center = Offset(cx, cy)
                    )
                } else {
                    drawCircle(
                        color = cs.outline.copy(alpha = 0.45f),
                        radius = whiteRadius * 0.9f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun CalibrationProfileNameDialog(
    title: String,
    initialName: String,
    initialKeyboardMode: KeyboardMode,
    confirmLabel: String,
    showModeSelector: Boolean,
    showCopySwitch: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, copyCurrent: Boolean, keyboardMode: KeyboardMode) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var chosenMode by remember { mutableStateOf(initialKeyboardMode) }
    var copyCurrent by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    singleLine = true,
                    label = { Text("方案名称") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (showModeSelector) {
                    ExpressiveConnectedGroup(
                        options = listOf(
                            ExpressiveOption(KeyboardMode.KEYS_21, "21 键"),
                            ExpressiveOption(KeyboardMode.KEYS_36, "36 键")
                        ),
                        selectedValue = chosenMode,
                        onSelect = { chosenMode = it },
                        height = 42.dp
                    )
                }
                if (showCopySwitch) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { copyCurrent = !copyCurrent }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("复制当前布局", style = MaterialTheme.typography.bodyMedium)
                        CheckSwitch(checked = copyCurrent, onCheckedChange = { copyCurrent = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim().ifEmpty { initialName }
                    onConfirm(trimmed, copyCurrent, chosenMode)
                },
                enabled = name.isNotBlank(),
                shape = CircleShape
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
