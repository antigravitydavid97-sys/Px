package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color

enum class CanvasPreset(
    val title: String,
    val ratioLabel: String,
    val defaultWidth: Int,
    val defaultHeight: Int
) {
    STORY_REEL("Historia / Reel", "9:16", 1080, 1920),
    POST_SQUARE("Post / Cuadrado", "1:1", 1080, 1080),
    PORTRAIT("Retrato", "4:5", 1080, 1350),
    LANDSCAPE("Paisaje / Widescreen", "16:9", 1920, 1080)
}

enum class CanvasOrientation {
    PORTRAIT,
    LANDSCAPE
}

enum class CanvasBackgroundType(val label: String) {
    TRANSPARENT("Transparente"),
    WHITE("Blanco"),
    BLACK("Negro"),
    CUSTOM("Personalizado")
}

enum class EditorTool(val label: String) {
    MOVE("Mover"),
    CROP("Recortar"),
    BRUSH("Pincel"),
    ADJUST("Ajustes"),
    TEXT("Texto"),
    SELECT("Selección")
}

enum class LayerKind {
    TEXT,
    ADJUSTMENT,
    PAINT,
    IMAGE,
    BACKGROUND
}

enum class BrushShape(val label: String) {
    ROUND("Redondo"),
    AIRBRUSH("Aerógrafo"),
    CALLIGRAPHIC("Caligráfico"),
    SPLATTER("Salpicadura"),
    CUSTOM_ABR("Pincel .ABR")
}

data class CustomBrushPreset(
    val id: String,
    val name: String,
    val filePath: String
)

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class BrushStroke(
    val id: String,
    val points: List<NormalizedPoint>,
    val colorArgb: Int,
    val widthNormalized: Float,
    val opacity: Float,
    val hardness: Float = 0.85f,
    val shape: BrushShape = BrushShape.ROUND,
    val customBrushId: String? = null,
    val isEraser: Boolean = false,
    val isMaskHide: Boolean = false,
    val clipRect: NormalizedRect? = null
)

data class AdjustmentValues(
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0
)

data class DropShadowEffect(
    val enabled: Boolean = false,
    val colorArgb: Int = 0xFF000000.toInt(),
    val opacity: Float = 0.65f,
    val blurRadius: Float = 18f,
    val distance: Float = 16f,
    val angleDeg: Float = 135f
)

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0.05f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.05f)

    fun sanitized(): NormalizedRect {
        val l = left.coerceIn(0f, 0.92f)
        val t = top.coerceIn(0f, 0.92f)
        val r = right.coerceIn(l + 0.08f, 1f)
        val b = bottom.coerceIn(t + 0.08f, 1f)
        return NormalizedRect(l, t, r, b)
    }

    companion object {
        val Full = NormalizedRect(0f, 0f, 1f, 1f)
    }
}

data class EditorLayer(
    val id: String,
    val name: String,
    val kind: LayerKind,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val opacity: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val textContent: String = "",
    val textColorArgb: Int = 0xFFE5E5E7.toInt(),
    val textSizeSp: Float = 28f,
    val textBold: Boolean = true,
    val adjustments: AdjustmentValues = AdjustmentValues(),
    val dropShadow: DropShadowEffect = DropShadowEffect(),
    val strokes: List<BrushStroke> = emptyList(),
    val hasMask: Boolean = false,
    val maskEnabled: Boolean = true,
    val maskInverted: Boolean = false,
    val maskStrokes: List<BrushStroke> = emptyList(),
    val imageFilePath: String? = null,
    @DrawableRes val sampleDrawableRes: Int? = null
)

data class ProjectDocument(
    val id: String,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val dpi: Int,
    val backgroundType: CanvasBackgroundType,
    val customBackgroundColorArgb: Int = Color(0xFF2F80ED).value.toInt(),
    val layers: List<EditorLayer>,
    val selectedLayerId: String,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val selectedLayer: EditorLayer?
        get() = layers.firstOrNull { it.id == selectedLayerId } ?: layers.firstOrNull()

    val displayFileName: String
        get() = if (name.endsWith(".psd", ignoreCase = true)) name else "$name.psd"
}
