package com.example.videodownloader.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.videodownloader.R

val NunitoFontFamily =
  FontFamily(
    Font(R.font.nunito_regular, weight = FontWeight.Normal),
    Font(R.font.nunito_medium, weight = FontWeight.Medium),
    Font(R.font.nunito_semibold, weight = FontWeight.SemiBold),
    Font(R.font.nunito_bold, weight = FontWeight.Bold),
  )

private val BaseTypography = Typography()

val Typography =
  Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = NunitoFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = NunitoFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = NunitoFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = NunitoFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = NunitoFontFamily),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = NunitoFontFamily),
    titleLarge =
      TextStyle(
        fontFamily = NunitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = NunitoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
      ),
    titleSmall =
      TextStyle(
        fontFamily = NunitoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = NunitoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.15.sp,
      ),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = NunitoFontFamily),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = NunitoFontFamily),
    labelLarge =
      TextStyle(
        fontFamily = NunitoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
      ),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = NunitoFontFamily, fontWeight = FontWeight.Medium),
    labelSmall =
      TextStyle(
        fontFamily = NunitoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
      ),
  )
