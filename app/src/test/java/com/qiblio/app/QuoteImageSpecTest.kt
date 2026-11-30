package com.qiblio.app

import com.qiblio.app.domain.share.QuoteImageSpec
import com.qiblio.app.domain.share.QuoteTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuoteImageSpecTest {

    @Test
    fun imageIsHighResolutionPortrait() {
        assertEquals(4f / 5f, QuoteImageSpec.WIDTH.toFloat() / QuoteImageSpec.HEIGHT, 0.001f)
        assertTrue(QuoteImageSpec.WIDTH >= 2160)
        assertTrue(QuoteImageSpec.JPEG_QUALITY in 85..95)
    }

    @Test
    fun watermarkSitsTopRightAtThirtyPercent() {
        val w = QuoteImageSpec.WIDTH
        val textWidth = QuoteImageSpec.watermarkTextSize(w) * 3.1f
        val wm = QuoteImageSpec.watermark(w, textWidth)
        assertEquals(0.30f, wm.alpha, 0.0001f)
        // right edge of the word mark touches the right margin, the mark is square and in the top band
        assertEquals(w - w * 0.045f, wm.textX + textWidth, 0.5f)
        assertEquals(wm.mark.width, wm.mark.height, 0.01f)
        assertTrue(wm.mark.left > w * 0.6f && wm.mark.top < QuoteImageSpec.HEIGHT * 0.1f)
        assertTrue(wm.mark.right < wm.textX)
        // same ratio on every image: everything scales with the width
        val half = QuoteImageSpec.watermark(w / 2, textWidth / 2)
        assertEquals(wm.mark.width / 2, half.mark.width, 0.01f)
    }

    @Test
    fun textBoxesStayInsideAndBelowTheWatermark() {
        val wm = QuoteImageSpec.watermark(QuoteImageSpec.WIDTH, 300f)
        for (t in QuoteTemplate.entries) {
            val box = QuoteImageSpec.textBox(t)
            assertTrue("$t inside", box.left >= 0 && box.right <= QuoteImageSpec.WIDTH && box.bottom <= QuoteImageSpec.HEIGHT)
            assertTrue("$t below the logo", box.top > wm.mark.bottom)
            assertTrue("$t wide enough", box.width > QuoteImageSpec.WIDTH * 0.6f)
        }
    }

    @Test
    fun longerTextGetsSmallerTypeAndTemplatesVary() {
        assertTrue(QuoteImageSpec.meaningTextSize(60) > QuoteImageSpec.meaningTextSize(400))
        assertTrue(QuoteImageSpec.arabicTextSize(40) > QuoteImageSpec.arabicTextSize(300))
        assertEquals(QuoteImageSpec.templateFor("q_2_255"), QuoteImageSpec.templateFor("q_2_255"))
        val used = (1..60).map { QuoteImageSpec.templateFor("q_2_$it") }.toSet()
        assertEquals(QuoteTemplate.entries.size, used.size)
    }

    @Test
    fun photoPickIsStableAndPrefersTheSameTheme() {
        val mountains = listOf("m1", "m2")
        val all = listOf("m1", "m2", "s1", "n1")
        val first = QuoteImageSpec.pickPhoto("q_13_28", mountains, all)
        assertTrue(first in mountains)
        assertEquals(first, QuoteImageSpec.pickPhoto("q_13_28", mountains, all))
        assertTrue(QuoteImageSpec.pickPhoto("q_13_28", emptyList(), all) in all)
        assertEquals(null, QuoteImageSpec.pickPhoto<String>("q_13_28", emptyList(), emptyList()))
    }

    @Test
    fun onlyLicencesThatAllowSharedEditedImagesAreUsed() {
        for (ok in listOf("CC0 1.0", "Public domain", "CC BY 4.0", "Unsplash License", "Pexels License", "Pixabay Content License", "Own photo", "Written permission")) {
            assertTrue(ok, QuoteImageSpec.licenceAllowsExport(ok))
        }
        for (bad in listOf(null, "", "CC BY-SA 4.0", "CC BY-NC 4.0", "CC BY-ND 4.0")) {
            assertTrue("$bad", !QuoteImageSpec.licenceAllowsExport(bad))
        }
    }
}
