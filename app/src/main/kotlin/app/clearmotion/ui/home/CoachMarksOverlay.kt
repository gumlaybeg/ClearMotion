package app.clearmotion.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearmotion.platform.BackHandler
import app.clearmotion.ui.theme.Am
import app.clearmotion.ui.theme.Motion
import app.clearmotion.ui.theme.animatedColor
import app.clearmotion.ui.theme.pressScale
import kotlin.math.roundToInt

data class CoachMarkStep(
    val id: String,
    val title: String,
    val body: String,
    val targetRect: Rect?,
    val cornerRadius: Dp = 16.dp,
)

@Composable
fun CoachMarksOverlay(
    visible: Boolean,
    steps: List<CoachMarkStep>,
    stepLabel: (Int, Int) -> String = { current, total -> "STEP $current OF $total" },
    skipLabel: String = "Skip",
    backLabel: String = "Back",
    nextLabel: String = "Next",
    doneLabel: String = "Get Started",
    onFinish: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible && steps.isNotEmpty(),
        enter = fadeIn(Motion.spring(dampingRatio = 0.88f, stiffness = 360f)),
        exit = fadeOut(Motion.exit()),
    ) {
        if (steps.isEmpty()) return@AnimatedVisibility
        var stepIndex by remember { mutableIntStateOf(0) }
        LaunchedEffect(visible) { if (visible) stepIndex = 0 }
        val safeIndex = stepIndex.coerceIn(0, steps.lastIndex)
        val current = steps[safeIndex]
        val isLast = safeIndex == steps.lastIndex

        BackHandler {
            if (safeIndex > 0) stepIndex = safeIndex - 1 else onFinish()
        }

        val density = LocalDensity.current
        val padPx = with(density) { 6.dp.toPx() }
        val fallbackRect = Rect(0f, 0f, 0f, 0f)
        val target = current.targetRect?.inflate(padPx) ?: fallbackRect
        val animatedRect by animateRectAsState(
            targetValue = target,
            animationSpec = Motion.spring(dampingRatio = 0.84f, stiffness = 360f),
            label = "coachSpotlight",
        )
        val animatedRadius by animateDpAsState(
            targetValue = current.cornerRadius + 4.dp,
            animationSpec = Motion.spring(),
            label = "coachRadius",
        )

        val pulse = rememberInfiniteTransition(label = "coachPulse")
        val ringAlpha by pulse.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "ringAlpha",
        )
        val scrimColor = Color(0xFF10131C).copy(alpha = 0.78f)
        val ringColor = Am.Accent

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .pointerInput(safeIndex) {
                    detectTapGestures {
                        if (isLast) onFinish() else stepIndex = safeIndex + 1
                    }
                },
        ) {
            val containerW = constraints.maxWidth.toFloat()
            val containerH = constraints.maxHeight.toFloat()
            val topInsetPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() + 12.dp.toPx() }
            val bottomInsetPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() + 16.dp.toPx() }
            val marginPx = with(density) { 16.dp.toPx() }
            val gapPx = with(density) { 14.dp.toPx() }

            Canvas(Modifier.fillMaxSize()) {
                val radiusPx = animatedRadius.toPx()
                val hasHole = animatedRect.width > 4f && animatedRect.height > 4f
                val path = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    if (hasHole) {
                        addRoundRect(RoundRect(animatedRect, CornerRadius(radiusPx, radiusPx)))
                    }
                }
                drawPath(path, scrimColor)
                if (hasHole) {
                    drawRoundRect(
                        color = ringColor.copy(alpha = ringAlpha),
                        topLeft = animatedRect.topLeft,
                        size = animatedRect.size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }

            var cardSize by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
            val cardW = cardSize.width.toFloat()
            val cardH = cardSize.height.toFloat()
            val hasHole = target.width > 4f && target.height > 4f

            val cardX = if (cardW <= 0f) {
                marginPx
            } else if (!hasHole) {
                ((containerW - cardW) / 2f).coerceIn(marginPx, (containerW - cardW - marginPx).coerceAtLeast(marginPx))
            } else {
                (target.center.x - cardW / 2f).coerceIn(marginPx, (containerW - cardW - marginPx).coerceAtLeast(marginPx))
            }

            val cardY = if (cardH <= 0f) {
                containerH * 0.35f
            } else if (!hasHole) {
                ((containerH - cardH) / 2f).coerceIn(topInsetPx, (containerH - cardH - bottomInsetPx).coerceAtLeast(topInsetPx))
            } else {
                val spaceBelow = containerH - bottomInsetPx - (target.bottom + gapPx)
                val spaceAbove = (target.top - gapPx) - topInsetPx
                val rawY = if (spaceBelow >= cardH || spaceBelow >= spaceAbove) {
                    target.bottom + gapPx
                } else {
                    target.top - gapPx - cardH
                }
                rawY.coerceIn(topInsetPx, (containerH - cardH - bottomInsetPx).coerceAtLeast(topInsetPx))
            }

            val animatedCardX by animateFloatAsState(
                targetValue = cardX,
                animationSpec = Motion.spring(dampingRatio = 0.86f, stiffness = 380f),
                label = "coachCardX",
            )
            val animatedCardY by animateFloatAsState(
                targetValue = cardY,
                animationSpec = Motion.spring(dampingRatio = 0.86f, stiffness = 380f),
                label = "coachCardY",
            )
            val cardShape = RoundedCornerShape(22.dp)
            val maxCardWidth = (maxWidth - 32.dp).coerceAtLeast(220.dp).coerceAtMost(360.dp)
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (if (cardSize == androidx.compose.ui.unit.IntSize.Zero) cardX else animatedCardX).roundToInt(),
                            (if (cardSize == androidx.compose.ui.unit.IntSize.Zero) cardY else animatedCardY).roundToInt(),
                        )
                    }
                    .widthIn(max = maxCardWidth)
                    .fillMaxWidth()
                    .onSizeChanged { cardSize = it }
                    .shadow(20.dp, cardShape, ambientColor = Color(0xFF0A0D14), spotColor = Color(0xFF0A0D14))
                    .clip(cardShape)
                    .background(Am.Card)
                    .border(1.dp, Am.HomeLine.copy(alpha = 0.55f), cardShape)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Am.Accent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                stepLabel(safeIndex + 1, steps.size),
                                color = Am.HomeAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                            )
                        }
                        val skipPress = remember { MutableInteractionSource() }
                        Box(
                            Modifier
                                .testTag("tutorial_skip_button")
                                .height(48.dp)
                                .pressScale(skipPress)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = skipPress,
                                    indication = LocalIndication.current,
                                    onClick = onFinish,
                                )
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(skipLabel, color = Am.HomeMid, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    AnimatedContent(
                        targetState = safeIndex,
                        modifier = Modifier.fillMaxWidth(),
                        transitionSpec = {
                            val dir = if (targetState >= initialState) 1 else -1
                            (fadeIn(Motion.spring(dampingRatio = 0.88f, stiffness = 420f)) +
                                slideInVertically(Motion.spring(dampingRatio = 0.86f, stiffness = 420f)) { (it * 0.14f * dir).roundToInt() })
                                .togetherWith(
                                    fadeOut(Motion.fast()) +
                                        slideOutVertically(Motion.exit()) { (-it * 0.1f * dir).roundToInt() },
                                )
                        },
                        label = "coachStepContent",
                    ) { idx ->
                        val step = steps[idx.coerceIn(0, steps.lastIndex)]
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                step.title,
                                color = Am.HomeTitle,
                                fontSize = 19.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                step.body,
                                color = Am.HomeDim,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            steps.indices.forEach { idx ->
                                val active = idx == safeIndex
                                val w by animateDpAsState(
                                    if (active) 18.dp else 6.dp,
                                    Motion.bouncySpring(),
                                    label = "tutorialDotW",
                                )
                                val c = animatedColor(if (active) Am.HomeAccent else Am.HomeFaint)
                                Box(Modifier.size(w, 6.dp).clip(CircleShape).background(c))
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AnimatedVisibility(
                                visible = safeIndex > 0,
                                enter = fadeIn(Motion.fast()) + scaleIn(Motion.bouncySpring(), initialScale = 0.85f),
                                exit = fadeOut(Motion.fast()) + scaleOut(Motion.fast(), targetScale = 0.85f),
                            ) {
                                val backPress = remember { MutableInteractionSource() }
                                Box(
                                    Modifier
                                        .testTag("tutorial_back_button")
                                        .height(48.dp)
                                        .pressScale(backPress)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Am.HomePanel)
                                        .clickable(
                                            interactionSource = backPress,
                                            indication = LocalIndication.current,
                                        ) { stepIndex = (safeIndex - 1).coerceAtLeast(0) }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(backLabel, color = Am.HomeTitle, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            }

                            val nextPress = remember { MutableInteractionSource() }
                            Box(
                                Modifier
                                    .testTag("tutorial_next_button")
                                    .height(48.dp)
                                    .pressScale(nextPress)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Am.HomeAccent)
                                    .clickable(
                                        interactionSource = nextPress,
                                        indication = LocalIndication.current,
                                    ) {
                                        if (isLast) onFinish() else stepIndex = safeIndex + 1
                                    }
                                    .padding(horizontal = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        if (isLast) doneLabel else nextLabel,
                                        color = Am.OnNavy,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!isLast) {
                                        Icon(HomeIcons.ChevronRight, null, Modifier.size(18.dp), tint = Am.OnNavy)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
