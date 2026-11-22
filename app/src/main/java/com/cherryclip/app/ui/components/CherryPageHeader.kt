package com.cherryclip.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cherryclip.app.ui.theme.CherryDimens
import com.cherryclip.app.ui.theme.CherryShapes
import com.cherryclip.app.ui.theme.CherryTheme

/** Shared neutral page chrome. A single green control identifies the primary action. */
@Composable
internal fun CherryPageHeader(
    title: String,
    badge: String? = null,
    brandMark: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val palette = CherryTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (brandMark) CherryBrandMark(size = 26.dp)
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp, lineHeight = 34.sp),
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() }
            )
            if (badge != null) CherryCountPill(text = badge)
        }
        actions()
    }
}

@Composable
internal fun CherryHeaderAction(
    image: ImageVector,
    label: String,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val palette = CherryTheme.palette
    Box(
        modifier = Modifier
            .size(CherryDimens.TouchTargetMin)
            .clip(CherryShapes.Pill)
            .cherryPressFeedback(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(if (primary) palette.primary else palette.secondary, CherryShapes.Pill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = image,
                contentDescription = label,
                tint = if (primary) palette.primaryForeground else palette.foreground,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
