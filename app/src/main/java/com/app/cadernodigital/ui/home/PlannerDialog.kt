package com.app.cadernodigital.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.core.template.PlannerGen
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** Escolher o planejador com datas reais: tipo, mês/ano e o primeiro dia da semana. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerDialog(busy: Boolean, onCreate: (PlannerGen.Spec) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val today = remember { java.time.LocalDate.now() }
    var kind by remember { mutableStateOf(PlannerGen.Kind.MENSAL) }
    var year by remember { mutableIntStateOf(today.year) }
    var month by remember { mutableIntStateOf(today.monthValue) }
    var monday by remember { mutableStateOf(true) }
    var withDays by remember { mutableStateOf(false) }
    val yearOnly = kind == PlannerGen.Kind.ANUAL || kind == PlannerGen.Kind.COMPLETO
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = palette.menuBg.toComposeColor(),
        title = { Text(stringResource(R.string.planner_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        PlannerGen.Kind.ANUAL to R.string.planner_yearly, PlannerGen.Kind.MENSAL to R.string.planner_monthly,
                        PlannerGen.Kind.SEMANAL to R.string.planner_weekly, PlannerGen.Kind.DIARIO to R.string.planner_daily,
                        PlannerGen.Kind.COMPLETO to R.string.org_planner_complete,
                    ).forEach { (k, res) -> Pill(stringResource(res), kind == k) { kind = k } }
                }
                // Mês e ano (o anual só usa o ano).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Arrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft) {
                        if (yearOnly) year-- else if (month == 1) { month = 12; year-- } else month--
                    }
                    Text(
                        if (yearOnly) "$year" else "${PlannerGen.monthName(month)} $year",
                        color = palette.text.toComposeColor(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Arrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight) {
                        if (yearOnly) year++ else if (month == 12) { month = 1; year++ } else month++
                    }
                }
                Text(stringResource(R.string.planner_week_start), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(stringResource(R.string.planner_monday), monday) { monday = true }
                    Pill(stringResource(R.string.planner_sunday), !monday) { monday = false }
                }
                // O completo: capa, índice clicável, meses, semanas e (opcional) dias, com abas laterais.
                if (kind == PlannerGen.Kind.COMPLETO) {
                    Text(stringResource(R.string.org_planner_complete_hint), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(R.string.org_planner_no_days), !withDays) { withDays = false }
                        Pill(stringResource(R.string.org_planner_with_days), withDays) { withDays = true }
                    }
                }
                Text(stringResource(R.string.planner_hint), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { onCreate(PlannerGen.Spec(kind, year, month, monday, withDays && kind == PlannerGen.Kind.COMPLETO)) }) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(stringResource(R.string.planner_create))
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.clip(CircleShape).background(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor())
            .border(1.dp, if (on) palette.text.toComposeColor() else palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    ) { Text(label, color = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor(), fontSize = 14.sp) }
}

@Composable
private fun Arrow(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(palette.surface.toComposeColor()).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = palette.text.toComposeColor()) }
}
