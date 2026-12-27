package com.nuvi.staylynf.core.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.nuvi.staylynf.core.common.IndianCurrencyFormatter
import java.io.File
import java.io.FileOutputStream

data class PdfLineItem(
    val label: String,
    val amount: Double,
)

data class RentReceiptPdfData(
    val receiptId: String,
    val propertyName: String,
    val propertyAddress: String,
    val billingMonth: String,
    val tenantName: String,
    val roomAndBed: String,
    val items: List<PdfLineItem>,
    val totalAmount: Double,
    val paidAmount: Double,
    val paymentModesSummary: String, // e.g. "Cash ₹5,000 + UPI ₹5,678"
    val generatedDateLabel: String,
)

data class ExitSettlementPdfData(
    val settlementId: String,
    val propertyName: String,
    val tenantName: String,
    val roomAndBed: String,
    val moveInDate: String,
    val moveOutDate: String,
    val securityDepositHeld: Double,
    val proratedRent: Double,
    val finalElectricity: Double,
    val previousDues: Double,
    val damageDeductions: Double,
    val netRefundToTenant: Double,
    val generatedDateLabel: String,
)

/**
 * 100% offline, zero-cost A4 PDF generator for Rent Receipts & Exit Deposit Settlements.
 * Uses Android's built-in PdfDocument API — works in airplane mode and shares cleanly via FileProvider.
 */
