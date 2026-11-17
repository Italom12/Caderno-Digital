package com.app.cadernodigital.focus

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.home.PillButton
import com.app.cadernodigital.ui.home.Segmented
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayStyle
import java.util.Locale

/** A tela de Foco: o cronômetro com a cena do jardim, as tarefas, os ajustes e as estatísticas. */
@Composable
fun FocusScreen(onClose: () -> Unit) {
    val palette = LocalPalette.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(onBack = onClose)
    Column(
        Modifier.fillMaxSize().background(palette.bg.toComposeColor())
            // Segura os toques: nada passa para a nota por baixo.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.focus_close), tint = palette.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.focus_title), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(Modifier.width(250.dp)) {
                Segmented(
                    listOf("0" to stringResource(R.string.focus_tab_timer), "1" to stringResource(R.string.focus_tab_stats)),
                    tab.toString(),
                ) { tab = it.toInt() }
            }
        }
        Box(Modifier.weight(1f)) {
            if (tab == 0) TimerPane() else StatsPane()
        }
    }
}

// ---- Cronômetro ------------------------------------------------------------------------------

@Composable
private fun TimerPane() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 820.dp
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1.15f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SceneCard()
                    LinkCard()
                    TasksCard()
                }
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ClockCard()
                    SettingsCard()
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SceneCard()
                    ClockCard()
                    LinkCard()
                    TasksCard()
                    SettingsCard()
                }
            }
        }
    }
}

@Composable
private fun cardColor() = if (LocalPalette.current.isDark) Color(0xFF141416) else Color.White

@Composable
private fun FCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cardColor())
            .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(24.dp)).padding(18.dp),
    ) { content() }
}

/** A cena do jardim, com a fase e os ciclos (🍅) por cima. */
@Composable
private fun SceneCard() {
    val run = FocusTimer.run
    val now = FocusTimer.now
    val settings = FocusTimer.settings
    // A hora do dia, revista a cada minuto (a cena não precisa de mais).
    var hour by remember { mutableStateOf(hourNow()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); hour = hourNow() } }
    val growth = when {
        run == null -> 0f
        !run.isFocus -> 1f
        else -> run.progress(now)
    }
    val g by animateFloatAsState(growth, spring(stiffness = Spring.StiffnessLow), label = "planta")
    Box(Modifier.fillMaxWidth().aspectRatio(64f / 40f).clip(RoundedCornerShape(28.dp)).background(Color(0xFF5FB4F0))) {
        PixelFarm(hour, g, resting = run != null && !run.isFocus, modifier = Modifier.fillMaxSize())
        val ctx = LocalContext.current
        val label = run?.let { FocusTimer.phaseTitle(ctx, it) } ?: modeLabel(settings.mode)
        Row(Modifier.align(Alignment.TopStart).padding(12.dp).clip(CircleShape).background(Color(0x99101014)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(phaseColor(run, settings.mode)))
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        if ((run?.mode ?: settings.mode) == FocusMode.POMODORO) {
            val total = settings.config.cyclesBeforeLong
            val doneInRound = run?.let { if (it.isFocus) it.cycle else it.cycle.coerceAtMost(total) } ?: 0
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp).clip(CircleShape).background(Color(0x99101014)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    (0 until total).joinToString("") { if (it < doneInRound) "🍅" else "·" },
                    color = Color.White, fontSize = 13.sp, letterSpacing = 1.sp,
                )
            }
        }
    }
}

private fun hourNow(): Float = LocalTime.now().let { it.hour + it.minute / 60f }

@Composable
private fun modeLabel(m: FocusMode): String = stringResource(
    when (m) {
        FocusMode.POMODORO -> R.string.focus_mode_pomodoro
        FocusMode.LIVRE -> R.string.focus_mode_free
        FocusMode.TEMPORIZADOR -> R.string.focus_mode_timer
    },
)

