package com.dynamicisland.android

/** Mode penempatan pill relatif terhadap cutout layar. */
enum class PillMode {
    /** Pill digambar menimpa lubang kamera (punch-hole kecil). */
    OVER_CUTOUT,

    /** Pill digantung tepat di bawah notch/waterdrop. */
    BELOW_CUTOUT,

    /** Tidak ada cutout: pill melayang di bawah status bar. */
    FLOATING_TOP,
}

/** Rect cutout versi primitif agar bisa di-unit-test tanpa Android. */
data class CutoutRectPx(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val widthPx: Int get() = right - left
    val heightPx: Int get() = bottom - top
    val centerXPx: Float get() = (left + right) / 2f
}

object CutoutProfile {

    // Punch-hole umumnya <= ~30dp dan hampir bundar (rasio lebar/tinggi ~1).
    // Waterdrop/notch di HP uji kami (720px @ ~2.7dp) melebar: rasio > ~1.5.
    // Ambang ini wajib dikalibrasi ulang dari boundingRect asli di Fase 0.
    private const val MAX_OVER_WIDTH_DP = 56f
    private const val MAX_OVER_HEIGHT_DP = 56f
    private const val MAX_OVER_ASPECT = 1.4f

    /** Dipilih cutout yang paling atas (sering hanya satu). */
    fun topmost(rects: List<CutoutRectPx>): CutoutRectPx? =
        rects.minByOrNull { it.top }

    fun classify(screenWidthPx: Int, density: Float, rects: List<CutoutRectPx>): PillMode {
        if (density <= 0f) return PillMode.FLOATING_TOP
        val cutout = topmost(rects) ?: return PillMode.FLOATING_TOP
        val widthDp = cutout.widthPx / density
        val heightDp = cutout.heightPx / density
        val isAtTop = cutout.top <= 4
        val aspect = if (heightDp > 0f) widthDp / heightDp else Float.MAX_VALUE
        return if (
            isAtTop &&
            widthDp <= MAX_OVER_WIDTH_DP &&
            heightDp <= MAX_OVER_HEIGHT_DP &&
            aspect <= MAX_OVER_ASPECT &&
            cutout.widthPx <= screenWidthPx / 2
        ) {
            PillMode.OVER_CUTOUT
        } else {
            PillMode.BELOW_CUTOUT
        }
    }
}
