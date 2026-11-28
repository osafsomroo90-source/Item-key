package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val currentLevel: Int = 1,
    val highestUnlockedLevel: Int = 1,
    val coins: Int = 1200,
    val lives: Int = 5,
    val lastLifeTimestampMs: Long = 0L,
    val hintsInventory: Int = 0,
    val hasGoldenMagnifier: Boolean = false,
    val hasRoyalTheme: Boolean = false,
    val useRoyalTheme: Boolean = false,
    val totalPlayTimeSec: Long = 0L,
    val totalDifferencesFound: Int = 0,
    val totalTaps: Int = 0,
    val correctTaps: Int = 0,
    val perfectLevelsCount: Int = 0,
    val totalCoinsEarned: Int = 1200,
    val fastestLevelSec: Int = 0,
    val totalHintsUsed: Int = 0,
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val lastDailyClaimEpochDay: Long = -1L,
    val dailyLoginStreak: Int = 0,
    val dailyChallengeEpochDay: Long = -1L,
    val dailyLevelsCompleted: Int = 0,
    val dailyDiffsFound: Int = 0,
    val dailyPerfectLevels: Int = 0,
    val dailyChallengesClaimedMask: Int = 0
)

@Entity(tableName = "level_progress")
data class LevelProgressEntity(
    @PrimaryKey val levelNumber: Int,
    val completed: Boolean = false,
    val stars: Int = 0,
    val bestTimeSeconds: Int = 0,
    val bestMistakes: Int = 0,
    val hintsUsedLast: Int = 0,
    val completedAtMs: Long = 0L
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val unlocked: Boolean = false,
    val rewardClaimed: Boolean = false,
    val unlockedAtMs: Long = 0L
)

@Entity(tableName = "downloaded_packs")
data class DownloadedPackEntity(
    @PrimaryKey val packId: String,
    val downloaded: Boolean = false,
    val photoCount: Int = 0,
    val downloadedAtMs: Long = 0L
)
