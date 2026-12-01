package detection

data class Detection(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val score: Float,
    val classId: Int,
    val className: String
)

internal fun suppressDuplicates(detections: List<Detection>, iouThreshold: Float): List<Detection> {
    val sorted = detections.sortedByDescending { it.score }
    val selected = mutableListOf<Detection>()
    val active = BooleanArray(sorted.size) { true }

    for (i in sorted.indices) {
        if (!active[i]) continue
        selected.add(sorted[i])
        for (j in i + 1 until sorted.size) {
            if (!active[j] || sorted[i].classId != sorted[j].classId) continue
            if (iou(sorted[i], sorted[j]) > iouThreshold) {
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
