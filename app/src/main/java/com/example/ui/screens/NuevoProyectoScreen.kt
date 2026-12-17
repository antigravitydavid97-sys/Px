package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CanvasBackgroundType
import com.example.model.CanvasOrientation
import com.example.model.CanvasPreset
import com.example.model.ProjectDocument
import com.example.ui.NewProjectUiState
import com.example.ui.StartingSource
import com.example.ui.components.CheckerboardBox
import com.example.ui.components.CustomColorPickerDialog
import com.example.ui.components.RainbowRingSwatch
import com.example.ui.components.StudioHelpDialog
import com.example.ui.theme.LocalStudioColors

@Composable
fun NuevoProyectoScreen(
    uiState: NewProjectUiState,
    recentProjects: List<ProjectDocument>,
    onCloseToSample: () -> Unit,
    onOpenSampleProject: () -> Unit,
    onOpenRecentProject: (ProjectDocument) -> Unit,
    onNameChange: (String) -> Unit,
    onSelectSource: (StartingSource) -> Unit,
    onPhotoPicked: (android.net.Uri) -> Unit,
    onSelectPreset: (CanvasPreset) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onSelectOrientation: (CanvasOrientation) -> Unit,
    onSelectDpi: (Int) -> Unit,
    onSelectBackground: (CanvasBackgroundType) -> Unit,
    onSelectCustomColor: (Color) -> Unit,
    onCreateProject: () -> Unit
) {
    val studio = LocalStudioColors.current
    val nameFocusRequester = remember { FocusRequester() }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showDpiMenu by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoPicked(uri)
        }
    }

    if (showHelpDialog) {
        StudioHelpDialog(onDismiss = { showHelpDialog = false })
    }

    if (showColorPicker) {
        CustomColorPickerDialog(
            initialColor = uiState.customBackgroundColor,
            onDismiss = { showColorPicker = false },
            onConfirm = { picked ->
                onSelectCustomColor(picked)
                showColorPicker = false
            }
        )
    }

    Scaffold(
        containerColor = studio.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onCloseToSample,
                    color = Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("close_new_project_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.action_close),
                            tint = studio.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_close),
                            style = MaterialTheme.typography.bodyLarge,
                            color = studio.textPrimary
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.title_new_project),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = studio.textPrimary
                )

                IconButton(
                    onClick = { showHelpDialog = true },
                    modifier = Modifier.testTag("help_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = stringResource(R.string.cd_help),
                        tint = studio.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(studio.background)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = onCreateProject,
                    enabled = !uiState.isCreating,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studio.accentBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_project_button")
                ) {
                    if (uiState.isCreating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.cta_create_project),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                            color = Color.White
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Quick shortcut to preloaded sample project + recent local drafts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenSampleProject,
                        shape = RoundedCornerShape(20.dp),
                        color = studio.importCardTint,
                        border = BorderStroke(1.dp, studio.accentBlue.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sample_project_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(studio.accentBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Cs",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = stringResource(R.string.shortcut_sample_project),
                                style = MaterialTheme.typography.labelMedium,
                                color = studio.textPrimary
                            )
                        }
                    }

                    recentProjects
                        .filter { it.id != "sample_proyecto_01" }
                        .take(4)
                        .forEach { proj ->
                            Surface(
                                onClick = { onOpenRecentProject(proj) },
                                shape = RoundedCornerShape(20.dp),
                                color = studio.surface,
                                border = BorderStroke(1.dp, studio.border),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = proj.displayFileName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = studio.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                }

                // Project Name Field
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.label_project_name),
                        style = MaterialTheme.typography.bodySmall,
                        color = studio.textSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = studio.surface,
                        border = BorderStroke(1.dp, studio.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = uiState.projectName,
                                onValueChange = onNameChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = studio.textPrimary
                                ),
                                cursorBrush = SolidColor(studio.accentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(nameFocusRequester)
                                    .testTag("project_name_input")
                            )
                            IconButton(
                                onClick = { nameFocusRequester.requestFocus() },
                                modifier = Modifier.testTag("edit_project_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_project_name),
                                    tint = studio.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Starting Source Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val importSelected = uiState.startingSource == StartingSource.IMPORT_PHOTO
                    Surface(
                        onClick = {
                            onSelectSource(StartingSource.IMPORT_PHOTO)
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = if (importSelected) 1.5.dp else 1.dp,
                            color = if (importSelected) studio.accentBlue else studio.violetGlow.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_photo_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            studio.importCardTint,
                                            studio.surface
                                        )
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    tint = studio.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (uiState.importedPhotoUri != null) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Foto seleccionada",
                                        tint = studio.accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.source_import_photo),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = studio.textPrimary
                                )
                                Text(
                                    text = if (uiState.importedPhotoUri != null) {
                                        "Foto lista ✓"
                                    } else {
                                        stringResource(R.string.source_import_photo_sub)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.importedPhotoUri != null) studio.accentBlue else studio.textSecondary
                                )
                            }
                        }
                    }

                    val blankSelected = uiState.startingSource == StartingSource.BLANK_CANVAS
                    Surface(
                        onClick = { onSelectSource(StartingSource.BLANK_CANVAS) },
                        shape = RoundedCornerShape(14.dp),
                        color = studio.surface,
                        border = BorderStroke(
                            width = if (blankSelected) 1.5.dp else 1.dp,
                            color = if (blankSelected) studio.accentBlue else studio.border
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("blank_canvas_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddBox,
                                contentDescription = null,
                                tint = studio.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.source_blank_canvas),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = studio.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.source_blank_canvas_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = studio.textSecondary
                                )
                            }
                        }
                    }
                }

                // Quick Sizes 2x2 Grid
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.section_quick_sizes),
                            style = MaterialTheme.typography.titleSmall,
                            color = studio.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.sublabel_quick_sizes),
                            style = MaterialTheme.typography.bodySmall,
                            color = studio.textSecondary
                        )
                    }

                    val presets = CanvasPreset.entries
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PresetCard(
                                preset = presets[0],
                                selected = uiState.selectedPreset == presets[0],
                                onClick = { onSelectPreset(presets[0]) },
                                modifier = Modifier.weight(1f)
                            )
                            PresetCard(
                                preset = presets[1],
                                selected = uiState.selectedPreset == presets[1],
                                onClick = { onSelectPreset(presets[1]) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PresetCard(
                                preset = presets[2],
                                selected = uiState.selectedPreset == presets[2],
                                onClick = { onSelectPreset(presets[2]) },
                                modifier = Modifier.weight(1f)
                            )
                            PresetCard(
                                preset = presets[3],
                                selected = uiState.selectedPreset == presets[3],
                                onClick = { onSelectPreset(presets[3]) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Custom Size 4-Column Row
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.section_custom_size),
                            style = MaterialTheme.typography.titleSmall,
                            color = studio.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.sublabel_custom_size),
                            style = MaterialTheme.typography.bodySmall,
                            color = studio.textSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        DimensionField(
                            label = stringResource(R.string.label_width),
                            value = uiState.widthText,
                            onValueChange = onWidthChange,
                            modifier = Modifier.weight(1.1f),
                            testTag = "custom_width_input"
                        )
                        DimensionField(
                            label = stringResource(R.string.label_height),
                            value = uiState.heightText,
                            onValueChange = onHeightChange,
                            modifier = Modifier.weight(1.1f),
                            testTag = "custom_height_input"
                        )

                        // Orientation toggles
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_orientation),
                                style = MaterialTheme.typography.bodySmall,
                                color = studio.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OrientationToggle(
                                    isPortrait = true,
                                    selected = uiState.orientation == CanvasOrientation.PORTRAIT,
                                    contentDescription = stringResource(R.string.cd_orientation_portrait),
                                    onClick = { onSelectOrientation(CanvasOrientation.PORTRAIT) },
                                    testTag = "orientation_portrait"
                                )
                                OrientationToggle(
                                    isPortrait = false,
                                    selected = uiState.orientation == CanvasOrientation.LANDSCAPE,
                                    contentDescription = stringResource(R.string.cd_orientation_landscape),
                                    onClick = { onSelectOrientation(CanvasOrientation.LANDSCAPE) },
                                    testTag = "orientation_landscape"
                                )
                            }
                        }

                        // Resolution dropdown
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_resolution),
                                style = MaterialTheme.typography.bodySmall,
                                color = studio.textSecondary
                            )
                            Box {
                                Surface(
                                    onClick = { showDpiMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = studio.surface,
                                    border = BorderStroke(1.dp, studio.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("resolution_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${uiState.dpi} ppi",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = studio.textPrimary,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = studio.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showDpiMenu,
                                    onDismissRequest = { showDpiMenu = false },
                                    containerColor = studio.elevated
                                ) {
                                    listOf(72, 150, 300).forEach { dpiOption ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "$dpiOption ppi",
                                                    color = studio.textPrimary
                                                )
                                            },
                                            onClick = {
                                                onSelectDpi(dpiOption)
                                                showDpiMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Canvas Background 4-Card Row
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.section_canvas_bg),
                            style = MaterialTheme.typography.titleSmall,
                            color = studio.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.sublabel_canvas_bg),
                            style = MaterialTheme.typography.bodySmall,
                            color = studio.textSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BackgroundOptionCard(
                            type = CanvasBackgroundType.TRANSPARENT,
                            selected = uiState.backgroundType == CanvasBackgroundType.TRANSPARENT,
                            customColor = uiState.customBackgroundColor,
                            onClick = { onSelectBackground(CanvasBackgroundType.TRANSPARENT) },
                            modifier = Modifier.weight(1f)
                        )
                        BackgroundOptionCard(
                            type = CanvasBackgroundType.WHITE,
                            selected = uiState.backgroundType == CanvasBackgroundType.WHITE,
                            customColor = uiState.customBackgroundColor,
                            onClick = { onSelectBackground(CanvasBackgroundType.WHITE) },
                            modifier = Modifier.weight(1f)
                        )
                        BackgroundOptionCard(
                            type = CanvasBackgroundType.BLACK,
                            selected = uiState.backgroundType == CanvasBackgroundType.BLACK,
                            customColor = uiState.customBackgroundColor,
                            onClick = { onSelectBackground(CanvasBackgroundType.BLACK) },
                            modifier = Modifier.weight(1f)
                        )
                        BackgroundOptionCard(
                            type = CanvasBackgroundType.CUSTOM,
                            selected = uiState.backgroundType == CanvasBackgroundType.CUSTOM,
                            customColor = uiState.customBackgroundColor,
                            onClick = {
                                onSelectBackground(CanvasBackgroundType.CUSTOM)
                                showColorPicker = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = studio.danger
                    )
                }

                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: CanvasPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) studio.importCardTint else studio.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) studio.accentBlue else studio.border
        ),
        modifier = modifier.testTag("preset_${preset.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AspectRatioOutlineIcon(
                    preset = preset,
                    tint = if (selected) studio.textPrimary else studio.textSecondary
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = preset.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = studio.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${preset.ratioLabel} • ${preset.defaultWidth} × ${preset.defaultHeight} px",
                        style = MaterialTheme.typography.labelSmall,
                        color = studio.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(studio.accentBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AspectRatioOutlineIcon(
    preset: CanvasPreset,
    tint: Color
) {
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val (w, h) = when (preset) {
                CanvasPreset.STORY_REEL -> size.width * 0.54f to size.height * 0.90f
                CanvasPreset.POST_SQUARE -> size.width * 0.78f to size.height * 0.78f
                CanvasPreset.PORTRAIT -> size.width * 0.68f to size.height * 0.86f
                CanvasPreset.LANDSCAPE -> size.width * 0.92f to size.height * 0.56f
            }
            val left = (size.width - w) / 2f
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = tint,
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(w, h),
                cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }
}

@Composable
private fun DimensionField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val studio = LocalStudioColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = studio.textSecondary
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = studio.surface,
            border = BorderStroke(1.dp, studio.border),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = studio.textPrimary),
                    cursorBrush = SolidColor(studio.accentBlue),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(testTag)
                )
                Text(
                    text = "px",
                    style = MaterialTheme.typography.bodySmall,
                    color = studio.textSecondary
                )
            }
        }
    }
}

