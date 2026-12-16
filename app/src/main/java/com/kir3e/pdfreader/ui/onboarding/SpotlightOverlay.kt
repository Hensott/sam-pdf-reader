package com.kir3e.pdfreader.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kir3e.pdfreader.R
import kotlin.math.roundToInt

data class SpotlightStep(
    val targetBoundsInRoot: Rect?,
    val cornerRadius: Dp = 14.dp,
    val cutoutPadding: Dp = 8.dp,
    val description: String
)

@Composable
fun SpotlightOverlay(
    steps: List<SpotlightStep>,
    currentStepIndex: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (steps.isEmpty()) return
    val safeIndex = currentStepIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[safeIndex]
    val isLastStep = safeIndex == steps.lastIndex

    var overlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var tooltipSize by remember { mutableStateOf(IntSize.Zero) }

    val density = LocalDensity.current
    val paddingPx = with(density) { currentStep.cutoutPadding.toPx() }
    val targetCornerPx = with(density) { currentStep.cornerRadius.toPx() }
    val strokeWidthPx = with(density) { 2.5.dp.toPx() }
    val tooltipGapPx = with(density) { 16.dp.toPx() }
    val verticalEdgeMarginPx = with(density) { 56.dp.toPx() }

    val rawLocalRect = currentStep.targetBoundsInRoot?.let { rect ->
        Rect(
            left = rect.left - overlayOriginInRoot.x - paddingPx,
            top = rect.top - overlayOriginInRoot.y - paddingPx,
            right = rect.right - overlayOriginInRoot.x + paddingPx,
            bottom = rect.bottom - overlayOriginInRoot.y + paddingPx
        )
    }

    val fallbackRect = if (containerSize.width > 0 && containerSize.height > 0) {
        val w = containerSize.width * 0.6f
        val h = with(density) { 64.dp.toPx() }
        val left = (containerSize.width - w) / 2f
        val top = (containerSize.height - h) / 2f
        Rect(left, top, left + w, top + h)
    } else {
        Rect.Zero
    }

    val effectiveRect = rawLocalRect ?: fallbackRect
    val hasValidTarget = rawLocalRect != null && rawLocalRect.width > 0f && rawLocalRect.height > 0f

    val animSpec = tween<Float>(durationMillis = 320, easing = FastOutSlowInEasing)
    val animLeft by animateFloatAsState(effectiveRect.left, animSpec, label = "spot_left")
    val animTop by animateFloatAsState(effectiveRect.top, animSpec, label = "spot_top")
    val animRight by animateFloatAsState(effectiveRect.right, animSpec, label = "spot_right")
    val animBottom by animateFloatAsState(effectiveRect.bottom, animSpec, label = "spot_bottom")
    val animRadius by animateFloatAsState(targetCornerPx, animSpec, label = "spot_radius")
    val cutoutAlpha by animateFloatAsState(if (hasValidTarget) 1f else 0f, animSpec, label = "spot_alpha")

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayOriginInRoot = coords.positionInRoot()
                containerSize = coords.size
            }
            // Consume all pointer events so touches never leak to views beneath the onboarding overlay
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.80f))

            val rectW = (animRight - animLeft).coerceAtLeast(0f)
            val rectH = (animBottom - animTop).coerceAtLeast(0f)
            if (cutoutAlpha > 0.01f && rectW > 1f && rectH > 1f) {
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(animLeft, animTop),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(animRadius, animRadius),
                    alpha = cutoutAlpha,
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = Color(0xFFE5A95C).copy(alpha = cutoutAlpha),
                    topLeft = Offset(animLeft, animTop),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(animRadius, animRadius),
                    style = Stroke(width = strokeWidthPx)
                )
            }
        }

        val tooltipY = if (containerSize.height > 0 && tooltipSize.height > 0) {
            val minY = verticalEdgeMarginPx
            val maxY = (containerSize.height - tooltipSize.height - verticalEdgeMarginPx)
                .coerceAtLeast(minY)
            if (!hasValidTarget) {
                ((containerSize.height - tooltipSize.height) / 2f).coerceIn(minY, maxY)
            } else {
                val belowY = animBottom + tooltipGapPx
                val aboveY = animTop - tooltipSize.height - tooltipGapPx
                when {
                    belowY <= maxY -> belowY
                    aboveY >= minY -> aboveY
                    else -> {
                        val spaceBelow = containerSize.height - animBottom
                        val spaceAbove = animTop
                        if (spaceBelow >= spaceAbove) belowY.coerceIn(minY, maxY)
                        else aboveY.coerceIn(minY, maxY)
                    }
                }
            }
        } else {
            verticalEdgeMarginPx
        }

        val animatedTooltipY by animateFloatAsState(
            targetValue = tooltipY,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "tooltip_y"
        )

        SpotlightTooltipCard(
            stepNumber = safeIndex + 1,
            totalSteps = steps.size,
            description = currentStep.description,
            isLastStep = isLastStep,
            onNext = onNext,
            onSkip = onSkip,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset { IntOffset(x = 0, y = animatedTooltipY.roundToInt()) }
                .onSizeChanged { tooltipSize = it }
        )
    }
}

@Composable
fun SpotlightTooltipCard(
    stepNumber: Int,
    totalSteps: Int,
    description: String,
    isLastStep: Boolean,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1D1F27),
        border = BorderStroke(1.dp, Color(0xFFE5A95C).copy(alpha = 0.45f)),
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Text(
                text = stringResource(R.string.onboarding_step_counter, stepNumber, totalSteps),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE5A95C)
            )

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = description,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                label = "onboarding_desc"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFF0F2F5)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onSkip) {
                    Text(
                        text = stringResource(R.string.onboarding_skip),
                        color = Color(0xFF9CA0AA)
                    )
                }

                Button(
                    onClick = onNext,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE5A95C),
                        contentColor = Color(0xFF121318)
                    )
                ) {
                    Text(
                        text = stringResource(
                            if (isLastStep) R.string.onboarding_got_it else R.string.onboarding_next
                        ),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
