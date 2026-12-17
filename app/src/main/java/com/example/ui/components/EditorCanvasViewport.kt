package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ImageCompositor
import com.example.model.CanvasBackgroundType
import com.example.model.EditorLayer
import com.example.model.EditorTool
import com.example.model.LayerKind
import com.example.model.NormalizedPoint
import com.example.model.NormalizedRect
import com.example.model.ProjectDocument
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalStudioColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE_INSIDE
}

@Composable
fun EditorCanvasViewport(
    document: ProjectDocument,
    layerBitmaps: Map<String, Bitmap>,
    customBrushBitmaps: Map<String, Bitmap>,
    activeTool: EditorTool,
    canvasZoom: Float,
    canvasPan: Offset,
    cropRect: NormalizedRect,
    selectionRect: NormalizedRect?,
    onCanvasTapOutside: () -> Unit,
    onZoomPanChange: (Float, Offset) -> Unit,
    onMoveLayer: (Float, Float) -> Unit,
    onCommitMove: () -> Unit,
    onStartBrush: (NormalizedPoint) -> Unit,
    onAppendBrush: (NormalizedPoint) -> Unit,
    onFinishBrush: () -> Unit,
    onUpdateCropRect: (NormalizedRect) -> Unit,
    onUpdateSelectionRect: (NormalizedRect?) -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(activeTool) {
                if (activeTool == EditorTool.ADJUST || activeTool == EditorTool.TEXT) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        onCanvasTapOutside()
                        do {
                            val event = awaitPointerEvent()
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                onZoomPanChange(zoom, pan)
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()
        val docAspect = document.widthPx.toFloat() / document.heightPx.coerceAtLeast(1).toFloat()
        val viewAspect = maxW / maxH.coerceAtLeast(1f)

        val baseWidthPx: Float
        val baseHeightPx: Float
        if (docAspect > viewAspect) {
            baseWidthPx = maxW * 0.92f
            baseHeightPx = baseWidthPx / docAspect
        } else {
            baseHeightPx = maxH * 0.92f
            baseWidthPx = baseHeightPx * docAspect
        }

        val canvasWidthPx = (baseWidthPx * canvasZoom).coerceAtLeast(120f)
        val canvasHeightPx = (baseHeightPx * canvasZoom).coerceAtLeast(120f)
        val canvasWidthDp = with(density) { canvasWidthPx.toDp() }
        val canvasHeightDp = with(density) { canvasHeightPx.toDp() }

        val activeAdjustment = document.layers
            .lastOrNull { it.kind == LayerKind.ADJUSTMENT && it.visible }
        val adjustmentFilter = activeAdjustment?.let {
            ColorFilter.colorMatrix(
                ImageCompositor.buildComposeColorMatrix(it.adjustments, it.opacity)
            )
        }

        var activeCropHandle by remember { mutableStateOf<CropHandle?>(null) }
        var selectionStart by remember { mutableStateOf<NormalizedPoint?>(null) }

        Box(
            modifier = Modifier
                .offset { IntOffset(canvasPan.x.roundToInt(), canvasPan.y.roundToInt()) }
                .width(canvasWidthDp)
                .height(canvasHeightDp)
                .clip(RoundedCornerShape(2.dp))
                .border(1.dp, studio.border, RoundedCornerShape(2.dp))
                .clipToBounds()
                .testTag("editor_canvas")
        ) {
            // 1. Canvas Background
            when (document.backgroundType) {
                CanvasBackgroundType.TRANSPARENT -> {
                    CheckerboardBox(modifier = Modifier.fillMaxSize(), cellSize = 10.dp)
                }
                CanvasBackgroundType.WHITE -> {
                    Box(modifier = Modifier.fillMaxSize().background(Color.White))
                }
                CanvasBackgroundType.BLACK -> {
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF121212)))
                }
                CanvasBackgroundType.CUSTOM -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(document.customBackgroundColorArgb))
                    )
                }
            }

            // 2. Layers Rendered Bottom-to-Top
            document.layers.asReversed().forEach { layer ->
                if (!layer.visible || layer.opacity <= 0.01f) return@forEach
                if (layer.kind == LayerKind.ADJUSTMENT) return@forEach

                val useMask = layer.hasMask && layer.maskEnabled
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (useMask) {
                                Modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            } else Modifier
                        )
                ) {
                    when (layer.kind) {
                        LayerKind.BACKGROUND, LayerKind.IMAGE -> {
                            val bmp = layerBitmaps[layer.id]
                            if (bmp != null) {
                                val imgBmp = remember(bmp) { bmp.asImageBitmap() }
                                val shadowPayload = remember(
                                    bmp,
                                    layer.dropShadow.enabled,
                                    layer.dropShadow.colorArgb,
                                    layer.dropShadow.blurRadius
                                ) {
                                    if (layer.dropShadow.enabled) {
                                        ImageCompositor.createShadowBitmapForLayer(
                                            source = bmp,
                                            colorArgb = layer.dropShadow.colorArgb,
                                            blurRadiusRef = layer.dropShadow.blurRadius
                                        )
                                    } else null
                                }
                                val shadowImgBmp = remember(shadowPayload) {
                                    shadowPayload?.bitmap?.asImageBitmap()
                                }

                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val srcAspect = imgBmp.width.toFloat() / imgBmp.height.coerceAtLeast(1).toFloat()
                                    val dstAspect = size.width / size.height.coerceAtLeast(1f)
                                    val drawW: Float
                                    val drawH: Float
                                    if (srcAspect > dstAspect) {
                                        drawH = size.height * layer.scale
                                        drawW = drawH * srcAspect
                                    } else {
                                        drawW = size.width * layer.scale
                                        drawH = drawW / srcAspect
                                    }
                                    val dx = (size.width - drawW) / 2f + layer.offsetX * size.width
                                    val dy = (size.height - drawH) / 2f + layer.offsetY * size.height

                                    if (shadowPayload != null && shadowImgBmp != null && layer.dropShadow.opacity > 0.01f) {
                                        val (sOffX, sOffY) = ImageCompositor.computeShadowOffset(
                                            distance = layer.dropShadow.distance,
                                            angleDeg = layer.dropShadow.angleDeg,
                                            referenceDimPx = size.minDimension
                                        )
                                        val sW = drawW / (1f - 2f * shadowPayload.padFractionX).coerceAtLeast(0.1f)
                                        val sH = drawH / (1f - 2f * shadowPayload.padFractionY).coerceAtLeast(0.1f)
                                        val sLeft = dx - sW * shadowPayload.padFractionX + sOffX
                                        val sTop = dy - sH * shadowPayload.padFractionY + sOffY

                                        drawImage(
                                            image = shadowImgBmp,
                                            srcOffset = IntOffset.Zero,
                                            srcSize = IntSize(shadowImgBmp.width, shadowImgBmp.height),
                                            dstOffset = IntOffset(sLeft.roundToInt(), sTop.roundToInt()),
                                            dstSize = IntSize(sW.roundToInt().coerceAtLeast(1), sH.roundToInt().coerceAtLeast(1)),
                                            alpha = (layer.dropShadow.opacity * layer.opacity).coerceIn(0f, 1f)
                                        )
                                    }

                                    drawImage(
                                        image = imgBmp,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(imgBmp.width, imgBmp.height),
                                        dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
                                        dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                                        alpha = layer.opacity,
                                        colorFilter = adjustmentFilter
                                    )
                                }
                            }
                        }

                        LayerKind.PAINT -> {
                            if (layer.strokes.isNotEmpty()) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            alpha = layer.opacity,
                                            compositingStrategy = CompositingStrategy.Offscreen
                                        )
                                ) {
                                    // Drop shadow pass
                                    if (layer.dropShadow.enabled && layer.dropShadow.opacity > 0.01f) {
                                        val (sOffX, sOffY) = ImageCompositor.computeShadowOffset(
                                            distance = layer.dropShadow.distance,
                                            angleDeg = layer.dropShadow.angleDeg,
                                            referenceDimPx = size.minDimension
                                        )
                                        val sAlpha = (layer.dropShadow.opacity * layer.opacity).coerceIn(0.01f, 1f)
                                        val baseShadowColor = android.graphics.Color.argb(
                                            (sAlpha * 255).roundToInt().coerceIn(1, 255),
                                            android.graphics.Color.red(layer.dropShadow.colorArgb),
                                            android.graphics.Color.green(layer.dropShadow.colorArgb),
                                            android.graphics.Color.blue(layer.dropShadow.colorArgb)
                                        )
                                        drawIntoCanvas { canvas ->
                                            layer.strokes.forEach { stroke ->
                                                if (!stroke.isEraser) {
                                                    ImageCompositor.drawStrokeOnNativeCanvas(
                                                        canvas = canvas.nativeCanvas,
                                                        stroke = stroke.copy(opacity = stroke.opacity * sAlpha),
                                                        canvasWidth = size.width,
                                                        canvasHeight = size.height,
                                                        offsetX = layer.offsetX + (sOffX / size.width),
                                                        offsetY = layer.offsetY + (sOffY / size.height),
                                                        customBrushBitmaps = customBrushBitmaps,
                                                        isEraseOrHide = false,
                                                        overrideColorArgb = baseShadowColor
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Foreground brush strokes
                                    drawIntoCanvas { canvas ->
                                        layer.strokes.forEach { stroke ->
                                            ImageCompositor.drawStrokeOnNativeCanvas(
                                                canvas = canvas.nativeCanvas,
                                                stroke = stroke,
                                                canvasWidth = size.width,
                                                canvasHeight = size.height,
                                                offsetX = layer.offsetX,
                                                offsetY = layer.offsetY,
                                                customBrushBitmaps = customBrushBitmaps,
                                                isEraseOrHide = stroke.isEraser
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        LayerKind.TEXT -> {
                            if (layer.textContent.isNotBlank()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val textShadow = if (layer.dropShadow.enabled && layer.dropShadow.opacity > 0.01f) {
                                        val (sOffX, sOffY) = ImageCompositor.computeShadowOffset(
                                            distance = layer.dropShadow.distance,
                                            angleDeg = layer.dropShadow.angleDeg,
                                            referenceDimPx = size.minDimension
                                        )
                                        val blurPx = ((layer.dropShadow.blurRadius / 360f) * size.minDimension)
                                            .coerceAtLeast(0.5f)
                                        Shadow(
                                            color = Color(layer.dropShadow.colorArgb)
                                                .copy(alpha = (layer.dropShadow.opacity * layer.opacity).coerceIn(0f, 1f)),
                                            offset = Offset(sOffX, sOffY),
                                            blurRadius = blurPx
                                        )
                                    } else null

                                    val style = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = (layer.textSizeSp * layer.scale * canvasZoom).sp,
                                        fontWeight = if (layer.textBold) FontWeight.Bold else FontWeight.Normal,
                                        color = Color(layer.textColorArgb).copy(alpha = layer.opacity),
                                        shadow = textShadow
                                    )
                                    val measured = textMeasurer.measure(layer.textContent, style)
                                    val topLeft = Offset(
                                        x = (size.width - measured.size.width) / 2f + layer.offsetX * size.width,
                                        y = (size.height - measured.size.height) / 2f + layer.offsetY * size.height
                                    )
                                    drawText(
                                        textLayoutResult = measured,
                                        topLeft = topLeft
                                    )
                                }
                            }
                        }

                        LayerKind.ADJUSTMENT -> Unit
                    }

                    // Apply Layer Mask (DstIn) if attached and enabled
                    if (useMask) {
                        LayerMaskOverlayPass(
                            layer = layer,
                            customBrushBitmaps = customBrushBitmaps
                        )
                    }
                }
            }

            // 3. Tool-Specific Interactive Gesture Layer & Overlays
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeTool, canvasWidthPx, canvasHeightPx, cropRect) {
                        when (activeTool) {
                            EditorTool.MOVE -> {
                                detectDragGestures(
                                    onDragStart = { onCanvasTapOutside() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onMoveLayer(
                                            dragAmount.x / canvasWidthPx,
                                            dragAmount.y / canvasHeightPx
                                        )
                                    },
                                    onDragEnd = { onCommitMove() }
                                )
                            }

                            EditorTool.BRUSH -> {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        onCanvasTapOutside()
                                        onStartBrush(
                                            NormalizedPoint(
                                                (offset.x / canvasWidthPx).coerceIn(0f, 1f),
                                                (offset.y / canvasHeightPx).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pos = change.position
                                        onAppendBrush(
                                            NormalizedPoint(
                                                (pos.x / canvasWidthPx).coerceIn(0f, 1f),
                                                (pos.y / canvasHeightPx).coerceIn(0f, 1f)
                                            )
                                        )
                                    },
                                    onDragEnd = { onFinishBrush() },
                                    onDragCancel = { onFinishBrush() }
                                )
                            }

                            EditorTool.CROP -> {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        onCanvasTapOutside()
                                        val nx = offset.x / canvasWidthPx
                                        val ny = offset.y / canvasHeightPx
                                        val threshold = 0.09f
                                        activeCropHandle = when {
                                            abs(nx - cropRect.left) < threshold && abs(ny - cropRect.top) < threshold ->
                                                CropHandle.TOP_LEFT
                                            abs(nx - cropRect.right) < threshold && abs(ny - cropRect.top) < threshold ->
                                                CropHandle.TOP_RIGHT
                                            abs(nx - cropRect.left) < threshold && abs(ny - cropRect.bottom) < threshold ->
                                                CropHandle.BOTTOM_LEFT
                                            abs(nx - cropRect.right) < threshold && abs(ny - cropRect.bottom) < threshold ->
                                                CropHandle.BOTTOM_RIGHT
                                            else -> CropHandle.MOVE_INSIDE
                                        }
                                    },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        val dx = drag.x / canvasWidthPx
                                        val dy = drag.y / canvasHeightPx
                                        val next = when (activeCropHandle) {
                                            CropHandle.TOP_LEFT -> cropRect.copy(
                                                left = cropRect.left + dx,
                                                top = cropRect.top + dy
                                            )
                                            CropHandle.TOP_RIGHT -> cropRect.copy(
                                                right = cropRect.right + dx,
                                                top = cropRect.top + dy
                                            )
                                            CropHandle.BOTTOM_LEFT -> cropRect.copy(
                                                left = cropRect.left + dx,
                                                bottom = cropRect.bottom + dy
                                            )
                                            CropHandle.BOTTOM_RIGHT -> cropRect.copy(
                                                right = cropRect.right + dx,
                                                bottom = cropRect.bottom + dy
                                            )
                                            CropHandle.MOVE_INSIDE -> {
                                                val w = cropRect.width
                                                val h = cropRect.height
                                                val nl = (cropRect.left + dx).coerceIn(0f, 1f - w)
                                                val nt = (cropRect.top + dy).coerceIn(0f, 1f - h)
                                                NormalizedRect(nl, nt, nl + w, nt + h)
                                            }
                                            null -> cropRect
                                        }
                                        onUpdateCropRect(next)
                                    },
                                    onDragEnd = { activeCropHandle = null }
                                )
                            }

                            EditorTool.SELECT -> {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        onCanvasTapOutside()
                                        val pt = NormalizedPoint(
                                            (offset.x / canvasWidthPx).coerceIn(0f, 1f),
                                            (offset.y / canvasHeightPx).coerceIn(0f, 1f)
                                        )
                                        selectionStart = pt
                                        onUpdateSelectionRect(
                                            NormalizedRect(pt.x, pt.y, pt.x + 0.05f, pt.y + 0.05f)
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val start = selectionStart ?: return@detectDragGestures
                                        val curX = (change.position.x / canvasWidthPx).coerceIn(0f, 1f)
                                        val curY = (change.position.y / canvasHeightPx).coerceIn(0f, 1f)
                                        onUpdateSelectionRect(
                                            NormalizedRect(
                                                left = min(start.x, curX),
                                                top = min(start.y, curY),
                                                right = max(start.x, curX),
                                                bottom = max(start.y, curY)
                                            )
                                        )
                                    },
                                    onDragEnd = { selectionStart = null }
                                )
                            }

                            else -> Unit
                        }
                    }
            ) {
                if (activeTool == EditorTool.CROP) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val l = cropRect.left * size.width
                        val t = cropRect.top * size.height
                        val r = cropRect.right * size.width
                        val b = cropRect.bottom * size.height
                        val w = r - l
                        val h = b - t

                        val scrim = Color.Black.copy(alpha = 0.52f)
                        drawRect(scrim, Offset.Zero, Size(size.width, t))
                        drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                        drawRect(scrim, Offset(0f, t), Size(l, h))
                        drawRect(scrim, Offset(r, t), Size(size.width - r, h))

                        drawRect(
                            color = Color.White.copy(alpha = 0.9f),
                            topLeft = Offset(l, t),
                            size = Size(w, h),
                            style = Stroke(width = 1.25.dp.toPx())
                        )

                        val gridColor = Color.White.copy(alpha = 0.45f)
                        for (i in 1..2) {
                            val gx = l + w * (i / 3f)
                            val gy = t + h * (i / 3f)
                            drawLine(gridColor, Offset(gx, t), Offset(gx, b), strokeWidth = 0.8.dp.toPx())
                            drawLine(gridColor, Offset(l, gy), Offset(r, gy), strokeWidth = 0.8.dp.toPx())
                        }

                        val handleSize = 7.dp.toPx()
                        val handles = listOf(
                            Offset(l, t),
                            Offset(r, t),
                            Offset(l, b),
                            Offset(r, b),
                            Offset(l + w / 2f, t),
                            Offset(l + w / 2f, b),
                            Offset(l, t + h / 2f),
                            Offset(r, t + h / 2f)
                        )
                        handles.forEach { center ->
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(center.x - handleSize / 2f, center.y - handleSize / 2f),
                                size = Size(handleSize, handleSize)
                            )
                        }
                    }
                }

                if (selectionRect != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val l = selectionRect.left * size.width
                        val t = selectionRect.top * size.height
                        val w = selectionRect.width * size.width
                        val h = selectionRect.height * size.height
                        drawRect(
                            color = studio.accentBlue.copy(alpha = 0.12f),
                            topLeft = Offset(l, t),
                            size = Size(w, h)
                        )
                        drawRect(
                            color = studio.accentBlue,
                            topLeft = Offset(l, t),
                            size = Size(w, h),
                            style = Stroke(
                                width = 1.6.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LayerMaskOverlayPass(
    layer: EditorLayer,
    customBrushBitmaps: Map<String, Bitmap>
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            ImageCompositor.applyMaskStrokesToNativeCanvas(
                canvas = canvas.nativeCanvas,
                layer = layer,
                canvasWidth = size.width,
                canvasHeight = size.height,
                customBrushBitmaps = customBrushBitmaps
            )
        }
    }
}
