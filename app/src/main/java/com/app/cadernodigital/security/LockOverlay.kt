package com.app.cadernodigital.security

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.app.cadernodigital.R
import com.app.cadernodigital.core.security.PinHash
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.delay

/**
 * A camada de bloqueio, por cima de todo o app: acompanha a entrada e a saída do app (para o tempo
 * em segundo plano), esconde o conteúdo na tela de recentes quando pedido, cobre tudo enquanto o
 * app estiver trancado e mostra os pedidos de desbloqueio de notas e pastas.
 */
@Composable
fun LockOverlay() {
    val ctx = LocalContext.current
    val activity = ctx as? android.app.Activity
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> AppLock.onForeground(ctx)
                Lifecycle.Event.ON_STOP -> {
                    AppLock.onBackground()
                    // Uma nota pode ter mudado: widgets, papel de parede e notificação se atualizam.
                    com.app.cadernodigital.homescreen.HomeScreenRefresh.kick(ctx)
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    // Esconder na tela de recentes: a janela fica protegida (sem captura nem miniatura).
    val version = AppLock.version
    LaunchedEffect(version) {
        val secure = AppLock.hideInRecents(ctx)
        activity?.window?.let { w ->
            if (secure) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    if (AppLock.appLocked) {
        BackHandler { activity?.moveTaskToBack(true) }
        // As telas cheias abertas como diálogo (Segurança, Foco, Notas rápidas...) ficam numa janela
        // por cima desta; um diálogo aberto agora fica acima de todas e cobre o que estava na tela.
        Dialog(
            onDismissRequest = { activity?.moveTaskToBack(true) },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
        ) {
            UnlockPanel(
                title = stringResource(R.string.lock_app_title),
                fullScreen = true,
                onResult = { ok -> if (ok) AppLock.markAppUnlocked() },
            )
        }
        return
    }
    val req = AppLock.request
    if (req != null) {
        Dialog(onDismissRequest = { req.finish(false) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            UnlockPanel(title = req.title, fullScreen = false, onCancel = { req.finish(false) }, onResult = { ok -> if (ok) req.finish(true) })
        }
    }
}

/**
 * O painel de desbloqueio: cadeado, o que está sendo aberto, o PIN (quando há) e o botão de biometria.
 * A biometria abre sozinha na primeira vez que o painel aparece.
 */
@Composable
private fun UnlockPanel(title: String, fullScreen: Boolean, onCancel: (() -> Unit)? = null, onResult: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val activity = ctx as? FragmentActivity
    val hasPin = remember { AppLock.hasPin(ctx) }
    val canBio = remember { AppLock.biometricEnabled(ctx) && Biometrics.available(ctx) && activity != null }
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var waitUntil by remember { mutableStateOf(0L) }
    val bioTitle = stringResource(R.string.lock_bio_title)
    val bioCancel = stringResource(R.string.cancel)
    val wrongMsg = stringResource(R.string.lock_pin_wrong)
    val waitMsg = stringResource(R.string.lock_pin_wait)

    fun bio() {
        if (canBio && activity != null) Biometrics.prompt(activity, bioTitle, title, bioCancel) { ok -> if (ok) onResult(true) }
    }
    LaunchedEffect(Unit) { if (canBio) { delay(250); bio() } }

    fun submit() {
        if (System.currentTimeMillis() < waitUntil) { error = waitMsg; return }
        if (AppLock.checkPin(ctx, pin)) { error = null; onResult(true); return }
        wrong++
        pin = ""
        error = wrongMsg
        // Depois de cinco erros seguidos, espera meio minuto antes de aceitar outro.
        if (wrong % 5 == 0) waitUntil = System.currentTimeMillis() + 30_000L
    }

    val bg = if (fullScreen) palette.bg.toComposeColor() else androidx.compose.ui.graphics.Color.Transparent
    Box(
        Modifier.fillMaxSize().background(bg)
            .clickable(remember { MutableInteractionSource() }, null) { onCancel?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier.padding(24.dp).widthIn(max = 380.dp).fillMaxWidth()
                .clip(shape).background(palette.menuBg.toComposeColor()).border(1.dp, palette.border.toComposeColor(), shape)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(palette.text.toComposeColor()), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(title, color = palette.text.toComposeColor(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(if (hasPin) R.string.lock_enter_pin else R.string.lock_use_bio),
                color = palette.textDim.toComposeColor(), fontSize = 13.sp,
            )
            if (hasPin) {
                Spacer(Modifier.height(16.dp))
                PinDots(pin.length)
                AnimatedVisibility(error != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(error.orEmpty(), color = androidx.compose.ui.graphics.Color(0xFFD64545), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(14.dp))
                PinPad(
                    onDigit = { if (pin.length < PinHash.MAX_LENGTH) { pin += it; error = null } },
                    onBack = { pin = pin.dropLast(1) },
                    bio = if (canBio) ({ bio() }) else null,
                )
                Spacer(Modifier.height(12.dp))
                PillButton(stringResource(R.string.lock_unlock), enabled = pin.length >= PinHash.MIN_LENGTH) { submit() }
            } else {
                Spacer(Modifier.height(18.dp))
                PillButton(stringResource(R.string.lock_unlock), enabled = canBio) { bio() }
            }
            if (onCancel != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.cancel), color = palette.textDim.toComposeColor(), fontSize = 14.sp,
                    modifier = Modifier.clip(CircleShape).clickable { onCancel() }.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
internal fun PinDots(count: Int) {
    val palette = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(16.dp)) {
        val shown = maxOf(PinHash.MIN_LENGTH, count)
        for (i in 0 until shown) {
            val filled = i < count
            val s by animateFloatAsState(if (filled) 1f else 0.7f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "ponto")
            Box(
                Modifier.size(12.dp).scale(s).clip(CircleShape)
                    .background(if (filled) palette.text.toComposeColor() else palette.surface.toComposeColor())
                    .border(1.dp, palette.border.toComposeColor(), CircleShape),
            )
        }
    }
}

/** Teclado numérico próprio: 1 a 9, biometria (quando há), 0 e apagar. */
@Composable
internal fun PinPad(onDigit: (Char) -> Unit, onBack: () -> Unit, bio: (() -> Unit)?) {
    val rows = listOf("123", "456", "789")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { r.forEach { c -> Key(c.toString()) { onDigit(c) } } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (bio != null) IconKey(Icons.Rounded.Fingerprint, stringResource(R.string.lock_bio_title), bio) else Spacer(Modifier.size(64.dp))
            Key("0") { onDigit('0') }
            IconKey(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.lock_erase), onBack)
        }
    }
}

@Composable
private fun Key(label: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.size(64.dp).clip(CircleShape).background(palette.surface.toComposeColor()).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = palette.text.toComposeColor(), fontSize = 22.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun IconKey(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(Modifier.size(64.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = palette.text.toComposeColor(), modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun PillButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier.fillMaxWidth().height(48.dp).clip(CircleShape)
            .background(if (enabled) palette.text.toComposeColor() else palette.surface.toComposeColor())
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) palette.bg.toComposeColor() else palette.textDim.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
