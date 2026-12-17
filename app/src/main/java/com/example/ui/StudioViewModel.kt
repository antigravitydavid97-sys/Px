package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CapaStudioDatabase
import com.example.data.ProjectRepository
import com.example.engine.AbrBrushParser
import com.example.engine.ExportResult
import com.example.engine.ImageCompositor
import com.example.model.AdjustmentValues
import com.example.model.BrushShape
import com.example.model.BrushStroke
import com.example.model.CanvasBackgroundType
import com.example.model.CanvasOrientation
import com.example.model.CanvasPreset
import com.example.model.CustomBrushPreset
import com.example.model.DropShadowEffect
import com.example.model.EditorLayer
import com.example.model.EditorTool
import com.example.model.LayerKind
import com.example.model.NormalizedPoint
import com.example.model.NormalizedRect
import com.example.model.ProjectDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

enum class AppScreen {
    NEW_PROJECT,
    EDITOR
}

enum class StartingSource {
    IMPORT_PHOTO,
    BLANK_CANVAS
}

data class NewProjectUiState(
    val projectName: String = "Proyecto_02",
    val startingSource: StartingSource = StartingSource.BLANK_CANVAS,
    val selectedPreset: CanvasPreset? = CanvasPreset.STORY_REEL,
    val widthText: String = "1080",
    val heightText: String = "1920",
    val orientation: CanvasOrientation = CanvasOrientation.PORTRAIT,
    val dpi: Int = 72,
    val backgroundType: CanvasBackgroundType = CanvasBackgroundType.TRANSPARENT,
    val customBackgroundColor: Color = Color(0xFF2F80ED),
    val importedPhotoUri: Uri? = null,
    val isCreating: Boolean = false,
    val errorMessage: String? = null
)

