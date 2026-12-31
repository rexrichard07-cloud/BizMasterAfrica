package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtTransactionEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleWithItems
import com.example.data.preferences.BusinessSettings
import com.example.data.tax.TaxBreakdownLine
import com.example.data.tax.TaxCalculator
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.Strings
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class ReportSummaryData(
    val rangeLabel: String,
    val grossSales: Double,
    val totalDiscounts: Double,
    val netSales: Double,
    val totalTaxableAmount: Double = 0.0,
    val totalTaxCollected: Double = 0.0,
    val taxBreakdown: List<TaxBreakdownLine> = emptyList(),
    val totalCost: Double,
    val grossProfit: Double,
    val totalExpenses: Double,
    val netProfit: Double,
    val outstandingDebts: Double,
    val transactionCount: Int,
    val expensesByCategory: List<Pair<String, Double>>,
    val bestSellers: List<BestSellerEntry>,
    val lowStockProducts: List<ProductEntity>,
    val salesInRange: List<SaleWithItems>,
    val expensesInRange: List<ExpenseEntity>
)

data class BestSellerEntry(
    val productName: String,
    val quantitySold: Int,
    val revenue: Double
)

object ExportHelper {
    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun twoColLine(left: String, right: String, width: Int): String {
        val space = (width - left.length - right.length).coerceAtLeast(1)
        return left + " ".repeat(space) + right
    }

