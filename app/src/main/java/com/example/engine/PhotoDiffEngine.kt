package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.DiffEditType
import com.example.data.model.DifferencePoint
import com.example.data.model.LevelSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class RenderedPuzzlePair(
    val originalBitmap: Bitmap,
    val modifiedBitmap: Bitmap,
    val validatedSpec: LevelSpec
)

object PhotoDiffEngine {

    private const val RENDER_WIDTH = 1080
    private const val RENDER_HEIGHT = 720

    suspend fun renderLevelPair(
        sourceBitmap: Bitmap,
        spec: LevelSpec
    ): RenderedPuzzlePair = withContext(Dispatchers.Default) {
        val srcW = sourceBitmap.width
        val srcH = sourceBitmap.height

        val cropX = (spec.cropLeft * srcW).roundToInt().coerceIn(0, srcW - 2)
        val cropY = (spec.cropTop * srcH).roundToInt().coerceIn(0, srcH - 2)
        val cropW = (spec.cropWidth * srcW).roundToInt().coerceIn(2, srcW - cropX)
        val cropH = (spec.cropHeight * srcH).roundToInt().coerceIn(2, srcH - cropY)

        val cropped = Bitmap.createBitmap(sourceBitmap, cropX, cropY, cropW, cropH)
        val original = Bitmap.createScaledBitmap(cropped, RENDER_WIDTH, RENDER_HEIGHT, true)
        if (cropped !== original && cropped !== sourceBitmap) {
            cropped.recycle()
        }

        val w = original.width
        val h = original.height
        val origPixels = IntArray(w * h)
        original.getPixels(origPixels, 0, w, 0, 0, w, h)

        if (abs(spec.colorWarmth) > 0.01f) {
            applyWarmthGrade(origPixels, spec.colorWarmth)
            original.setPixels(origPixels, 0, w, 0, 0, w, h)
        }

        val modPixels = origPixels.copyOf()
        val validatedDiffs = mutableListOf<DifferencePoint>()

        for (diff in spec.differences) {
            applyPhotographicEdit(origPixels, modPixels, w, h, diff)
            val delta = measurePatchMeanDelta(origPixels, modPixels, w, h, diff)
            if (delta < 14f) {
                // Ensure every single difference is perceptually visible and fair
                val reinforced = diff.copy(
                    editType = DiffEditType.HUE_SHIFT,
                    paramA = if (diff.id % 2 == 0) 140f else -140f,
                    paramB = 1.35f
                )
                applyPhotographicEdit(origPixels, modPixels, w, h, reinforced)
                val secondDelta = measurePatchMeanDelta(origPixels, modPixels, w, h, reinforced)
                if (secondDelta < 12f) {
                    val lightingReinforced = reinforced.copy(
                        editType = DiffEditType.LIGHTING_SHIFT,
                        paramA = if (diff.id % 2 == 0) 58f else -58f
                    )
                    applyPhotographicEdit(origPixels, modPixels, w, h, lightingReinforced)
                    validatedDiffs.add(lightingReinforced)
                } else {
                    validatedDiffs.add(reinforced)
                }
            } else {
                validatedDiffs.add(diff)
            }
        }

        val modified = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        modified.setPixels(modPixels, 0, w, 0, 0, w, h)

        RenderedPuzzlePair(
            originalBitmap = original,
            modifiedBitmap = modified,
            validatedSpec = spec.copy(differences = validatedDiffs)
        )
    }

