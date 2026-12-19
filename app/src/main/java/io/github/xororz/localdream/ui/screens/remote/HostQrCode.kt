package io.github.xororz.localdream.ui.screens.remote

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.github.xororz.localdream.R
import io.github.xororz.localdream.remote.RemoteProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Address string shown on the host cards; the controller needs the port too. */
internal fun hostQrPayload(address: String, port: Int = RemoteProtocol.CONTROL_PORT): String = "${address.trim()}:$port"

/** One scannable payload per reachable host address, preserving interface order. */
internal fun hostQrPayloads(
    addresses: List<String>,
    port: Int = RemoteProtocol.CONTROL_PORT,
): List<String> = addresses.map { hostQrPayload(it, port) }

/**
 * Encodes [text] as a black-on-white QR matrix with a one-module quiet zone.
 * Returns null for blank input or encoding failures so the dialog can show an
 * error placeholder instead of crashing.
 */
internal fun encodeQrMatrix(text: String, size: Int = 512): BitMatrix? {
    if (text.isBlank() || size <= 0) return null
    return runCatching {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
        )
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    }.getOrNull()
}

private fun BitMatrix.toQrBitmap(): Bitmap {
    val width = width
    val height = height
    val pixels = IntArray(width * height)
    val black = android.graphics.Color.BLACK
    val white = android.graphics.Color.WHITE
    var index = 0
    for (y in 0 until height) {
        for (x in 0 until width) {
            pixels[index++] = if (this[x, y]) black else white
        }
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
}

/**
 * Shows a QR code for each reachable host address (switchable when there are
 * several interfaces). Scanning the code yields `address:port`, which the
 * controller form accepts directly.
 */
@Composable
internal fun HostQrCodeDialog(
    addresses: List<String>,
    onDismiss: () -> Unit,
) {
    val payloads = remember(addresses) { hostQrPayloads(addresses) }
    var selectedIndex by remember(payloads) { mutableIntStateOf(0) }
    val payload = payloads.getOrNull(selectedIndex.coerceIn(payloads.indices)) ?: ""
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = payload) {
        value = withContext(Dispatchers.Default) {
            encodeQrMatrix(payload)?.toQrBitmap()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remote_qr_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (payloads.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        addresses.forEachIndexed { index, address ->
                            FilterChip(
                                selected = index == selectedIndex,
                                onClick = { selectedIndex = index },
                                label = { Text(address) },
                            )
                        }
                    }
                }
                val currentBitmap = bitmap
                if (currentBitmap != null) {
                    Image(
                        bitmap = currentBitmap.asImageBitmap(),
                        contentDescription = payload,
                        modifier = Modifier.size(240.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.remote_qr_encode_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
                Text(
                    text = payload,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.remote_qr_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.remote_qr_close))
            }
        },
    )
}
