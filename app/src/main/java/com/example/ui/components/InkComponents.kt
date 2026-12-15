package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpiryStatus
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.StockStatus
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import com.example.util.MediaAndBarcodeUtils
import com.example.util.PdfAndPrintHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val idNumberFormat: NumberFormat by lazy {
    NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
}

fun formatNumberId(value: Long): String = idNumberFormat.format(value)

@Composable
fun ColorDropletBadge(
    colorType: InkColorType,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val swatchColor = Color(colorType.swatchHex)
    val contentColor = if (colorType == InkColorType.YELLOW) Color(0xFF2B2100) else Color.White

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply {
                moveTo(w * 0.5f, h * 0.06f)
                cubicTo(w * 0.85f, h * 0.42f, w * 0.92f, h * 0.62f, w * 0.84f, h * 0.78f)
                cubicTo(w * 0.75f, h * 0.96f, w * 0.25f, h * 0.96f, w * 0.16f, h * 0.78f)
                cubicTo(w * 0.08f, h * 0.62f, w * 0.15f, h * 0.42f, w * 0.5f, h * 0.06f)
                close()
            }
            drawPath(path = path, color = swatchColor)
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = w * 0.12f,
                center = Offset(w * 0.38f, h * 0.58f)
            )
        }
        Text(
            text = colorType.shortCode,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
fun InkPhotoOrDropletThumb(
    ink: InkCartridge,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val decoded = remember(ink.photoBase64) {
        MediaAndBarcodeUtils.decodeBase64ToImageBitmap(ink.photoBase64)
    }
    if (decoded != null) {
        Image(
            bitmap = decoded,
            contentDescription = "Foto ${ink.brand} ${ink.inkCode}",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        ColorDropletBadge(
            colorType = ink.resolvedColor,
            size = size,
            modifier = modifier
        )
    }
}

@Composable
fun StockStatusChip(
    status: StockStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        StockStatus.TERSEDIA -> StatusAvailableBg to StatusAvailable
        StockStatus.MENIPIS -> StatusLowBg to StatusLow
        StockStatus.HABIS -> StatusEmptyBg to StatusEmpty
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg
            )
        }
    }
}