@Composable
private fun OrientationToggle(
    isPortrait: Boolean,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    val studio = LocalStudioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) studio.importCardTint else studio.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) studio.accentBlue else studio.border
        ),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(20.dp)) {
                val w = if (isPortrait) size.width * 0.56f else size.width * 0.90f
                val h = if (isPortrait) size.height * 0.90f else size.height * 0.56f
                val left = (size.width - w) / 2f
                val top = (size.height - h) / 2f
                drawRoundRect(
                    color = if (selected) studio.accentBlue else studio.textSecondary,
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(w, h),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun BackgroundOptionCard(
    type: CanvasBackgroundType,
    selected: Boolean,
    customColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) studio.importCardTint else studio.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) studio.accentBlue else studio.border
        ),
        modifier = modifier.testTag("bg_option_${type.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (type) {
                CanvasBackgroundType.TRANSPARENT -> {
                    CheckerboardBox(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .border(0.75.dp, studio.border, RoundedCornerShape(5.dp)),
                        cellSize = 5.5.dp
                    )
                }
                CanvasBackgroundType.WHITE -> {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.White)
                    )
                }
                CanvasBackgroundType.BLACK -> {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF0A0A0C))
                            .border(1.dp, studio.border, RoundedCornerShape(5.dp))
                    )
                }
                CanvasBackgroundType.CUSTOM -> {
                    Box(contentAlignment = Alignment.Center) {
                        RainbowRingSwatch(modifier = Modifier.size(22.dp))
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(customColor)
                            )
                        }
                    }
                }
            }
            Text(
                text = type.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (selected) studio.textPrimary else studio.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
