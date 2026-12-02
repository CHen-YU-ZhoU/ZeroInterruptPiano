package com.zerointerrupt.piano.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

@Immutable
data class ExpressiveOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null
)

/**
 * Degree-7 (G3-continuous) high-order Bezier corner shape matching ZeroInterruptClicker's cards.
 */
class SmoothRoundedCornerShape(
    private val cornerRadius: Dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val rPx = with(density) { cornerRadius.toPx() }.coerceAtLeast(0f)
        val r = minOf(rPx, w * 0.46f, h * 0.46f)
        val path = Path()
        if (r <= 0.5f || w <= 1f || h <= 1f) {
            path.moveTo(0f, 0f)
            path.lineTo(w, 0f)
            path.lineTo(w, h)
            path.lineTo(0f, h)
            path.close()
            return Outline.Generic(path)
        }

        val d = minOf(r * 1.50f, w * 0.495f, h * 0.495f)

        path.moveTo(d, 0f)
        path.lineTo(w - d, 0f)
        for (i in 1..STEPS) {
            path.lineTo(w - UNIT_X[i] * d, UNIT_Y[i] * d)
        }

        path.lineTo(w, h - d)
        for (i in 1..STEPS) {
            path.lineTo(w - UNIT_Y[i] * d, h - UNIT_X[i] * d)
        }

        path.lineTo(d, h)
        for (i in 1..STEPS) {
            path.lineTo(UNIT_X[i] * d, h - UNIT_Y[i] * d)
        }

        path.lineTo(0f, d)
        for (i in 1..STEPS) {
            path.lineTo(UNIT_Y[i] * d, UNIT_X[i] * d)
        }

        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is SmoothRoundedCornerShape && cornerRadius == other.cornerRadius
    }

    override fun hashCode(): Int = cornerRadius.hashCode()

    private companion object {
        const val STEPS = 28
        val CTRL_X = doubleArrayOf(1.0, 0.75, 0.50, 0.25, 0.0, 0.0, 0.0, 0.0)
        val CTRL_Y = doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.25, 0.50, 0.75, 1.0)
        val BINOM = doubleArrayOf(1.0, 7.0, 21.0, 35.0, 35.0, 21.0, 7.0, 1.0)

        val UNIT_X = FloatArray(STEPS + 1)
        val UNIT_Y = FloatArray(STEPS + 1)

        init {
            for (step in 0..STEPS) {
                val t = step.toDouble() / STEPS
                val omt = 1.0 - t
                var sx = 0.0
                var sy = 0.0
                for (i in 0..7) {
                    val b = BINOM[i] * Math.pow(t, i.toDouble()) * Math.pow(omt, (7 - i).toDouble())
                    sx += b * CTRL_X[i]
                    sy += b * CTRL_Y[i]
                }
                UNIT_X[step] = sx.toFloat()
                UNIT_Y[step] = sy.toFloat()
            }
        }
    }
}

/**
 * Material 3 Expressive Connected Button Group — unified with ZeroInterruptClicker.
 */
