package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioSwatches
import kotlin.math.roundToInt

@Composable
fun CheckerboardBox(
    modifier: Modifier = Modifier,
    cellSize: Dp = 6.dp
) {
    Canvas(modifier = modifier) {
        val step = cellSize.toPx().coerceAtLeast(2f)
        val cols = (size.width / step).toInt() + 1
        val rows = (size.height / step).toInt() + 1
        val light = Color(0xFFDADADE)
        val dark = Color(0xFF9C9CA3)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val color = if ((r + c) % 2 == 0) light else dark
                drawRect(
                    color = color,
                    topLeft = Offset(c * step, r * step),
                    size = Size(step, step)
                )
            }
        }
    }
}

@Composable
fun RainbowRingSwatch(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sweep = Brush.sweepGradient(
            colors = listOf(
                Color(0xFFFF3B30),
                Color(0xFFFF9500),
                Color(0xFFFFCC00),
                Color(0xFF34C759),
                Color(0xFF00C7BE),
                Color(0xFF2F80ED),
                Color(0xFFAF52DE),
                Color(0xFFFF3B30)
            )
        )
        drawCircle(
            brush = sweep,
            radius = size.minDimension / 2f - 2.dp.toPx(),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit
) {
    val studio = LocalStudioColors.current
    var red by remember { mutableFloatStateOf(initialColor.red) }
    var green by remember { mutableFloatStateOf(initialColor.green) }
    var blue by remember { mutableFloatStateOf(initialColor.blue) }
    val previewColor = Color(red = red, green = green, blue = blue, alpha = 1f)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = studio.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, studio.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Color personalizado",
                    style = MaterialTheme.typography.titleMedium,
                    color = studio.textPrimary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(previewColor)
                            .border(1.dp, studio.border, RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = String.format(
                            "#%02X%02X%02X",
                            (red * 255).roundToInt(),
                            (green * 255).roundToInt(),
                            (blue * 255).roundToInt()
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = studio.textSecondary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioSwatches.forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    red = swatch.red
                                    green = swatch.green
                                    blue = swatch.blue
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(1.5.dp, studio.border, CircleShape)
                            )
                        }
                    }
                }

                ColorChannelSlider("Rojo", red, Color(0xFFFF453A)) { red = it }
                ColorChannelSlider("Verde", green, Color(0xFF30D158)) { green = it }
                ColorChannelSlider("Azul", blue, studio.accentBlue) { blue = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("color_picker_cancel")
                    ) {
                        Text("Cancelar", color = studio.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(previewColor) },
                        colors = ButtonDefaults.buttonColors(containerColor = studio.accentBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("color_picker_confirm")
                    ) {
                        Text("Aplicar", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChannelSlider(
    label: String,
    value: Float,
    tint: Color,
    onValueChange: (Float) -> Unit
) {
    val studio = LocalStudioColors.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = studio.textSecondary)
            Text(
                "${(value * 255).roundToInt()}",
                style = MaterialTheme.typography.bodySmall,
                color = studio.textPrimary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = studio.border
            )
        )
    }
}

@Composable
fun StudioHelpDialog(onDismiss: () -> Unit) {
    val studio = LocalStudioColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = studio.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, studio.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Guía rápida de Capa Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = studio.textPrimary
                )
                HelpRow(Icons.Outlined.Layers, "Capas", "Organiza texto, pincel, ajustes y fondo con opacidad independiente.")
                HelpRow(Icons.Outlined.Tune, "Ajustes", "Modifica brillo, contraste y saturación en vivo antes de confirmar.")
                HelpRow(Icons.Outlined.Brush, "Pincel", "Dibuja trazos libres o borra dentro de la selección activa.")
                HelpRow(Icons.Outlined.Crop, "Recortar", "Ajusta el encuadre por tercios o proporciones populares.")
                HelpRow(Icons.Outlined.OpenWith, "Mover", "Arrastra o escala cualquier capa desbloqueada sobre el lienzo.")
                HelpRow(Icons.Outlined.TextFields, "Texto", "Añade títulos personalizados con color y tamaño ajustables.")
                HelpRow(Icons.Outlined.AutoAwesome, "Selección", "Delimita un área rectangular para enfocar tus trazos o recortar.")

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("help_close_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = studio.accentBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Entendido", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun HelpRow(icon: ImageVector, title: String, desc: String) {
    val studio = LocalStudioColors.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = studio.accentBlue,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge, color = studio.textPrimary)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = studio.textSecondary)
        }
    }
}
