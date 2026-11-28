package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM level_progress ORDER BY levelNumber ASC")
    fun observeAllLevelProgress(): Flow<List<LevelProgressEntity>>

    @Query("SELECT * FROM level_progress WHERE levelNumber BETWEEN :startLevel AND :endLevel ORDER BY levelNumber ASC")
    fun observeLevelRange(startLevel: Int, endLevel: Int): Flow<List<LevelProgressEntity>>

    @Query("SELECT * FROM level_progress WHERE levelNumber = :levelNumber")
    suspend fun getLevelProgressOnce(levelNumber: Int): LevelProgressEntity?

    @Query("SELECT COUNT(*) FROM level_progress WHERE completed = 1")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(stars), 0) FROM level_progress")
    fun observeTotalStars(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLevelProgress(progress: LevelProgressEntity)

    @Query("SELECT * FROM achievements")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements WHERE id = :id")
    suspend fun getAchievementOnce(id: String): AchievementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievement(achievement: AchievementEntity)

    @Query("SELECT * FROM downloaded_packs")
    fun observeDownloadedPacks(): Flow<List<DownloadedPackEntity>>

    @Query("SELECT * FROM downloaded_packs WHERE downloaded = 1")
    suspend fun getDownloadedPacksOnce(): List<DownloadedPackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadedPack(pack: DownloadedPackEntity)
}
