package com.example.util

import com.example.model.Account
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

data class FaceMatchResult(
    val account: Account,
    val similarity: Double
)

object FaceRecognitionHelper {
    private const val MATCH_THRESHOLD = 0.91

    /**
     * Extracts a normalized 12-dimensional facial geometry vector from ML Kit landmarks
     * invariant to camera distance and slight head scale.
     */
    fun extractEmbedding(face: Face): List<Float>? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position ?: return null
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position ?: return null
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position ?: return null
        val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position ?: return null

        val eyeDist = hypot((rightEye.x - leftEye.x).toDouble(), (rightEye.y - leftEye.y).toDouble())
        if (eyeDist < 12.0) return null

        val midEyeX = (leftEye.x + rightEye.x) / 2f
        val midEyeY = (leftEye.y + rightEye.y) / 2f
        val mouthCenterX = (mouthLeft.x + mouthRight.x) / 2f
        val mouthCenterY = (mouthLeft.y + mouthRight.y) / 2f

        val box = face.boundingBox
        val boxW = box.width().coerceAtLeast(1).toDouble()
        val boxH = box.height().coerceAtLeast(1).toDouble()

        val leftCheek = face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position
        val rightCheek = face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position
        val cheekWidth = if (leftCheek != null && rightCheek != null) {
            hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()) / eyeDist
        } else {
            (boxW / eyeDist) * 0.78
        }

        val raw = listOf(
            (hypot((nose.x - leftEye.x).toDouble(), (nose.y - leftEye.y).toDouble()) / eyeDist).toFloat(),
            (hypot((nose.x - rightEye.x).toDouble(), (nose.y - rightEye.y).toDouble()) / eyeDist).toFloat(),
            (hypot((nose.x - midEyeX).toDouble(), (nose.y - midEyeY).toDouble()) / eyeDist).toFloat(),
            (hypot((mouthLeft.x - mouthRight.x).toDouble(), (mouthLeft.y - mouthRight.y).toDouble()) / eyeDist).toFloat(),
            (hypot((mouthBottom.x - nose.x).toDouble(), (mouthBottom.y - nose.y).toDouble()) / eyeDist).toFloat(),
            (hypot((mouthCenterX - midEyeX).toDouble(), (mouthCenterY - midEyeY).toDouble()) / eyeDist).toFloat(),
            (hypot((mouthLeft.x - leftEye.x).toDouble(), (mouthLeft.y - leftEye.y).toDouble()) / eyeDist).toFloat(),
            (hypot((mouthRight.x - rightEye.x).toDouble(), (mouthRight.y - rightEye.y).toDouble()) / eyeDist).toFloat(),
            cheekWidth.toFloat(),
            (boxW / boxH).toFloat(),
            ((abs(nose.y - midEyeY)) / boxH).toFloat(),
            ((abs(mouthBottom.y - nose.y)) / boxH).toFloat()
        )
        return normalize(raw)
    }

    fun encodeCsv(vector: List<Float>): String =
        vector.joinToString(",") { "%.5f".format(java.util.Locale.US, it) }

    fun decodeCsv(csv: String): List<Float>? {
        if (csv.isBlank()) return null
        val parsed = csv.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return if (parsed.size >= 10) normalize(parsed) else null
    }

    fun averageVectors(vectors: List<List<Float>>): List<Float>? {
        if (vectors.isEmpty()) return null
        val dim = vectors.first().size
        val sum = FloatArray(dim)
        vectors.forEach { vec ->
            if (vec.size == dim) {
                for (i in 0 until dim) sum[i] += vec[i]
            }
        }
        return normalize(sum.map { it / vectors.size })
    }

    fun findBestMatch(probe: List<Float>, candidates: List<Account>): FaceMatchResult? {
        var best: FaceMatchResult? = null
        for (acc in candidates) {
            if (!acc.active || acc.faceEmbeddingCsv.isBlank()) continue
            val enrolled = decodeCsv(acc.faceEmbeddingCsv) ?: continue
            val sim = cosineSimilarity(probe, enrolled)
            if (sim >= MATCH_THRESHOLD && (best == null || sim > best.similarity)) {
                best = FaceMatchResult(acc, sim)
            }
        }
        return best
    }

    fun cosineSimilarity(a: List<Float>, b: List<Float>): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    private fun normalize(v: List<Float>): List<Float> {
        val norm = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        return if (norm == 0f) v else v.map { it / norm }
    }
}