    private fun applyWarmthGrade(pixels: IntArray, warmth: Float) {
        val rAdj = (warmth * 22f).roundToInt()
        val bAdj = (-warmth * 22f).roundToInt()
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (((c shr 16) and 0xFF) + rAdj).coerceIn(0, 255)
            val g = (c shr 8) and 0xFF
            val b = ((c and 0xFF) + bAdj).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    private fun applyPhotographicEdit(
        orig: IntArray,
        mod: IntArray,
        w: Int,
        h: Int,
        diff: DifferencePoint
    ) {
        val cx = (diff.normX * w).roundToInt()
        val cy = (diff.normY * h).roundToInt()
        val rx = (diff.visualRadius * w * 0.92f).roundToInt().coerceAtLeast(10)
        val ry = (diff.visualRadius * w * 0.85f).roundToInt().coerceAtLeast(10)

        val sx = (diff.sourceNormX * w).roundToInt()
        val sy = (diff.sourceNormY * h).roundToInt()

        // Compute average luminance/color of surrounding border for tone matching
        val centerIdx = cy.coerceIn(0, h - 1) * w + cx.coerceIn(0, w - 1)
        val centerLuma = luma(orig[centerIdx])
        val hsv = FloatArray(3)

        val yStart = (cy - ry).coerceAtLeast(1)
        val yEnd = (cy + ry).coerceAtMost(h - 2)
        val xStart = (cx - rx).coerceAtLeast(1)
        val xEnd = (cx + rx).coerceAtMost(w - 2)

        for (y in yStart..yEnd) {
            val dy = (y - cy).toFloat() / ry.toFloat()
            val dy2 = dy * dy
            for (x in xStart..xEnd) {
                val dx = (x - cx).toFloat() / rx.toFloat()
                val distSq = dx * dx + dy2
                if (distSq >= 1f) continue

                val dist = sqrt(distSq)
                // Smooth cubic feathering so edges blend invisibly into real photo grain
                val feather = if (dist < 0.55f) {
                    1f
                } else {
                    val t = ((1f - dist) / 0.45f).coerceIn(0f, 1f)
                    t * t * (3f - 2f * t)
                }

                val dstIdx = y * w + x
                val basePixel = orig[dstIdx]

                val editedPixel = when (diff.editType) {
                    DiffEditType.CLONE_REMOVE, DiffEditType.CLONE_STAMP_ADD -> {
                        val sampleX = (sx + (x - cx)).coerceIn(0, w - 1)
                        val sampleY = (sy + (y - cy)).coerceIn(0, h - 1)
                        val sample = orig[sampleY * w + sampleX]
                        if (diff.editType == DiffEditType.CLONE_REMOVE) {
                            // Subtle luminance match to blend removed object cleanly into local surface
                            val dLuma = (luma(basePixel) - luma(sample)) * 0.35f
                            shiftBrightness(sample, dLuma)
                        } else {
                            sample
                        }
                    }

                    DiffEditType.HUE_SHIFT -> {
                        Color.colorToHSV(basePixel, hsv)
                        // Edge-aware strength preserves sky/background while recoloring foreground object
                        val lumaSimilarity = 1f - (abs(luma(basePixel) - centerLuma) / 145f).coerceIn(0f, 0.72f)
                        hsv[0] = ((hsv[0] + diff.paramA) % 360f + 360f) % 360f
                        hsv[1] = (hsv[1] * diff.paramB + 0.14f).coerceIn(0.18f, 0.95f)
                        val recolored = Color.HSVToColor(hsv)
                        blendRgb(basePixel, recolored, feather * lumaSimilarity)
                    }

                    DiffEditType.LOCAL_FLIP -> {
                        val flipX = if (diff.paramA > 0f) (cx - (x - cx)) else x
                        val flipY = if (diff.paramA <= 0f) (cy - (y - cy)) else y
                        val fx = flipX.coerceIn(0, w - 1)
                        val fy = flipY.coerceIn(0, h - 1)
                        orig[fy * w + fx]
                    }

                    DiffEditType.LIGHTING_SHIFT -> {
                        shiftBrightness(basePixel, diff.paramA * feather)
                    }

                    DiffEditType.LOCAL_SCALE_WARP -> {
                        val scale = diff.paramA.coerceIn(0.7f, 1.35f)
                        val wx = (cx + (x - cx) / scale).roundToInt().coerceIn(0, w - 1)
                        val wy = (cy + (y - cy) / scale).roundToInt().coerceIn(0, h - 1)
                        orig[wy * w + wx]
                    }

                    DiffEditType.DETAIL_SOFTEN -> {
                        // Box-blur / desaturate detail locally
                        val p1 = orig[y * w + (x - 2).coerceAtLeast(0)]
                        val p2 = orig[y * w + (x + 2).coerceAtMost(w - 1)]
                        val p3 = orig[(y - 2).coerceAtLeast(0) * w + x]
                        val p4 = orig[(y + 2).coerceAtMost(h - 1) * w + x]
                        val avg = average4(p1, p2, p3, p4)
                        Color.colorToHSV(avg, hsv)
                        hsv[1] = hsv[1] * 0.45f
                        Color.HSVToColor(hsv)
                    }
                }

                mod[dstIdx] = blendRgb(basePixel, editedPixel, feather)
            }
        }
    }

    private fun measurePatchMeanDelta(
        orig: IntArray,
        mod: IntArray,
        w: Int,
        h: Int,
        diff: DifferencePoint
    ): Float {
        val cx = (diff.normX * w).roundToInt()
        val cy = (diff.normY * h).roundToInt()
        val r = (diff.visualRadius * w * 0.65f).roundToInt().coerceAtLeast(6)
        var sum = 0L
        var count = 0
        for (y in (cy - r).coerceAtLeast(0)..(cy + r).coerceAtMost(h - 1)) {
            for (x in (cx - r).coerceAtLeast(0)..(cx + r).coerceAtMost(w - 1)) {
                val idx = y * w + x
                val a = orig[idx]
                val b = mod[idx]
                val dr = abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
                val dg = abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
                val db = abs((a and 0xFF) - (b and 0xFF))
                sum += (dr + dg + db)
                count++
            }
        }
        return if (count == 0) 0f else sum.toFloat() / (count * 3f)
    }

    private fun luma(argb: Int): Float {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    private fun shiftBrightness(argb: Int, delta: Float): Int {
        val d = delta.roundToInt()
        val r = (((argb shr 16) and 0xFF) + d).coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) + d).coerceIn(0, 255)
        val b = ((argb and 0xFF) + d).coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun blendRgb(a: Int, b: Int, t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        val inv = 1f - clamped
        val r = (((a shr 16) and 0xFF) * inv + ((b shr 16) and 0xFF) * clamped).roundToInt().coerceIn(0, 255)
        val g = (((a shr 8) and 0xFF) * inv + ((b shr 8) and 0xFF) * clamped).roundToInt().coerceIn(0, 255)
        val bl = ((a and 0xFF) * inv + (b and 0xFF) * clamped).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }

    private fun average4(p1: Int, p2: Int, p3: Int, p4: Int): Int {
        val r = (((p1 shr 16) and 0xFF) + ((p2 shr 16) and 0xFF) + ((p3 shr 16) and 0xFF) + ((p4 shr 16) and 0xFF)) / 4
        val g = (((p1 shr 8) and 0xFF) + ((p2 shr 8) and 0xFF) + ((p3 shr 8) and 0xFF) + ((p4 shr 8) and 0xFF)) / 4
        val b = ((p1 and 0xFF) + (p2 and 0xFF) + (p3 and 0xFF) + (p4 and 0xFF)) / 4
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
