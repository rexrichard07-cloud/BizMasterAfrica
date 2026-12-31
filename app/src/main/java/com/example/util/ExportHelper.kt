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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class ReportSummaryData(
    val rangeLabel: String,
    val grossSales: Double,
    val totalDiscounts: Double,
    val netSales: Double,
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

    fun buildReportCsv(report: ReportSummaryData, settings: BusinessSettings): String {
        val sb = StringBuilder()
        val cur = settings.currencyCode
        sb.appendLine("BizMaster Africa - Financial Report")
        sb.appendLine("Business,${csvEscape(settings.businessName)}")
        sb.appendLine("Period,${csvEscape(report.rangeLabel)}")
        sb.appendLine("Currency,$cur")
        sb.appendLine("Generated,${csvEscape(Formatters.formatDateTime(System.currentTimeMillis()))}")
        sb.appendLine()
        sb.appendLine("SUMMARY,AMOUNT ($cur)")
        sb.appendLine("Transactions,${report.transactionCount}")
        sb.appendLine("Gross Sales,${String.format(java.util.Locale.US, "%.2f", report.grossSales)}")
        sb.appendLine("Discounts,${String.format(java.util.Locale.US, "%.2f", report.totalDiscounts)}")
        sb.appendLine("Net Sales,${String.format(java.util.Locale.US, "%.2f", report.netSales)}")
        sb.appendLine("Cost of Goods Sold,${String.format(java.util.Locale.US, "%.2f", report.totalCost)}")
        sb.appendLine("Estimated Gross Profit,${String.format(java.util.Locale.US, "%.2f", report.grossProfit)}")
        sb.appendLine("Total Expenses,${String.format(java.util.Locale.US, "%.2f", report.totalExpenses)}")
        sb.appendLine("Estimated Net Profit,${String.format(java.util.Locale.US, "%.2f", report.netProfit)}")
        sb.appendLine("Total Outstanding Debts,${String.format(java.util.Locale.US, "%.2f", report.outstandingDebts)}")
        sb.appendLine()
        sb.appendLine("SALES DETAIL")
        sb.appendLine("Receipt,Date,Customer,Payment Method,Subtotal,Discount,Total,Paid,Balance Due")
        report.salesInRange.forEach { swi ->
            val s = swi.sale
            sb.appendLine(
                listOf(
                    csvEscape(s.receiptNumber),
                    csvEscape(Formatters.formatDateTime(s.timestamp)),
                    csvEscape(s.customerName ?: "Walk-in"),
                    csvEscape(s.paymentMethod),
                    String.format(java.util.Locale.US, "%.2f", s.subtotal),
                    String.format(java.util.Locale.US, "%.2f", s.discountAmount),
                    String.format(java.util.Locale.US, "%.2f", s.totalAmount),
                    String.format(java.util.Locale.US, "%.2f", s.amountPaid),
                    String.format(java.util.Locale.US, "%.2f", s.balanceDue)
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("EXPENSES DETAIL")
        sb.appendLine("Date,Category,Description,Payment Method,Amount")
        report.expensesInRange.forEach { e ->
            sb.appendLine(
                listOf(
                    csvEscape(Formatters.formatDate(e.timestamp)),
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
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 points
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val cur = settings.currencyCode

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
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F2544")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 11f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }

        // Top Navy Header
        canvas.drawRect(0f, 0f, 595f, 96f, headerBg)
        canvas.drawRect(0f, 92f, 595f, 96f, greenPaint)
        canvas.drawText(settings.businessName, 36f, 40f, titlePaint)
        canvas.drawText("Business Financial Report  •  ${report.rangeLabel}", 36f, 60f, subHeaderPaint)
        canvas.drawText(
            "Generated ${Formatters.formatDateTime(System.currentTimeMillis())}  •  BizMaster Africa",
            36f,
            78f,
            subHeaderPaint
        )

        var y = 128f
        canvas.drawText("FINANCIAL SUMMARY", 36f, y, sectionPaint)
        y += 14f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 20f

        fun drawRow(label: String, value: String, highlightColor: Int? = null) {
            canvas.drawText(label, 36f, y, labelPaint)
            valuePaint.color = highlightColor ?: Color.parseColor("#0F172A")
            canvas.drawText(value, 559f, y, valuePaint)
            valuePaint.color = Color.parseColor("#0F172A")
            y += 20f
        }

        drawRow("Total Transactions", report.transactionCount.toString())
        drawRow("Gross Sales", Formatters.formatMoney(report.grossSales, cur))
        drawRow("Discounts Given", Formatters.formatMoney(report.totalDiscounts, cur))
        drawRow("Net Sales", Formatters.formatMoney(report.netSales, cur), Color.parseColor("#0F2544"))
        drawRow("Cost of Goods Sold", Formatters.formatMoney(report.totalCost, cur))
        drawRow("Estimated Gross Profit", Formatters.formatMoney(report.grossProfit, cur), Color.parseColor("#0E9F6E"))
        drawRow("Total Expenses", Formatters.formatMoney(report.totalExpenses, cur), Color.parseColor("#DC2626"))
        canvas.drawLine(36f, y - 8f, 559f, y - 8f, dividerPaint)
        drawRow(
            "Estimated Net Profit",
            Formatters.formatMoney(report.netProfit, cur),
            if (report.netProfit >= 0) Color.parseColor("#0E9F6E") else Color.parseColor("#DC2626")
        )
        drawRow("Total Outstanding Customer Debts", Formatters.formatMoney(report.outstandingDebts, cur), Color.parseColor("#D97706"))

        y += 14f
        canvas.drawText("EXPENSES BY CATEGORY", 36f, y, sectionPaint)
        y += 14f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 20f
        if (report.expensesByCategory.isEmpty()) {
            canvas.drawText("No expenses recorded in this period.", 36f, y, labelPaint)
            y += 20f
        } else {
            report.expensesByCategory.take(7).forEach { (cat, amt) ->
                drawRow(cat, Formatters.formatMoney(amt, cur))
            }
        }

        y += 14f
        canvas.drawText("BEST-SELLING PRODUCTS", 36f, y, sectionPaint)
        y += 14f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 20f
        if (report.bestSellers.isEmpty()) {
            canvas.drawText("No product sales recorded in this period.", 36f, y, labelPaint)
            y += 20f
        } else {
            report.bestSellers.take(8).forEach { item ->
                if (y < 760f) {
                    drawRow("${item.productName} (${item.quantitySold} sold)", Formatters.formatMoney(item.revenue, cur))
                }
            }
        }

        if (y < 720f && report.lowStockProducts.isNotEmpty()) {
            y += 14f
            canvas.drawText("LOW STOCK ALERTS", 36f, y, sectionPaint)
            y += 14f
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            y += 20f
            report.lowStockProducts.take(6).forEach { p ->
                if (y < 800f) {
                    drawRow(p.name, "${p.quantity} ${p.unit} left", Color.parseColor("#D97706"))
                }
            }
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun buildReceiptText(saleWithItems: SaleWithItems, settings: BusinessSettings): String {
        val s = saleWithItems.sale
        val cur = settings.currencyCode
        val sb = StringBuilder()
        sb.appendLine(settings.businessName.uppercase())
        if (settings.address.isNotBlank()) sb.appendLine(settings.address)
        if (settings.receiptShowPhone && settings.phone.isNotBlank()) sb.appendLine("Tel: ${settings.phone}")
        if (settings.receiptHeader.isNotBlank()) sb.appendLine(settings.receiptHeader)
        sb.appendLine("--------------------------------")
        sb.appendLine("Receipt: ${s.receiptNumber}")
        sb.appendLine("Date: ${Formatters.formatDateTime(s.timestamp)}")
        if (!s.customerName.isNullOrBlank()) sb.appendLine("Customer: ${s.customerName}")
        sb.appendLine("Payment: ${s.paymentMethod.replace("_", " ")}")
        if (s.paymentReference.isNotBlank()) sb.appendLine("Ref: ${s.paymentReference}")
        sb.appendLine("--------------------------------")
        saleWithItems.items.forEach { item ->
            sb.appendLine("${item.productName}")
            sb.appendLine("  ${item.quantity} ${item.unit} x ${Formatters.formatMoney(item.sellingPrice, cur)} = ${Formatters.formatMoney(item.lineTotal, cur)}")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("Subtotal: ${Formatters.formatMoney(s.subtotal, cur)}")
        if (s.discountAmount > 0) sb.appendLine("Discount: -${Formatters.formatMoney(s.discountAmount, cur)}")
        sb.appendLine("TOTAL: ${Formatters.formatMoney(s.totalAmount, cur)}")
        sb.appendLine("Paid: ${Formatters.formatMoney(s.amountPaid, cur)}")
        if (s.changeGiven > 0) sb.appendLine("Change: ${Formatters.formatMoney(s.changeGiven, cur)}")
        if (s.balanceDue > 0) sb.appendLine("Balance Due: ${Formatters.formatMoney(s.balanceDue, cur)}")
        sb.appendLine("--------------------------------")
        if (settings.receiptFooter.isNotBlank()) sb.appendLine(settings.receiptFooter)
        return sb.toString()
    }

    fun buildReceiptPdfBytes(saleWithItems: SaleWithItems, settings: BusinessSettings): ByteArray {
        val doc = PdfDocument()
        val height = (420 + saleWithItems.items.size * 34).coerceAtLeast(480)
        val pageInfo = PdfDocument.PageInfo.Builder(320, height, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val cur = settings.currencyCode
        val s = saleWithItems.sale

        val centerBold = Paint().apply {
            color = Color.parseColor("#0F2544")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val centerMuted = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val leftPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            isAntiAlias = true
        }
        val rightPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val boldLeft = Paint(leftPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val boldRight = Paint(rightPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val dash = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = 32f
        canvas.drawText(settings.businessName, 160f, y, centerBold); y += 16f
        if (settings.address.isNotBlank()) { canvas.drawText(settings.address, 160f, y, centerMuted); y += 14f }
        if (settings.receiptShowPhone && settings.phone.isNotBlank()) { canvas.drawText("Tel: ${settings.phone}", 160f, y, centerMuted); y += 14f }
        if (settings.receiptHeader.isNotBlank()) { canvas.drawText(settings.receiptHeader, 160f, y, centerMuted); y += 14f }
        canvas.drawLine(18f, y, 302f, y, dash); y += 18f

        canvas.drawText("Receipt: ${s.receiptNumber}", 18f, y, leftPaint); y += 14f
        canvas.drawText("Date: ${Formatters.formatDateTime(s.timestamp)}", 18f, y, leftPaint); y += 14f
        if (!s.customerName.isNullOrBlank()) { canvas.drawText("Customer: ${s.customerName}", 18f, y, leftPaint); y += 14f }
        canvas.drawText("Payment: ${s.paymentMethod.replace("_", " ")}", 18f, y, leftPaint); y += 12f
        canvas.drawLine(18f, y, 302f, y, dash); y += 18f

        saleWithItems.items.forEach { item ->
            canvas.drawText(item.productName, 18f, y, boldLeft)
            canvas.drawText(Formatters.formatMoney(item.lineTotal, cur), 302f, y, rightPaint)
            y += 14f
            canvas.drawText("${item.quantity} ${item.unit} x ${Formatters.formatMoney(item.sellingPrice, cur)}", 22f, y, leftPaint)
            y += 18f
        }

        canvas.drawLine(18f, y - 4f, 302f, y - 4f, dash); y += 14f
        canvas.drawText("Subtotal", 18f, y, leftPaint)
        canvas.drawText(Formatters.formatMoney(s.subtotal, cur), 302f, y, rightPaint); y += 16f
        if (s.discountAmount > 0) {
            canvas.drawText("Discount", 18f, y, leftPaint)
            canvas.drawText("-${Formatters.formatMoney(s.discountAmount, cur)}", 302f, y, rightPaint); y += 16f
        }
        canvas.drawText("TOTAL", 18f, y, boldLeft)
        canvas.drawText(Formatters.formatMoney(s.totalAmount, cur), 302f, y, boldRight); y += 18f
        canvas.drawText("Amount Paid", 18f, y, leftPaint)
        canvas.drawText(Formatters.formatMoney(s.amountPaid, cur), 302f, y, rightPaint); y += 15f
        if (s.changeGiven > 0) {
            canvas.drawText("Change", 18f, y, leftPaint)
            canvas.drawText(Formatters.formatMoney(s.changeGiven, cur), 302f, y, rightPaint); y += 15f
        }
        if (s.balanceDue > 0) {
            canvas.drawText("Balance Due", 18f, y, boldLeft)
            canvas.drawText(Formatters.formatMoney(s.balanceDue, cur), 302f, y, boldRight); y += 15f
        }
        y += 8f
        canvas.drawLine(18f, y, 302f, y, dash); y += 20f
        if (settings.receiptFooter.isNotBlank()) {
            canvas.drawText(settings.receiptFooter, 160f, y, centerMuted)
        }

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
        sb.appendLine("Date: ${Formatters.formatDate(System.currentTimeMillis())}")
        sb.appendLine("Outstanding Balance: ${Formatters.formatMoney(customer.balance, cur)}")
        sb.appendLine("--------------------------------")
        if (transactions.isEmpty()) {
            sb.appendLine("No transactions recorded yet.")
        } else {
            transactions.forEach { tx ->
                val sign = if (tx.type == "DEBT") "+" else "-"
                sb.appendLine("${Formatters.formatDate(tx.timestamp)} | ${tx.type} | $sign${Formatters.formatMoney(tx.amount, cur)}")
                sb.appendLine("  ${tx.note} (Bal: ${Formatters.formatMoney(tx.balanceAfter, cur)})")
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
