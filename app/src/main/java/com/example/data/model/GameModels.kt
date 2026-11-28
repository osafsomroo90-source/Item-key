package com.example.data.model

import kotlinx.serialization.Serializable

enum class DifficultyTier(
    val title: String,
    val levelRange: IntRange,
    val diffCountRange: IntRange,
    val minVisualRadius: Float,
    val maxVisualRadius: Float,
    val baseTimeSec: Int,
    val baseRewardCoins: Int,
    val perfectBonusCoins: Int,
    val badgeColorHex: Long
) {
    EASY("Easy", 1..100, 5..5, 0.056f, 0.068f, 180, 120, 80, 0xFF3E8E5B),
    NORMAL("Normal", 101..500, 5..6, 0.048f, 0.056f, 165, 160, 100, 0xFF5A9A4E),
    MEDIUM("Medium", 501..1500, 6..7, 0.040f, 0.048f, 150, 210, 130, 0xFFD5A33B),
    HARD("Hard", 1501..3000, 7..8, 0.034f, 0.040f, 140, 260, 160, 0xFFD9822B),
    VERY_HARD("Very Hard", 3001..5000, 8..9, 0.029f, 0.034f, 130, 320, 200, 0xFFC95E2B),
    EXPERT("Expert", 5001..7500, 9..10, 0.025f, 0.029f, 120, 400, 240, 0xFFC43D3D),
    MASTER("Master", 7501..9000, 10..11, 0.022f, 0.025f, 110, 500, 300, 0xFF8B3A62),
    EXTREME("Extreme", 9001..10000, 12..12, 0.019f, 0.022f, 100, 650, 400, 0xFF49372A);

    companion object {
        fun forLevel(levelNumber: Int): DifficultyTier {
            return entries.firstOrNull { levelNumber in it.levelRange } ?: EXTREME
        }
    }
}

@Serializable
data class PhotoEntry(
    val id: String,
    val assetPath: String,
    val title: String,
    val category: String,
    val artist: String,
    val license: String,
    val sourceUrl: String,
    val width: Int,
    val height: Int,
    val saliency: List<Int>
)

@Serializable
data class PackPhoto(
    val id: String,
    val title: String,
    val category: String,
    val artist: String,
    val license: String,
    val url: String
)

@Serializable
data class PuzzlePack(
    val packId: String,
    val name: String,
    val description: String,
    val photos: List<PackPhoto>
)

enum class DiffEditType {
    CLONE_REMOVE,
    HUE_SHIFT,
    CLONE_STAMP_ADD,
    LOCAL_FLIP,
    LIGHTING_SHIFT,
    LOCAL_SCALE_WARP,
    DETAIL_SOFTEN
}

data class DifferencePoint(
    val id: Int,
    val normX: Float,
    val normY: Float,
    val visualRadius: Float,
    val hitRadius: Float,
    val editType: DiffEditType,
    val paramA: Float,
    val paramB: Float,
    val sourceNormX: Float,
    val sourceNormY: Float,
    val found: Boolean = false,
    val hintHighlighted: Boolean = false
)

data class LevelSpec(
    val levelNumber: Int,
    val tier: DifficultyTier,
    val photoId: String,
    val photoTitle: String,
    val photoCategory: String,
    val photoArtist: String,
    val photoLicense: String,
    val cropLeft: Float,
    val cropTop: Float,
    val cropWidth: Float,
    val cropHeight: Float,
    val colorWarmth: Float,
    val differences: List<DifferencePoint>,
    val timeLimitSeconds: Int
)

enum class ComparisonLayout {
    VERTICAL_STACK,
    HORIZONTAL_SPLIT
}

enum class StoreItemId {
    COINS_1000_IAP,
    COINS_5000_IAP,
    COINS_10000_IAP,
    EXTRA_LIFE_1,
    EXTRA_LIVES_3,
    HINT_1,
    HINTS_5,
    GOLDEN_MAGNIFIER,
    ROYAL_THEME
}

data class StoreItem(
    val id: StoreItemId,
    val title: String,
    val subtitle: String,
    val coinCost: Int?,
    val iapProductId: String?,
    val iapDisplayPrice: String?,
    val badge: String? = null
)

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val targetCount: Int,
    val rewardCoins: Int
)

data class DailyChallengeDef(
    val index: Int,
    val title: String,
    val description: String,
    val targetCount: Int,
    val rewardCoins: Int
)
