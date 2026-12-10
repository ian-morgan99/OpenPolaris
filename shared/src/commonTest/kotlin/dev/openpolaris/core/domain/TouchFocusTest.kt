package dev.openpolaris.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Coordinate-normalization contract tests for touch focus (issue #92):
 * letterboxed Fit mapping, edge clamping, degenerate geometry.
 */
class TouchFocusTest {

    @Test
    fun centreTapMapsToCentre() {
        val p = TouchFocus.normalize(500f, 250f, 1000f, 500f, imageAspect = 2f)
        assertEquals(TouchFocus.Point(500, 500), p)
    }

    @Test
    fun topLeftTapMapsToOrigin() {
        val p = TouchFocus.normalize(0f, 0f, 1000f, 500f, imageAspect = 2f)
        assertEquals(TouchFocus.Point(0, 0), p)
    }

    @Test
    fun letterboxBarsClampToImageEdge() {
        // Container 1000x500 (2:1), image 16:9 (~1.78): width-constrained,
        // bars top/bottom. A tap at the very top clamps to y=0.
        val top = TouchFocus.normalize(500f, 0f, 1000f, 500f, imageAspect = 16f / 9f)
        assertEquals(0, top?.y)
        val bottom = TouchFocus.normalize(500f, 500f, 1000f, 500f, imageAspect = 16f / 9f)
        assertEquals(1000, bottom?.y)
    }

    @Test
    fun sideBarsClampToImageEdge() {
        // Container 1000x500 (2:1), image 4:3 (~1.33): height-constrained,
        // bars left/right. Tap at far left clamps to x=0.
        val left = TouchFocus.normalize(0f, 250f, 1000f, 500f, imageAspect = 4f / 3f)
        assertEquals(0, left?.x)
        val right = TouchFocus.normalize(1000f, 250f, 1000f, 500f, imageAspect = 4f / 3f)
        assertEquals(1000, right?.x)
    }

    @Test
    fun quarterPointMapsProportionally() {
        val p = TouchFocus.normalize(250f, 125f, 1000f, 500f, imageAspect = 2f)
        assertEquals(TouchFocus.Point(250, 250), p)
    }

    @Test
    fun degenerateGeometryReturnsNull() {
        assertNull(TouchFocus.normalize(10f, 10f, 0f, 500f, 2f))
        assertNull(TouchFocus.normalize(10f, 10f, 1000f, 0f, 2f))
        assertNull(TouchFocus.normalize(10f, 10f, 1000f, 500f, 0f))
    }

    @Test
    fun pointRejectsOutOfRange() {
        assertTrue(runCatching { TouchFocus.Point(1001, 0) }.isFailure)
        assertTrue(runCatching { TouchFocus.Point(0, -1) }.isFailure)
    }

    @Test
    fun supportFailsClosedUntilFirmwareExists() {
        assertTrue(!TouchFocusSupport.SUPPORTED)
    }
}