    fun buildReportCsv(report: ReportSummaryData, settings: BusinessSettings): String {
        val sb = StringBuilder()
        val cur = settings.currencyCode
        sb.appendLine("BizMaster Africa - Financial & Tax Report")
        sb.appendLine("Business,${csvEscape(settings.businessName)}")
        sb.appendLine("Country,${csvEscape(settings.countryName)}")
        if (settings.taxId.isNotBlank()) {
            sb.appendLine("${settings.taxIdLabel},${csvEscape(settings.taxId)}")
        }
        sb.appendLine("Period,${csvEscape(report.rangeLabel)}")
        sb.appendLine("Currency,$cur")
        sb.appendLine("Generated,${csvEscape(Formatters.formatDateTime(System.currentTimeMillis(), settings.dateFormatPattern))}")
        sb.appendLine()
        sb.appendLine("SUMMARY,AMOUNT ($cur)")
        sb.appendLine("Transactions,${report.transactionCount}")
        sb.appendLine("Gross Sales,${String.format(java.util.Locale.US, "%.2f", report.grossSales)}")
        sb.appendLine("Discounts,${String.format(java.util.Locale.US, "%.2f", report.totalDiscounts)}")
        sb.appendLine("Taxable Amount,${String.format(java.util.Locale.US, "%.2f", report.totalTaxableAmount)}")
        sb.appendLine("Total Tax Collected,${String.format(java.util.Locale.US, "%.2f", report.totalTaxCollected)}")
        sb.appendLine("Net Sales,${String.format(java.util.Locale.US, "%.2f", report.netSales)}")
        sb.appendLine("Cost of Goods Sold,${String.format(java.util.Locale.US, "%.2f", report.totalCost)}")
        sb.appendLine("Estimated Gross Profit,${String.format(java.util.Locale.US, "%.2f", report.grossProfit)}")
        sb.appendLine("Total Expenses,${String.format(java.util.Locale.US, "%.2f", report.totalExpenses)}")
        sb.appendLine("Estimated Net Profit,${String.format(java.util.Locale.US, "%.2f", report.netProfit)}")
        sb.appendLine("Total Outstanding Debts,${String.format(java.util.Locale.US, "%.2f", report.outstandingDebts)}")
        if (report.taxBreakdown.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("TAX BREAKDOWN")
            sb.appendLine("Category,Rate (%),Taxable Amount,Tax Collected")
            report.taxBreakdown.forEach { t ->
                sb.appendLine(
                    listOf(
                        csvEscape(t.categoryName),
                        String.format(java.util.Locale.US, "%.2f", t.ratePercent),
                        String.format(java.util.Locale.US, "%.2f", t.taxableAmount),
                        String.format(java.util.Locale.US, "%.2f", t.taxAmount)
                    ).joinToString(",")
                )
            }
        }
        sb.appendLine()
        sb.appendLine("SALES DETAIL")
        sb.appendLine("Receipt,Date,Customer,Payment Method,Subtotal,Discount,Taxable,Tax,Total,Paid,Balance Due,Fiscal Status")
        report.salesInRange.forEach { swi ->
            val s = swi.sale
            sb.appendLine(
                listOf(
                    csvEscape(s.receiptNumber),
                    csvEscape(Formatters.formatDateTime(s.timestamp, settings.dateFormatPattern)),
                    csvEscape(s.customerName ?: "Walk-in"),
                    csvEscape(s.paymentMethod),
                    String.format(java.util.Locale.US, "%.2f", s.subtotal),
                    String.format(java.util.Locale.US, "%.2f", s.discountAmount),
                    String.format(java.util.Locale.US, "%.2f", s.taxableAmount),
                    String.format(java.util.Locale.US, "%.2f", s.taxAmount),
                    String.format(java.util.Locale.US, "%.2f", s.totalAmount),
                    String.format(java.util.Locale.US, "%.2f", s.amountPaid),
                    String.format(java.util.Locale.US, "%.2f", s.balanceDue),
                    csvEscape(s.fiscalStatus)
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("EXPENSES DETAIL")
        sb.appendLine("Date,Category,Description,Payment Method,Amount")
        report.expensesInRange.forEach { e ->
            sb.appendLine(
                listOf(
                    csvEscape(Formatters.formatDate(e.timestamp, settings.dateFormatPattern)),
                    csvEscape(e.category),
                    csvEscape(e.description),
                    csvEscape(e.paymentMethod),
                    String.format(java.util.Locale.US, "%.2f", e.amount)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildReportPdfBytes(report: ReportSummaryData, settings: BusinessSettings): ByteArray {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val cur = settings.currencyCode
        val strings = Strings.forLanguage(settings.languageCode)

        val headerBg = Paint().apply { color = Color.parseColor("#0F2544") }
        val greenPaint = Paint().apply { color = Color.parseColor("#0E9F6E") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F2544")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 10.5f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }

        canvas.drawRect(0f, 0f, 595f, 102f, headerBg)
        canvas.drawRect(0f, 98f, 595f, 102f, greenPaint)
        canvas.drawText(settings.businessName, 36f, 38f, titlePaint)
        val taxIdLine = if (settings.taxId.isNotBlank()) "  •  ${settings.taxIdLabel}: ${settings.taxId}" else ""
        canvas.drawText("${settings.countryName}$taxIdLine", 36f, 58f, subHeaderPaint)
        canvas.drawText("${report.rangeLabel}  •  ${Formatters.formatDateTime(System.currentTimeMillis(), settings.dateFormatPattern)}", 36f, 76f, subHeaderPaint)

        var y = 130f
        canvas.drawText("FINANCIAL SUMMARY", 36f, y, sectionPaint)
        y += 12f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 18f

        fun drawRow(label: String, value: String, highlightColor: Int? = null) {
            canvas.drawText(label, 36f, y, labelPaint)
            valuePaint.color = highlightColor ?: Color.parseColor("#0F172A")
            canvas.drawText(value, 559f, y, valuePaint)
            valuePaint.color = Color.parseColor("#0F172A")
            y += 18f
        }

        drawRow("Total Transactions", report.transactionCount.toString())
        drawRow("Gross Sales", Formatters.formatMoney(report.grossSales, cur, settings.numberFormatStyle))
        drawRow(strings.discount, Formatters.formatMoney(report.totalDiscounts, cur, settings.numberFormatStyle))
        drawRow("Net Sales", Formatters.formatMoney(report.netSales, cur, settings.numberFormatStyle), Color.parseColor("#0F2544"))
        drawRow(strings.grossProfit, Formatters.formatMoney(report.grossProfit, cur, settings.numberFormatStyle), Color.parseColor("#0E9F6E"))
        drawRow(strings.expenses, Formatters.formatMoney(report.totalExpenses, cur, settings.numberFormatStyle), Color.parseColor("#DC2626"))
        canvas.drawLine(36f, y - 6f, 559f, y - 6f, dividerPaint)
        drawRow(
            strings.netProfit,
            Formatters.formatMoney(report.netProfit, cur, settings.numberFormatStyle),
            if (report.netProfit >= 0) Color.parseColor("#0E9F6E") else Color.parseColor("#DC2626")
        )
        drawRow(strings.customerDebts, Formatters.formatMoney(report.outstandingDebts, cur, settings.numberFormatStyle), Color.parseColor("#D97706"))

        // Tax Summary section
        y += 12f
        canvas.drawText(strings.taxSummary.uppercase(), 36f, y, sectionPaint)
        y += 12f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 18f
        drawRow(strings.taxableAmount, Formatters.formatMoney(report.totalTaxableAmount, cur, settings.numberFormatStyle))
        drawRow("Total ${settings.taxSystem} Collected", Formatters.formatMoney(report.totalTaxCollected, cur, settings.numberFormatStyle), Color.parseColor("#0F2544"))
        report.taxBreakdown.take(5).forEach { tb ->
            drawRow("  ${tb.categoryName} (${Formatters.formatRate(tb.ratePercent)})", Formatters.formatMoney(tb.taxAmount, cur, settings.numberFormatStyle))
        }

        y += 12f
        canvas.drawText("EXPENSES BY CATEGORY", 36f, y, sectionPaint)
        y += 12f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 18f
        if (report.expensesByCategory.isEmpty()) {
            canvas.drawText("No expenses recorded in this period.", 36f, y, labelPaint); y += 18f
        } else {
            report.expensesByCategory.take(6).forEach { (cat, amt) ->
                if (y < 760f) drawRow(cat, Formatters.formatMoney(amt, cur, settings.numberFormatStyle))
            }
        }

        if (y < 710f && report.bestSellers.isNotEmpty()) {
            y += 12f
            canvas.drawText(strings.bestSellers.uppercase(), 36f, y, sectionPaint)
            y += 12f
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            y += 18f
            report.bestSellers.take(6).forEach { item ->
                if (y < 790f) {
                    drawRow("${item.productName} (${item.quantitySold} sold)", Formatters.formatMoney(item.revenue, cur, settings.numberFormatStyle))
                }
            }
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    /**
     * Generates a professional thermal receipt formatted accurately for 58mm (32 cols)
     * or 80mm (48 cols) paper widths, preserving original product, customer, and business names.
     */
    fun buildReceiptText(
        saleWithItems: SaleWithItems,
        settings: BusinessSettings,
        paperWidthMm: Int = settings.defaultPaperWidthMm,
        strings: AppStrings = Strings.forLanguage(settings.languageCode)
    ): String {
        val cols = if (paperWidthMm == 80) 48 else 32
        val sep = "-".repeat(cols)
        val s = saleWithItems.sale
        val cur = settings.currencyCode
        val numStyle = settings.numberFormatStyle
        val breakdown = TaxCalculator.breakdownFromJson(s.taxBreakdownJson)
        val sb = StringBuilder()

        fun center(text: String): String {
            val trimmed = text.take(cols)
            val pad = ((cols - trimmed.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + trimmed
        }

        sb.appendLine(center(settings.businessName.uppercase()))
        if (settings.address.isNotBlank()) sb.appendLine(center(settings.address))
        sb.appendLine(center(settings.countryName))
        if (settings.receiptShowPhone && settings.phone.isNotBlank()) sb.appendLine(center("Tel: ${settings.phone}"))
        if (settings.taxId.isNotBlank()) sb.appendLine(center("${settings.taxIdLabel}: ${settings.taxId}"))
        if (settings.taxEnabled || s.taxAmount > 0.0) {
            sb.appendLine(center(settings.taxInvoiceTitle))
        } else if (settings.receiptHeader.isNotBlank()) {
            sb.appendLine(center(settings.receiptHeader))
        }
        sb.appendLine(sep)
        sb.appendLine("${strings.receiptNumber}: ${s.receiptNumber}")
        if (s.reprintCount > 0) sb.appendLine("*** COPY / REPRINT #${s.reprintCount} ***")
        sb.appendLine("${strings.dateAndTime}: ${Formatters.formatDateTime(s.timestamp, settings.dateFormatPattern)}")
        sb.appendLine("${strings.cashier}: ${s.cashierName}")
        if (!s.customerName.isNullOrBlank()) sb.appendLine("${strings.customer}: ${s.customerName}")
        sb.appendLine("${strings.paymentMethod}: ${s.paymentMethod.replace("_", " ")}")
        if (s.paymentReference.isNotBlank()) sb.appendLine("Ref: ${s.paymentReference}")
        sb.appendLine(sep)

        saleWithItems.items.forEach { item ->
            sb.appendLine(item.productName)
            val qtyPrice = "  ${item.quantity} ${item.unit} x ${Formatters.formatMoney(item.sellingPrice, cur, numStyle)}"
            val lineTotal = Formatters.formatMoney(item.lineTotal, cur, numStyle) +
                if (item.taxRatePercent > 0.0) " [T]" else ""
            sb.appendLine(twoColLine(qtyPrice, lineTotal, cols))
        }
        sb.appendLine(sep)
        sb.appendLine(twoColLine(strings.subtotal, Formatters.formatMoney(s.subtotal, cur, numStyle), cols))
        if (s.discountAmount > 0.0) {
            sb.appendLine(twoColLine(strings.discount, "-${Formatters.formatMoney(s.discountAmount, cur, numStyle)}", cols))
        }
        if (s.taxAmount > 0.0 || breakdown.isNotEmpty()) {
            sb.appendLine(twoColLine(strings.taxableAmount, Formatters.formatMoney(s.taxableAmount, cur, numStyle), cols))
            breakdown.forEach { tb ->
                sb.appendLine(
                    twoColLine(
                        "${tb.categoryName} (${Formatters.formatRate(tb.ratePercent)})",
                        Formatters.formatMoney(tb.taxAmount, cur, numStyle),
                        cols
                    )
                )
            }
            sb.appendLine(
                twoColLine(
                    if (s.taxInclusive) "${strings.taxLabel} (incl.)" else "${strings.taxLabel} (excl.)",
                    Formatters.formatMoney(s.taxAmount, cur, numStyle),
                    cols
                )
            )
        }
        sb.appendLine(sep)
        sb.appendLine(twoColLine(strings.grandTotal.uppercase(), Formatters.formatMoney(s.totalAmount, cur, numStyle), cols))
        sb.appendLine(twoColLine(strings.amountPaid, Formatters.formatMoney(s.amountPaid, cur, numStyle), cols))
        if (s.changeGiven > 0.0) {
            sb.appendLine(twoColLine(strings.changeDue, Formatters.formatMoney(s.changeGiven, cur, numStyle), cols))
        }
        if (s.balanceDue > 0.0) {
            sb.appendLine(twoColLine(strings.balanceDue, Formatters.formatMoney(s.balanceDue, cur, numStyle), cols))
        }
        sb.appendLine(sep)
        if (s.fiscalReference.isNotBlank()) {
            sb.appendLine(center("Fiscal Ref: ${s.fiscalReference}"))
        } else {
            sb.appendLine(center("Offline Record - Not Fiscalised"))
        }
        val footer = settings.receiptFooter.ifBlank { strings.thankYou }
        sb.appendLine(center(footer))
        return sb.toString()
    }

    fun buildReceiptPdfBytes(
        saleWithItems: SaleWithItems,
        settings: BusinessSettings,
        paperWidthMm: Int = settings.defaultPaperWidthMm,
        strings: AppStrings = Strings.forLanguage(settings.languageCode)
    ): ByteArray {
        val pageWidth = if (paperWidthMm == 80) 360 else 280
        val margin = 18f
        val rightEdge = pageWidth - margin
        val centerX = pageWidth / 2f
        val s = saleWithItems.sale
        val cur = settings.currencyCode
        val numStyle = settings.numberFormatStyle
        val breakdown = TaxCalculator.breakdownFromJson(s.taxBreakdownJson)

        val height = (470 + saleWithItems.items.size * 34 + breakdown.size * 18).coerceAtLeast(520)
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, height, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val centerBold = Paint().apply {
            color = Color.parseColor("#0F2544")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val centerMuted = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 9f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val leftPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
            isAntiAlias = true
        }
        val rightPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val boldLeft = Paint(leftPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val boldRight = Paint(rightPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val dash = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = 28f
        canvas.drawText(settings.businessName, centerX, y, centerBold); y += 15f
        if (settings.address.isNotBlank()) { canvas.drawText(settings.address, centerX, y, centerMuted); y += 12f }
        canvas.drawText(settings.countryName, centerX, y, centerMuted); y += 12f
        if (settings.receiptShowPhone && settings.phone.isNotBlank()) { canvas.drawText("Tel: ${settings.phone}", centerX, y, centerMuted); y += 12f }
        if (settings.taxId.isNotBlank()) { canvas.drawText("${settings.taxIdLabel}: ${settings.taxId}", centerX, y, centerMuted); y += 12f }
        val docTitle = if (settings.taxEnabled || s.taxAmount > 0.0) settings.taxInvoiceTitle else settings.receiptHeader
        if (docTitle.isNotBlank()) { canvas.drawText(docTitle, centerX, y, centerMuted); y += 13f }
        if (s.reprintCount > 0) { canvas.drawText("REPRINT #${s.reprintCount}", centerX, y, centerMuted); y += 12f }
        canvas.drawLine(margin, y, rightEdge, y, dash); y += 16f

        canvas.drawText("${strings.receiptNumber}: ${s.receiptNumber}", margin, y, leftPaint); y += 13f
        canvas.drawText("${strings.dateAndTime}: ${Formatters.formatDateTime(s.timestamp, settings.dateFormatPattern)}", margin, y, leftPaint); y += 13f
        canvas.drawText("${strings.cashier}: ${s.cashierName}", margin, y, leftPaint); y += 13f
        if (!s.customerName.isNullOrBlank()) { canvas.drawText("${strings.customer}: ${s.customerName}", margin, y, leftPaint); y += 13f }
        canvas.drawText("${strings.paymentMethod}: ${s.paymentMethod.replace("_", " ")}", margin, y, leftPaint); y += 12f
        canvas.drawLine(margin, y, rightEdge, y, dash); y += 16f

        saleWithItems.items.forEach { item ->
            canvas.drawText(item.productName, margin, y, boldLeft)
            canvas.drawText(Formatters.formatMoney(item.lineTotal, cur, numStyle), rightEdge, y, rightPaint)
            y += 12f
            val taxSuffix = if (item.taxRatePercent > 0.0) " (${Formatters.formatRate(item.taxRatePercent)})" else ""
            canvas.drawText("${item.quantity} ${item.unit} x ${Formatters.formatMoney(item.sellingPrice, cur, numStyle)}$taxSuffix", margin + 4f, y, leftPaint)
            y += 16f
        }

        canvas.drawLine(margin, y - 3f, rightEdge, y - 3f, dash); y += 14f
        canvas.drawText(strings.subtotal, margin, y, leftPaint)
        canvas.drawText(Formatters.formatMoney(s.subtotal, cur, numStyle), rightEdge, y, rightPaint); y += 14f
        if (s.discountAmount > 0.0) {
            canvas.drawText(strings.discount, margin, y, leftPaint)
            canvas.drawText("-${Formatters.formatMoney(s.discountAmount, cur, numStyle)}", rightEdge, y, rightPaint); y += 14f
        }
        if (s.taxAmount > 0.0 || breakdown.isNotEmpty()) {
            canvas.drawText(strings.taxableAmount, margin, y, leftPaint)
            canvas.drawText(Formatters.formatMoney(s.taxableAmount, cur, numStyle), rightEdge, y, rightPaint); y += 14f
            breakdown.forEach { tb ->
                canvas.drawText("${tb.categoryName} (${Formatters.formatRate(tb.ratePercent)})", margin, y, leftPaint)
                canvas.drawText(Formatters.formatMoney(tb.taxAmount, cur, numStyle), rightEdge, y, rightPaint); y += 14f
            }
            canvas.drawText(
                if (s.taxInclusive) "${strings.taxLabel} (incl.)" else "${strings.taxLabel} (excl.)",
                margin, y, leftPaint
            )
            canvas.drawText(Formatters.formatMoney(s.taxAmount, cur, numStyle), rightEdge, y, rightPaint); y += 14f
        }
        canvas.drawLine(margin, y - 3f, rightEdge, y - 3f, dash); y += 15f
        canvas.drawText(strings.grandTotal.uppercase(), margin, y, boldLeft)
        canvas.drawText(Formatters.formatMoney(s.totalAmount, cur, numStyle), rightEdge, y, boldRight); y += 16f
        canvas.drawText(strings.amountPaid, margin, y, leftPaint)
        canvas.drawText(Formatters.formatMoney(s.amountPaid, cur, numStyle), rightEdge, y, rightPaint); y += 14f
        if (s.changeGiven > 0.0) {
            canvas.drawText(strings.changeDue, margin, y, leftPaint)
            canvas.drawText(Formatters.formatMoney(s.changeGiven, cur, numStyle), rightEdge, y, rightPaint); y += 14f
        }
        if (s.balanceDue > 0.0) {
            canvas.drawText(strings.balanceDue, margin, y, boldLeft)
            canvas.drawText(Formatters.formatMoney(s.balanceDue, cur, numStyle), rightEdge, y, boldRight); y += 14f
        }
        y += 8f
        canvas.drawLine(margin, y, rightEdge, y, dash); y += 16f
        canvas.drawText(
            if (s.fiscalReference.isNotBlank()) "Fiscal Ref: ${s.fiscalReference}" else "Local Offline Receipt",
            centerX, y, centerMuted
        ); y += 14f
        canvas.drawText(settings.receiptFooter.ifBlank { strings.thankYou }, centerX, y, centerMuted)

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun buildCustomerStatementText(
        customer: CustomerEntity,
        transactions: List<DebtTransactionEntity>,
        settings: BusinessSettings
    ): String {
        val cur = settings.currencyCode
        val sb = StringBuilder()
        sb.appendLine("${settings.businessName.uppercase()} - CUSTOMER STATEMENT")
        sb.appendLine("Customer: ${customer.name}")
        if (customer.phone.isNotBlank()) sb.appendLine("Phone: ${customer.phone}")
        sb.appendLine("Date: ${Formatters.formatDate(System.currentTimeMillis(), settings.dateFormatPattern)}")
        sb.appendLine("Outstanding Balance: ${Formatters.formatMoney(customer.balance, cur, settings.numberFormatStyle)}")
        sb.appendLine("--------------------------------")
        if (transactions.isEmpty()) {
            sb.appendLine("No transactions recorded yet.")
        } else {
            transactions.forEach { tx ->
                val sign = if (tx.type == "DEBT") "+" else "-"
                sb.appendLine("${Formatters.formatDate(tx.timestamp, settings.dateFormatPattern)} | ${tx.type} | $sign${Formatters.formatMoney(tx.amount, cur, settings.numberFormatStyle)}")
                sb.appendLine("  ${tx.note} (Bal: ${Formatters.formatMoney(tx.balanceAfter, cur, settings.numberFormatStyle)})")
            }
        }
        return sb.toString()
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareBytesAsFile(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
