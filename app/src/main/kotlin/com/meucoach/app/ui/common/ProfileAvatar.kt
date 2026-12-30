package com.meucoach.app.ui.common

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meucoach.app.profile.ProfilePhotoSampling
import com.meucoach.core.designsystem.theme.McTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil

/**
 * Profile picture with a graceful fallback: initial of the name, then "M".
 * Shared by the home header, profile screen and onboarding preview.
 *
 * The bitmap is decoded off the main thread, downscaled to the displayed size.
 * New saves use a unique path per photo, so the path key alone invalidates the
 * preview when the photo changes.
 */
@Composable
fun ProfileAvatar(
    name: String?,
    avatarPath: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    contentDescription: String? = "Foto de perfil",
) {
    val colors = McTheme.colors
    val density = LocalDensity.current
    val targetPx = remember(size, density.density) {
        ceil(size.value * density.density).toInt().coerceAtLeast(1)
    }
    val bitmap by produceState<Bitmap?>(null, avatarPath, targetPx) {
        value = if (avatarPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { ProfilePhotoSampling.decodeFile(avatarPath, targetPx) }
        }
    }
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.borderSubtle, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = name?.trim()?.take(1)?.ifBlank { "M" }?.uppercase(Locale.forLanguageTag("pt-BR"))
                    ?: "M",
                style = MaterialTheme.typography.titleLarge,
                color = colors.accentText,
            )
        }
    }
}
