package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.R
import com.example.engine.ImageCompositor
import com.example.model.AdjustmentValues
import com.example.model.BrushStroke
import com.example.model.CanvasBackgroundType
import com.example.model.DropShadowEffect
import com.example.model.EditorLayer
import com.example.model.LayerKind
import com.example.model.NormalizedPoint
import com.example.model.NormalizedRect
import com.example.model.ProjectDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val dpi: Int,
    val backgroundType: String,
    val customBackgroundColorArgb: Int,
    val serializedLayersJson: String,
    val selectedLayerId: String,
    val updatedAt: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class CapaStudioDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var INSTANCE: CapaStudioDatabase? = null

        fun getInstance(context: Context): CapaStudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CapaStudioDatabase::class.java,
                    "capa_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class ProjectRepository(
    private val context: Context,
    private val dao: ProjectDao
) {
    val recentProjects: Flow<List<ProjectDocument>> = dao.observeProjects().map { list ->
        list.map { it.toDocument() }
    }

    suspend fun ensureSampleProjectExists(): ProjectDocument = withContext(Dispatchers.IO) {
        val existing = dao.getById(SAMPLE_PROJECT_ID)
        if (existing != null) {
            return@withContext existing.toDocument()
        }
        val sample = createSampleMountainProject()
        dao.upsert(sample.toEntity())
        sample
    }

    suspend fun saveProject(document: ProjectDocument) = withContext(Dispatchers.IO) {
        dao.upsert(document.toEntity())
    }

    suspend fun deleteProject(id: String) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
        val dir = File(context.filesDir, "projects/$id")
        if (dir.exists()) dir.deleteRecursively()
    }

    suspend fun createBlankProject(
        name: String,
        widthPx: Int,
        heightPx: Int,
        dpi: Int,
        backgroundType: CanvasBackgroundType,
        customColorArgb: Int
    ): ProjectDocument = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val paintId = "layer_paint_$id"
        val adjId = "layer_adj_$id"
        val bgId = "layer_bg_$id"
        val doc = ProjectDocument(
            id = id,
            name = name.ifBlank { "Proyecto_02" },
            widthPx = widthPx.coerceIn(100, 4096),
            heightPx = heightPx.coerceIn(100, 4096),
            dpi = dpi,
            backgroundType = backgroundType,
            customBackgroundColorArgb = customColorArgb,
            layers = listOf(
                EditorLayer(
                    id = paintId,
                    name = "Capa de Dibujo",
                    kind = LayerKind.PAINT,
                    opacity = 1f
                ),
                EditorLayer(
                    id = adjId,
                    name = "Capa de Ajuste",
                    kind = LayerKind.ADJUSTMENT,
                    opacity = 1f
                ),
                EditorLayer(
                    id = bgId,
                    name = "Fondo",
                    kind = LayerKind.BACKGROUND,
                    locked = true,
                    opacity = 1f
                )
            ),
            selectedLayerId = paintId
        )
        dao.upsert(doc.toEntity())
        doc
    }

    suspend fun createImportedPhotoProject(
        name: String,
        uri: Uri,
        targetWidthPx: Int,
        targetHeightPx: Int,
        dpi: Int,
        backgroundType: CanvasBackgroundType,
        customColorArgb: Int
    ): ProjectDocument? = withContext(Dispatchers.IO) {
        val bitmap = ImageCompositor.decodeBitmapFromUri(context, uri, maxDimension = 1800)
            ?: return@withContext null

        val id = UUID.randomUUID().toString()
        val savedPath = saveBitmapToProjectStorage(id, "source.png", bitmap)

        val finalWidth = if (targetWidthPx > 0) targetWidthPx else bitmap.width
        val finalHeight = if (targetHeightPx > 0) targetHeightPx else bitmap.height

        val adjId = "layer_adj_$id"
        val imgId = "layer_img_$id"
        val bgId = "layer_bg_$id"
        val doc = ProjectDocument(
            id = id,
            name = name.ifBlank { "Proyecto_Foto" },
            widthPx = finalWidth,
            heightPx = finalHeight,
            dpi = dpi,
            backgroundType = backgroundType,
            customBackgroundColorArgb = customColorArgb,
            layers = listOf(
                EditorLayer(
                    id = adjId,
                    name = "Capa de Ajuste",
                    kind = LayerKind.ADJUSTMENT,
                    opacity = 1f
                ),
                EditorLayer(
                    id = imgId,
                    name = "Imagen importada",
                    kind = LayerKind.IMAGE,
                    locked = false,
                    opacity = 1f,
                    scale = 1f,
                    imageFilePath = savedPath
                ),
                EditorLayer(
                    id = bgId,
                    name = "Fondo",
                    kind = LayerKind.BACKGROUND,
                    locked = true,
                    opacity = 1f
                )
            ),
            selectedLayerId = imgId
        )
        dao.upsert(doc.toEntity())
        doc
    }

    suspend fun importImageAsLayer(
        projectId: String,
        uri: Uri,
        layerIndexHint: Int
    ): Pair<EditorLayer, Bitmap>? = withContext(Dispatchers.IO) {
        val bitmap = ImageCompositor.decodeBitmapFromUri(context, uri, maxDimension = 1600)
            ?: return@withContext null
        val layerId = "img_${UUID.randomUUID().toString().take(8)}"
        val savedPath = saveBitmapToProjectStorage(projectId, "$layerId.png", bitmap)
        val layer = EditorLayer(
            id = layerId,
            name = "Imagen $layerIndexHint",
            kind = LayerKind.IMAGE,
            locked = false,
            opacity = 1f,
            scale = 0.78f,
            imageFilePath = savedPath
        )
        layer to bitmap
    }

    suspend fun saveBitmapToProjectStorage(
        projectId: String,
        fileName: String,
        bitmap: Bitmap
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "projects/$projectId")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        outFile.absolutePath
    }

    fun createSampleMountainProject(): ProjectDocument {
        return ProjectDocument(
            id = SAMPLE_PROJECT_ID,
            name = "Proyecto_01.psd",
            widthPx = 1080,
            heightPx = 1350,
            dpi = 72,
            backgroundType = CanvasBackgroundType.BLACK,
            customBackgroundColorArgb = Color(0xFF121212).toArgb(),
            layers = listOf(
                EditorLayer(
                    id = "sample_text",
                    name = "Texto",
                    kind = LayerKind.TEXT,
                    visible = true,
                    opacity = 1f,
                    offsetX = 0f,
                    offsetY = -0.34f,
                    textContent = "",
                    textSizeSp = 26f
                ),
                EditorLayer(
                    id = "sample_adjustment",
                    name = "Capa de Ajuste",
                    kind = LayerKind.ADJUSTMENT,
                    visible = true,
                    opacity = 0.85f,
                    adjustments = AdjustmentValues(
                        brightness = -5,
                        contrast = 18,
                        saturation = 24
                    )
                ),
                EditorLayer(
                    id = "sample_bg",
                    name = "Fondo",
                    kind = LayerKind.BACKGROUND,
                    visible = true,
                    locked = true,
                    opacity = 1f,
                    sampleDrawableRes = R.drawable.img_sample_mountain_1797490430029
                )
            ),
            selectedLayerId = "sample_adjustment"
        )
    }

    companion object {
        const val SAMPLE_PROJECT_ID = "sample_proyecto_01"
    }
}

