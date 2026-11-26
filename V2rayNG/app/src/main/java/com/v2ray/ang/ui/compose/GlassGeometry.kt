package com.v2ray.ang.ui.compose

/**
 * Pure geometry math for the fake backdrop-blur glass system. Kept free of Compose and Android
 * imports so it stays JVM-testable.
 */
data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Center-crop rectangle of a [srcWidth] x [srcHeight] source that matches the
 * [dstWidth] x [dstHeight] destination aspect ratio (the same math as ContentScale.Crop):
 * keeps the larger relative dimension and trims the other symmetrically.
 * Returns null for non-positive dimensions.
 */
internal fun centerCropRect(srcWidth: Int, srcHeight: Int, dstWidth: Int, dstHeight: Int): CropRect? {
    if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0 || dstHeight <= 0) return null
    val srcRatio = srcWidth.toFloat() / srcHeight
    val dstRatio = dstWidth.toFloat() / dstHeight
    return if (srcRatio > dstRatio) {
        val width = (srcHeight * dstRatio).toInt().coerceIn(1, srcWidth)
        CropRect((srcWidth - width) / 2, 0, width, srcHeight)
    } else {
        val height = (srcWidth / dstRatio).toInt().coerceIn(1, srcHeight)
        CropRect(0, (srcHeight - height) / 2, srcWidth, height)
    }
}

/** True when the point offset by ([dx], [dy]) from a circle's center lies within its [radius]. */
internal fun isInsideCircle(dx: Float, dy: Float, radius: Float): Boolean =
    radius > 0f && dx * dx + dy * dy <= radius * radius
