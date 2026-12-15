package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.PrintJobLog
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItem
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LabelPrintFormat(val label: String, val subtitle: String) {
    A4_SHEET("Kertas Stiker A4", "10 stiker per halaman (2 kolom x 5 baris)"),
    THERMAL_58MM("Printer Thermal 58mm", "1 stiker per potongan roll (58 x 40 mm)"),
    THERMAL_80MM("Printer Thermal 80mm", "1 stiker lebar per roll (80 x 50 mm)")
}

object PdfAndPrintHelper {

    private val idLocale = Locale.forLanguageTag("id-ID")
    private val currencyFormat by lazy { NumberFormat.getNumberInstance(idLocale) }
    private val dateTimeFormat by lazy { SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale) }
    private val shortDateFormat by lazy { SimpleDateFormat("dd/MM/yyyy", idLocale) }

    fun formatRupiah(amount: Long): String = "Rp ${currencyFormat.format(amount)}"

    fun printFullInventoryReport(
        context: Context,
        inks: List<InkCartridge>,
        coveragePercent: Int,
        showCostPrice: Boolean,
        actorName: String
    ) {
        val sortedInks = inks.sortedWith(compareBy({ it.rackLocation }, { it.printerModel }, { it.inkCode }))
        val jobName = "Laporan_Inventaris_TintaStok_LIXIL"
        launchPdfPrintJob(
            context = context,
            jobName = jobName,
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        ) { pdf ->
            val rowsPerPage = 22
            val chunks = if (sortedInks.isEmpty()) listOf(emptyList()) else sortedInks.chunked(rowsPerPage)
            val totalPages = chunks.size

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 9.2f
            }
            val headerBgPaint = Paint().apply { color = Color.rgb(255, 241, 232) }
            val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(154, 52, 18)
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.0f
            }
            val subCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 7.0f
            }
            val dividerPaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 0.75f
            }

            val totalBottles = sortedInks.sumOf { it.stockBottles.coerceAtLeast(0L) }
            val totalAssetValue = sortedInks.sumOf { it.stockBottles.coerceAtLeast(0L) * it.unitPriceIdr.coerceAtLeast(0L) }

            chunks.forEachIndexed { pageIndex, pageRows ->
                val page = pdf.startPage(pageIndex)
                val canvas = page.canvas
                val w = page.info.pageWidth.toFloat()
                val h = page.info.pageHeight.toFloat()
                val margin = 28f
                var y = 36f

                canvas.drawText("LAPORAN INVENTARIS TINTA PRINTER - LIXIL", margin, y, titlePaint)
                y += 15f
                val summaryLine = buildString {
                    append("Dicetak: ${dateTimeFormat.format(Date())} • Oleh: ${actorName.ifBlank { "Petugas Gudang" }}")
                    append(" • Total: ${sortedInks.size} item ($totalBottles btl)")
                    if (showCostPrice && totalAssetValue > 0L) {
                        append(" • Nilai Aset: ${formatRupiah(totalAssetValue)}")
                    }
                }
                canvas.drawText(summaryLine, margin, y, subtitlePaint)
                y += 16f

                canvas.drawRect(margin, y, w - margin, y + 20f, headerBgPaint)
                val hy = y + 13f
                canvas.drawText("SKU / Batch", margin + 4f, hy, headerTextPaint)
                canvas.drawText("Printer & Warna", margin + 106f, hy, headerTextPaint)
                canvas.drawText("Lokasi Rak", margin + 250f, hy, headerTextPaint)
                canvas.drawText("Stok (Satuan)", margin + 344f, hy, headerTextPaint)
                canvas.drawText("Tangki", margin + 422f, hy, headerTextPaint)
                canvas.drawText("Est.Hal", margin + 458f, hy, headerTextPaint)
                canvas.drawText(if (showCostPrice) "Modal/Btl" else "Status", margin + 502f, hy, headerTextPaint)
                y += 22f

                pageRows.forEach { ink ->
                    val status = InkCalculator.stockStatus(ink).label
                    val estPages = InkCalculator.totalEstimatedPages(ink, coveragePercent)
                    val rowY = y + 11f
                    canvas.drawText(ink.effectiveSku().take(16), margin + 4f, rowY, cellPaint)
                    canvas.drawText(
                        "${ink.printerModel.take(19)} (${ink.resolvedColor.shortCode})".take(25),
                        margin + 106f,
                        rowY,
                        cellPaint
                    )
                    canvas.drawText(ink.rackLocation.ifBlank { "-" }.take(16), margin + 250f, rowY, cellPaint)
                    canvas.drawText(InkCalculator.formatMultiUnitStock(ink, compact = true).take(14), margin + 344f, rowY, cellPaint)
                    canvas.drawText("${ink.currentLevelPercent}%", margin + 422f, rowY, cellPaint)
                    canvas.drawText("${currencyFormat.format(estPages)}", margin + 458f, rowY, cellPaint)
                    val lastCol = if (showCostPrice && ink.unitPriceIdr > 0L) {
                        formatRupiah(ink.unitPriceIdr)
                    } else {
                        status
                    }
                    canvas.drawText(lastCol.take(12), margin + 502f, rowY, cellPaint)

                    val batchOrExp = buildList {
                        if (ink.batchCode.isNotBlank()) add("Batch: ${ink.batchCode}")
                        if (ink.expiryDateMillis > 0L) add("Exp: ${shortDateFormat.format(Date(ink.expiryDateMillis))}")
                    }.joinToString(" • ")
                    if (batchOrExp.isNotBlank()) {
                        canvas.drawText(batchOrExp.take(40), margin + 4f, rowY + 9f, subCellPaint)
                        y += 24f
                    } else {
                        y += 19f
                    }
                    canvas.drawLine(margin, y, w - margin, y, dividerPaint)
                }

                canvas.drawText(
                    "TintaStok LIXIL • Halaman ${pageIndex + 1} dari $totalPages • Created by: Muhammad Azriel Fahrezhy",
                    margin,
                    h - 20f,
                    subtitlePaint
                )
                pdf.finishPage(page)
            }
        }
    }

    fun printBarcodeLabels(
        context: Context,
        inks: List<InkCartridge>,
        format: LabelPrintFormat = LabelPrintFormat.A4_SHEET
    ) {
        val targets = inks.take(60)
        if (targets.isEmpty()) return

        when (format) {
            LabelPrintFormat.A4_SHEET -> printA4BarcodeLabels(context, targets)
            LabelPrintFormat.THERMAL_58MM -> printThermalBarcodeLabels(context, targets, is80mm = false)
            LabelPrintFormat.THERMAL_80MM -> printThermalBarcodeLabels(context, targets, is80mm = true)
        }
    }

    private fun printA4BarcodeLabels(context: Context, targets: List<InkCartridge>) {
        launchPdfPrintJob(
            context = context,
            jobName = "Label_Barcode_QR_A4_TintaStok",
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        ) { pdf ->
            val cols = 2
            val rowsPerPage = 5
            val perPage = cols * rowsPerPage
            val chunks = targets.chunked(perPage)

            val borderPaint = Paint().apply {
                color = Color.GRAY
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 8.0f
            }
            val rackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            chunks.forEachIndexed { pageIndex, pageItems ->
                val page = pdf.startPage(pageIndex)
                val canvas = page.canvas
                val pageW = page.info.pageWidth.toFloat()
                val pageH = page.info.pageHeight.toFloat()
                val margin = 24f
                val gap = 12f
                val cardW = (pageW - margin * 2 - gap) / cols
                val cardH = (pageH - margin * 2 - gap * (rowsPerPage - 1)) / rowsPerPage

                pageItems.forEachIndexed { idx, ink ->
                    val col = idx % cols
                    val row = idx / cols
                    val left = margin + col * (cardW + gap)
                    val top = margin + row * (cardH + gap)
                    val right = left + cardW
                    val bottom = top + cardH
                    canvas.drawRect(left, top, right, bottom, borderPaint)

                    val sku = ink.effectiveSku()
                    val qrBmp = MediaAndBarcodeUtils.generateQrBitmap(sku, 160)
                    val qrSize = (cardH - 22f).coerceAtMost(88f)
                    if (qrBmp != null) {
                        val dst = Rect(
                            (left + 10f).toInt(),
                            (top + 11f).toInt(),
                            (left + 10f + qrSize).toInt(),
                            (top + 11f + qrSize).toInt()
                        )
                        try {
                            canvas.drawBitmap(qrBmp, null, dst, null)
                        } finally {
                            qrBmp.recycle()
                        }
                    }

                    val tx = left + qrSize + 16f
                    canvas.drawText("${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})", tx, top + 20f, titlePaint)
                    canvas.drawText("SKU: $sku", tx, top + 33f, metaPaint)
                    canvas.drawText("Printer: ${ink.printerModel.take(22)}", tx, top + 45f, metaPaint)
                    canvas.drawText(
                        "Rak: ${ink.rackLocation.ifBlank { "Gudang" }.take(22)}",
                        tx,
                        top + 58f,
                        rackPaint
                    )
                    if (ink.batchCode.isNotBlank() || ink.expiryDateMillis > 0L) {
                        val batchTxt = buildString {
                            if (ink.batchCode.isNotBlank()) append("Lot:${ink.batchCode.take(10)} ")
                            if (ink.expiryDateMillis > 0L) append("Exp:${shortDateFormat.format(Date(ink.expiryDateMillis))}")
                        }
                        canvas.drawText(batchTxt.trim(), tx, top + 70f, metaPaint)
                    }

                    val barBmp = MediaAndBarcodeUtils.generateBarcodeBitmap(sku, 220, 40)
                    if (barBmp != null) {
                        val barDst = Rect(
                            tx.toInt(),
                            (bottom - 32f).toInt(),
                            (right - 10f).toInt(),
                            (bottom - 8f).toInt()
                        )
                        try {
                            canvas.drawBitmap(barBmp, null, barDst, null)
                        } finally {
                            barBmp.recycle()
                        }
                    }
                }
                pdf.finishPage(page)
            }
        }
    }

    private fun printThermalBarcodeLabels(
        context: Context,
        targets: List<InkCartridge>,
        is80mm: Boolean
    ) {
        val mediaSize = if (is80mm) {
            PrintAttributes.MediaSize("THERMAL_80MM", "Thermal 80x50mm", 3150, 1969)
        } else {
            PrintAttributes.MediaSize("THERMAL_58MM", "Thermal 58x40mm", 2283, 1575)
        }
        launchPdfPrintJob(
            context = context,
            jobName = if (is80mm) "Label_Thermal_80mm_TintaStok" else "Label_Thermal_58mm_TintaStok",
            mediaSize = mediaSize
        ) { pdf ->
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = if (is80mm) 9.5f else 8.0f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = if (is80mm) 7.5f else 6.4f
            }

            targets.forEachIndexed { pageIndex, ink ->
                val page = pdf.startPage(pageIndex)
                val canvas = page.canvas
                val w = page.info.pageWidth.toFloat()
                val h = page.info.pageHeight.toFloat()
                val pad = 8f
                val sku = ink.effectiveSku()

                val qrSize = (h * 0.48f).coerceIn(42f, 66f)
                val qrBmp = MediaAndBarcodeUtils.generateQrBitmap(sku, 140)
                if (qrBmp != null) {
                    try {
                        canvas.drawBitmap(
                            qrBmp,
                            null,
                            Rect(pad.toInt(), pad.toInt(), (pad + qrSize).toInt(), (pad + qrSize).toInt()),
                            null
                        )
                    } finally {
                        qrBmp.recycle()
                    }
                }

                val tx = pad + qrSize + 6f
                canvas.drawText("${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})", tx, pad + 12f, titlePaint)
                canvas.drawText(ink.printerModel.take(20), tx, pad + 23f, metaPaint)
                canvas.drawText("Rak: ${ink.rackLocation.ifBlank { "-" }.take(16)}", tx, pad + 34f, metaPaint)
                if (ink.batchCode.isNotBlank() || ink.expiryDateMillis > 0L) {
                    val info = if (ink.expiryDateMillis > 0L) {
                        "Exp: ${shortDateFormat.format(Date(ink.expiryDateMillis))}"
                    } else {
                        "Lot: ${ink.batchCode.take(12)}"
                    }
                    canvas.drawText(info, tx, pad + 45f, metaPaint)
                }

                val barBmp = MediaAndBarcodeUtils.generateBarcodeBitmap(sku, 240, 44)
                if (barBmp != null) {
                    try {
                        canvas.drawBitmap(
                            barBmp,
                            null,
                            Rect(
                                pad.toInt(),
                                (h - 32f).toInt(),
                                (w - pad).toInt(),
                                (h - 12f).toInt()
                            ),
                            null
                        )
                    } finally {
                        barBmp.recycle()
                    }
                }
                canvas.drawText(sku, pad, h - 3f, metaPaint)
                pdf.finishPage(page)
            }
        }
    }

    fun printHandoverProof(
        context: Context,
        logs: List<PrintJobLog>,
        recipientName: String,
        issuerName: String,
        issuerSignature: Bitmap? = null,
        recipientSignature: Bitmap? = null
    ) {
        val targetLogs = logs.take(25)
        launchPdfPrintJob(
            context = context,
            jobName = "Bukti_Serah_Terima_TintaStok",
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        ) { pdf ->
            val page = pdf.startPage(0)
            val canvas = page.canvas
            val w = page.info.pageWidth.toFloat()
            val margin = 32f
            var y = 40f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 0.8f
            }

            canvas.drawText("BUKTI SERAH TERIMA & MUTASI TINTA PRINTER", margin, y, titlePaint)
            y += 18f
            canvas.drawText("Tanggal Dokumen : ${dateTimeFormat.format(Date())}", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Diserahkan Oleh : ${issuerName.ifBlank { "Petugas Gudang / IT" }}", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Penerima / Divisi : ${recipientName.ifBlank { "Perwakilan Divisi LIXIL" }}", margin, y, bodyPaint)
            y += 18f
            canvas.drawLine(margin, y, w - margin, y, linePaint)
            y += 16f

            canvas.drawText("No", margin, y, boldPaint)
            canvas.drawText("Jenis", margin + 26f, y, boldPaint)
            canvas.drawText("Barang / Tinta", margin + 125f, y, boldPaint)
            canvas.drawText("Perubahan", margin + 335f, y, boldPaint)
            canvas.drawText("Keterangan", margin + 410f, y, boldPaint)
            y += 8f
            canvas.drawLine(margin, y, w - margin, y, linePaint)
            y += 14f

            if (targetLogs.isEmpty()) {
                canvas.drawText("Belum ada log mutasi yang dipilih.", margin, y, bodyPaint)
                y += 20f
            } else {
                targetLogs.forEachIndexed { idx, log ->
                    val deltaStr = when {
                        log.deltaBottles != 0L -> if (log.deltaBottles > 0) "+${log.deltaBottles} btl" else "${log.deltaBottles} btl"
                        log.pagesCount > 0L -> "${log.pagesCount} hal"
                        else -> "${log.deltaPercent}%"
                    }
                    canvas.drawText("${idx + 1}.", margin, y, bodyPaint)
                    canvas.drawText(log.resolvedAction.label.take(15), margin + 26f, y, bodyPaint)
                    canvas.drawText(log.inkLabel.take(32), margin + 125f, y, bodyPaint)
                    canvas.drawText(deltaStr, margin + 335f, y, bodyPaint)
                    canvas.drawText(log.reason.ifBlank { "-" }.take(22), margin + 410f, y, bodyPaint)
                    y += 17f
                    canvas.drawLine(margin, y - 5f, w - margin, y - 5f, linePaint)
                }
            }

            val sigBlockTop = (y + 28f).coerceAtLeast(620f).coerceAtMost(690f)
            canvas.drawText("Yang Menyerahkan,", margin + 20f, sigBlockTop, bodyPaint)
            canvas.drawText("Penerima Barang,", w - margin - 160f, sigBlockTop, bodyPaint)

            val sigHeight = 52f
            val sigWidth = 140f
            issuerSignature?.let { bmp ->
                val dst = Rect(
                    (margin + 16f).toInt(),
                    (sigBlockTop + 6f).toInt(),
                    (margin + 16f + sigWidth).toInt(),
                    (sigBlockTop + 6f + sigHeight).toInt()
                )
                canvas.drawBitmap(bmp, null, dst, null)
            }
            recipientSignature?.let { bmp ->
                val left = w - margin - 165f
                val dst = Rect(
                    left.toInt(),
                    (sigBlockTop + 6f).toInt(),
                    (left + sigWidth).toInt(),
                    (sigBlockTop + 6f + sigHeight).toInt()
                )
                canvas.drawBitmap(bmp, null, dst, null)
            }

            val nameY = sigBlockTop + 66f
            canvas.drawText("( ${issuerName.ifBlank { "Admin / Staf" }} )", margin + 20f, nameY, boldPaint)
            canvas.drawText("( ${recipientName.ifBlank { "........................" }} )", w - margin - 160f, nameY, boldPaint)

            pdf.finishPage(page)
        }
    }

    fun printPurchaseOrderPdf(
        context: Context,
        po: PurchaseOrder,
        showPrice: Boolean
    ) {
        val items = po.parsedItems()
        launchPdfPrintJob(
            context = context,
            jobName = "Purchase_Order_${po.poNumber}",
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        ) { pdf ->
            val page = pdf.startPage(0)
            val canvas = page.canvas
            val w = page.info.pageWidth.toFloat()
            val margin = 32f
            var y = 40f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 0.8f
            }

            canvas.drawText("PURCHASE ORDER (PO) - TINTASTOK LIXIL", margin, y, titlePaint)
            y += 18f
            canvas.drawText("Nomor PO     : ${po.poNumber}", margin, y, boldPaint)
            y += 14f
            canvas.drawText("Tanggal      : ${dateTimeFormat.format(po.createdAt?.toDate() ?: Date())}", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Kepada Yth   : ${po.supplierName} ${if (po.supplierPhone.isNotBlank()) "(${po.supplierPhone})" else ""}", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Status PO    : ${po.resolvedStatus.label} • Dibuat oleh: ${po.createdByName.ifBlank { "Petugas" }}", margin, y, bodyPaint)
            y += 18f
            canvas.drawLine(margin, y, w - margin, y, linePaint)
            y += 15f

            canvas.drawText("No", margin, y, boldPaint)
            canvas.drawText("Item Tinta Printer", margin + 28f, y, boldPaint)
            canvas.drawText("Lokasi Rak", margin + 295f, y, boldPaint)
            canvas.drawText("Qty", margin + 390f, y, boldPaint)
            if (showPrice) {
                canvas.drawText("Subtotal", margin + 445f, y, boldPaint)
            }
            y += 8f
            canvas.drawLine(margin, y, w - margin, y, linePaint)
            y += 15f

            items.forEachIndexed { idx, item ->
                canvas.drawText("${idx + 1}.", margin, y, bodyPaint)
                canvas.drawText(item.inkLabel.take(40), margin + 28f, y, bodyPaint)
                canvas.drawText(item.rackLocation.ifBlank { "-" }.take(16), margin + 295f, y, bodyPaint)
                canvas.drawText("${item.qtyBottles} btl", margin + 390f, y, bodyPaint)
                if (showPrice) {
                    val sub = item.qtyBottles * item.unitPriceIdr
                    canvas.drawText(if (sub > 0L) formatRupiah(sub) else "-", margin + 445f, y, bodyPaint)
                }
                y += 18f
                canvas.drawLine(margin, y - 5f, w - margin, y - 5f, linePaint)
            }

            y += 10f
            canvas.drawText("Total Pesanan: ${po.totalBottles} botol", margin, y, boldPaint)
            if (showPrice && po.totalEstimatedCostIdr > 0L) {
                canvas.drawText("Estimasi Biaya: ${formatRupiah(po.totalEstimatedCostIdr)}", margin + 240f, y, boldPaint)
            }
            if (po.notes.isNotBlank()) {
                y += 16f
                canvas.drawText("Catatan: ${po.notes}", margin, y, bodyPaint)
            }

            pdf.finishPage(page)
        }
    }

    fun printDeliveryOrderPdf(
        context: Context,
        doNumber: String,
        recipientName: String,
        destinationAddress: String,
        items: List<PurchaseOrderItem>,
        vehicleNumber: String,
        driverName: String
    ) {
        val jobName = "Surat_Jalan_$doNumber"
        launchPdfPrintJob(
            context = context,
            jobName = jobName,
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        ) { pdf ->
            val page = pdf.startPage(0)
            val canvas = page.canvas
            val w = page.info.pageWidth.toFloat()
            val margin = 32f
            var y = 40f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 0.8f
            }

            canvas.drawText("SURAT JALAN / DELIVERY ORDER - LIXIL", margin, y, titlePaint)
            y += 18f
            canvas.drawText("No. Surat Jalan : $doNumber", margin, y, boldPaint)
            y += 14f
            canvas.drawText("Tanggal Kirim  : ${dateTimeFormat.format(Date())}", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Penerima       : $recipientName", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Alamat Tujuan  : $destinationAddress", margin, y, bodyPaint)
            y += 14f
            canvas.drawText("Kendaraan / Supir: $vehicleNumber / $driverName", margin, y, bodyPaint)
            y += 18f
            canvas.drawLine(margin, y, w - margin, y, linePaint)
            y += 15f

            canvas.drawText("No", margin, y, boldPaint)
            canvas.drawText("Nama Barang / Item Tinta", margin + 28f, y, boldPaint)
            canvas.drawText("Lokasi Rak", margin + 300f, y, boldPaint)
            canvas.drawText("Jumlah (Qty)", margin + 410f, y, boldPaint)
            y += 8f
            canvas.drawLine(margin, y, w - margin, y, linePaint)
            y += 15f

            items.forEachIndexed { idx, item ->
                canvas.drawText("${idx + 1}.", margin, y, bodyPaint)
                canvas.drawText(item.inkLabel.take(45), margin + 28f, y, bodyPaint)
                canvas.drawText(item.rackLocation.ifBlank { "-" }.take(18), margin + 300f, y, bodyPaint)
                canvas.drawText("${item.qtyBottles} botol", margin + 410f, y, bodyPaint)
                y += 18f
                canvas.drawLine(margin, y - 5f, w - margin, y - 5f, linePaint)
            }

            val sigTop = 620f
            canvas.drawText("Hormat Kami,", margin + 30f, sigTop, bodyPaint)
            canvas.drawText("Penerima / Kurir,", w - margin - 150f, sigTop, bodyPaint)
            canvas.drawText("( _________________ )", margin + 20f, sigTop + 65f, boldPaint)
            canvas.drawText("( _________________ )", w - margin - 165f, sigTop + 65f, boldPaint)

            pdf.finishPage(page)
        }
    }

    fun printMonthlyValuationReport(
        context: Context,
        inks: List<InkCartridge>,
        logs: List<PrintJobLog>,
        actorName: String
    ) {
        val jobName = "Laporan_Valuasi_Bulanan_TintaStok_LIXIL"
        launchPdfPrintJob(
            context = context,
            jobName = jobName,
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        ) { pdf ->
            val page = pdf.startPage(0)
            val canvas = page.canvas
            val w = page.info.pageWidth.toFloat()
            val margin = 32f
            var y = 40f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 9.5f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9f
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 0.8f
            }

            canvas.drawText("LAPORAN VALUASI & REKAP BULANAN - LIXIL", margin, y, titlePaint)
            y += 18f
            canvas.drawText("Periode Cetak: ${dateTimeFormat.format(Date())} • Dibuat oleh: ${actorName.ifBlank { "Admin" }}", margin, y, subPaint)
            y += 18f
            canvas.drawLine(margin, y, w - margin, y, linePaint)
            y += 16f

            val totalItems = inks.size
            val totalBottles = inks.sumOf { it.stockBottles.coerceAtLeast(0L) }
            val totalAssetValue = inks.sumOf { it.stockBottles.coerceAtLeast(0L) * it.unitPriceIdr.coerceAtLeast(0L) }
            val lowStockCount = inks.count { InkCalculator.stockStatus(it) == com.example.data.model.StockStatus.MENIPIS || InkCalculator.stockStatus(it) == com.example.data.model.StockStatus.HABIS }

            canvas.drawText("RINGKASAN ASET INVENTARIS", margin, y, boldPaint)
            y += 16f
            canvas.drawText("• Total Jenis Item Tinta : $totalItems item", margin + 10f, y, bodyPaint)
            y += 14f
            canvas.drawText("• Total Stok Fisik Botol : $totalBottles botol", margin + 10f, y, bodyPaint)
            y += 14f
            canvas.drawText("• Total Estimasi Nilai Aset : ${formatRupiah(totalAssetValue)}", margin + 10f, y, bodyPaint)
            y += 14f
            canvas.drawText("• Item Stok Menipis/Habis : $lowStockCount item perlu perhatian", margin + 10f, y, bodyPaint)
            y += 22f

            canvas.drawText("REKAP MUTASI & AKTIVITAS TERBARU (${logs.size} log)", margin, y, boldPaint)
            y += 16f

            logs.take(15).forEachIndexed { idx, log ->
                val timeStr = log.createdAt?.toDate()?.let { shortDateFormat.format(it) } ?: "-"
                val line = "${idx + 1}. [$timeStr] ${log.resolvedAction.label}: ${log.inkLabel} (${if (log.deltaBottles != 0L) "${log.deltaBottles} btl" else "${log.pagesCount} hal"}) - Oleh: ${log.actorName.ifBlank { "Staf" }}"
                canvas.drawText(line.take(85), margin + 10f, y, bodyPaint)
                y += 15f
            }

            pdf.finishPage(page)
        }
    }

    private fun launchPdfPrintJob(
        context: Context,
        jobName: String,
        mediaSize: PrintAttributes.MediaSize,
        renderPages: (PrintedPdfDocument) -> Unit
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            private var pdfDocument: PrintedPdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                pdfDocument?.close()
                pdfDocument = null

                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val activeAttributes = newAttributes.takeIf { it.mediaSize != null }
                    ?: PrintAttributes.Builder().setMediaSize(mediaSize).build()
                val createdDoc = PrintedPdfDocument(context, activeAttributes)
                pdfDocument = createdDoc
                renderPages(createdDoc)
                val pageCount = createdDoc.pages.size.coerceAtLeast(1)
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pageCount)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val doc = pdfDocument
                if (doc == null) {
                    callback.onWriteFailed("Dokumen PDF gagal disiapkan.")
                    return
                }
                try {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message ?: "Gagal menulis file PDF.")
                } finally {
                    doc.close()
                    pdfDocument = null
                }
            }

            override fun onFinish() {
                pdfDocument?.close()
                pdfDocument = null
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