@Composable
fun <T> ExpressiveConnectedGroup(
    options: List<ExpressiveOption<T>>,
    selectedValue: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option.value == selectedValue
            val isFirst = index == 0
            val isLast = index == options.lastIndex

            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()

            val pressScale by animateFloatAsState(
                targetValue = if (isPressed) 0.96f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
                label = "connPress_$index"
            )

            val innerTarget = when {
                isSelected -> 24.dp
                isPressed -> 14.dp
                else -> 8.dp
            }
            val innerCorner by animateDpAsState(
                targetValue = innerTarget,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 440f
                ),
                label = "connCorner_$index"
            )

            val shape = RoundedCornerShape(
                topStart = if (isFirst || isSelected) 24.dp else innerCorner,
                bottomStart = if (isFirst || isSelected) 24.dp else innerCorner,
                topEnd = if (isLast || isSelected) 24.dp else innerCorner,
                bottomEnd = if (isLast || isSelected) 24.dp else innerCorner
            )

            val bgColor by animateColorAsState(
                targetValue = if (isSelected) cs.primary else cs.secondaryContainer,
                animationSpec = tween(durationMillis = 180),
                label = "connBg_$index"
            )

            val fgColor by animateColorAsState(
                targetValue = if (isSelected) cs.onPrimary else cs.onSecondaryContainer,
                animationSpec = tween(durationMillis = 180),
                label = "connFg_$index"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(shape)
                    .background(bgColor)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option.value)
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (option.icon != null) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = option.label,
                        color = fgColor,
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Material 3 Expressive Capsule Slider — unified with ZeroInterruptClicker.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    floatingLabel: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
    compact: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val isInteracting = (isPressed || isDragged) && enabled

    val thumbWidth by animateDpAsState(
        targetValue = if (isInteracting) 6.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "sliderThumbW"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (compact) {
            if (isInteracting) 26.dp else 21.dp
        } else {
            if (isInteracting) 32.dp else 26.dp
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "sliderThumbH"
    )
    val trackHeight = if (compact) 11.dp else 14.dp

    val activeColor = if (enabled) cs.primary else cs.onSurface.copy(alpha = 0.28f)
    val inactiveColor = if (enabled) cs.secondaryContainer else cs.onSurface.copy(alpha = 0.12f)
    val stopDotColor = if (enabled) cs.primary.copy(alpha = 0.75f) else cs.onSurface.copy(alpha = 0.22f)

    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = if (compact) modifier.fillMaxWidth().height(28.dp) else modifier.fillMaxWidth(),
        thumb = {
            Box(contentAlignment = Alignment.Center) {
                if (isInteracting && floatingLabel.isNotBlank()) {
                    Popup(
                        alignment = Alignment.TopCenter,
                        offset = IntOffset(0, if (compact) -92 else -105)
                    ) {
                        AnimatedVisibility(
                            visible = isInteracting,
                            enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.8f),
                            exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.8f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = cs.inverseSurface,
                                contentColor = cs.inverseOnSurface,
                                shadowElevation = 4.dp
                            ) {
                                Text(
                                    text = floatingLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .width(thumbWidth)
                        .height(thumbHeight)
                        .clip(CircleShape)
                        .background(activeColor)
                )
            }
        },
        track = { sliderState ->
            val rangeSpan = (sliderState.valueRange.endInclusive - sliderState.valueRange.start)
                .takeIf { it > 0f } ?: 1f
            val fraction = ((sliderState.value - sliderState.valueRange.start) / rangeSpan).coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
            ) {
                val h = size.height
                val w = size.width
                val gapPx = (if (compact) 6.dp else 8.dp).toPx()
                val splitX = (w * fraction).coerceIn(0f, w)
                val radius = CornerRadius(h * 0.5f, h * 0.5f)

                val activeEnd = (splitX - gapPx).coerceAtLeast(0f)
                if (activeEnd >= h * 0.9f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(0f, 0f),
                        size = Size(activeEnd, h),
                        cornerRadius = radius
                    )
                }

                val inactiveStart = (splitX + gapPx).coerceAtMost(w)
                val inactiveWidth = (w - inactiveStart).coerceAtLeast(0f)
                if (inactiveWidth >= h * 0.9f) {
                    drawRoundRect(
                        color = inactiveColor,
                        topLeft = Offset(inactiveStart, 0f),
                        size = Size(inactiveWidth, h),
                        cornerRadius = radius
                    )
                    if (inactiveWidth > h * 0.6f) {
                        drawCircle(
                            color = stopDotColor,
                            radius = (if (compact) 1.9.dp else 2.2.dp).toPx(),
                            center = Offset(w - h * 0.5f, h * 0.5f)
                        )
                    }
                }
            }
        }
    )
}

/**
 * Label + Pill Value Badge + ExpressiveSlider block — unified with ZeroInterruptClicker's TuningTab.
 */
