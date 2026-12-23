package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.apps.AppIconCache
import com.example.data.apps.CompatibilityStatus
import com.example.ui.theme.LocalFloatHubColors

@Composable
fun RealAppIcon(
    packageName: String,
    appLabel: String,
    iconCache: AppIconCache,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    circular: Boolean = false,
) {
    var bitmap by remember(packageName) {
        mutableStateOf<ImageBitmap?>(iconCache.getCached(packageName)?.asImageBitmap())
    }

    LaunchedEffect(packageName) {
        if (bitmap == null) {
            bitmap = iconCache.loadIcon(packageName, 144)?.asImageBitmap()
        }
    }

    val shape = if (circular) CircleShape else RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = stringResource(R.string.cd_app_icon, appLabel),
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        } else {
            val initial = appLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    dotColor: Color,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .liquidGlass(
                shape = RoundedCornerShape(50),
                accentTint = dotColor,
                borderWidth = 0.9.dp,
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CompatibilityBadge(
    status: CompatibilityStatus,
    modifier: Modifier = Modifier,
) {
    val sem = LocalFloatHubColors.current
    val (dot, bg, fg) = when (status) {
        CompatibilityStatus.FREEFORM_READY -> Triple(sem.ready, sem.readyContainer, sem.ready)
        CompatibilityStatus.RESIZABLE_OS_LIMITED -> Triple(sem.warning, sem.warningContainer, sem.warning)
        CompatibilityStatus.NON_RESIZABLE -> Triple(sem.danger, sem.dangerContainer, sem.danger)
        CompatibilityStatus.UNKNOWN -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    StatusPill(
        text = status.label,
        dotColor = dot,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier,
    )
}
