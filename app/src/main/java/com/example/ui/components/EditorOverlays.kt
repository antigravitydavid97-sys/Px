package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.engine.ExportResult
import com.example.model.AdjustmentValues
import com.example.model.BrushShape
import com.example.model.CustomBrushPreset
import com.example.model.DropShadowEffect
import com.example.model.EditorLayer
import com.example.model.LayerKind
import com.example.model.NormalizedRect
import com.example.model.ProjectDocument
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioSwatches
import kotlin.math.roundToInt

@Composable
fun CapasFloatingPanel(
    document: ProjectDocument,
    layerBitmaps: Map<String, Bitmap>,
    isEditingMask: Boolean,
    onSelectLayer: (String) -> Unit,
    onSelectMask: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onAddLayer: (LayerKind) -> Unit,
    onAddLayerMask: () -> Unit,
    onInvertMask: (String) -> Unit,
    onToggleMaskEnabled: (String) -> Unit,
    onDeleteMask: (String) -> Unit,
    onRequestImportImageLayer: () -> Unit,
    onDeleteLayer: (String) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onOpenDropShadow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    var showAddMenu by remember { mutableStateOf(false) }
    val selectedLayer = document.selectedLayer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        shadowElevation = 12.dp,
        modifier = modifier
            .widthIn(min = 250.dp, max = 280.dp)
            .testTag("layers_floating_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.layers_title_format, document.layers.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = studio.textPrimary
                )
                Box {
                    IconButton(
                        onClick = { showAddMenu = true },
                        modifier = Modifier.testTag("add_layer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.cd_add_layer),
                            tint = studio.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showAddMenu,
                        onDismissRequest = { showAddMenu = false },
                        containerColor = studio.elevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Agregar máscara de capa", color = studio.accentBlue, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                showAddMenu = false
                                onAddLayerMask()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Importar imagen", color = studio.textPrimary, fontWeight = FontWeight.Medium) },
                            onClick = {
                                showAddMenu = false
                                onRequestImportImageLayer()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Capa de Texto", color = studio.textPrimary) },
                            onClick = {
                                showAddMenu = false
                                onAddLayer(LayerKind.TEXT)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Capa de Dibujo", color = studio.textPrimary) },
                            onClick = {
                                showAddMenu = false
                                onAddLayer(LayerKind.PAINT)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Capa de Ajuste", color = studio.textPrimary) },
                            onClick = {
                                showAddMenu = false
                                onAddLayer(LayerKind.ADJUSTMENT)
                            }
                        )
                    }
                }
            }

            // Layer Rows
            Column(
                modifier = Modifier
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                document.layers.forEach { layer ->
                    val isSelected = layer.id == document.selectedLayerId
                    val thumbBitmap = when (layer.kind) {
                        LayerKind.IMAGE, LayerKind.BACKGROUND -> layerBitmaps[layer.id]
                        else -> document.layers
                            .firstOrNull { it.kind == LayerKind.BACKGROUND || it.kind == LayerKind.IMAGE }
                            ?.let { layerBitmaps[it.id] }
                    }

                    Surface(
                        onClick = { onSelectLayer(layer.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) studio.importCardTint else studio.elevated,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) studio.accentBlue else studio.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("layer_row_${layer.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(studio.accentBlue)
                                )
                            }

                            // Mini thumbnail
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(studio.surface)
                                    .border(0.75.dp, studio.border, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumbBitmap != null) {
                                    Image(
                                        bitmap = remember(thumbBitmap) { thumbBitmap.asImageBitmap() },
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = when (layer.kind) {
                                            LayerKind.TEXT -> "T"
                                            LayerKind.ADJUSTMENT -> "◐"
                                            LayerKind.PAINT -> "✎"
                                            LayerKind.IMAGE -> "▣"
                                            LayerKind.BACKGROUND -> "▭"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = studio.textPrimary
                                    )
                                }
                            }

                            // Linked Mask Thumbnail when layer has a mask
                            if (layer.hasMask) {
                                val maskActive = isSelected && isEditingMask
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (layer.maskInverted) Color(0xFF1A1A1D) else Color(0xFFE5E5E7))
                                        .border(
                                            width = if (maskActive) 2.dp else 1.dp,
                                            color = if (maskActive) studio.accentBlue else studio.border,
                                            shape = RoundedCornerShape(5.dp)
                                        )
                                        .clickable { onSelectMask(layer.id) }
                                        .testTag("layer_mask_thumb_${layer.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (layer.maskInverted) Color(0xFFE5E5E7) else Color(0xFF1A1A1D))
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (layer.kind == LayerKind.TEXT) {
                                    Text(
                                        text = "T",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = studio.textSecondary
                                    )
                                }
                                Text(
                                    text = layer.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = studio.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (layer.dropShadow.enabled) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(studio.accentBlue.copy(alpha = 0.22f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "FX",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = studio.accentBlue
                                        )
                                    }
                                }
                            }

                            if (!layer.locked && document.layers.size > 1 && isSelected) {
                                IconButton(
                                    onClick = { onDeleteLayer(layer.id) },
                                    modifier = Modifier.testTag("delete_layer_${layer.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Eliminar capa",
                                        tint = studio.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onToggleVisibility(layer.id) },
                                modifier = Modifier.testTag("toggle_visibility_${layer.id}")
                            ) {
                                Icon(
                                    imageVector = if (layer.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                    contentDescription = stringResource(R.string.cd_toggle_visibility),
                                    tint = if (layer.visible) studio.textPrimary else studio.textMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            if (layer.kind == LayerKind.BACKGROUND) {
                                IconButton(
                                    onClick = { onToggleLock(layer.id) },
                                    modifier = Modifier.testTag("toggle_lock_${layer.id}")
                                ) {
                                    Icon(
                                        imageVector = if (layer.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                        contentDescription = stringResource(R.string.cd_toggle_lock),
                                        tint = if (layer.locked) studio.textSecondary else studio.accentBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Opacity Slider
            val opacityPct = ((selectedLayer?.opacity ?: 1f) * 100f).roundToInt()
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.label_opacity_format, opacityPct),
                    style = MaterialTheme.typography.bodySmall,
                    color = studio.textSecondary
                )
                Slider(
                    value = selectedLayer?.opacity ?: 1f,
                    onValueChange = onOpacityChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = studio.textPrimary,
                        activeTrackColor = studio.textPrimary,
                        inactiveTrackColor = studio.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .testTag("layer_opacity_slider")
                )
            }

            // Mask quick controls if selected layer has a mask, or button to add mask
            if (selectedLayer != null && selectedLayer.kind != LayerKind.ADJUSTMENT) {
                if (selectedLayer.hasMask) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { onSelectMask(selectedLayer.id) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isEditingMask) studio.accentBlue else studio.elevated,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_mask_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isEditingMask) "Pintando máscara" else "Editar máscara",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            onClick = { onInvertMask(selectedLayer.id) },
                            shape = RoundedCornerShape(8.dp),
                            color = studio.elevated,
                            border = BorderStroke(1.dp, studio.border),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("invert_mask_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Invertir", style = MaterialTheme.typography.labelSmall, color = studio.textPrimary)
                            }
                        }
                        IconButton(
                            onClick = { onDeleteMask(selectedLayer.id) },
                            modifier = Modifier.testTag("delete_mask_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Quitar máscara",
                                tint = studio.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onAddLayerMask,
                        shape = RoundedCornerShape(10.dp),
                        color = studio.elevated,
                        border = BorderStroke(1.dp, studio.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_layer_mask_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Agregar máscara de capa",
                                style = MaterialTheme.typography.labelMedium,
                                color = studio.textPrimary
                            )
                            Icon(
                                imageVector = Icons.Outlined.Contrast,
                                contentDescription = null,
                                tint = studio.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // FX: Sombra paralela quick button
            Surface(
                onClick = onOpenDropShadow,
                shape = RoundedCornerShape(10.dp),
                color = if (selectedLayer?.dropShadow?.enabled == true) studio.importCardTint else studio.elevated,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selectedLayer?.dropShadow?.enabled == true) studio.accentBlue else studio.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("layers_fx_shadow_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FX • Sombra paralela",
                        style = MaterialTheme.typography.labelMedium,
                        color = studio.textPrimary
                    )
                    Text(
                        text = if (selectedLayer?.dropShadow?.enabled == true) "Activa" else "Añadir",
                        style = MaterialTheme.typography.labelSmall,
                        color = studio.accentBlue
                    )
                }
            }
        }
    }
}

@Composable
fun AjustesFloatingPanel(
    adjustments: AdjustmentValues,
    onPreviewChange: (String, AdjustmentValues, Int) -> Unit,
    onReset: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("adjustments_floating_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Subtle drag pill indicator at top center
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(28.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(studio.border)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Reset circular button
                Surface(
                    onClick = onReset,
                    shape = CircleShape,
                    color = studio.elevated,
                    border = BorderStroke(1.dp, studio.border),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("reset_adjustments_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.cd_reset_adjustments),
                            tint = studio.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // 3 Stacked Sliders
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AdjustmentSliderRow(
                        icon = Icons.Outlined.WbSunny,
                        label = stringResource(R.string.label_brightness),
                        value = adjustments.brightness,
                        gradientColors = null,
                        testTag = "slider_brightness",
                        onValueChange = { v ->
                            onPreviewChange(
                                "Brillo",
                                adjustments.copy(brightness = v),
                                v
                            )
                        }
                    )
                    AdjustmentSliderRow(
                        icon = Icons.Outlined.Contrast,
                        label = stringResource(R.string.label_contrast),
                        value = adjustments.contrast,
                        gradientColors = null,
                        testTag = "slider_contrast",
                        onValueChange = { v ->
                            onPreviewChange(
                                "Contraste",
                                adjustments.copy(contrast = v),
                                v
                            )
                        }
                    )
                    AdjustmentSliderRow(
                        icon = Icons.Outlined.InvertColors,
                        label = stringResource(R.string.label_saturation),
                        value = adjustments.saturation,
                        gradientColors = listOf(studio.coolTrack, studio.accentBlue, studio.warmTrack),
                        testTag = "slider_saturation",
                        onValueChange = { v ->
                            onPreviewChange(
                                "Saturación",
                                adjustments.copy(saturation = v),
                                v
                            )
                        }
                    )
                }

                // Confirm blue circular button
                Surface(
                    onClick = onConfirm,
                    shape = CircleShape,
                    color = studio.accentBlue,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("confirm_adjustments_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.cd_confirm_adjustments),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdjustmentSliderRow(
    icon: ImageVector,
    label: String,
    value: Int,
    gradientColors: List<Color>?,
    testTag: String,
    onValueChange: (Int) -> Unit
) {
    val studio = LocalStudioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = studio.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = studio.textPrimary
                )
                Text(
                    text = if (value > 0) "+$value" else value.toString(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = studio.textPrimary
                )
            }
            Box(contentAlignment = Alignment.Center) {
                if (gradientColors != null) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    ) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(gradientColors),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                            size = Size(size.width, size.height)
                        )
                    }
                }
                Slider(
                    value = value.toFloat(),
                    onValueChange = { onValueChange(it.roundToInt()) },
                    valueRange = -100f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = studio.accentBlue,
                        activeTrackColor = if (gradientColors != null) Color.Transparent else studio.accentBlue,
                        inactiveTrackColor = if (gradientColors != null) Color.Transparent else studio.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .testTag(testTag)
                )
            }
        }
    }
}

@Composable
fun PincelContextualPanel(
    brushColor: Color,
    brushSizeNormalized: Float,
    brushHardness: Float,
    brushOpacity: Float,
    brushShape: BrushShape,
    customBrushes: List<CustomBrushPreset>,
    customBrushBitmaps: Map<String, Bitmap>,
    selectedCustomBrushId: String?,
    isEraser: Boolean,
    isEditingMask: Boolean,
    maskPaintHide: Boolean,
    onSelectColor: (Color) -> Unit,
    onSizeChange: (Float) -> Unit,
    onHardnessChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onSelectShape: (BrushShape) -> Unit,
    onSelectCustomBrush: (String) -> Unit,
    onRequestImportAbr: () -> Unit,
    onToggleEraser: () -> Unit,
    onSetMaskPaintHide: (Boolean) -> Unit,
    onExitMaskEditing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("brush_floating_panel")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isEditingMask) {
                // Layer Mask Mode Bar: Ocultar (Negro) vs Revelar (Blanco) + Salir
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { onSetMaskPaintHide(true) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (maskPaintHide) studio.accentBlue else studio.elevated,
                        border = BorderStroke(1.dp, if (maskPaintHide) studio.accentBlue else studio.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mask_mode_hide")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Ocultar (Eliminar)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        onClick = { onSetMaskPaintHide(false) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (!maskPaintHide) studio.accentBlue else studio.elevated,
                        border = BorderStroke(1.dp, if (!maskPaintHide) studio.accentBlue else studio.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mask_mode_reveal")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Revelar (Pintar)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onExitMaskEditing,
                        border = BorderStroke(1.dp, studio.border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mask_mode_exit")
                    ) {
                        Text("Listo", style = MaterialTheme.typography.labelSmall, color = studio.textPrimary)
                    }
                }
            } else {
                // Normal Paint Mode: Borrador + Color Swatches
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onToggleEraser,
                        shape = RoundedCornerShape(10.dp),
                        color = if (isEraser) studio.accentBlue else studio.elevated,
                        border = BorderStroke(1.dp, if (isEraser) studio.accentBlue else studio.border),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("brush_eraser_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isEraser) "Borrador ON" else "Borrador",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    StudioSwatches.forEach { swatch ->
                        val selected = !isEraser && swatch == brushColor
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { onSelectColor(swatch) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) studio.accentBlue else studio.border,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }

            // Brush Forma + Cargar pincel Photoshop (.ABR)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    BrushShape.ROUND,
                    BrushShape.AIRBRUSH,
                    BrushShape.CALLIGRAPHIC,
                    BrushShape.SPLATTER
                ).forEach { shapeOption ->
                    val isSelected = brushShape == shapeOption
                    Surface(
                        onClick = { onSelectShape(shapeOption) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSelected) studio.importCardTint else studio.elevated,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) studio.accentBlue else studio.border
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("brush_shape_${shapeOption.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = shapeOption.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) studio.textPrimary else studio.textSecondary
                            )
                        }
                    }
                }

                customBrushes.forEach { preset ->
                    val isSelected = brushShape == BrushShape.CUSTOM_ABR && selectedCustomBrushId == preset.id
                    val tipBmp = customBrushBitmaps[preset.id]
                    Surface(
                        onClick = { onSelectCustomBrush(preset.id) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSelected) studio.importCardTint else studio.elevated,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) studio.accentBlue else studio.border
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("custom_abr_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (tipBmp != null) {
                                Image(
                                    bitmap = remember(tipBmp) { tipBmp.asImageBitmap() },
                                    contentDescription = preset.name,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF121212))
                                )
                            }
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = studio.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = onRequestImportAbr,
                    shape = RoundedCornerShape(9.dp),
                    color = studio.importCardTint,
                    border = BorderStroke(1.dp, studio.accentBlue.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("import_abr_brush_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileOpen,
                            contentDescription = "Cargar pincel Photoshop .abr",
                            tint = studio.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Cargar .ABR",
                            style = MaterialTheme.typography.labelSmall,
                            color = studio.accentBlue
                        )
                    }
                }
            }

            // 3 Sliders: Tamaño, Dureza, Coloración (%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Tamaño: ${(brushSizeNormalized * 500).roundToInt()} px",
                        style = MaterialTheme.typography.labelSmall,
                        color = studio.textSecondary
                    )
                    Slider(
                        value = brushSizeNormalized,
                        onValueChange = onSizeChange,
                        valueRange = 0.008f..0.16f,
                        colors = SliderDefaults.colors(
                            thumbColor = studio.accentBlue,
                            activeTrackColor = studio.accentBlue,
                            inactiveTrackColor = studio.border
                        ),
                        modifier = Modifier
                            .height(24.dp)
                            .testTag("brush_size_slider")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Dureza: ${(brushHardness * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = studio.textSecondary
                    )
                    Slider(
                        value = brushHardness,
                        onValueChange = onHardnessChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = studio.accentBlue,
                            activeTrackColor = studio.accentBlue,
                            inactiveTrackColor = studio.border
                        ),
                        modifier = Modifier
                            .height(24.dp)
                            .testTag("brush_hardness_slider")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Coloración: ${(brushOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = studio.textSecondary
                    )
                    Slider(
                        value = brushOpacity,
                        onValueChange = onOpacityChange,
                        valueRange = 0.02f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = studio.accentBlue,
                            activeTrackColor = studio.accentBlue,
                            inactiveTrackColor = studio.border
                        ),
                        modifier = Modifier
                            .height(24.dp)
                            .testTag("brush_coloration_slider")
                    )
                }
            }
        }
    }
}

