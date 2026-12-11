package com.aetherx.gesture.gesture

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.abs
import kotlin.math.hypot

enum class GestureId(val displayName: String) {
    OPEN_PALM("Open Palm — Start/Activate"), CLOSED_FIST("Closed Fist — Stop/Deactivate"),
    THUMBS_UP("Thumbs Up — Confirm"), THUMBS_DOWN("Thumbs Down — Cancel"),
    VICTORY_SIGN("Victory Sign — Special Mode"), INDEX_FINGER("Index Finger — Cursor Control"),
    PINCH("Pinch Gesture — Select/Click"), SWIPE_LEFT("Swipe Left — Previous"),
    SWIPE_RIGHT("Swipe Right — Next")
}
class GestureClassifier {
    data class Result(val gesture: GestureId?, val cursorX: Float, val cursorY: Float, val isPinching: Boolean)
    private data class MotionPoint(val x: Float, val y: Float, val t: Long)
    private val history = ArrayDeque<MotionPoint>()
    private var lastSwipeTime = 0L
    private var smoothX = 0.5f
    private var smoothY = 0.5f

    fun classify(landmarks: List<NormalizedLandmark>, sensitivity: Float, trackingSpeed: Float,
        mirrored: Boolean, timestampMs: Long): Result {
        val wrist = landmarks[0]
        val thumbTip = landmarks[4]
        val thumbIp = landmarks[3]
        val indexTip = landmarks[8]
        val palmScale = dist(landmarks[5], landmarks[17]).coerceAtLeast(0.05f)
        val pinchRatio = dist(thumbTip, indexTip) / palmScale
        val isPinching = pinchRatio < (0.32f + sensitivity * 0.22f)
        val thumbExt = dist(thumbTip, landmarks[17]) > dist(thumbIp, landmarks[17]) * 1.04f
        val indexExt = isExtended(landmarks, 5, 6, 8)
        val middleExt = isExtended(landmarks, 9, 10, 12)
        val ringExt = isExtended(landmarks, 13, 14, 16)
        val pinkyExt = isExtended(landmarks, 17, 18, 20)
        val rawX = if (mirrored) 1f - indexTip.x() else indexTip.x()
        val rawY = indexTip.y()
        val alpha = (0.14f + trackingSpeed * 0.66f).coerceIn(0.14f, 0.95f)
        smoothX += (rawX - smoothX) * alpha
        smoothY += (rawY - smoothY) * alpha
        val palmX = if (mirrored) 1f - (wrist.x() + landmarks[9].x()) * 0.5f else (wrist.x() + landmarks[9].x()) * 0.5f
        val palmY = (wrist.y() + landmarks[9].y()) * 0.5f
        history.addLast(MotionPoint(palmX, palmY, timestampMs))
        while (history.isNotEmpty() && timestampMs - history.first().t > 260L) history.removeFirst()
        var gesture: GestureId? = null
        if (history.size >= 4 && timestampMs - lastSwipeTime > 520L) {
            val dx = palmX - history.first().x
            val dy = palmY - history.first().y
            val threshold = 0.25f - sensitivity * 0.09f
            if (abs(dx) > threshold && abs(dx) > abs(dy) * 1.55f) {
                gesture = if (dx > 0f) GestureId.SWIPE_RIGHT else GestureId.SWIPE_LEFT
                lastSwipeTime = timestampMs
                history.clear()
            }
        }
        if (gesture == null) {
            val fourCurled = !indexExt && !middleExt && !ringExt && !pinkyExt
            gesture = when {
                isPinching && !fourCurled -> GestureId.PINCH
                fourCurled && thumbExt && (thumbIp.y() - thumbTip.y()) / palmScale > 0.26f -> GestureId.THUMBS_UP
                fourCurled && thumbExt && (thumbIp.y() - thumbTip.y()) / palmScale < -0.26f -> GestureId.THUMBS_DOWN
                fourCurled -> GestureId.CLOSED_FIST
                indexExt && middleExt && ringExt && pinkyExt && thumbExt -> GestureId.OPEN_PALM
                indexExt && middleExt && !ringExt && !pinkyExt -> GestureId.VICTORY_SIGN
                indexExt && !middleExt && !ringExt && !pinkyExt -> GestureId.INDEX_FINGER
                else -> null
            }
        }
        return Result(gesture, smoothX.coerceIn(0f, 1f), smoothY.coerceIn(0f, 1f), isPinching)
    }
    private fun isExtended(lm: List<NormalizedLandmark>, mcp: Int, pip: Int, tip: Int): Boolean {
        val wrist = lm[0]
        return dist(lm[tip], wrist) > dist(lm[pip], wrist) * 1.05f &&
            dist(lm[tip], wrist) > dist(lm[mcp], wrist) * 1.15f
    }
    private fun dist(a: NormalizedLandmark, b: NormalizedLandmark): Float =
        hypot(a.x() - b.x(), a.y() - b.y())
}
