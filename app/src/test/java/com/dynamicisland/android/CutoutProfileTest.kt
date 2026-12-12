package com.dynamicisland.android

import org.junit.Assert.assertEquals
import org.junit.Test

class CutoutProfileTest {

    @Test
    fun `punch hole kecil di tengah diklasifikasikan OVER_CUTOUT`() {
        // Redmi Note 12 Pro 5G: lubang kecil di tengah atas, layar 1080px @ density ~2.75-3.
        val rects = listOf(CutoutRectPx(left = 485, top = 0, right = 595, bottom = 110))
        assertEquals(
            PillMode.OVER_CUTOUT,
            CutoutProfile.classify(screenWidthPx = 1080, density = 2.75f, rects = rects),
        )
    }

    @Test
    fun `waterdrop lebar diklasifikasikan BELOW_CUTOUT`() {
        // Itel S23 / Infinix Smart 6: notch 720px, melebar (rasio ~2:1) — bukan lingkaran.
        val rects = listOf(CutoutRectPx(left = 280, top = 0, right = 440, bottom = 80))
        assertEquals(
            PillMode.BELOW_CUTOUT,
            CutoutProfile.classify(screenWidthPx = 720, density = 2.625f, rects = rects),
        )
    }

    @Test
    fun `tanpa cutout diklasifikasikan FLOATING_TOP`() {
        assertEquals(
            PillMode.FLOATING_TOP,
            CutoutProfile.classify(screenWidthPx = 1080, density = 3f, rects = emptyList()),
        )
    }
}
