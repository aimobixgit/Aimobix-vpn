package com.v2ray.ang.ui.compose

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GlassGeometryTest {

    @Test
    fun centerCropReturnsFullSourceForMatchingAspect() {
        val rect = centerCropRect(100, 100, 300, 300)
        assertEquals(CropRect(0, 0, 100, 100), rect)
    }

    @Test
    fun centerCropTrimsWiderSourceSymmetrically() {
        // Source 2:1, destination 1:1 -> keep full height, centered half width.
        val rect = centerCropRect(200, 100, 300, 300)
        assertEquals(CropRect(50, 0, 100, 100), rect)
    }

    @Test
    fun centerCropTrimsTallerSourceSymmetrically() {
        // Source 1:2, destination 1:1 -> keep full width, centered half height.
        val rect = centerCropRect(100, 200, 300, 300)
        assertEquals(CropRect(0, 50, 100, 100), rect)
    }

    @Test
    fun centerCropMatchesDestinationAspectRatio() {
        val rect = centerCropRect(1920, 1080, 1080, 2400)!!
        assertEquals(1080f / 2400f, rect.width.toFloat() / rect.height, 0.01f)
    }

    @Test
    fun centerCropRejectsNonPositiveDimensions() {
        assertNull(centerCropRect(0, 100, 100, 100))
        assertNull(centerCropRect(100, 0, 100, 100))
        assertNull(centerCropRect(100, 100, 0, 100))
        assertNull(centerCropRect(100, 100, 100, 0))
    }

    @Test
    fun circleContainsItsCenterAndInterior() {
        assertTrue(isInsideCircle(0f, 0f, 50f))
        assertTrue(isInsideCircle(30f, 40f, 50f))
        assertTrue(isInsideCircle(-49f, 0f, 50f))
    }

    @Test
    fun circleExcludesPointsOutsideRadius() {
        assertFalse(isInsideCircle(50.1f, 0f, 50f))
        assertFalse(isInsideCircle(30f, 40.1f, 50f))
        assertFalse(isInsideCircle(0f, -51f, 50f))
    }

    @Test
    fun circleRejectsNonPositiveRadius() {
        assertFalse(isInsideCircle(0f, 0f, 0f))
        assertFalse(isInsideCircle(0f, 0f, -10f))
    }
}
