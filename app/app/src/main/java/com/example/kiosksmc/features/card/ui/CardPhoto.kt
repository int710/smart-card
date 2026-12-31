package com.example.kiosksmc.features.card.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

@Composable
internal fun CardPhoto(
    encoded: String?,
    modifier: Modifier,
    fallback: @Composable () -> Unit = {},
) {
    val image = remember(encoded) {
        if (encoded.isNullOrBlank() || encoded.length > 5464) return@remember null
        val bytes = try {
            Base64.decode(encoded, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            return@remember null
        }
        // Older cards may contain images that predate the server's upload checks.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..512 || bounds.outHeight !in 1..512) return@remember null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
    if (image == null) fallback()
    else Image(image, "Ảnh chủ thẻ", modifier, contentScale = ContentScale.Crop)
}
