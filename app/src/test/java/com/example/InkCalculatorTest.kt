package com.example

import com.example.data.model.EpsonCatalog
import com.example.data.model.EpsonCategory
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.StockStatus
import com.example.data.remote.SpreadsheetSyncService
import com.example.ui.components.InventoryReportFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkCalculatorTest {

    private fun sampleInk(
        stockBottles: Long = 2L,
        currentLevelPercent: Long = 50L,
        yieldPagesPerUnit: Long = 4000L,
        lowStockThreshold: Long = 1L
    ) = InkCartridge(
        id = "ink_1",
        userId = "uid_1",
        brand = "Epson",
        printerModel = "Epson L3210",
        inkCode = "003",
        colorType = InkColorType.BLACK.name,
        inkType = InkFormulaType.DYE.name,
        division = "Office LIXIL",
        stockBottles = stockBottles,
        currentLevelPercent = currentLevelPercent,
        capacityMl = 65L,
        yieldPagesPerUnit = yieldPagesPerUnit,
        lowStockThreshold = lowStockThreshold
    )

    @Test
    fun `page estimation scales inversely with coverage percent`() {
        val ink = sampleInk(stockBottles = 1L, currentLevelPercent = 50L, yieldPagesPerUnit = 4000L)
        assertEquals(2000L, InkCalculator.activeTankPages(ink, 5))
        assertEquals(6000L, InkCalculator.totalEstimatedPages(ink, 5))
        assertEquals(2000L, InkCalculator.totalEstimatedPages(ink, 15))
    }

    @Test
    fun `simulatePrintDeduction rolls over spare bottle when active tank runs out`() {
        val ink = sampleInk(stockBottles = 2L, currentLevelPercent = 20L, yieldPagesPerUnit = 1000L)
        val sim = InkCalculator.simulatePrintDeduction(ink, pagesToPrint = 500, coveragePercent = 5)
        assertTrue(sim.isSufficient)
        assertEquals(50, sim.totalPercentRequired)
        assertEquals(1, sim.bottlesOpenedCount)
        assertEquals(1L, sim.resultingStockBottles)
        assertEquals(70L, sim.resultingLevelPercent)
    }

    @Test
    fun `simulatePrintDeduction reports shortfall when total ink is insufficient`() {
        val ink = sampleInk(stockBottles = 0L, currentLevelPercent = 25L, yieldPagesPerUnit = 1000L)
        val sim = InkCalculator.simulatePrintDeduction(ink, pagesToPrint = 400, coveragePercent = 5)
        assertFalse(sim.isSufficient)
        assertEquals(150L, sim.shortfallPages)
    }

    @Test
    fun `stockStatus detects tersedia, menipis, and habis accurately`() {
        assertEquals(StockStatus.HABIS, InkCalculator.stockStatus(sampleInk(0L, 0L)))
        assertEquals(StockStatus.MENIPIS, InkCalculator.stockStatus(sampleInk(1L, 20L, lowStockThreshold = 1L)))
        assertEquals(StockStatus.MENIPIS, InkCalculator.stockStatus(sampleInk(0L, 40L, lowStockThreshold = 1L)))
        assertEquals(StockStatus.TERSEDIA, InkCalculator.stockStatus(sampleInk(2L, 80L, lowStockThreshold = 1L)))
    }

    @Test
    fun `excluded sheet header matches Code gs rules`() {
        assertTrue(SpreadsheetSyncService.isExcludedSheetHeader(""))
        assertTrue(SpreadsheetSyncService.isExcludedSheetHeader("No"))
        assertTrue(SpreadsheetSyncService.isExcludedSheetHeader("Nomor"))
        assertTrue(SpreadsheetSyncService.isExcludedSheetHeader("Daftar Tinta Printer Epson"))
        assertTrue(SpreadsheetSyncService.isExcludedSheetHeader("Data Inventaris Office"))
        assertTrue(SpreadsheetSyncService.isExcludedSheetHeader("Inventaris Kode Tinta LIXIL"))
        assertFalse(SpreadsheetSyncService.isExcludedSheetHeader("Merek"))
        assertFalse(SpreadsheetSyncService.isExcludedSheetHeader("Divisi"))
    }

    @Test
    fun `parseDelimitedTableText parses LIXIL sheet columns accurately`() {
        val tsv = """
            No	Merek	Seri	Kode	Warna	Jenis	Divisi	Stok
            1	Epson	L6270	001	Black	Pigment	Finance	4
            2	Epson	L3210	003	Cyan	Dye	HR	2
        """.trimIndent()
        val rows = SpreadsheetSyncService.parseDelimitedTableText(tsv)
        assertEquals(2, rows.size)
        assertEquals("Epson", rows[0].brand)
        assertEquals("L6270", rows[0].printerModel)
        assertEquals("001", rows[0].inkCode)
        assertEquals(InkColorType.BLACK, rows[0].colorType)
        assertEquals(InkFormulaType.PIGMENT, rows[0].inkType)
        assertEquals("Finance", rows[0].division)
        assertEquals(4L, rows[0].parsedStockBottles)

        assertEquals(InkColorType.CYAN, rows[1].colorType)
        assertEquals(InkFormulaType.DYE, rows[1].inkType)
        assertEquals("HR", rows[1].division)
        assertEquals(2L, rows[1].parsedStockBottles)
    }

    @Test
    fun `parseGvizResponse parses Google Visualization wrapper accurately`() {
        val gviz = """
            /*O_o*/
            google.visualization.Query.setResponse({
              "status": "ok",
              "table": {
                "cols": [
                  {"label": "No"},
                  {"label": "Merek"},
                  {"label": "Seri"},
                  {"label": "Kode"},
                  {"label": "Warna"},
                  {"label": "Jenis"},
                  {"label": "Divisi"}
                ],
                "rows": [
                  {"c": [{"v": 1}, {"v": "Epson"}, {"v": "L3250"}, {"v": "003"}, {"v": "Magenta"}, {"v": "Dye"}, {"v": "Engineering"}]}
                ]
              }
            });
        """.trimIndent()
        val rows = SpreadsheetSyncService.parseGvizResponse(gviz, dataStartRow = 4)
        assertEquals(1, rows.size)
        assertEquals(4L, rows[0].rowId)
        assertEquals("Epson", rows[0].brand)
        assertEquals("L3250", rows[0].printerModel)
        assertEquals("003", rows[0].inkCode)
        assertEquals(InkColorType.MAGENTA, rows[0].colorType)
        assertEquals(InkFormulaType.DYE, rows[0].inkType)
        assertEquals("Engineering", rows[0].division)
    }

    @Test
    fun `parseAppsScriptJson parses getPrinterData rows payload accurately`() {
        val payload = """
            {
              "rows": [
                {
                  "id": 4,
                  "merek": "Epson",
                  "seri": "L15160",
                  "kode": "008",
                  "warna": "Yellow",
                  "jenis": "Pigment",
                  "divisi": "Logistics",
                  "extra": {
                    "No": "1",
                    "Stok Botol": "5",
                    "Catatan": "Lantai 2"
                  }
                }
              ]
            }
        """.trimIndent()
        val rows = SpreadsheetSyncService.parseAppsScriptJson(payload)
        assertEquals(1, rows.size)
        assertEquals(4L, rows[0].rowId)
        assertEquals("Epson", rows[0].brand)
        assertEquals("L15160", rows[0].printerModel)
        assertEquals("008", rows[0].inkCode)
        assertEquals(InkColorType.YELLOW, rows[0].colorType)
        assertEquals(InkFormulaType.PIGMENT, rows[0].inkType)
        assertEquals("Logistics", rows[0].division)
        assertEquals(5L, rows[0].parsedStockBottles)
        assertEquals("Catatan: Lantai 2", rows[0].extraSummary)
    }

    @Test
    fun `epsonCatalog covers all categories and matches printer models and ink codes`() {
        assertTrue(EpsonCatalog.totalPrinterModelCount() >= 150)
        assertTrue(EpsonCatalog.totalInkCodeCount() >= 80)
        EpsonCategory.entries.forEach { category ->
            assertTrue(
                "Category ${category.name} should have at least one family",
                EpsonCatalog.families.any { it.category == category }
            )
        }

        assertEquals(1, EpsonCatalog.search("L3210").size)
        assertTrue(EpsonCatalog.search("L15160").any { it.primaryInkCode.contains("008") })
        assertTrue(EpsonCatalog.search("WF-C5790").any { it.primaryInkCode.contains("T948") })
        assertTrue(EpsonCatalog.search("T60").any { it.primaryInkCode.contains("82N") })
        assertTrue(EpsonCatalog.search("SC-F130").any { it.primaryInkCode.contains("004") })
        assertTrue(EpsonCatalog.search("005").any { it.printerModels.contains("Epson M2140") })
    }

    @Test
    fun `epsonCatalog entries stay within Firestore rule field limits`() {
        EpsonCatalog.families.forEach { family ->
            assertTrue(family.printerModels.isNotEmpty())
            assertTrue(family.inks.isNotEmpty())
            family.printerModels.forEach { model ->
                assertTrue("Model $model length out of bounds", model.length in 1..80)
            }
            family.inks.forEach { spec ->
                assertTrue("InkCode ${spec.inkCode} length out of bounds", spec.inkCode.length in 1..50)
                assertTrue(spec.capacityMl in 1..5000)
                assertTrue(spec.yieldPagesPerUnit in 1..500000)
            }
        }
    }

    @Test
    fun `suggestedOrderQty calculates order bottles for habis and menipis only`() {
        val healthy = sampleInk(stockBottles = 3L, currentLevelPercent = 80L, lowStockThreshold = 1L)
        val low = sampleInk(stockBottles = 1L, currentLevelPercent = 20L, lowStockThreshold = 2L)
        val empty = sampleInk(stockBottles = 0L, currentLevelPercent = 0L, lowStockThreshold = 1L)

        assertEquals(0, InventoryReportFormatter.suggestedOrderQty(healthy))
        assertEquals(3, InventoryReportFormatter.suggestedOrderQty(low))
        assertEquals(2, InventoryReportFormatter.suggestedOrderQty(empty))
    }

    @Test
    fun `buildProcurementText and buildInventoryCsv format and escape fields accurately`() {
        val emptyInk = sampleInk(stockBottles = 0L, currentLevelPercent = 0L)
        val report = InventoryReportFormatter.buildProcurementText(listOf(emptyInk to 2))
        assertTrue(report.contains("Daftar Pengadaan Tinta Printer - LIXIL Office"))
        assertTrue(report.contains("1 item (2 botol)"))
        assertTrue(report.contains("Epson 003"))
        assertTrue(report.contains("Divisi: Office LIXIL"))

        val commaInk = sampleInk(stockBottles = 2L, currentLevelPercent = 50L).copy(
            printerModel = "Epson L3210, L3250",
            division = "IT & \"Admin\""
        )
        val csv = InventoryReportFormatter.buildInventoryCsv(listOf(commaInk), coveragePercent = 5)
        val lines = csv.lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("SKU,"))
        assertTrue(lines[0].contains("Estimasi Halaman (5%)"))
        assertTrue(lines[1].contains("\"Epson L3210, L3250\""))
        assertTrue(lines[1].contains("\"IT & \"\"Admin\"\"\""))

        val excelCsv = InventoryReportFormatter.buildExcelFriendlyCsv(
            listOf(commaInk.copy(unitPriceIdr = 95000L, rackLocation = "Gudang Utama - Rak B2")),
            coveragePercent = 5,
            includeCostPrice = true
        )
        assertTrue(excelCsv.startsWith("\uFEFF"))
        assertTrue(excelCsv.contains("Harga Modal (Rp)"))
        assertTrue(excelCsv.contains("95000"))
        assertTrue(excelCsv.contains("Gudang Utama - Rak B2"))
    }

    @Test
    fun `effectiveSku, CSV BOM import with rack and price, and StockOpnameAdjustment delta work`() {
        val autoSkuInk = sampleInk().copy(barcodeSku = "")
        assertEquals("EPS-003-K", autoSkuInk.effectiveSku())

        val csvWithBom = "\uFEFF" + """
            SKU,Merek,Seri,Kode,Warna,Jenis,Lokasi Rak,Divisi,Stok Botol,Harga Modal
            "SKU-L3210-K",Epson,"L3210, L3250",003,Black,Dye,"Gudang Utama - Rak B2",Finance,6,95000
        """.trimIndent()
        val parsed = SpreadsheetSyncService.parseDelimitedTableText(csvWithBom)
        assertEquals(1, parsed.size)
        assertEquals("SKU-L3210-K", parsed[0].barcodeSku)
        assertEquals("L3210, L3250", parsed[0].printerModel)
        assertEquals("Gudang Utama - Rak B2", parsed[0].rackLocation)
        assertEquals(6L, parsed[0].parsedStockBottles)
        assertEquals(95000L, parsed[0].unitPriceIdr)

        val opname = com.example.data.model.StockOpnameAdjustment(
            ink = sampleInk(stockBottles = 5L),
            physicalBottles = 3L,
            reason = "Selisih opname bulanan"
        )
        assertEquals(-2L, opname.deltaBottles)

        val matched = com.example.ui.components.findInkByBarcodeOrQuery(listOf(autoSkuInk), "EPS-003-K")
        assertEquals("ink_1", matched?.id)
    }

    @Test
    fun `voice command parser extracts add, remove, search, and avoids mistaking ink codes as qty`() {
        val addCmd = com.example.util.VoiceCommandParser.parse("tambah 5 botol epson 003 hitam")
        assertEquals(com.example.util.VoiceCommandAction.ADD_STOCK, addCmd.action)
        assertEquals(5, addCmd.quantity)
        assertTrue(addCmd.query.contains("003"))

        val removeCmd = com.example.util.VoiceCommandParser.parse("keluar dua cyan 003")
        assertEquals(com.example.util.VoiceCommandAction.REMOVE_STOCK, removeCmd.action)
        assertEquals(2, removeCmd.quantity)

        val searchCmd = com.example.util.VoiceCommandParser.parse("epson L3210 cyan")
        assertEquals(com.example.util.VoiceCommandAction.SEARCH, searchCmd.action)
        assertEquals("epson L3210 cyan", searchCmd.query)
    }

    @Test
    fun `serial input parsing and shift pin hashing work accurately`() {
        val raw = "SN-101, SN-102\nSN-101 ; SN-103"
        val parsed = InkCartridge.parseSerialInputText(raw)
        assertEquals(listOf("SN-101", "SN-102", "SN-103"), parsed)

        val pinHash1 = com.example.data.model.ShiftProfile.hashPin("1234")
        val pinHash2 = com.example.data.model.ShiftProfile.hashPin("1234")
        val pinHash3 = com.example.data.model.ShiftProfile.hashPin("4321")
        assertEquals(64, pinHash1.length)
        assertEquals(pinHash1, pinHash2)
        assertFalse(pinHash1 == pinHash3)
    }
}
