package com.example.engine

import com.example.data.model.DiffEditType
import com.example.data.model.DifficultyTier
import com.example.data.model.DifferencePoint
import com.example.data.model.LevelSpec
import com.example.data.model.PhotoEntry
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object LevelGenerator {

    private const val SALIENCY_COLS = 24
    private const val SALIENCY_ROWS = 16

    fun generateLevel(levelNumber: Int, catalog: List<PhotoEntry>): LevelSpec {
        require(catalog.isNotEmpty()) { "Photo catalog must not be empty" }
        val clampedLevel = levelNumber.coerceIn(1, 10_000)
        val tier = DifficultyTier.forLevel(clampedLevel)

        // Golden-ratio Weyl sequence permutation spreads consecutive levels across all photos
        val poolSize = catalog.size
        val photoIndex = (((clampedLevel - 1).toLong() * 2654435761L) % poolSize).toInt().let {
            if (it < 0) it + poolSize else it
        }
        val photo = catalog[photoIndex]
        val cycle = (clampedLevel - 1) / poolSize

        val seed = (clampedLevel.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor (photo.id.hashCode().toLong() shl 16)
        val rng = Random(seed)

        // Vary crop composition cleanly (min 64% width so >= 920px crisp resolution, 3:2 preserved)
        val tierProgress = (clampedLevel - tier.levelRange.first).toFloat() /
            max(1, tier.levelRange.last - tier.levelRange.first).toFloat()

        val cropScale = when {
            cycle == 0 -> 1.0f
            else -> (0.64f + rng.nextFloat() * 0.32f).coerceIn(0.64f, 0.96f)
        }
        val maxOffsetX = (1f - cropScale).coerceAtLeast(0f)
        val maxOffsetY = (1f - cropScale).coerceAtLeast(0f)
        val cropLeft = if (maxOffsetX > 0.001f) rng.nextFloat() * maxOffsetX else 0f
        val cropTop = if (maxOffsetY > 0.001f) rng.nextFloat() * maxOffsetY else 0f

        // Subtle photographic warmth shift across high-cycle variants
        val warmth = if (cycle == 0) 0f else (rng.nextFloat() - 0.5f) * 0.14f

        // Number of differences scales smoothly within tier
        val minDiffs = tier.diffCountRange.first
        val maxDiffs = tier.diffCountRange.last
        val diffCount = if (minDiffs == maxDiffs) {
            minDiffs
        } else {
            minDiffs + ((tierProgress * (maxDiffs - minDiffs + 0.99f)).toInt()).coerceIn(0, maxDiffs - minDiffs)
        }

        // Visual radius shrinks smoothly as level increases
        val visualRadius = (tier.maxVisualRadius - tierProgress * (tier.maxVisualRadius - tier.minVisualRadius))
            .coerceIn(0.018f, 0.072f)
        val hitRadius = max(visualRadius * 1.55f, 0.048f)

        // Allowed photographic edit types expand with difficulty
        val allowedEdits = when (tier) {
            DifficultyTier.EASY -> listOf(
                DiffEditType.HUE_SHIFT,
                DiffEditType.CLONE_REMOVE,
                DiffEditType.CLONE_STAMP_ADD
            )
            DifficultyTier.NORMAL -> listOf(
                DiffEditType.HUE_SHIFT,
                DiffEditType.CLONE_REMOVE,
                DiffEditType.CLONE_STAMP_ADD,
                DiffEditType.LOCAL_FLIP
            )
            DifficultyTier.MEDIUM -> listOf(
                DiffEditType.HUE_SHIFT,
                DiffEditType.CLONE_REMOVE,
                DiffEditType.CLONE_STAMP_ADD,
                DiffEditType.LOCAL_FLIP,
                DiffEditType.LOCAL_SCALE_WARP
            )
            DifficultyTier.HARD, DifficultyTier.VERY_HARD -> listOf(
                DiffEditType.HUE_SHIFT,
                DiffEditType.CLONE_REMOVE,
                DiffEditType.CLONE_STAMP_ADD,
                DiffEditType.LOCAL_FLIP,
                DiffEditType.LOCAL_SCALE_WARP,
                DiffEditType.LIGHTING_SHIFT
            )
            DifficultyTier.EXPERT, DifficultyTier.MASTER, DifficultyTier.EXTREME -> listOf(
                DiffEditType.HUE_SHIFT,
                DiffEditType.CLONE_REMOVE,
                DiffEditType.CLONE_STAMP_ADD,
                DiffEditType.LOCAL_FLIP,
                DiffEditType.LOCAL_SCALE_WARP,
                DiffEditType.LIGHTING_SHIFT,
                DiffEditType.DETAIL_SOFTEN
            )
        }

        // Rank high-detail candidate coordinates inside the active crop window using saliency grid
        val candidates = buildSalientCandidates(photo, cropLeft, cropTop, cropScale, visualRadius, rng)

        val chosen = mutableListOf<DifferencePoint>()
        val minCenterDist = visualRadius * 2.45f + 0.035f

        for (candidate in candidates) {
            if (chosen.size >= diffCount) break
            val cx = candidate.first
            val cy = candidate.second
            val overlaps = chosen.any { existing ->
                hypot((existing.normX - cx).toDouble(), (existing.normY - cy).toDouble()) < minCenterDist
            }
            if (!overlaps) {
                val editType = allowedEdits[(chosen.size + rng.nextInt(allowedEdits.size)) % allowedEdits.size]
                val point = createDifferencePoint(
                    id = chosen.size + 1,
                    cx = cx,
                    cy = cy,
                    visualRadius = visualRadius,
                    hitRadius = hitRadius,
                    editType = editType,
                    tier = tier,
                    rng = rng
                )
                chosen.add(point)
            }
        }

        // Safety fallback if saliency candidates were tightly clustered
        var safetyTries = 0
        while (chosen.size < diffCount && safetyTries < 300) {
            safetyTries++
            val margin = (visualRadius + 0.06f).coerceIn(0.08f, 0.16f)
            val cx = margin + rng.nextFloat() * (1f - 2f * margin)
            val cy = margin + rng.nextFloat() * (1f - 2f * margin)
            val overlaps = chosen.any { existing ->
                hypot((existing.normX - cx).toDouble(), (existing.normY - cy).toDouble()) < minCenterDist * 0.85f
            }
            if (!overlaps) {
                val editType = allowedEdits[chosen.size % allowedEdits.size]
                chosen.add(
                    createDifferencePoint(
                        id = chosen.size + 1,
                        cx = cx,
                        cy = cy,
                        visualRadius = visualRadius,
                        hitRadius = hitRadius,
                        editType = editType,
                        tier = tier,
                        rng = rng
                    )
                )
            }
        }

        return LevelSpec(
            levelNumber = clampedLevel,
            tier = tier,
            photoId = photo.id,
            photoTitle = photo.title,
            photoCategory = photo.category,
            photoArtist = photo.artist,
            photoLicense = photo.license,
            cropLeft = cropLeft,
            cropTop = cropTop,
            cropWidth = cropScale,
            cropHeight = cropScale,
            colorWarmth = warmth,
            differences = chosen,
            timeLimitSeconds = tier.baseTimeSec
        )
    }

    private fun buildSalientCandidates(
        photo: PhotoEntry,
        cropLeft: Float,
        cropTop: Float,
        cropScale: Float,
        visualRadius: Float,
        rng: Random
    ): List<Pair<Float, Float>> {
        val margin = (visualRadius + 0.055f).coerceIn(0.075f, 0.16f)
        val grid = photo.saliency
        val scored = mutableListOf<Triple<Float, Float, Float>>()

        for (r in 1 until SALIENCY_ROWS - 1) {
            for (c in 1 until SALIENCY_COLS - 1) {
                val fullX = (c + 0.5f) / SALIENCY_COLS.toFloat()
                val fullY = (r + 0.5f) / SALIENCY_ROWS.toFloat()
                val normX = (fullX - cropLeft) / cropScale
                val normY = (fullY - cropTop) / cropScale
                if (normX in margin..(1f - margin) && normY in margin..(1f - margin)) {
                    val idx = r * SALIENCY_COLS + c
                    val energy = if (idx in grid.indices) grid[idx].toFloat() else 100f
                    val jitterX = (normX + (rng.nextFloat() - 0.5f) * 0.028f).coerceIn(margin, 1f - margin)
                    val jitterY = (normY + (rng.nextFloat() - 0.5f) * 0.028f).coerceIn(margin, 1f - margin)
                    // Combine real image edge energy with controlled randomness so every level chooses fresh objects
                    val score = energy * (0.65f + rng.nextFloat() * 0.7f)
                    scored.add(Triple(jitterX, jitterY, score))
                }
            }
        }
        return scored.sortedByDescending { it.third }.map { it.first to it.second }
    }

    private fun createDifferencePoint(
        id: Int,
        cx: Float,
        cy: Float,
        visualRadius: Float,
        hitRadius: Float,
        editType: DiffEditType,
        tier: DifficultyTier,
        rng: Random
    ): DifferencePoint {
        val subtletyFactor = when (tier) {
            DifficultyTier.EASY -> 1.0f
            DifficultyTier.NORMAL -> 0.92f
            DifficultyTier.MEDIUM -> 0.85f
            DifficultyTier.HARD -> 0.78f
            DifficultyTier.VERY_HARD -> 0.72f
            DifficultyTier.EXPERT -> 0.66f
            DifficultyTier.MASTER -> 0.60f
            DifficultyTier.EXTREME -> 0.55f
        }

        val hueDeg = (70f + rng.nextFloat() * 140f) * (if (rng.nextBoolean()) 1f else -1f) *
            (0.65f + 0.35f * subtletyFactor)
        val satBoost = 1.08f + rng.nextFloat() * 0.25f

        val offsetAngle = rng.nextFloat() * (2f * Math.PI.toFloat())
        val offsetDist = visualRadius * (1.55f + rng.nextFloat() * 0.45f)
        val srcX = (cx + kotlin.math.cos(offsetAngle) * offsetDist).coerceIn(0.06f, 0.94f)
        val srcY = (cy + kotlin.math.sin(offsetAngle) * offsetDist).coerceIn(0.06f, 0.94f)

        val paramA = when (editType) {
            DiffEditType.HUE_SHIFT -> hueDeg
            DiffEditType.LIGHTING_SHIFT -> (if (rng.nextBoolean()) 1f else -1f) * (28f + 22f * subtletyFactor)
            DiffEditType.LOCAL_SCALE_WARP -> if (rng.nextBoolean()) 1.24f else 0.78f
            DiffEditType.LOCAL_FLIP -> if (rng.nextBoolean()) 1f else -1f
            else -> subtletyFactor
        }

        return DifferencePoint(
            id = id,
            normX = cx,
            normY = cy,
            visualRadius = visualRadius,
            hitRadius = hitRadius,
            editType = editType,
            paramA = paramA,
            paramB = satBoost,
            sourceNormX = srcX,
            sourceNormY = srcY
        )
    }
}
