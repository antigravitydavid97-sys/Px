package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.example.model.CustomBrushPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.min

/**
 * Decodes Adobe Photoshop (.abr) brush files (v1/v2 and v6+ 8BIM 'samp' sections)
 * as well as standalone PNG/JPG brush tip images into alpha-mask Bitmaps.
 */
object AbrBrushParser {

    suspend fun importBrushFile(
        context: Context,
        uri: Uri,
        displayNameHint: String
    ): List<Pair<CustomBrushPreset, Bitmap>> = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext emptyList()

        val extractedBitmaps = mutableListOf<Bitmap>()

        // 1. Try decoding as Photoshop .ABR binary
        if (rawBytes.size >= 4) {
            val abrBitmaps = parseAbrBytes(rawBytes, maxBrushes = 12)
            extractedBitmaps.addAll(abrBitmaps)
        }

        // 2. Fallback: if user picked a PNG/JPG brush tip stamp
        if (extractedBitmaps.isEmpty()) {
            val img = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            if (img != null) {
                extractedBitmaps.add(convertImageToAlphaStamp(img))
                img.recycle()
            }
        }

        if (extractedBitmaps.isEmpty()) return@withContext emptyList()

        val brushDir = File(context.filesDir, "brushes").apply { mkdirs() }
        val cleanBase = displayNameHint
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            .ifBlank { "Pincel_PS" }

