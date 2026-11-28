package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.data.model.PhotoEntry
import com.example.data.model.PuzzlePack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class PuzzlePackDownloader(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun downloadPack(
        pack: PuzzlePack,
        onProgress: (Float) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = File(context.filesDir, "puzzle_packs")
            val packDir = File(root, pack.packId)
            if (!packDir.exists()) packDir.mkdirs()

            val metaFile = File(root, "downloaded_entries.json")
            val existingEntries = if (metaFile.exists()) {
                runCatching { json.decodeFromString<List<PhotoEntry>>(metaFile.readText()) }
                    .getOrElse { emptyList() }
                    .toMutableList()
            } else {
                mutableListOf()
            }

            val total = pack.photos.size.coerceAtLeast(1)
            var savedCount = 0

            pack.photos.forEachIndexed { index, packPhoto ->
                val relPath = "puzzle_packs/${pack.packId}/${packPhoto.id}.jpg"
                val destFile = File(context.filesDir, relPath)
                var width = 1440
                var height = 960
                var saliency: List<Int> = List(24 * 16) { 128 }

                if (!destFile.exists() || destFile.length() < 10_000L) {
                    val req = Request.Builder()
                        .url(packPhoto.url)
                        .header("User-Agent", "FindTheDifferenceAndroid/1.0")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code} while downloading ${packPhoto.id}")
                        }
                        val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty photo body")
                        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            ?: throw IllegalStateException("Invalid image data for ${packPhoto.id}")

                        val scaled = if (decoded.width > 1440) {
                            val ratio = 1440f / decoded.width.toFloat()
                            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
                            Bitmap.createScaledBitmap(decoded, 1440, targetH, true).also {
                                if (it !== decoded) decoded.recycle()
                            }
                        } else {
                            decoded
                        }

                        width = scaled.width
                        height = scaled.height
                        saliency = computeSaliencyGrid(scaled)

                        FileOutputStream(destFile).use { fos ->
                            scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                        }
                        scaled.recycle()
                    }
                } else {
                    val bm = BitmapFactory.decodeFile(destFile.absolutePath)
                    if (bm != null) {
                        width = bm.width
                        height = bm.height
                        saliency = computeSaliencyGrid(bm)
                        bm.recycle()
                    }
                }

                existingEntries.removeAll { it.id == packPhoto.id }
                existingEntries.add(
                    PhotoEntry(
                        id = packPhoto.id,
                        assetPath = relPath,
                        title = packPhoto.title,
                        category = packPhoto.category,
                        artist = packPhoto.artist,
                        license = packPhoto.license,
                        sourceUrl = packPhoto.url,
                        width = width,
                        height = height,
                        saliency = saliency
                    )
                )
                savedCount++
                onProgress((index + 1).toFloat() / total.toFloat())
            }

            metaFile.writeText(json.encodeToString(existingEntries))
            savedCount
        }
    }

    private fun computeSaliencyGrid(bitmap: Bitmap): List<Int> {
        val cols = 24
        val rows = 16
        val thumb = Bitmap.createScaledBitmap(bitmap, cols * 4, rows * 4, true)
        val tw = thumb.width
        val th = thumb.height
        val pixels = IntArray(tw * th)
        thumb.getPixels(pixels, 0, tw, 0, 0, tw, th)
        if (thumb !== bitmap) thumb.recycle()

        val result = MutableList(cols * rows) { 0 }
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                var energy = 0
                var count = 0
                for (py in r * 4 until (r + 1) * 4) {
                    for (px in c * 4 until (c + 1) * 4) {
                        val cur = pixels[py * tw + px]
                        val right = pixels[py * tw + (px + 1).coerceAtMost(tw - 1)]
                        val down = pixels[(py + 1).coerceAtMost(th - 1) * tw + px]
                        val g1 = abs(Color.red(cur) - Color.red(right)) +
                            abs(Color.green(cur) - Color.green(right)) +
                            abs(Color.blue(cur) - Color.blue(right))
                        val g2 = abs(Color.red(cur) - Color.red(down)) +
                            abs(Color.green(cur) - Color.green(down)) +
                            abs(Color.blue(cur) - Color.blue(down))
                        energy += (g1 + g2)
                        count++
                    }
                }
                result[r * cols + c] = (energy / count.coerceAtLeast(1)).coerceIn(0, 255)
            }
        }
        return result
    }
}