data class EditorUiState(
    val document: ProjectDocument? = null,
    val layerBitmaps: Map<String, Bitmap> = emptyMap(),
    val activeTool: EditorTool = EditorTool.ADJUST,
    val isLayersPanelOpen: Boolean = false,
    val isShadowPanelOpen: Boolean = false,
    val isEditingMask: Boolean = false,
    val maskPaintHide: Boolean = true,
    val canvasZoom: Float = 1f,
    val canvasPan: Offset = Offset.Zero,
    val draftAdjustments: AdjustmentValues = AdjustmentValues(),
    val draftDropShadow: DropShadowEffect = DropShadowEffect(),
    val tooltipText: String? = null,
    val brushColor: Color = Color(0xFF2F80ED),
    val brushSizeNormalized: Float = 0.032f,
    val brushHardness: Float = 0.85f,
    val brushOpacity: Float = 1f,
    val brushShape: BrushShape = BrushShape.ROUND,
    val customBrushes: List<CustomBrushPreset> = emptyList(),
    val customBrushBitmaps: Map<String, Bitmap> = emptyMap(),
    val selectedCustomBrushId: String? = null,
    val isEraser: Boolean = false,
    val cropRect: NormalizedRect = NormalizedRect.Full,
    val selectionRect: NormalizedRect? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isExporting: Boolean = false,
    val exportResult: ExportResult? = null,
    val snackbarMessage: String? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProjectRepository

    init {
        val db = CapaStudioDatabase.getInstance(application)
        repository = ProjectRepository(application, db.projectDao())
        viewModelScope.launch {
            repository.ensureSampleProjectExists()
            val savedBrushes = withContext(Dispatchers.IO) {
                AbrBrushParser.loadSavedCustomBrushes(application)
            }
            if (savedBrushes.isNotEmpty()) {
                _editorState.update { state ->
                    state.copy(
                        customBrushes = savedBrushes.map { it.first },
                        customBrushBitmaps = savedBrushes.associate { it.first.id to it.second },
                        selectedCustomBrushId = savedBrushes.first().first.id
                    )
                }
            }
        }
    }

    val recentProjects: StateFlow<List<ProjectDocument>> = repository.recentProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentScreen = MutableStateFlow(AppScreen.NEW_PROJECT)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _newProjectState = MutableStateFlow(NewProjectUiState())
    val newProjectState: StateFlow<NewProjectUiState> = _newProjectState.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val undoStack = ArrayDeque<ProjectDocument>()
    private val redoStack = ArrayDeque<ProjectDocument>()
    private var tooltipClearJob: Job? = null
    private var activeStrokeLayerId: String? = null
    private var activeStrokeIsMask: Boolean = false

    // --- Navigation ---
    fun navigateToNewProject() {
        _currentScreen.value = AppScreen.NEW_PROJECT
    }

    fun openSampleProject() {
        viewModelScope.launch {
            val sample = repository.ensureSampleProjectExists()
            openDocumentInEditor(
                document = sample,
                initialZoom = 0.78f,
                openLayersInitially = true,
                initialTooltip = "Ajustando: Contraste (${formatSigned(sample.layers.firstOrNull { it.kind == LayerKind.ADJUSTMENT }?.adjustments?.contrast ?: 18)})"
            )
        }
    }

    fun openProject(document: ProjectDocument) {
        viewModelScope.launch {
            openDocumentInEditor(
                document = document,
                initialZoom = if (document.id == ProjectRepository.SAMPLE_PROJECT_ID) 0.78f else 0.92f,
                openLayersInitially = document.id == ProjectRepository.SAMPLE_PROJECT_ID,
                initialTooltip = null
            )
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.deleteProject(id)
        }
    }

    private suspend fun openDocumentInEditor(
        document: ProjectDocument,
        initialZoom: Float,
        openLayersInitially: Boolean,
        initialTooltip: String?
    ) {
        undoStack.clear()
        redoStack.clear()
        val bitmaps = loadAllLayerBitmaps(document)
        val adj = document.layers.firstOrNull { it.kind == LayerKind.ADJUSTMENT }?.adjustments
            ?: AdjustmentValues()
        val selShadow = document.selectedLayer?.dropShadow ?: DropShadowEffect()

        _editorState.update { current ->
            current.copy(
                document = document,
                layerBitmaps = bitmaps,
                activeTool = if (document.selectedLayer?.kind == LayerKind.IMAGE) EditorTool.MOVE else EditorTool.ADJUST,
                isLayersPanelOpen = openLayersInitially,
                isShadowPanelOpen = false,
                isEditingMask = false,
                canvasZoom = initialZoom,
                canvasPan = Offset.Zero,
                draftAdjustments = adj,
                draftDropShadow = selShadow,
                tooltipText = initialTooltip,
                cropRect = NormalizedRect.Full,
                selectionRect = null,
                canUndo = false,
                canRedo = false
            )
        }
        _currentScreen.value = AppScreen.EDITOR
        if (initialTooltip != null) {
            scheduleTooltipClear(4500L)
        }
    }

    private suspend fun loadAllLayerBitmaps(document: ProjectDocument): Map<String, Bitmap> {
        val map = mutableMapOf<String, Bitmap>()
        val ctx = getApplication<Application>()
        document.layers.forEach { layer ->
            if (layer.kind == LayerKind.BACKGROUND || layer.kind == LayerKind.IMAGE) {
                ImageCompositor.loadLayerBitmap(ctx, layer)?.let { bmp ->
                    map[layer.id] = bmp
                }
            }
        }
        return map
    }

    // --- Nuevo Proyecto Handlers ---
    fun updateProjectName(name: String) {
        _newProjectState.update { it.copy(projectName = name) }
    }

    fun selectStartingSource(source: StartingSource) {
        _newProjectState.update { it.copy(startingSource = source) }
    }

    fun onPhotoPicked(uri: Uri) {
        _newProjectState.update {
            it.copy(
                startingSource = StartingSource.IMPORT_PHOTO,
                importedPhotoUri = uri,
                errorMessage = null
            )
        }
    }

    fun selectPreset(preset: CanvasPreset) {
        val orientation = if (preset.defaultWidth >= preset.defaultHeight) {
            CanvasOrientation.LANDSCAPE
        } else {
            CanvasOrientation.PORTRAIT
        }
        _newProjectState.update {
            it.copy(
                selectedPreset = preset,
                widthText = preset.defaultWidth.toString(),
                heightText = preset.defaultHeight.toString(),
                orientation = orientation
            )
        }
    }

    fun updateWidthText(value: String) {
        val digits = value.filter { it.isDigit() }.take(4)
        _newProjectState.update { state ->
            val w = digits.toIntOrNull() ?: 0
            val h = state.heightText.toIntOrNull() ?: 0
            val matched = matchPreset(w, h)
            val orientation = if (w > h) CanvasOrientation.LANDSCAPE else CanvasOrientation.PORTRAIT
            state.copy(
                widthText = digits,
                selectedPreset = matched,
                orientation = orientation
            )
        }
    }

    fun updateHeightText(value: String) {
        val digits = value.filter { it.isDigit() }.take(4)
        _newProjectState.update { state ->
            val w = state.widthText.toIntOrNull() ?: 0
            val h = digits.toIntOrNull() ?: 0
            val matched = matchPreset(w, h)
            val orientation = if (w > h) CanvasOrientation.LANDSCAPE else CanvasOrientation.PORTRAIT
            state.copy(
                heightText = digits,
                selectedPreset = matched,
                orientation = orientation
            )
        }
    }

    fun selectOrientation(target: CanvasOrientation) {
        _newProjectState.update { state ->
            if (state.orientation == target) return@update state
            val w = state.widthText.toIntOrNull() ?: 1080
            val h = state.heightText.toIntOrNull() ?: 1920
            val newW = if (target == CanvasOrientation.PORTRAIT) minOf(w, h) else maxOf(w, h)
            val newH = if (target == CanvasOrientation.PORTRAIT) maxOf(w, h) else minOf(w, h)
            state.copy(
                orientation = target,
                widthText = newW.toString(),
                heightText = newH.toString(),
                selectedPreset = matchPreset(newW, newH)
            )
        }
    }

    fun selectDpi(dpi: Int) {
        _newProjectState.update { it.copy(dpi = dpi) }
    }

    fun selectBackgroundType(type: CanvasBackgroundType) {
        _newProjectState.update { it.copy(backgroundType = type) }
    }

    fun selectCustomBackgroundColor(color: Color) {
        _newProjectState.update {
            it.copy(
                backgroundType = CanvasBackgroundType.CUSTOM,
                customBackgroundColor = color
            )
        }
    }

    fun createProject() {
        val state = _newProjectState.value
        val width = (state.widthText.toIntOrNull() ?: 1080).coerceIn(100, 4096)
        val height = (state.heightText.toIntOrNull() ?: 1920).coerceIn(100, 4096)
        val bgArgb = state.customBackgroundColor.toArgb()

        viewModelScope.launch {
            _newProjectState.update { it.copy(isCreating = true, errorMessage = null) }
            val doc = if (state.startingSource == StartingSource.IMPORT_PHOTO && state.importedPhotoUri != null) {
                repository.createImportedPhotoProject(
                    name = state.projectName.trim(),
                    uri = state.importedPhotoUri,
                    targetWidthPx = width,
                    targetHeightPx = height,
                    dpi = state.dpi,
                    backgroundType = state.backgroundType,
                    customColorArgb = bgArgb
                )
            } else {
                repository.createBlankProject(
                    name = state.projectName.trim(),
                    widthPx = width,
                    heightPx = height,
                    dpi = state.dpi,
                    backgroundType = state.backgroundType,
                    customColorArgb = bgArgb
                )
            }

            if (doc == null) {
                _newProjectState.update {
                    it.copy(
                        isCreating = false,
                        errorMessage = "No se pudo cargar la fotografía seleccionada."
                    )
                }
                return@launch
            }

            _newProjectState.update {
                it.copy(
                    isCreating = false,
                    importedPhotoUri = null
                )
            }
            openDocumentInEditor(
                document = doc,
                initialZoom = 0.90f,
                openLayersInitially = false,
                initialTooltip = null
            )
        }
    }

    private fun matchPreset(w: Int, h: Int): CanvasPreset? =
        CanvasPreset.entries.firstOrNull { it.defaultWidth == w && it.defaultHeight == h }

    // --- Editor Workspace Handlers ---
    fun selectTool(tool: EditorTool) {
        _editorState.update { state ->
            val resetCrop = if (tool == EditorTool.CROP) NormalizedRect.Full else state.cropRect
            state.copy(
                activeTool = tool,
                cropRect = resetCrop,
                isLayersPanelOpen = false,
                isShadowPanelOpen = false,
                isEditingMask = if (tool == EditorTool.BRUSH) state.isEditingMask else false
            )
        }
    }

    fun toggleLayersPanel() {
        _editorState.update { it.copy(isLayersPanelOpen = !it.isLayersPanelOpen) }
    }

    fun closeLayersPanel() {
        _editorState.update { it.copy(isLayersPanelOpen = false) }
    }

    fun toggleShadowPanel() {
        val state = _editorState.value
        if (state.isShadowPanelOpen) {
            _editorState.update { it.copy(isShadowPanelOpen = false) }
            return
        }
        val doc = state.document ?: return
        val target = resolveContentTargetLayer(doc) ?: return
        val updatedDoc = if (doc.selectedLayerId != target.id) {
            doc.copy(selectedLayerId = target.id)
        } else doc

        val initialShadow = if (target.dropShadow.enabled) {
            target.dropShadow
        } else {
            target.dropShadow.copy(enabled = true)
        }

        val previewDoc = updatedDoc.copy(
            layers = updatedDoc.layers.map {
                if (it.id == target.id) it.copy(dropShadow = initialShadow) else it
            }
        )

        _editorState.update {
            it.copy(
                document = previewDoc,
                isLayersPanelOpen = false,
                isShadowPanelOpen = true,
                isEditingMask = false,
                draftDropShadow = initialShadow,
                tooltipText = "FX Sombra: ${target.name}"
            )
        }
        scheduleTooltipClear(2000L)
    }

    private fun resolveContentTargetLayer(doc: ProjectDocument): EditorLayer? {
        val selected = doc.selectedLayer
        if (selected != null && selected.kind != LayerKind.ADJUSTMENT) return selected
        return doc.layers.firstOrNull { it.kind == LayerKind.IMAGE }
            ?: doc.layers.firstOrNull { it.kind == LayerKind.TEXT && it.textContent.isNotBlank() }
            ?: doc.layers.firstOrNull { it.kind == LayerKind.PAINT }
            ?: doc.layers.firstOrNull { it.kind == LayerKind.BACKGROUND }
            ?: doc.layers.firstOrNull { it.kind != LayerKind.ADJUSTMENT }
    }

    fun updateCanvasZoom(zoomFactor: Float, panDelta: Offset = Offset.Zero) {
        _editorState.update { state ->
            val nextZoom = (state.canvasZoom * zoomFactor).coerceIn(0.35f, 3.0f)
            state.copy(
                canvasZoom = nextZoom,
                canvasPan = state.canvasPan + panDelta
            )
        }
    }

    fun resetCanvasViewport() {
        _editorState.update { it.copy(canvasZoom = 0.90f, canvasPan = Offset.Zero) }
    }

    fun selectLayer(layerId: String) {
        val doc = _editorState.value.document ?: return
        val updated = doc.copy(selectedLayerId = layerId)
        _editorState.update { state ->
            val layer = updated.layers.firstOrNull { it.id == layerId }
            val nextTool = when (layer?.kind) {
                LayerKind.TEXT -> EditorTool.TEXT
                LayerKind.PAINT -> EditorTool.BRUSH
                LayerKind.ADJUSTMENT -> EditorTool.ADJUST
                LayerKind.IMAGE -> EditorTool.MOVE
                else -> state.activeTool
            }
            state.copy(
                document = updated,
                activeTool = nextTool,
                isEditingMask = false,
                draftDropShadow = layer?.dropShadow ?: state.draftDropShadow
            )
        }
    }

    // --- Layer Mask (Máscara de capa) ---
    fun addLayerMaskToSelected() {
        val doc = _editorState.value.document ?: return
        val target = resolveContentTargetLayer(doc) ?: return
        commitDocumentChange { current ->
            current.copy(
                layers = current.layers.map {
                    if (it.id == target.id) {
                        it.copy(hasMask = true, maskEnabled = true)
                    } else it
                },
                selectedLayerId = target.id
            )
        }
        _editorState.update {
            it.copy(
                isEditingMask = true,
                maskPaintHide = true,
                activeTool = EditorTool.BRUSH,
                isLayersPanelOpen = false,
                isShadowPanelOpen = false,
                tooltipText = "Máscara añadida a ${target.name} • Pinta para ocultar/revelar"
            )
        }
        scheduleTooltipClear(2600L)
    }

    fun selectLayerMaskForEditing(layerId: String) {
        val doc = _editorState.value.document ?: return
        val target = doc.layers.firstOrNull { it.id == layerId } ?: return
        if (!target.hasMask) return
        val updated = doc.copy(selectedLayerId = layerId)
        _editorState.update {
            it.copy(
                document = updated,
                isEditingMask = true,
                activeTool = EditorTool.BRUSH,
                isLayersPanelOpen = false,
                isShadowPanelOpen = false,
                tooltipText = "Editando máscara de ${target.name}"
            )
        }
        scheduleTooltipClear(2000L)
    }

    fun exitMaskEditing() {
        _editorState.update { it.copy(isEditingMask = false, tooltipText = "Edición de máscara finalizada") }
        scheduleTooltipClear(1500L)
    }

    fun setMaskPaintHide(hide: Boolean) {
        _editorState.update {
            it.copy(
                maskPaintHide = hide,
                tooltipText = if (hide) "Máscara: Ocultar / Eliminar" else "Máscara: Revelar"
            )
        }
        scheduleTooltipClear(1500L)
    }

    fun toggleLayerMaskEnabled(layerId: String) {
        commitDocumentChange { doc ->
            doc.copy(
                layers = doc.layers.map {
                    if (it.id == layerId && it.hasMask) it.copy(maskEnabled = !it.maskEnabled) else it
                }
            )
        }
    }

    fun invertLayerMask(layerId: String) {
        commitDocumentChange { doc ->
            doc.copy(
                layers = doc.layers.map {
                    if (it.id == layerId && it.hasMask) {
                        it.copy(
                            maskInverted = !it.maskInverted,
                            maskStrokes = it.maskStrokes.map { s -> s.copy(isMaskHide = !s.isMaskHide) }
                        )
                    } else it
                }
            )
        }
    }

    fun deleteLayerMask(layerId: String) {
        commitDocumentChange { doc ->
            doc.copy(
                layers = doc.layers.map {
                    if (it.id == layerId) {
                        it.copy(
                            hasMask = false,
                            maskEnabled = true,
                            maskInverted = false,
                            maskStrokes = emptyList()
                        )
                    } else it
                }
            )
        }
        _editorState.update { it.copy(isEditingMask = false, tooltipText = "Máscara eliminada") }
        scheduleTooltipClear(1500L)
    }

    fun toggleLayerVisibility(layerId: String) {
        commitDocumentChange { doc ->
            doc.copy(
                layers = doc.layers.map {
                    if (it.id == layerId) it.copy(visible = !it.visible) else it
                }
            )
        }
    }

    fun toggleLayerLock(layerId: String) {
        commitDocumentChange { doc ->
            doc.copy(
                layers = doc.layers.map {
                    if (it.id == layerId) it.copy(locked = !it.locked) else it
                }
            )
        }
    }

    fun updateSelectedLayerOpacityLive(opacity: Float) {
        val doc = _editorState.value.document ?: return
        val targetId = doc.selectedLayerId
        val clamped = opacity.coerceIn(0f, 1f)
        val updated = doc.copy(
            layers = doc.layers.map {
                if (it.id == targetId) it.copy(opacity = clamped) else it
            }
        )
        _editorState.update { it.copy(document = updated) }
        viewModelScope.launch { repository.saveProject(updated) }
    }

    fun addNewLayer(kind: LayerKind) {
        commitDocumentChange { doc ->
            val newId = "layer_${UUID.randomUUID().toString().take(8)}"
            val count = doc.layers.count { it.kind == kind } + 1
            val newLayer = when (kind) {
                LayerKind.TEXT -> EditorLayer(
                    id = newId,
                    name = if (count == 1) "Texto" else "Texto $count",
                    kind = LayerKind.TEXT,
                    textContent = "Capa Studio",
                    textSizeSp = 28f,
                    textColorArgb = 0xFFE5E5E7.toInt()
                )
                LayerKind.PAINT -> EditorLayer(
                    id = newId,
                    name = if (count == 1) "Capa de Dibujo" else "Dibujo $count",
                    kind = LayerKind.PAINT
                )
                LayerKind.ADJUSTMENT -> EditorLayer(
                    id = newId,
                    name = if (count == 1) "Capa de Ajuste" else "Ajuste $count",
                    kind = LayerKind.ADJUSTMENT
                )
                LayerKind.IMAGE -> EditorLayer(
                    id = newId,
                    name = "Imagen $count",
                    kind = LayerKind.IMAGE
                )
                LayerKind.BACKGROUND -> EditorLayer(
                    id = newId,
                    name = "Fondo $count",
                    kind = LayerKind.BACKGROUND
                )
            }
            doc.copy(
                layers = listOf(newLayer) + doc.layers,
                selectedLayerId = newId
            )
        }
        val nextTool = when (kind) {
            LayerKind.TEXT -> EditorTool.TEXT
            LayerKind.PAINT -> EditorTool.BRUSH
            LayerKind.ADJUSTMENT -> EditorTool.ADJUST
            LayerKind.IMAGE, LayerKind.BACKGROUND -> EditorTool.MOVE
        }
        _editorState.update { it.copy(activeTool = nextTool, isEditingMask = false) }
    }

    fun importImageLayer(uri: Uri) {
        val state = _editorState.value
        val doc = state.document ?: return
        viewModelScope.launch {
            val count = doc.layers.count { it.kind == LayerKind.IMAGE } + 1
            val imported = repository.importImageAsLayer(doc.id, uri, count)
            if (imported == null) {
                showSnackbar("No se pudo importar la imagen seleccionada.")
                return@launch
            }
            val (newLayer, bitmap) = imported
            val updatedBitmaps = state.layerBitmaps.toMutableMap().apply {
                put(newLayer.id, bitmap)
            }
            commitDocumentChange { current ->
                current.copy(
                    layers = listOf(newLayer) + current.layers,
                    selectedLayerId = newLayer.id
                )
            }
            _editorState.update {
                it.copy(
                    layerBitmaps = updatedBitmaps,
                    activeTool = EditorTool.MOVE,
                    isLayersPanelOpen = false,
                    isEditingMask = false,
                    draftDropShadow = newLayer.dropShadow,
                    tooltipText = "Imagen añadida (${newLayer.name})"
                )
            }
            scheduleTooltipClear(2000L)
        }
    }

    fun deleteLayer(layerId: String) {
        val doc = _editorState.value.document ?: return
        if (doc.layers.size <= 1) return
        val target = doc.layers.firstOrNull { it.id == layerId } ?: return
        if (target.locked) {
            showSnackbar("Desbloquea la capa antes de eliminarla.")
            return
        }
        commitDocumentChange { current ->
            val remaining = current.layers.filterNot { it.id == layerId }
            val nextSelected = if (current.selectedLayerId == layerId) {
                remaining.first().id
            } else {
                current.selectedLayerId
            }
            current.copy(layers = remaining, selectedLayerId = nextSelected)
        }
        _editorState.update { it.copy(isEditingMask = false) }
    }

    // --- Drop Shadow FX (Sombra paralela) ---
    fun previewDropShadow(
        parameterLabel: String?,
        shadow: DropShadowEffect,
        formattedValue: String? = null
    ) {
        _editorState.update { state ->
            val doc = state.document ?: return@update state
            val target = resolveContentTargetLayer(doc) ?: return@update state
            val updatedDoc = doc.copy(
                layers = doc.layers.map {
                    if (it.id == target.id) it.copy(dropShadow = shadow, visible = true) else it
                }
            )
            val tip = if (parameterLabel != null && formattedValue != null) {
                "Sombra: $parameterLabel ($formattedValue)"
            } else {
                if (shadow.enabled) "Sombra paralela activada" else "Sombra paralela desactivada"
            }
            state.copy(
                document = updatedDoc,
                draftDropShadow = shadow,
                tooltipText = tip
            )
        }
        scheduleTooltipClear(2000L)
    }

    fun giveMarginForShadow() {
        val doc = _editorState.value.document ?: return
        val target = resolveContentTargetLayer(doc) ?: return
        commitDocumentChange { current ->
            current.copy(
                layers = current.layers.map {
                    if (it.id == target.id) {
                        it.copy(
                            scale = 0.82f,
                            offsetX = 0f,
                            offsetY = 0f,
                            dropShadow = _editorState.value.draftDropShadow.copy(enabled = true)
                        )
                    } else it
                }
            )
        }
        _editorState.update {
            it.copy(
                draftDropShadow = it.draftDropShadow.copy(enabled = true),
                tooltipText = "Margen 82% aplicado para sombra"
            )
        }
        scheduleTooltipClear(1800L)
    }

    fun resetDropShadow() {
        val defaultOff = DropShadowEffect(enabled = false)
        commitDropShadow(defaultOff, "Sombra paralela restablecida", closePanel = false)
    }

    fun confirmDropShadow() {
        val current = _editorState.value.draftDropShadow
        commitDropShadow(current, "Sombra paralela aplicada", closePanel = true)
    }

    private fun commitDropShadow(
        shadow: DropShadowEffect,
        message: String,
        closePanel: Boolean
    ) {
        val doc = _editorState.value.document ?: return
        val target = resolveContentTargetLayer(doc) ?: return
        commitDocumentChange { current ->
            current.copy(
                layers = current.layers.map {
                    if (it.id == target.id) it.copy(dropShadow = shadow) else it
                }
            )
        }
        _editorState.update {
            it.copy(
                draftDropShadow = shadow,
                isShadowPanelOpen = if (closePanel) false else it.isShadowPanelOpen,
                tooltipText = message
            )
        }
        scheduleTooltipClear(1800L)
    }

    // --- Ajustes Tool ---
    fun previewAdjustmentChange(
        parameterLabel: String,
        newValues: AdjustmentValues,
        changedValue: Int
    ) {
        _editorState.update { state ->
            val doc = state.document ?: return@update state
            val adjLayerId = doc.layers.firstOrNull { it.kind == LayerKind.ADJUSTMENT }?.id
            val updatedDoc = if (adjLayerId != null) {
                doc.copy(
                    layers = doc.layers.map {
                        if (it.id == adjLayerId) it.copy(adjustments = newValues) else it
                    }
                )
            } else doc

            state.copy(
                document = updatedDoc,
                draftAdjustments = newValues,
                tooltipText = "Ajustando: $parameterLabel (${formatSigned(changedValue)})"
            )
        }
        scheduleTooltipClear(2200L)
    }

    fun resetAdjustments() {
        val zero = AdjustmentValues(0, 0, 0)
        commitAdjustmentValues(zero, "Ajustes restablecidos")
    }

    fun confirmAdjustments() {
        val current = _editorState.value.draftAdjustments
        commitAdjustmentValues(current, "Ajustes aplicados")
    }

    private fun commitAdjustmentValues(values: AdjustmentValues, message: String) {
        val doc = _editorState.value.document ?: return
        val hasAdjLayer = doc.layers.any { it.kind == LayerKind.ADJUSTMENT }
        commitDocumentChange { current ->
            val nextLayers = if (hasAdjLayer) {
                val targetAdjId = current.layers.first { it.kind == LayerKind.ADJUSTMENT }.id
                current.layers.map {
                    if (it.id == targetAdjId) it.copy(adjustments = values, visible = true) else it
                }
            } else {
                val adjLayer = EditorLayer(
                    id = "adj_${UUID.randomUUID().toString().take(8)}",
                    name = "Capa de Ajuste",
                    kind = LayerKind.ADJUSTMENT,
                    adjustments = values
                )
                listOf(adjLayer) + current.layers
            }
            current.copy(layers = nextLayers)
        }
        _editorState.update {
            it.copy(
                draftAdjustments = values,
                tooltipText = message
            )
        }
        scheduleTooltipClear(1800L)
    }

    // --- Mover Tool ---
    fun moveSelectedLayerBy(deltaXFraction: Float, deltaYFraction: Float) {
        val doc = _editorState.value.document ?: return
        val target = doc.selectedLayer ?: return
        if (target.locked) {
            _editorState.update { it.copy(tooltipText = "Capa bloqueada (${target.name})") }
            scheduleTooltipClear(1600L)
            return
        }
        val updated = doc.copy(
            layers = doc.layers.map {
                if (it.id == target.id) {
                    it.copy(
                        offsetX = (it.offsetX + deltaXFraction).coerceIn(-0.9f, 0.9f),
                        offsetY = (it.offsetY + deltaYFraction).coerceIn(-0.9f, 0.9f)
                    )
                } else it
            }
        )
        _editorState.update { it.copy(document = updated) }
    }

    fun updateSelectedLayerScale(scale: Float) {
        val doc = _editorState.value.document ?: return
        val target = doc.selectedLayer ?: return
        if (target.locked) return
        commitDocumentChange { current ->
            current.copy(
                layers = current.layers.map {
                    if (it.id == target.id) it.copy(scale = scale.coerceIn(0.3f, 3.0f)) else it
                }
            )
        }
    }

    fun resetSelectedLayerTransform() {
        val doc = _editorState.value.document ?: return
        val target = doc.selectedLayer ?: return
        if (target.locked) return
        commitDocumentChange { current ->
            current.copy(
                layers = current.layers.map {
                    if (it.id == target.id) it.copy(offsetX = 0f, offsetY = 0f, scale = 1f) else it
                }
            )
        }
    }

    fun commitActiveTransform() {
        val doc = _editorState.value.document ?: return
        viewModelScope.launch { repository.saveProject(doc) }
    }

    // --- Pincel Tool (Tamaño, Forma / .ABR, Dureza, % Coloración) ---
    fun setBrushColor(color: Color) {
        _editorState.update { it.copy(brushColor = color, isEraser = false) }
    }

    fun setBrushSize(sizeNormalized: Float) {
        _editorState.update {
            val clamped = sizeNormalized.coerceIn(0.008f, 0.16f)
            it.copy(
                brushSizeNormalized = clamped,
                tooltipText = "Tamaño: ${(clamped * 500).roundToInt()} px"
            )
        }
        scheduleTooltipClear(1200L)
    }

    fun setBrushHardness(hardness: Float) {
        _editorState.update {
            val clamped = hardness.coerceIn(0f, 1f)
            it.copy(
                brushHardness = clamped,
                tooltipText = "Dureza: ${(clamped * 100).roundToInt()}%"
            )
        }
        scheduleTooltipClear(1200L)
    }

    fun setBrushOpacity(opacity: Float) {
        _editorState.update {
            val clamped = opacity.coerceIn(0.02f, 1f)
            it.copy(
                brushOpacity = clamped,
                tooltipText = "Coloración: ${(clamped * 100).roundToInt()}%"
            )
        }
        scheduleTooltipClear(1200L)
    }

    fun setBrushShape(shape: BrushShape) {
        _editorState.update {
            it.copy(
                brushShape = shape,
                tooltipText = "Forma: ${shape.label}"
            )
        }
        scheduleTooltipClear(1400L)
    }

    fun selectCustomBrush(id: String) {
        _editorState.update { state ->
            val preset = state.customBrushes.firstOrNull { it.id == id }
            state.copy(
                brushShape = BrushShape.CUSTOM_ABR,
                selectedCustomBrushId = id,
                tooltipText = "Pincel PS: ${preset?.name ?: ""}"
            )
        }
        scheduleTooltipClear(1600L)
    }

    fun importAbrBrushes(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val displayName = queryFileName(uri) ?: "Pincel_PS"
            val imported = AbrBrushParser.importBrushFile(ctx, uri, displayName)
            if (imported.isEmpty()) {
                showSnackbar("No se encontraron puntas compatibles en el archivo (.abr / .png).")
                return@launch
            }
            _editorState.update { state ->
                val mergedPresets = state.customBrushes + imported.map { it.first }
                val mergedBitmaps = state.customBrushBitmaps.toMutableMap().apply {
                    imported.forEach { put(it.first.id, it.second) }
                }
                val firstId = imported.first().first.id
                state.copy(
                    customBrushes = mergedPresets,
                    customBrushBitmaps = mergedBitmaps,
                    selectedCustomBrushId = firstId,
                    brushShape = BrushShape.CUSTOM_ABR,
                    activeTool = EditorTool.BRUSH,
                    tooltipText = "${imported.size} pincel(es) Photoshop cargados"
                )
            }
            scheduleTooltipClear(2200L)
        }
    }

    private fun queryFileName(uri: Uri): String? {
        val ctx = getApplication<Application>()
        return runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()
    }

    fun toggleEraser() {
        _editorState.update { it.copy(isEraser = !it.isEraser) }
    }

    fun startBrushStroke(point: NormalizedPoint) {
        val doc = _editorState.value.document ?: return
        val state = _editorState.value
        val selected = doc.selectedLayer

        if (state.isEditingMask && selected != null && selected.hasMask) {
            undoStack.addLast(doc)
            if (undoStack.size > 25) undoStack.removeFirst()
            redoStack.clear()
            activeStrokeLayerId = selected.id
            activeStrokeIsMask = true

            val maskStroke = BrushStroke(
                id = UUID.randomUUID().toString(),
                points = listOf(point),
                colorArgb = android.graphics.Color.WHITE,
                widthNormalized = state.brushSizeNormalized,
                opacity = state.brushOpacity,
                hardness = state.brushHardness,
                shape = state.brushShape,
                customBrushId = state.selectedCustomBrushId,
                isEraser = false,
                isMaskHide = state.maskPaintHide,
                clipRect = state.selectionRect
            )

            val updated = doc.copy(
                layers = doc.layers.map {
                    if (it.id == selected.id) {
                        it.copy(maskEnabled = true, maskStrokes = it.maskStrokes + maskStroke)
                    } else it
                }
            )
            _editorState.update {
                it.copy(
                    document = updated,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = false
                )
            }
            return
        }

        activeStrokeIsMask = false
        var workingDoc = doc
        val paintLayer = if (selected != null && selected.kind == LayerKind.PAINT && !selected.locked) {
            selected
        } else {
            doc.layers.firstOrNull { it.kind == LayerKind.PAINT && !it.locked }
        }

        val targetLayerId: String
        if (paintLayer == null) {
            val newId = "paint_${UUID.randomUUID().toString().take(8)}"
            val newPaintLayer = EditorLayer(
                id = newId,
                name = "Capa de Dibujo",
                kind = LayerKind.PAINT
            )
            workingDoc = doc.copy(
                layers = listOf(newPaintLayer) + doc.layers,
                selectedLayerId = newId
            )
            targetLayerId = newId
        } else {
            targetLayerId = paintLayer.id
        }

        undoStack.addLast(doc)
        if (undoStack.size > 25) undoStack.removeFirst()
        redoStack.clear()
        activeStrokeLayerId = targetLayerId

        val newStroke = BrushStroke(
            id = UUID.randomUUID().toString(),
            points = listOf(point),
            colorArgb = state.brushColor.toArgb(),
            widthNormalized = state.brushSizeNormalized,
            opacity = state.brushOpacity,
            hardness = state.brushHardness,
            shape = state.brushShape,
            customBrushId = state.selectedCustomBrushId,
            isEraser = state.isEraser,
            isMaskHide = false,
            clipRect = state.selectionRect
        )

        val updated = workingDoc.copy(
            layers = workingDoc.layers.map {
                if (it.id == targetLayerId) it.copy(strokes = it.strokes + newStroke) else it
            },
            selectedLayerId = targetLayerId
        )

        _editorState.update {
            it.copy(
                document = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
    }

    fun appendBrushPoint(point: NormalizedPoint) {
        val targetLayerId = activeStrokeLayerId ?: return
        val doc = _editorState.value.document ?: return
        val updated = doc.copy(
            layers = doc.layers.map { layer ->
                if (layer.id == targetLayerId) {
                    if (activeStrokeIsMask && layer.maskStrokes.isNotEmpty()) {
                        val last = layer.maskStrokes.last()
                        val updatedStroke = last.copy(points = last.points + point)
                        layer.copy(maskStrokes = layer.maskStrokes.dropLast(1) + updatedStroke)
                    } else if (!activeStrokeIsMask && layer.strokes.isNotEmpty()) {
                        val last = layer.strokes.last()
                        val updatedStroke = last.copy(points = last.points + point)
                        layer.copy(strokes = layer.strokes.dropLast(1) + updatedStroke)
                    } else layer
                } else layer
            }
        )
        _editorState.update { it.copy(document = updated) }
    }

    fun finishBrushStroke() {
        activeStrokeLayerId = null
        activeStrokeIsMask = false
        val doc = _editorState.value.document ?: return
        viewModelScope.launch { repository.saveProject(doc) }
    }

    // --- Texto Tool ---
    fun updateOrCreateTextLayer(
        text: String,
        color: Color,
        sizeSp: Float,
        bold: Boolean
    ) {
        val doc = _editorState.value.document ?: return
        val existingText = doc.selectedLayer?.takeIf { it.kind == LayerKind.TEXT }
            ?: doc.layers.firstOrNull { it.kind == LayerKind.TEXT }

        commitDocumentChange { current ->
            if (existingText != null) {
                current.copy(
                    layers = current.layers.map {
                        if (it.id == existingText.id) {
                            it.copy(
                                textContent = text,
                                textColorArgb = color.toArgb(),
                                textSizeSp = sizeSp,
                                textBold = bold,
                                visible = true
                            )
                        } else it
                    },
                    selectedLayerId = existingText.id
                )
            } else {
                val newId = "text_${UUID.randomUUID().toString().take(8)}"
                val newLayer = EditorLayer(
                    id = newId,
                    name = "Texto",
                    kind = LayerKind.TEXT,
                    textContent = text,
                    textColorArgb = color.toArgb(),
                    textSizeSp = sizeSp,
                    textBold = bold
                )
                current.copy(
                    layers = listOf(newLayer) + current.layers,
                    selectedLayerId = newId
                )
            }
        }
    }

    // --- Recortar Tool ---
    fun updateCropRect(rect: NormalizedRect) {
        val clean = rect.sanitized()
        _editorState.update {
            val pctW = (clean.width * 100).roundToInt()
            val pctH = (clean.height * 100).roundToInt()
            it.copy(
                cropRect = clean,
                tooltipText = "Recorte: $pctW% × $pctH%"
            )
        }
        scheduleTooltipClear(1500L)
    }

    fun applyCropPreset(aspectWidth: Float, aspectHeight: Float) {
        val doc = _editorState.value.document ?: return
        val canvasAspect = doc.widthPx.toFloat() / doc.heightPx.coerceAtLeast(1).toFloat()
        val targetAspect = aspectWidth / aspectHeight
        val rect = if (targetAspect > canvasAspect) {
            val h = (canvasAspect / targetAspect).coerceIn(0.15f, 1f)
            val top = (1f - h) / 2f
            NormalizedRect(0f, top, 1f, top + h)
        } else {
            val w = (targetAspect / canvasAspect).coerceIn(0.15f, 1f)
            val left = (1f - w) / 2f
            NormalizedRect(left, 0f, left + w, 1f)
        }
        updateCropRect(rect)
    }

    fun applyCrop() {
        val state = _editorState.value
        val doc = state.document ?: return
        val crop = state.cropRect.sanitized()
        if (crop.left <= 0.01f && crop.top <= 0.01f && crop.right >= 0.99f && crop.bottom >= 0.99f) {
            _editorState.update { it.copy(activeTool = EditorTool.MOVE) }
            return
        }

        viewModelScope.launch {
            val newWidth = (doc.widthPx * crop.width).roundToInt().coerceAtLeast(100)
            val newHeight = (doc.heightPx * crop.height).roundToInt().coerceAtLeast(100)

            val updatedBitmaps = state.layerBitmaps.toMutableMap()
            val updatedLayers = mutableListOf<EditorLayer>()

            for (layer in doc.layers) {
                val remappedMaskStrokes = layer.maskStrokes.map { stroke ->
                    stroke.copy(
                        points = stroke.points.map { pt ->
                            NormalizedPoint(
                                x = (pt.x - crop.left) / crop.width,
                                y = (pt.y - crop.top) / crop.height
                            )
                        }
                    )
                }
                when (layer.kind) {
                    LayerKind.BACKGROUND, LayerKind.IMAGE -> {
                        val existingBmp = updatedBitmaps[layer.id]
                        if (existingBmp != null) {
                            val cropped = ImageCompositor.cropBitmapNormalized(existingBmp, crop)
                            val savedPath = repository.saveBitmapToProjectStorage(
                                doc.id,
                                "crop_${layer.id}_${System.currentTimeMillis()}.png",
                                cropped
                            )
                            updatedBitmaps[layer.id] = cropped
                            updatedLayers.add(
                                layer.copy(
                                    imageFilePath = savedPath,
                                    sampleDrawableRes = null,
                                    offsetX = 0f,
                                    offsetY = 0f,
                                    scale = 1f,
                                    maskStrokes = remappedMaskStrokes
                                )
                            )
                        } else {
                            updatedLayers.add(layer.copy(maskStrokes = remappedMaskStrokes))
                        }
                    }
                    LayerKind.PAINT -> {
                        val remappedStrokes = layer.strokes.map { stroke ->
                            stroke.copy(
                                points = stroke.points.map { pt ->
                                    NormalizedPoint(
                                        x = (pt.x - crop.left) / crop.width,
                                        y = (pt.y - crop.top) / crop.height
                                    )
                                }
                            )
                        }
                        updatedLayers.add(
                            layer.copy(
                                strokes = remappedStrokes,
                                maskStrokes = remappedMaskStrokes
                            )
                        )
                    }
                    LayerKind.TEXT -> {
                        val nx = (layer.offsetX + 0.5f - crop.left) / crop.width - 0.5f
                        val ny = (layer.offsetY + 0.5f - crop.top) / crop.height - 0.5f
                        updatedLayers.add(
                            layer.copy(
                                offsetX = nx,
                                offsetY = ny,
                                maskStrokes = remappedMaskStrokes
                            )
                        )
                    }
                    LayerKind.ADJUSTMENT -> updatedLayers.add(layer)
                }
            }

            undoStack.addLast(doc)
            if (undoStack.size > 25) undoStack.removeFirst()
            redoStack.clear()

            val croppedDoc = doc.copy(
                widthPx = newWidth,
                heightPx = newHeight,
                layers = updatedLayers,
                updatedAt = System.currentTimeMillis()
            )
            repository.saveProject(croppedDoc)

            _editorState.update {
                it.copy(
                    document = croppedDoc,
                    layerBitmaps = updatedBitmaps,
                    cropRect = NormalizedRect.Full,
                    activeTool = EditorTool.MOVE,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = false,
                    tooltipText = "Lienzo recortado (${newWidth} × ${newHeight} px)"
                )
            }
            scheduleTooltipClear(2000L)
        }
    }

    // --- Selección Tool ---
    fun updateSelectionRect(rect: NormalizedRect?) {
        _editorState.update {
            it.copy(
                selectionRect = rect?.sanitized(),
                tooltipText = if (rect != null) "Área seleccionada (pincel limitado)" else null
            )
        }
        if (rect != null) scheduleTooltipClear(1800L)
    }

    fun cropToSelection() {
        val sel = _editorState.value.selectionRect ?: return
        _editorState.update { it.copy(cropRect = sel, selectionRect = null) }
        applyCrop()
    }

    // --- Undo / Redo ---
    fun undo() {
        val current = _editorState.value.document ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(current)
        applyRestoredDocument(prev)
    }

    fun redo() {
        val current = _editorState.value.document ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(current)
        applyRestoredDocument(next)
    }

    private fun applyRestoredDocument(restored: ProjectDocument) {
        viewModelScope.launch {
            val bitmaps = loadAllLayerBitmaps(restored)
            repository.saveProject(restored)
            val adj = restored.layers.firstOrNull { it.kind == LayerKind.ADJUSTMENT }?.adjustments
                ?: AdjustmentValues()
            val selShadow = restored.selectedLayer?.dropShadow ?: DropShadowEffect()
            _editorState.update {
                it.copy(
                    document = restored,
                    layerBitmaps = bitmaps,
                    draftAdjustments = adj,
                    draftDropShadow = selShadow,
                    isEditingMask = it.isEditingMask && (restored.selectedLayer?.hasMask == true),
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            }
        }
    }

    private fun commitDocumentChange(transform: (ProjectDocument) -> ProjectDocument) {
        val current = _editorState.value.document ?: return
        val next = transform(current).copy(updatedAt = System.currentTimeMillis())
        if (next == current) return

        undoStack.addLast(current)
        if (undoStack.size > 25) undoStack.removeFirst()
        redoStack.clear()

        _editorState.update {
            it.copy(
                document = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        viewModelScope.launch { repository.saveProject(next) }
    }

    // --- Export ---
    fun exportProject(asPng: Boolean) {
        val state = _editorState.value
        val doc = state.document ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isExporting = true) }
            val ctx = getApplication<Application>()
            val composite = ImageCompositor.renderCompositeBitmap(
                context = ctx,
                document = doc,
                layerBitmaps = state.layerBitmaps,
                customBrushBitmaps = state.customBrushBitmaps
            )
            val result = ImageCompositor.exportBitmap(
                context = ctx,
                bitmap = composite,
                projectName = doc.name,
                asPng = asPng
            )
            composite.recycle()
            _editorState.update {
                it.copy(
                    isExporting = false,
                    exportResult = result,
                    snackbarMessage = if (result.galleryUri != null) {
                        "Guardado en Imágenes/Capa Studio"
                    } else {
                        "Imagen lista para compartir"
                    }
                )
            }
        }
    }

    fun dismissExportResult() {
        _editorState.update { it.copy(exportResult = null) }
    }

    fun clearSnackbar() {
        _editorState.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(message: String) {
        _editorState.update { it.copy(snackbarMessage = message) }
    }

    private fun scheduleTooltipClear(delayMs: Long) {
        tooltipClearJob?.cancel()
        tooltipClearJob = viewModelScope.launch {
            delay(delayMs)
            _editorState.update { it.copy(tooltipText = null) }
        }
    }

    private fun formatSigned(value: Int): String =
        if (value > 0) "+$value" else value.toString()
}
