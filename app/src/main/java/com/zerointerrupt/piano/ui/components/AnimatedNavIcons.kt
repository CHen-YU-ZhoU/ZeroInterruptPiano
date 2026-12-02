package com.zerointerrupt.piano.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zerointerrupt.piano.ui.PianoMainTab
import kotlin.math.PI
import kotlin.math.sin

private val EaseOutBack = CubicBezierEasing(0.34f, 1.45f, 0.64f, 1f)
private val EaseOutCubic = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val EaseInOutCubic = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

/**
 * Animated Material 3 navigation icons for all 4 Piano tabs using the exact same
 * linear master timeline & offscreen Canvas craft as ZeroInterruptClicker:
 * - HOME: Solid house silhouette whose central vertical door seam pulls open left & right.
 * - SCORES: Eighth note hops gently with a subtle rhythmic swing as its notehead fills solid,
 *           flag waves elastically, and dual acoustic arcs shimmer out from the stem.
 * - CALIBRATION: Reticle outer ticks rotate and tighten into lock while the bullseye core pops
 *                solid and emits a brief calibration pulse ring.
 * - TUNING: Three mixer slider knobs glide with staggered fine-tuning passes into solid vertical bars.
 */
@Composable
fun AnimatedPianoTabIcon(
    tab: PianoMainTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    sizeDp: Int = 21
) {
    val tint = LocalContentColor.current
    val anim = remember { Animatable(if (selected) 1f else 0f) }
    var prevSelected by remember { mutableStateOf(selected) }

    LaunchedEffect(selected) {
        if (selected && !prevSelected) {
            anim.snapTo(0f)
            val duration = when (tab) {
                PianoMainTab.HOME -> 700
                PianoMainTab.SCORES -> 840
                PianoMainTab.CALIBRATION -> 760
                PianoMainTab.TUNING -> 740
            }
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = duration, easing = LinearEasing)
            )
        } else if (!selected) {
            anim.snapTo(0f)
        }
        prevSelected = selected
    }

    val progress = anim.value
    Canvas(
        modifier = modifier
            .size(sizeDp.dp)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val u = size.minDimension / 24f
        when (tab) {
            PianoMainTab.HOME -> drawAnimatedHomeIcon(u, selected, progress, tint)
            PianoMainTab.SCORES -> drawAnimatedScoresIcon(u, selected, progress, tint)
            PianoMainTab.CALIBRATION -> drawAnimatedCalibrationIcon(u, selected, progress, tint)
            PianoMainTab.TUNING -> drawAnimatedTuningIcon(u, selected, progress, tint)
        }
    }
}

