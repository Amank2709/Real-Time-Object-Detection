package com.aman.real_timeobjectdetectionapp.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import detection.Detection

class OverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val boxPaint = Paint().apply {
        color = Color.RED
        strokeWidth = 6f
        style = Paint.Style.STROKE
    }

    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 40f
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val textBgPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.FILL
    }

    private var detections: List<Detection> = emptyList()

    fun setDetections(list: List<Detection>) {
        detections = list
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val scaleX = width / 640f
        val scaleY = height / 640f

        for (det in detections) {

            val left = det.left * scaleX
            val top = det.top * scaleY
            val right = det.right * scaleX
            val bottom = det.bottom * scaleY

            canvas.drawRect(left, top, right, bottom, boxPaint)

            val label = "${det.className} ${(det.score * 100).toInt()}%"
            val textWidth = textPaint.measureText(label)
            val textHeight = textPaint.textSize

            canvas.drawRect(left, top - textHeight - 4f, left + textWidth + 8f, top, textBgPaint)
            canvas.drawText(label, left + 4f, top - 4f, textPaint)
        }
    }

}