@Composable
fun RecortarContextualPanel(
    onPresetAspect: (Float, Float) -> Unit,
    onResetCrop: () -> Unit,
    onApplyCrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("crop_floating_panel")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CropChip("Libre") { onResetCrop() }
                CropChip("9:16") { onPresetAspect(9f, 16f) }
                CropChip("1:1") { onPresetAspect(1f, 1f) }
                CropChip("4:5") { onPresetAspect(4f, 5f) }
                CropChip("16:9") { onPresetAspect(16f, 9f) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onResetCrop,
                    border = BorderStroke(1.dp, studio.border),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("crop_reset_button")
                ) {
                    Text("Restablecer", color = studio.textPrimary)
                }
                Button(
                    onClick = onApplyCrop,
                    colors = ButtonDefaults.buttonColors(containerColor = studio.accentBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("crop_apply_button")
                ) {
                    Text("Aplicar recorte", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CropChip(label: String, onClick: () -> Unit) {
    val studio = LocalStudioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = studio.elevated,
        border = BorderStroke(1.dp, studio.border),
        modifier = Modifier.height(48.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = studio.textPrimary)
        }
    }
}

@Composable
fun TextoContextualPanel(
    selectedLayer: EditorLayer?,
    onApplyText: (String, Color, Float, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    var textValue by remember(selectedLayer?.id) {
        mutableStateOf(selectedLayer?.takeIf { it.kind == LayerKind.TEXT }?.textContent?.ifBlank { "Horizonte Dorado" } ?: "Horizonte Dorado")
    }
    var textColor by remember(selectedLayer?.id) {
        mutableStateOf(selectedLayer?.takeIf { it.kind == LayerKind.TEXT }?.let { Color(it.textColorArgb) } ?: Color(0xFFE5E5E7))
    }
    var textSize by remember(selectedLayer?.id) {
        mutableFloatStateOf(selectedLayer?.takeIf { it.kind == LayerKind.TEXT }?.textSizeSp ?: 28f)
    }
    var isBold by remember(selectedLayer?.id) {
        mutableStateOf(selectedLayer?.takeIf { it.kind == LayerKind.TEXT }?.textBold ?: true)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("text_floating_panel")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = studio.elevated,
                    border = BorderStroke(1.dp, studio.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = textValue,
                            onValueChange = { textValue = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = studio.textPrimary),
                            cursorBrush = SolidColor(studio.accentBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("text_layer_input")
                        )
                    }
                }
                Surface(
                    onClick = { isBold = !isBold },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isBold) studio.accentBlue else studio.elevated,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.FormatBold,
                            contentDescription = "Negrita",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Button(
                    onClick = { onApplyText(textValue, textColor, textSize, isBold) },
                    colors = ButtonDefaults.buttonColors(containerColor = studio.accentBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("apply_text_button")
                ) {
                    Text("Aplicar", color = Color.White)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioSwatches.take(6).forEach { swatch ->
                        val selected = swatch == textColor
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { textColor = swatch },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) studio.accentBlue else studio.border,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
                Text(
                    text = "${textSize.roundToInt()} pt",
                    style = MaterialTheme.typography.bodySmall,
                    color = studio.textSecondary
                )
                Slider(
                    value = textSize,
                    onValueChange = { textSize = it },
                    valueRange = 14f..54f,
                    colors = SliderDefaults.colors(
                        thumbColor = studio.accentBlue,
                        activeTrackColor = studio.accentBlue,
                        inactiveTrackColor = studio.border
                    ),
                    modifier = Modifier
                        .width(105.dp)
                        .height(26.dp)
                )
            }
        }
    }
}

@Composable
fun MoverContextualPanel(
    selectedLayer: EditorLayer?,
    onScaleChange: (Float) -> Unit,
    onResetTransform: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    val scale = selectedLayer?.scale ?: 1f
    val locked = selectedLayer?.locked == true

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("move_floating_panel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (locked) {
                        "Capa bloqueada (${selectedLayer?.name ?: ""})"
                    } else {
                        "Arrastra sobre el lienzo • Escala: ${(scale * 100).roundToInt()}%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = studio.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Slider(
                    value = scale,
                    onValueChange = onScaleChange,
                    enabled = !locked,
                    valueRange = 0.4f..2.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = studio.accentBlue,
                        activeTrackColor = studio.accentBlue,
                        inactiveTrackColor = studio.border
                    ),
                    modifier = Modifier.height(26.dp)
                )
            }
            OutlinedButton(
                onClick = onResetTransform,
                enabled = !locked,
                border = BorderStroke(1.dp, studio.border),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Centrar", color = studio.textPrimary)
            }
        }
    }
}

