package com.example

import com.example.data.model.DifficultyTier
import com.example.data.model.PhotoEntry
import com.example.data.model.PuzzlePack
import com.example.data.repository.GameRepository
import com.example.engine.AdFlowPolicy
import com.example.engine.AdMobConfig
import com.example.engine.ConnectivityChecker
import com.example.engine.LevelGenerator
import com.example.engine.NetworkStatus
import com.example.engine.NetworkTransport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class ExampleUnitTest {

    private class FakeConnectivityChecker(
        connected: Boolean,
        transport: NetworkTransport = if (connected) NetworkTransport.WIFI else NetworkTransport.NONE
    ) : ConnectivityChecker {
        private val _status = MutableStateFlow(NetworkStatus(connected, transport))
        override val status: StateFlow<NetworkStatus> = _status
        private var online = connected

        fun setConnection(connected: Boolean, transport: NetworkTransport) {
            online = connected
            _status.value = NetworkStatus(connected, transport)
        }

        override fun isOnlineNow(): Boolean = online
    }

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
    fun `store items remove coin hints and AdMob test IDs are configured`() {
        assertEquals(5, GameRepository.STORE_ITEMS.size)
        assertTrue(GameRepository.STORE_ITEMS.none { it.title.contains("Hint", ignoreCase = true) })
        assertEquals(12, GameRepository.ACHIEVEMENTS.size)
        assertEquals(7, GameRepository.DAILY_LOGIN_REWARDS.size)

        assertTrue(AdMobConfig.bannerAdUnitId.startsWith("ca-app-pub-"))
        assertTrue(AdMobConfig.interstitialAdUnitId.startsWith("ca-app-pub-"))
        assertTrue(AdMobConfig.rewardedAdUnitId.startsWith("ca-app-pub-"))
    }

    @Test
    fun `interstitial ad flow adapts to Wi-Fi, mobile data, offline mode, and blocks duplicates`() {
        val checker = FakeConnectivityChecker(connected = true, transport = NetworkTransport.WIFI)
        val policy = AdFlowPolicy(checker)

        // 1. Complete level with Wi-Fi ON -> allows exactly one interstitial
        assertTrue(policy.tryBeginInterstitialForCompletedLevel(1))
        // Duplicate while active is blocked
        assertFalse(policy.tryBeginInterstitialForCompletedLevel(1))
        policy.endInterstitial()
        // Same completed level cannot trigger another interstitial (e.g. background resume or double-tap)
        assertFalse(policy.tryBeginInterstitialForCompletedLevel(1))

        // 2. Complete next level with Mobile Data ON -> allows interstitial
        checker.setConnection(connected = true, transport = NetworkTransport.CELLULAR)
        policy.onLevelStarted(2)
        assertTrue(policy.tryBeginInterstitialForCompletedLevel(2))
        policy.endInterstitial()

        // 3. Complete level with Internet OFF -> skips interstitial immediately
        checker.setConnection(connected = false, transport = NetworkTransport.NONE)
        policy.onLevelStarted(3)
        assertFalse(policy.tryBeginInterstitialForCompletedLevel(3))

        // 4. Reconnect -> resumes allowing interstitial on newly completed level
        checker.setConnection(connected = true, transport = NetworkTransport.WIFI)
        assertTrue(policy.tryBeginInterstitialForCompletedLevel(3))
        policy.endInterstitial()
    }

    @Test
    fun `rewarded hint policy requires online connection, valid target, and blocks duplicate requests`() {
        val checker = FakeConnectivityChecker(connected = false, transport = NetworkTransport.NONE)
        val policy = AdFlowPolicy(checker)

        // Offline blocks rewarded hint with clear reason
        val (offlineAllowed, offlineMsg) = policy.canStartRewardedHint(hasValidTarget = true)
        assertFalse(offlineAllowed)
        assertTrue(!offlineMsg.isNullOrBlank())

        // No remaining differences never opens rewarded ad or wastes a hint
        checker.setConnection(connected = true, transport = NetworkTransport.CELLULAR)
        val (noTargetAllowed, noTargetMsg) = policy.canStartRewardedHint(hasValidTarget = false)
        assertFalse(noTargetAllowed)
        assertTrue(!noTargetMsg.isNullOrBlank())

        // Online with valid target allows one active request at a time
        val (onlineAllowed, onlineMsg) = policy.canStartRewardedHint(hasValidTarget = true)
        assertTrue(onlineAllowed)
        assertNull(onlineMsg)

        // Duplicate tap while rewarded ad is already active is rejected
        val (dupAllowed, _) = policy.canStartRewardedHint(hasValidTarget = true)
        assertFalse(dupAllowed)

        // After dismissal or early close, another request can proceed
        policy.endRewardedHint()
        val (retryAllowed, _) = policy.canStartRewardedHint(hasValidTarget = true)
        assertTrue(retryAllowed)
        policy.endRewardedHint()
    }
}
