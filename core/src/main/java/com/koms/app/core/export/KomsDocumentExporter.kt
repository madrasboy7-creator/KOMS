package com.koms.app.core.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.koms.app.ui.components.createQrBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StudentIdCardData(
    val organisationName: String = "OKINAWA SHORIN RYU KARATE DO - INDIA",
    val dojoName: String,
    val branchCode: String,
    val studentId: String,
    val fullName: String,
    val dateOfBirth: String?,
    val bloodGroup: String?,
    val beltRank: String?,
    val validStatus: String,
    val emergencyContact: String?,
    val qrPayload: String,
)

data class FeeReceiptPdfData(
    val organisationName: String = "OKINAWA SHORIN RYU KARATE DO - INDIA",
    val receiptNumber: String,
    val dojoName: String,
    val dojoAddress: String?,
    val studentName: String,
    val studentId: String,
    val feeTypeName: String,
    val billingPeriod: String,
    val totalAmountInr: String,
    val amountPaidInr: String,
    val balanceAfterInr: String,
    val paymentMethod: String,
    val paymentDate: String,
    val status: String,
    val issuedByName: String,
    val remarks: String?,
)

object KomsDocumentExporter {
    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842

    private val DEEP_RED = Color.rgb(132, 27, 39)
    private val OBSIDIAN = Color.rgb(23, 23, 25)
    private val GOLD = Color.rgb(213, 173, 85)
    private val MUTED_GRAY = Color.rgb(90, 96, 110)

