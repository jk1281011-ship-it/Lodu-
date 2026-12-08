package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RoyalDarkColorScheme = darkColorScheme(
  primary = RoyalGold,
  onPrimary = RoyalIndigoDark,
  primaryContainer = RoyalIndigoElevated,
  onPrimaryContainer = RoyalGold,
  secondary = LudoBlue,
  onSecondary = CreamWhite,
  secondaryContainer = RoyalIndigoCard,
  onSecondaryContainer = CreamWhite,
  tertiary = LudoGreen,
  onTertiary = CreamWhite,
  background = RoyalIndigoDark,
  onBackground = CreamWhite,
  surface = RoyalIndigoSurface,
  onSurface = CreamWhite,
  surfaceVariant = RoyalIndigoCard,
  onSurfaceVariant = SoftLavender,
  outline = Color(0xFF4A3C8C),
  error = DangerCoral,
  onError = CreamWhite,
)

private val RoyalLightColorScheme = lightColorScheme(
  primary = RoyalIndigoElevated,
  onPrimary = CreamWhite,
  primaryContainer = Color(0xFFEDE7F6),
  onPrimaryContainer = RoyalIndigoDark,
  secondary = LudoBlue,
  onSecondary = CreamWhite,
  background = Color(0xFFF6F4FC),
  onBackground = RoyalIndigoDark,
  surface = CreamWhite,
  onSurface = RoyalIndigoDark,
  surfaceVariant = Color(0xFFEBE6F7),
  onSurfaceVariant = Color(0xFF4B3F72),
  outline = Color(0xFFBDB3DE),
  error = DangerCoral,
  onError = CreamWhite,
)

val LudoShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun LudoRoyaleTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) RoyalDarkColorScheme else RoyalLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = LudoTypography,
    shapes = LudoShapes,
    content = content,
  )
}