@Composable
fun ExpressiveSliderBlock(
    label: String,
    valueBadge: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
    onValueChangeFinished: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.38f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Surface(
                shape = CircleShape,
                color = if (enabled) cs.surfaceContainerHigh else cs.onSurface.copy(alpha = 0.08f)
            ) {
                Text(
                    text = valueBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) cs.primary else cs.onSurface.copy(alpha = 0.38f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
        ExpressiveSlider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            floatingLabel = valueBadge,
            enabled = enabled,
            steps = steps
        )
    }
}

/**
 * Clean borderless Material 3 tonal surface card — unified with ZeroInterruptClicker.
 */
@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    cornerRadius: Dp = 24.dp,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor ?: MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
fun CheckSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = null
    )
}

/**
 * Hybrid M3 Expressive selectable segmented row combining ZeroInterruptClicker's:
 * - Step-list architecture (2dp grouped spacing, 20dp outer / 4dp inner joints, borderless surfaceContainer,
 *   Gmail-style horizontal swipe-to-delete with scaling error capsule & AnimatedSwipeTrashIcon)
 * - Preset-overview selection motion (smooth surfaceContainer -> secondaryContainer fill, spring corner
 *   morph to full 20dp on selection, and 3D Y-axis flip badge from index number to primary checkmark).
 */
