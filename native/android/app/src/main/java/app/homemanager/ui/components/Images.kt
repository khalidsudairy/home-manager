package app.homemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.homemanager.data.model.Asset
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StoredFile
import app.homemanager.sync.FileStore
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import app.homemanager.ui.theme.Tokens
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A stored photo (sample-mode data URL, or a one-hour signed URL from Supabase storage) loaded with
 * Coil. Shows a soft placeholder while loading (port of components/StoredImage.tsx).
 */
@Composable
fun StoredImage(file: StoredFile?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val env = LocalAppEnv.current
    val model by produceState<Any?>(null, file?.path, file?.dataUrl?.length, file?.dataUrl?.takeLast(24)) {
        value = when {
            file?.dataUrl != null -> withContext(Dispatchers.Default) { FileStore.decodeDataUrl(file.dataUrl) }
            file?.path != null -> env.files.url(file)
            else -> null
        }
    }
    if (model == null) {
        Box(modifier.background(HomeTheme.colors.soft))
    } else {
        AsyncImage(model = model, contentDescription = null, modifier = modifier, contentScale = contentScale)
    }
}

/** A staff member's photo, or their initials on their gradient. */
@Composable
fun StaffAvatar(staff: Staff, size: Dp = 46.dp, modifier: Modifier = Modifier) {
    if (FileStore.hasFile(staff.photo)) {
        StoredImage(staff.photo, modifier.size(size).clip(CircleShape))
    } else {
        Avatar(staff.name, staff.hue, size, modifier)
    }
}

/** The soft gradient tile with an icon, used where there is no photo. */
@Composable
fun PhotoTile(icon: androidx.compose.ui.graphics.vector.ImageVector, hue: Int, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(Radius.photo), content: @Composable BoxScope.() -> Unit = {}) {
    val (top, bottom) = Tokens.gradient(hue)
    Box(modifier.clip(shape).background(Brush.linearGradient(listOf(top, bottom))), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(48.dp))
        content()
    }
}

/** An asset's cover photo, or its gradient tile. [content] is drawn on top (badges). */
@Composable
fun AssetCover(asset: Asset, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(Radius.photo), content: @Composable BoxScope.() -> Unit = {}) {
    val cover = asset.photos?.firstOrNull()
    if (cover != null) {
        Box(modifier.clip(shape)) {
            StoredImage(StoredFile(cover.path, cover.dataUrl, cover.mime, cover.size), Modifier.fillMaxSize())
            content()
        }
    } else {
        PhotoTile(assetIcon(asset.type), asset.hue, modifier, shape, content)
    }
}
