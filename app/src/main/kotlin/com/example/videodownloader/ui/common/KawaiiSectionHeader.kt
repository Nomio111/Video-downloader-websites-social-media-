package com.example.videodownloader.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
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
import androidx.compose.ui.unit.sp

/** Shared height for the content row of every top header across the app. */
val KAWAII_HEADER_ROW_HEIGHT = 68.dp

/**
 * Shared kawaii rounded gradient header matching `MainTopHeader`'s exact height (68.dp),
 * border, frosted action capsule, and icon scale across Music, Cinema, Books, and Book Reader.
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
        end = Offset(900f, 260f),
      )
    }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = headerShape,
    color = Color.Transparent,
    tonalElevation = 0.dp,
    shadowElevation = if (isDarkSurface) 2.dp else 3.dp,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(headerShape)
          .background(headerGradient)
          .border(
            width = 1.dp,
            brush =
              Brush.horizontalGradient(
                listOf(
                  colors.outlineVariant.copy(alpha = 0.20f),
                  colors.primary.copy(alpha = 0.24f),
                  colors.outlineVariant.copy(alpha = 0.20f),
                ),
              ),
            shape = headerShape,
          )
          .statusBarsPadding(),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(KAWAII_HEADER_ROW_HEIGHT)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = colors.surface.copy(alpha = if (isDarkSurface) 0.36f else 0.65f),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.22f)),
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = colors.onPrimaryContainer,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 23.sp),
          fontWeight = FontWeight.Bold,
          color = colors.onPrimaryContainer,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          color = colors.surface.copy(alpha = if (isDarkSurface) 0.40f else 0.56f),
          shape = RoundedCornerShape(24.dp),
          border =
            BorderStroke(
              width = 1.dp,
              color = colors.onPrimaryContainer.copy(alpha = 0.10f),
            ),
        ) {
          CompositionLocalProvider(
            LocalContentColor provides colors.onPrimaryContainer,
            LocalMinimumInteractiveComponentSize provides 0.dp,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(0.dp),
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
              content = actions,
            )
          }
        }
      }
    }
  }
}
