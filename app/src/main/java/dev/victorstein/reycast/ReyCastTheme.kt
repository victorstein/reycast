package dev.victorstein.reycast

import android.content.Context
import android.graphics.Typeface

/** Omarchy's Catppuccin (Mocha). Mirrored in res/values/colors.xml, since XML drawables can't read these. */
internal object ReyCastColors {
    const val BASE = 0xFF1E1E2E.toInt()
    const val TEXT = 0xFFCDD6F4.toInt()
    const val OVERLAY0 = 0xFF6C7086.toInt()
    const val SURFACE0 = 0xFF313244.toInt()
    const val BLUE = 0xFF89B4FA.toInt()
    const val YELLOW = 0xFFF9E2AF.toInt()
    const val MAUVE = 0xFFCBA6F7.toInt()
    const val LAVENDER = 0xFFB4BEFE.toInt()
    const val SURFACE1 = 0xFF45475A.toInt()
    const val GREEN = 0xFFA6E3A1.toInt()
    const val RED = 0xFFF38BA8.toInt()
    const val PEACH = 0xFFFAB387.toInt()
    const val SAPPHIRE = 0xFF74C7EC.toInt()
    const val SKY = 0xFF89DCEB.toInt()
    const val CARD_FILL = 0xDB1E1E2E.toInt()
    /** The launcher's and notices' translucent fill; mirrors ctp_base_translucent in colors.xml. */
    const val PANEL_FILL = 0xCC1E1E2E.toInt()
    const val FILL = BASE

    // Ends where it starts, so the sweep has no seam as it turns.
    val BORDER = intArrayOf(BLUE, MAUVE, LAVENDER, BLUE)
}

internal object ReyCastFont {
    private var typeface: Typeface? = null

    fun get(context: Context): Typeface =
        typeface ?: context.resources.getFont(R.font.jetbrains_mono_nerd).also { typeface = it }
}
