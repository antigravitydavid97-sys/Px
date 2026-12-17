package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AdjustmentValues
import com.example.model.BrushShape
import com.example.model.DropShadowEffect
import com.example.model.EditorTool
import com.example.model.LayerKind
import com.example.model.NormalizedPoint
import com.example.model.NormalizedRect
import com.example.ui.EditorUiState
import com.example.ui.components.AjustesFloatingPanel
import com.example.ui.components.CapasFloatingPanel
import com.example.ui.components.EditorCanvasViewport
import com.example.ui.components.ExportModalDialog
import com.example.ui.components.MoverContextualPanel
import com.example.ui.components.PincelContextualPanel
import com.example.ui.components.RecortarContextualPanel
import com.example.ui.components.SeleccionContextualPanel
import com.example.ui.components.SombraParalelaFloatingPanel
import com.example.ui.components.TextoContextualPanel
import com.example.ui.theme.LocalStudioColors
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    uiState: EditorUiState,
    onBackToNewProject: () -> Unit,
    onSelectTool: (EditorTool) -> Unit,
    onToggleLayersPanel: () -> Unit,
    onCloseLayersPanel: () -> Unit,
    onToggleShadowPanel: () -> Unit,
    onImportImageLayer: (Uri) -> Unit,
    onImportAbrBrushes: (Uri) -> Unit,
    onZoomPanChange: (Float, Offset) -> Unit,
    onResetViewport: () -> Unit,
    onSelectLayer: (String) -> Unit,
    onSelectMask: (String) -> Unit,
    onAddLayerMask: () -> Unit,
    onInvertMask: (String) -> Unit,
    onToggleMaskEnabled: (String) -> Unit,
    onDeleteMask: (String) -> Unit,
    onSetMaskPaintHide: (Boolean) -> Unit,
    onExitMaskEditing: () -> Unit,
    onToggleLayerVisibility: (String) -> Unit,
    onToggleLayerLock: (String) -> Unit,
    onAddLayer: (LayerKind) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onPreviewDropShadow: (String?, DropShadowEffect, String?) -> Unit,
    onGiveMarginForShadow: () -> Unit,
    onResetDropShadow: () -> Unit,
    onConfirmDropShadow: () -> Unit,
    onPreviewAdjustments: (String, AdjustmentValues, Int) -> Unit,
    onResetAdjustments: () -> Unit,
    onConfirmAdjustments: () -> Unit,
    onMoveLayer: (Float, Float) -> Unit,
    onScaleLayer: (Float) -> Unit,
    onResetTransform: () -> Unit,
    onCommitMove: () -> Unit,
    onSetBrushColor: (Color) -> Unit,
    onSetBrushSize: (Float) -> Unit,
    onSetBrushHardness: (Float) -> Unit,
    onSetBrushOpacity: (Float) -> Unit,
    onSetBrushShape: (BrushShape) -> Unit,
    onSelectCustomBrush: (String) -> Unit,
    onToggleEraser: () -> Unit,
    onStartBrush: (NormalizedPoint) -> Unit,
    onAppendBrush: (NormalizedPoint) -> Unit,
    onFinishBrush: () -> Unit,
    onApplyText: (String, Color, Float, Boolean) -> Unit,
    onUpdateCropRect: (NormalizedRect) -> Unit,
    onApplyCropPreset: (Float, Float) -> Unit,
    onApplyCrop: () -> Unit,
    onUpdateSelectionRect: (NormalizedRect?) -> Unit,
    onCropToSelection: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExport: (Boolean) -> Unit,
    onDismissExport: () -> Unit,
    onClearSnackbar: () -> Unit
) {
    BackHandler { onBackToNewProject() }

    val studio = LocalStudioColors.current
    val context = LocalContext.current
    val document = uiState.document ?: return
    var showExportDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val imageLayerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportImageLayer(uri)
        }
    }

    val abrFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportAbrBrushes(uri)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    if (showExportDialog) {
        ExportModalDialog(
            document = document,
            isExporting = uiState.isExporting,
            exportResult = uiState.exportResult,
            onDismiss = {
                showExportDialog = false
                onDismissExport()
            },
            onExport = onExport,
            onShare = { res ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = if (res.fileName.endsWith(".png")) "image/png" else "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, res.shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartir imagen"))
            }
        )
    }

    Scaffold(
        containerColor = studio.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(studio.background)
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToNewProject,
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = studio.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable { onResetViewport() }
                ) {
                    Text(
                        text = "${document.displayFileName} •",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                        color = studio.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(studio.accentBlue)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "Cs",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${(uiState.canvasZoom * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = studio.textSecondary
                        )
                    }
                }

                IconButton(
                    onClick = onUndo,
                    enabled = uiState.canUndo,
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.cd_undo),
                        tint = if (uiState.canUndo) studio.textPrimary else studio.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onRedo,
                    enabled = uiState.canRedo,
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = stringResource(R.string.cd_redo),
                        tint = if (uiState.canRedo) studio.textPrimary else studio.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onToggleLayersPanel,
                    modifier = Modifier.testTag("editor_layers_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = stringResource(R.string.cd_layers),
                            tint = if (uiState.isLayersPanelOpen) studio.accentBlue else studio.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-5).dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(studio.textPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = document.layers.size.toString(),
                                color = studio.background,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.width(2.dp))

                Button(
                    onClick = { showExportDialog = true },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studio.accentBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .testTag("editor_export_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileUpload,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_export),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(studio.surface)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(thickness = 1.dp, color = studio.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorTool.entries.forEach { tool ->
                        val selected = !uiState.isShadowPanelOpen && uiState.activeTool == tool
                        DockToolItem(
                            tool = tool,
                            selected = selected,
                            onClick = { onSelectTool(tool) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Central Interactive Canvas
            val bottomCanvasPad = when {
                uiState.isShadowPanelOpen -> 196.dp
                uiState.activeTool == EditorTool.BRUSH -> 196.dp
                else -> 132.dp
            }
            EditorCanvasViewport(
                document = document,
                layerBitmaps = uiState.layerBitmaps,
                customBrushBitmaps = uiState.customBrushBitmaps,
                activeTool = uiState.activeTool,
                canvasZoom = uiState.canvasZoom,
                canvasPan = uiState.canvasPan,
                cropRect = uiState.cropRect,
                selectionRect = uiState.selectionRect,
                onCanvasTapOutside = onCloseLayersPanel,
                onZoomPanChange = onZoomPanChange,
                onMoveLayer = onMoveLayer,
                onCommitMove = onCommitMove,
                onStartBrush = onStartBrush,
                onAppendBrush = onAppendBrush,
                onFinishBrush = onFinishBrush,
                onUpdateCropRect = onUpdateCropRect,
                onUpdateSelectionRect = onUpdateSelectionRect,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomCanvasPad)
            )

            // Upper-left quick pills: FX Sombra + Máscara indicator if active
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 6.dp, start = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeShadowEnabled = document.selectedLayer?.dropShadow?.enabled == true
                Surface(
                    onClick = onToggleShadowPanel,
                    shape = RoundedCornerShape(18.dp),
                    color = if (uiState.isShadowPanelOpen || activeShadowEnabled) studio.importCardTint else studio.glassSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (uiState.isShadowPanelOpen || activeShadowEnabled) studio.accentBlue else studio.border
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .testTag("fx_shadow_quick_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "FX",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = studio.accentBlue
                        )
                        Text(
                            text = "Sombra",
                            style = MaterialTheme.typography.labelMedium,
                            color = studio.textPrimary
                        )
                    }
                }

                if (uiState.isEditingMask) {
                    Surface(
                        onClick = onExitMaskEditing,
                        shape = RoundedCornerShape(18.dp),
                        color = studio.importCardTint,
                        border = BorderStroke(1.dp, studio.accentBlue),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .testTag("active_mask_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Máscara",
                                style = MaterialTheme.typography.labelMedium,
                                color = studio.accentBlue
                            )
                            Text(
                                text = "✕",
                                style = MaterialTheme.typography.labelSmall,
                                color = studio.textPrimary
                            )
                        }
                    }
                }
            }

            // Floating Capas Glassmorphism Panel (Upper Right)
            AnimatedVisibility(
                visible = uiState.isLayersPanelOpen,
                enter = fadeIn() + scaleIn(initialScale = 0.94f),
                exit = fadeOut() + scaleOut(targetScale = 0.94f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 12.dp)
            ) {
                CapasFloatingPanel(
                    document = document,
                    layerBitmaps = uiState.layerBitmaps,
                    isEditingMask = uiState.isEditingMask,
                    onSelectLayer = onSelectLayer,
                    onSelectMask = onSelectMask,
                    onToggleVisibility = onToggleLayerVisibility,
                    onToggleLock = onToggleLayerLock,
                    onAddLayer = onAddLayer,
                    onAddLayerMask = onAddLayerMask,
                    onInvertMask = onInvertMask,
                    onToggleMaskEnabled = onToggleMaskEnabled,
                    onDeleteMask = onDeleteMask,
                    onRequestImportImageLayer = {
                        imageLayerPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onDeleteLayer = onDeleteLayer,
                    onOpacityChange = onOpacityChange,
                    onOpenDropShadow = onToggleShadowPanel
                )
            }

            // Bottom Floating Contextual Area (Tooltip + Active Panel or FX Sombra)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = uiState.tooltipText != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = studio.glassSurface,
                        border = BorderStroke(1.dp, studio.border)
                    ) {
                        Text(
                            text = uiState.tooltipText ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = studio.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (uiState.isShadowPanelOpen) {
                    SombraParalelaFloatingPanel(
                        shadow = uiState.draftDropShadow,
                        selectedLayer = document.selectedLayer,
                        onPreviewChange = onPreviewDropShadow,
                        onGiveMargin = onGiveMarginForShadow,
                        onReset = onResetDropShadow,
                        onConfirm = onConfirmDropShadow
                    )
                } else {
                    AnimatedContent(
                        targetState = uiState.activeTool,
                        label = "contextual_tool_panel"
                    ) { tool ->
                        when (tool) {
                            EditorTool.ADJUST -> AjustesFloatingPanel(
                                adjustments = uiState.draftAdjustments,
                                onPreviewChange = onPreviewAdjustments,
                                onReset = onResetAdjustments,
                                onConfirm = onConfirmAdjustments
                            )
                            EditorTool.BRUSH -> PincelContextualPanel(
                                brushColor = uiState.brushColor,
                                brushSizeNormalized = uiState.brushSizeNormalized,
                                brushHardness = uiState.brushHardness,
                                brushOpacity = uiState.brushOpacity,
                                brushShape = uiState.brushShape,
                                customBrushes = uiState.customBrushes,
                                customBrushBitmaps = uiState.customBrushBitmaps,
                                selectedCustomBrushId = uiState.selectedCustomBrushId,
                                isEraser = uiState.isEraser,
                                isEditingMask = uiState.isEditingMask,
                                maskPaintHide = uiState.maskPaintHide,
                                onSelectColor = onSetBrushColor,
                                onSizeChange = onSetBrushSize,
                                onHardnessChange = onSetBrushHardness,
                                onOpacityChange = onSetBrushOpacity,
                                onSelectShape = onSetBrushShape,
                                onSelectCustomBrush = onSelectCustomBrush,
                                onRequestImportAbr = {
                                    abrFilePicker.launch(arrayOf("*/*"))
                                },
                                onToggleEraser = onToggleEraser,
                                onSetMaskPaintHide = onSetMaskPaintHide,
                                onExitMaskEditing = onExitMaskEditing
                            )
                            EditorTool.CROP -> RecortarContextualPanel(
                                onPresetAspect = onApplyCropPreset,
                                onResetCrop = { onUpdateCropRect(NormalizedRect.Full) },
                                onApplyCrop = onApplyCrop
                            )
                            EditorTool.TEXT -> TextoContextualPanel(
                                selectedLayer = document.selectedLayer,
                                onApplyText = onApplyText
                            )
                            EditorTool.MOVE -> MoverContextualPanel(
                                selectedLayer = document.selectedLayer,
                                onScaleChange = onScaleLayer,
                                onResetTransform = onResetTransform
                            )
                            EditorTool.SELECT -> SeleccionContextualPanel(
                                selectionRect = uiState.selectionRect,
                                onClearSelection = { onUpdateSelectionRect(null) },
                                onCropToSelection = onCropToSelection
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockToolItem(
    tool: EditorTool,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    val tint = if (selected) studio.accentBlue else studio.textSecondary
    val icon = when (tool) {
        EditorTool.MOVE -> Icons.Outlined.OpenWith
        EditorTool.CROP -> Icons.Outlined.Crop
        EditorTool.BRUSH -> Icons.Outlined.Brush
        EditorTool.ADJUST -> Icons.Outlined.Tune
        EditorTool.TEXT -> Icons.Outlined.Title
        EditorTool.SELECT -> Icons.Outlined.AutoAwesome
    }

    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(54.dp)
            .testTag("dock_tool_${tool.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tool.label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = tool.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = tint,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(if (selected) studio.accentBlue else Color.Transparent)
            )
        }
    }
}