@Composable
fun SeleccionContextualPanel(
    selectionRect: NormalizedRect?,
    onClearSelection: () -> Unit,
    onCropToSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("selection_floating_panel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (selectionRect == null) {
                    "Arrastra en el lienzo para delimitar área"
                } else {
                    "Área: ${(selectionRect.width * 100).roundToInt()}% × ${(selectionRect.height * 100).roundToInt()}%"
                },
                style = MaterialTheme.typography.bodySmall,
                color = studio.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (selectionRect != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onClearSelection,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Limpiar", color = studio.textSecondary)
                    }
                    Button(
                        onClick = onCropToSelection,
                        colors = ButtonDefaults.buttonColors(containerColor = studio.accentBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Recortar área", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun ExportModalDialog(
    document: ProjectDocument,
    isExporting: Boolean,
    exportResult: ExportResult?,
    onDismiss: () -> Unit,
    onExport: (asPng: Boolean) -> Unit,
    onShare: (ExportResult) -> Unit
) {
    val studio = LocalStudioColors.current
    var asPng by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = studio.surface,
            border = BorderStroke(1.dp, studio.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Exportar proyecto",
                    style = MaterialTheme.typography.titleMedium,
                    color = studio.textPrimary
                )
                Text(
                    text = "${document.displayFileName} • ${document.widthPx} × ${document.heightPx} px • ${document.dpi} ppi",
                    style = MaterialTheme.typography.bodySmall,
                    color = studio.textSecondary
                )

                if (exportResult == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = { asPng = true },
                            shape = RoundedCornerShape(12.dp),
                            color = if (asPng) studio.importCardTint else studio.elevated,
                            border = BorderStroke(
                                width = if (asPng) 1.5.dp else 1.dp,
                                color = if (asPng) studio.accentBlue else studio.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("PNG", style = MaterialTheme.typography.labelLarge, color = studio.textPrimary)
                                Text("Alta calidad", style = MaterialTheme.typography.labelSmall, color = studio.textSecondary)
                            }
                        }
                        Surface(
                            onClick = { asPng = false },
                            shape = RoundedCornerShape(12.dp),
                            color = if (!asPng) studio.importCardTint else studio.elevated,
                            border = BorderStroke(
                                width = if (!asPng) 1.5.dp else 1.dp,
                                color = if (!asPng) studio.accentBlue else studio.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("JPEG", style = MaterialTheme.typography.labelLarge, color = studio.textPrimary)
                                Text("Ligero (95%)", style = MaterialTheme.typography.labelSmall, color = studio.textSecondary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancelar", color = studio.textSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onExport(asPng) },
                            enabled = !isExporting,
                            colors = ButtonDefaults.buttonColors(containerColor = studio.accentBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("confirm_export_button")
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Guardar imagen", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = studio.elevated,
                        border = BorderStroke(1.dp, studio.success.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Exportación completada ✓",
                                style = MaterialTheme.typography.labelLarge,
                                color = studio.success
                            )
                            Text(
                                text = if (exportResult.galleryUri != null) {
                                    "Guardado en Imágenes/Capa Studio (${exportResult.fileName})"
                                } else {
                                    "Archivo generado: ${exportResult.fileName}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = studio.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            border = BorderStroke(1.dp, studio.border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cerrar", color = studio.textPrimary)
                        }
                        Button(
                            onClick = { onShare(exportResult) },
                            colors = ButtonDefaults.buttonColors(containerColor = studio.accentBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Compartir", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SombraParalelaFloatingPanel(
    shadow: DropShadowEffect,
    selectedLayer: EditorLayer?,
    onPreviewChange: (String?, DropShadowEffect, String?) -> Unit,
    onGiveMargin: () -> Unit,
    onReset: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    val shadowSwatches = listOf(
        Color(0xFF000000),
        Color(0xFF0F294D),
        Color(0xFF2F80ED),
        Color(0xFFE5E5E7),
        Color(0xFF8C4A19),
        Color(0xFF5B34A2)
    )
    val needsMarginHint = selectedLayer != null &&
        (selectedLayer.kind == LayerKind.IMAGE || selectedLayer.kind == LayerKind.BACKGROUND) &&
        selectedLayer.scale >= 0.96f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = studio.glassSurface,
        border = BorderStroke(1.dp, studio.border),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("drop_shadow_floating_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onReset,
                    shape = CircleShape,
                    color = studio.elevated,
                    border = BorderStroke(1.dp, studio.border),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("reset_shadow_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Restablecer sombra",
                            tint = studio.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sombra paralela",
                            style = MaterialTheme.typography.titleSmall,
                            color = studio.textPrimary
                        )
                        Surface(
                            onClick = {
                                onPreviewChange(null, shadow.copy(enabled = !shadow.enabled), null)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (shadow.enabled) studio.accentBlue else studio.elevated,
                            modifier = Modifier
                                .height(26.dp)
                                .testTag("toggle_shadow_enabled")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (shadow.enabled) "ON" else "OFF",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Text(
                        text = "Capa: ${selectedLayer?.name ?: "Ninguna"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = studio.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (needsMarginHint) {
                    Surface(
                        onClick = onGiveMargin,
                        shape = RoundedCornerShape(10.dp),
                        color = studio.importCardTint,
                        border = BorderStroke(1.dp, studio.accentBlue.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("shadow_margin_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Margen 82%",
                                style = MaterialTheme.typography.labelSmall,
                                color = studio.accentBlue
                            )
                        }
                    }
                }

                Surface(
                    onClick = onConfirm,
                    shape = CircleShape,
                    color = studio.accentBlue,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("confirm_shadow_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Confirmar sombra paralela",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Color swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Color:",
                    style = MaterialTheme.typography.bodySmall,
                    color = studio.textSecondary,
                    modifier = Modifier.padding(end = 4.dp)
                )
                shadowSwatches.forEach { swatch ->
                    val isSelected = swatch.toArgb() == shadow.colorArgb
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable {
                                onPreviewChange(
                                    "Color",
                                    shadow.copy(enabled = true, colorArgb = swatch.toArgb()),
                                    "Aplicado"
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) studio.accentBlue else studio.border,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }

            // 2x2 compact sliders for Distancia, Ángulo, Desenfoque, Opacidad
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShadowSliderItem(
                    label = "Distancia",
                    valueText = "${shadow.distance.roundToInt()} px",
                    value = shadow.distance,
                    valueRange = 0f..60f,
                    onValueChange = { v ->
                        onPreviewChange(
                            "Distancia",
                            shadow.copy(enabled = true, distance = v),
                            "${v.roundToInt()} px"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                ShadowSliderItem(
                    label = "Desenfoque",
                    valueText = "${shadow.blurRadius.roundToInt()} px",
                    value = shadow.blurRadius,
                    valueRange = 0f..48f,
                    onValueChange = { v ->
                        onPreviewChange(
                            "Desenfoque",
                            shadow.copy(enabled = true, blurRadius = v),
                            "${v.roundToInt()} px"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShadowSliderItem(
                    label = "Ángulo",
                    valueText = "${shadow.angleDeg.roundToInt()}°",
                    value = shadow.angleDeg,
                    valueRange = 0f..360f,
                    onValueChange = { v ->
                        onPreviewChange(
                            "Ángulo",
                            shadow.copy(enabled = true, angleDeg = v),
                            "${v.roundToInt()}°"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                ShadowSliderItem(
                    label = "Opacidad",
                    valueText = "${(shadow.opacity * 100).roundToInt()}%",
                    value = shadow.opacity,
                    valueRange = 0f..1f,
                    onValueChange = { v ->
                        onPreviewChange(
                            "Opacidad",
                            shadow.copy(enabled = true, opacity = v),
                            "${(v * 100).roundToInt()}%"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ShadowSliderItem(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = studio.textSecondary)
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = studio.textPrimary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = studio.accentBlue,
                activeTrackColor = studio.accentBlue,
                inactiveTrackColor = studio.border
            ),
            modifier = Modifier.height(24.dp)
        )
    }
}

