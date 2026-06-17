package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val ZombieColorScheme = lightColorScheme(
    primary = ToxicGreen,
    secondary = BrainPink,
    tertiary = SlimeGold,
    background = DarkCrypt,
    surface = GraveyardSurface,
    onPrimary = DarkCrypt,
    onSecondary = DarkCrypt,
    onBackground = TextLight,
    onSurface = TextLight,
    error = WarningRed
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false, // Always enforce our custom zany cartoon colors
  content: @Composable () -> Unit,
) {
  val colorScheme = ZombieColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
