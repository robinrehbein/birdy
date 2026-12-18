package de.robinrehbein.birdy.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import de.robinrehbein.birdy.ui.res.Res
import de.robinrehbein.birdy.ui.res.fredoka_semibold
import de.robinrehbein.birdy.ui.res.lilita_one
import org.jetbrains.compose.resources.Font

/** High-contrast modern arcade palette. */
object BirdyColors {
    val App = Color(0xFF4EC0CA)
    val Ink = Color(0xFF543847)
    val Panel = Color(0xFFFFFBF2)
    val PanelHighlight = Color(0xFFFFFFFF)
    val PanelInset = Color(0xFFECE6D8)
    val Gold = Color(0xFFFFBC00)
    val Green = Color(0xFF5CC828)
    val Orange = Color(0xFFFF6A1A)
    val White = Color(0xFFFFFFFF)
    val Popup = Color(0xFFFFF176)
    val Purple = Color(0xFF835CE5)
    val RareTag = Color(0xFF8F63D6)
    val RealMoney = Color(0xFF2B8FD9)
    val Danger = Color(0xFFE8453C)
    val MissionDone = Color(0xFFD6F4BE)
    val FeverOrange = Color(0xFFFF5A1F)
    val FeverGold = Color(0xFFFFD426)
    val Scrim = Color(0x6622162A)
}

/** Display font (Lilita One 400): headings, score, buttons. */
@Composable
fun displayFont(): FontFamily {
    val f = Font(Res.font.lilita_one)
    return remember(f) { FontFamily(f) }
}

/** Body font (Fredoka 600): descriptions and small print. */
@Composable
fun bodyFont(): FontFamily {
    val f = Font(Res.font.fredoka_semibold)
    return remember(f) { FontFamily(f) }
}
