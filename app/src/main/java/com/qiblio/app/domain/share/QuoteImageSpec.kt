package com.qiblio.app.domain.share

import kotlin.math.max

/** Layout variants of the exported quote image; each quote always gets the same one. */
enum class QuoteTemplate { CENTERED, FRAMED, LOWER_LEFT, ARCH }

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** Where the logo mark and the "Qıblio" word go; identical position and ratio on every image. */
data class WatermarkLayout(val mark: Box, val textX: Float, val textBaseline: Float, val textSize: Float, val alpha: Float)

/**
 * Geometry of the "Dini Özlü Sözler" JPG: 2160 × 2700 px (4:5, suits WhatsApp and Instagram), the
 * app's original logo in the top-right corner at about 30 % opacity, and text sizes that shrink with
 * the length of the text so long verses still fit. Pure functions, unit-tested.
 */
object QuoteImageSpec {
    const val WIDTH = 2160
    const val HEIGHT = 2700
    const val JPEG_QUALITY = 92
    const val WATERMARK_ALPHA = 0.30f

    private const val MARK_RATIO = 0.055f
    private const val MARGIN_RATIO = 0.045f

    /** Logo top-right: square mark followed by the word mark; [textWidth] is the measured width of "Qıblio". */
    fun watermark(width: Int, textWidth: Float): WatermarkLayout {
        val mark = width * MARK_RATIO
        val margin = width * MARGIN_RATIO
        val gap = mark * 0.25f
        val right = width - margin
        val textX = right - textWidth
        val markRight = textX - gap
        return WatermarkLayout(
            mark = Box(markRight - mark, margin, markRight, margin + mark),
            textX = textX,
            textBaseline = margin + mark * 0.72f,
            textSize = mark * 0.62f,
            alpha = WATERMARK_ALPHA,
        )
    }

    /** Text size for the word mark before measuring (same rule as [watermark]). */
    fun watermarkTextSize(width: Int): Float = width * MARK_RATIO * 0.62f

    fun templateFor(quoteKey: String): QuoteTemplate =
        QuoteTemplate.entries[Math.floorMod(quoteKey.hashCode(), QuoteTemplate.entries.size)]

    fun meaningTextSize(length: Int, width: Int = WIDTH): Float = width * when {
        length < 90 -> 0.058f
        length < 180 -> 0.049f
        length < 320 -> 0.041f
        length < 520 -> 0.035f
        else -> 0.030f
    }

    fun arabicTextSize(length: Int, width: Int = WIDTH): Float = width * when {
        length < 60 -> 0.066f
        length < 140 -> 0.054f
        length < 260 -> 0.045f
        else -> 0.038f
    }

    /** Area for the text block of a template (below the watermark band, inside the side margins). */
    fun textBox(template: QuoteTemplate, width: Int = WIDTH, height: Int = HEIGHT): Box {
        val side = width * 0.09f
        val top = height * 0.14f
        return when (template) {
            QuoteTemplate.CENTERED -> Box(side, top, width - side, height * 0.90f)
            QuoteTemplate.FRAMED -> Box(side * 1.35f, height * 0.16f, width - side * 1.35f, height * 0.86f)
            QuoteTemplate.LOWER_LEFT -> Box(side, height * 0.36f, width * 0.86f, height * 0.92f)
            QuoteTemplate.ARCH -> Box(side * 1.6f, height * 0.24f, width - side * 1.6f, height * 0.86f)
        }
    }

    /**
     * Licensed photo for a quote: one of the same theme when there is any, otherwise any photo, always the
     * same one for the same quote (so the card and the exported JPG match). Null means "use the drawing".
     */
    fun <T> pickPhoto(quoteKey: String, sameTheme: List<T>, all: List<T>): T? {
        val pool = sameTheme.ifEmpty { all }
        return if (pool.isEmpty()) null else pool[Math.floorMod(quoteKey.hashCode() * 31 + 7, pool.size)]
    }

    /**
     * Photos go into JPGs that users share with text on top, so ShareAlike (every shared image would carry
     * the licence), NonCommercial and NoDerivatives licences are not used. No licence → not used either.
     */
    fun licenceAllowsExport(licence: String?): Boolean {
        if (licence.isNullOrBlank()) return false
        val l = licence.uppercase(java.util.Locale.ROOT)
        return !(l.contains("BY-SA") || l.contains("-NC") || l.contains("-ND"))
    }

    /** Scale for strokes and dots of the vector backgrounds (designed at 800 px width). */
    fun artUnit(width: Float): Float = max(1f, width / 800f)
}