class StayLynfPdfGenerator(
    private val context: Context,
) {
    private val brandTeal = Color.parseColor("#0F766E")
    private val mintTint = Color.parseColor("#E6F4F1")
    private val slateDark = Color.parseColor("#0F172A")
    private val slateMuted = Color.parseColor("#64748B")
    private val dividerGray = Color.parseColor("#E6E9EF")
    private val emeraldInk = Color.parseColor("#15803D")
    private val roseInk = Color.parseColor("#BE123C")

    fun generateRentReceipt(data: RentReceiptPdfData): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(
            StayLynfPdfSpec.PAGE_WIDTH_A4_POINTS,
            StayLynfPdfSpec.PAGE_HEIGHT_A4_POINTS,
            1,
        ).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val margin = 40f
        val pageWidth = StayLynfPdfSpec.PAGE_WIDTH_A4_POINTS.toFloat()
        var y = 0f

        // Header banner
        val bannerPaint = Paint().apply { color = brandTeal }
        canvas.drawRect(0f, 0f, pageWidth, 108f, bannerPaint)

        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 11f
        }
        canvas.drawText(data.propertyName, margin, 44f, whiteBold)
        canvas.drawText(data.propertyAddress, margin, 64f, whiteSub)
        canvas.drawText("RENT RECEIPT · ${data.billingMonth}", margin, 88f, whiteSub)

        y = 140f
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 11.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 10.5f
        }
        val rightAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = dividerGray
            strokeWidth = 1f
        }

        // Tenant metadata
        canvas.drawText("Tenant: ${data.tenantName}", margin, y, headingPaint)
        canvas.drawText("Receipt #${data.receiptId.take(8).uppercase()}", pageWidth - margin, y, rightAmountPaint)
        y += 18f
        canvas.drawText("Room / Bed: ${data.roomAndBed}", margin, y, mutedPaint)
        canvas.drawText("Date: ${data.generatedDateLabel}", pageWidth - margin, y, rightAmountPaint)
        y += 22f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 26f

        // Itemized charges
        canvas.drawText("Itemized Charges", margin, y, headingPaint)
        y += 22f
        for (item in data.items) {
            canvas.drawText(item.label, margin, y, bodyPaint)
            canvas.drawText(
                IndianCurrencyFormatter.format(item.amount),
                pageWidth - margin,
                y,
                rightAmountPaint,
            )
            y += 20f
        }

        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 24f

        // Totals summary box
        val summaryRect = RectF(margin, y - 16f, pageWidth - margin, y + 62f)
        canvas.drawRoundRect(summaryRect, 10f, 10f, Paint().apply { color = mintTint })

        val totalRight = Paint(rightAmountPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 13f
        }
        canvas.drawText("Total Billed", margin + 14f, y + 4f, headingPaint)
        canvas.drawText(IndianCurrencyFormatter.format(data.totalAmount), pageWidth - margin - 14f, y + 4f, totalRight)

        y += 22f
        val paidPaint = Paint(totalRight).apply { color = emeraldInk }
        canvas.drawText("Total Paid (${data.paymentModesSummary})", margin + 14f, y + 4f, bodyPaint)
        canvas.drawText(IndianCurrencyFormatter.format(data.paidAmount), pageWidth - margin - 14f, y + 4f, paidPaint)

        y += 22f
        val remaining = (data.totalAmount - data.paidAmount).coerceAtLeast(0.0)
        val duePaint = Paint(totalRight).apply { color = if (remaining > 0) roseInk else emeraldInk }
        canvas.drawText("Balance Due", margin + 14f, y + 4f, headingPaint)
        canvas.drawText(IndianCurrencyFormatter.format(remaining), pageWidth - margin - 14f, y + 4f, duePaint)

        // Footer
        canvas.drawText(
            "Generated offline by StayLynf · Digital receipt valid without physical signature",
            margin,
            StayLynfPdfSpec.PAGE_HEIGHT_A4_POINTS - 36f,
            mutedPaint,
        )

        doc.finishPage(page)
        return writePdfToCache(doc, "rent_receipt_${data.billingMonth}_${data.receiptId.take(8)}.pdf")
    }

    fun generateExitSettlement(data: ExitSettlementPdfData): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(
            StayLynfPdfSpec.PAGE_WIDTH_A4_POINTS,
            StayLynfPdfSpec.PAGE_HEIGHT_A4_POINTS,
            1,
        ).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val margin = 40f
        val pageWidth = StayLynfPdfSpec.PAGE_WIDTH_A4_POINTS.toFloat()

        canvas.drawRect(0f, 0f, pageWidth, 100f, Paint().apply { color = brandTeal })
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 11f
        }
        canvas.drawText(data.propertyName, margin, 42f, whiteBold)
        canvas.drawText("FINAL EXIT & SECURITY DEPOSIT SETTLEMENT", margin, 68f, whiteSub)

        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 11.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 10.5f
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
        }

        var y = 134f
        canvas.drawText("Tenant: ${data.tenantName} (${data.roomAndBed})", margin, y, headingPaint)
        y += 18f
        canvas.drawText("Stay: ${data.moveInDate} → ${data.moveOutDate} · Generated ${data.generatedDateLabel}", margin, y, mutedPaint)
        y += 28f

        val rows = listOf(
            "Security Deposit Held" to "+ ${IndianCurrencyFormatter.format(data.securityDepositHeld)}",
            "Prorated Final Month Rent" to "- ${IndianCurrencyFormatter.format(data.proratedRent)}",
            "Final Electricity Share" to "- ${IndianCurrencyFormatter.format(data.finalElectricity)}",
            "Pending Previous Dues" to "- ${IndianCurrencyFormatter.format(data.previousDues)}",
            "Cleaning / Damage Deductions" to "- ${IndianCurrencyFormatter.format(data.damageDeductions)}",
        )

        for ((label, value) in rows) {
            canvas.drawText(label, margin, y, bodyPaint)
            canvas.drawText(value, pageWidth - margin, y, rightPaint)
            y += 22f
        }

        y += 14f
        val isRefund = data.netRefundToTenant >= 0
        val boxRect = RectF(margin, y - 16f, pageWidth - margin, y + 26f)
        canvas.drawRoundRect(boxRect, 10f, 10f, Paint().apply { color = mintTint })

        val netLabel = if (isRefund) "Net Refund to Tenant" else "Net Balance Payable by Tenant"
        val netPaint = Paint(rightPaint).apply {
            color = if (isRefund) emeraldInk else roseInk
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(netLabel, margin + 14f, y + 10f, headingPaint)
        canvas.drawText(
            IndianCurrencyFormatter.format(kotlin.math.abs(data.netRefundToTenant)),
            pageWidth - margin - 14f,
            y + 10f,
            netPaint,
        )

        canvas.drawText(
            "Generated offline by StayLynf · Settlement #${data.settlementId.take(8).uppercase()}",
            margin,
            StayLynfPdfSpec.PAGE_HEIGHT_A4_POINTS - 36f,
            mutedPaint,
        )

        doc.finishPage(page)
        return writePdfToCache(doc, "exit_settlement_${data.settlementId.take(8)}.pdf")
    }

    private fun writePdfToCache(doc: PdfDocument, fileName: String): File {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            doc.writeTo(out)
        }
        doc.close()
        return file
    }
}
