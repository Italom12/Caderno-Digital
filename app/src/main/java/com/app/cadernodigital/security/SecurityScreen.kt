package com.app.cadernodigital.security

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.cadernodigital.R
import com.app.cadernodigital.core.security.LockTimer
import com.app.cadernodigital.core.security.PinHash
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.launch

/** Tela "Segurança" (aberta pelo Perfil): bloqueio do app, tempo, biometria, PIN e a lista do que está bloqueado. */
@Composable
fun SecurityScreen(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        SecurityContent(onClose)
    }
}

@Composable
private fun SecurityContent(onClose: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v = AppLock.version
    val appOn = remember(v) { AppLock.appLockEnabled(ctx) }
    val timeout = remember(v) { AppLock.timeoutMinutes(ctx) }
    val bioOn = remember(v) { AppLock.biometricEnabled(ctx) }
    val bioAvailable = remember { Biometrics.available(ctx) }
    val hasPin = remember(v) { AppLock.hasPin(ctx) }
    val recents = remember(v) { AppLock.hideInRecents(ctx) }
    val items = remember(v) { AppLock.items(ctx) }
    var creatingPin by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val askTitle = stringResource(R.string.lock_confirm_change)
    val needMethod = stringResource(R.string.lock_need_method)
    BackHandler(onBack = onClose)

    /** Mudanças que afrouxam a proteção pedem o desbloqueio antes. */
    fun guarded(action: () -> Unit) {
        if (!AppLock.hasAnyMethod(ctx)) { action(); return }
        scope.launch { if (AppLock.ask(askTitle)) action() }
    }

    Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor()).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_to_home), tint = palette.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.security_title), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Card {
                    ToggleRow(stringResource(R.string.lock_app), stringResource(R.string.lock_app_sub), appOn) { on ->
                        when {
                            on && !AppLock.hasAnyMethod(ctx) -> message = needMethod
                            on -> AppLock.setAppLock(ctx, true)
                            else -> guarded { AppLock.setAppLock(ctx, false) }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(stringResource(R.string.lock_after), color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LockTimer.CHOICES.forEach { m ->
                            Chip(timeoutLabel(m), m == timeout) {
                                // Encurtar o tempo é sempre permitido; alongar pede confirmação.
                                if (m != LockTimer.NEVER_AFTER_START && (timeout == LockTimer.NEVER_AFTER_START || m <= timeout)) AppLock.setTimeoutMinutes(ctx, m)
                                else guarded { AppLock.setTimeoutMinutes(ctx, m) }
                            }
                        }
                    }
                }
                Card {
                    ToggleRow(
                        stringResource(R.string.lock_bio),
                        stringResource(if (bioAvailable) R.string.lock_bio_sub else R.string.lock_bio_missing),
                        bioOn && bioAvailable, enabled = bioAvailable,
                    ) { on -> if (on) AppLock.setBiometric(ctx, true) else guarded { AppLock.setBiometric(ctx, false) } }
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.lock_pin), color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.lock_pin_sub), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(stringResource(if (hasPin) R.string.lock_pin_change else R.string.lock_pin_create), false) {
                            if (hasPin) guarded { creatingPin = true } else creatingPin = true
                        }
                        if (hasPin) Chip(stringResource(R.string.lock_pin_remove), false) {
                            guarded {
                                AppLock.clearPin(ctx)
                                // Sem PIN nem biometria não há como desbloquear: o bloqueio do app desliga junto.
                                if (!AppLock.hasAnyMethod(ctx)) AppLock.setAppLock(ctx, false)
                            }
                        }
                    }
                }
                Card {
                    ToggleRow(stringResource(R.string.lock_hide_recents), stringResource(R.string.lock_hide_recents_sub), recents) { on ->
                        if (on) AppLock.setHideInRecents(ctx, true) else guarded { AppLock.setHideInRecents(ctx, false) }
                    }
                }
                Card {
                    Text(stringResource(R.string.lock_items), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.lock_items_help), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                    if (items.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.lock_items_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                    items.forEach { item ->
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(palette.surface.toComposeColor()), contentAlignment = Alignment.Center) {
                                Icon(if (item.folder) Icons.Rounded.Folder else Icons.Rounded.Description, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(com.app.cadernodigital.core.util.DocumentKind.stripSuffix(item.name), color = palette.text.toComposeColor(), fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Box(Modifier.size(40.dp).clip(CircleShape).clickable { guarded { AppLock.removeByKey(ctx, item.key) } }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.LockOpen, stringResource(R.string.lock_remove_item), tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                if (appOn || items.isNotEmpty()) {
                    PillButton(stringResource(R.string.lock_now)) { AppLock.lockNow(ctx); onClose() }
                }
            }
        }
    }
    if (creatingPin) PinCreateDialog(onDone = { pin -> creatingPin = false; if (pin != null) AppLock.setPin(ctx, pin) })
    message?.let { m ->
        com.app.cadernodigital.ui.AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(m) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { message = null }) { Text(stringResource(R.string.extras_ok)) } },
        )
    }
}

@Composable
private fun timeoutLabel(m: Int): String = when (m) {
    0 -> stringResource(R.string.lock_after_now)
    LockTimer.NEVER_AFTER_START -> stringResource(R.string.lock_after_start)
    else -> stringResource(R.string.lock_after_min, m)
}

/** Criar ou trocar o PIN: digita e confirma. [onDone] recebe o PIN novo, ou null se cancelou. */
@Composable
private fun PinCreateDialog(onDone: (String?) -> Unit) {
    val palette = LocalPalette.current
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val mismatch = stringResource(R.string.lock_pin_mismatch)
    Dialog(onDismissRequest = { onDone(null) }) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier.clip(shape).background(palette.menuBg.toComposeColor()).border(1.dp, palette.border.toComposeColor(), shape).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(if (first == null) R.string.lock_pin_new else R.string.lock_pin_repeat), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.lock_pin_rules, PinHash.MIN_LENGTH, PinHash.MAX_LENGTH), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            PinDots(pin.length)
            error?.let { Text(it, color = androidx.compose.ui.graphics.Color(0xFFD64545), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(14.dp))
            PinPad(onDigit = { if (pin.length < PinHash.MAX_LENGTH) { pin += it; error = null } }, onBack = { pin = pin.dropLast(1) }, bio = null)
            Spacer(Modifier.height(12.dp))
            PillButton(stringResource(if (first == null) R.string.lock_next else R.string.lock_save_pin), enabled = PinHash.isValid(pin)) {
                val f = first
                when {
                    f == null -> { first = pin; pin = "" }
                    f == pin -> onDone(pin)
                    else -> { first = null; pin = ""; error = mismatch }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.cancel), color = palette.textDim.toComposeColor(), fontSize = 14.sp,
                modifier = Modifier.clip(CircleShape).clickable { onDone(null) }.padding(horizontal = 18.dp, vertical = 10.dp))
        }
    }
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

@Composable
internal fun ToggleRow(title: String, sub: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.bg.toComposeColor(), checkedTrackColor = palette.text.toComposeColor(),
                uncheckedThumbColor = palette.textDim.toComposeColor(), uncheckedTrackColor = palette.surface.toComposeColor(),
                uncheckedBorderColor = palette.border.toComposeColor(),
            ),
        )
    }
}

@Composable
internal fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.clip(CircleShape)
            .background(if (selected) palette.text.toComposeColor() else palette.surface.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(label, color = if (selected) palette.bg.toComposeColor() else palette.text.toComposeColor(), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