private fun ProjectDocument.toEntity(): ProjectEntity {
    val array = JSONArray()
    layers.forEach { layer ->
        val obj = JSONObject().apply {
            put("id", layer.id)
            put("name", layer.name)
            put("kind", layer.kind.name)
            put("visible", layer.visible)
            put("locked", layer.locked)
            put("opacity", layer.opacity.toDouble())
            put("offsetX", layer.offsetX.toDouble())
            put("offsetY", layer.offsetY.toDouble())
            put("scale", layer.scale.toDouble())
            put("textContent", layer.textContent)
            put("textColorArgb", layer.textColorArgb)
            put("textSizeSp", layer.textSizeSp.toDouble())
            put("textBold", layer.textBold)
            put("brightness", layer.adjustments.brightness)
            put("contrast", layer.adjustments.contrast)
            put("saturation", layer.adjustments.saturation)
            put("shadowEnabled", layer.dropShadow.enabled)
            put("shadowColorArgb", layer.dropShadow.colorArgb)
            put("shadowOpacity", layer.dropShadow.opacity.toDouble())
            put("shadowBlur", layer.dropShadow.blurRadius.toDouble())
            put("shadowDistance", layer.dropShadow.distance.toDouble())
            put("shadowAngle", layer.dropShadow.angleDeg.toDouble())
            put("hasMask", layer.hasMask)
            put("maskEnabled", layer.maskEnabled)
            put("maskInverted", layer.maskInverted)
            layer.imageFilePath?.let { put("imageFilePath", it) }
            layer.sampleDrawableRes?.let { put("sampleDrawableRes", it) }

            put("strokes", strokesToJson(layer.strokes))
            put("maskStrokes", strokesToJson(layer.maskStrokes))
        }
        array.put(obj)
    }

    return ProjectEntity(
        id = id,
        name = name,
        widthPx = widthPx,
        heightPx = heightPx,
        dpi = dpi,
        backgroundType = backgroundType.name,
        customBackgroundColorArgb = customBackgroundColorArgb,
        serializedLayersJson = array.toString(),
        selectedLayerId = selectedLayerId,
        updatedAt = updatedAt
    )
}

