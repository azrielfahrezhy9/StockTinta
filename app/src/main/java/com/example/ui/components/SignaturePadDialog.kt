package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

private data class SignatureStroke(val points: List<Offset>)

@Composable
fun HandoverWithSignatureDialog(
    defaultIssuerName: String,
    onDismiss: () -> Unit,
    onConfirmPrint: (
        recipientName: String,
        issuerSignature: Bitmap?,
        recipientSignature: Bitmap?
    ) -> Unit
) {
    var recipient by remember { mutableStateOf("Divisi Operasional LIXIL") }
    var activeSignerTab by remember { mutableIntStateOf(0) } // 0 = Penyerah, 1 = Penerima

    val issuerStrokes = remember { mutableStateListOf<SignatureStroke>() }
    val recipientStrokes = remember { mutableStateListOf<SignatureStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var padSize by remember { mutableStateOf(IntSize(480, 180)) }

    val currentStrokes = if (activeSignerTab == 0) issuerStrokes else recipientStrokes

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Bukti Serah Terima & Tanda Tangan")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = recipient,
                    onValueChange = { if (it.length <= 80) recipient = it },
                    label = { Text("Nama Penerima / Divisi") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("handover_recipient_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeSignerTab == 0,
                        onClick = {
                            activePoints = emptyList()
                            activeSignerTab = 0
                        },
                        label = {
                            Text(
                                text = "Penyerah" + if (issuerStrokes.isNotEmpty()) " ✓" else "",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                    FilterChip(
                        selected = activeSignerTab == 1,
                        onClick = {
                            activePoints = emptyList()
                            activeSignerTab = 1
                        },
                        label = {
                            Text(
                                text = "Penerima" + if (recipientStrokes.isNotEmpty()) " ✓" else "",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }

                Text(
                    text = if (activeSignerTab == 0) {
                        "Tanda tangan di layar: ${defaultIssuerName.ifBlank { "Petugas" }}"
                    } else {
                        "Tanda tangan di layar: ${recipient.ifBlank { "Penerima" }}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = Color.White,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { padSize = it }
                                .pointerInput(activeSignerTab) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            activePoints = listOf(start)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            activePoints = activePoints + change.position
                                        },
                                        onDragEnd = {
                                            if (activePoints.size >= 2) {
                                                currentStrokes.add(SignatureStroke(activePoints))
                                            }
                                            activePoints = emptyList()
                                        },
                                        onDragCancel = {
                                            activePoints = emptyList()
                                        }
                                    )
                                }
                                .testTag("signature_canvas_pad")
                        ) {
                            fun drawStroke(points: List<Offset>) {
                                if (points.size < 2) return
                                val path = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    for (i in 1 until points.size) {
                                        lineTo(points[i].x, points[i].y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF1E293B),
                                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            currentStrokes.forEach { drawStroke(it.points) }
                            drawStroke(activePoints)
                        }

                        if (currentStrokes.isEmpty() && activePoints.isEmpty()) {
                            Text(
                                text = "Goreskan tanda tangan di sini...",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = {
                            currentStrokes.clear()
                            activePoints = emptyList()
                        },
                        enabled = currentStrokes.isNotEmpty(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hapus TTD Ini")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val issuerBmp = renderStrokesToBitmap(issuerStrokes, padSize)
                    val recipientBmp = renderStrokesToBitmap(recipientStrokes, padSize)
                    onConfirmPrint(
                        recipient.trim().ifBlank { "Penerima LIXIL" },
                        issuerBmp,
                        recipientBmp
                    )
                },
                modifier = Modifier.testTag("confirm_print_handover_pdf")
            ) {
                Text("Cetak PDF + TTD")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

private fun renderStrokesToBitmap(
    strokes: List<SignatureStroke>,
    canvasSize: IntSize
): Bitmap? {
    if (strokes.isEmpty()) return null
    val srcW = canvasSize.width.coerceAtLeast(100)
    val srcH = canvasSize.height.coerceAtLeast(60)
    val outW = 420
    val outH = 156
    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(28, 25, 23)
        style = Paint.Style.STROKE
        strokeWidth = 5.5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val sx = outW.toFloat() / srcW.toFloat()
    val sy = outH.toFloat() / srcH.toFloat()
    strokes.forEach { stroke ->
        if (stroke.points.size >= 2) {
            val path = AndroidPath()
            path.moveTo(stroke.points.first().x * sx, stroke.points.first().y * sy)
            for (i in 1 until stroke.points.size) {
                path.lineTo(stroke.points[i].x * sx, stroke.points[i].y * sy)
            }
            canvas.drawPath(path, paint)
        }
    }
    return bmp
}
