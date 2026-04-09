package detection

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class YoloDetector(private val context: Context) {

    companion object {
        private const val TAG = "YoloDetector"
        private const val INPUT_SIZE = 640
        private const val CONF_THRESHOLD = 0.35f
        private const val IOU_THRESHOLD = 0.5f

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

    fun loadModel(modelName: String) {
        val model = loadModelFile(modelName)
        interpreter = Interpreter(model)

        val inputTensor = interpreter!!.getInputTensor(0)
        val outputTensor = interpreter!!.getOutputTensor(0)
        Log.d(TAG, "TFLite Interpreter initialized")
        Log.d(TAG, "Input shape: ${inputTensor.shape().contentToString()}, dtype: ${inputTensor.dataType()}")
        Log.d(TAG, "Output shape: ${outputTensor.shape().contentToString()}, dtype: ${outputTensor.dataType()}")
    }

    fun runInference(bitmap: Bitmap): List<Detection> {

        val results = mutableListOf<Detection>()
        if (interpreter == null) return results

        val resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true)

        val inputBuffer =
            ByteBuffer.allocateDirect(1 * INPUT_SIZE * INPUT_SIZE * 3 * 4)
        inputBuffer.order(ByteOrder.nativeOrder())

        for (y in 0 until INPUT_SIZE) {
            for (x in 0 until INPUT_SIZE) {
                val px = resized.getPixel(x, y)

                inputBuffer.putFloat(((px shr 16) and 0xFF) / 255f)
                inputBuffer.putFloat(((px shr 8) and 0xFF) / 255f)
                inputBuffer.putFloat((px and 0xFF) / 255f)
            }
        }

        val output = Array(1) { Array(84) { FloatArray(8400) } }

        interpreter?.run(inputBuffer, output)

        // Debug: find max class score across all predictions
        var maxScore = 0f
        var maxIdx = 0
        var maxCls = 0
        for (i in 0 until 8400) {
            for (c in 4 until 84) {
                if (output[0][c][i] > maxScore) {
                    maxScore = output[0][c][i]
                    maxIdx = i
                    maxCls = c - 4
                }
            }
        }
        Log.d(TAG, "Max class score: $maxScore, class: $maxCls, idx: $maxIdx, cx=${output[0][0][maxIdx]}, cy=${output[0][1][maxIdx]}, w=${output[0][2][maxIdx]}, h=${output[0][3][maxIdx]}")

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

                // Coordinates are normalized (0-1), scale to model input size
                val left = (cx - w / 2f) * INPUT_SIZE
                val top = (cy - h / 2f) * INPUT_SIZE
                val right = (cx + w / 2f) * INPUT_SIZE
                val bottom = (cy + h / 2f) * INPUT_SIZE

                val className = if (bestClass in LABELS.indices) LABELS[bestClass] else "class_$bestClass"

                results.add(
                    Detection(left, top, right, bottom, bestScore, bestClass, className)
                )
            }
        }

        Log.d(TAG, "Raw detections above threshold: ${results.size}")
        val nmsResults = applyNms(results)
        Log.d(TAG, "After NMS: ${nmsResults.size}")
        return nmsResults
    }

    private fun applyNms(detections: List<Detection>): List<Detection> {
        val sorted = detections.sortedByDescending { it.score }
        val selected = mutableListOf<Detection>()
        val active = BooleanArray(sorted.size) { true }

        for (i in sorted.indices) {
            if (!active[i]) continue
            selected.add(sorted[i])
            for (j in i + 1 until sorted.size) {
                if (!active[j]) continue
                if (iou(sorted[i], sorted[j]) > IOU_THRESHOLD) {
                    active[j] = false
                }
            }
        }
        return selected
    }

    private fun iou(a: Detection, b: Detection): Float {
        val x1 = maxOf(a.left, b.left)
        val y1 = maxOf(a.top, b.top)
        val x2 = minOf(a.right, b.right)
        val y2 = minOf(a.bottom, b.bottom)
        val intersection = maxOf(0f, x2 - x1) * maxOf(0f, y2 - y1)
        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        val union = areaA + areaB - intersection
        return if (union > 0f) intersection / union else 0f
    }

    private fun loadModelFile(modelName: String): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(modelName)
        val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        return fileChannel.map(
            FileChannel.MapMode.READ_ONLY,
            fileDescriptor.startOffset,
            fileDescriptor.declaredLength
        )
    }
}
