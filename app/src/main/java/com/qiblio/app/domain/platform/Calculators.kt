package com.qiblio.app.domain.platform

import java.math.BigDecimal
import java.math.RoundingMode

/** Zakat on cash, gold, silver and trade goods after deducting debts (rate 1/40 = 2.5 %). */
data class ZakatInput(
    val cash: BigDecimal = BigDecimal.ZERO,
    val goldGrams: BigDecimal = BigDecimal.ZERO,
    val silverGrams: BigDecimal = BigDecimal.ZERO,
    val tradeGoods: BigDecimal = BigDecimal.ZERO,
    val receivables: BigDecimal = BigDecimal.ZERO,
    val debts: BigDecimal = BigDecimal.ZERO,
    val goldPricePerGram: BigDecimal = BigDecimal.ZERO,
    val silverPricePerGram: BigDecimal = BigDecimal.ZERO,
)

enum class NisabBasis { GOLD, SILVER }

data class ZakatResult(val netWealth: BigDecimal, val nisab: BigDecimal, val obligatory: Boolean, val zakat: BigDecimal)

object ZakatCalculator {
    private val RATE = BigDecimal("0.025")

    fun calculate(input: ZakatInput, basis: NisabBasis, nisabGoldGrams: Double, nisabSilverGrams: Double): ZakatResult? {
        val price = if (basis == NisabBasis.GOLD) input.goldPricePerGram else input.silverPricePerGram
        if (price <= BigDecimal.ZERO) return null // the user must enter today's gram price; no live price is invented
        val gold = input.goldGrams.multiply(input.goldPricePerGram)
        val silver = input.silverGrams.multiply(input.silverPricePerGram)
        val net = (input.cash + gold + silver + input.tradeGoods + input.receivables - input.debts).max(BigDecimal.ZERO)
        val nisabGrams = BigDecimal(if (basis == NisabBasis.GOLD) nisabGoldGrams else nisabSilverGrams)
        val nisab = nisabGrams.multiply(price).setScale(2, RoundingMode.HALF_UP)
        val obligatory = net >= nisab
        val zakat = if (obligatory) net.multiply(RATE).setScale(2, RoundingMode.HALF_UP) else BigDecimal.ZERO.setScale(2)
        return ZakatResult(net.setScale(2, RoundingMode.HALF_UP), nisab, obligatory, zakat)
    }

    fun fitre(amountPerPerson: BigDecimal, people: Int): BigDecimal =
        amountPerPerson.multiply(BigDecimal(people.coerceAtLeast(0))).setScale(2, RoundingMode.HALF_UP)

    /** Parses user input such as "1.250,50" or "1250.5". Returns null when not a number. */
    fun parseAmount(text: String): BigDecimal? {
        val t = text.trim().replace(" ", "")
        if (t.isEmpty()) return BigDecimal.ZERO
        val normalized = when {
            t.contains(',') && t.contains('.') ->
                if (t.lastIndexOf(',') > t.lastIndexOf('.')) t.replace(".", "").replace(',', '.') else t.replace(",", "")
            t.contains(',') -> t.replace(',', '.')
            else -> t
        }
        return normalized.toBigDecimalOrNull()?.takeIf { it >= BigDecimal.ZERO }
    }
}