@Composable
fun SelectableSegmentedRow(
    indexNumber: Int,
    title: String,
    subtitle: String,
    selected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState? = null,
    listIndex: Int = -1,
    itemHeight: Dp = 62.dp,
    startMargin: Dp = 0.dp,
    endMargin: Dp = 0.dp,
    viewportCornerRadius: Dp = 24.dp,
    onDelete: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var slotWidthPx by remember { mutableIntStateOf(0) }
    val startMarginPx = with(density) { startMargin.toPx() }
    val endMarginPx = with(density) { endMargin.toPx() }
    val cardWidthPx = (slotWidthPx - startMarginPx - endMarginPx).roundToInt().coerceAtLeast(0)
    val maxSlideLeft = (cardWidthPx + startMarginPx).coerceAtLeast(1f)
    val maxSlideRight = (cardWidthPx + endMarginPx).coerceAtLeast(1f)
    val offsetX = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    val canSwipeDelete = onDelete != null
    val thresholdPx = (cardWidthPx * 0.40f).coerceAtLeast(1f)
    val absOffset = abs(offsetX.value)
    val pastThreshold = canSwipeDelete && cardWidthPx > 0 && absOffset >= thresholdPx

    var wasPastThreshold by remember { mutableStateOf(false) }
    LaunchedEffect(pastThreshold) {
        if (pastThreshold && !wasPastThreshold) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (!pastThreshold && wasPastThreshold && absOffset > 8f) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        wasPastThreshold = pastThreshold
    }

    val capsuleBg by animateColorAsState(
        targetValue = if (pastThreshold) cs.error else cs.errorContainer,
        animationSpec = tween(160),
        label = "segSwipeBg"
    )
    val capsuleIconTint by animateColorAsState(
        targetValue = if (pastThreshold) cs.onError else cs.onErrorContainer,
        animationSpec = tween(160),
        label = "segSwipeTint"
    )
    val swipeProgress = if (cardWidthPx > 0) (absOffset / thresholdPx).coerceIn(0f, 1.3f) else 0f
    val iconScale by animateFloatAsState(
        targetValue = if (pastThreshold) 1.24f else (0.72f + 0.28f * swipeProgress.coerceAtMost(1f)),
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 520f),
        label = "segIconScale"
    )
    val capsuleScaleY by animateFloatAsState(
        targetValue = if (pastThreshold) 1.0f else (0.76f + 0.18f * swipeProgress.coerceAtMost(1f)),
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 480f),
        label = "segCapsuleScaleY"
    )

    val isSwiping = absOffset > 6f
    val topCorner by animateDpAsState(
        targetValue = when {
            isFirst -> viewportCornerRadius
            isSwiping || selected -> 20.dp
            else -> 4.dp
        },
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 440f),
        label = "segTopCorner"
    )
    val bottomCorner by animateDpAsState(
        targetValue = when {
            isLast -> viewportCornerRadius
            isSwiping || selected -> 20.dp
            else -> 4.dp
        },
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 440f),
        label = "segBottomCorner"
    )
    val cardShape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = bottomCorner,
        bottomEnd = bottomCorner
    )
    val cardBg by animateColorAsState(
        targetValue = if (selected) cs.secondaryContainer else cs.surfaceContainer,
        animationSpec = tween(220),
        label = "segCardBg"
    )

    val badgeFlip by animateFloatAsState(
        targetValue = if (selected) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 270f),
        label = "segBadgeFlip"
    )

    val draggableState = rememberDraggableState { delta ->
        if (canSwipeDelete && !isDismissing) {
            scope.launch {
                offsetX.snapTo((offsetX.value + delta).coerceIn(-maxSlideLeft, maxSlideRight))
            }
        }
    }

    // Mirrors ZeroInterruptClicker's PresetVerticalCarouselCard viewport-edge pill compression & fade
    val edgeCompressModifier = if (listState != null && listIndex >= 0) {
        Modifier.layout { measurable, constraints ->
            val fullH = constraints.maxHeight
            val info = listState.layoutInfo
            val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == listIndex }
            val minH = 30.dp.roundToPx().coerceAtMost(fullH)
            val targetH: Int
            val yOffset: Int
            if (itemInfo == null || info.viewportSize.height <= 0) {
                targetH = fullH
                yOffset = 0
            } else {
                val vpStart = info.viewportStartOffset
                val vpEnd = info.viewportEndOffset
                val top = itemInfo.offset
                val bottom = top + itemInfo.size
                if (top < vpStart) {
                    val visible = (bottom - vpStart).coerceIn(minH, fullH)
                    targetH = visible
                    yOffset = fullH - visible
                } else if (bottom > vpEnd) {
                    val visible = (vpEnd - top).coerceIn(minH, fullH)
                    targetH = visible
                    yOffset = 0
                } else {
                    targetH = fullH
                    yOffset = 0
                }
            }
            val placeable = measurable.measure(
                constraints.copy(minHeight = targetH, maxHeight = targetH)
            )
            layout(placeable.width, fullH) {
                placeable.placeRelative(0, yOffset)
            }
        }
    } else {
        Modifier
    }

    val contentFadeModifier = if (listState != null && listIndex >= 0) {
        Modifier.graphicsLayer {
            val info = listState.layoutInfo
            val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == listIndex }
            val visFrac = if (itemInfo != null && itemInfo.size > 4 && info.viewportSize.height > 0) {
                val vpStart = info.viewportStartOffset
                val vpEnd = info.viewportEndOffset
                val top = itemInfo.offset
                val bottom = top + itemInfo.size
                val visible = (minOf(bottom, vpEnd) - maxOf(top, vpStart)).coerceAtLeast(0)
                (visible.toFloat() / itemInfo.size.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
            alpha = ((visFrac - 0.55f) / 0.25f).coerceIn(0f, 1f)
        }
    } else {
        Modifier
    }

    val outerSlotModifier = if (listState != null && listIndex >= 0) {
        modifier
            .fillMaxWidth()
            .height(itemHeight)
    } else {
        modifier.fillMaxWidth()
    }

    val viewportClipPath = remember { Path() }
    val viewportCornerPx = with(density) { viewportCornerRadius.toPx() }
    val viewportClipModifier = if (listState != null && listIndex >= 0) {
        Modifier.drawWithContent {
            val info = listState.layoutInfo
            val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == listIndex }
            if (itemInfo != null && info.viewportSize.height > 0) {
                val vpTop = (info.viewportStartOffset - itemInfo.offset).toFloat()
                val vpBottom = (info.viewportEndOffset - itemInfo.offset).toFloat()
                val swipingNow = abs(offsetX.value) > 1f
                val clipLeft = if (swipingNow) 0f else startMarginPx
                val clipRight = if (swipingNow) size.width else (size.width - endMarginPx)
                val r = if (swipingNow) 0f else viewportCornerPx
                viewportClipPath.reset()
                viewportClipPath.addRoundRect(
                    RoundRect(
                        left = clipLeft,
                        top = vpTop,
                        right = clipRight.coerceAtLeast(clipLeft + 1f),
                        bottom = vpBottom.coerceAtLeast(vpTop + 1f),
                        cornerRadius = CornerRadius(r, r)
                    )
                )
                clipPath(viewportClipPath) {
                    this@drawWithContent.drawContent()
                }
            } else {
                drawContent()
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = outerSlotModifier
            .onSizeChanged { slotWidthPx = it.width }
            .then(viewportClipModifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(edgeCompressModifier)
        ) {
            if (canSwipeDelete && absOffset > 1f) {
                val swipingRight = offsetX.value > 0f
                val maxCapsuleW = with(density) {
                    (cardWidthPx - 8.dp.toPx()).coerceAtLeast(36.dp.toPx()).toDp()
                }
                val revealedDp = with(density) { (absOffset - 6.dp.toPx()).coerceAtLeast(0f).toDp() }
                val capsuleWidth = revealedDp.coerceIn(36.dp, maxCapsuleW)
                val capsuleAlpha = (swipeProgress * 3.2f).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(start = startMargin, end = endMargin)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    contentAlignment = if (swipingRight) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(capsuleWidth)
                            .graphicsLayer {
                                scaleY = capsuleScaleY
                                alpha = capsuleAlpha
                            }
                            .clip(CircleShape)
                            .background(capsuleBg),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedSwipeTrashIcon(
                            swipeProgress = swipeProgress,
                            pastThreshold = pastThreshold,
                            swipingRight = swipingRight,
                            tint = capsuleIconTint,
                            cutoutColor = capsuleBg,
                            size = 22.dp,
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        )
                    }
                }
            }

            val dragModifier = if (canSwipeDelete) {
                Modifier.draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = !isDismissing,
                    onDragStopped = { velocity ->
                        val cur = offsetX.value
                        val absCur = abs(cur)
                        val shouldDismiss = cardWidthPx > 0 && (
                            absCur >= thresholdPx ||
                                (absCur >= cardWidthPx * 0.28f && sign(velocity) == sign(cur) && abs(velocity) > 1300f)
                            )
                        scope.launch {
                            if (shouldDismiss) {
                                isDismissing = true
                                val target = if (cur >= 0f) maxSlideRight * 1.05f else -maxSlideLeft * 1.05f
                                offsetX.animateTo(
                                    targetValue = target,
                                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                )
                                onDelete?.invoke()
                            } else {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
                                )
                            }
                        }
                    }
                )
            } else {
                Modifier
            }

            Surface(
                shape = cardShape,
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (listState != null && listIndex >= 0) Modifier.fillMaxHeight() else Modifier)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                    .padding(start = startMargin, end = endMargin)
                    .clip(cardShape)
                    .then(dragModifier)
                    .clickable(enabled = !isDismissing && absOffset < 4f) {
                        if (!selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelect()
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .then(contentFadeModifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (badgeFlip <= 90f) {
                            Surface(
                                shape = CircleShape,
                                color = cs.surfaceContainerHighest,
                                modifier = Modifier
                                    .size(32.dp)
                                    .graphicsLayer {
                                        rotationY = badgeFlip
                                        cameraDistance = 12f * density.density
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$indexNumber",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = cs.primary,
                                contentColor = cs.onPrimary,
                                modifier = Modifier
                                    .size(32.dp)
                                    .graphicsLayer {
                                        rotationY = badgeFlip - 180f
                                        cameraDistance = 12f * density.density
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选中",
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                lineHeight = 17.sp
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) cs.onSecondaryContainer else cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp
                                ),
                                color = if (selected) {
                                    cs.onSecondaryContainer.copy(alpha = 0.78f)
                                } else {
                                    cs.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (trailing != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            content = trailing
                        )
                    }
                }
            }
        }
    }
}

