package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.AdjustmentValues
import com.example.model.BrushShape
import com.example.model.BrushStroke
import com.example.model.CanvasBackgroundType
import com.example.model.EditorLayer
import com.example.model.LayerKind
import com.example.model.NormalizedRect
import com.example.model.ProjectDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class ExportResult(
    val galleryUri: Uri?,
    val shareUri: Uri,
    val fileName: String
)

data class ShadowBitmapPayload(
    val bitmap: Bitmap,
    val padFractionX: Float,
    val padFractionY: Float
)

object ImageCompositor {

    fun computeShadowOffset(
        distance: Float,
        angleDeg: Float,
        referenceDimPx: Float
    ): Pair<Float, Float> {
        val scaledDist = (distance / 360f) * referenceDimPx
        val rad = Math.toRadians(angleDeg.toDouble())
        val dx = (cos(rad) * scaledDist).toFloat()
        val dy = (sin(rad) * scaledDist).toFloat()
        return dx to dy
    }

    fun createShadowBitmapForLayer(
        source: Bitmap,
        colorArgb: Int,
        blurRadiusRef: Float
    ): ShadowBitmapPayload {
        val maxSide = max(source.width, source.height).coerceAtLeast(1)
        val previewScale = (420f / maxSide).coerceAtMost(1f)
        val w = (source.width * previewScale).roundToInt().coerceAtLeast(1)
        val h = (source.height * previewScale).roundToInt().coerceAtLeast(1)
        val scaledSource = if (previewScale < 0.99f) {
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source
        }

        val blurPx = ((blurRadiusRef / 360f) * max(w, h)).coerceIn(0f, 64f)
        val pad = (blurPx * 1.6f).roundToInt().coerceAtLeast(2)

        val alphaBmp = scaledSource.extractAlpha()
        val outBmp = Bitmap.createBitmap(w + pad * 2, h + pad * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(outBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            if (blurPx >= 0.8f) {
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
        }
        c.drawBitmap(alphaBmp, pad.toFloat(), pad.toFloat(), paint)
        alphaBmp.recycle()
        if (scaledSource !== source) scaledSource.recycle()

        return ShadowBitmapPayload(
            bitmap = outBmp,
            padFractionX = pad.toFloat() / outBmp.width.toFloat(),
            padFractionY = pad.toFloat() / outBmp.height.toFloat()
        )
    }

    fun drawStrokeOnNativeCanvas(
        canvas: Canvas,
        stroke: BrushStroke,
        canvasWidth: Float,
        canvasHeight: Float,
        offsetX: Float,
        offsetY: Float,
        customBrushBitmaps: Map<String, Bitmap>,
        isEraseOrHide: Boolean,
        overrideColorArgb: Int? = null
    ) {
        if (stroke.points.isEmpty()) return
        val refDim = minOf(canvasWidth, canvasHeight)
        val strokeWidthPx = (stroke.widthNormalized * refDim).coerceAtLeast(2f)
        val alphaInt = (stroke.opacity.coerceIn(0.01f, 1f) * 255f).roundToInt().coerceIn(1, 255)
        val effectiveColor = overrideColorArgb ?: stroke.colorArgb

        val softness = when (stroke.shape) {
            BrushShape.AIRBRUSH -> max(1f - stroke.hardness, 0.55f)
            else -> (1f - stroke.hardness).coerceIn(0f, 1f)
        }
        val blurPx = softness * (strokeWidthPx * 0.45f)

        canvas.save()
        stroke.clipRect?.let { cr ->
            canvas.clipRect(
                cr.left * canvasWidth,
                cr.top * canvasHeight,
                cr.right * canvasWidth,
                cr.bottom * canvasHeight
            )
        }

        val customTip = if (stroke.shape == BrushShape.CUSTOM_ABR && stroke.customBrushId != null) {
            customBrushBitmaps[stroke.customBrushId]
        } else null

        if (customTip != null) {
            drawStampedBitmapStroke(
                canvas = canvas,
                stroke = stroke,
                tip = customTip,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                offsetX = offsetX,
                offsetY = offsetY,
                strokeWidthPx = strokeWidthPx,
                alphaInt = alphaInt,
                colorArgb = effectiveColor,
                isEraseOrHide = isEraseOrHide,
                blurPx = blurPx
            )
        } else if (stroke.shape == BrushShape.CALLIGRAPHIC) {
            drawCalligraphicStroke(
                canvas = canvas,
                stroke = stroke,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                offsetX = offsetX,
                offsetY = offsetY,
                strokeWidthPx = strokeWidthPx,
                alphaInt = alphaInt,
                colorArgb = effectiveColor,
                isEraseOrHide = isEraseOrHide,
                blurPx = blurPx
            )
        } else if (stroke.shape == BrushShape.SPLATTER) {
            drawSplatterStroke(
                canvas = canvas,
                stroke = stroke,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                offsetX = offsetX,
                offsetY = offsetY,
                strokeWidthPx = strokeWidthPx,
                alphaInt = alphaInt,
                colorArgb = effectiveColor,
                isEraseOrHide = isEraseOrHide,
                blurPx = blurPx
            )
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = strokeWidthPx
                if (isEraseOrHide) {
                    color = android.graphics.Color.argb(alphaInt, 0, 0, 0)
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                } else {
                    color = effectiveColor
                    alpha = alphaInt
                }
                if (blurPx >= 0.8f) {
                    maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                }
            }

            if (stroke.points.size == 1) {
                val pt = stroke.points.first()
                paint.style = Paint.Style.FILL
                canvas.drawCircle(
                    (pt.x + offsetX) * canvasWidth,
                    (pt.y + offsetY) * canvasHeight,
                    strokeWidthPx / 2f,
                    paint
                )
            } else {
                val path = Path()
                stroke.points.forEachIndexed { idx, pt ->
                    val px = (pt.x + offsetX) * canvasWidth
                    val py = (pt.y + offsetY) * canvasHeight
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, paint)
            }
        }

        canvas.restore()
    }

    private fun drawStampedBitmapStroke(
        canvas: Canvas,
        stroke: BrushStroke,
        tip: Bitmap,
        canvasWidth: Float,
        canvasHeight: Float,
        offsetX: Float,
        offsetY: Float,
        strokeWidthPx: Float,
        alphaInt: Int,
        colorArgb: Int,
        isEraseOrHide: Boolean,
        blurPx: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (isEraseOrHide) {
                colorFilter = PorterDuffColorFilter(android.graphics.Color.BLACK, PorterDuff.Mode.SRC_IN)
                alpha = alphaInt
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            } else {
                colorFilter = PorterDuffColorFilter(colorArgb, PorterDuff.Mode.SRC_IN)
                alpha = alphaInt
            }
            if (blurPx >= 1.2f) {
                maskFilter = BlurMaskFilter(blurPx * 0.6f, BlurMaskFilter.Blur.NORMAL)
            }
        }

        val tipAspect = tip.width.toFloat() / tip.height.coerceAtLeast(1).toFloat()
        val stampW = strokeWidthPx
        val stampH = (stampW / tipAspect).coerceAtLeast(2f)
        val spacing = max(3f, strokeWidthPx * 0.24f)

        samplePathPoints(stroke, canvasWidth, canvasHeight, offsetX, offsetY, spacing) { x, y, _ ->
            val dst = RectF(
                x - stampW / 2f,
                y - stampH / 2f,
                x + stampW / 2f,
                y + stampH / 2f
            )
            canvas.drawBitmap(tip, null, dst, paint)
        }
    }