private fun strokesToJson(strokes: List<BrushStroke>): JSONArray {
    val strokesArray = JSONArray()
    strokes.forEach { stroke ->
        val sObj = JSONObject().apply {
            put("id", stroke.id)
            put("colorArgb", stroke.colorArgb)
            put("widthNormalized", stroke.widthNormalized.toDouble())
            put("opacity", stroke.opacity.toDouble())
            put("hardness", stroke.hardness.toDouble())
            put("shape", stroke.shape.name)
            stroke.customBrushId?.let { put("customBrushId", it) }
            put("isEraser", stroke.isEraser)
            put("isMaskHide", stroke.isMaskHide)
            stroke.clipRect?.let { cr ->
                put("clipLeft", cr.left.toDouble())
                put("clipTop", cr.top.toDouble())
                put("clipRight", cr.right.toDouble())
                put("clipBottom", cr.bottom.toDouble())
            }
            val pts = JSONArray()
            stroke.points.forEach { pt ->
                pts.put(JSONObject().apply {
                    put("x", pt.x.toDouble())
                    put("y", pt.y.toDouble())
                })
            }
            put("points", pts)
        }
        strokesArray.put(sObj)
    }
    return strokesArray
}

private fun jsonToStrokes(sArr: JSONArray): List<BrushStroke> {
    val strokes = mutableListOf<BrushStroke>()
    for (j in 0 until sArr.length()) {
        val sObj = sArr.getJSONObject(j)
        val ptsArr = sObj.optJSONArray("points") ?: JSONArray()
        val pts = mutableListOf<NormalizedPoint>()
        for (k in 0 until ptsArr.length()) {
            val pObj = ptsArr.getJSONObject(k)
            pts.add(
                NormalizedPoint(
                    x = pObj.getDouble("x").toFloat(),
                    y = pObj.getDouble("y").toFloat()
                )
            )
        }
        val clipRect = if (sObj.has("clipLeft")) {
            NormalizedRect(
                left = sObj.getDouble("clipLeft").toFloat(),
                top = sObj.getDouble("clipTop").toFloat(),
                right = sObj.getDouble("clipRight").toFloat(),
                bottom = sObj.getDouble("clipBottom").toFloat()
            )
        } else null

        val shape = runCatching {
            com.example.model.BrushShape.valueOf(sObj.optString("shape", "ROUND"))
        }.getOrDefault(com.example.model.BrushShape.ROUND)

        strokes.add(
            BrushStroke(
                id = sObj.getString("id"),
                points = pts,
                colorArgb = sObj.getInt("colorArgb"),
                widthNormalized = sObj.getDouble("widthNormalized").toFloat(),
                opacity = sObj.getDouble("opacity").toFloat(),
                hardness = sObj.optDouble("hardness", 0.85).toFloat(),
                shape = shape,
                customBrushId = if (sObj.has("customBrushId")) sObj.getString("customBrushId") else null,
                isEraser = sObj.optBoolean("isEraser", false),
                isMaskHide = sObj.optBoolean("isMaskHide", false),
                clipRect = clipRect
            )
        )
    }
    return strokes
}

