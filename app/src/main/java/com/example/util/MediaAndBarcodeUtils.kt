package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.example.MainActivity
import com.example.R
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.StockStatus
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object MediaAndBarcodeUtils {

    private const val MAX_PHOTO_DIMENSION = 240
    private const val MAX_BASE64_LENGTH = 110_000

    suspend fun encodeUriToCompressedBase64(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                var sampleSize = 1
                val maxTarget = MAX_PHOTO_DIMENSION * 2
                while ((bounds.outWidth / sampleSize) > maxTarget || (bounds.outHeight / sampleSize) > maxTarget) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val original = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext null
                try {
                    encodeBitmapToCompressedBase64(original)
                } finally {
                    original.recycle()
                }
            } catch (_: Exception) {
                null
            }
        }

    fun encodeBitmapToCompressedBase64(bitmap: Bitmap): String? {
        var resized: Bitmap? = null
        return try {
            val width = bitmap.width.coerceAtLeast(1)
            val height = bitmap.height.coerceAtLeast(1)
            val scale = minOf(
                MAX_PHOTO_DIMENSION.toFloat() / width.toFloat(),
                MAX_PHOTO_DIMENSION.toFloat() / height.toFloat(),
                1f
            )
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            val targetBitmap = if (targetW != width || targetH != height) {
                bitmap.scale(targetW, targetH).also { resized = it }
            } else {
                bitmap
            }

            var quality = 72
            var encoded = ""
            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= MAX_BASE64_LENGTH) {
                    return encoded
                }
                quality -= 12
            }
            encoded.takeIf { it.length <= MAX_BASE64_LENGTH }
        } catch (_: Exception) {
            null
        } finally {
            val scaled = resized
            if (scaled != null && scaled !== bitmap) {
                scaled.recycle()
            }
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            bmp.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 256): Bitmap? {
        return generateMatrixBitmap(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    }

    fun generateBarcodeBitmap(content: String, widthPx: Int = 360, heightPx: Int = 100): Bitmap? {
        val safeContent = content.trim().ifBlank { "TINTASTOK" }
        return generateMatrixBitmap(safeContent, BarcodeFormat.CODE_128, widthPx, heightPx)
            ?: generateMatrixBitmap(safeContent, BarcodeFormat.QR_CODE, heightPx, heightPx)
    }

    private fun generateMatrixBitmap(
        content: String,
        format: BarcodeFormat,
        width: Int,
        height: Int
    ): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val matrix = MultiFormatWriter().encode(content.trim(), format, width, height)
            val bmp = createBitmap(width, height)
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
                }
            }
            bmp.setPixels(pixels, 0, width, 0, 0, width, height)
            bmp
        } catch (_: Exception) {
            null
        }
    }
}

object NetworkConnectivityObserver {

    fun isCurrentlyOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeOnline(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        trySend(isCurrentlyOnline(context))

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isCurrentlyOnline(context))
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }

        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            trySend(isCurrentlyOnline(context))
        }

        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }
}

object LowStockNotifier {

    private const val CHANNEL_ID = "low_stock_alerts"
    private const val NOTIFICATION_ID = 4102

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notifyIfNeeded(context: Context, inks: List<InkCartridge>) {
        if (!hasNotificationPermission(context)) return
        val alerts = inks.filter { InkCalculator.stockStatus(it) != StockStatus.TERSEDIA }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Peringatan Stok Tinta Menipis",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifikasi otomatis saat stok tinta printer hampir habis atau kosong."
            }
            manager.createNotificationChannel(channel)
        }

        if (alerts.isEmpty()) {
            manager.cancel(NOTIFICATION_ID)
            return
        }

        val emptyCount = alerts.count { InkCalculator.stockStatus(it) == StockStatus.HABIS }
        val lowCount = alerts.count { InkCalculator.stockStatus(it) == StockStatus.MENIPIS }

        val title = when {
            emptyCount > 0 && lowCount > 0 -> "$emptyCount Tinta Habis & $lowCount Menipis"
            emptyCount > 0 -> "$emptyCount Tinta Printer Habis!"
            else -> "$lowCount Tinta Printer Menipis"
        }

        val detailLines = alerts.take(4).joinToString("\n") { ink ->
            val st = InkCalculator.stockStatus(ink).label.uppercase()
            val rack = ink.rackLocation.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
            "• ${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode}) — ${ink.stockBottles} btl [$st]$rack"
        } + if (alerts.size > 4) "\n+${alerts.size - 4} item lainnya" else ""

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tintastok)
            .setContentTitle(title)
            .setContentText("Segera cek Daftar Belanja & Pengadaan di TintaStok.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailLines))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }
}
