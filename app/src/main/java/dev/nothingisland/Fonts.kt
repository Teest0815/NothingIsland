package dev.nothingisland

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/** Doto (SIL Open Font License, siehe licenses/Doto-OFL.txt): Punktmatrix-Schrift für Titel und Zahlen. */
@OptIn(ExperimentalTextApi::class)
internal val DotoFont = FontFamily(
    Font(R.font.doto, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)