private fun DrawScope.drawAnimatedHomeIcon(
    u: Float,
    selected: Boolean,
    t: Float,
    color: Color
) {
    if (!selected) {
        val houseStroke = Path().apply {
            moveTo(4f * u, 11.2f * u)
            lineTo(12f * u, 4.4f * u)
            lineTo(20f * u, 11.2f * u)
            moveTo(6.2f * u, 9.6f * u)
            lineTo(6.2f * u, 19.2f * u)
            lineTo(9.8f * u, 19.2f * u)
            lineTo(9.8f * u, 14.2f * u)
            lineTo(14.2f * u, 14.2f * u)
            lineTo(14.2f * u, 19.2f * u)
            lineTo(17.8f * u, 19.2f * u)
            lineTo(17.8f * u, 9.6f * u)
        }
        drawPath(
            path = houseStroke,
            color = color,
            style = Stroke(width = 1.85f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        return
    }

    val settleLift = if (t < 0.35f) {
        -sin((t / 0.35f) * PI).toFloat() * 0.9f * u
    } else {
        0f
    }
    val seamAppear = (t / 0.22f).coerceIn(0f, 1f)
    val openRaw = ((t - 0.20f) / 0.80f).coerceIn(0f, 1f)
    val openEase = EaseOutBack.transform(openRaw).coerceIn(0f, 1.08f)

    val maxHalfW = 2.35f * u
    val doorHalfW = (0.38f * u * seamAppear + (maxHalfW - 0.38f * u) * openEase)
        .coerceIn(0f, 2.55f * u)
    val doorTopY = (14.4f - 0.8f * openEase.coerceAtMost(1f)) * u
    val doorBotY = 20.4f * u

    translate(top = settleLift) {
        val solidHouse = Path().apply {
            moveTo(12f * u, 3.8f * u)
            lineTo(20.6f * u, 11.2f * u)
            lineTo(18.5f * u, 11.2f * u)
            lineTo(18.5f * u, 19.1f * u)
            quadraticTo(18.5f * u, 20.0f * u, 17.5f * u, 20.0f * u)
            lineTo(6.5f * u, 20.0f * u)
            quadraticTo(5.5f * u, 20.0f * u, 5.5f * u, 19.1f * u)
            lineTo(5.5f * u, 11.2f * u)
            lineTo(3.4f * u, 11.2f * u)
            close()
        }
        drawPath(path = solidHouse, color = color)

        if (doorHalfW > 0.1f) {
            val corner = (0.75f * u).coerceAtMost(doorHalfW * 0.85f)
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(12f * u - doorHalfW, doorTopY),
                size = Size(doorHalfW * 2f, doorBotY - doorTopY),
                cornerRadius = CornerRadius(corner, corner),
                blendMode = BlendMode.Clear
            )
        }
    }
}

private fun DrawScope.drawAnimatedScoresIcon(
    u: Float,
    selected: Boolean,
    t: Float,
    color: Color
) {
    val headCenter = Offset(9.2f * u, 17.0f * u)
    val rx = 3.2f * u
    val ry = 2.45f * u
    val stemX = 12.0f * u

    fun drawMainNoteHead(center: Offset, fill: Boolean, strokeW: Float) {
        rotate(degrees = -18f, pivot = center) {
            val tl = Offset(center.x - rx, center.y - ry)
            val sz = Size(rx * 2f, ry * 2f)
            if (fill) {
                drawOval(color = color, topLeft = tl, size = sz)
            } else {
                drawOval(color = color, topLeft = tl, size = sz, style = Stroke(width = strokeW))
            }
        }
    }

    if (!selected) {
        val sw = 1.8f * u
        drawMainNoteHead(headCenter, fill = false, strokeW = sw)
        val stemAndFlag = Path().apply {
            moveTo(stemX, 16.4f * u)
            lineTo(stemX, 4.6f * u)
            cubicTo(14.8f * u, 4.8f * u, 17.5f * u, 6.2f * u, 17.8f * u, 8.9f * u)
        }
        drawPath(
            path = stemAndFlag,
            color = color,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        return
    }

    // Subtle playful pulse on the main eighth note while 3 tiny notes pop & float upward out of it
    val hopFade = (1f - (t / 0.65f).coerceIn(0f, 1f))
    val swayDeg = -sin(t * 2.0 * PI).toFloat() * hopFade * 7f
    val popScale = 0.88f + 0.12f * EaseOutBack.transform((t / 0.45f).coerceIn(0f, 1f)).coerceIn(0f, 1.12f)

    scale(scaleX = popScale, scaleY = popScale, pivot = headCenter) {
        rotate(degrees = swayDeg, pivot = headCenter) {
            drawMainNoteHead(headCenter, fill = true, strokeW = 0f)
            // Bold stem + smooth curved eighth-note flag
            val solidFlag = Path().apply {
                moveTo(stemX - 1.0f * u, 16.6f * u)
                lineTo(stemX - 1.0f * u, 4.2f * u)
                lineTo(stemX + 0.9f * u, 4.2f * u)
                cubicTo(14.5f * u, 4.5f * u, 17.9f * u, 5.8f * u, 18.2f * u, 9.2f * u)
                cubicTo(16.6f * u, 7.6f * u, 14.6f * u, 7.2f * u, stemX + 1.1f * u, 7.4f * u)
                lineTo(stemX + 1.1f * u, 16.6f * u)
                close()
            }
            drawPath(path = solidFlag, color = color)
        }
    }

    // Pop 3 miniature eighth notes floating playfully up & out (similar rhythm to Clicker's Lab bubbles)
    fun drawPoppingMiniNote(
        startT: Float,
        endT: Float,
        startX: Float,
        endX: Float,
        startY: Float,
        endY: Float,
        noteScale: Float
    ) {
        if (t <= startT || t >= endT) return
        val p = ((t - startT) / (endT - startT)).coerceIn(0f, 1f)
        val eased = EaseOutCubic.transform(p)
        val fadeIn = (p / 0.18f).coerceIn(0f, 1f)
        val fadeOut = if (p > 0.62f) ((1f - p) / 0.38f).coerceIn(0f, 1f) else 1f
        val alpha = fadeIn * fadeOut
        if (alpha <= 0.01f) return

        val nx = (startX + (endX - startX) * eased + sin(p * 2.0 * PI).toFloat() * 0.6f) * u
        val ny = (startY + (endY - startY) * eased) * u
        val s = noteScale * (0.55f + 0.45f * sin(p.coerceAtMost(0.75f) / 0.75f * PI * 0.5).toFloat()) * u
        val noteColor = color.copy(alpha = color.alpha * alpha)

        // Mini tilted oval notehead
        rotate(degrees = -18f, pivot = Offset(nx, ny)) {
            drawOval(
                color = noteColor,
                topLeft = Offset(nx - 1.15f * s, ny - 0.85f * s),
                size = Size(2.3f * s, 1.7f * s)
            )
        }
        // Mini stem + flag flick
        val miniStem = Path().apply {
            moveTo(nx + 0.95f * s, ny - 0.1f * s)
            lineTo(nx + 0.95f * s, ny - 3.6f * s)
            quadraticTo(nx + 2.5f * s, ny - 3.1f * s, nx + 2.6f * s, ny - 1.7f * s)
        }
        drawPath(
            path = miniStem,
            color = noteColor,
            style = Stroke(width = 0.85f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    drawPoppingMiniNote(
        startT = 0.06f, endT = 0.70f,
        startX = 14.0f, endX = 19.6f,
        startY = 12.6f, endY = 4.2f,
        noteScale = 1.05f
    )
    drawPoppingMiniNote(
        startT = 0.22f, endT = 0.84f,
        startX = 6.2f, endX = 3.2f,
        startY = 11.4f, endY = 3.6f,
        noteScale = 0.92f
    )
    drawPoppingMiniNote(
        startT = 0.40f, endT = 0.98f,
        startX = 15.2f, endX = 20.0f,
        startY = 15.2f, endY = 9.4f,
        noteScale = 0.95f
    )
}

private fun DrawScope.drawAnimatedCalibrationIcon(
    u: Float,
    selected: Boolean,
    t: Float,
    color: Color
) {
    val cx = 12f * u
    val cy = 12f * u
    val ringR = 6.9f * u
    val strokeW = 1.75f * u

    if (!selected) {
        drawCircle(
            color = color,
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = color,
            radius = 2.2f * u,
            center = Offset(cx, cy),
            style = Stroke(width = 1.65f * u)
        )
        val ticks = listOf(
            Offset(12f * u, 2.2f * u) to Offset(12f * u, 5.1f * u),
            Offset(12f * u, 18.9f * u) to Offset(12f * u, 21.8f * u),
            Offset(2.2f * u, 12f * u) to Offset(5.1f * u, 12f * u),
            Offset(18.9f * u, 12f * u) to Offset(21.8f * u, 12f * u)
        )
        ticks.forEach { (a, b) ->
            drawLine(color = color, start = a, end = b, strokeWidth = strokeW, cap = StrokeCap.Round)
        }
        return
    }

    // Stage 1 (0.00..0.68): Outer reticle rotates + tightens smoothly into calibrated lock
    // Stage 2 (0.16..0.85): Center bullseye core pops solid with elastic overshoot
    // Stage 3 (0.24..0.94): Crisp lock-in ripple expands briefly inside the reticle
    val rotP = EaseOutBack.transform((t / 0.72f).coerceIn(0f, 1f))
    val angle = -45f * (1f - rotP)
    val tickPull = (1f - EaseOutCubic.transform((t / 0.56f).coerceIn(0f, 1f))) * 1.4f * u
    val coreScale = EaseOutBack.transform(((t - 0.14f) / 0.62f).coerceIn(0f, 1f)).coerceAtLeast(0.25f)

    rotate(degrees = angle, pivot = Offset(cx, cy)) {
        drawCircle(
            color = color,
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = 2.0f * u)
        )
        val innerEdge = 4.9f * u
        val outerEdge = (2.0f * u - tickPull).coerceAtLeast(1.2f * u)
        val farOuter = (22.0f * u + tickPull).coerceAtMost(22.8f * u)
        val farInner = 19.1f * u
        val ticks = listOf(
            Offset(cx, outerEdge) to Offset(cx, innerEdge),
            Offset(cx, farInner) to Offset(cx, farOuter),
            Offset(outerEdge, cy) to Offset(innerEdge, cy),
            Offset(farInner, cy) to Offset(farOuter, cy)
        )
        ticks.forEach { (a, b) ->
            drawLine(color = color, start = a, end = b, strokeWidth = 2.0f * u, cap = StrokeCap.Round)
        }
    }

    // Brief calibration lock pulse ring
    if (t in 0.24f..0.92f) {
        val pp = ((t - 0.24f) / 0.68f).coerceIn(0f, 1f)
        val pulseR = (2.6f + 4.0f * EaseOutCubic.transform(pp)) * u
        val pulseAlpha = (1f - pp) * 0.65f
        drawCircle(
            color = color.copy(alpha = color.alpha * pulseAlpha),
            radius = pulseR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.25f * u)
        )
    }

    // Solid center bullseye dot
    drawCircle(
        color = color,
        radius = 3.15f * u * coreScale.coerceAtMost(1.16f),
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawAnimatedTuningIcon(
    u: Float,
    selected: Boolean,
    t: Float,
    color: Color
) {
    val rowsY = floatArrayOf(6f, 12f, 18f)
    val strokeW = 1.75f * u

    if (!selected) {
        val knobXs = floatArrayOf(15.5f, 8.5f, 13.5f)
        val r = 2.25f * u
        for (i in 0..2) {
            val y = rowsY[i] * u
            val kx = knobXs[i] * u
            if (kx - r > 3.5f * u) {
                drawLine(
                    color = color,
                    start = Offset(3.5f * u, y),
                    end = Offset(kx - r, y),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
            if (kx + r < 20.5f * u) {
                drawLine(
                    color = color,
                    start = Offset(kx + r, y),
                    end = Offset(20.5f * u, y),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                color = color,
                radius = r,
                center = Offset(kx, y),
                style = Stroke(width = strokeW)
            )
        }
        return
    }

    val startXs = floatArrayOf(15.5f, 8.5f, 13.5f)
    val midXs = floatArrayOf(8.2f, 16.0f, 7.6f)
    val endXs = floatArrayOf(16.0f, 8.0f, 12.6f)
    val delays = floatArrayOf(0.00f, 0.08f, 0.16f)

    for (i in 0..2) {
        val localT = ((t - delays[i]) / (1f - delays[i])).coerceIn(0f, 1f)
        val posX = if (localT < 0.42f) {
            val e = EaseInOutCubic.transform((localT / 0.42f).coerceIn(0f, 1f))
            startXs[i] + (midXs[i] - startXs[i]) * e
        } else {
            val e = EaseOutBack.transform(((localT - 0.42f) / 0.58f).coerceIn(0f, 1f))
            midXs[i] + (endXs[i] - midXs[i]) * e
        }
        val kx = posX.coerceIn(5.0f, 19.0f) * u
        val y = rowsY[i] * u
        val gap = 2.6f * u

        if (kx - gap > 3.2f * u) {
            drawLine(
                color = color,
                start = Offset(3.2f * u, y),
                end = Offset(kx - gap, y),
                strokeWidth = 2.0f * u,
                cap = StrokeCap.Round
            )
        }
        if (kx + gap < 20.8f * u) {
            drawLine(
                color = color,
                start = Offset(kx + gap, y),
                end = Offset(20.8f * u, y),
                strokeWidth = 2.0f * u,
                cap = StrokeCap.Round
            )
        }

        val thumbW = 2.35f * u
        val thumbH = (4.6f + 1.2f * EaseOutCubic.transform(localT)) * u
        drawRoundRect(
            color = color,
            topLeft = Offset(kx - thumbW * 0.5f, y - thumbH * 0.5f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW * 0.5f, thumbW * 0.5f)
        )
    }
}

/**
 * Gmail-inspired animated trash can icon for swipe-to-delete capsules — unified with ZeroInterruptClicker.
 */
@Composable
fun AnimatedSwipeTrashIcon(
    swipeProgress: Float,
    pastThreshold: Boolean,
    swipingRight: Boolean,
    tint: Color,
    cutoutColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val lidOpen by animateFloatAsState(
        targetValue = if (pastThreshold) 1f else (swipeProgress.coerceIn(0f, 1f) * 0.18f),
        animationSpec = spring(dampingRatio = 0.46f, stiffness = 460f),
        label = "trashLidOpen"
    )

    val wobble = remember { Animatable(0f) }
    var prevPast by remember { mutableStateOf(pastThreshold) }
    LaunchedEffect(pastThreshold) {
        if (pastThreshold && !prevPast) {
            wobble.snapTo(0f)
            val dir = if (swipingRight) 1f else -1f
            wobble.animateTo(dir * 9f, tween(80, easing = FastOutSlowInEasing))
            wobble.animateTo(-dir * 5f, tween(90, easing = FastOutSlowInEasing))
            wobble.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 500f))
        }
        prevPast = pastThreshold
    }

    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val hingeSign = if (swipingRight) -1f else 1f

        rotate(degrees = wobble.value, pivot = Offset(12f * u, 14f * u)) {
            val bodyPath = Path().apply {
                moveTo(6.6f * u, 9.0f * u)
                lineTo(17.4f * u, 9.0f * u)
                lineTo(16.6f * u, 18.8f * u)
                cubicTo(16.5f * u, 20.0f * u, 15.6f * u, 20.8f * u, 14.4f * u, 20.8f * u)
                lineTo(9.6f * u, 20.8f * u)
                cubicTo(8.4f * u, 20.8f * u, 7.5f * u, 20.0f * u, 7.4f * u, 18.8f * u)
                close()
            }
            drawPath(path = bodyPath, color = tint)

            drawLine(
                color = cutoutColor,
                start = Offset(10.1f * u, 11.6f * u),
                end = Offset(10.3f * u, 18.0f * u),
                strokeWidth = 1.45f * u,
                cap = StrokeCap.Round
            )
            drawLine(
                color = cutoutColor,
                start = Offset(13.9f * u, 11.6f * u),
                end = Offset(13.7f * u, 18.0f * u),
                strokeWidth = 1.45f * u,
                cap = StrokeCap.Round
            )

            val pivotX = if (swipingRight) 6.2f * u else 17.8f * u
            val pivotY = 7.0f * u
            val lidAngle = hingeSign * lidOpen * 30f
            val lidLift = -lidOpen * 1.9f * u

            translate(top = lidLift) {
                rotate(degrees = lidAngle, pivot = Offset(pivotX, pivotY)) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(5.0f * u, 5.8f * u),
                        size = Size(14.0f * u, 2.0f * u),
                        cornerRadius = CornerRadius(1.0f * u, 1.0f * u)
                    )
                    val handlePath = Path().apply {
                        moveTo(9.5f * u, 6.0f * u)
                        lineTo(9.9f * u, 4.5f * u)
                        quadraticTo(10.2f * u, 3.6f * u, 11.1f * u, 3.6f * u)
                        lineTo(12.9f * u, 3.6f * u)
                        quadraticTo(13.8f * u, 3.6f * u, 14.1f * u, 4.5f * u)
                        lineTo(14.5f * u, 6.0f * u)
                    }
                    drawPath(
                        path = handlePath,
                        color = tint,
                        style = Stroke(width = 1.65f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}
