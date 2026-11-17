package com.app.cadernodigital.homescreen

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.security.Chip
import com.app.cadernodigital.security.PillButton
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ToolsView { MAIN, WALLPAPER, NOTIFICATION }

/** Tela "Tela inicial e bloqueio" (aberta pelo Perfil): widgets, página como papel de parede e notificação fixa. */
@Composable
fun HomeScreenTools(onClose: () -> Unit, onMessage: (String) -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        ToolsContent(onClose, onMessage)
    }
}

@Composable
private fun ToolsContent(onClose: () -> Unit, onMessage: (String) -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var view by remember { mutableStateOf(ToolsView.MAIN) }
    var reload by remember { mutableIntStateOf(0) }
    val wallpaper = remember(reload) { PagePins.wallpaper(ctx) }
    val notif = remember(reload) { PagePins.notification(ctx) }
    var target by remember { mutableIntStateOf(3) }
    var confirmWallpaper by remember { mutableStateOf<PagePin?>(null) }
    var busy by remember { mutableStateOf(false) }
    val appliedMsg = stringResource(R.string.wallpaper_applied)
    val failedMsg = stringResource(R.string.wallpaper_failed)
    val noPinMsg = stringResource(R.string.widget_pin_unsupported)
    val notifDenied = stringResource(R.string.pin_notification_denied)
    var pendingNotif by remember { mutableStateOf<PagePin?>(null) }

    fun showNotif(pin: PagePin) {
        PagePins.setNotification(ctx, pin)
        HomeScreenRefresh.schedule(ctx)
        scope.launch { withContext(Dispatchers.IO) { HomeScreenRefresh.showNotification(ctx, pin) } }
        reload++
        view = ToolsView.MAIN
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val p = pendingNotif; pendingNotif = null
        if (ok && p != null) showNotif(p) else if (!ok) onMessage(notifDenied)
    }

    BackHandler { if (view != ToolsView.MAIN) view = ToolsView.MAIN else onClose() }

    Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor()).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { if (view != ToolsView.MAIN) view = ToolsView.MAIN else onClose() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_to_home), tint = palette.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(when (view) {
                ToolsView.MAIN -> R.string.homescreen_title
                ToolsView.WALLPAPER -> R.string.wallpaper_title
                ToolsView.NOTIFICATION -> R.string.pin_notification_title
            }), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        when (view) {
            ToolsView.WALLPAPER -> NotePagePicker(stringResource(R.string.wallpaper_apply), Modifier.padding(horizontal = 20.dp).weight(1f), extra = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    Chip(stringResource(R.string.wallpaper_home), target == 1) { target = 1 }
                    Chip(stringResource(R.string.wallpaper_lock), target == 2) { target = 2 }
                    Chip(stringResource(R.string.wallpaper_both), target == 3) { target = 3 }
                }
            }) { note, page -> confirmWallpaper = PagePin.new(note.uri, note.name, page, target) }
            ToolsView.NOTIFICATION -> NotePagePicker(stringResource(R.string.pin_notification_show), Modifier.padding(horizontal = 20.dp).weight(1f)) { note, page ->
                val pin = PagePin.new(note.uri, note.name, page)
                val need = android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                if (need) { pendingNotif = pin; notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) } else showNotif(pin)
            }
            ToolsView.MAIN -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card {
                        Title(stringResource(R.string.widgets_title), stringResource(R.string.widgets_sub))
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip(stringResource(R.string.widget_add_page), false) { if (!requestPin(ctx, NotePageWidgetReceiver::class.java)) onMessage(noPinMsg) }
                            Chip(stringResource(R.string.widget_add_continue), false) { if (!requestPin(ctx, ContinueReadingWidgetReceiver::class.java)) onMessage(noPinMsg) }
                        }
                    }
                    Card {
                        Title(stringResource(R.string.wallpaper_title), stringResource(R.string.wallpaper_sub))
                        Spacer(Modifier.height(10.dp))
                        wallpaper?.let {
                            Text(stringResource(R.string.pinned_page_now, it.name, it.page + 1), color = palette.text.toComposeColor(), fontSize = 13.sp)
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip(stringResource(R.string.pick_page), false) { view = ToolsView.WALLPAPER }
                            if (wallpaper != null) Chip(stringResource(R.string.wallpaper_stop), false) {
                                PagePins.setWallpaper(ctx, null); PagePins.setWallpaperStamp(ctx, null); HomeScreenRefresh.schedule(ctx); reload++
                            }
                        }
                    }
                    Card {
                        Title(stringResource(R.string.pin_notification_title), stringResource(R.string.pin_notification_sub))
                        Spacer(Modifier.height(10.dp))
                        notif?.let {
                            Text(stringResource(R.string.pinned_page_now, it.name, it.page + 1), color = palette.text.toComposeColor(), fontSize = 13.sp)
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip(stringResource(R.string.pick_page), false) { view = ToolsView.NOTIFICATION }
                            if (notif != null) Chip(stringResource(R.string.pin_notification_remove), false) {
                                PagePins.setNotification(ctx, null); HomeScreenRefresh.hideNotification(ctx); HomeScreenRefresh.schedule(ctx); reload++
                            }
                        }
                    }
                    Text(stringResource(R.string.homescreen_locked_note), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                }
            }
        }
    }

    confirmWallpaper?.let { pin ->
        com.app.cadernodigital.ui.AlertDialog(
            onDismissRequest = { if (!busy) confirmWallpaper = null },
            title = { Text(stringResource(R.string.wallpaper_confirm_title)) },
            text = { Text(stringResource(R.string.wallpaper_confirm_text, pin.name, pin.page + 1)) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { HomeScreenRefresh.applyWallpaper(ctx, pin) }
                        busy = false
                        confirmWallpaper = null
                        if (ok) {
                            PagePins.setWallpaper(ctx, pin)
                            withContext(Dispatchers.IO) { PageImages.stamp(ctx, pin.uri) }?.let { PagePins.setWallpaperStamp(ctx, "${pin.uuid}#$it") }
                            HomeScreenRefresh.schedule(ctx)
                            reload++
                            view = ToolsView.MAIN
                        }
                        onMessage(if (ok) appliedMsg else failedMsg)
                    }
                }) { Text(stringResource(R.string.wallpaper_apply)) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirmWallpaper = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Pede ao inicializador para colocar o widget na tela inicial; false se ele não aceita pedidos assim. */
private fun requestPin(ctx: android.content.Context, receiver: Class<*>): Boolean = runCatching {
    val m = AppWidgetManager.getInstance(ctx)
    m.isRequestPinAppWidgetSupported && m.requestPinAppWidget(ComponentName(ctx, receiver), null, null)
}.getOrDefault(false)

@Composable
private fun Title(title: String, sub: String) {
    val palette = LocalPalette.current
    Text(title, color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (palette.isDark) androidx.compose.ui.graphics.Color(0xFF141416) else androidx.compose.ui.graphics.Color.White)
            .border(1.dp, palette.border.toComposeColor(), shape).padding(18.dp),
    ) { content() }
}