/** O seletor de modo, o anel com o tempo grande no centro e os controles em pílula. */
@Composable
private fun ClockCard() {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val run = FocusTimer.run
    val now = FocusTimer.now
    val settings = FocusTimer.settings
    // Na primeira vez, pede para mostrar notificações (Android 13+); começa mesmo se negar.
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { FocusTimer.start() }
    val startOrResume = {
        val needs = Build.VERSION.SDK_INT >= 33 && FocusTimer.run == null &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needs) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) else FocusTimer.start()
    }
    FCard {
        Box(Modifier.fillMaxWidth()) {
            Segmented(
                listOf(
                    FocusMode.POMODORO.id to stringResource(R.string.focus_mode_pomodoro),
                    FocusMode.LIVRE.id to stringResource(R.string.focus_mode_free),
                    FocusMode.TEMPORIZADOR.id to stringResource(R.string.focus_mode_timer),
                ),
                (run?.mode ?: settings.mode).id,
            ) { id -> if (FocusTimer.run == null) FocusTimer.updateSettings(FocusTimer.settings.copy(mode = FocusMode.of(id))) }
        }
        if (run != null) {
            Text(stringResource(R.string.focus_mode_locked), color = palette.textDim.toComposeColor(), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
        }
        Spacer(Modifier.height(18.dp))
        val mode = run?.mode ?: settings.mode
        val color = phaseColor(run, mode)
        val shown = when {
            run != null -> shownTime(run, now)
            mode == FocusMode.POMODORO -> FocusEngine.clock(settings.config.msOf(FocusPhase.FOCO))
            mode == FocusMode.TEMPORIZADOR -> FocusEngine.clock(settings.timerMin * 60_000L)
            else -> FocusEngine.clock(0)
        }
        val target = run?.progress(now) ?: 0f
        val prog by animateFloatAsState(target, spring(stiffness = Spring.StiffnessLow), label = "anel")
        val track = palette.surface.toComposeColor()
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 14.dp.toPx()
                    val inset = sw / 2
                    val arcSize = Size(size.width - sw, size.height - sw)
                    drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw))
                    if (prog > 0f) drawArc(color, -90f, 360f * prog, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(shown, color = palette.text.toComposeColor(), fontSize = if (shown.length > 5) 46.sp else 58.sp, fontWeight = FontWeight.Light, fontFamily = FontFamily.Monospace)
                    Text(
                        stringResource(
                            when {
                                run == null -> R.string.focus_ready
                                run.running -> if (run.isFocus) R.string.focus_state_focusing else R.string.focus_state_resting
                                run.started -> R.string.focus_state_paused
                                else -> R.string.focus_state_waiting
                            },
                        ),
                        color = palette.textDim.toComposeColor(), fontSize = 13.sp,
                    )
                }
            }
        }
        if (FocusTimer.suggestingBreak) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.18f)).padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.focus_suggest_banner), color = palette.text.toComposeColor(), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Box(Modifier.size(36.dp).clip(CircleShape).clickable { FocusTimer.dismissBreak() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.focus_dismiss), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                run == null -> PillButton(stringResource(R.string.focus_start), Icons.Rounded.PlayArrow, primary = true) { startOrResume() }
                run.running -> PillButton(stringResource(R.string.focus_pause), Icons.Rounded.Pause, primary = true) { FocusTimer.pause() }
                else -> PillButton(stringResource(if (run.started) R.string.focus_resume else R.string.focus_start), Icons.Rounded.PlayArrow, primary = true) { FocusTimer.resume() }
            }
            if (run != null) {
                if (run.mode == FocusMode.LIVRE && run.started) PillButton(stringResource(R.string.focus_lap), Icons.Rounded.Flag, primary = false) { FocusTimer.lap() }
                if (run.mode == FocusMode.POMODORO) PillButton(stringResource(R.string.focus_skip), Icons.Rounded.SkipNext, primary = false) { FocusTimer.skip() }
                PillButton(stringResource(R.string.focus_stop), Icons.Rounded.Stop, primary = false) { FocusTimer.stop() }
            }
        }
        if (run != null && run.laps.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.surface.toComposeColor()).padding(horizontal = 14.dp, vertical = 8.dp)) {
                run.laps.withIndex().reversed().take(6).forEach { (i, at) ->
                    val prev = if (i == 0) 0L else run.laps[i - 1]
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(stringResource(R.string.focus_lap_n, i + 1), color = palette.textDim.toComposeColor(), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("+" + FocusEngine.clockUp(at - prev), color = palette.textDim.toComposeColor(), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.width(14.dp))
                        Text(FocusEngine.clockUp(at), color = palette.text.toComposeColor(), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

/** A nota ligada à sessão. */
@Composable
private fun LinkCard() {
    val palette = LocalPalette.current
    val run = FocusTimer.run
    val settings = FocusTimer.settings
    val hint = FocusTimer.noteHint
    val linked = if (run != null) FocusTimer.link.noteName else if (settings.linkNote) hint?.second else null
    FCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(palette.surface.toComposeColor()), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Description, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.focus_link_title), color = palette.text.toComposeColor(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    linked?.let { stringResource(R.string.focus_link_to, it) }
                        ?: stringResource(if (hint == null && run == null) R.string.focus_link_none_open else R.string.focus_link_off),
                    color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (run != null) {
                if (FocusTimer.link.noteName != null) TextButton(onClick = { FocusTimer.unlinkNote() }) { Text(stringResource(R.string.focus_unlink)) }
            } else {
                Switch(settings.linkNote, { FocusTimer.updateSettings(settings.copy(linkNote = it)) })
            }
        }
    }
}

/** As tarefas com estimativa de ciclos (🍅). */
@Composable
private fun TasksCard() {
    val palette = LocalPalette.current
    val tasks = FocusTimer.tasks
    var draft by rememberSaveable { mutableStateOf("") }
    var estimate by rememberSaveable { mutableIntStateOf(2) }
    var confirmDelete by remember { mutableStateOf<FocusTask?>(null) }
    var showFinished by rememberSaveable { mutableStateOf(false) }
    val running = FocusTimer.run
    FCard {
        Text(stringResource(R.string.focus_tasks), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.focus_tasks_help), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        val add = { FocusTimer.addTask(draft, estimate); draft = "" }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(palette.surface.toComposeColor())
                    .border(1.dp, palette.border.toComposeColor(), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (draft.isEmpty()) Text(stringResource(R.string.focus_task_hint), color = palette.textDim.toComposeColor(), fontSize = 14.sp)
                BasicTextField(
                    draft, { draft = it.take(120) }, singleLine = true,
                    textStyle = TextStyle(color = palette.text.toComposeColor(), fontSize = 14.sp),
                    cursorBrush = SolidColor(palette.text.toComposeColor()),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(8.dp))
            Stepper("🍅 $estimate", onMinus = { estimate = (estimate - 1).coerceAtLeast(1) }, onPlus = { estimate = (estimate + 1).coerceAtMost(20) })
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(palette.text.toComposeColor()).clickable { add() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, stringResource(R.string.focus_task_add), tint = palette.bg.toComposeColor(), modifier = Modifier.size(20.dp))
            }
        }
        val open = tasks.filter { !it.finished }
        val finished = tasks.filter { it.finished }
        if (open.isNotEmpty() || finished.isNotEmpty()) Spacer(Modifier.height(8.dp))
        (open + if (showFinished) finished else emptyList()).forEach { t ->
            val selected = (running?.let { FocusTimer.link.taskId } ?: FocusTimer.selectedTaskId) == t.uuid
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = running == null && !t.finished) { FocusTimer.selectTask(if (selected) null else t.uuid) }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked, null,
                    tint = if (selected) phaseColor(null, FocusMode.POMODORO) else palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    t.title, color = if (t.finished) palette.textDim.toComposeColor() else palette.text.toComposeColor(), fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(stringResource(R.string.focus_task_count, t.done, t.estimate), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                Box(Modifier.size(36.dp).clip(CircleShape).clickable { FocusTimer.toggleTaskFinished(t.uuid) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CheckCircle, stringResource(R.string.focus_task_finish), tint = if (t.finished) Color(0xFF34C759) else palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                }
                Box(Modifier.size(36.dp).clip(CircleShape).clickable { confirmDelete = t }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.focus_task_delete), tint = palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                }
            }
        }
        if (finished.isNotEmpty()) {
            TextButton(onClick = { showFinished = !showFinished }) {
                Text(stringResource(if (showFinished) R.string.focus_tasks_hide_done else R.string.focus_tasks_show_done, finished.size))
            }
        }
    }
    confirmDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.focus_task_delete_title)) },
            text = { Text(stringResource(R.string.focus_task_delete_text, t.title)) },
            confirmButton = { TextButton(onClick = { FocusTimer.deleteTask(t.uuid); confirmDelete = null }) { Text(stringResource(R.string.focus_task_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.focus_cancel)) } },
        )
    }
}

