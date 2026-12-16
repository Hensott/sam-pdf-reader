package com.kir3e.pdfreader.ui.reader.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs

enum class TapZone {
    LEFT_PREVIOUS,
    CENTER_TOGGLE,
    RIGHT_NEXT
}

fun resolveTapZone(tapX: Float, widthPx: Float): TapZone {
    if (widthPx <= 0f) return TapZone.CENTER_TOGGLE
    val fraction = tapX / widthPx
    return when {
        fraction < 0.30f -> TapZone.LEFT_PREVIOUS
        fraction > 0.70f -> TapZone.RIGHT_NEXT
        else -> TapZone.CENTER_TOGGLE
    }
}

@Stable
class ReaderZoomState(
    val maxScale: Float = 4f
) {
    var scale by mutableFloatStateOf(1f)
        private set

    var offset by mutableStateOf(Offset.Zero)
        private set

    val isZoomed: Boolean
        get() = scale > 1.02f

    val isHighResTier: Boolean
        get() = scale > 1.6f

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    fun toggleDoubleTapZoom(tapPoint: Offset, containerSize: IntSize) {
        if (isZoomed) {
            reset()
        } else {
            val targetScale = 2.2f.coerceAtMost(maxScale)
            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
            val rawOffset = (center - tapPoint) * (targetScale - 1f)
            scale = targetScale
            offset = clampOffset(rawOffset, targetScale, containerSize)
        }
    }

    fun applyTransform(zoomChange: Float, panChange: Offset, centroid: Offset, containerSize: IntSize) {
        val oldScale = scale
        val newScale = (oldScale * zoomChange).coerceIn(1f, maxScale)
        if (newScale <= 1.01f) {
            reset()
            return
        }

        val scaleFactor = newScale / oldScale
        val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
        val focalShift = (centroid - center - offset) * (1f - scaleFactor)
        val nextOffset = offset + focalShift + panChange

        scale = newScale
        offset = clampOffset(nextOffset, newScale, containerSize)
    }

    private fun clampOffset(candidate: Offset, targetScale: Float, containerSize: IntSize): Offset {
        if (containerSize.width <= 0 || containerSize.height <= 0 || targetScale <= 1f) {
            return Offset.Zero
        }
        val maxX = (containerSize.width * (targetScale - 1f)) / 2f
        val maxY = (containerSize.height * (targetScale - 1f)) / 2f
        return Offset(
            x = candidate.x.coerceIn(-maxX, maxX),
            y = candidate.y.coerceIn(-maxY, maxY)
        )
    }
}

@Composable
fun rememberReaderZoomState(): ReaderZoomState = remember { ReaderZoomState() }

@Composable
fun ZoomableTapBox(
    zoomState: ReaderZoomState,
    onTapZone: (TapZone) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .onSizeChanged { containerSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        zoomState.toggleDoubleTapZoom(tapOffset, containerSize)
                    },
                    onTap = { tapOffset ->
                        onTapZone(resolveTapZone(tapOffset.x, containerSize.width.toFloat()))
                    }
                )
            }
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                        var zoom = 1f
                        var pan = Offset.Zero
                        var pastTouchSlop = false

                        do {
                            val event = awaitPointerEvent()
                            val canceled = event.changes.any { it.isConsumed }
                            if (canceled) break

                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val centroidSize = event.calculateCentroidSize(useCurrent = false)

                                if (!pastTouchSlop) {
                                    zoom *= zoomChange
                                    pan += panChange
                                    val zoomMotion = abs(1f - zoom) * centroidSize
                                    val panMotion = pan.getDistance()
                                    if (zoomMotion > touchSlop || panMotion > touchSlop) {
                                        pastTouchSlop = true
                                    }
                                }

                                if (pastTouchSlop && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    zoomState.applyTransform(
                                        zoomChange = zoomChange,
                                        panChange = panChange,
                                        centroid = centroid,
                                        containerSize = containerSize
                                    )
                                }

                                event.changes.forEach {
                                    if (it.positionChanged()) it.consume()
                                }
                            } else if (pressedCount == 1 && zoomState.isZoomed) {
                                val panChange = event.calculatePan()
                                if (!pastTouchSlop) {
                                    pan += panChange
                                    if (pan.getDistance() > touchSlop) {
                                        pastTouchSlop = true
                                    }
                                }
                                if (pastTouchSlop && panChange != Offset.Zero) {
                                    zoomState.applyTransform(
                                        zoomChange = 1f,
                                        panChange = panChange,
                                        centroid = Offset.Zero,
                                        containerSize = containerSize
                                    )
                                    event.changes.forEach {
                                        if (it.positionChanged()) it.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = zoomState.scale
                    scaleY = zoomState.scale
                    translationX = zoomState.offset.x
                    translationY = zoomState.offset.y
                },
            content = content
        )
    }
}
