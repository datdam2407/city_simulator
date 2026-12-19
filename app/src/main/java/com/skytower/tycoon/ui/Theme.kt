package com.skytower.tycoon.ui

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
import com.skytower.tycoon.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/** Bundled retro pixel display font + crisp geometric body font (Vietnamese-ready). */
val PixelFontFamily = FontFamily(
    Font(R.font.silkscreen, FontWeight.Normal),
    Font(R.font.silkscreen, FontWeight.Bold),
)

val HudFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold),
)

/** Pixel Skyscraper Tycoon palette extracted from the reference design screens. */
object TowerColors {
    val NavyDeep = Color(0xFF141D36)
    val NavyCard = Color(0xFF1B2744)
    val NavyPanel = Color(0xFF233256)
    val NavyElevated = Color(0xFF2B3E6B)
    val NavyBorder = Color(0xFF3A4E7C)
    val Gold = Color(0xFFFFD54A)
    val GoldAmber = Color(0xFFF5A623)
    val GoldDark = Color(0xFFC68400)
    val GemEmerald = Color(0xFF2EE68A)
    val GemCyan = Color(0xFF29D3FF)
    val Green = Color(0xFF37D66E)
    val GreenDark = Color(0xFF1A9648)
    val GreenShadow = Color(0xFF126E34)
    val ActiveBlue = Color(0xFF288CF0)
    val ActiveBlueLight = Color(0xFF56B4FF)
    val PurpleUpgrade = Color(0xFF7B4DFF)
    val PurpleUpgradeShadow = Color(0xFF5328CC)
    val PurpleBasement = Color(0xFFB87BFF)
    val RedAlert = Color(0xFFEB4450)
    val RedShadow = Color(0xFFA8222C)
    val CreamCard = Color(0xFFF7F8FC)
    val CreamSubtle = Color(0xFFE3E9F5)
    val DarkInk = Color(0xFF182238)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFFA8B7D8)
    val LockedGray = Color(0xFF475577)
}

private val SkyTowerTypography = Typography(
    displayLarge = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp),
    headlineMedium = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleLarge = TextStyle(fontFamily = HudFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = HudFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    bodyLarge = TextStyle(fontFamily = HudFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp),
    bodyMedium = TextStyle(fontFamily = HudFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = HudFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = HudFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp),
)

private val SkyTowerColorScheme = darkColorScheme(
    primary = TowerColors.Gold,
    onPrimary = TowerColors.NavyDeep,
    secondary = TowerColors.GemEmerald,
    background = TowerColors.NavyDeep,
    surface = TowerColors.NavyCard,
    onBackground = TowerColors.TextPrimary,
    onSurface = TowerColors.TextPrimary,
    error = TowerColors.RedAlert,
)

@Composable
fun SkyTowerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SkyTowerColorScheme,
        typography = SkyTowerTypography,
        content = content,
    )
}

/** Formats large coin values cleanly: 500, 4.17K, 42.3K, 1.2M. */
fun formatCompactNumber(value: Double): String {
    val neg = value < 0
    val absVal = abs(value)
    val str = when {
        absVal >= 1_000_000_000.0 -> String.format(Locale.US, "%.2fB", absVal / 1_000_000_000.0).trimTrailingZeros()
        absVal >= 1_000_000.0 -> String.format(Locale.US, "%.2fM", absVal / 1_000_000.0).trimTrailingZeros()
        absVal >= 1_000.0 -> String.format(Locale.US, "%.2fK", absVal / 1_000.0).trimTrailingZeros()
        else -> absVal.toLong().toString()
    }
    return if (neg) "-$str" else str
}

private fun String.trimTrailingZeros(): String {
    if (!contains('.')) return this
    val suffix = last()
    val num = dropLast(1).trimEnd('0').trimEnd('.')
    return "$num$suffix"
}

fun formatDuration(seconds: Double): String {
    val total = ceil(seconds).toLong().coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 && s > 0 -> "${m}m ${s}s"
        m > 0 -> "${m}m"
        else -> "${s}s"
    }
}

fun formatMmSs(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val m = safe / 60
    val s = safe % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
