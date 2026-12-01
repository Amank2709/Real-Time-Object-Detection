package detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Color
import android.util.Log
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class YoloDetector(private val context: Context) {

    companion object {
        private const val TAG = "YoloDetector"
        private const val INPUT_SIZE = 640
        private const val CONF_THRESHOLD = 0.45f
        private const val IOU_THRESHOLD = 0.45f

        private val LABELS = arrayOf(
            "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck", "boat",
            "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat",
            "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe", "backpack",
            "umbrella", "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard", "sports ball",
            "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket",
            "bottle", "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple",
            "sandwich", "orange", "broccoli", "carrot", "hot dog", "pizza", "donut", "cake",
            "chair", "couch", "potted plant", "bed", "dining table", "toilet", "tv", "laptop",
            "mouse", "remote", "keyboard", "cell phone", "microwave", "oven", "toaster", "sink",
            "refrigerator", "book", "clock", "vase", "scissors", "teddy bear", "hair drier",
            "toothbrush"
        )
    }

    private var interpreter: Interpreter? = null
    private var gpuDelegate: GpuDelegate? = null

    private val letterboxed = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(letterboxed)
    private val target = Rect()
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
    private val inputBuffer = ByteBuffer.allocateDirect(pixels.size * 3 * Float.SIZE_BYTES)
        .order(ByteOrder.nativeOrder())
    private val output = Array(1) { Array(84) { FloatArray(8400) } }

    fun loadModel(modelName: String) {
        val model = loadModelFile(modelName)
        try {
            val delegate = GpuDelegate()
            gpuDelegate = delegate
            interpreter = Interpreter(model, Interpreter.Options().addDelegate(delegate))
            return
        } catch (e: RuntimeException) {
            Log.w(TAG, "GPU initialization failed", e)
        } catch (e: LinkageError) {
            Log.w(TAG, "GPU library unavailable", e)
        }
        gpuDelegate?.close()
        gpuDelegate = null
        interpreter = Interpreter(model, Interpreter.Options().setNumThreads(2))
    }

    fun runInference(bitmap: Bitmap): List<Detection> {
        val results = mutableListOf<Detection>()
        val imgW = bitmap.width
        val imgH = bitmap.height
        val scale = minOf(INPUT_SIZE.toFloat() / imgW, INPUT_SIZE.toFloat() / imgH)
        val newW = (imgW * scale).toInt()
        val newH = (imgH * scale).toInt()
        val padLeft = (INPUT_SIZE - newW) / 2
        val padTop = (INPUT_SIZE - newH) / 2

        canvas.drawColor(Color.rgb(114, 114, 114))
        target.set(padLeft, padTop, padLeft + newW, padTop + newH)
        canvas.drawBitmap(bitmap, null, target, filter)
        letterboxed.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)

        inputBuffer.clear()
        for (px in pixels) {
            inputBuffer.putFloat(((px shr 16) and 0xFF) / 255f)
            inputBuffer.putFloat(((px shr 8) and 0xFF) / 255f)
            inputBuffer.putFloat((px and 0xFF) / 255f)
        }
        inputBuffer.rewind()
        checkNotNull(interpreter).run(inputBuffer, output)

        for (i in 0 until 8400) {
            var bestClass = -1
            var bestScore = 0f

            for (c in 4 until 84) {
                val score = output[0][c][i]
                if (score > bestScore) {
                    bestScore = score
                    bestClass = c - 4
                }
            }

            if (bestScore > CONF_THRESHOLD) {
                val cx = output[0][0][i]
                val cy = output[0][1][i]
                val w = output[0][2][i]
                val h = output[0][3][i]

                val left = ((cx - w / 2f) * INPUT_SIZE - padLeft) / scale
                val top = ((cy - h / 2f) * INPUT_SIZE - padTop) / scale
                val right = ((cx + w / 2f) * INPUT_SIZE - padLeft) / scale
                val bottom = ((cy + h / 2f) * INPUT_SIZE - padTop) / scale

                val className = if (bestClass in LABELS.indices) LABELS[bestClass] else "class_$bestClass"

                results.add(
                    Detection(left, top, right, bottom, bestScore, bestClass, className)
                )
            }
        }

        return suppressDuplicates(results, IOU_THRESHOLD)
    }

    fun close() {
        interpreter?.close()
        gpuDelegate?.close()
    }

    private fun loadModelFile(modelName: String): MappedByteBuffer {
        return context.assets.openFd(modelName).use { asset ->
            FileInputStream(asset.fileDescriptor).use { stream ->
                stream.channel.map(FileChannel.MapMode.READ_ONLY, asset.startOffset, asset.declaredLength)
            }
        }
    }
}
