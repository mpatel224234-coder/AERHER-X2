package com.aetherx.gesture.tracking

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandLandmarkerHelper(
    private val context: Context,
    private val maxNumHands: Int = 2,
    private val listener: LandmarkerListener
) {
    private var handLandmarker: HandLandmarker? = null
    interface LandmarkerListener {
        fun onResults(resultBundle: ResultBundle)
        fun onError(error: String)
    }
    data class ResultBundle(val result: HandLandmarkerResult, val inferenceTimeMs: Long,
        val inputImageHeight: Int, val inputImageWidth: Int)
    init { setupHandLandmarker(Delegate.GPU) }
    private fun setupHandLandmarker(delegate: Delegate) {
        try {
            val baseOptions = BaseOptions.builder().setDelegate(delegate)
                .setModelAssetPath("hand_landmarker.task").build()
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions).setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(maxNumHands).setMinHandDetectionConfidence(0.52f)
                .setMinHandPresenceConfidence(0.50f).setMinTrackingConfidence(0.50f)
                .setResultListener(this::returnLivestreamResult)
                .setErrorListener { e -> listener.onError(e.message ?: "Landmarker error") }.build()
            handLandmarker = HandLandmarker.createFromOptions(context, options)
        } catch (e: Exception) {
            if (delegate == Delegate.GPU) setupHandLandmarker(Delegate.CPU)
            else listener.onError("Offline model init failed: ${e.message}")
        }
    }
    fun detectLiveStream(imageProxy: ImageProxy, isFrontCamera: Boolean) {
        val frameTime = SystemClock.uptimeMillis()
        val bitmapBuffer = Bitmap.createBitmap(imageProxy.width, imageProxy.height, Bitmap.Config.ARGB_8888)
        imageProxy.use { bitmapBuffer.copyPixelsFromBuffer(imageProxy.planes[0].buffer) }
        val matrix = Matrix().apply {
            postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
            if (isFrontCamera) postScale(-1f, 1f, imageProxy.width / 2f, imageProxy.height / 2f)
        }
        val rotatedBitmap = Bitmap.createBitmap(bitmapBuffer, 0, 0, bitmapBuffer.width, bitmapBuffer.height, matrix, true)
        val mpImage = BitmapImageBuilder(rotatedBitmap).build()
        handLandmarker?.detectAsync(mpImage, frameTime)
    }
    private fun returnLivestreamResult(result: HandLandmarkerResult, input: MPImage) {
        val inferenceTime = SystemClock.uptimeMillis() - result.timestampMs()
        listener.onResults(ResultBundle(result, inferenceTime.coerceAtLeast(1L), input.height, input.width))
    }
    fun close() { handLandmarker?.close(); handLandmarker = null }
}
