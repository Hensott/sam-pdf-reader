package com.kir3e.pdfreader.ui.reader.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kir3e.pdfreader.R
import com.kir3e.pdfreader.domain.model.ReadingMode
import com.kir3e.pdfreader.ui.theme.LocalReaderExtendedColors
import kotlin.math.roundToInt

private const val HUD_ANIM_DURATION_MS = 250

@Composable
fun BoxScope.ReaderTopOverlayBar(
    visible: Boolean,
    title: String,
    readingMode: ReadingMode,
    onBackClick: () -> Unit,
    onReadingModeChange: (ReadingMode) -> Unit,
    onHideHudClick: () -> Unit,
    modifier: Modifier = Modifier,
    onReadingModeBoundsChanged: (Rect) -> Unit = {},
    onHideHudBoundsChanged: (Rect) -> Unit = {}
) {
    val extendedColors = LocalReaderExtendedColors.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) { -it },
        exit = fadeOut(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) { -it },
        modifier = modifier.align(Alignment.TopCenter)
    ) {
        Surface(
            color = extendedColors.readerPanel,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(start = 8.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )

                    ReadingModePillToggle(
                        selectedMode = readingMode,
                        onModeSelected = onReadingModeChange,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            onReadingModeBoundsChanged(coords.boundsInRoot())
                        }
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = onHideHudClick,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            onHideHudBoundsChanged(coords.boundsInRoot())
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = stringResource(R.string.action_hide_hud),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun ReadingModePillToggle(
    selectedMode: ReadingMode,
    onModeSelected: (ReadingMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalReaderExtendedColors.current

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ReadingModeOption(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                contentDescription = stringResource(R.string.reading_mode_paged),
                selected = selectedMode == ReadingMode.PAGED,
                activeBackground = extendedColors.pillActive,
                onClick = { onModeSelected(ReadingMode.PAGED) }
            )
            ReadingModeOption(
                icon = Icons.Rounded.SwapVert,
                contentDescription = stringResource(R.string.reading_mode_scroll),
                selected = selectedMode == ReadingMode.VERTICAL_SCROLL,
                activeBackground = extendedColors.pillActive,
                onClick = { onModeSelected(ReadingMode.VERTICAL_SCROLL) }
            )
        }
    }
}

@Composable
private fun ReadingModeOption(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    activeBackground: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 32.dp)
            .clip(CircleShape)
            .background(if (selected) activeBackground else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun BoxScope.ReaderBottomOverlayCard(
    visible: Boolean,
    currentPageIndex: Int,
    totalPages: Int,
    onJumpToPage: (Int) -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalReaderExtendedColors.current
    val maxPageIndex = (totalPages - 1).coerceAtLeast(0)

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubbingValue by remember(currentPageIndex) {
        mutableFloatStateOf(currentPageIndex.toFloat())
    }

    val activeIndex = if (isScrubbing) {
        scrubbingValue.roundToInt().coerceIn(0, maxPageIndex)
    } else {
        currentPageIndex.coerceIn(0, maxPageIndex)
    }
    val displayPage = if (totalPages <= 0) 0 else activeIndex + 1

    AnimatedVisibility(
        visible = visible && totalPages > 0,
        enter = fadeIn(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) { it },
        exit = fadeOut(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(HUD_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) { it },
        modifier = modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(16.dp),
            color = extendedColors.readerPanel,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Slider(
                    value = activeIndex.toFloat(),
                    onValueChange = { newValue ->
                        isScrubbing = true
                        scrubbingValue = newValue
                    },
                    onValueChangeFinished = {
                        val target = scrubbingValue.roundToInt().coerceIn(0, maxPageIndex)
                        isScrubbing = false
                        onJumpToPage(target)
                    },
                    valueRange = 0f..maxPageIndex.toFloat().coerceAtLeast(1f),
                    enabled = totalPages > 1,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = extendedColors.trackInactive
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = activeIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = stringResource(R.string.previous_page),
                            tint = if (activeIndex > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }

                    Text(
                        text = stringResource(R.string.page_progress, displayPage, totalPages),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = onNextPage,
                        enabled = activeIndex < maxPageIndex
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = stringResource(R.string.next_page),
                            tint = if (activeIndex < maxPageIndex) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }
                }
            }
        }
    }
}
