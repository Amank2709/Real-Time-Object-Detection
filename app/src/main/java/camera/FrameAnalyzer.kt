package com.aman.real_timeobjectdetectionapp.camera

import android.content.Context
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.aman.real_timeobjectdetectionapp.ui.OverlayView
import core.ImageUtils
import detection.YoloDetector

class FrameAnalyzer(
    private val context: Context,
    private val overlayView: OverlayView,
    private val onDetectionError: () -> Unit
) : ImageAnalysis.Analyzer {
    private var detector: YoloDetector? = null
    @Volatile private var enabled = true
    @Volatile private var generation = 0L

    fun setEnabled(value: Boolean) {
        generation++
        enabled = value
        if (!value) overlayView.setDetections(emptyList(), 1, 1)
    }

    override fun analyze(image: ImageProxy) {
        val frameGeneration = generation
        try {
            if (!enabled) return
            val model = detector ?: YoloDetector(context).also {
                detector = it
                it.loadModel("yolov8s.tflite")
            }
            val bitmap = ImageUtils.imageProxyToBitmap(image)
            val width = bitmap.width
            val height = bitmap.height
            val detections = model.runInference(bitmap)
            overlayView.post {
                if (enabled && generation == frameGeneration) {
                    overlayView.setDetections(detections, width, height)
                }
            }
        } catch (e: Exception) {
            Log.e("FrameAnalyzer", "Detection failed", e)
            close()
            overlayView.post {
                if (generation == frameGeneration) {
                    onDetectionError()
                }
            }
        } finally {
            image.close()
        }
    }

    fun close() {
        detector?.close()
        detector = null
    }
}
