package com.aetherx.gesture

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.aetherx.gesture.control.AirControlService
import com.aetherx.gesture.gesture.GestureClassifier
import com.aetherx.gesture.gesture.GestureId
import com.aetherx.gesture.overlay.HandOverlayView
import com.aetherx.gesture.sync.AetherProfile
import com.aetherx.gesture.sync.SyncRepository
import com.aetherx.gesture.tracking.HandLandmarkerHelper
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity(), HandLandmarkerHelper.LandmarkerListener {
    private lateinit var previewView: PreviewView
    private lateinit var overlayView: HandOverlayView
    private lateinit var gestureLabel: TextView
    private lateinit var telemetryLabel: TextView
    private lateinit var toggleControlBtn: Button
    private lateinit var switchCameraBtn: Button
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var syncRepository: SyncRepository
    private lateinit var gestureClassifier: GestureClassifier
    private var handLandmarkerHelper: HandLandmarkerHelper? = null
    private var lensFacing = CameraSelector.LENS_FACING_FRONT
    private var isControlActive = true
    private var activeProfile = AetherProfile()
    private var lastFrameTimestamp = System.currentTimeMillis()

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startCameraPipeline() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        previewView = findViewById(R.id.cameraPreview)
        overlayView = findViewById(R.id.handOverlay)
        gestureLabel = findViewById(R.id.gestureLabel)
        telemetryLabel = findViewById(R.id.telemetryLabel)
        toggleControlBtn = findViewById(R.id.toggleControlBtn)
        switchCameraBtn = findViewById(R.id.switchCameraBtn)
        cameraExecutor = Executors.newSingleThreadExecutor()
        syncRepository = SyncRepository(applicationContext)
        gestureClassifier = GestureClassifier()
        lifecycleScope.launch { syncRepository.profileFlow.collect { activeProfile = it } }
        toggleControlBtn.setOnClickListener {
            if (AirControlService.instance == null) {
                Toast.makeText(this, "Enable AETHER-X in Accessibility settings, then return here", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } else {
                isControlActive = !isControlActive
                updateControlButton()
            }
        }
        switchCameraBtn.setOnClickListener {
            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT)
                CameraSelector.LENS_FACING_BACK else CameraSelector.LENS_FACING_FRONT
            startCameraPipeline()
        }
        handLandmarkerHelper = HandLandmarkerHelper(this, activeProfile.maxHands, this)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
            startCameraPipeline()
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    override fun onResume() {\n        super.onResume()\n        updateControlButton()\n    }\n\n    private fun updateControlButton() {\n        val enabled = AirControlService.instance != null\n        toggleControlBtn.text = when {\n            !enabled -> "Enable Air Control"\n            isControlActive -> "Stop Control"\n            else -> "Start Control"\n        }\n    }\n\n    private fun startCameraPipeline() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build().also { analysis ->
                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        handLandmarkerHelper?.detectLiveStream(imageProxy, lensFacing == CameraSelector.LENS_FACING_FRONT)
                    }
                }
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(this, selector, preview, analyzer)
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onResults(resultBundle: HandLandmarkerHelper.ResultBundle) {
        val now = System.currentTimeMillis()
        val fps = (1000f / (now - lastFrameTimestamp).coerceAtLeast(1L)).toInt()
        lastFrameTimestamp = now
        val firstHand = resultBundle.result.landmarks().firstOrNull()
        val classification = firstHand?.let {
            gestureClassifier.classify(it, activeProfile.sensitivity, activeProfile.trackingSpeed,
                lensFacing == CameraSelector.LENS_FACING_FRONT, now)
        }
        runOnUiThread {
            overlayView.updateLandmarks(resultBundle.result, resultBundle.inputImageWidth,
                resultBundle.inputImageHeight, lensFacing == CameraSelector.LENS_FACING_FRONT)
            gestureLabel.text = classification?.gesture?.displayName ?: "Tracking Standby"
            telemetryLabel.text = "$fps FPS  ·  ${resultBundle.inferenceTimeMs} ms  ·  ${resultBundle.result.landmarks().size} Hands"
            if (isControlActive && classification != null) dispatchAirControl(classification)
        }
    }

    private fun dispatchAirControl(result: GestureClassifier.Result) {
        val service = AirControlService.instance ?: return
        val screenW = resources.displayMetrics.widthPixels.toFloat()
        val screenH = resources.displayMetrics.heightPixels.toFloat()
        val cursorX = result.cursorX * screenW
        val cursorY = result.cursorY * screenH
        when (result.gesture) {
            GestureId.INDEX_FINGER -> service.moveCursor(cursorX, cursorY)
            GestureId.PINCH -> { service.performAirTap(cursorX, cursorY); vibratePulse(18L) }
            GestureId.SWIPE_LEFT -> { service.performAirSwipe(screenW*.8f, screenH*.5f, screenW*.2f, screenH*.5f); vibratePulse(22L) }
            GestureId.SWIPE_RIGHT -> { service.performAirSwipe(screenW*.2f, screenH*.5f, screenW*.8f, screenH*.5f); vibratePulse(22L) }
            else -> Unit
        }
    }

    private fun vibratePulse(durationMs: Long) {
        if (!activeProfile.vibrationEnabled) return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        else { @Suppress("DEPRECATION") getSystemService(Vibrator::class.java) }
        vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    override fun onError(error: String) { runOnUiThread { gestureLabel.text = error } }
    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        handLandmarkerHelper?.close()
    }
}