package com.aetherx.gesture.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandOverlayView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private var latestResult: HandLandmarkerResult? = null
    private var mirrored = true
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22D3EE"); strokeWidth = 6f
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8"); style = Paint.Style.FILL
    }
    private val tipRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; strokeWidth = 3f; style = Paint.Style.STROKE
    }
    fun updateLandmarks(result: HandLandmarkerResult, imageWidth: Int, imageHeight: Int, mirrored: Boolean) {
        this.latestResult = result; this.mirrored = mirrored; invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val result = latestResult ?: return
        for (hand in result.landmarks()) {
            HandLandmarker.HAND_CONNECTIONS.forEach { connection ->
                val start = hand[connection.start()]; val end = hand[connection.end()]
                val sx = (if (mirrored) 1f - start.x() else start.x()) * width
                val sy = start.y() * height
                val ex = (if (mirrored) 1f - end.x() else end.x()) * width
                val ey = end.y() * height
                canvas.drawLine(sx, sy, ex, ey, linePaint)
            }
            hand.forEachIndexed { idx, lm ->
                val cx = (if (mirrored) 1f - lm.x() else lm.x()) * width
                val cy = lm.y() * height
                val radius = if (idx in setOf(4, 8, 12, 16, 20)) 11f else 7f
                canvas.drawCircle(cx, cy, radius, pointPaint)
                if (idx in setOf(4, 8, 12, 16, 20)) canvas.drawCircle(cx, cy, radius + 3f, tipRingPaint)
            }
        }
    }
}