    private fun drawCalligraphicStroke(
        canvas: Canvas,
        stroke: BrushStroke,
        canvasWidth: Float,
        canvasHeight: Float,
        offsetX: Float,
        offsetY: Float,
        strokeWidthPx: Float,
        alphaInt: Int,
        colorArgb: Int,
        isEraseOrHide: Boolean,
        blurPx: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            if (isEraseOrHide) {
                color = android.graphics.Color.argb(alphaInt, 0, 0, 0)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            } else {
                color = colorArgb
                alpha = alphaInt
            }
            if (blurPx >= 0.8f) {
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val spacing = max(2f, strokeWidthPx * 0.14f)
        samplePathPoints(stroke, canvasWidth, canvasHeight, offsetX, offsetY, spacing) { x, y, _ ->
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(-35f)
            canvas.drawOval(
                RectF(-strokeWidthPx * 0.55f, -strokeWidthPx * 0.18f, strokeWidthPx * 0.55f, strokeWidthPx * 0.18f),
                paint
            )
            canvas.restore()
        }
    }

    private fun drawSplatterStroke(
        canvas: Canvas,
        stroke: BrushStroke,
        canvasWidth: Float,
        canvasHeight: Float,
        offsetX: Float,
        offsetY: Float,
        strokeWidthPx: Float,
        alphaInt: Int,
        colorArgb: Int,
        isEraseOrHide: Boolean,
        blurPx: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            if (isEraseOrHide) {
                color = android.graphics.Color.argb(alphaInt, 0, 0, 0)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            } else {
                color = colorArgb
                alpha = alphaInt
            }
            if (blurPx >= 0.8f) {
                maskFilter = BlurMaskFilter(blurPx * 0.7f, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val spacing = max(4f, strokeWidthPx * 0.35f)
        val baseSeed = stroke.id.hashCode()
        samplePathPoints(stroke, canvasWidth, canvasHeight, offsetX, offsetY, spacing) { x, y, step ->
            val rng = Random(baseSeed + step * 31)
            repeat(7) {
                val angle = rng.nextFloat() * 6.28318f
                val dist = rng.nextFloat() * strokeWidthPx * 0.75f
                val r = (0.08f + rng.nextFloat() * 0.22f) * strokeWidthPx
                canvas.drawCircle(
                    x + cos(angle) * dist,
                    y + sin(angle) * dist,
                    r.coerceAtLeast(1f),
                    paint
                )
            }
        }
    }

    private inline fun samplePathPoints(
        stroke: BrushStroke,
        canvasWidth: Float,
        canvasHeight: Float,
        offsetX: Float,
        offsetY: Float,
        spacing: Float,
        onSample: (Float, Float, Int) -> Unit
    ) {
        var step = 0
        val first = stroke.points.first()
        var prevX = (first.x + offsetX) * canvasWidth
        var prevY = (first.y + offsetY) * canvasHeight
        onSample(prevX, prevY, step++)

        for (i in 1 until stroke.points.size) {
            val cur = stroke.points[i]
            val curX = (cur.x + offsetX) * canvasWidth
            val curY = (cur.y + offsetY) * canvasHeight
            val dist = hypot(curX - prevX, curY - prevY)
            if (dist >= spacing) {
                val steps = (dist / spacing).toInt().coerceAtLeast(1)
                for (s in 1..steps) {
                    val t = s.toFloat() / steps.toFloat()
                    onSample(
                        prevX + (curX - prevX) * t,
                        prevY + (curY - prevY) * t,
                        step++
                    )
                }
                prevX = curX
                prevY = curY
            }
        }
    }

    fun applyMaskStrokesToNativeCanvas(
        canvas: Canvas,
        layer: EditorLayer,
        canvasWidth: Float,
        canvasHeight: Float,
        customBrushBitmaps: Map<String, Bitmap>
    ) {
        val dstInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        val maskSave = canvas.saveLayer(0f, 0f, canvasWidth, canvasHeight, dstInPaint)
        if (!layer.maskInverted) {
            canvas.drawColor(android.graphics.Color.WHITE)
        } else {
            canvas.drawColor(android.graphics.Color.TRANSPARENT)
        }
        layer.maskStrokes.forEach { mStroke ->
            drawStrokeOnNativeCanvas(
                canvas = canvas,
                stroke = mStroke,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                offsetX = 0f,
                offsetY = 0f,
                customBrushBitmaps = customBrushBitmaps,
                isEraseOrHide = mStroke.isMaskHide,
                overrideColorArgb = android.graphics.Color.WHITE
            )
        }
        canvas.restoreToCount(maskSave)
    }

    fun buildComposeColorMatrix(
        adjustments: AdjustmentValues,
        layerOpacity: Float
    ): androidx.compose.ui.graphics.ColorMatrix {
        val effBrightness = adjustments.brightness * layerOpacity
        val effContrast = adjustments.contrast * layerOpacity
        val effSaturation = adjustments.saturation * layerOpacity

        val satMatrix = androidx.compose.ui.graphics.ColorMatrix().apply {
            setToSaturation((1f + effSaturation / 100f).coerceIn(0f, 2.2f))
        }

        val scale = (1f + effContrast / 100f).coerceIn(0.2f, 2.2f)
        val translate = (-0.5f * scale + 0.5f) * 255f + (effBrightness * 1.6f)
        val bcMatrix = androidx.compose.ui.graphics.ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, translate,
                0f, scale, 0f, 0f, translate,
                0f, 0f, scale, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        bcMatrix.timesAssign(satMatrix)
        return bcMatrix
    }

    private fun buildAndroidColorMatrix(
        adjustments: AdjustmentValues,
        layerOpacity: Float
    ): ColorMatrix {
        val effBrightness = adjustments.brightness * layerOpacity
        val effContrast = adjustments.contrast * layerOpacity
        val effSaturation = adjustments.saturation * layerOpacity

        val sat = ColorMatrix().apply {
            setSaturation((1f + effSaturation / 100f).coerceIn(0f, 2.2f))
        }

        val scale = (1f + effContrast / 100f).coerceIn(0.2f, 2.2f)
        val translate = (-0.5f * scale + 0.5f) * 255f + (effBrightness * 1.6f)
        val bc = ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, translate,
                0f, scale, 0f, 0f, translate,
                0f, 0f, scale, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val combined = ColorMatrix()
        combined.setConcat(bc, sat)
        return combined
    }

    suspend fun loadLayerBitmap(
        context: Context,
        layer: EditorLayer,
        maxDimension: Int = 1800
    ): Bitmap? = withContext(Dispatchers.IO) {
        layer.imageFilePath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                return@withContext decodeSampledBitmapFromFile(path, maxDimension)
            }
        }
        layer.sampleDrawableRes?.let { resId ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, opts)
            opts.inSampleSize = calculateInSampleSize(opts, maxDimension, maxDimension)
            opts.inJustDecodeBounds = false
            return@withContext BitmapFactory.decodeResource(context.resources, resId, opts)
        }
        null
    }

