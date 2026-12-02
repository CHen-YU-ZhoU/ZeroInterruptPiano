package com.zerointerrupt.piano.ui.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.zerointerrupt.piano.model.PianoSettings
import com.zerointerrupt.piano.player.OverlayMode
import com.zerointerrupt.piano.player.PlaybackSnapshot
import com.zerointerrupt.piano.player.PlaybackStatus
import com.zerointerrupt.piano.rpc.RpcConnectionProbe
import com.zerointerrupt.piano.ui.PianoUiCallbacks
import com.zerointerrupt.piano.ui.components.OverflowMenuAction
import com.zerointerrupt.piano.ui.components.StickyBlurredPageHeader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val HeroRingEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun HomeTab(
    hasToken: Boolean,
    overlayMode: OverlayMode,
    overlayPermGranted: Boolean,
    batteryOptIgnored: Boolean,
    playback: PlaybackSnapshot,
    probe: RpcConnectionProbe?,
    onOpenSetupWizard: () -> Unit,
    callbacks: PianoUiCallbacks,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val overlayVisible = overlayMode != OverlayMode.OFF
    val isPlaying = playback.status == PlaybackStatus.PLAYING

    val rpcConnected = hasToken && probe != null && probe.ok && probe.shizukuConnected
    val needsSetup = !overlayPermGranted || !hasToken || (probe != null && (!probe.ok || !probe.shizukuConnected))
    val wizardBadge = when {
        !overlayPermGranted || !hasToken -> "待配置"
        rpcConnected -> "已就绪"
        probe == null -> "待测连"
        else -> "未就绪"
    }

    val menuActions = listOf(
        OverflowMenuAction(
            label = "初始化向导",
            badge = wizardBadge,
            badgeHighlight = needsSetup,
            onClick = onOpenSetupWizard
        )
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val minDim = minOf(maxWidth, maxHeight)
        val availableH = (maxHeight - 150.dp).coerceAtLeast(136.dp)
        val ringSize = when {
            maxHeight < 380.dp -> minOf(148.dp, availableH)
            minDim <= 430.dp -> if (maxHeight < 540.dp) 176.dp else 212.dp
            else -> minOf(minDim * 0.48f, availableH).coerceIn(212.dp, 360.dp)
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 64.dp, start = 20.dp, end = 20.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                HeroWavyRingButton(
                    needsPermission = !overlayPermGranted,
                    overlayVisible = overlayVisible,
                    isPlaying = isPlaying,
                    ringSize = ringSize,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        callbacks.onTogglePlayerOverlay()
                    }
                )
            }

            StickyBlurredPageHeader(
                title = "启动",
                menuActions = menuActions,
                showMenuAlertDot = !overlayPermGranted || !hasToken || !batteryOptIgnored,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PianoSetupWizardBottomSheet(
    settings: PianoSettings,
    probe: RpcConnectionProbe?,
    overlayPermGranted: Boolean,
    batteryOptIgnored: Boolean,
    callbacks: PianoUiCallbacks,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tokenInput by remember(settings.rpcToken) { mutableStateOf(settings.rpcToken) }
    val hasToken = settings.rpcToken.isNotBlank()
    val rpcReady = hasToken && probe != null && probe.ok && probe.shizukuConnected

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "初始化向导",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            WizardStepCard(
                step = "1",
                title = "悬浮窗权限",
                subtitle = if (overlayPermGranted) "已授权" else "用于显示悬浮演奏条与键位校准",
                done = overlayPermGranted,
                actionLabel = if (overlayPermGranted) "已完成" else "去开启",
                onAction = callbacks.onGrantOverlay
            )

            WizardStepCard(
                step = "2",
                title = "省电策略（建议）",
                subtitle = if (batteryOptIgnored) "已忽略电池优化" else "建议设为无限制，防止后台断连",
                done = batteryOptIgnored,
                actionLabel = if (batteryOptIgnored) "已完成" else "去设置",
                onAction = callbacks.onGrantBatteryOpt
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cs.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (rpcReady) cs.primary else cs.secondaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (rpcReady) "✓" else "3",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (rpcReady) cs.onPrimary else cs.onSecondaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RPC Access Token",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    !hasToken -> "未配置，请从连点器复制 Access Token"
                                    probe == null -> "已填写，可点击测试连接"
                                    probe.ok && probe.shizukuConnected -> "已连接 · ${probe.latencyMs}ms"
                                    probe.ok -> "连点器底层未就绪"
                                    else -> probe.error
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (probe != null && (!probe.ok || !probe.shizukuConnected)) {
                                    cs.error
                                } else {
                                    cs.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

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
                                .weight(1.05f)
                                .height(38.dp)
                        ) {
                            Text(
                                text = "粘贴",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Button(
                            onClick = callbacks.onProbeRpc,
                            enabled = hasToken,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(38.dp)
                        ) {
                            Text(
                                text = "测试连接",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = callbacks.onOpenClickerApp,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.0f)
                                .height(38.dp)
                        ) {
                            Text(
                                text = "打开连点器",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardStepCard(
    step: String,
    title: String,
    subtitle: String,
    done: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (done) cs.primary else cs.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (done) "✓" else step,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (done) cs.onPrimary else cs.onSecondaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (done) {
                FilledTonalButton(
                    onClick = onAction,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cs.secondaryContainer.copy(alpha = 0.6f)
                    )
                ) {
                    Text(actionLabel)
                }
            } else {
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun HeroWavyRingButton(
    needsPermission: Boolean,
    overlayVisible: Boolean,
    isPlaying: Boolean,
    ringSize: Dp,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "heroPressScale"
    )

    val openFraction by animateFloatAsState(
        targetValue = if (overlayVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 620, easing = HeroRingEasing),
        label = "heroRingOpenFraction"
    )

    val wavePhase = if (overlayVisible || openFraction > 0.002f) {
        val waveTransition = rememberInfiniteTransition(label = "heroWavyRingTransition")
        val animatedPhase by waveTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "heroWavyRingPhase"
        )
        animatedPhase
    } else {
        0f
    }

    val activeRingColor by animateColorAsState(
        targetValue = when {
            needsPermission && !overlayVisible -> cs.tertiary
            else -> cs.primary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "heroRingColor"
    )

    val trackColor = cs.secondaryContainer
    val wavyPath = remember { Path() }
    val triPath = remember { Path() }
    val scaleRatio = (ringSize / 212.dp).coerceIn(0.85f, 1.7f)
    val labelBaseStyle = MaterialTheme.typography.titleLarge
    val labelStyle = if (scaleRatio > 1.05f) {
        val fontScale = 1f + (scaleRatio - 1f) * 0.42f
        labelBaseStyle.copy(
            fontSize = if (labelBaseStyle.fontSize.isSpecified) labelBaseStyle.fontSize * fontScale else labelBaseStyle.fontSize,
            lineHeight = if (labelBaseStyle.lineHeight.isSpecified) labelBaseStyle.lineHeight * fontScale else labelBaseStyle.lineHeight
        )
    } else {
        labelBaseStyle
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((16f * scaleRatio.coerceAtMost(1.4f)).dp)
    ) {
        Box(
            modifier = Modifier
                .size(ringSize)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = (ringSize * 0.068f).toPx()
                val maxAmpPx = (ringSize * 0.025f).toPx()
                val pad = strokePx * 0.5f + maxAmpPx + 2.dp.toPx()
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val radius = (minOf(size.width, size.height) * 0.5f - pad).coerceAtLeast(16f)

                val p = openFraction.coerceIn(0f, 1f)
                if (p <= 0.002f) {
                    drawCircle(
                        color = activeRingColor,
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = strokePx)
                    )
                } else {
                    val sepDeg = ((strokePx * 1.85f) / radius * 180.0 / PI)
                        .toFloat()
                        .coerceIn(18f, 30f)
                    val halfSep = sepDeg * 0.5f
                    val gapOpen = (p / 0.14f).coerceIn(0f, 1f)
                    val curHalfSep = halfSep * gapOpen
                    val splitSweep = 180f * p

                    val trackStartDeg = -90f - curHalfSep
                    val trackSweep = (splitSweep - sepDeg * gapOpen).coerceAtLeast(0f)
                    if (trackSweep > 1f) {
                        val arcLeft = cx - radius
                        val arcTop = cy - radius
                        val arcDiam = radius * 2f
                        drawArc(
                            color = trackColor,
                            startAngle = trackStartDeg,
                            sweepAngle = -trackSweep,
                            useCenter = false,
                            topLeft = Offset(arcLeft, arcTop),
                            size = Size(arcDiam, arcDiam),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }

                    val activeStartDeg = -90f + curHalfSep
                    val activeEndDeg = 270f - splitSweep - curHalfSep
                    val activeSweepDeg = (activeEndDeg - activeStartDeg).coerceAtLeast(2f)

                    val waveFactor = p * p * (3f - 2f * p)
                    val ampPx = maxAmpPx * waveFactor
                    val steps = 128
                    val freq = 10f

                    wavyPath.reset()
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps.toFloat()
                        val deg = activeStartDeg + activeSweepDeg * t
                        val rad = (deg * PI / 180.0).toFloat()

                        val edgeRamp = if (p > 0.99f) {
                            val rIn = (t / 0.10f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                            val rOut = ((1f - t) / 0.10f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                            rIn * rOut
                        } else {
                            val rIn = (t / 0.10f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                            val rOut = ((1f - t) / 0.10f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                            (1f - p) + p * (rIn * rOut)
                        }

                        val r = radius + ampPx * edgeRamp * cos(freq * rad - wavePhase)
                        val px = cx + r * cos(rad)
                        val py = cy + r * sin(rad)
                        if (i == 0) wavyPath.moveTo(px, py) else wavyPath.lineTo(px, py)
                    }

                    drawPath(
                        path = wavyPath,
                        color = activeRingColor,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            AnimatedContent(
                targetState = overlayVisible,
                transitionSpec = {
                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(200))) togetherWith
                        (fadeOut(tween(160)) + scaleOut(targetScale = 0.8f, animationSpec = tween(160)))
                },
                label = "heroCenterIcon"
            ) { isOpen ->
                Canvas(modifier = Modifier.size(ringSize * 0.30f)) {
                    if (isOpen) {
                        val barW = size.width * 0.21f
                        val barH = size.height * 0.64f
                        val gap = size.width * 0.16f
                        val corner = CornerRadius(barW * 0.22f, barW * 0.22f)
                        val totalW = barW * 2f + gap
                        val leftX = (size.width - totalW) * 0.5f
                        val topY = (size.height - barH) * 0.5f

                        drawRoundRect(
                            color = activeRingColor,
                            topLeft = Offset(leftX, topY),
                            size = Size(barW, barH),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = activeRingColor,
                            topLeft = Offset(leftX + barW + gap, topY),
                            size = Size(barW, barH),
                            cornerRadius = corner
                        )
                    } else {
                        val h = size.height * 0.64f
                        val w = h * 0.86f
                        val cx = size.width * 0.5f + w * 0.08f
                        val cy = size.height * 0.5f
                        val p1 = Offset(cx - w * 0.5f, cy - h * 0.5f)
                        val p2 = Offset(cx + w * 0.5f, cy)
                        val p3 = Offset(cx - w * 0.5f, cy + h * 0.5f)

                        drawRoundedTriangle(
                            path = triPath,
                            a = p1,
                            b = p2,
                            c = p3,
                            cornerRadius = h * 0.14f,
                            color = activeRingColor
                        )
                    }
                }
            }
        }

        Text(
            text = when {
                overlayVisible -> if (isPlaying) "演奏中" else "关闭悬浮窗"
                needsPermission -> "授权悬浮窗"
                else -> "开启悬浮窗"
            },
            style = labelStyle,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface
        )
    }
}

private fun DrawScope.drawRoundedTriangle(
    path: Path,
    a: Offset,
    b: Offset,
    c: Offset,
    cornerRadius: Float,
    color: Color
) {
    fun moveToward(from: Offset, to: Offset, dist: Float): Offset {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1e-3f)
        val frac = (dist / len).coerceIn(0f, 0.45f)
        return Offset(from.x + dx * frac, from.y + dy * frac)
    }

    val aIn = moveToward(a, c, cornerRadius)
    val aOut = moveToward(a, b, cornerRadius)
    val bIn = moveToward(b, a, cornerRadius)
    val bOut = moveToward(b, c, cornerRadius)
    val cIn = moveToward(c, b, cornerRadius)
    val cOut = moveToward(c, a, cornerRadius)

    path.reset()
    path.moveTo(aOut.x, aOut.y)
    path.lineTo(bIn.x, bIn.y)
    path.quadraticTo(b.x, b.y, bOut.x, bOut.y)
    path.lineTo(cIn.x, cIn.y)
    path.quadraticTo(c.x, c.y, cOut.x, cOut.y)
    path.lineTo(aIn.x, aIn.y)
    path.quadraticTo(a.x, a.y, aOut.x, aOut.y)
    path.close()
    drawPath(path = path, color = color)
}
