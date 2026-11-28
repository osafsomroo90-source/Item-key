package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.model.PhotoEntry
import com.example.data.model.PuzzlePack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class PhotoCatalogLoader(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedCatalog: List<PhotoEntry>? = null

    @Volatile
    private var cachedPacks: List<PuzzlePack>? = null

    private val maxCacheKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 6L).toInt().coerceIn(8192, 32768)
    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun loadCatalog(): List<PhotoEntry> = withContext(Dispatchers.IO) {
        cachedCatalog?.let { return@withContext it }
        val baseList = runCatching {
            context.assets.open("photo_catalog.json").bufferedReader().use { reader ->
                json.decodeFromString<List<PhotoEntry>>(reader.readText())
            }
        }.getOrElse { emptyList() }

        // Merge any downloaded offline pack photos that exist on disk
        val packPhotos = loadDownloadedPackEntries()
        val combined = baseList + packPhotos
        cachedCatalog = combined
        combined
    }

    suspend fun invalidateCatalogCache() {
        cachedCatalog = null
        loadCatalog()
    }

    suspend fun loadPuzzlePacks(): List<PuzzlePack> = withContext(Dispatchers.IO) {
        cachedPacks?.let { return@withContext it }
        val packs = runCatching {
            context.assets.open("puzzle_packs.json").bufferedReader().use { reader ->
                json.decodeFromString<List<PuzzlePack>>(reader.readText())
            }
        }.getOrElse { emptyList() }
        cachedPacks = packs
        packs
    }

    private fun loadDownloadedPackEntries(): List<PhotoEntry> {
        val packsRoot = File(context.filesDir, "puzzle_packs")
        if (!packsRoot.exists()) return emptyList()
        val metaFile = File(packsRoot, "downloaded_entries.json")
        if (!metaFile.exists()) return emptyList()
        return runCatching {
            val entries = json.decodeFromString<List<PhotoEntry>>(metaFile.readText())
            entries.filter { File(context.filesDir, it.assetPath).exists() }
        }.getOrElse { emptyList() }
    }

    suspend fun loadSourceBitmap(entry: PhotoEntry, maxWidth: Int = 1440): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "${entry.id}_$maxWidth"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        val decoded = runCatching {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            if (entry.assetPath.startsWith("puzzle_packs/")) {
                val file = File(context.filesDir, entry.assetPath)
                if (!file.exists()) return@runCatching null
                BitmapFactory.decodeFile(file.absolutePath, options)
            } else {
                context.assets.open(entry.assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
            }
        }.getOrNull()

        if (decoded != null) {
            val scaled = if (decoded.width > maxWidth) {
                val ratio = maxWidth.toFloat() / decoded.width.toFloat()
                val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, maxWidth, h, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            bitmapCache.put(cacheKey, scaled)
            return@withContext scaled
        }
        null
    }

    suspend fun loadThumbnailBitmap(entry: PhotoEntry, targetWidth: Int = 480): Bitmap? =
        loadSourceBitmap(entry, maxWidth = targetWidth)

    fun clearMemoryCache() {
        bitmapCache.evictAll()
    }
}
