package com.example.data.model

enum class EpsonCategory(val label: String) {
    ECOTANK_HOME("EcoTank Harian"),
    ECOTANK_OFFICE("EcoTank Kantor"),
    ECOTANK_MONO("EcoTank Monokrom"),
    ECOTANK_PHOTO("EcoTank Foto"),
    WORKFORCE_RIPS("WorkForce Pro & Enterprise"),
    CARTRIDGE_ASIA("Kartrid Stylus & Expression"),
    SURECOLOR("SureColor & Sublimasi"),
    GLOBAL_ET_WF("Seri Global (ET / WF)")
}

data class EpsonInkSpec(
    val inkCode: String,
    val altCode: String,
    val colorType: InkColorType,
    val inkType: InkFormulaType,
    val capacityMl: Int,
    val yieldPagesPerUnit: Int,
    val shadeLabel: String? = null
) {
    fun displayCode(): String = if (shadeLabel.isNullOrBlank()) inkCode else "$inkCode ($shadeLabel)"
}

data class EpsonPrinterFamily(
    val id: String,
    val familyTitle: String,
    val primaryInkCode: String,
    val category: EpsonCategory,
    val printerModels: List<String>,
    val inks: List<EpsonInkSpec>,
    val summary: String
)

object EpsonCatalog {