        extractedBitmaps.mapIndexed { idx, bmp ->
            val id = "abr_${UUID.randomUUID().toString().take(8)}"
            val outFile = File(brushDir, "$id.png")
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val label = if (extractedBitmaps.size == 1) cleanBase else "${cleanBase}_${idx + 1}"
            CustomBrushPreset(
                id = id,
                name = label,
                filePath = outFile.absolutePath
            ) to bmp
        }
    }

    fun loadSavedCustomBrushes(context: Context): List<Pair<CustomBrushPreset, Bitmap>> {
        val brushDir = File(context.filesDir, "brushes")
        if (!brushDir.exists()) return emptyList()
        return brushDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
            ?.sortedBy { it.lastModified() }
            ?.mapNotNull { file ->
                val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return@mapNotNull null
                val preset = CustomBrushPreset(
                    id = file.nameWithoutExtension,
                    name = "PS ${file.nameWithoutExtension.takeLast(4)}",
                    filePath = file.absolutePath
                )
                preset to bmp
            } ?: emptyList()
    }

    private fun parseAbrBytes(bytes: ByteArray, maxBrushes: Int): List<Bitmap> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        if (buf.remaining() < 4) return emptyList()
        val version = buf.short.toInt() and 0xFFFF
        val second = buf.short.toInt() and 0xFFFF

        return when {
            version == 1 || version == 2 -> parseAbrV1V2(buf, version, second, maxBrushes)
            version >= 6 -> parseAbrV6Plus(bytes, maxBrushes)
            else -> emptyList()
        }
    }

    private fun parseAbrV1V2(
        buf: ByteBuffer,
        version: Int,
        count: Int,
        maxBrushes: Int
    ): List<Bitmap> {
        val results = mutableListOf<Bitmap>()
        val safeCount = count.coerceIn(0, 64)
        for (i in 0 until safeCount) {
            if (results.size >= maxBrushes || buf.remaining() < 6) break
            val type = buf.short.toInt() and 0xFFFF
            val size = buf.int
            if (size <= 0 || size > buf.remaining()) break
            val endPos = buf.position() + size

            if (type == 2 && buf.remaining() >= 24) {
                // Sampled brush
                val skipHeader = if (version == 1) 14 else 18
                if (buf.remaining() >= skipHeader + 18) {
                    buf.position(buf.position() + skipHeader)
                    val top = buf.int
                    val left = buf.int
                    val bottom = buf.int
                    val right = buf.int
                    val depth = buf.short.toInt() and 0xFFFF
                    val compression = buf.get().toInt() and 0xFF
                    val w = right - left
                    val h = bottom - top
                    if (w in 1..2048 && h in 1..2048 && (depth == 8 || depth == 16)) {
                        decodeSampledTip(buf, endPos, w, h, depth, compression)?.let {
                            results.add(it)
                        }
                    }
                }
            }
            buf.position(endPos)
        }
        return results
    }

    private fun parseAbrV6Plus(bytes: ByteArray, maxBrushes: Int): List<Bitmap> {
        val results = mutableListOf<Bitmap>()
        var pos = 4 // skip version(2) + subversion(2)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)

        while (pos + 12 <= bytes.size && results.size < maxBrushes) {
            // Check 8BIM signature
            if (bytes[pos] == '8'.code.toByte() &&
                bytes[pos + 1] == 'B'.code.toByte() &&
                bytes[pos + 2] == 'I'.code.toByte() &&
                bytes[pos + 3] == 'M'.code.toByte()
            ) {
                val tag = String(bytes, pos + 4, 4, Charsets.US_ASCII)
                val sectionSize = buf.getInt(pos + 8)
                val sectionStart = pos + 12
                if (sectionSize < 0 || sectionStart + sectionSize > bytes.size) break
                val sectionEnd = sectionStart + sectionSize

                if (tag == "samp") {
                    var sPos = sectionStart
                    while (sPos + 4 <= sectionEnd && results.size < maxBrushes) {
                        val brushLen = buf.getInt(sPos)
                        sPos += 4
                        if (brushLen <= 0 || sPos + brushLen > sectionEnd) break
                        val brushEnd = sPos + brushLen
                        // Padded to 4-byte boundary in ABR v6+
                        val paddedNext = sPos + ((brushLen + 3) and 3.inv())

                        parseV6SampledEntry(bytes, sPos, brushEnd)?.let {
                            results.add(it)
                        }
                        sPos = min(paddedNext, sectionEnd)
                    }
                }
                pos = sectionEnd
            } else {
                pos++
            }
        }
        return results
    }

    private fun parseV6SampledEntry(bytes: ByteArray, start: Int, end: Int): Bitmap? {
        // ABR v6+ sampled brush header:
        // tag string / Pascal or fixed 37-byte header + bounds(16) + depth(2) + compression(1)
        // Subversion 1 uses ~47 byte prefix, Subversion 2 uses ~301 byte prefix before bounds,
        // or we can locate valid bounds + depth(8/16) + compression(0/1) reliably.
        val buf = ByteBuffer.wrap(bytes, start, end - start).order(ByteOrder.BIG_ENDIAN)
        val candidateOffsets = listOf(47, 301, 264, 37)
        for (offset in candidateOffsets) {
            if (start + offset + 19 >= end) continue
            buf.position(start + offset)
            val top = buf.int
            val left = buf.int
            val bottom = buf.int
            val right = buf.int
            val depth = buf.short.toInt() and 0xFFFF
            val compression = buf.get().toInt() and 0xFF
            val w = right - left
            val h = bottom - top
            if (w in 4..2048 && h in 4..2048 && (depth == 8 || depth == 16) && (compression == 0 || compression == 1)) {
                val bmp = decodeSampledTip(buf, end, w, h, depth, compression)
                if (bmp != null) return bmp
            }
        }
        return null
    }

    private fun decodeSampledTip(
        buf: ByteBuffer,
        limitPos: Int,
        w: Int,
        h: Int,
        depth: Int,
        compression: Int
    ): Bitmap? {
        val bytesPerPixel = if (depth == 16) 2 else 1
        val expectedRowBytes = w * bytesPerPixel
        val alphaData = ByteArray(w * h)

        if (compression == 0) {
            val needed = expectedRowBytes * h
            if (buf.position() + needed > limitPos) return null
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val sample = buf.get().toInt() and 0xFF
                    if (bytesPerPixel == 2) buf.get()
                    alphaData[y * w + x] = sample.toByte()
                }
            }
        } else if (compression == 1) {
            // PackBits RLE: first h*2 bytes are row byte-counts (big-endian uint16)
            if (buf.position() + h * 2 > limitPos) return null
            val rowLengths = IntArray(h) { buf.short.toInt() and 0xFFFF }
            for (y in 0 until h) {
                val rLen = rowLengths[y]
                if (buf.position() + rLen > limitPos) return null
                val rowCompressed = ByteArray(rLen)
                buf.get(rowCompressed)
                val decodedRow = decodePackBits(rowCompressed, expectedRowBytes)
                for (x in 0 until w) {
                    val idx = x * bytesPerPixel
                    alphaData[y * w + x] = if (idx < decodedRow.size) decodedRow[idx] else 0
                }
            }
        } else {
            return null
        }

        // Convert grayscale alpha mask into white-tinted ARGB bitmap normalized to max 160px
        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h) { i ->
            val a = alphaData[i].toInt() and 0xFF
            Color.argb(a, 255, 255, 255)
        }
        raw.setPixels(pixels, 0, w, 0, 0, w, h)
        return normalizeTipSize(raw).also { if (it !== raw) raw.recycle() }
    }

    private fun decodePackBits(src: ByteArray, expectedLen: Int): ByteArray {
        val out = ByteArrayOutputStream(expectedLen)
        var i = 0
        while (i < src.size && out.size() < expectedLen) {
            val n = src[i++].toInt()
            when {
                n in 0..127 -> {
                    val count = n + 1
                    val avail = min(count, src.size - i)
                    if (avail > 0) out.write(src, i, avail)
                    i += avail
                }
                n in -127..-1 -> {
                    if (i >= src.size) break
                    val count = -n + 1
                    val value = src[i++].toInt() and 0xFF
                    repeat(count) { if (out.size() < expectedLen) out.write(value) }
                }
                else -> Unit // -128 is no-op
            }
        }
        return out.toByteArray()
    }

    private fun convertImageToAlphaStamp(source: Bitmap): Bitmap {
        val norm = normalizeTipSize(source)
        val w = norm.width
        val h = norm.height
        val pixels = IntArray(w * h)
        norm.getPixels(pixels, 0, w, 0, 0, w, h)
        val hasTransparency = pixels.any { Color.alpha(it) < 250 }
        for (i in pixels.indices) {
            val p = pixels[i]
            val alpha = if (hasTransparency) {
                Color.alpha(p)
            } else {
                // Dark brush silhouette on white background -> invert luminance to alpha
                val lum = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p))
                (255f - lum).toInt().coerceIn(0, 255)
            }
            pixels[i] = Color.argb(alpha, 255, 255, 255)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (norm !== source) norm.recycle()
        return out
    }

    private fun normalizeTipSize(bmp: Bitmap): Bitmap {
        val maxSide = 160f
        val curMax = maxOf(bmp.width, bmp.height).toFloat()
        if (curMax <= maxSide) return bmp
        val scale = maxSide / curMax
        val nw = (bmp.width * scale).toInt().coerceAtLeast(8)
        val nh = (bmp.height * scale).toInt().coerceAtLeast(8)
        return Bitmap.createScaledBitmap(bmp, nw, nh, true)
    }
}