@Composable
private fun Stepper(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.height(40.dp).clip(CircleShape).background(palette.surface.toComposeColor()).border(1.dp, palette.border.toComposeColor(), CircleShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onMinus), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Remove, stringResource(R.string.focus_less), tint = palette.text.toComposeColor(), modifier = Modifier.size(16.dp))
        }
        Text(label, color = palette.text.toComposeColor(), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.widthIn(min = 44.dp), maxLines = 1)
        Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onPlus), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, stringResource(R.string.focus_more), tint = palette.text.toComposeColor(), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun StepRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = palette.text.toComposeColor(), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Stepper(value, onMinus, onPlus)
    }
}

@Composable
private fun SwitchRow(label: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = palette.text.toComposeColor(), fontSize = 14.sp)
            if (sub != null) Text(sub, color = palette.textDim.toComposeColor(), fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked, onChange)
    }
}

/** Os ajustes: predefinições, tempos, ciclos e avisos. Fechados até o usuário abrir. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCard() {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val s = FocusTimer.settings
    var open by rememberSaveable { mutableStateOf(false) }
    var explainDnd by remember { mutableStateOf(false) }
    val set: (FocusSettings) -> Unit = { FocusTimer.updateSettings(it) }
    val min = stringResource(R.string.focus_min_short)
    FCard {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.focus_settings), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.focus_settings_sub, s.config.focusMin, s.config.shortMin, s.config.longMin, s.config.cyclesBeforeLong),
                    color = palette.textDim.toComposeColor(), fontSize = 12.sp,
                )
            }
            val rot by animateFloatAsState(if (open) 180f else 0f, label = "seta")
            Icon(
                Icons.Rounded.ExpandMore, null,
                tint = palette.textDim.toComposeColor(), modifier = Modifier.rotate(rot),
            )
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.focus_presets), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                val names = listOf(R.string.focus_preset_classic, R.string.focus_preset_long, R.string.focus_preset_short, R.string.focus_preset_deep)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PomodoroConfig.PRESETS.forEachIndexed { i, p ->
                        val on = s.config == p
                        Box(
                            Modifier.clip(CircleShape)
                                .background(if (on) palette.text.toComposeColor() else palette.surface.toComposeColor())
                                .border(1.dp, palette.border.toComposeColor(), CircleShape)
                                .clickable { set(s.copy(config = p)) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Text(
                                stringResource(names[i], p.focusMin, p.shortMin),
                                color = if (on) palette.bg.toComposeColor() else palette.text.toComposeColor(), fontSize = 13.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                val c = s.config
                StepRow(stringResource(R.string.focus_set_focus), "${c.focusMin} $min", { set(s.copy(config = c.copy(focusMin = c.focusMin - 5))) }, { set(s.copy(config = c.copy(focusMin = c.focusMin + 5))) })
                StepRow(stringResource(R.string.focus_set_short), "${c.shortMin} $min", { set(s.copy(config = c.copy(shortMin = c.shortMin - 1))) }, { set(s.copy(config = c.copy(shortMin = c.shortMin + 1))) })
                StepRow(stringResource(R.string.focus_set_long), "${c.longMin} $min", { set(s.copy(config = c.copy(longMin = c.longMin - 5))) }, { set(s.copy(config = c.copy(longMin = c.longMin + 5))) })
                StepRow(stringResource(R.string.focus_set_cycles), "${c.cyclesBeforeLong}", { set(s.copy(config = c.copy(cyclesBeforeLong = c.cyclesBeforeLong - 1))) }, { set(s.copy(config = c.copy(cyclesBeforeLong = c.cyclesBeforeLong + 1))) })
                StepRow(stringResource(R.string.focus_set_timer), "${s.timerMin} $min", { set(s.copy(timerMin = s.timerMin - if (s.timerMin > 10) 5 else 1)) }, { set(s.copy(timerMin = s.timerMin + if (s.timerMin >= 10) 5 else 1)) })
                Spacer(Modifier.height(8.dp))
                SwitchRow(stringResource(R.string.focus_set_auto), stringResource(R.string.focus_set_auto_sub), s.autoStart) { set(s.copy(autoStart = it)) }
                SwitchRow(stringResource(R.string.focus_set_sound), null, s.sound) { set(s.copy(sound = it)) }
                SwitchRow(stringResource(R.string.focus_set_vibrate), null, s.vibrate) { set(s.copy(vibrate = it)) }
                SwitchRow(stringResource(R.string.focus_set_suggest), stringResource(R.string.focus_set_suggest_sub), s.suggestBreak) { set(s.copy(suggestBreak = it)) }
                SwitchRow(stringResource(R.string.focus_set_dnd), stringResource(R.string.focus_set_dnd_sub), s.dnd && FocusAlerts.dndAllowed(ctx)) { on ->
                    if (on && !FocusAlerts.dndAllowed(ctx)) explainDnd = true else set(s.copy(dnd = on))
                }
            }
        }
    }
    if (explainDnd) {
        AlertDialog(
            onDismissRequest = { explainDnd = false },
            title = { Text(stringResource(R.string.focus_dnd_title)) },
            text = { Text(stringResource(R.string.focus_dnd_text)) },
            confirmButton = {
                TextButton(onClick = {
                    explainDnd = false
                    runCatching { ctx.startActivity(FocusAlerts.dndSettingsIntent()) }
                }) { Text(stringResource(R.string.focus_dnd_open)) }
            },
            dismissButton = { TextButton(onClick = { explainDnd = false }) { Text(stringResource(R.string.focus_not_now)) } },
        )
    }
}

// ---- Estatísticas ----------------------------------------------------------------------------

@Composable
private fun duration(ms: Long): String {
    val m = ms / 60_000
    return when {
        m <= 0 && ms > 0 -> stringResource(R.string.focus_dur_less)
        m < 60 -> stringResource(R.string.focus_dur_m, m)
        else -> stringResource(R.string.focus_dur_hm, m / 60, m % 60)
    }
}

@Composable
private fun StatsPane() {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessions = FocusTimer.sessions
    val zone = remember { ZoneId.systemDefault() }
    val now = remember(sessions) { System.currentTimeMillis() }
    val summary = remember(sessions) { FocusStats.summary(sessions, now, zone) }
    val days = remember(sessions) { FocusStats.lastDays(sessions, now, zone, 7) }
    val noNote = stringResource(R.string.focus_no_note)
    val byNote = remember(sessions, noNote) { FocusStats.byNote(sessions, noNote).take(8) }
    val okMsg = stringResource(R.string.focus_export_done)
    val failMsg = stringResource(R.string.focus_export_failed)
    var toast by remember { mutableStateOf<String?>(null) }
    var toastAt by remember { mutableLongStateOf(0L) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openOutputStream(uri)!!.use { out ->
                        // BOM para planilhas abrirem os acentos certos.
                        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                        out.write(FocusStats.csv(sessions, zone).toByteArray(Charsets.UTF_8))
                    }
                }.isSuccess
            }
            toast = if (ok) okMsg else failMsg
            toastAt = System.currentTimeMillis()
        }
    }
    LaunchedEffect(toastAt) { if (toast != null) { delay(2_500); toast = null } }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Um cartão de destaque pastel (hoje) e os outros neutros.
                    StatTile(stringResource(R.string.focus_stat_today), duration(summary.todayMs), stringResource(R.string.focus_stat_sessions, summary.todayCount), true, Modifier.weight(1f))
                    StatTile(stringResource(R.string.focus_stat_week), duration(summary.weekMs), stringResource(R.string.focus_stat_sessions, summary.weekCount), false, Modifier.weight(1f))
                    StatTile(stringResource(R.string.focus_stat_month), duration(summary.monthMs), stringResource(R.string.focus_stat_sessions, summary.monthCount), false, Modifier.weight(1f))
                }
                FCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🌱", fontSize = 28.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pluralDays(R.string.focus_streak, summary.streak), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(pluralDays(R.string.focus_streak_best, summary.bestStreak), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    WeekBars(days)
                }
                FCard {
                    Text(stringResource(R.string.focus_by_note), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    if (byNote.isEmpty()) Text(stringResource(R.string.focus_stats_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    val max = byNote.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                    byNote.forEach { (name, ms) ->
                        Column(Modifier.padding(vertical = 5.dp)) {
                            Row {
                                Text(name, color = palette.text.toComposeColor(), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(duration(ms), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(palette.surface.toComposeColor())) {
                                Box(Modifier.fillMaxWidth(ms.toFloat() / max).fillMaxHeight().clip(CircleShape).background(Color(0xFFFF7A66)))
                            }
                        }
                    }
                }
                FCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.focus_recent), color = palette.text.toComposeColor(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        PillButton(stringResource(R.string.focus_export), Icons.Rounded.FileDownload, primary = false) {
                            export.launch(ctx.getString(R.string.focus_export_name, java.time.LocalDate.now().toString()))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (sessions.isEmpty()) Text(stringResource(R.string.focus_stats_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    val fmt = remember { DateTimeFormatter.ofPattern("dd/MM HH:mm") }
                    sessions.sortedByDescending { it.startedAt }.take(15).forEach { s ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(phaseColor(null, s.mode)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    Instant.ofEpochMilli(s.startedAt).atZone(zone).format(fmt) + " · " + modeLabel(s.mode),
                                    color = palette.text.toComposeColor(), fontSize = 14.sp,
                                )
                                val detail = listOfNotNull(s.task, s.noteName).joinToString(" · ")
                                if (detail.isNotEmpty()) Text(detail, color = palette.textDim.toComposeColor(), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(duration(s.durationMs), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        toast?.let {
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp).clip(CircleShape)
                    .background(Color(0xEB111113)).padding(horizontal = 18.dp, vertical = 10.dp),
            ) { Text(it, color = Color.White, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun pluralDays(res: Int, n: Int): String = stringResource(res, n, stringResource(if (n == 1) R.string.focus_day else R.string.focus_days))

@Composable
private fun StatTile(title: String, value: String, sub: String, highlight: Boolean, modifier: Modifier) {
    val palette = LocalPalette.current
    val bg = if (highlight) Color(0xFFFFD9CF) else cardColor()
    val fg = if (highlight) Color(0xFF2A1410) else palette.text.toComposeColor()
    val dim = if (highlight) Color(0xFF6E3A2E) else palette.textDim.toComposeColor()
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(bg)
            .border(1.dp, if (highlight) Color.Transparent else palette.border.toComposeColor(), RoundedCornerShape(22.dp)).padding(14.dp),
    ) {
        Text(title, color = dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(sub, color = dim, fontSize = 12.sp, maxLines = 1)
    }
}

/** Barras dos últimos 7 dias, com o dia da semana embaixo. */
@Composable
private fun WeekBars(days: List<Pair<java.time.LocalDate, Long>>) {
    val palette = LocalPalette.current
    val max = days.maxOfOrNull { it.second }?.coerceAtLeast(60_000) ?: 60_000
    val locale = remember { Locale.forLanguageTag("pt-BR") }
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, (d, ms) ->
            val f by animateFloatAsState(ms.toFloat() / max, spring(stiffness = Spring.StiffnessLow), label = "barra")
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier.fillMaxWidth(0.7f).fillMaxHeight(f.coerceAtLeast(0.03f)).clip(RoundedCornerShape(8.dp))
                            .background(if (i == days.lastIndex) Color(0xFFFF7A66) else palette.surfaceHi.toComposeColor()),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(d.dayOfWeek.getDisplayName(DayStyle.SHORT, locale).take(3), color = palette.textDim.toComposeColor(), fontSize = 11.sp)
            }
        }
    }
}
