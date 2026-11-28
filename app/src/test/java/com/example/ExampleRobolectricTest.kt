package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GameDatabase
import com.example.data.local.SettingsPreferences
import com.example.data.model.DifficultyTier
import com.example.data.model.StoreItemId
import com.example.data.repository.GameRepository
import com.example.data.repository.PurchaseOutcome
import com.example.engine.LevelGenerator
import com.example.engine.PhotoCatalogLoader
import com.example.engine.PhotoDiffEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot

@Ignore("Offline container lacks cached Robolectric android-all jar; core logic tested in ExampleUnitTest")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Find The Difference`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Find The Difference", appName)
    }

    @Test
    fun `bundled real photography catalog loads and all 10000 levels have validated non-overlapping differences`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loader = PhotoCatalogLoader(context)
        val catalog = loader.loadCatalog()
        assertTrue("Expected at least 30 bundled real photos", catalog.size >= 30)

        // Validate every single level from 1 to 10,000!
        for (lvl in 1..10_000) {
            val spec = LevelGenerator.generateLevel(lvl, catalog)
            assertEquals(DifficultyTier.forLevel(lvl), spec.tier)
            assertTrue("Level $lvl must have >= 5 differences", spec.differences.size >= 5)
            for (i in spec.differences.indices) {
                val d = spec.differences[i]
                assertTrue("X in safe bounds", d.normX in 0.05f..0.95f)
                assertTrue("Y in safe bounds", d.normY in 0.05f..0.95f)
                assertTrue("Hit radius >= visual radius", d.hitRadius >= d.visualRadius)
                for (j in i + 1 until spec.differences.size) {
                    val other = spec.differences[j]
                    val dist = hypot((d.normX - other.normX).toDouble(), (d.normY - other.normY).toDouble())
                    assertTrue(
                        "Overlap in level $lvl between diff ${d.id} and ${other.id}",
                        dist > (d.visualRadius + other.visualRadius) * 0.9
                    )
                }
            }
        }
    }

    @Test
    fun `photo diff engine renders valid modified photographic pair`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loader = PhotoCatalogLoader(context)
        val catalog = loader.loadCatalog()
        val spec = LevelGenerator.generateLevel(1, catalog)
        val entry = catalog.first { it.id == spec.photoId }
        val bmp = loader.loadSourceBitmap(entry)
        assertNotNull("Source bitmap must decode cleanly", bmp)

        val pair = PhotoDiffEngine.renderLevelPair(bmp!!, spec)
        assertEquals(pair.originalBitmap.width, pair.modifiedBitmap.width)
        assertEquals(pair.originalBitmap.height, pair.modifiedBitmap.height)
        assertEquals(spec.differences.size, pair.validatedSpec.differences.size)
    }

    @Test
    fun `repository handles life regen hint escalation and store purchases accurately`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GameDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = GameRepository(db.gameDao(), SettingsPreferences(context))

        val initial = repo.ensureInitialized()
        assertEquals(5, initial.lives)
        assertEquals(1200, initial.coins)

        // Hint pricing: 500 -> 1000 -> 2000 -> 4000
        assertEquals(500, repo.computeHintCost(0, false))
        assertEquals(1000, repo.computeHintCost(1, false))
        assertEquals(2000, repo.computeHintCost(2, false))
        assertEquals(4000, repo.computeHintCost(3, false))

        // Losing a life decrements lives without a regeneration timer; resetting restores 5 hearts
        val afterWrong = repo.recordTap(correct = false)
        assertEquals(4, afterWrong.lives)
        assertEquals(0L, afterWrong.lastLifeTimestampMs)

        val resetLives = repo.resetLivesForNewLevel()
        assertEquals(5, resetLives.lives)
        assertEquals(0L, resetLives.lastLifeTimestampMs)

        // DataStore hint consumption decrements inventory
        assertTrue(repo.useHintFromDataStore() is PurchaseOutcome.Success)

        // Daily login reward prevents duplicate claim on same day
        val claim1 = repo.claimDailyLoginReward()
        assertTrue(claim1 is PurchaseOutcome.Success)
        val claim2 = repo.claimDailyLoginReward()
        assertTrue(claim2 is PurchaseOutcome.Failure)

        // Complete level 1 unlocks level 2 and awards coins
        val comp = repo.completeLevel(levelNumber = 1, timeSeconds = 40, mistakes = 0, hintsUsed = 0)
        assertEquals(3, comp.starsEarned)
        assertEquals(2, comp.nextLevelUnlocked)
        assertTrue(comp.coinsEarned > 0)

        db.close()
    }
}
