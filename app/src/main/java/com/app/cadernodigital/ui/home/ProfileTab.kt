package com.app.cadernodigital.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.settings.Preferences
import com.app.cadernodigital.ui.BackstageView
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor

/** Perfil: o caderno neste aparelho, aparência (tema e modo leitura) e atalhos para configurações, lixeira e sobre. */
@Composable
fun ProfileTab(editor: Editor, data: HomeData?, open: (BackstageView) -> Unit, onBackup: () -> Unit) {
    val palette = LocalPalette.current
    val prefs = remember(editor.prefsVersion) { editor.preferences }
    // Segurança (1) e Tela inicial e bloqueio (2), abertas por cima.
    var extrasOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    if (extrasOpen == 1) com.app.cadernodigital.security.SecurityScreen { extrasOpen = 0 }
    if (extrasOpen == 2) com.app.cadernodigital.homescreen.HomeScreenTools(onClose = { extrasOpen = 0 }, onMessage = { editor.message = it })
    if (extrasOpen == 3) ImportWizard(editor) { extrasOpen = 0 }
    if (extrasOpen == 4) com.app.cadernodigital.ui.unlock.UnlockPdfsScreen { extrasOpen = 0 }
    // Loja (pacotes próprios e editar modelos) e Exportar site.
    if (extrasOpen == 50) com.app.cadernodigital.ui.loja.LojaScreen(editor) { extrasOpen = 0 }
    if (extrasOpen == 51) com.app.cadernodigital.ui.loja.ExportarSiteScreen(editor) { extrasOpen = 0 }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = NAV_SPACE + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(palette.text.toComposeColor()), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AutoStories, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(stringResource(R.string.home_profile_title), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.home_profile_sub, data?.docs?.size ?: 0), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                }
            }
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.home_profile_look), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.colours_neutral_help), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                    ThemeToggleFor(editor, big = true)
                }
                Spacer(Modifier.height(14.dp))
                Segmented(
                    listOf("system" to stringResource(R.string.theme_system), "light" to stringResource(R.string.theme_light), "dark" to stringResource(R.string.theme_dark)),
                    prefs.uiAppearance,
                ) { editor.applyPreferences(editor.preferences.copy(uiAppearance = it)) }
                Spacer(Modifier.height(18.dp))
                Text(stringResource(R.string.reading_mode), color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.reading_mode_help), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Segmented(
                    listOf("off" to stringResource(R.string.reading_off), "dim" to stringResource(R.string.reading_dim), "warm" to stringResource(R.string.reading_warm)),
                    prefs.readingFilter,
                ) { editor.applyHomePreferences(editor.preferences.copy(readingFilter = it)) }
                if (prefs.readingFilter != "off") {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.reading_intensity, prefs.readingIntensity), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    Slider(
                        value = prefs.readingIntensity.toFloat(),
                        onValueChange = { editor.applyHomePreferences(editor.preferences.copy(readingIntensity = it.toInt())) },
                        valueRange = Preferences.READING_MIN.toFloat()..Preferences.READING_MAX.toFloat(),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cardColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(24.dp))) {
                LinkRow(Icons.Rounded.Timer, stringResource(R.string.focus_title), stringResource(R.string.focus_profile_sub)) { com.app.cadernodigital.focus.FocusTimer.open() }
                LinkRow(Icons.Rounded.Backup, stringResource(R.string.backup_title), stringResource(R.string.home_profile_backup_sub), onClick = onBackup)
                LinkRow(Icons.Rounded.Settings, stringResource(R.string.preferences), stringResource(R.string.home_profile_settings_sub)) { open(BackstageView.PREFERENCES) }
                LinkRow(Icons.Rounded.Lock, stringResource(R.string.security_title), stringResource(R.string.profile_security_sub)) { extrasOpen = 1 }
                LinkRow(Icons.Rounded.Widgets, stringResource(R.string.homescreen_title), stringResource(R.string.profile_homescreen_sub)) { extrasOpen = 2 }
                LinkRow(Icons.Rounded.Download, stringResource(R.string.appimport_title), stringResource(R.string.appimport_profile_sub)) { extrasOpen = 3 }
                LinkRow(Icons.Rounded.LockOpen, stringResource(R.string.unlock_title), stringResource(R.string.unlock_sub)) { extrasOpen = 4 }
                LinkRow(Icons.Rounded.Storefront, stringResource(R.string.loja_titulo), stringResource(R.string.loja_perfil_sub)) { extrasOpen = 50 }
                LinkRow(Icons.Rounded.Language, stringResource(R.string.loja_site_titulo), stringResource(R.string.loja_site_perfil_sub)) { extrasOpen = 51 }
                LinkRow(Icons.Rounded.Delete, stringResource(R.string.trash), stringResource(R.string.home_profile_trash_sub)) { open(BackstageView.TRASH) }
                LinkRow(Icons.Rounded.Info, stringResource(R.string.about), stringResource(R.string.home_profile_about_sub)) { open(BackstageView.ABOUT) }
            }
        }
    }
}

@Composable
private fun cardColor() = if (LocalPalette.current.isDark) androidx.compose.ui.graphics.Color(0xFF141416) else androidx.compose.ui.graphics.Color.White

@Composable
private fun Card(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().shadow(if (palette.isDark) 0.dp else 10.dp, RoundedCornerShape(24.dp), ambientColor = androidx.compose.ui.graphics.Color(0x1A000000), spotColor = androidx.compose.ui.graphics.Color(0x1A000000))
            .clip(RoundedCornerShape(24.dp)).background(cardColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(24.dp)).padding(18.dp),
    ) { content() }
}

/** Escolha segmentada: a opção escolhida ganha uma pílula clara que desliza com mola. */
@Composable
fun Segmented(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    val palette = LocalPalette.current
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.surface.toComposeColor()).border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(16.dp)).padding(4.dp)) {
        val seg = maxWidth / options.size
        val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
        val x by animateDpAsState(seg * index, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium), label = "seleção")
        Box(Modifier.offset(x = x).size(seg, 40.dp).shadow(4.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(cardColor()))
        Row {
            options.forEach { (id, label) ->
                Box(Modifier.size(seg, 40.dp).clip(RoundedCornerShape(12.dp)).clickable { onPick(id) }, contentAlignment = Alignment.Center) {
                    Text(label, color = if (id == selected) palette.text.toComposeColor() else palette.textDim.toComposeColor(), fontSize = 13.sp,
                        fontWeight = if (id == selected) FontWeight.Medium else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, label: String, sub: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(palette.surface.toComposeColor()), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = palette.textDim.toComposeColor())
    }
}