@Composable
fun InkFormulaBadge(
    inkType: InkFormulaType,
    modifier: Modifier = Modifier
) {
    val (bg, fg, borderColor) = when (inkType) {
        InkFormulaType.PIGMENT -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        )
        InkFormulaType.DYE -> Triple(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.outline
        )
        InkFormulaType.OTHER -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.outline
        )
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = inkType.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun InkTankGaugeBar(
    percent: Long,
    swatchColor: Color,
    modifier: Modifier = Modifier
) {
    val targetFraction = (percent.coerceIn(0L, 100L) / 100f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ink_level_bar"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(99))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(99))
                .background(swatchColor)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InkCartridgeCard(
    ink: InkCartridge,
    coveragePercent: Int,
    canViewCost: Boolean = false,
    onCardClick: () -> Unit,
    onDecrementStock: () -> Unit,
    onIncrementStock: () -> Unit,
    onReplaceBottle: () -> Unit,
    onQuickPrint: () -> Unit,
    onCalibrateTankLevel: () -> Unit,
    onReportDamaged: (() -> Unit)? = null,
    onPrintLabel: (() -> Unit)? = null,
    onIncrementPack: (() -> Unit)? = null,
    onRequestStockOut: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val status = InkCalculator.stockStatus(ink)
    val expiryStatus = InkCalculator.expiryStatus(ink)
    val daysToExp = InkCalculator.daysUntilExpiry(ink.expiryDateMillis)
    val hasPack = InkCalculator.hasPackConversion(ink)
    val activePages = InkCalculator.activeTankPages(ink, coveragePercent)
    val totalPages = InkCalculator.totalEstimatedPages(ink, coveragePercent)
    val colorInfo = ink.resolvedColor
    val swatchColor = Color(colorInfo.swatchHex)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ink_card_${ink.id}")
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onCardClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (status != StockStatus.TERSEDIA) 1.4.dp else 1.dp,
            color = when (status) {
                StockStatus.HABIS -> StatusEmpty.copy(alpha = 0.6f)
                StockStatus.MENIPIS -> StatusLow.copy(alpha = 0.55f)
                StockStatus.TERSEDIA -> MaterialTheme.colorScheme.outline
            }
        ),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Photo/Droplet + Ink Info + Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InkPhotoOrDropletThumb(ink = ink, size = 46.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${ink.brand} ${ink.inkCode}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ink.printerModel} • ${colorInfo.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StockStatusChip(status = status)
            }

            // Formula + SKU + Rack Location + Division + Admin Cost Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InkFormulaBadge(inkType = ink.resolvedInkType)

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode,
                            contentDescription = "SKU",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = ink.effectiveSku(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = ink.effectiveWarehouse(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                val serialCount = ink.parsedSerialNumbers().size
                if (serialCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = "$serialCount S/N",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (ink.rackLocation.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Place,
                                contentDescription = "Lokasi Rak",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = ink.rackLocation,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (ink.division.isNotBlank() && ink.division != "-") {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Business,
                                contentDescription = "Divisi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = ink.division,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (canViewCost && ink.unitPriceIdr > 0L) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = StatusAvailableBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = "Harga Modal",
                                tint = StatusAvailable,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${PdfAndPrintHelper.formatRupiah(ink.unitPriceIdr)}/btl",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusAvailable
                            )
                        }
                    }
                }

                if (hasPack) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = "Konversi satuan",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = InkCalculator.formatMultiUnitStock(ink, compact = true),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (ink.batchCode.isNotBlank() || expiryStatus != ExpiryStatus.NONE) {
                    val (expBg, expFg) = when (expiryStatus) {
                        ExpiryStatus.EXPIRED -> StatusEmptyBg to StatusEmpty
                        ExpiryStatus.NEAR_EXPIRY -> StatusLowBg to StatusLow
                        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val expDateText = if (ink.expiryDateMillis > 0L) {
                        SimpleDateFormat("dd/MM/yy", Locale.US).format(Date(ink.expiryDateMillis))
                    } else ""
                    val expLabel = buildString {
                        if (ink.batchCode.isNotBlank()) append("Batch ${ink.batchCode}")
                        if (expDateText.isNotEmpty()) {
                            if (isNotEmpty()) append(" • ")
                            append("Exp $expDateText")
                        }
                        if (expiryStatus == ExpiryStatus.EXPIRED) append(" (EXP)")
                        else if (expiryStatus == ExpiryStatus.NEAR_EXPIRY && daysToExp != null) append(" (${daysToExp}hr)")
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = expBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Event,
                                contentDescription = "Batch & Kedaluwarsa",
                                tint = expFg,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = expLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = expFg
                            )
                        }
                    }
                }
            }

            if (ink.extraSummary.isNotBlank()) {
                Text(
                    text = ink.extraSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Middle: Tank Level + Real-Time Page Estimation
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = onCalibrateTankLevel)
                            .padding(2.dp)
                            .testTag("calibrate_tank_area_${ink.id}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tangki Aktif ✎",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${ink.currentLevelPercent}% (${ink.capacityMl} mL)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        InkTankGaugeBar(
                            percent = ink.currentLevelPercent,
                            swatchColor = swatchColor
                        )
                        Text(
                            text = "Aktif: ~${formatNumberId(activePages)} hal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(52.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Total Estimasi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatNumberId(totalPages),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "hal (${coveragePercent}% tinta)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            // Footer: Spare Bottle Stepper + Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = "Stok cadangan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${ink.stockBottles} ${InkCalculator.effectiveBaseUnit(ink).take(3).lowercase()}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = onDecrementStock,
                        enabled = ink.stockBottles > 0L,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .testTag("stock_minus_button_${ink.id}"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Kurangi stok",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onIncrementStock,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .testTag("stock_plus_button_${ink.id}"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tambah stok",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (hasPack && onIncrementPack != null) {
                        OutlinedButton(
                            onClick = onIncrementPack,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stock_plus_pack_button_${ink.id}")
                        ) {
                            Text(
                                text = "+1 ${ink.packUnitName.trim().take(6)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    if (onReportDamaged != null) {
                        IconButton(
                            onClick = onReportDamaged,
                            enabled = ink.stockBottles > 0L,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .testTag("damaged_button_${ink.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReportProblem,
                                contentDescription = "Catat barang rusak",
                                tint = if (ink.stockBottles > 0L) StatusEmpty else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onPrintLabel != null) {
                        IconButton(
                            onClick = onPrintLabel,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .testTag("label_button_${ink.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = "Cetak label barcode",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onRequestStockOut != null) {
                        IconButton(
                            onClick = onRequestStockOut,
                            enabled = ink.stockBottles > 0L,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .testTag("request_stock_out_button_${ink.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Ajukan pengeluaran barang",
                                tint = if (ink.stockBottles > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (ink.currentLevelPercent < 40L && ink.stockBottles > 0L) {
                        OutlinedButton(
                            onClick = onReplaceBottle,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("replace_bottle_button_${ink.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Isi Ulang", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    FilledTonalButton(
                        onClick = onQuickPrint,
                        enabled = totalPages > 0L,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_print_button_${ink.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun DamagedInkDialog(
    ink: InkCartridge,
    onDismiss: () -> Unit,
    onConfirmDamaged: (damagedCount: Long, reason: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("Botol bocor / kadaluarsa") }

    val qty = qtyText.toLongOrNull()?.coerceIn(1L, ink.stockBottles.coerceAtLeast(1L)) ?: 1L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Barang Rusak") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${ink.brand} ${ink.inkCode} • Stok saat ini ${ink.stockBottles} botol.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Jumlah Rusak (Botol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 160) reason = it },
                    label = { Text("Keterangan Kerusakan") },
                    placeholder = { Text("Misal: Segel rusak, tinta menggumpal") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDamaged(qty, reason.trim().ifBlank { "Barang rusak" }) },
                enabled = ink.stockBottles > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = StatusEmpty)
            ) {
                Text("Catat Rusak (-$qty)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