    val families: List<EpsonPrinterFamily> = listOf(
        EpsonPrinterFamily(
            id = "epson_003",
            familyTitle = "Epson EcoTank 003 (Dye CMYK)",
            primaryInkCode = "003 / T00V",
            category = EpsonCategory.ECOTANK_HOME,
            printerModels = listOf(
                "Epson L1110", "Epson L1210", "Epson L1216", "Epson L1250", "Epson L1256",
                "Epson L3100", "Epson L3101", "Epson L3110", "Epson L3116", "Epson L3150",
                "Epson L3156", "Epson L3210", "Epson L3216", "Epson L3250", "Epson L3251",
                "Epson L3256", "Epson L3550", "Epson L3556", "Epson L3560",
                "Epson L5190", "Epson L5290", "Epson L5296", "Epson L5590"
            ),
            inks = listOf(
                EpsonInkSpec("003", "T00V100", InkColorType.BLACK, InkFormulaType.DYE, 65, 4500),
                EpsonInkSpec("003", "T00V200", InkColorType.CYAN, InkFormulaType.DYE, 65, 7500),
                EpsonInkSpec("003", "T00V300", InkColorType.MAGENTA, InkFormulaType.DYE, 65, 7500),
                EpsonInkSpec("003", "T00V400", InkColorType.YELLOW, InkFormulaType.DYE, 65, 7500)
            ),
            summary = "Tinta botol standar seri EcoTank L-Series terpopuler untuk rumah & kantor harian."
        ),
        EpsonPrinterFamily(
            id = "epson_001",
            familyTitle = "Epson EcoTank 001 (Pigment BK + Dye CMY)",
            primaryInkCode = "001 / T03Y",
            category = EpsonCategory.ECOTANK_OFFICE,
            printerModels = listOf(
                "Epson L4150", "Epson L4160", "Epson L4260", "Epson L4266",
                "Epson L6160", "Epson L6170", "Epson L6190", "Epson L6260",
                "Epson L6270", "Epson L6276", "Epson L6290", "Epson L6460",
                "Epson L6490", "Epson L14150"
            ),
            inks = listOf(
                EpsonInkSpec("001", "T03Y100", InkColorType.BLACK, InkFormulaType.PIGMENT, 127, 7500),
                EpsonInkSpec("001", "T03Y200", InkColorType.CYAN, InkFormulaType.DYE, 70, 6000),
                EpsonInkSpec("001", "T03Y300", InkColorType.MAGENTA, InkFormulaType.DYE, 70, 6000),
                EpsonInkSpec("001", "T03Y400", InkColorType.YELLOW, InkFormulaType.DYE, 70, 6000)
            ),
            summary = "Botol hitam kapasitas besar 127 mL berbasis Pigment anti-luntur untuk printer duplex & A3."
        ),
        EpsonPrinterFamily(
            id = "epson_008",
            familyTitle = "Epson EcoTank 008 (DURABrite ET Full Pigment)",
            primaryInkCode = "008 / T06G",
            category = EpsonCategory.ECOTANK_OFFICE,
            printerModels = listOf(
                "Epson L6550", "Epson L6570", "Epson L6580",
                "Epson L15150", "Epson L15160", "Epson L15180",
                "Epson M15140", "Epson M15180"
            ),
            inks = listOf(
                EpsonInkSpec("008", "T06G100", InkColorType.BLACK, InkFormulaType.PIGMENT, 127, 7500),
                EpsonInkSpec("008", "T06G200", InkColorType.CYAN, InkFormulaType.PIGMENT, 70, 6000),
                EpsonInkSpec("008", "T06G300", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 70, 6000),
                EpsonInkSpec("008", "T06G400", InkColorType.YELLOW, InkFormulaType.PIGMENT, 70, 6000)
            ),
            summary = "Semua warna CMYK berbasis Pigment tahan air & highlighter untuk printer bisnis kecepatan tinggi."
        ),
        EpsonPrinterFamily(
            id = "epson_664",
            familyTitle = "Epson EcoTank 664 (Dye CMYK Klasik)",
            primaryInkCode = "664 / T664",
            category = EpsonCategory.ECOTANK_HOME,
            printerModels = listOf(
                "Epson L100", "Epson L110", "Epson L120", "Epson L121",
                "Epson L200", "Epson L210", "Epson L220", "Epson L300",
                "Epson L310", "Epson L350", "Epson L355", "Epson L360",
                "Epson L365", "Epson L380", "Epson L385", "Epson L405",
                "Epson L455", "Epson L485", "Epson L550", "Epson L555",
                "Epson L565", "Epson L1300"
            ),
            inks = listOf(
                EpsonInkSpec("664", "T6641", InkColorType.BLACK, InkFormulaType.DYE, 70, 4500),
                EpsonInkSpec("664", "T6642", InkColorType.CYAN, InkFormulaType.DYE, 70, 7500),
                EpsonInkSpec("664", "T6643", InkColorType.MAGENTA, InkFormulaType.DYE, 70, 7500),
                EpsonInkSpec("664", "T6644", InkColorType.YELLOW, InkFormulaType.DYE, 70, 7500)
            ),
            summary = "Botol tinta EcoTank generasi awal (L120/L360/L1300 A3+) berkapasitas 70 mL."
        ),
        EpsonPrinterFamily(
            id = "epson_005",
            familyTitle = "Epson EcoTank Monokrom 005 / 005S",
            primaryInkCode = "005 / T03Q",
            category = EpsonCategory.ECOTANK_MONO,
            printerModels = listOf(
                "Epson M1100", "Epson M1120", "Epson M1140", "Epson M1170", "Epson M1180",
                "Epson M2140", "Epson M2170", "Epson M3140", "Epson M3170", "Epson M3180"
            ),
            inks = listOf(
                EpsonInkSpec("005", "T03Q100", InkColorType.BLACK, InkFormulaType.PIGMENT, 120, 6000, "Standar 120mL"),
                EpsonInkSpec("005S", "T03P100", InkColorType.BLACK, InkFormulaType.PIGMENT, 40, 2000, "Hemat 40mL")
            ),
            summary = "Tinta hitam Pigment khusus seri EcoTank Monokrom hemat biaya per halaman."
        ),
        EpsonPrinterFamily(
            id = "epson_774_mono",
            familyTitle = "Epson EcoTank Monokrom & Hybrid 774",
            primaryInkCode = "774 / T7741",
            category = EpsonCategory.ECOTANK_MONO,
            printerModels = listOf(
                "Epson M100", "Epson M105", "Epson M200", "Epson M205",
                "Epson L605", "Epson L655", "Epson L1455"
            ),
            inks = listOf(
                EpsonInkSpec("774", "T7741", InkColorType.BLACK, InkFormulaType.PIGMENT, 140, 6000),
                EpsonInkSpec("664", "T6642", InkColorType.CYAN, InkFormulaType.DYE, 70, 6500, "Untuk L605/L655/L1455"),
                EpsonInkSpec("664", "T6643", InkColorType.MAGENTA, InkFormulaType.DYE, 70, 6500, "Untuk L605/L655/L1455"),
                EpsonInkSpec("664", "T6644", InkColorType.YELLOW, InkFormulaType.DYE, 70, 6500, "Untuk L605/L655/L1455")
            ),
            summary = "Botol hitam Pigment 140 mL untuk seri M100/M200 dan pasangan CMY 664 pada L605/L655/L1455."
        ),
        EpsonPrinterFamily(
            id = "epson_673",
            familyTitle = "Epson EcoTank Foto 673 (6-Warna Dye)",
            primaryInkCode = "673 / T673",
            category = EpsonCategory.ECOTANK_PHOTO,
            printerModels = listOf(
                "Epson L800", "Epson L805", "Epson L810", "Epson L850", "Epson L1800"
            ),
            inks = listOf(
                EpsonInkSpec("673", "T6731", InkColorType.BLACK, InkFormulaType.DYE, 70, 5400),
                EpsonInkSpec("673", "T6732", InkColorType.CYAN, InkFormulaType.DYE, 70, 5400),
                EpsonInkSpec("673", "T6733", InkColorType.MAGENTA, InkFormulaType.DYE, 70, 5400),
                EpsonInkSpec("673", "T6734", InkColorType.YELLOW, InkFormulaType.DYE, 70, 5400),
                EpsonInkSpec("673 LC", "T6735", InkColorType.OTHER, InkFormulaType.DYE, 70, 5400, "Light Cyan"),
                EpsonInkSpec("673 LM", "T6736", InkColorType.OTHER, InkFormulaType.DYE, 70, 5400, "Light Magenta")
            ),
            summary = "Set tinta foto 6-warna legendaris (~1.800 foto 4R) untuk cetak grafis, ID card, dan A3+ L1800."
        ),
        EpsonPrinterFamily(
            id = "epson_057",
            familyTitle = "Epson EcoTank Claria ET 057 (6-Warna)",
            primaryInkCode = "057 / T09D",
            category = EpsonCategory.ECOTANK_PHOTO,
            printerModels = listOf(
                "Epson L8050", "Epson L18050"
            ),
            inks = listOf(
                EpsonInkSpec("057", "T09D1", InkColorType.BLACK, InkFormulaType.DYE, 70, 3600),
                EpsonInkSpec("057", "T09D2", InkColorType.CYAN, InkFormulaType.DYE, 70, 7200),
                EpsonInkSpec("057", "T09D3", InkColorType.MAGENTA, InkFormulaType.DYE, 70, 7200),
                EpsonInkSpec("057", "T09D4", InkColorType.YELLOW, InkFormulaType.DYE, 70, 7200),
                EpsonInkSpec("057 LC", "T09D5", InkColorType.OTHER, InkFormulaType.DYE, 70, 7200, "Light Cyan"),
                EpsonInkSpec("057 LM", "T09D6", InkColorType.OTHER, InkFormulaType.DYE, 70, 7200, "Light Magenta")
            ),
            summary = "Generasi penerus 673 dengan desain botol anti-tumpah khusus L8050 & L18050."
        ),
        EpsonPrinterFamily(
            id = "epson_054_055",
            familyTitle = "Epson EcoTank Photo 054 / 055 (6-Warna)",
            primaryInkCode = "054 / 055",
            category = EpsonCategory.ECOTANK_PHOTO,
            printerModels = listOf(
                "Epson L8160", "Epson L8180"
            ),
            inks = listOf(
                EpsonInkSpec("054 BK", "T08A1", InkColorType.BLACK, InkFormulaType.PIGMENT, 70, 6700, "Black Pigment"),
                EpsonInkSpec("055 PB", "T08B1", InkColorType.PHOTO_BLACK, InkFormulaType.DYE, 70, 2300, "Photo Black"),
                EpsonInkSpec("055 C", "T08B2", InkColorType.CYAN, InkFormulaType.DYE, 70, 6200),
                EpsonInkSpec("055 M", "T08B3", InkColorType.MAGENTA, InkFormulaType.DYE, 70, 6200),
                EpsonInkSpec("055 Y", "T08B4", InkColorType.YELLOW, InkFormulaType.DYE, 70, 6200),
                EpsonInkSpec("055 GY", "T08B5", InkColorType.OTHER, InkFormulaType.DYE, 70, 6200, "Grey")
            ),
            summary = "Kombinasi Pigment Black untuk dokumen tajam dan 5 tinta Dye termasuk Grey untuk foto studio."
        ),
        EpsonPrinterFamily(
            id = "epson_wf_t948_t949",
            familyTitle = "Epson WorkForce Pro T948 / T949 / T950 (RIPS)",
            primaryInkCode = "T948 / T949 / T950",
            category = EpsonCategory.WORKFORCE_RIPS,
            printerModels = listOf(
                "Epson WF-C5210", "Epson WF-C5290", "Epson WF-C5710", "Epson WF-C5790"
            ),
            inks = listOf(
                EpsonInkSpec("T9481 / T9501", "C13T948100", InkColorType.BLACK, InkFormulaType.PIGMENT, 160, 10000, "XL / XXL"),
                EpsonInkSpec("T9482 / T9492", "C13T948200", InkColorType.CYAN, InkFormulaType.PIGMENT, 80, 5000),
                EpsonInkSpec("T9483 / T9493", "C13T948300", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 80, 5000),
                EpsonInkSpec("T9484 / T9494", "C13T948400", InkColorType.YELLOW, InkFormulaType.PIGMENT, 80, 5000)
            ),
            summary = "Kantong tinta RIPS Pigment berkapasitas besar (3.000–10.000 hal) untuk WorkForce Pro korporat."
        ),
        EpsonPrinterFamily(
            id = "epson_wf_t11c",
            familyTitle = "Epson WorkForce Pro T11C / T11D / T11E",
            primaryInkCode = "T11C / T11D",
            category = EpsonCategory.WORKFORCE_RIPS,
            printerModels = listOf(
                "Epson WF-C5390", "Epson WF-C5890"
            ),
            inks = listOf(
                EpsonInkSpec("T11C1 / T11D1", "C13T11D100", InkColorType.BLACK, InkFormulaType.PIGMENT, 165, 10000),
                EpsonInkSpec("T11C2 / T11D2", "C13T11D200", InkColorType.CYAN, InkFormulaType.PIGMENT, 85, 5000),
                EpsonInkSpec("T11C3 / T11D3", "C13T11D300", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 85, 5000),
                EpsonInkSpec("T11C4 / T11D4", "C13T11D400", InkColorType.YELLOW, InkFormulaType.PIGMENT, 85, 5000)
            ),
            summary = "Ink pack RIPS generasi baru WorkForce Pro seri WF-C5390 dan WF-C5890."
        ),
        EpsonPrinterFamily(
            id = "epson_wf_t01c_t05a",
            familyTitle = "Epson WorkForce Pro A3 T01C / T01D / T05A / T05B",
            primaryInkCode = "T01C / T05A",
            category = EpsonCategory.WORKFORCE_RIPS,
            printerModels = listOf(
                "Epson WF-C869R", "Epson WF-C878R", "Epson WF-C879R", "Epson WF-C8690"
            ),
            inks = listOf(
                EpsonInkSpec("T01D1 / T05B1", "C13T05B100", InkColorType.BLACK, InkFormulaType.PIGMENT, 900, 86000, "XXL Black"),
                EpsonInkSpec("T01D2 / T05B2", "C13T05B200", InkColorType.CYAN, InkFormulaType.PIGMENT, 500, 50000),
                EpsonInkSpec("T01D3 / T05B3", "C13T05B300", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 500, 50000),
                EpsonInkSpec("T01D4 / T05B4", "C13T05B400", InkColorType.YELLOW, InkFormulaType.PIGMENT, 500, 50000)
            ),
            summary = "Paket tinta RIPS ultra high-yield hingga puluhan ribu halaman untuk printer departemen A3."
        ),
        EpsonPrinterFamily(
            id = "epson_wf_mono_t965",
            familyTitle = "Epson WorkForce Pro Mono T964 / T965 / T966",
            primaryInkCode = "T965 / T966",
            category = EpsonCategory.WORKFORCE_RIPS,
            printerModels = listOf(
                "Epson WF-M5298", "Epson WF-M5299", "Epson WF-M5799"
            ),
            inks = listOf(
                EpsonInkSpec("T9651", "C13T965100", InkColorType.BLACK, InkFormulaType.PIGMENT, 220, 10000, "XL 10K hal"),
                EpsonInkSpec("T9661", "C13T966100", InkColorType.BLACK, InkFormulaType.PIGMENT, 650, 40000, "XXL 40K hal")
            ),
            summary = "Ink pack hitam Pigment berkapasitas hingga 40.000 halaman untuk WorkForce Pro Monokrom."
        ),
        EpsonPrinterFamily(
            id = "epson_wf_enterprise_t908",
            familyTitle = "Epson WorkForce Enterprise T908 / T973 / T04Q",
            primaryInkCode = "T908 / T973 / T04Q",
            category = EpsonCategory.WORKFORCE_RIPS,
            printerModels = listOf(
                "Epson WF-C17590", "Epson WF-C20590", "Epson WF-C20600",
                "Epson WF-C20750", "Epson WF-C21000", "Epson AM-C4000", "Epson AM-C5000", "Epson AM-C6000"
            ),
            inks = listOf(
                EpsonInkSpec("T9731 / T04Q1", "C13T973100", InkColorType.BLACK, InkFormulaType.PIGMENT, 1000, 50000),
                EpsonInkSpec("T9732 / T04Q2", "C13T973200", InkColorType.CYAN, InkFormulaType.PIGMENT, 800, 50000),
                EpsonInkSpec("T9733 / T04Q3", "C13T973300", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 800, 50000),
                EpsonInkSpec("T9734 / T04Q4", "C13T973400", InkColorType.YELLOW, InkFormulaType.PIGMENT, 800, 50000)
            ),
            summary = "Kartrid tinta mesin cetak kecepatan tinggi 40–100 ppm WorkForce Enterprise & AM-Series."
        ),
        EpsonPrinterFamily(
            id = "epson_cart_73n_91n",
            familyTitle = "Epson Stylus Kartrid 73N / 91N (DURABrite)",
            primaryInkCode = "73N / 91N",
            category = EpsonCategory.CARTRIDGE_ASIA,
            printerModels = listOf(
                "Epson Stylus C79", "Epson Stylus C90", "Epson Stylus C92", "Epson Stylus C110",
                "Epson CX3900", "Epson CX5500", "Epson CX5900", "Epson CX7300", "Epson CX8300",
                "Epson T10", "Epson T11", "Epson T20", "Epson T30", "Epson T40W",
                "Epson TX100", "Epson TX101", "Epson TX110", "Epson TX111", "Epson TX200",
                "Epson TX210", "Epson TX220", "Epson TX300F", "Epson TX400", "Epson TX510FN", "Epson TX600FW"
            ),
            inks = listOf(
                EpsonInkSpec("73N / T0731", "91N / T0911", InkColorType.BLACK, InkFormulaType.PIGMENT, 10, 380),
                EpsonInkSpec("73N / T0732", "91N / T0912", InkColorType.CYAN, InkFormulaType.PIGMENT, 8, 350),
                EpsonInkSpec("73N / T0733", "91N / T0913", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 8, 350),
                EpsonInkSpec("73N / T0734", "91N / T0914", InkColorType.YELLOW, InkFormulaType.PIGMENT, 8, 350)
            ),
            summary = "Kartrid DURABrite Ultra Pigment klasik untuk lini Epson Stylus C/CX/T/TX."
        ),
        EpsonPrinterFamily(
            id = "epson_cart_133_141",
            familyTitle = "Epson Stylus Kartrid 133 / 141 (DURABrite)",
            primaryInkCode = "133 / 141",
            category = EpsonCategory.CARTRIDGE_ASIA,
            printerModels = listOf(
                "Epson Stylus T13", "Epson Stylus T22", "Epson Stylus T22E",
                "Epson TX121", "Epson TX130", "Epson TX133", "Epson TX135", "Epson TX235",
                "Epson TX420W", "Epson TX430W", "Epson Office TX320F", "Epson TX525FW",
                "Epson ME32", "Epson ME320", "Epson ME330", "Epson ME340", "Epson ME620F"
            ),
            inks = listOf(
                EpsonInkSpec("133 / T1331", "141 / T1411", InkColorType.BLACK, InkFormulaType.PIGMENT, 8, 250),
                EpsonInkSpec("133 / T1332", "141 / T1412", InkColorType.CYAN, InkFormulaType.PIGMENT, 6, 360),
                EpsonInkSpec("133 / T1333", "141 / T1413", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 6, 360),
                EpsonInkSpec("133 / T1334", "141 / T1414", InkColorType.YELLOW, InkFormulaType.PIGMENT, 6, 360)
            ),
            summary = "Kartrid tinta seri 133/141 untuk Stylus T13, TX121, serta printer kantor ME-series."
        ),
        EpsonPrinterFamily(
            id = "epson_cart_138_143_188",
            familyTitle = "Epson WorkForce Kartrid 138 / 143 / 188",
            primaryInkCode = "138 / 143 / 188",
            category = EpsonCategory.CARTRIDGE_ASIA,
            printerModels = listOf(
                "Epson WF-3621", "Epson WF-3641", "Epson WF-7011", "Epson WF-7111",
                "Epson WF-7511", "Epson WF-7521", "Epson WF-7611", "Epson WF-7621",
                "Epson WF-7711", "Epson TX620FWD", "Epson ME900WD", "Epson ME960FWD"
            ),
            inks = listOf(
                EpsonInkSpec("188 / 143 BK", "T1881 / T1431", InkColorType.BLACK, InkFormulaType.PIGMENT, 35, 2200),
                EpsonInkSpec("188 / 143 C", "T1882 / T1432", InkColorType.CYAN, InkFormulaType.PIGMENT, 16, 1100),
                EpsonInkSpec("188 / 143 M", "T1883 / T1433", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 16, 1100),
                EpsonInkSpec("188 / 143 Y", "T1884 / T1434", InkColorType.YELLOW, InkFormulaType.PIGMENT, 16, 1100)
            ),
            summary = "Kartrid kapasitas tinggi untuk printer kantor A3/A4 WorkForce seri WF-7xxx & WF-36xx."
        ),
        EpsonPrinterFamily(
            id = "epson_cart_190_290_166",
            familyTitle = "Epson Expression & WorkForce 190 / 290 / 166",
            primaryInkCode = "190 / 290 / 166",
            category = EpsonCategory.CARTRIDGE_ASIA,
            printerModels = listOf(
                "Epson XP-102", "Epson XP-202", "Epson XP-231", "Epson XP-241",
                "Epson XP-302", "Epson XP-402", "Epson XP-431", "Epson XP-441",
                "Epson WF-100", "Epson WF-110", "Epson WF-2511", "Epson WF-2521",
                "Epson WF-2531", "Epson WF-2541", "Epson WF-2631", "Epson WF-2651",
                "Epson WF-2751", "Epson WF-2761"
            ),
            inks = listOf(
                EpsonInkSpec("190 / 290 BK", "T1901 / T2901", InkColorType.BLACK, InkFormulaType.PIGMENT, 8, 250),
                EpsonInkSpec("190 / 290 C", "T1902 / T2902", InkColorType.CYAN, InkFormulaType.PIGMENT, 6, 300),
                EpsonInkSpec("190 / 290 M", "T1903 / T2903", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 6, 300),
                EpsonInkSpec("190 / 290 Y", "T1904 / T2904", InkColorType.YELLOW, InkFormulaType.PIGMENT, 6, 300),
                EpsonInkSpec("166 / 289", "T1661 / T2950", InkColorType.TRICOLOR, InkFormulaType.PIGMENT, 12, 250, "WF-100/110 Portable")
            ),
            summary = "Kartrid Expression Home, WorkForce seri 2xxx, dan printer portabel WF-100/WF-110."
        ),
        EpsonPrinterFamily(
            id = "epson_cart_82n_85n",
            familyTitle = "Epson Stylus Photo 82N / 81N / 85N (6-Warna)",
            primaryInkCode = "82N / 81N / 85N",
            category = EpsonCategory.CARTRIDGE_ASIA,
            printerModels = listOf(
                "Epson Stylus Photo T50", "Epson Stylus Photo T60", "Epson Stylus Photo R270",
                "Epson Stylus Photo R290", "Epson Stylus Photo R390", "Epson Stylus Photo RX590",
                "Epson Stylus Photo RX690", "Epson Stylus Photo TX650", "Epson Stylus Photo TX700W",
                "Epson Stylus Photo TX720WD", "Epson Stylus Photo TX800FW", "Epson Stylus Photo 1390",
                "Epson Stylus Photo 1410", "Epson Stylus Photo 1430W"
            ),
            inks = listOf(
                EpsonInkSpec("82N / T0821", "85N / T0851", InkColorType.BLACK, InkFormulaType.DYE, 11, 510),
                EpsonInkSpec("82N / T0822", "85N / T0852", InkColorType.CYAN, InkFormulaType.DYE, 11, 815),
                EpsonInkSpec("82N / T0823", "85N / T0853", InkColorType.MAGENTA, InkFormulaType.DYE, 11, 815),
                EpsonInkSpec("82N / T0824", "85N / T0854", InkColorType.YELLOW, InkFormulaType.DYE, 11, 815),
                EpsonInkSpec("82N LC", "T0825", InkColorType.OTHER, InkFormulaType.DYE, 11, 815, "Light Cyan"),
                EpsonInkSpec("82N LM", "T0826", InkColorType.OTHER, InkFormulaType.DYE, 11, 815, "Light Magenta")
            ),
            summary = "Kartrid foto 6-warna Claria Photographic Dye untuk Stylus Photo T60, 1390, dan seri RX/TX."
        ),
        EpsonPrinterFamily(
            id = "epson_surecolor_004",
            familyTitle = "Epson SureColor Sublimasi 004 / T49P",
            primaryInkCode = "004 / T49P",
            category = EpsonCategory.SURECOLOR,
            printerModels = listOf(
                "Epson SureColor SC-F130", "Epson SureColor SC-F530", "Epson SureColor SC-F570"
            ),
            inks = listOf(
                EpsonInkSpec("004 / T49P1", "C13T49P100", InkColorType.BLACK, InkFormulaType.DYE, 140, 4500, "Sublimation"),
                EpsonInkSpec("004 / T49P2", "C13T49P200", InkColorType.CYAN, InkFormulaType.DYE, 140, 4500, "Sublimation"),
                EpsonInkSpec("004 / T49P3", "C13T49P300", InkColorType.MAGENTA, InkFormulaType.DYE, 140, 4500, "Sublimation"),
                EpsonInkSpec("004 / T49P4", "C13T49P400", InkColorType.YELLOW, InkFormulaType.DYE, 140, 4500, "Sublimation")
            ),
            summary = "Tinta sublimasi transfer panas (mug, jersey, merchandise) seri SureColor F-Series."
        ),
        EpsonPrinterFamily(
            id = "epson_surecolor_t_p",
            familyTitle = "Epson SureColor CAD & Photo Pro (T49H / T760 / T850 / T46S)",
            primaryInkCode = "T49H / T760 / T850",
            category = EpsonCategory.SURECOLOR,
            printerModels = listOf(
                "Epson SureColor SC-T2170", "Epson SureColor SC-T3130", "Epson SureColor SC-T5130",
                "Epson SureColor SC-P400", "Epson SureColor SC-P600", "Epson SureColor SC-P700",
                "Epson SureColor SC-P800", "Epson SureColor SC-P900"
            ),
            inks = listOf(
                EpsonInkSpec("T49H1 / T8501", "UltraChrome XD2/HD", InkColorType.PHOTO_BLACK, InkFormulaType.PIGMENT, 80, 3200, "Photo Black"),
                EpsonInkSpec("T49H8 / T8508", "UltraChrome XD2/HD", InkColorType.BLACK, InkFormulaType.PIGMENT, 80, 3200, "Matte Black"),
                EpsonInkSpec("T49H2 / T8502", "UltraChrome XD2/HD", InkColorType.CYAN, InkFormulaType.PIGMENT, 80, 3200),
                EpsonInkSpec("T49H3 / T8503", "UltraChrome XD2/HD", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 80, 3200),
                EpsonInkSpec("T49H4 / T8504", "UltraChrome XD2/HD", InkColorType.YELLOW, InkFormulaType.PIGMENT, 80, 3200)
            ),
            summary = "Tinta UltraChrome Pigment untuk plotter CAD teknik (T-Series) dan cetak galeri seni (P-Series)."
        ),
        EpsonPrinterFamily(
            id = "epson_global_et_502_522_542",
            familyTitle = "Epson EcoTank Global 522 / 502 / 542 / 532",
            primaryInkCode = "522 / 502 / 542",
            category = EpsonCategory.GLOBAL_ET_WF,
            printerModels = listOf(
                "Epson ET-2720", "Epson ET-2750", "Epson ET-2760", "Epson ET-2800", "Epson ET-2850",
                "Epson ET-3750", "Epson ET-3850", "Epson ET-4760", "Epson ET-4800", "Epson ET-4850",
                "Epson ET-5170", "Epson ET-5850", "Epson ET-8550", "Epson ET-15000", "Epson ET-16650",
                "Epson ET-M1170", "Epson ET-M2170", "Epson ET-M3170"
            ),
            inks = listOf(
                EpsonInkSpec("522 BK", "104 BK", InkColorType.BLACK, InkFormulaType.DYE, 65, 4500, "ET-2720/2800/4800"),
                EpsonInkSpec("502 BK", "102 BK", InkColorType.BLACK, InkFormulaType.PIGMENT, 127, 7500, "ET-2850/3850/4850"),
                EpsonInkSpec("542 BK", "113 BK", InkColorType.BLACK, InkFormulaType.PIGMENT, 127, 7500, "ET-5850/16650"),
                EpsonInkSpec("532 BK", "110 BK", InkColorType.BLACK, InkFormulaType.PIGMENT, 120, 6000, "ET-M Mono"),
                EpsonInkSpec("502 / 522 C", "102 / 104 C", InkColorType.CYAN, InkFormulaType.DYE, 70, 6000),
                EpsonInkSpec("502 / 522 M", "102 / 104 M", InkColorType.MAGENTA, InkFormulaType.DYE, 70, 6000),
                EpsonInkSpec("502 / 522 Y", "102 / 104 Y", InkColorType.YELLOW, InkFormulaType.DYE, 70, 6000)
            ),
            summary = "Padanan kode botol EcoTank wilayah Amerika (5xx) dan Eropa (10x/11x) untuk unit impor."
        ),
        EpsonPrinterFamily(
            id = "epson_global_wf_212_802_822",
            familyTitle = "Epson WorkForce & XP Global 212 / 220 / 252 / 802 / 812 / 822",
            primaryInkCode = "212 / 252 / 802 / 822",
            category = EpsonCategory.GLOBAL_ET_WF,
            printerModels = listOf(
                "Epson XP-320", "Epson XP-420", "Epson XP-4100", "Epson XP-4200",
                "Epson WF-2630", "Epson WF-2760", "Epson WF-2830", "Epson WF-2930",
                "Epson WF-3620", "Epson WF-3820", "Epson WF-4720", "Epson WF-4740",
                "Epson WF-4820", "Epson WF-4830", "Epson WF-7710", "Epson WF-7720",
                "Epson WF-7820", "Epson WF-7840"
            ),
            inks = listOf(
                EpsonInkSpec("212 / 232 BK", "XP-4100/WF-2830", InkColorType.BLACK, InkFormulaType.PIGMENT, 10, 500),
                EpsonInkSpec("252XL BK", "WF-3620/7720", InkColorType.BLACK, InkFormulaType.PIGMENT, 28, 1100),
                EpsonInkSpec("802XL / 822XL BK", "WF-4740/4830", InkColorType.BLACK, InkFormulaType.PIGMENT, 42, 2600),
                EpsonInkSpec("812XL BK", "WF-7840 A3", InkColorType.BLACK, InkFormulaType.PIGMENT, 38, 1100),
                EpsonInkSpec("802XL / 822XL C", "Cyan XL", InkColorType.CYAN, InkFormulaType.PIGMENT, 20, 1900),
                EpsonInkSpec("802XL / 822XL M", "Magenta XL", InkColorType.MAGENTA, InkFormulaType.PIGMENT, 20, 1900),
                EpsonInkSpec("802XL / 822XL Y", "Yellow XL", InkColorType.YELLOW, InkFormulaType.PIGMENT, 20, 1900)
            ),
            summary = "Kartrid DURABrite Ultra seri global untuk unit WorkForce & Expression Home versi US/EU."
        )
    )

    fun totalPrinterModelCount(): Int =
        families.flatMap { it.printerModels }.distinct().size

    fun totalInkCodeCount(): Int =
        families.sumOf { it.inks.size }

    fun search(query: String, category: EpsonCategory? = null): List<EpsonPrinterFamily> {
        val q = query.trim().lowercase()
        return families.filter { family ->
            val matchesCategory = category == null || family.category == category
            if (!matchesCategory) return@filter false
            if (q.isEmpty()) return@filter true

            family.familyTitle.lowercase().contains(q) ||
                family.primaryInkCode.lowercase().contains(q) ||
                family.summary.lowercase().contains(q) ||
                family.printerModels.any { it.lowercase().contains(q) } ||
                family.inks.any { ink ->
                    ink.inkCode.lowercase().contains(q) ||
                        ink.altCode.lowercase().contains(q) ||
                        ink.inkType.label.lowercase().contains(q) ||
                        ink.colorType.displayName.lowercase().contains(q) ||
                        (ink.shadeLabel?.lowercase()?.contains(q) == true)
                }
        }
    }
}
