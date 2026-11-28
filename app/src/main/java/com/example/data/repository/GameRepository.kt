package com.example.data.repository

import com.example.data.local.AchievementEntity
import com.example.data.local.DownloadedPackEntity
import com.example.data.local.GameDao
import com.example.data.local.GameSettings
import com.example.data.local.LevelProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.SettingsPreferences
import com.example.data.model.AchievementDef
import com.example.data.model.ComparisonLayout
import com.example.data.model.DailyChallengeDef
import com.example.data.model.DifficultyTier
import com.example.data.model.StoreItem
import com.example.data.model.StoreItemId
import com.example.engine.PlayBillingManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

sealed class PurchaseOutcome {
    data class Success(val message: String) : PurchaseOutcome()
    data class Failure(val reason: String) : PurchaseOutcome()
}

data class LevelCompletionResult(
    val levelNumber: Int,
    val starsEarned: Int,
    val coinsEarned: Int,
    val perfectBonus: Int,
    val timeSeconds: Int,
    val mistakes: Int,
    val hintsUsed: Int,
    val nextLevelUnlocked: Int,
    val isFirstClear: Boolean
)

class GameRepository(
    private val dao: GameDao,
    private val prefs: SettingsPreferences
) {
    companion object {
        const val MAX_LIVES = 5
        const val LIFE_REGEN_MS = 30L * 60L * 1000L // 30 minutes per life
        const val MAX_LEVELS = 10_000

        val DAILY_LOGIN_REWARDS = listOf(250, 400, 600, 850, 1200, 1600, 2500)

        val DAILY_CHALLENGES = listOf(
            DailyChallengeDef(0, "Daily Explorer", "Complete 3 puzzle levels today", 3, 450),
            DailyChallengeDef(1, "Eagle Observer", "Discover 20 differences today", 20, 400),
            DailyChallengeDef(2, "Flawless Focus", "Complete 1 level with 0 mistakes & 0 hints", 1, 600)
        )

        val ACHIEVEMENTS = listOf(
            AchievementDef("first_step", "First Discovery", "Complete your very first puzzle level", 1, 300),
            AchievementDef("levels_10", "Sharp Eye", "Complete 10 puzzle levels", 10, 600),
            AchievementDef("levels_50", "Seasoned Sleuth", "Complete 50 puzzle levels", 50, 1500),
            AchievementDef("levels_100", "Centurion", "Unlock Level 100 (Normal Tier)", 100, 3000),
            AchievementDef("levels_500", "Master Investigator", "Unlock Level 500 (Medium Tier)", 500, 6000),
            AchievementDef("diffs_100", "Detail Collector", "Find 100 total differences", 100, 500),
            AchievementDef("diffs_500", "Keen Vision", "Find 500 total differences", 500, 1800),
            AchievementDef("perfect_5", "Perfectionist", "Finish 5 levels with 0 mistakes & 0 hints", 5, 1000),
            AchievementDef("perfect_25", "Unerring Gaze", "Finish 25 perfect levels", 25, 3500),
            AchievementDef("streak_5", "Hot Streak", "Win 5 levels in a row without failing", 5, 800),
            AchievementDef("coins_10k", "Golden Treasury", "Earn 10,000 lifetime coins", 10_000, 1500),
            AchievementDef("fast_solve", "Lightning Eye", "Solve any level in under 35 seconds", 1, 750)
        )

        val STORE_ITEMS = listOf(
            StoreItem(
                id = StoreItemId.EXTRA_LIFE_1,
                title = "1 Extra Life",
                subtitle = "Restore 1 heart immediately",
                coinCost = 2000,
                iapProductId = null,
                iapDisplayPrice = null,
                badge = "POPULAR"
            ),
            StoreItem(
                id = StoreItemId.EXTRA_LIVES_3,
                title = "3 Extra Lives",
                subtitle = "Bundle of 3 hearts (saves 1,000 coins)",
                coinCost = 5000,
                iapProductId = null,
                iapDisplayPrice = null,
                badge = "VALUE"
            ),
            StoreItem(
                id = StoreItemId.HINT_1,
                title = "1 Stored Hint",
                subtitle = "Use anytime without escalating hint price",
                coinCost = 1500,
                iapProductId = null,
                iapDisplayPrice = null
            ),
            StoreItem(
                id = StoreItemId.HINTS_5,
                title = "5 Stored Hints",
                subtitle = "Five detective hints (saves 1,500 coins)",
                coinCost = 6000,
                iapProductId = null,
                iapDisplayPrice = null,
                badge = "BEST DEAL"
            ),
            StoreItem(
                id = StoreItemId.GOLDEN_MAGNIFIER,
                title = "Premium Golden Magnifier",
                subtitle = "Permanent 25% discount on all coin hints + ornate lens",
                coinCost = 25_000,
                iapProductId = null,
                iapDisplayPrice = null,
                badge = "PERMANENT"
            ),
            StoreItem(
                id = StoreItemId.ROYAL_THEME,
                title = "Special Theme Unlock",
                subtitle = "Unlock Royal Velvet Cream & Antique Gold luxury styling",
                coinCost = 50_000,
                iapProductId = null,
                iapDisplayPrice = null,
                badge = "LUXURY"
            ),
            StoreItem(
                id = StoreItemId.COINS_1000_IAP,
                title = "1,000 Coins Pouch",
                subtitle = "Google Play Purchase (5,000 value ref)",
                coinCost = null,
                iapProductId = PlayBillingManager.SKU_COINS_1000,
                iapDisplayPrice = "Google Play"
            ),
            StoreItem(
                id = StoreItemId.COINS_5000_IAP,
                title = "5,000 Coins Chest",
                subtitle = "Google Play Purchase (20,000 value ref)",
                coinCost = null,
                iapProductId = PlayBillingManager.SKU_COINS_5000,
                iapDisplayPrice = "Google Play"
            ),
            StoreItem(
                id = StoreItemId.COINS_10000_IAP,
                title = "10,000 Coins Vault",
                subtitle = "Google Play Purchase (35,000 value ref)",
                coinCost = null,
                iapProductId = PlayBillingManager.SKU_COINS_10000,
                iapDisplayPrice = "Google Play",
                badge = "ROYAL"
            )
        )
    }

    val profileFlow: Flow<PlayerProfileEntity> = dao.observeProfile().map { it ?: PlayerProfileEntity() }
    val settingsFlow: Flow<GameSettings> = prefs.settingsFlow
    val hintInventoryFlow: Flow<Int> = prefs.hintInventoryFlow
    val allProgressFlow: Flow<Map<Int, LevelProgressEntity>> =
        dao.observeAllLevelProgress().map { list -> list.associateBy { it.levelNumber } }
    val completedCountFlow: Flow<Int> = dao.observeCompletedCount()
    val totalStarsFlow: Flow<Int> = dao.observeTotalStars()
    val achievementsFlow: Flow<Map<String, AchievementEntity>> =
        dao.observeAchievements().map { list -> list.associateBy { it.id } }
    val downloadedPacksFlow: Flow<Map<String, DownloadedPackEntity>> =
        dao.observeDownloadedPacks().map { list -> list.associateBy { it.packId } }

    suspend fun ensureInitialized(): PlayerProfileEntity {
        val existing = dao.getProfileOnce()
        val profile = existing ?: PlayerProfileEntity().also { dao.upsertProfile(it) }
        return syncDailyState(profile)
    }

    suspend fun resetLivesForNewLevel(): PlayerProfileEntity {
        val current = ensureInitialized()
        val updated = current.copy(lives = MAX_LIVES, lastLifeTimestampMs = 0L)
        dao.upsertProfile(updated)
        return updated
    }

    suspend fun syncDailyStateOnly(): PlayerProfileEntity {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        return syncDailyState(current)
    }

    private suspend fun syncDailyState(profile: PlayerProfileEntity): PlayerProfileEntity {
        var updated = profile
        var changed = false

        if (updated.lives > MAX_LIVES || updated.lastLifeTimestampMs != 0L) {
            updated = updated.copy(lives = updated.lives.coerceIn(0, MAX_LIVES), lastLifeTimestampMs = 0L)
            changed = true
        }

        // Daily challenge epoch rollover
        val todayEpoch = LocalDate.now().toEpochDay()
        if (updated.dailyChallengeEpochDay != todayEpoch) {
            updated = updated.copy(
                dailyChallengeEpochDay = todayEpoch,
                dailyLevelsCompleted = 0,
                dailyDiffsFound = 0,
                dailyPerfectLevels = 0,
                dailyChallengesClaimedMask = 0
            )
            changed = true
        }

        if (changed) {
            dao.upsertProfile(updated)
        }
        return updated
    }

    fun computeHintCost(hintsUsedInLevel: Int, hasGoldenMagnifier: Boolean): Int {
        // Replenishment cost when DataStore hint inventory is empty
        val base = 500 * (1 shl hintsUsedInLevel.coerceIn(0, 8))
        return if (hasGoldenMagnifier) (base * 3) / 4 else base
    }

    suspend fun recordTap(correct: Boolean): PlayerProfileEntity {
        val current = syncDailyStateOnly()
        val updated = if (correct) {
            current.copy(
                totalTaps = current.totalTaps + 1,
                correctTaps = current.correctTaps + 1,
                totalDifferencesFound = current.totalDifferencesFound + 1,
                dailyDiffsFound = current.dailyDiffsFound + 1
            )
        } else {
            val newLives = (current.lives - 1).coerceAtLeast(0)
            current.copy(
                totalTaps = current.totalTaps + 1,
                lives = newLives,
                lastLifeTimestampMs = 0L
            )
        }
        dao.upsertProfile(updated)
        checkAndUnlockAchievements(updated, completedCount = null, lastSolveSec = null)
        return updated
    }

    suspend fun recordLevelFailure(): PlayerProfileEntity {
        val current = syncDailyStateOnly()
        val updated = current.copy(currentWinStreak = 0)
        dao.upsertProfile(updated)
        return updated
    }

    suspend fun useHintFromDataStore(): PurchaseOutcome {
        val current = syncDailyStateOnly()
        val consumed = prefs.consumeHint()
        if (!consumed) {
            return PurchaseOutcome.Failure("No hints left in your inventory. Replenish hints to continue.")
        }
        dao.upsertProfile(
            current.copy(totalHintsUsed = current.totalHintsUsed + 1)
        )
        return PurchaseOutcome.Success("Hint activated!")
    }

    suspend fun replenishHintAndUse(hintsUsedSoFar: Int): PurchaseOutcome {
        val current = syncDailyStateOnly()
        val cost = computeHintCost(hintsUsedSoFar, current.hasGoldenMagnifier)
        if (current.coins < cost) {
            return PurchaseOutcome.Failure("Need $cost coins to replenish a hint (you have ${current.coins}).")
        }
        prefs.replenishHints(1)
        val consumed = prefs.consumeHint()
        if (!consumed) {
            return PurchaseOutcome.Failure("Unable to activate hint.")
        }
        dao.upsertProfile(
            current.copy(
                coins = current.coins - cost,
                totalHintsUsed = current.totalHintsUsed + 1
            )
        )
        return PurchaseOutcome.Success("Replenished & used 1 hint (-$cost coins)")
    }

    suspend fun completeLevel(
        levelNumber: Int,
        timeSeconds: Int,
        mistakes: Int,
        hintsUsed: Int
    ): LevelCompletionResult {
        val current = syncDailyStateOnly()
        val tier = DifficultyTier.forLevel(levelNumber)
        val existingLevel = dao.getLevelProgressOnce(levelNumber)
        val isFirstClear = existingLevel?.completed != true

        val stars = when {
            mistakes == 0 && hintsUsed == 0 -> 3
            mistakes <= 2 -> 2
            else -> 1
        }
        val isPerfect = mistakes == 0 && hintsUsed == 0

        val baseCoins = if (isFirstClear) tier.baseRewardCoins else max(25, tier.baseRewardCoins / 4)
        val perfectBonus = if (isPerfect && (isFirstClear || (existingLevel?.stars ?: 0) < 3)) {
            tier.perfectBonusCoins
        } else {
            0
        }
        val totalAward = baseCoins + perfectBonus

        val newBestTime = when {
            existingLevel == null || existingLevel.bestTimeSeconds == 0 -> timeSeconds
            else -> min(existingLevel.bestTimeSeconds, timeSeconds)
        }

        dao.upsertLevelProgress(
            LevelProgressEntity(
                levelNumber = levelNumber,
                completed = true,
                stars = max(existingLevel?.stars ?: 0, stars),
                bestTimeSeconds = newBestTime,
                bestMistakes = if (existingLevel != null && existingLevel.completed) min(existingLevel.bestMistakes, mistakes) else mistakes,
                hintsUsedLast = hintsUsed,
                completedAtMs = System.currentTimeMillis()
            )
        )

        val nextUnlocked = min(MAX_LEVELS, max(current.highestUnlockedLevel, levelNumber + 1))
        val nextCurrent = min(MAX_LEVELS, max(current.currentLevel, levelNumber + 1))
        val newStreak = current.currentWinStreak + 1
        val fastest = if (current.fastestLevelSec == 0) timeSeconds else min(current.fastestLevelSec, timeSeconds)

        val updatedProfile = current.copy(
            currentLevel = nextCurrent,
            highestUnlockedLevel = nextUnlocked,
            coins = current.coins + totalAward,
            totalCoinsEarned = current.totalCoinsEarned + totalAward,
            totalPlayTimeSec = current.totalPlayTimeSec + timeSeconds,
            perfectLevelsCount = current.perfectLevelsCount + if (isPerfect) 1 else 0,
            fastestLevelSec = fastest,
            currentWinStreak = newStreak,
            bestWinStreak = max(current.bestWinStreak, newStreak),
            dailyLevelsCompleted = current.dailyLevelsCompleted + 1,
            dailyPerfectLevels = current.dailyPerfectLevels + if (isPerfect) 1 else 0
        )
        dao.upsertProfile(updatedProfile)

        checkAndUnlockAchievements(updatedProfile, completedCount = null, lastSolveSec = timeSeconds)

        return LevelCompletionResult(
            levelNumber = levelNumber,
            starsEarned = stars,
            coinsEarned = totalAward,
            perfectBonus = perfectBonus,
            timeSeconds = timeSeconds,
            mistakes = mistakes,
            hintsUsed = hintsUsed,
            nextLevelUnlocked = nextUnlocked,
            isFirstClear = isFirstClear
        )
    }

    suspend fun setCurrentLevel(levelNumber: Int) {
        val current = syncDailyStateOnly()
        val clamped = levelNumber.coerceIn(1, current.highestUnlockedLevel)
        dao.upsertProfile(current.copy(currentLevel = clamped))
    }

    suspend fun purchaseStoreItemWithCoins(itemId: StoreItemId): PurchaseOutcome {
        val item = STORE_ITEMS.firstOrNull { it.id == itemId }
            ?: return PurchaseOutcome.Failure("Item not found.")
        val cost = item.coinCost ?: return PurchaseOutcome.Failure("Requires Google Play purchase.")
        val current = syncDailyStateOnly()

        when (itemId) {
            StoreItemId.EXTRA_LIFE_1, StoreItemId.EXTRA_LIVES_3 -> {
                if (current.lives >= MAX_LIVES) {
                    return PurchaseOutcome.Failure("Your lives are already full (5/5).")
                }
            }
            StoreItemId.GOLDEN_MAGNIFIER -> {
                if (current.hasGoldenMagnifier) {
                    return PurchaseOutcome.Failure("Premium Golden Magnifier is already owned.")
                }
            }
            StoreItemId.ROYAL_THEME -> {
                if (current.hasRoyalTheme) {
                    return PurchaseOutcome.Failure("Royal Theme is already unlocked.")
                }
            }
            else -> Unit
        }

        if (current.coins < cost) {
            return PurchaseOutcome.Failure("Insufficient coins. Need $cost coins.")
        }

        val updated = when (itemId) {
            StoreItemId.EXTRA_LIFE_1 -> {
                val nl = min(MAX_LIVES, current.lives + 1)
                current.copy(
                    coins = current.coins - cost,
                    lives = nl,
                    lastLifeTimestampMs = 0L
                )
            }
            StoreItemId.EXTRA_LIVES_3 -> {
                val nl = min(MAX_LIVES, current.lives + 3)
                current.copy(
                    coins = current.coins - cost,
                    lives = nl,
                    lastLifeTimestampMs = 0L
                )
            }
            StoreItemId.HINT_1 -> {
                prefs.replenishHints(1)
                current.copy(coins = current.coins - cost)
            }
            StoreItemId.HINTS_5 -> {
                prefs.replenishHints(5)
                current.copy(coins = current.coins - cost)
            }
            StoreItemId.GOLDEN_MAGNIFIER -> current.copy(
                coins = current.coins - cost,
                hasGoldenMagnifier = true
            )
            StoreItemId.ROYAL_THEME -> current.copy(
                coins = current.coins - cost,
                hasRoyalTheme = true,
                useRoyalTheme = true
            )
            else -> return PurchaseOutcome.Failure("Invalid store item.")
        }

        dao.upsertProfile(updated)
        return PurchaseOutcome.Success("Purchased ${item.title}!")
    }

    suspend fun grantVerifiedIapCoins(coins: Int) {
        if (coins <= 0) return
        val current = syncDailyStateOnly()
        dao.upsertProfile(
            current.copy(
                coins = current.coins + coins,
                totalCoinsEarned = current.totalCoinsEarned + coins
            )
        )
    }

    suspend fun claimDailyLoginReward(): PurchaseOutcome {
        val current = syncDailyStateOnly()
        val today = LocalDate.now().toEpochDay()
        if (current.lastDailyClaimEpochDay == today) {
            return PurchaseOutcome.Failure("Today's daily reward has already been claimed.")
        }
        val isConsecutive = current.lastDailyClaimEpochDay == today - 1L
        val nextStreak = if (isConsecutive) (current.dailyLoginStreak % 7) + 1 else 1
        val rewardCoins = DAILY_LOGIN_REWARDS[(nextStreak - 1).coerceIn(0, 6)]
        val bonusHint = if (nextStreak == 7) 1 else 0
        if (bonusHint > 0) {
            prefs.replenishHints(bonusHint)
        }

        val updated = current.copy(
            coins = current.coins + rewardCoins,
            totalCoinsEarned = current.totalCoinsEarned + rewardCoins,
            lastDailyClaimEpochDay = today,
            dailyLoginStreak = nextStreak
        )
        dao.upsertProfile(updated)
        checkAndUnlockAchievements(updated, null, null)
        return PurchaseOutcome.Success(
            if (bonusHint > 0) "Day 7 Grand Reward: +$rewardCoins coins & +1 Hint!"
            else "Day $nextStreak Reward: +$rewardCoins coins!"
        )
    }

    suspend fun claimDailyChallenge(challengeIndex: Int): PurchaseOutcome {
        val def = DAILY_CHALLENGES.firstOrNull { it.index == challengeIndex }
            ?: return PurchaseOutcome.Failure("Challenge not found.")
        val current = syncDailyStateOnly()
        val bit = 1 shl challengeIndex
        if ((current.dailyChallengesClaimedMask and bit) != 0) {
            return PurchaseOutcome.Failure("Already claimed today.")
        }
        val progress = when (challengeIndex) {
            0 -> current.dailyLevelsCompleted
            1 -> current.dailyDiffsFound
            2 -> current.dailyPerfectLevels
            else -> 0
        }
        if (progress < def.targetCount) {
            return PurchaseOutcome.Failure("Complete the challenge target first ($progress/${def.targetCount}).")
        }
        val updated = current.copy(
            coins = current.coins + def.rewardCoins,
            totalCoinsEarned = current.totalCoinsEarned + def.rewardCoins,
            dailyChallengesClaimedMask = current.dailyChallengesClaimedMask or bit
        )
        dao.upsertProfile(updated)
        return PurchaseOutcome.Success("Claimed +${def.rewardCoins} coins!")
    }

    suspend fun claimAchievementReward(achievementId: String): PurchaseOutcome {
        val def = ACHIEVEMENTS.firstOrNull { it.id == achievementId }
            ?: return PurchaseOutcome.Failure("Achievement not found.")
        val entity = dao.getAchievementOnce(achievementId)
        if (entity == null || !entity.unlocked) {
            return PurchaseOutcome.Failure("Achievement not unlocked yet.")
        }
        if (entity.rewardClaimed) {
            return PurchaseOutcome.Failure("Reward already claimed.")
        }
        val current = syncDailyStateOnly()
        dao.upsertAchievement(entity.copy(rewardClaimed = true))
        dao.upsertProfile(
            current.copy(
                coins = current.coins + def.rewardCoins,
                totalCoinsEarned = current.totalCoinsEarned + def.rewardCoins
            )
        )
        return PurchaseOutcome.Success("Achievement reward claimed: +${def.rewardCoins} coins!")
    }

    private suspend fun checkAndUnlockAchievements(
        profile: PlayerProfileEntity,
        completedCount: Int?,
        lastSolveSec: Int?
    ) {
        val now = System.currentTimeMillis()
        val totalCompleted = completedCount ?: (profile.highestUnlockedLevel - 1).coerceAtLeast(0)
        val checks = mapOf(
            "first_step" to (totalCompleted >= 1),
            "levels_10" to (totalCompleted >= 10),
            "levels_50" to (totalCompleted >= 50),
            "levels_100" to (profile.highestUnlockedLevel >= 100),
            "levels_500" to (profile.highestUnlockedLevel >= 500),
            "diffs_100" to (profile.totalDifferencesFound >= 100),
            "diffs_500" to (profile.totalDifferencesFound >= 500),
            "perfect_5" to (profile.perfectLevelsCount >= 5),
            "perfect_25" to (profile.perfectLevelsCount >= 25),
            "streak_5" to (profile.bestWinStreak >= 5),
            "coins_10k" to (profile.totalCoinsEarned >= 10_000),
            "fast_solve" to (lastSolveSec != null && lastSolveSec in 1..34 || profile.fastestLevelSec in 1..34)
        )
        for ((id, unlockedNow) in checks) {
            if (unlockedNow) {
                val existing = dao.getAchievementOnce(id)
                if (existing == null || !existing.unlocked) {
                    dao.upsertAchievement(
                        AchievementEntity(
                            id = id,
                            unlocked = true,
                            rewardClaimed = existing?.rewardClaimed ?: false,
                            unlockedAtMs = now
                        )
                    )
                }
            }
        }
    }

    suspend fun toggleRoyalTheme(enabled: Boolean) {
        val current = syncDailyStateOnly()
        if (current.hasRoyalTheme) {
            dao.upsertProfile(current.copy(useRoyalTheme = enabled))
        }
    }

    suspend fun markPackDownloaded(packId: String, photoCount: Int) {
        dao.upsertDownloadedPack(
            DownloadedPackEntity(
                packId = packId,
                downloaded = true,
                photoCount = photoCount,
                downloadedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) = prefs.setSoundEnabled(enabled)
    suspend fun setMusicEnabled(enabled: Boolean) = prefs.setMusicEnabled(enabled)
    suspend fun setHapticsEnabled(enabled: Boolean) = prefs.setHapticsEnabled(enabled)
    suspend fun setDefaultLayout(layout: ComparisonLayout) = prefs.setDefaultLayout(layout)
    suspend fun setMusicVolume(volume: Float) = prefs.setMusicVolume(volume)
    suspend fun setSfxVolume(volume: Float) = prefs.setSfxVolume(volume)
}
