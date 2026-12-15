package com.example.data.model

import kotlin.math.abs
import kotlin.math.ceil

data class FastMovingItem(
    val ink: InkCartridge,
    val consumedBottlesEquivalent: Double,
    val printedPages: Long,
    val eventCount: Int
)

data class DeadStockItem(
    val ink: InkCartridge,
    val idleAssetValueIdr: Long
)

data class RestockPrediction(
    val ink: InkCartridge,
    val avgDailyBottles: Double,
    val avgWeeklyBottles: Double,
    val estimatedDaysRemaining: Long?,
    val suggestedReorderBottles: Int,
    val urgencyRank: Int, // 0 = Kritis/Habis, 1 = Segera (<7 hari), 2 = Perlu pantau (<14 hari)
    val rationale: String
)

data class InventoryAnalyticsSummary(
    val totalItemTypes: Int = 0,
    val totalBottles: Long = 0L,
    val totalAssetValueIdr: Long = 0L,
    val totalPagesCapacity: Long = 0L,
    val availableCount: Int = 0,
    val lowStockCount: Int = 0,
    val emptyCount: Int = 0,
    val expiringSoonCount: Int = 0,
    val expiredCount: Int = 0,
    val fastMovingItems: List<FastMovingItem> = emptyList(),
    val deadStockItems: List<DeadStockItem> = emptyList(),
    val restockPredictions: List<RestockPrediction> = emptyList()
)

object AnalyticsCalculator {

    private const val DAY_MILLIS = 86_400_000L
    private const val TARGET_COVERAGE_DAYS = 14.0

