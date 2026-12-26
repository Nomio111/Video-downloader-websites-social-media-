package com.example.videodownloader.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Shared kawaii rounded gradient header matching `MainTopHeader`'s visual DNA
 * across Music, Cinema, and Books tabs.
 */
@Composable
fun KawaiiSectionHeader(
  title: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val colors = MaterialTheme.colorScheme
  val isDarkSurface = colors.surface.luminance() < 0.4f
  val headerShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
  val headerGradient =
    remember(colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer, isDarkSurface) {
      Brush.linearGradient(
        colors =
          listOf(
            colors.primaryContainer,
            colors.secondaryContainer,
            colors.tertiaryContainer.copy(alpha = if (isDarkSurface) 0.55f else 0.72f),
          ),
        start = Offset(0f, 0f),
        end = Offset(900f, 220f),
      )
    }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(headerShape)
        .background(headerGradient)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = colors.surface.copy(alpha = if (isDarkSurface) 0.34f else 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.size(38.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onPrimaryContainer,
            modifier = Modifier.size(21.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = colors.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        color = colors.surface.copy(alpha = if (isDarkSurface) 0.30f else 0.55f),
        shape = RoundedCornerShape(20.dp),
      ) {
        CompositionLocalProvider(LocalContentColor provides colors.onPrimaryContainer) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.padding(horizontal = 2.dp),
            content = actions,
          )
        }
      }
    }
  }
}
