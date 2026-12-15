package com.harlequinxd.liarah.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Lia {
    val Blush = Color(0xFFFFF3F7)
    val Lavender = Color(0xFFF4ECFF)
    val Rose = Color(0xFFC2457A)       // accent text
    val RoseDeep = Color(0xFF8E2A58)
    val Pink = Color(0xFFF48FB1)
    val Orchid = Color(0xFFC98BE6)
    val PinkSoft = Color(0xFFFDE7F0)
    val PinkLine = Color(0xFFF3D3E2)
    val PinkTrack = Color(0xFFF6DDE8)
    val Plum = Color(0xFF4A2B4A)        // body text
    val PlumSoft = Color(0xFF6E4F6B)    // secondary text
    val LavenderChip = Color(0xFFEFE7F6)
    val Hair = Color(0xFFB9A3E8)
    val HairShade = Color(0xFFA58BDE)
    val Skin = Color(0xFFFFE9E1)
    val Cheek = Color(0xFFF7A8C4)
    val Action = Color(0xFF9B5C93)

    val background = Brush.verticalGradient(listOf(Blush, Lavender))
    val button = Brush.linearGradient(listOf(Pink, Orchid))
    val userBubble = Brush.linearGradient(listOf(Color(0xFFF48FB1), Color(0xFFD98BE0)))

    /** Cursive display face (Dancing Script on most Android builds). */
    val Script = FontFamily.Cursive
}

private val LiaTypography = Typography(
    displaySmall = TextStyle(fontFamily = Lia.Script, fontWeight = FontWeight.Bold, fontSize = 40.sp, color = Lia.Rose),
    headlineSmall = TextStyle(fontFamily = Lia.Script, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Lia.Rose),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Lia.Plum),
    titleSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Lia.PlumSoft),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, color = Lia.Plum),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = Lia.Plum),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, color = Lia.PlumSoft),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp),
)

@Composable
fun LiarahTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Lia.Rose,
            onPrimary = Color.White,
            secondary = Lia.Orchid,
            background = Lia.Blush,
            surface = Color.White,
            onSurface = Lia.Plum,
            onBackground = Lia.Plum,
            surfaceVariant = Lia.PinkSoft,
            outline = Lia.PinkLine,
        ),
        typography = LiaTypography,
        content = content,
    )
}