    private fun ensureExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun drawKomsHeader(canvas: Canvas, title: String, subtitle: String): Float {
        val bgPaint = Paint().apply { color = OBSIDIAN }
        val accentPaint = Paint().apply { color = DEEP_RED }
        val goldPaint = Paint().apply { color = GOLD }

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, bgPaint)
        canvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 96f, goldPaint)
        canvas.drawRect(0f, 0f, 12f, 96f, accentPaint)

        val orgPaint = Paint().apply {
            color = GOLD
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(220, 224, 230)
            textSize = 11f
            isAntiAlias = true
        }

        canvas.drawText("OKINAWA SHORIN RYU KARATE DO - INDIA | KOMS", 32f, 30f, orgPaint)
        canvas.drawText(title, 32f, 56f, titlePaint)
        canvas.drawText(subtitle, 32f, 78f, subPaint)
        return 122f
    }

    private fun drawSectionRows(
        canvas: Canvas,
        startY: Float,
        sectionTitle: String,
        rows: List<Pair<String, String>>,
    ): Float {
        var y = startY
        val headPaint = Paint().apply {
            color = DEEP_RED
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(225, 228, 234)
            strokeWidth = 1f
        }
        val labelPaint = Paint().apply {
            color = MUTED_GRAY
            textSize = 10.5f
            isAntiAlias = true
        }
        val valPaint = Paint().apply {
            color = OBSIDIAN
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        canvas.drawText(sectionTitle, 32f, y, headPaint)
        y += 8f
        canvas.drawLine(32f, y, PAGE_WIDTH - 32f, y, linePaint)
        y += 18f

        for ((label, value) in rows) {
            if (y > PAGE_HEIGHT - 56f) break
            canvas.drawText(label, 34f, y, labelPaint)
            val safeValue = value.ifBlank { "—" }.take(75)
            canvas.drawText(safeValue, 220f, y, valPaint)
            y += 18f
        }
        return y + 10f
    }

    suspend fun generateStudentProfilePdf(
        context: Context,
        studentName: String,
        studentId: String,
        dojoName: String,
        personalRows: List<Pair<String, String>>,
        karateRows: List<Pair<String, String>>,
        academicSummaryRows: List<Pair<String, String>>,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawKomsHeader(
                canvas,
                title = "OFFICIAL STUDENT PROFILE",
                subtitle = "$studentName • $studentId • $dojoName",
            )
            y = drawSectionRows(canvas, y, "PERSONAL INFORMATION", personalRows)
            y = drawSectionRows(canvas, y, "KARATE & DOJO DETAILS", karateRows)
            drawSectionRows(canvas, y, "ATTENDANCE & FEES SUMMARY", academicSummaryRows)

            val footerPaint = Paint().apply {
                color = MUTED_GRAY
                textSize = 9f
                isAntiAlias = true
            }
            val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            canvas.drawText("Generated from KOMS Student Management System on $stamp", 32f, PAGE_HEIGHT - 24f, footerPaint)

            doc.finishPage(page)
            val safeId = studentId.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(ensureExportDir(context), "KOMS_Profile_${safeId}.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            file
        }
    }

    suspend fun generateStudentIdCardPdf(
        context: Context,
        card: StudentIdCardData,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, 420, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val cardPaint = Paint().apply { color = OBSIDIAN }
            val borderPaint = Paint().apply {
                color = GOLD
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            val bandPaint = Paint().apply { color = DEEP_RED }

            canvas.drawRoundRect(28f, 28f, PAGE_WIDTH - 28f, 388f, 18f, 18f, cardPaint)
            canvas.drawRoundRect(28f, 28f, PAGE_WIDTH - 28f, 388f, 18f, 18f, borderPaint)
            canvas.drawRect(28f, 28f, PAGE_WIDTH - 28f, 84f, bandPaint)

            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subGoldPaint = Paint().apply {
                color = GOLD
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val namePaint = Paint().apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val infoPaint = Paint().apply {
                color = Color.rgb(228, 232, 240)
                textSize = 11.5f
                isAntiAlias = true
            }

            canvas.drawText(card.organisationName, 44f, 54f, titlePaint)
            canvas.drawText("OFFICIAL DOJO STUDENT IDENTITY CARD", 44f, 72f, subGoldPaint)

            canvas.drawText(card.fullName, 44f, 124f, namePaint)
            canvas.drawText("Student ID: ${card.studentId}", 44f, 148f, subGoldPaint)
            canvas.drawText("Dojo: ${card.dojoName} (${card.branchCode})", 44f, 174f, infoPaint)
            canvas.drawText("Belt Rank: ${card.beltRank ?: "White Belt"}", 44f, 196f, infoPaint)
            canvas.drawText("DOB: ${card.dateOfBirth ?: "—"}   Blood Group: ${card.bloodGroup ?: "—"}", 44f, 218f, infoPaint)
            canvas.drawText("Status: ${card.validStatus}", 44f, 240f, infoPaint)
            canvas.drawText("Emergency: ${card.emergencyContact ?: "—"}", 44f, 262f, infoPaint)

            createQrBitmap(card.qrPayload, sizePx = 150)?.let { qrBmp ->
                val qrBg = Paint().apply { color = Color.WHITE }
                canvas.drawRoundRect(PAGE_WIDTH - 200f, 112f, PAGE_WIDTH - 48f, 264f, 8f, 8f, qrBg)
                canvas.drawBitmap(qrBmp, PAGE_WIDTH - 196f, 116f, null)
            }

            canvas.drawText("Verify via KOMS QR Attendance & Portal", 44f, 358f, infoPaint)

            doc.finishPage(page)
            val safeId = card.studentId.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(ensureExportDir(context), "KOMS_ID_Card_${safeId}.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            file
        }
    }

    suspend fun generateFeeReceiptPdf(
        context: Context,
        receipt: FeeReceiptPdfData,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, 600, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawKomsHeader(
                canvas,
                title = "OFFICIAL FEE PAYMENT RECEIPT",
                subtitle = "Receipt #${receipt.receiptNumber} • Manual INR Collection",
            )
            y = drawSectionRows(
                canvas,
                y,
                "DOJO & STUDENT DETAILS",
                listOf(
                    "Dojo Name" to receipt.dojoName,
                    "Dojo Address" to (receipt.dojoAddress ?: "—"),
                    "Student Name" to receipt.studentName,
                    "Student ID" to receipt.studentId,
                    "Receipt No" to receipt.receiptNumber,
                    "Payment Date" to receipt.paymentDate,
                ),
            )
            y = drawSectionRows(
                canvas,
                y,
                "PAYMENT BREAKDOWN (INR)",
                listOf(
                    "Fee Category" to receipt.feeTypeName,
                    "Billing Period" to receipt.billingPeriod,
                    "Total Assessed" to "₹${receipt.totalAmountInr}",
                    "Amount Paid Now" to "₹${receipt.amountPaidInr}",
                    "Remaining Balance" to "₹${receipt.balanceAfterInr}",
                    "Payment Method" to receipt.paymentMethod,
                    "Fee Status" to receipt.status,
                    "Recorded By" to receipt.issuedByName,
                    "Remarks" to (receipt.remarks ?: "—"),
                ),
            )

            val notePaint = Paint().apply {
                color = MUTED_GRAY
                textSize = 9.5f
                isAntiAlias = true
            }
            canvas.drawText(
                "Note: Computer-generated receipt for manual fee collection recorded inside KOMS.",
                32f,
                y + 12f,
                notePaint,
            )

            doc.finishPage(page)
            val safeRcpt = receipt.receiptNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(ensureExportDir(context), "KOMS_Receipt_${safeRcpt}.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            file
        }
    }

    suspend fun generateReportPdf(
        context: Context,
        fileNamePrefix: String,
        title: String,
        subtitle: String,
        summaryRows: List<Pair<String, String>>,
        tableHeader: String,
        tableLines: List<String>,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawKomsHeader(canvas, title = title, subtitle = subtitle)
            y = drawSectionRows(canvas, y, "SUMMARY", summaryRows)

            val headPaint = Paint().apply {
                color = DEEP_RED
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val rowPaint = Paint().apply {
                color = OBSIDIAN
                textSize = 9.5f
                isAntiAlias = true
            }
            canvas.drawText(tableHeader, 32f, y + 4f, headPaint)
            y += 22f
            for (line in tableLines) {
                if (y > PAGE_HEIGHT - 36f) break
                canvas.drawText(line.take(92), 34f, y, rowPaint)
                y += 16f
            }

            doc.finishPage(page)
            val safePrefix = fileNamePrefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(ensureExportDir(context), "${safePrefix}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            file
        }
    }

    suspend fun writeCsvReportFile(
        context: Context,
        fileNamePrefix: String,
        csvContent: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safePrefix = fileNamePrefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(ensureExportDir(context), "${safePrefix}_${System.currentTimeMillis()}.csv")
            file.writeText("\uFEFF$csvContent", Charsets.UTF_8)
            file
        }
    }

    fun shareOrOpenExportedFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export ${file.name}")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
