package com.app.cadernodigital.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.shapes.FillStyle

@StringRes
internal fun fillStyleLabel(s: FillStyle): Int = when (s) {
    FillStyle.SOLID -> R.string.fill_style_solid
    FillStyle.GRADIENT -> R.string.fill_style_gradient
    FillStyle.RADIAL -> R.string.fill_style_radial
    FillStyle.HATCH -> R.string.fill_style_hatch
    FillStyle.CROSS -> R.string.fill_style_cross
    FillStyle.DOTS -> R.string.fill_style_dots
    FillStyle.GRID -> R.string.fill_style_grid
}

/** A escolha do jeito de preencher uma forma: liso, degradês e padrões, em pílulas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FillStyleRow(selected: FillStyle, onPick: (FillStyle) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        StyleCaption(stringResource(R.string.fill_style_caption))
        FlowRow(
            Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (s in FillStyle.entries) ModeChip(stringResource(fillStyleLabel(s)), selected = s == selected) { onPick(s) }
        }
    }
}
