package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.components.SnapshotImage

@Composable
internal fun TabPreviewCard(tab: Tab, isActive: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(colors.surfaceContainerLowest)
            .then(if (isActive) Modifier.border(2.dp, colors.primary, shape) else Modifier.border(1.dp, colors.outlineVariant, shape)),
    ) {
        SnapshotImage(
            path = tab.snapshotPath.takeUnless { tab.isHomeTab },
            contentDescription = tab.title,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Public, null, tint = colors.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun FolderPreviewCard(color: Int, count: Int) {
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.fillMaxSize().clip(shape).background(Color(color).copy(alpha = 0.35f)).border(1.dp, Color(color), shape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(24.dp).background(Color(color), CircleShape), contentAlignment = Alignment.Center) {
            Text(count.toString(), color = Color.White, fontSize = 12.sp, maxLines = 1)
        }
    }
}
