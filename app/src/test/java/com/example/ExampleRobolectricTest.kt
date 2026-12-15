package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AnalyticsCalculator
import com.example.data.model.ExpiryStatus
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.PrintActionType
import com.example.data.model.PrintJobLog
import com.example.data.model.StockStatus
import com.example.data.model.Supplier
import com.example.data.remote.SpreadsheetSyncService
import com.example.ui.components.InventoryReportFormatter
import com.example.ui.components.findInkByBarcodeOrQuery
import com.example.util.BackupRestoreManager
import com.example.util.MediaAndBarcodeUtils
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("TintaStok", appName)
    }

    @Test
    fun `ink calculator simulates multi bottle rollover and shortfalls accurately`() {
        val ink = InkCartridge(
            id = "ink1",
            brand = "Epson",
            printerModel = "Epson L3210",
            inkCode = "003",
            colorType = InkColorType.BLACK.name,
            stockBottles = 2L,
            currentLevelPercent = 40L,
            yieldPagesPerUnit = 4500L,
            lowStockThreshold = 1L
        )

        // At 5% coverage, 100% = 4500 pages -> printing 2700 pages requires 60%
        val sim = InkCalculator.simulatePrintDeduction(ink, pagesToPrint = 2700, coveragePercent = 5)
        assertTrue(sim.isSufficient)
        assertEquals(60, sim.totalPercentRequired)
        assertEquals(1, sim.bottlesOpenedCount)
        assertEquals(1L, sim.resultingStockBottles)
        assertEquals(80L, sim.resultingLevelPercent)

        // Printing beyond total 240% capacity (10,800 pages) should report shortfall
        val tooMany = InkCalculator.simulatePrintDeduction(ink, pagesToPrint = 12000, coveragePercent = 5)
        assertFalse(tooMany.isSufficient)
        assertEquals(1200L, tooMany.shortfallPages)
    }

    @Test
    fun `stock status reflects habis, menipis, and tersedia thresholds`() {
        val empty = InkCartridge(stockBottles = 0L, currentLevelPercent = 0L, lowStockThreshold = 1L)
        assertEquals(StockStatus.HABIS, InkCalculator.stockStatus(empty))

        val low = InkCartridge(stockBottles = 1L, currentLevelPercent = 20L, lowStockThreshold = 1L)
        assertEquals(StockStatus.MENIPIS, InkCalculator.stockStatus(low))

        val healthy = InkCartridge(stockBottles = 3L, currentLevelPercent = 80L, lowStockThreshold = 1L)
        assertEquals(StockStatus.TERSEDIA, InkCalculator.stockStatus(healthy))
    }

    @Test
    fun `spreadsheet parser maps sku rack stock and unit price columns`() {
        val csv = """
            Merek,Seri,Kode,Warna,Jenis,Divisi,SKU,Lokasi Rak,Stok,Harga Modal
            Epson,L3210,003,Black,Dye,Office,EPS-003-K,Gudang Utama - Rak B2,5,95000
            Epson,L6270,001,Cyan,Dye,Finance,EPS-001-C,Lemari IT Lt.1,2,110000
        """.trimIndent()

        val rows = SpreadsheetSyncService.parseDelimitedTableText(csv)
        assertEquals(2, rows.size)
        assertEquals("EPS-003-K", rows[0].barcodeSku)
        assertEquals("Gudang Utama - Rak B2", rows[0].rackLocation)
        assertEquals(5L, rows[0].parsedStockBottles)
        assertEquals(95000L, rows[0].unitPriceIdr)
        assertEquals(InkColorType.CYAN, rows[1].colorType)
        assertEquals(InkFormulaType.DYE, rows[1].inkType)
    }

    @Test
    fun `rbac csv export hides or includes cost price and scanner lookup prioritizes sku`() {
        val inks = listOf(
            InkCartridge(
                id = "a",
                brand = "Epson",
                printerModel = "L3210",
                inkCode = "003",
                colorType = InkColorType.BLACK.name,
                barcodeSku = "EPS-003-K",
                rackLocation = "Rak A1",
                unitPriceIdr = 95000L,
                stockBottles = 0L,
                currentLevelPercent = 0L,
                lowStockThreshold = 1L
            ),
            InkCartridge(
                id = "b",
                brand = "Epson",
                printerModel = "L3250",
                inkCode = "003",
                colorType = InkColorType.CYAN.name,
                barcodeSku = "EPS-003-C",
                rackLocation = "Rak A2",
                unitPriceIdr = 95000L,
                stockBottles = 4L,
                currentLevelPercent = 90L,
                lowStockThreshold = 1L
            )
        )

        val staffCsv = InventoryReportFormatter.buildInventoryCsv(inks, coveragePercent = 5, includeCostPrice = false)
        assertFalse(staffCsv.contains("Harga Modal"))
        assertFalse(staffCsv.contains("95000"))

        val adminCsv = InventoryReportFormatter.buildInventoryCsv(inks, coveragePercent = 5, includeCostPrice = true)
        assertTrue(adminCsv.contains("Harga Modal"))
        assertTrue(adminCsv.contains("95000"))

        assertEquals(2, InventoryReportFormatter.suggestedOrderQty(inks[0]))
        assertEquals(0, InventoryReportFormatter.suggestedOrderQty(inks[1]))

        val foundBySku = findInkByBarcodeOrQuery(inks, "EPS-003-C")
        assertEquals("b", foundBySku?.id)
    }

    @Test
    fun `barcode qr generation and compressed base64 encoding stay within firestore limits`() {
        val qr = MediaAndBarcodeUtils.generateQrBitmap("EPS-003-K", 128)
        val bar = MediaAndBarcodeUtils.generateBarcodeBitmap("EPS-003-K", 220, 60)
        assertNotNull(qr)
        assertNotNull(bar)
        qr?.recycle()
        bar?.recycle()

        val largeBmp = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        largeBmp.eraseColor(Color.rgb(234, 88, 12))
        val encoded = MediaAndBarcodeUtils.encodeBitmapToCompressedBase64(largeBmp)
        largeBmp.recycle()
        assertNotNull(encoded)
        assertTrue(encoded!!.length <= 110_000)
    }

    @Test
    fun `multi unit conversion and expiry FEFO status compute accurately`() {
        val multiInk = InkCartridge(
            id = "m1",
            stockBottles = 13L,
            baseUnitName = "Botol",
            packUnitName = "Dus",
            unitsPerPack = 10L
        )
        assertEquals("13 Botol (1 Dus + 3 Botol)", InkCalculator.formatMultiUnitStock(multiInk))
        assertEquals("1 Dus + 3 Botol", InkCalculator.formatMultiUnitStock(multiInk, compact = true))

        val now = 1_750_000_000_000L
        val expired = multiInk.copy(expiryDateMillis = now - 2L * 86_400_000L)
        val near = multiInk.copy(expiryDateMillis = now + 15L * 86_400_000L)
        val safe = multiInk.copy(expiryDateMillis = now + 180L * 86_400_000L)
        val none = multiInk.copy(expiryDateMillis = 0L)

        assertEquals(ExpiryStatus.EXPIRED, InkCalculator.expiryStatus(expired, now))
        assertEquals(ExpiryStatus.NEAR_EXPIRY, InkCalculator.expiryStatus(near, now))
        assertEquals(ExpiryStatus.SAFE, InkCalculator.expiryStatus(safe, now))
        assertEquals(ExpiryStatus.NONE, InkCalculator.expiryStatus(none, now))
    }

    @Test
    fun `analytics calculator computes asset value fast moving dead stock and restock predictions`() {
        val now = System.currentTimeMillis()
        val fastInk = InkCartridge(
            id = "fast1",
            brand = "Epson",
            printerModel = "L3210",
            inkCode = "003",
            stockBottles = 1L,
            unitPriceIdr = 100_000L,
            lowStockThreshold = 2L
        )
        val deadInk = InkCartridge(
            id = "dead1",
            brand = "Epson",
            printerModel = "L805",
            inkCode = "673",
            stockBottles = 5L,
            unitPriceIdr = 150_000L,
            lowStockThreshold = 1L
        )
        val logs = listOf(
            PrintJobLog(
                id = "l1",
                inkId = "fast1",
                inkLabel = "Epson 003 (K)",
                actionType = PrintActionType.ADJUST.name,
                deltaBottles = -6L,
                createdAt = Timestamp(Date(now - 7L * 86_400_000L))
            ),
            PrintJobLog(
                id = "l2",
                inkId = "fast1",
                inkLabel = "Epson 003 (K)",
                actionType = PrintActionType.PRINT.name,
                pagesCount = 2000L,
                deltaBottles = -1L,
                createdAt = Timestamp(Date(now - 2L * 86_400_000L))
            )
        )

        val summary = AnalyticsCalculator.compute(
            inks = listOf(fastInk, deadInk),
            logs = logs,
            coveragePercent = 5,
            nowMillis = now
        )

        assertEquals(2, summary.totalItemTypes)
        assertEquals(6L, summary.totalBottles)
        assertEquals(850_000L, summary.totalAssetValueIdr)
        assertEquals(1, summary.fastMovingItems.size)
        assertEquals("fast1", summary.fastMovingItems.first().ink.id)
        assertEquals(1, summary.deadStockItems.size)
        assertEquals("dead1", summary.deadStockItems.first().ink.id)
        assertTrue(summary.restockPredictions.any { it.ink.id == "fast1" && it.suggestedReorderBottles >= 2 })
    }

    @Test
    fun `backup json roundtrip preserves inks and suppliers`() {
        val ink = InkCartridge(
            id = "i1",
            brand = "Epson",
            printerModel = "L3210",
            inkCode = "003",
            colorType = InkColorType.BLACK.name,
            inkType = InkFormulaType.DYE.name,
            barcodeSku = "EPS-003-K",
            rackLocation = "Rak A1",
            unitPriceIdr = 95000L,
            stockBottles = 12L,
            baseUnitName = "Botol",
            packUnitName = "Dus",
            unitsPerPack = 6L,
            batchCode = "LOT-99",
            expiryDateMillis = 1_800_000_000_000L
        )
        val supplier = Supplier(
            id = "s1",
            name = "PT Mitra Tinta",
            contactPerson = "Budi",
            phone = "0812345678",
            leadTimeDays = 2L
        )

        val json = BackupRestoreManager.serializeWorkspaceToJson(
            userEmail = "azrielfahrezhy965@gmail.com",
            inks = listOf(ink),
            logs = emptyList(),
            suppliers = listOf(supplier)
        )
        val parsed = BackupRestoreManager.parseBackupJson(json)
        assertEquals(1, parsed.inks.size)
        assertEquals(1, parsed.suppliers.size)
        assertEquals("Dus", parsed.inks.first().packUnitName)
        assertEquals(6L, parsed.inks.first().unitsPerPack)
        assertEquals("LOT-99", parsed.inks.first().batchCode)
        assertEquals("PT Mitra Tinta", parsed.suppliers.first().name)
    }

    @Test
    fun `csv parser handles multi unit batch and expiry columns`() {
        val csv = """
            Merek,Seri,Kode,Warna,Jenis,Stok,Satuan,Satuan Kemasan,Isi Per Kemasan,Batch,Kedaluwarsa
            Epson,L6270,001,Black,Pigment,12,Botol,Dus,10,LOT-2026B,31-12-2026
        """.trimIndent()
        val rows = SpreadsheetSyncService.parseDelimitedTableText(csv)
        assertEquals(1, rows.size)
        assertEquals("Botol", rows.first().baseUnitName)
        assertEquals("Dus", rows.first().packUnitName)
        assertEquals(10L, rows.first().unitsPerPack)
        assertEquals("LOT-2026B", rows.first().batchCode)
        assertTrue(rows.first().expiryDateMillis > 0L)
    }

    @Test
    fun `invoice OCR parser matches ink code color and quantities`() {
        val black003 = InkCartridge(
            id = "k003",
            brand = "Epson",
            printerModel = "L3210",
            inkCode = "003",
            colorType = InkColorType.BLACK.name,
            barcodeSku = "EPS-003-K"
        )
        val cyan003 = InkCartridge(
            id = "c003",
            brand = "Epson",
            printerModel = "L3210",
            inkCode = "003",
            colorType = InkColorType.CYAN.name,
            barcodeSku = "EPS-003-C"
        )
        val ocrText = """
            SURAT JALAN LIXIL
            Epson 003 Black x4
            EPS-003-C qty 2
        """.trimIndent()
        val matched = com.example.util.InvoiceOcrParser.parseInvoiceLines(ocrText, listOf(black003, cyan003))
        assertEquals(2, matched.size)
        assertEquals(4, matched.first { it.ink.id == "k003" }.detectedQty)
        assertEquals(2, matched.first { it.ink.id == "c003" }.detectedQty)
    }

    @Test
    fun `recycle bin snapshot roundtrip preserves warehouse and serial numbers`() {
        val original = InkCartridge(
            id = "ink_x",
            userId = "uid_x",
            brand = "Epson",
            printerModel = "L6270",
            inkCode = "001",
            colorType = InkColorType.BLACK.name,
            warehouseName = "Gudang Cabang",
            serialNumbersJson = InkCartridge.encodeSerialNumbers(listOf("SN-A1", "SN-A2")),
            stockBottles = 5L
        )
        val trash = com.example.data.model.DeletedInventoryItem(
            id = "trash_1",
            userId = "uid_x",
            originalInkId = original.id,
            inkLabel = "Epson 001",
            inkSnapshotJson = com.example.data.model.DeletedInventoryItem.encodeInkSnapshot(original)
        )
        val restored = trash.decodeInkSnapshot()
        assertNotNull(restored)
        assertEquals("Gudang Cabang", restored!!.warehouseName)
        assertEquals(listOf("SN-A1", "SN-A2"), restored.parsedSerialNumbers())

        val backupJson = BackupRestoreManager.serializeWorkspaceToJson(
            userEmail = "azrielfahrezhy965@gmail.com",
            inks = listOf(original),
            logs = emptyList(),
            suppliers = emptyList()
        )
        val parsedBackup = BackupRestoreManager.parseBackupJson(backupJson)
        assertEquals("Gudang Cabang", parsedBackup.inks.first().warehouseName)
        assertEquals(listOf("SN-A1", "SN-A2"), parsedBackup.inks.first().parsedSerialNumbers())
    }

    @Test
    fun `serial number json and bundle components roundtrip cleanly`() {
        val encoded = InkCartridge.encodeSerialNumbers(listOf("SN-101", "SN-102", "SN-103"))
        assertEquals(listOf("SN-101", "SN-102", "SN-103"), InkCartridge.decodeSerialNumbers(encoded))

        val components = listOf(
            com.example.data.model.BundleComponentItem("ink_1", "Epson 003 K", 2L),
            com.example.data.model.BundleComponentItem("ink_2", "Epson 003 C", 1L)
        )
        val bundleJson = com.example.data.model.ProductBundle.encodeComponents(components)
        val decoded = com.example.data.model.ProductBundle.decodeComponents(bundleJson)
        assertEquals(2, decoded.size)
        assertEquals(2L, decoded[0].qtyBottles)
    }
}
