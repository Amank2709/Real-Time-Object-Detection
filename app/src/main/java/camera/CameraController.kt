package com.aman.real_timeobjectdetectionapp.camera

import android.content.Context
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.aman.real_timeobjectdetectionapp.ui.OverlayView
import java.util.concurrent.Executors

class CameraController(
    private val context: Context,
    private val previewView: PreviewView,
    private val lifecycleOwner: LifecycleOwner,
    overlayView: OverlayView,
    onDetectionError: () -> Unit
) {

    private val analysisExecutor = Executors.newSingleThreadExecutor()

    private val analyzer = FrameAnalyzer(context, overlayView, onDetectionError)
    private var closed = false

    fun setDetectionEnabled(enabled: Boolean) = analyzer.setEnabled(enabled)

    fun close() {
        closed = true
        analyzer.setEnabled(false)
        analysisExecutor.execute { analyzer.close() }
        analysisExecutor.shutdown()
    }

    fun startCamera() {

        previewView.scaleType = PreviewView.ScaleType.FIT_CENTER

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({

            if (closed) return@addListener
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .build()
            preview.setSurfaceProvider(previewView.surfaceProvider)

            val imageAnalysis = ImageAnalysis.Builder()
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            imageAnalysis.setAnalyzer(
                analysisExecutor,
                analyzer
            )

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            cameraProvider.unbindAll()

            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageAnalysis
            )

        }, ContextCompat.getMainExecutor(context))
    }
}
