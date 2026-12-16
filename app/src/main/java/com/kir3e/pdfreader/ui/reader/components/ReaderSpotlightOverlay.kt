package com.kir3e.pdfreader.ui.reader.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kir3e.pdfreader.R
import com.kir3e.pdfreader.ui.onboarding.SpotlightOverlay
import com.kir3e.pdfreader.ui.onboarding.SpotlightStep
import com.kir3e.pdfreader.ui.onboarding.SpotlightTooltipCard

@Composable
fun ReaderSpotlightOverlay(
    stepIndex: Int,
    readingModeBounds: Rect?,
    hideHudBounds: Rect?,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = stepIndex == 0,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = modifier.fillMaxSize(),
        label = "reader_onboarding_mode"
    ) { isTapZonesStep ->
        if (isTapZonesStep) {
            ReaderTapZonesGuideStep(
                onNext = onNext,
                onSkip = onSkip
            )
        } else {
            val steps = listOf(
                SpotlightStep(
                    targetBoundsInRoot = null,
                    description = ""
                ),
                SpotlightStep(
                    targetBoundsInRoot = readingModeBounds,
                    cornerRadius = 20.dp,
                    description = stringResource(R.string.onboarding_reader_mode)
                ),
                SpotlightStep(
                    targetBoundsInRoot = hideHudBounds,
                    cornerRadius = 22.dp,
                    description = stringResource(R.string.onboarding_reader_hud)
                )
            )
            SpotlightOverlay(
                steps = steps,
                currentStepIndex = stepIndex,
                onNext = onNext,
                onSkip = onSkip
            )
        }
    }
}

@Composable
private fun ReaderTapZonesGuideStep(
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val amber = Color(0xFFE5A95C)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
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
        Row(modifier = Modifier.fillMaxSize()) {
            TapZoneBand(
                label = stringResource(R.string.onboarding_reader_zone_left),
                background = amber.copy(alpha = 0.18f),
                borderColor = amber.copy(alpha = 0.7f),
                modifier = Modifier
                    .weight(0.30f)
                    .fillMaxHeight()
            )
            TapZoneBand(
                label = stringResource(R.string.onboarding_reader_zone_center),
                background = amber.copy(alpha = 0.08f),
                borderColor = amber.copy(alpha = 0.4f),
                modifier = Modifier
                    .weight(0.40f)
                    .fillMaxHeight()
            )
            TapZoneBand(
                label = stringResource(R.string.onboarding_reader_zone_right),
                background = amber.copy(alpha = 0.18f),
                borderColor = amber.copy(alpha = 0.7f),
                modifier = Modifier
                    .weight(0.30f)
                    .fillMaxHeight()
            )
        }

        SpotlightTooltipCard(
            stepNumber = 1,
            totalSteps = 3,
            description = stringResource(R.string.onboarding_reader_zones_card),
            isLastStep = false,
            onNext = onNext,
            onSkip = onSkip,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        )
    }
}

@Composable
private fun TapZoneBand(
    label: String,
    background: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(background)
            .border(width = 1.dp, color = borderColor)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFF0F2F5),
            textAlign = TextAlign.Center
        )
    }
}
