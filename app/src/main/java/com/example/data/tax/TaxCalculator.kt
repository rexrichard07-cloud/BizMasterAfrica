package com.example.data.tax

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

data class TaxableLineInput(
    val lineId: Long,
    val grossLineTotal: Double, // unit price * qty
    val taxCategoryName: String,
    val taxRatePercent: Double
)

data class TaxableLineResult(
    val lineId: Long,
    val discountedAmount: Double,
    val taxableAmount: Double,
    val taxAmount: Double,
    val grossTotal: Double,
    val taxCategoryName: String,
    val taxRatePercent: Double
)

data class TaxBreakdownLine(
    val categoryName: String,
    val ratePercent: Double,
    val taxableAmount: Double,
    val taxAmount: Double
)

data class TaxCalculationResult(
    val subtotal: Double,
    val discountAmount: Double,
    val taxableAmount: Double,
    val totalTax: Double,
    val grandTotal: Double,
    val taxInclusive: Boolean,
    val lines: List<TaxableLineResult>,
    val breakdown: List<TaxBreakdownLine>
)

object TaxCalculator {
    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    /**
     * Computes exact tax amounts with proportional discount distribution across lines.
     * Supports both tax-inclusive and tax-exclusive pricing and multiple rates per basket.
     */
    fun calculate(
        lines: List<TaxableLineInput>,
        discountAmount: Double,
        taxEnabled: Boolean,
        taxInclusive: Boolean
    ): TaxCalculationResult {
        val subtotal = lines.sumOf { it.grossLineTotal }.coerceAtLeast(0.0)
        val safeDiscount = discountAmount.coerceIn(0.0, subtotal)
        val discountFactor = if (subtotal > 0.0) (subtotal - safeDiscount) / subtotal else 1.0

        val lineResults = lines.map { line ->
            val afterDiscount = line.grossLineTotal * discountFactor
            val rate = if (taxEnabled && line.taxRatePercent > 0.0) line.taxRatePercent else 0.0
            val rateFrac = rate / 100.0

            val taxable: Double
            val tax: Double
            val total: Double

            if (!taxEnabled || rateFrac <= 0.0) {
                taxable = if (taxEnabled) 0.0 else afterDiscount
                tax = 0.0
                total = afterDiscount
            } else if (taxInclusive) {
                taxable = afterDiscount / (1.0 + rateFrac)
                tax = afterDiscount - taxable
                total = afterDiscount
            } else {
                taxable = afterDiscount
                tax = afterDiscount * rateFrac
                total = afterDiscount + tax
            }

            TaxableLineResult(
                lineId = line.lineId,
                discountedAmount = round2(afterDiscount),
                taxableAmount = round2(taxable),
                taxAmount = round2(tax),
                grossTotal = round2(total),
                taxCategoryName = line.taxCategoryName.ifBlank { "No Tax" },
                taxRatePercent = rate
            )
        }

        val breakdown = if (!taxEnabled) {
            emptyList()
        } else {
            lineResults
                .filter { it.taxRatePercent > 0.0 || it.taxCategoryName.isNotBlank() }
                .groupBy { it.taxCategoryName to it.taxRatePercent }
                .map { (key, group) ->
                    TaxBreakdownLine(
                        categoryName = key.first,
                        ratePercent = key.second,
                        taxableAmount = round2(group.sumOf { it.taxableAmount }),
                        taxAmount = round2(group.sumOf { it.taxAmount })
                    )
                }
                .filter { it.ratePercent > 0.0 || it.taxAmount > 0.0 }
                .sortedByDescending { it.ratePercent }
        }

        val totalTax = round2(lineResults.sumOf { it.taxAmount })
        val totalTaxable = round2(
            lineResults.filter { it.taxRatePercent > 0.0 }.sumOf { it.taxableAmount }
        )
        val grandTotal = round2(
            if (taxEnabled && !taxInclusive) (subtotal - safeDiscount) + totalTax
            else (subtotal - safeDiscount)
        )

        return TaxCalculationResult(
            subtotal = round2(subtotal),
            discountAmount = round2(safeDiscount),
            taxableAmount = totalTaxable,
            totalTax = totalTax,
            grandTotal = grandTotal.coerceAtLeast(0.0),
            taxInclusive = taxInclusive,
            lines = lineResults,
            breakdown = breakdown
        )
    }

    fun breakdownToJson(breakdown: List<TaxBreakdownLine>): String {
        val arr = JSONArray()
        breakdown.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("name", b.categoryName)
                    put("rate", b.ratePercent)
                    put("taxable", b.taxableAmount)
                    put("tax", b.taxAmount)
                }
            )
        }
        return arr.toString()
    }

    fun breakdownFromJson(json: String?): List<TaxBreakdownLine> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TaxBreakdownLine(
                    categoryName = o.optString("name", "Tax"),
                    ratePercent = o.optDouble("rate", 0.0),
                    taxableAmount = o.optDouble("taxable", 0.0),
                    taxAmount = o.optDouble("tax", 0.0)
                )
            }
        }.getOrDefault(emptyList())
    }
}