@Immutable
data class OverflowMenuAction(
    val label: String,
    val badge: String? = null,
    val badgeHighlight: Boolean = false,
    val enabled: Boolean = true,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Pinned top page header with soft Gaussian-feathered blur/fade scrim — unified with ZeroInterruptClicker.
 */
@Composable
fun StickyBlurredPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    menuActions: List<OverflowMenuAction> = emptyList(),
    showMenuAlertDot: Boolean = false,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(12.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                    }
                )
                .background(
                    Brush.verticalGradient(
                        0.00f to cs.background.copy(alpha = 0.96f),
                        0.56f to cs.background.copy(alpha = 0.90f),
                        0.76f to cs.background.copy(alpha = 0.62f),
                        0.92f to cs.background.copy(alpha = 0.20f),
                        1.00f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .background(
                    Brush.verticalGradient(
                        0.00f to cs.background.copy(alpha = 0.95f),
                        0.72f to cs.background.copy(alpha = 0.84f),
                        1.00f to Color.Transparent
                    )
                )
        )
        PageTopHeader(
            title = title,
            menuActions = menuActions,
            showMenuAlertDot = showMenuAlertDot,
            trailingAction = trailingAction,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

/**
 * Clean Material 3 single-line top bar matching ZeroInterruptClicker's PageTopHeader.
 */
@Composable
fun PageTopHeader(
    title: String,
    modifier: Modifier = Modifier,
    menuActions: List<OverflowMenuAction> = emptyList(),
    showMenuAlertDot: Boolean = false,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (trailingAction != null) {
                trailingAction()
            }
            if (menuActions.isNotEmpty()) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "更多",
                                tint = cs.onSurfaceVariant
                            )
                            if (showMenuAlertDot) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(cs.error)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = cs.surfaceContainerHigh
                    ) {
                        menuActions.forEach { item ->
                            DropdownMenuItem(
                                enabled = item.enabled,
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = item.label,
                                            color = if (item.isDestructive && item.enabled) {
                                                cs.error
                                            } else {
                                                Color.Unspecified
                                            }
                                        )
                                        if (!item.badge.isNullOrBlank()) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (item.badgeHighlight) {
                                                    cs.errorContainer
                                                } else {
                                                    cs.secondaryContainer
                                                }
                                            ) {
                                                Text(
                                                    text = item.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (item.badgeHighlight) {
                                                        cs.onErrorContainer
                                                    } else {
                                                        cs.onSecondaryContainer
                                                    },
                                                    modifier = Modifier.padding(
                                                        horizontal = 7.dp,
                                                        vertical = 2.dp
                                                    )
                                                )
                                            }
                                        }
                                    }
                                },
                                onClick = {
                                    menuExpanded = false
                                    item.onClick()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Immutable
data class RecycleBinDisplayItem<T>(
    val key: String,
    val title: String,
    val subtitle: String,
    val payload: T
)

@Composable
fun <T> RecycleBinDialog(
    title: String,
    emptyText: String,
    items: List<RecycleBinDisplayItem<T>>,
    onRestore: (T) -> Unit,
    onPermanentDelete: (T) -> Unit,
    onEmptyAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, fontWeight = FontWeight.Bold)
                Text(
                    text = "已删除项目保留 7 天，到期自动清理",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        },
        text = {
            if (items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = items, key = { it.key }) { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onRestore(item.payload) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = "恢复",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                IconButton(
                                    onClick = { onPermanentDelete(item.payload) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "彻底删除",
                                        tint = cs.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = if (items.isNotEmpty()) {
            {
                TextButton(onClick = onEmptyAll) {
                    Text("清空回收站", color = cs.error)
                }
            }
        } else {
            null
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}