    fun compute(
        inks: List<InkCartridge>,
        logs: List<PrintJobLog>,
        coveragePercent: Int = 5,
        nowMillis: Long = System.currentTimeMillis()
    ): InventoryAnalyticsSummary {
        if (inks.isEmpty()) return InventoryAnalyticsSummary()

        var available = 0
        var low = 0
        var empty = 0
        var expiringSoon = 0
        var expired = 0
        var totalBottles = 0L
        var totalValue = 0L
        var totalPages = 0L

        inks.forEach { ink ->
            val bottles = ink.stockBottles.coerceAtLeast(0L)
            totalBottles += bottles
            totalValue += bottles * ink.unitPriceIdr.coerceAtLeast(0L)
            totalPages += InkCalculator.totalEstimatedPages(ink, coveragePercent)
            when (InkCalculator.stockStatus(ink)) {
                StockStatus.TERSEDIA -> available++
                StockStatus.MENIPIS -> low++
                StockStatus.HABIS -> empty++
            }
            when (InkCalculator.expiryStatus(ink, nowMillis)) {
                ExpiryStatus.EXPIRED -> expired++
                ExpiryStatus.NEAR_EXPIRY -> expiringSoon++
                else -> Unit
            }
        }

        // Compute log span in days (minimum 7 days for conservative weekly average)
        val logTimestamps = logs.mapNotNull { it.createdAt?.toDate()?.time }
        val earliestLog = logTimestamps.minOrNull() ?: nowMillis
        val activeWindowDays = (((nowMillis - earliestLog).coerceAtLeast(0L)) / DAY_MILLIS.toDouble())
            .coerceIn(7.0, 90.0)

        val logsByInk = logs.groupBy { it.inkId }

        val fastMoving = inks.mapNotNull { ink ->
            val inkLogs = logsByInk[ink.id].orEmpty()
            val outLogs = inkLogs.filter { log ->
                log.resolvedAction == PrintActionType.PRINT ||
                    log.resolvedAction == PrintActionType.REPLACE_CARTRIDGE ||
                    log.resolvedAction == PrintActionType.DAMAGED ||
                    (log.resolvedAction == PrintActionType.ADJUST && log.deltaBottles < 0L)
            }
            if (outLogs.isEmpty()) return@mapNotNull null

            val totalPagesPrinted = outLogs.sumOf { it.pagesCount.coerceAtLeast(0L) }
            val bottleEquivFromMoves = outLogs.sumOf { log ->
                when {
                    log.deltaBottles < 0L -> abs(log.deltaBottles).toDouble()
                    log.resolvedAction == PrintActionType.PRINT && log.deltaPercent < 0L ->
                        abs(log.deltaPercent) / 100.0
                    else -> 0.0
                }
            }
            val effectiveConsumption = bottleEquivFromMoves.coerceAtLeast(
                totalPagesPrinted.toDouble() / ink.yieldPagesPerUnit.coerceAtLeast(1L)
            )
            FastMovingItem(
                ink = ink,
                consumedBottlesEquivalent = effectiveConsumption,
                printedPages = totalPagesPrinted,
                eventCount = outLogs.size
            )
        }.sortedWith(
            compareByDescending<FastMovingItem> { it.consumedBottlesEquivalent }
                .thenByDescending { it.printedPages }
        ).take(6)

        val consumedInkIds = fastMoving.mapTo(HashSet()) { it.ink.id }
        val allOutgoingIds = logs.filter { log ->
            log.deltaBottles < 0L || log.resolvedAction == PrintActionType.PRINT || log.resolvedAction == PrintActionType.DAMAGED
        }.mapTo(HashSet()) { it.inkId }

        val deadStock = inks
            .filter { it.stockBottles > 0L && it.id !in allOutgoingIds && it.id !in consumedInkIds }
            .map { ink ->
                DeadStockItem(
                    ink = ink,
                    idleAssetValueIdr = ink.stockBottles * ink.unitPriceIdr.coerceAtLeast(0L)
                )
            }
            .sortedWith(
                compareByDescending<DeadStockItem> { it.idleAssetValueIdr }
                    .thenByDescending { it.ink.stockBottles }
            )

        // Burn-rate & 14-day restock predictions
        val predictions = inks.mapNotNull { ink ->
            val inkLogs = logsByInk[ink.id].orEmpty()
            val outLogs = inkLogs.filter {
                it.deltaBottles < 0L || it.resolvedAction == PrintActionType.PRINT || it.resolvedAction == PrintActionType.REPLACE_CARTRIDGE
            }
            val consumedBottles = outLogs.sumOf { log ->
                when {
                    log.deltaBottles < 0L -> abs(log.deltaBottles).toDouble()
                    log.resolvedAction == PrintActionType.PRINT && log.deltaPercent < 0L ->
                        abs(log.deltaPercent) / 100.0
                    else -> 0.0
                }
            }

            val avgDaily = if (consumedBottles > 0.0) consumedBottles / activeWindowDays else 0.0
            val avgWeekly = avgDaily * 7.0
            val availableUnits = ink.stockBottles.coerceAtLeast(0L) +
                (ink.currentLevelPercent.coerceIn(0L, 100L) / 100.0)
            val daysRemaining = if (avgDaily > 0.005) {
                (availableUnits / avgDaily).toLong().coerceAtLeast(0L)
            } else {
                null
            }

            val status = InkCalculator.stockStatus(ink)
            val thresholdTarget = (ink.lowStockThreshold.coerceAtLeast(1L) * 2L).coerceAtLeast(2L)
            val demandBasedTarget = if (avgDaily > 0.0) {
                ceil(avgDaily * TARGET_COVERAGE_DAYS + ink.lowStockThreshold.coerceAtLeast(1L)).toLong()
            } else {
                thresholdTarget
            }
            val finalTarget = maxOf(thresholdTarget, demandBasedTarget)
            val neededQty = (finalTarget - ink.stockBottles.coerceAtLeast(0L)).coerceIn(0L, 200L).toInt()

            val needsReorder = status != StockStatus.TERSEDIA ||
                (daysRemaining != null && daysRemaining <= 14L && neededQty > 0)

            if (!needsReorder || neededQty <= 0) return@mapNotNull null

            val urgency = when {
                status == StockStatus.HABIS || (daysRemaining != null && daysRemaining <= 3L) -> 0
                status == StockStatus.MENIPIS || (daysRemaining != null && daysRemaining <= 7L) -> 1
                else -> 2
            }

            val rationale = buildString {
                if (avgDaily > 0.01) {
                    val weeklyStr = String.format("%.1f", avgWeekly)
                    append("Pemakaian ~${weeklyStr} btl/minggu")
                    if (daysRemaining != null) append(" • Estimasi habis $daysRemaining hari lagi")
                } else {
                    append("Menyentuh batas alert minimum (${ink.lowStockThreshold} btl)")
                }
            }

            RestockPrediction(
                ink = ink,
                avgDailyBottles = avgDaily,
                avgWeeklyBottles = avgWeekly,
                estimatedDaysRemaining = daysRemaining,
                suggestedReorderBottles = neededQty,
                urgencyRank = urgency,
                rationale = rationale
            )
        }.sortedWith(
            compareBy<RestockPrediction> { it.urgencyRank }
                .thenBy { it.estimatedDaysRemaining ?: Long.MAX_VALUE }
                .thenByDescending { it.suggestedReorderBottles }
        )

        return InventoryAnalyticsSummary(
            totalItemTypes = inks.size,
            totalBottles = totalBottles,
            totalAssetValueIdr = totalValue,
            totalPagesCapacity = totalPages,
            availableCount = available,
            lowStockCount = low,
            emptyCount = empty,
            expiringSoonCount = expiringSoon,
            expiredCount = expired,
            fastMovingItems = fastMoving,
            deadStockItems = deadStock,
            restockPredictions = predictions
        )
    }
}
