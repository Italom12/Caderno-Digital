package com.app.cadernodigital.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import com.app.cadernodigital.settings.CornerStyle

/** Material's shape roles, every radius scaled by [style]. Paper and hairlines keep literal corners. */
fun uiShapes(style: CornerStyle): Shapes {
    val k = style.scale
    return Shapes(
        // Visual do Caderno Digital: cantos generosos, como nos cartões da tela inicial.
        extraSmall = RoundedCornerShape((10 * k).dp),
        small = RoundedCornerShape((14 * k).dp),
        medium = RoundedCornerShape((18 * k).dp),
        large = RoundedCornerShape((24 * k).dp),
        extraLarge = RoundedCornerShape((32 * k).dp),
    )
}