    suspend fun decodeBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1800
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(boundsOpts, maxDimension, maxDimension)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }

    private fun decodeSampledBitmapFromFile(path: String, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        opts.inSampleSize = calculateInSampleSize(opts, maxDim, maxDim)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888
        return BitmapFactory.decodeFile(path, opts)
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val height = options.outHeight
        val width = options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }

    fun cropBitmapNormalized(source: Bitmap, cropRect: NormalizedRect): Bitmap {
        val clean = cropRect.sanitized()
        val x = (clean.left * source.width).roundToInt().coerceIn(0, source.width - 1)
        val y = (clean.top * source.height).roundToInt().coerceIn(0, source.height - 1)
        val w = (clean.width * source.width).roundToInt().coerceIn(1, source.width - x)
        val h = (clean.height * source.height).roundToInt().coerceIn(1, source.height - y)
        return Bitmap.createBitmap(source, x, y, w, h)
    }

    suspend fun renderCompositeBitmap(
        context: Context,
        document: ProjectDocument,
        layerBitmaps: Map<String, Bitmap>,
        customBrushBitmaps: Map<String, Bitmap> = emptyMap(),
        targetMaxDim: Int = 1600
    ): Bitmap = withContext(Dispatchers.Default) {
        val aspect = document.widthPx.toFloat() / document.heightPx.coerceAtLeast(1).toFloat()
        val outW: Int
        val outH: Int
        if (document.widthPx >= document.heightPx) {
            outW = document.widthPx.coerceAtMost(targetMaxDim)
            outH = (outW / aspect).roundToInt().coerceAtLeast(1)
        } else {
            outH = document.heightPx.coerceAtMost(targetMaxDim)
            outW = (outH * aspect).roundToInt().coerceAtLeast(1)
        }

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val refDim = minOf(outW, outH).toFloat()

        when (document.backgroundType) {
            CanvasBackgroundType.TRANSPARENT -> canvas.drawColor(android.graphics.Color.TRANSPARENT)
            CanvasBackgroundType.WHITE -> canvas.drawColor(android.graphics.Color.WHITE)
            CanvasBackgroundType.BLACK -> canvas.drawColor(android.graphics.Color.parseColor("#121212"))
            CanvasBackgroundType.CUSTOM -> canvas.drawColor(document.customBackgroundColorArgb)
        }

        val activeAdjustment = document.layers
            .lastOrNull { it.kind == LayerKind.ADJUSTMENT && it.visible }
        val colorFilter = activeAdjustment?.let {
            ColorMatrixColorFilter(buildAndroidColorMatrix(it.adjustments, it.opacity))
        }

        val interTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.inter)
        }.getOrNull() ?: Typeface.SANS_SERIF

        document.layers.asReversed().forEach { layer ->
            if (!layer.visible || layer.opacity <= 0.01f) return@forEach
            if (layer.kind == LayerKind.ADJUSTMENT) return@forEach

            val useMask = layer.hasMask && layer.maskEnabled
            val layerSaveCount = if (useMask) {
                canvas.saveLayer(0f, 0f, outW.toFloat(), outH.toFloat(), null)
            } else -1

            when (layer.kind) {
                LayerKind.BACKGROUND, LayerKind.IMAGE -> {
                    val bmp = layerBitmaps[layer.id]
                    if (bmp != null) {
                        val srcAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                        val dstAspect = outW.toFloat() / outH.toFloat()
                        val baseScale = if (srcAspect > dstAspect) {
                            outH.toFloat() / bmp.height.toFloat()
                        } else {
                            outW.toFloat() / bmp.width.toFloat()
                        }
                        val drawW = bmp.width * baseScale * layer.scale
                        val drawH = bmp.height * baseScale * layer.scale
                        val left = (outW - drawW) / 2f + layer.offsetX * outW
                        val top = (outH - drawH) / 2f + layer.offsetY * outH

                        if (layer.dropShadow.enabled && layer.dropShadow.opacity > 0.01f) {
                            val shadowPayload = createShadowBitmapForLayer(
                                source = bmp,
                                colorArgb = layer.dropShadow.colorArgb,
                                blurRadiusRef = layer.dropShadow.blurRadius
                            )
                            val (dx, dy) = computeShadowOffset(
                                distance = layer.dropShadow.distance,
                                angleDeg = layer.dropShadow.angleDeg,
                                referenceDimPx = refDim
                            )
                            val sW = drawW / (1f - 2f * shadowPayload.padFractionX).coerceAtLeast(0.1f)
                            val sH = drawH / (1f - 2f * shadowPayload.padFractionY).coerceAtLeast(0.1f)
                            val sLeft = left - sW * shadowPayload.padFractionX + dx
                            val sTop = top - sH * shadowPayload.padFractionY + dy

                            val shadowMatrix = Matrix().apply {
                                postScale(
                                    sW / shadowPayload.bitmap.width.toFloat(),
                                    sH / shadowPayload.bitmap.height.toFloat()
                                )
                                postTranslate(sLeft, sTop)
                            }
                            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                alpha = (layer.dropShadow.opacity * layer.opacity * 255).roundToInt().coerceIn(0, 255)
                            }
                            canvas.drawBitmap(shadowPayload.bitmap, shadowMatrix, shadowPaint)
                            shadowPayload.bitmap.recycle()
                        }

                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            alpha = (layer.opacity * 255).roundToInt().coerceIn(0, 255)
                            this.colorFilter = colorFilter
                        }
                        val matrix = Matrix().apply {
                            postScale(baseScale * layer.scale, baseScale * layer.scale)
                            postTranslate(left, top)
                        }
                        canvas.drawBitmap(bmp, matrix, paint)
                    }
                }

                LayerKind.PAINT -> {
                    if (layer.strokes.isNotEmpty()) {
                        val strokeLayer = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                        val sCanvas = Canvas(strokeLayer)
                        layer.strokes.forEach { stroke ->
                            drawStrokeOnNativeCanvas(
                                canvas = sCanvas,
                                stroke = stroke,
                                canvasWidth = outW.toFloat(),
                                canvasHeight = outH.toFloat(),
                                offsetX = layer.offsetX,
                                offsetY = layer.offsetY,
                                customBrushBitmaps = customBrushBitmaps,
                                isEraseOrHide = stroke.isEraser
                            )
                        }

                        if (layer.dropShadow.enabled && layer.dropShadow.opacity > 0.01f) {
                            val shadowPayload = createShadowBitmapForLayer(
                                source = strokeLayer,
                                colorArgb = layer.dropShadow.colorArgb,
                                blurRadiusRef = layer.dropShadow.blurRadius
                            )
                            val (dx, dy) = computeShadowOffset(
                                distance = layer.dropShadow.distance,
                                angleDeg = layer.dropShadow.angleDeg,
                                referenceDimPx = refDim
                            )
                            val sW = outW / (1f - 2f * shadowPayload.padFractionX).coerceAtLeast(0.1f)
                            val sH = outH / (1f - 2f * shadowPayload.padFractionY).coerceAtLeast(0.1f)
                            val sLeft = -sW * shadowPayload.padFractionX + dx
                            val sTop = -sH * shadowPayload.padFractionY + dy
                            val shadowMatrix = Matrix().apply {
                                postScale(
                                    sW / shadowPayload.bitmap.width.toFloat(),
                                    sH / shadowPayload.bitmap.height.toFloat()
                                )
                                postTranslate(sLeft, sTop)
                            }
                            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                alpha = (layer.dropShadow.opacity * layer.opacity * 255).roundToInt().coerceIn(0, 255)
                            }
                            canvas.drawBitmap(shadowPayload.bitmap, shadowMatrix, shadowPaint)
                            shadowPayload.bitmap.recycle()
                        }

                        val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            alpha = (layer.opacity * 255).roundToInt().coerceIn(0, 255)
                        }
                        canvas.drawBitmap(strokeLayer, 0f, 0f, layerPaint)
                        strokeLayer.recycle()
                    }
                }

                LayerKind.TEXT -> {
                    if (layer.textContent.isNotBlank()) {
                        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = layer.textColorArgb
                            alpha = (layer.opacity * 255).roundToInt().coerceIn(0, 255)
                            textSize = (layer.textSizeSp / 360f) * refDim * layer.scale
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(
                                interTypeface,
                                if (layer.textBold) Typeface.BOLD else Typeface.NORMAL
                            )
                            if (layer.dropShadow.enabled && layer.dropShadow.opacity > 0.01f) {
                                val (dx, dy) = computeShadowOffset(
                                    distance = layer.dropShadow.distance,
                                    angleDeg = layer.dropShadow.angleDeg,
                                    referenceDimPx = refDim
                                )
                                val blur = ((layer.dropShadow.blurRadius / 360f) * refDim).coerceAtLeast(0.5f)
                                val baseColor = layer.dropShadow.colorArgb
                                val sAlpha = (layer.dropShadow.opacity * layer.opacity * 255).roundToInt().coerceIn(0, 255)
                                val shadowColor = android.graphics.Color.argb(
                                    sAlpha,
                                    android.graphics.Color.red(baseColor),
                                    android.graphics.Color.green(baseColor),
                                    android.graphics.Color.blue(baseColor)
                                )
                                setShadowLayer(blur, dx, dy, shadowColor)
                            }
                        }
                        val cx = outW / 2f + layer.offsetX * outW
                        val cy = outH / 2f + layer.offsetY * outH
                        canvas.drawText(layer.textContent, cx, cy, textPaint)
                    }
                }

                LayerKind.ADJUSTMENT -> Unit
            }

            if (useMask && layerSaveCount != -1) {
                applyMaskStrokesToNativeCanvas(
                    canvas = canvas,
                    layer = layer,
                    canvasWidth = outW.toFloat(),
                    canvasHeight = outH.toFloat(),
                    customBrushBitmaps = customBrushBitmaps
                )
                canvas.restoreToCount(layerSaveCount)
            }
        }
        result
    }

    suspend fun exportBitmap(
        context: Context,
        bitmap: Bitmap,
        projectName: String,
        asPng: Boolean
    ): ExportResult = withContext(Dispatchers.IO) {
        val cleanBase = projectName
            .removeSuffix(".psd")
            .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            .ifBlank { "CapaStudio" }
        val ext = if (asPng) "png" else "jpg"
        val mime = if (asPng) "image/png" else "image/jpeg"
        val format = if (asPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val fileName = "${cleanBase}_${System.currentTimeMillis()}.$ext"

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val shareFile = File(exportDir, fileName)
        FileOutputStream(shareFile).use { out ->
            bitmap.compress(format, 95, out)
        }
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile
        )

        val galleryUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Capa Studio"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(format, 95, out)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                uri
            }.getOrNull()
        } else {
            null
        }

        ExportResult(
            galleryUri = galleryUri,
            shareUri = shareUri,
            fileName = fileName
        )
    }
}
