package dev.openpolaris.core.domain

/**
 * Touch-focus coordinate contract (issues #92/#93, app side).
 *
 * The user taps a point on the live view; the tap is normalized to
 * 0..1000 per axis (top-left origin) accounting for letterboxing of the
 * `ContentScale.Fit` preview inside its container. The normalized point
 * is what the (future) firmware AF-position command will carry; today
 * no firmware command exists, so [TouchFocusSupport] fails closed:
 * the UI shows the selected point but never claims the camera focused.
 *
 * Pure math, no Compose types, so it is unit-testable in commonTest.
 */
object TouchFocus {

    /** Normalized coordinate range per axis (inclusive). */
    const val MAX = 1000

    data class Point(val x: Int, val y: Int) {
        init {
            require(x in 0..MAX && y in 0..MAX) { "touch-focus point out of range: $x,$y" }
        }
    }

    /**
     * Maps a tap at ([tapX], [tapY]) inside a container of
     * ([containerW] x [containerH]) px to a normalized point, given the
     * image aspect ratio [imageAspect] (width/height). The image is
     * letterboxed (Fit): taps in the letterbox bars clamp to the nearest
     * image edge. Returns null for degenerate geometry.
     */
    fun normalize(
        tapX: Float,
        tapY: Float,
        containerW: Float,
        containerH: Float,
        imageAspect: Float,
    ): Point? {
        if (containerW <= 0f || containerH <= 0f || imageAspect <= 0f) return null
        val containerAspect = containerW / containerH
        val (dispW, dispH, offX, offY) = if (containerAspect > imageAspect) {
            // Height-constrained: bars left/right.
            val w = containerH * imageAspect
            Quad(w, containerH, (containerW - w) / 2f, 0f)
        } else {
            // Width-constrained: bars top/bottom.
            val h = containerW / imageAspect
            Quad(containerW, h, 0f, (containerH - h) / 2f)
        }
        if (dispW <= 0f || dispH <= 0f) return null
        val fx = ((tapX - offX) / dispW).coerceIn(0f, 1f)
        val fy = ((tapY - offY) / dispH).coerceIn(0f, 1f)
        return Point(
            x = (fx * MAX).toInt().coerceIn(0, MAX),
            y = (fy * MAX).toInt().coerceIn(0, MAX),
        )
    }

    private data class Quad(val w: Float, val h: Float, val x: Float, val y: Float)
}

/**
 * Whether the connected firmware supports touch-focus point selection.
 * No firmware command exists yet (patcher/libgphoto2 work tracked in
 * #93), so this is false: the UI must fail closed and never silently
 * fall back to centre AF (issue #92).
 */
object TouchFocusSupport {
    const val SUPPORTED: Boolean = false
    const val UNSUPPORTED_MESSAGE =
        "Touch focus is not supported by the connected firmware yet"
}
