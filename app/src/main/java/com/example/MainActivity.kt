package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppScreen
import com.example.ui.StudioViewModel
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.NuevoProyectoScreen
import com.example.ui.theme.CapaStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            CapaStudioTheme {
                val viewModel: StudioViewModel = viewModel()
                val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
                val newProjectState by viewModel.newProjectState.collectAsStateWithLifecycle()
                val editorState by viewModel.editorState.collectAsStateWithLifecycle()
                val recentProjects by viewModel.recentProjects.collectAsStateWithLifecycle()

                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screen_transition"
                ) { screen ->
                    when (screen) {
                        AppScreen.NEW_PROJECT -> {
                            NuevoProyectoScreen(
                                uiState = newProjectState,
                                recentProjects = recentProjects,
                                onCloseToSample = viewModel::openSampleProject,
                                onOpenSampleProject = viewModel::openSampleProject,
                                onOpenRecentProject = viewModel::openProject,
                                onNameChange = viewModel::updateProjectName,
                                onSelectSource = viewModel::selectStartingSource,
                                onPhotoPicked = viewModel::onPhotoPicked,
                                onSelectPreset = viewModel::selectPreset,
                                onWidthChange = viewModel::updateWidthText,
                                onHeightChange = viewModel::updateHeightText,
                                onSelectOrientation = viewModel::selectOrientation,
                                onSelectDpi = viewModel::selectDpi,
                                onSelectBackground = viewModel::selectBackgroundType,
                                onSelectCustomColor = viewModel::selectCustomBackgroundColor,
                                onCreateProject = viewModel::createProject
                            )
                        }
                        AppScreen.EDITOR -> {
                            EditorScreen(
                                uiState = editorState,
                                onBackToNewProject = viewModel::navigateToNewProject,
                                onSelectTool = viewModel::selectTool,
                                onToggleLayersPanel = viewModel::toggleLayersPanel,
                                onCloseLayersPanel = viewModel::closeLayersPanel,
                                onToggleShadowPanel = viewModel::toggleShadowPanel,
                                onImportImageLayer = viewModel::importImageLayer,
                                onImportAbrBrushes = viewModel::importAbrBrushes,
                                onZoomPanChange = viewModel::updateCanvasZoom,
                                onResetViewport = viewModel::resetCanvasViewport,
                                onSelectLayer = viewModel::selectLayer,
                                onSelectMask = viewModel::selectLayerMaskForEditing,
                                onAddLayerMask = viewModel::addLayerMaskToSelected,
                                onInvertMask = viewModel::invertLayerMask,
                                onToggleMaskEnabled = viewModel::toggleLayerMaskEnabled,
                                onDeleteMask = viewModel::deleteLayerMask,
                                onSetMaskPaintHide = viewModel::setMaskPaintHide,
                                onExitMaskEditing = viewModel::exitMaskEditing,
                                onToggleLayerVisibility = viewModel::toggleLayerVisibility,
                                onToggleLayerLock = viewModel::toggleLayerLock,
                                onAddLayer = viewModel::addNewLayer,
                                onDeleteLayer = viewModel::deleteLayer,
                                onOpacityChange = viewModel::updateSelectedLayerOpacityLive,
                                onPreviewDropShadow = viewModel::previewDropShadow,
                                onGiveMarginForShadow = viewModel::giveMarginForShadow,
                                onResetDropShadow = viewModel::resetDropShadow,
                                onConfirmDropShadow = viewModel::confirmDropShadow,
                                onPreviewAdjustments = viewModel::previewAdjustmentChange,
                                onResetAdjustments = viewModel::resetAdjustments,
                                onConfirmAdjustments = viewModel::confirmAdjustments,
                                onMoveLayer = viewModel::moveSelectedLayerBy,
                                onScaleLayer = viewModel::updateSelectedLayerScale,
                                onResetTransform = viewModel::resetSelectedLayerTransform,
                                onCommitMove = viewModel::commitActiveTransform,
                                onSetBrushColor = viewModel::setBrushColor,
                                onSetBrushSize = viewModel::setBrushSize,
                                onSetBrushHardness = viewModel::setBrushHardness,
                                onSetBrushOpacity = viewModel::setBrushOpacity,
                                onSetBrushShape = viewModel::setBrushShape,
                                onSelectCustomBrush = viewModel::selectCustomBrush,
                                onToggleEraser = viewModel::toggleEraser,
                                onStartBrush = viewModel::startBrushStroke,
                                onAppendBrush = viewModel::appendBrushPoint,
                                onFinishBrush = viewModel::finishBrushStroke,
                                onApplyText = viewModel::updateOrCreateTextLayer,
                                onUpdateCropRect = viewModel::updateCropRect,
                                onApplyCropPreset = viewModel::applyCropPreset,
                                onApplyCrop = viewModel::applyCrop,
                                onUpdateSelectionRect = viewModel::updateSelectionRect,
                                onCropToSelection = viewModel::cropToSelection,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onExport = viewModel::exportProject,
                                onDismissExport = viewModel::dismissExportResult,
                                onClearSnackbar = viewModel::clearSnackbar
                            )
                        }
                    }
                }
            }
        }
    }
}
