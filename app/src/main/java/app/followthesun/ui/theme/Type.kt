@file:OptIn(ExperimentalTextApi::class)

package app.followthesun.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.followthesun.R

/**
 * Archivo (Google Fonts), the only typeface in the design — weights 400/600/800
 * used for both headings and body. Bundled as a single variable font; each
 * entry below pins one weight via the `wght` axis.
 */
val Archivo = FontFamily(
    Font(
        R.font.archivo,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        R.font.archivo,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        R.font.archivo,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800))
    )
)