private fun ProjectEntity.toDocument(): ProjectDocument {
    val layers = mutableListOf<EditorLayer>()
    val array = JSONArray(serializedLayersJson)
    for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val strokes = jsonToStrokes(obj.optJSONArray("strokes") ?: JSONArray())
        val maskStrokes = jsonToStrokes(obj.optJSONArray("maskStrokes") ?: JSONArray())

        val kind = runCatching { LayerKind.valueOf(obj.getString("kind")) }
            .getOrDefault(LayerKind.BACKGROUND)

        layers.add(
            EditorLayer(
                id = obj.getString("id"),
                name = obj.getString("name"),
                kind = kind,
                visible = obj.optBoolean("visible", true),
                locked = obj.optBoolean("locked", false),
                opacity = obj.optDouble("opacity", 1.0).toFloat(),
                offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
                offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
                scale = obj.optDouble("scale", 1.0).toFloat(),
                textContent = obj.optString("textContent", ""),
                textColorArgb = obj.optInt("textColorArgb", 0xFFE5E5E7.toInt()),
                textSizeSp = obj.optDouble("textSizeSp", 28.0).toFloat(),
                textBold = obj.optBoolean("textBold", true),
                adjustments = AdjustmentValues(
                    brightness = obj.optInt("brightness", 0),
                    contrast = obj.optInt("contrast", 0),
                    saturation = obj.optInt("saturation", 0)
                ),
                dropShadow = DropShadowEffect(
                    enabled = obj.optBoolean("shadowEnabled", false),
                    colorArgb = obj.optInt("shadowColorArgb", 0xFF000000.toInt()),
                    opacity = obj.optDouble("shadowOpacity", 0.65).toFloat(),
                    blurRadius = obj.optDouble("shadowBlur", 18.0).toFloat(),
                    distance = obj.optDouble("shadowDistance", 16.0).toFloat(),
                    angleDeg = obj.optDouble("shadowAngle", 135.0).toFloat()
                ),
                strokes = strokes,
                hasMask = obj.optBoolean("hasMask", false),
                maskEnabled = obj.optBoolean("maskEnabled", true),
                maskInverted = obj.optBoolean("maskInverted", false),
                maskStrokes = maskStrokes,
                imageFilePath = if (obj.has("imageFilePath")) obj.getString("imageFilePath") else null,
                sampleDrawableRes = if (obj.has("sampleDrawableRes")) {
                    val savedRes = obj.getInt("sampleDrawableRes")
                    if (savedRes != 0) savedRes else R.drawable.img_sample_mountain_1797490430029
                } else null
            )
        )
    }

    val bgType = runCatching { CanvasBackgroundType.valueOf(backgroundType) }
        .getOrDefault(CanvasBackgroundType.TRANSPARENT)

    return ProjectDocument(
        id = id,
        name = name,
        widthPx = widthPx,
        heightPx = heightPx,
        dpi = dpi,
        backgroundType = bgType,
        customBackgroundColorArgb = customBackgroundColorArgb,
        layers = layers,
        selectedLayerId = selectedLayerId,
        updatedAt = updatedAt
    )
}
