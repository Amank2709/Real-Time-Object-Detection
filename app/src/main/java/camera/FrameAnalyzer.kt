package com.aman.real_timeobjectdetectionapp.camera

import android.annotation.SuppressLint
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.aman.real_timeobjectdetectionapp.ui.OverlayView
import core.ImageUtils
import detection.YoloDetector

class FrameAnalyzer(
    private val yoloDetector: YoloDetector,
    private val overlayView: OverlayView
) : ImageAnalysis.Analyzer {

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(image: ImageProxy) {

        val bitmap = ImageUtils.imageProxyToBitmap(image)

        val detections = yoloDetector.runInference(bitmap)

        overlayView.post {
            overlayView.setDetections(detections)
        }

        image.close()
    }
}
