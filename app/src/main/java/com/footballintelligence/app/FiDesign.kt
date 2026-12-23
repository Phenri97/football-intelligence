package com.footballintelligence.app

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Shared visual language for Football Intelligence.
 * Keep tokens centralized so screens evolve as one product instead of isolated cards.
 */
internal object FiDesign {
    val background = Color(0xFF0B1510)
    val surface = Color(0xFF17251D)
    val surfaceElevated = Color(0xFF22352A)
    val primary = Color(0xFF55D98A)
    val primaryContainer = Color(0xFF19452D)
    val accent = Color(0xFFFFD27A)
    val textSecondary = Color(0xFFB5C5BA)
    val outline = Color(0xFF3A5545)
    val success = Color(0xFF73D99B)
    val warning = Color(0xFFFFC66D)
    val danger = Color(0xFFFF927F)

    private fun mix(base: Color, tint: Color, amount: Float): Color = Color(
        red = base.red * (1f - amount) + tint.red * amount,
        green = base.green * (1f - amount) + tint.green * amount,
        blue = base.blue * (1f - amount) + tint.blue * amount,
        alpha = 1f
    )

    private fun luminance(color: Color): Float =
        color.red * 0.2126f + color.green * 0.7152f + color.blue * 0.0722f

    fun colorSchemeFor(clubPrimary: Color, clubSecondary: Color): ColorScheme {
        val primary = clubPrimary
        val onPrimary = if (luminance(primary) > 0.48f) Color(0xFF101510) else Color.White
        val background = mix(Color(0xFF0B1118), primary, 0.13f)
        val surface = mix(Color(0xFF121A22), primary, 0.18f)
        val surfaceElevated = mix(Color(0xFF1B2630), primary, 0.22f)
        val primaryContainer = mix(Color(0xFF17251D), primary, 0.52f)
        return darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFFF3F7F3),
            secondary = clubSecondary,
            onSecondary = if (luminance(clubSecondary) > 0.48f) Color(0xFF101510) else Color.White,
            tertiary = Color(0xFF9BC7FF),
            background = background,
            onBackground = Color(0xFFF3F7F3),
            surface = surface,
            onSurface = Color(0xFFF3F7F3),
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = mix(textSecondary, Color.White, 0.12f),
            outline = mix(outline, primary, 0.28f),
            outlineVariant = mix(Color(0xFF2B4033), primary, 0.22f),
            error = danger,
            onError = Color(0xFF3B0802)
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(26.dp)
    )

    val typography = Typography(
        headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
    )
}
