package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// NeoRadio Pro DSP Car Stereo Hardware Palette
object NeoColors {
    val ObsidianBg = Color(0xFF08090B)
    val ChassisTop = Color(0xFF1E2129)
    val ChassisMid = Color(0xFF121419)
    val ChassisBottom = Color(0xFF0A0B0E)
    val HudBarBg = Color(0xFF0B0D13)
    val SteelBorder = Color(0xFF2D3445)
    val GunmetalBorder = Color(0xFF475569)
    val ButtonTop = Color(0xFF2B3242)
    val ButtonBottom = Color(0xFF161A24)

    val VfdBezel = Color(0xFF000000)
    val VfdGlass = Color(0xFF020904)
    val VfdBorder = Color(0xFF064E3B)
    val VfdPhosphor = Color(0xFF00FF66)
    val VfdBright = Color(0xFF39FF14)
    val VfdDim = Color(0xFF10B981)

    val EmeraldPlay = Color(0xFF10B981)
    val EmeraldDark = Color(0xFF047857)
    val EmeraldLight = Color(0xFF34D399)

    val LiveCyan = Color(0xFF38BDF8)
    val CueAmber = Color(0xFFF59E0B)
    val LockGold = Color(0xFFFACC15)
    val CrimsonRed = Color(0xFFEF4444)
    val CrimsonDark = Color(0xFF7F1D1D)
    val ElectricViolet = Color(0xFFA855F7)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

val ObsidianBg = NeoColors.ObsidianBg
val PanelDark = NeoColors.HudBarBg
val PanelMid = NeoColors.SteelBorder
val PanelLight = NeoColors.ChassisMid
val NeonBorder = NeoColors.GunmetalBorder
val CyanAccent = NeoColors.LiveCyan
val MintAccent = NeoColors.VfdPhosphor
val PurpleAccent = NeoColors.ElectricViolet
val HotMagenta = Color(0xFFEC4899)
val WarningAmber = NeoColors.CueAmber
val TextPrimary = NeoColors.TextPrimary
val TextDim = NeoColors.TextSecondary

val OrbitronFont = FontFamily(
    Font(R.font.orbitron, FontWeight.Normal),
    Font(R.font.orbitron, FontWeight.Bold)
)

val JetBrainsMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val SpaceGroteskFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

private val NeoRadioDarkColorScheme = darkColorScheme(
    primary = NeoColors.EmeraldPlay,
    onPrimary = Color(0xFF021A11),
    primaryContainer = NeoColors.VfdBorder,
    onPrimaryContainer = NeoColors.VfdPhosphor,
    secondary = NeoColors.LiveCyan,
    onSecondary = Color(0xFF021622),
    secondaryContainer = Color(0xFF0C2D48),
    onSecondaryContainer = NeoColors.LiveCyan,
    tertiary = NeoColors.CueAmber,
    onTertiary = Color(0xFF211300),
    background = NeoColors.ObsidianBg,
    onBackground = NeoColors.TextPrimary,
    surface = NeoColors.ChassisMid,
    onSurface = NeoColors.TextPrimary,
    surfaceVariant = NeoColors.ChassisTop,
    onSurfaceVariant = NeoColors.TextSecondary,
    outline = NeoColors.SteelBorder,
    error = NeoColors.CrimsonRed,
    onError = Color.White
)

val NeoRadioTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = OrbitronFont,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = 2.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OrbitronFont,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 1.5.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        letterSpacing = 0.6.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun NeoRadioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NeoRadioDarkColorScheme,
        typography = NeoRadioTypography,
        content = content
    )
}
