package de.hanseat.core.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import de.hanseat.core.ui.R

/**
 * §2.17: "Fonts DM Sans / DM Mono, bundled offline." Bundled under `res/font` (OFL-licensed, via
 * Google Fonts) so the app never needs network access to render its own UI — consistent with
 * this app's "all data stays on the device" promise (§1.2).
 */
val DmSansFontFamily = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.dm_sans_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.dm_sans_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.dm_sans_bold, FontWeight.Bold, FontStyle.Normal),
)

/** For numeric/tabular contexts (invoice numbers, amounts, IBANs) where fixed-width digits help. */
val DmMonoFontFamily = FontFamily(
    Font(R.font.dm_mono_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.dm_mono_medium, FontWeight.Medium, FontStyle.Normal),
)

/** §2.17: the "Besonders gut lesbar" font option — Atkinson Hyperlegible, for the whole app (never PDFs). */
val AtkinsonHyperlegibleFontFamily = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.atkinson_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.atkinson_bold, FontWeight.Bold, FontStyle.Normal),
)
