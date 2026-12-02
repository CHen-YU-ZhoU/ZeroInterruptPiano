package com.zerointerrupt.piano.ui.tabs

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zerointerrupt.piano.BuildConfig
import com.zerointerrupt.piano.model.AppThemeMode
import com.zerointerrupt.piano.model.PianoSettings
import com.zerointerrupt.piano.rpc.RpcConnectionProbe
import com.zerointerrupt.piano.ui.PianoUiCallbacks
import com.zerointerrupt.piano.ui.components.CheckSwitch
import com.zerointerrupt.piano.ui.components.ExpressiveCard
import com.zerointerrupt.piano.ui.components.ExpressiveConnectedGroup
import com.zerointerrupt.piano.ui.components.ExpressiveOption
import com.zerointerrupt.piano.ui.components.ExpressiveSliderBlock
import com.zerointerrupt.piano.ui.components.OverflowMenuAction
import com.zerointerrupt.piano.ui.components.StickyBlurredPageHeader
import kotlin.math.roundToInt

@Composable
fun TuningTab(
    settings: PianoSettings,
    probe: RpcConnectionProbe?,
    isLandscape: Boolean,
    callbacks: PianoUiCallbacks,
    modifier: Modifier = Modifier
) {
    val menuActions = listOf(
        OverflowMenuAction(
            label = "恢复默认参数",
            onClick = callbacks.onResetDefaults
        )
    )

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(74.dp))

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        RpcConfigCard(
                            settings = settings,
                            probe = probe,
                            callbacks = callbacks
                        )
                        AppearanceSettingsCard(
                            settings = settings,
                            onThemeModeChange = callbacks.onThemeModeChange,
                            onDynamicColorChange = callbacks.onDynamicColorChange,
                            onCheckUpdate = callbacks.onCheckUpdate
                        )
                    }
                    HardwareTuningCard(
                        settings = settings,
                        callbacks = callbacks,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                RpcConfigCard(
                    settings = settings,
                    probe = probe,
                    callbacks = callbacks
                )
                HardwareTuningCard(
                    settings = settings,
                    callbacks = callbacks
                )
                AppearanceSettingsCard(
                    settings = settings,
                    onThemeModeChange = callbacks.onThemeModeChange,
                    onDynamicColorChange = callbacks.onDynamicColorChange,
                    onCheckUpdate = callbacks.onCheckUpdate
                )
            }

            Spacer(Modifier.height(18.dp))
        }

        StickyBlurredPageHeader(
            title = "连接调优",
            menuActions = menuActions,
            trailingAction = {
                RpcStatusBadge(
                    probe = probe,
                    hasToken = settings.rpcToken.isNotBlank(),
                    onClick = callbacks.onProbeRpc
                )
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun RpcStatusBadge(
    probe: RpcConnectionProbe?,
    hasToken: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val (label, bg, fg) = when {
        !hasToken -> Triple("未配置", cs.errorContainer, cs.onErrorContainer)
        probe == null -> Triple("测连", cs.surfaceContainerHigh, cs.onSurfaceVariant)
        probe.ok && probe.shizukuConnected ->
            Triple("${probe.latencyMs}ms", cs.tertiaryContainer, cs.onTertiaryContainer)
        probe.ok ->
            Triple("未就绪", cs.errorContainer, cs.onErrorContainer)
        else -> Triple("断开", cs.errorContainer, cs.onErrorContainer)
    }
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

@Composable
private fun AppearanceSettingsCard(
    settings: PianoSettings,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    ExpressiveCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "外观与控制",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "应用外观",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                ExpressiveConnectedGroup(
                    options = listOf(
                        ExpressiveOption(AppThemeMode.SYSTEM, "跟随系统"),
                        ExpressiveOption(AppThemeMode.DARK, "深色"),
                        ExpressiveOption(AppThemeMode.LIGHT, "浅色")
                    ),
                    selectedValue = settings.themeMode,
                    onSelect = onThemeModeChange,
                    height = 42.dp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "动态取色",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
                CheckSwitch(
                    checked = supportsDynamicColor && settings.dynamicColor,
                    onCheckedChange = { onDynamicColorChange(it) },
                    enabled = supportsDynamicColor
                )
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "应用版本",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onCheckUpdate,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = "检查更新",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun RpcConfigCard(
    settings: PianoSettings,
    probe: RpcConnectionProbe?,
    callbacks: PianoUiCallbacks,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var tokenInput by remember(settings.rpcToken) { mutableStateOf(settings.rpcToken) }

    ExpressiveCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "RPC 连接",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = tokenInput,
                onValueChange = {
                    tokenInput = it
                    callbacks.onUpdateToken(it)
                },
                label = { Text("Access Token") },
                placeholder = { Text("粘贴连点器 Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = callbacks.onPasteToken,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(40.dp)
                ) {
                    Text(
                        text = "粘贴",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = callbacks.onProbeRpc,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(40.dp)
                ) {
                    Text(
                        text = "测试连接",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = callbacks.onOpenClickerApp,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(40.dp)
                ) {
                    Text(
                        text = "连点器",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (probe != null) {
                val statusText = when {
                    probe.ok && probe.shizukuConnected -> "已连接 · ${probe.latencyMs}ms"
                    probe.ok -> "连点器底层未就绪"
                    else -> probe.error
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (probe.ok && probe.shizukuConnected) cs.primary else cs.error
                )
            }
        }
    }
}

@Composable
private fun HardwareTuningCard(
    settings: PianoSettings,
    callbacks: PianoUiCallbacks,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    ExpressiveCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "演奏参数",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            ExpressiveSliderBlock(
                label = "最短按压时长",
                valueBadge = "${settings.minPressMs} ms",
                value = settings.minPressMs.toFloat(),
                valueRange = PianoSettings.FLOOR_PRESS_MS.toFloat()..100f,
                onValueChange = { raw ->
                    val next = raw.roundToInt().toLong().coerceIn(PianoSettings.FLOOR_PRESS_MS, 100L)
                    if (next != settings.minPressMs) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callbacks.onMinPressChange(next)
                    }
                }
            )

            ExpressiveSliderBlock(
                label = "同键抬指间隔",
                valueBadge = "${settings.minRestrikeGapMs} ms",
                value = settings.minRestrikeGapMs.toFloat(),
                valueRange = PianoSettings.FLOOR_RESTRIKE_GAP_MS.toFloat()..140f,
                onValueChange = { raw ->
                    val next = raw.roundToInt().toLong().coerceIn(PianoSettings.FLOOR_RESTRIKE_GAP_MS, 140L)
                    if (next != settings.minRestrikeGapMs) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callbacks.onMinGapChange(next)
                    }
                }
            )

            ExpressiveSliderBlock(
                label = "最大并发键数",
                valueBadge = "${settings.maxPolyphony} 键",
                value = settings.maxPolyphony.toFloat(),
                valueRange = 4f..14f,
                onValueChange = { raw ->
                    val next = raw.roundToInt().coerceIn(4, 14)
                    if (next != settings.maxPolyphony) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callbacks.onMaxPolyChange(next)
                    }
                }
            )

            ExpressiveSliderBlock(
                label = "单音最长按住",
                valueBadge = "${settings.maxTapHoldMs} ms",
                value = settings.maxTapHoldMs.toFloat(),
                valueRange = 150f..1200f,
                onValueChange = { raw ->
                    val next = ((raw / 25f).roundToInt() * 25L).coerceIn(150L, 1200L)
                    if (next != settings.maxTapHoldMs) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callbacks.onMaxHoldChange(next)
                    }
                }
            )
        }
    }
}
