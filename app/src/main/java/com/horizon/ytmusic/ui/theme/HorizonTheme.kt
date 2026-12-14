package com.horizon.ytmusic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val HorizonIndigo = Color(0xFF1E1B4B)
val HorizonSlate = Color(0xFF0F172A)
val HorizonTealDeep = Color(0xFF042F2E)
val HorizonNight = Color(0xFF090D1C)
val HorizonCard = Color(0x14FFFFFF)
val HorizonBorder = Color(0x285EEAD4)

val AuroraTeal = Color(0xFF2DD4BF)
val AuroraSky = Color(0xFF38BDF8)
val AuroraViolet = Color(0xFFA855F7)

val TextPrimary = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)

private val HorizonDarkColors = darkColorScheme(
    primary = AuroraSky,
    onPrimary = Color(0xFF06131F),
    secondary = AuroraTeal,
    onSecondary = Color(0xFF042F2E),
    tertiary = AuroraViolet,
    background = HorizonSlate,
    onBackground = TextPrimary,
    surface = HorizonNight,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF162033),
    onSurfaceVariant = TextMuted,
    outline = HorizonBorder,
)

@Composable
fun HorizonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HorizonDarkColors,
        content = content,
    )
}
