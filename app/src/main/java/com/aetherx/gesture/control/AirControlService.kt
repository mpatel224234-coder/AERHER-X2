package com.aetherx.gesture.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class AirControlService : AccessibilityService() {
    companion object {
        @Volatile var instance: AirControlService? = null
            private set
    }
    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    fun moveCursor(x: Float, y: Float) {
        // Updates floating cursor overlay coordinates when SYSTEM_ALERT_WINDOW is granted
    }
    fun performAirTap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }
    fun performAirSwipe(startX: Float, startY: Float, endX: Float, endY: Float) {
        val path = Path().apply { moveTo(startX, startY); lineTo(endX, endY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 180L)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }
    override fun onDestroy() { super.onDestroy(); instance = null }
}
