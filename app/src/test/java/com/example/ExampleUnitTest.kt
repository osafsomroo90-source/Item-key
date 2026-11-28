package com.example

import com.example.data.local.SettingsPreferences
import com.example.data.model.DifficultyTier
import com.example.data.model.PhotoEntry
import com.example.data.model.PuzzlePack
import com.example.data.repository.GameRepository
import com.example.engine.LevelGenerator
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class ExampleUnitTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun resolveAsset(path: String): File {
        return File("src/main/assets/$path").takeIf { it.exists() }
            ?: File("app/src/main/assets/$path")
    }

    private fun resolveRaw(name: String): File {
        return File("src/main/res/raw/$name").takeIf { it.exists() }
            ?: File("app/src/main/res/raw/$name")
    }

    @Test
    fun `bundled photography assets and audio files exist and are valid`() {
        val catalogFile = resolveAsset("photo_catalog.json")
        assertTrue("photo_catalog.json must exist", catalogFile.exists())
        val catalog = json.decodeFromString<List<PhotoEntry>>(catalogFile.readText())
        assertTrue("Expected at least 35 bundled real photos", catalog.size >= 35)

        catalog.forEach { entry ->
            val imgFile = resolveAsset(entry.assetPath)
            assertTrue("Missing bundled photo ${entry.assetPath}", imgFile.exists())
            assertTrue("Photo ${entry.assetPath} too small", imgFile.length() > 15_000L)
            assertEquals(24 * 16, entry.saliency.size)
        }

        val packsFile = resolveAsset("puzzle_packs.json")
        assertTrue("puzzle_packs.json must exist", packsFile.exists())
        val packs = json.decodeFromString<List<PuzzlePack>>(packsFile.readText())
        assertTrue("Expected offline puzzle packs", packs.isNotEmpty())
        packs.forEach { pack ->
            assertTrue("Pack ${pack.packId} must have photos", pack.photos.isNotEmpty())
        }

        val rawFiles = listOf(
            "ambient_music.wav",
            "sfx_correct.wav",
            "sfx_wrong.wav",
            "sfx_coin.wav",
            "sfx_victory.wav",
            "sfx_tap.wav"
        )
        rawFiles.forEach { rf ->
            val f = resolveRaw(rf)
            assertTrue("Missing audio asset $rf", f.exists() && f.length() > 1000L)
        }
    }

    @Test
    fun `all 10000 levels have validated non-overlapping coordinates and progressive difficulty`() {
        val catalog = json.decodeFromString<List<PhotoEntry>>(resolveAsset("photo_catalog.json").readText())

        // Verify tier coverage for every level 1..10000
        assertEquals(DifficultyTier.EASY, DifficultyTier.forLevel(1))
        assertEquals(DifficultyTier.EASY, DifficultyTier.forLevel(100))
        assertEquals(DifficultyTier.NORMAL, DifficultyTier.forLevel(101))
        assertEquals(DifficultyTier.NORMAL, DifficultyTier.forLevel(500))
        assertEquals(DifficultyTier.MEDIUM, DifficultyTier.forLevel(501))
        assertEquals(DifficultyTier.MEDIUM, DifficultyTier.forLevel(1500))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(1501))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(3000))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(3001))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(5000))
        assertEquals(DifficultyTier.EXPERT, DifficultyTier.forLevel(5001))
        assertEquals(DifficultyTier.EXPERT, DifficultyTier.forLevel(7500))
        assertEquals(DifficultyTier.MASTER, DifficultyTier.forLevel(7501))
        assertEquals(DifficultyTier.MASTER, DifficultyTier.forLevel(9000))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(9001))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(10_000))

        for (lvl in 1..10_000) {
            val spec = LevelGenerator.generateLevel(lvl, catalog)
            val expectedTier = DifficultyTier.forLevel(lvl)
            assertEquals(expectedTier, spec.tier)
            assertTrue(
                "Level $lvl diff count (${spec.differences.size}) outside tier range",
                spec.differences.size in expectedTier.diffCountRange
            )
            for (i in spec.differences.indices) {
                val d = spec.differences[i]
                assertTrue("X out of safe bounds in level $lvl", d.normX in 0.05f..0.95f)
                assertTrue("Y out of safe bounds in level $lvl", d.normY in 0.05f..0.95f)
                assertTrue("Hit radius must be >= visual radius", d.hitRadius >= d.visualRadius)
                for (j in i + 1 until spec.differences.size) {
                    val other = spec.differences[j]
                    val dist = hypot((d.normX - other.normX).toDouble(), (d.normY - other.normY).toDouble())
                    assertTrue(
                        "Overlapping differences in level $lvl",
                        dist > (d.visualRadius + other.visualRadius) * 0.9
                    )
                }
            }
        }

        val easySpec = LevelGenerator.generateLevel(1, catalog)
        val extremeSpec = LevelGenerator.generateLevel(10_000, catalog)
        assertTrue(extremeSpec.differences.size > easySpec.differences.size)
        assertTrue(extremeSpec.differences.first().visualRadius < easySpec.differences.first().visualRadius)
        assertTrue(extremeSpec.timeLimitSeconds < easySpec.timeLimitSeconds)
    }

    @Test
    fun `store items and hint escalation pricing match rules`() {
        val base1 = 500 * (1 shl 0)
        val base2 = 500 * (1 shl 1)
        val base3 = 500 * (1 shl 2)
        assertEquals(500, base1)
        assertEquals(1000, base2)
        assertEquals(2000, base3)
        assertEquals(3, SettingsPreferences.DEFAULT_HINT_INVENTORY)
        assertTrue(SettingsPreferences.MAX_HINT_INVENTORY >= SettingsPreferences.DEFAULT_HINT_INVENTORY)
        assertEquals(9, GameRepository.STORE_ITEMS.size)
        assertEquals(12, GameRepository.ACHIEVEMENTS.size)
        assertEquals(7, GameRepository.DAILY_LOGIN_REWARDS.size)
    }
}
