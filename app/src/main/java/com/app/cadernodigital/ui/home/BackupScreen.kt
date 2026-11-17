package com.app.cadernodigital.ui.home

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.platform.LocalBackups
import com.app.cadernodigital.platform.NotebookBackup
import com.app.cadernodigital.ui.AlertDialog
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Cópia de segurança: fazer agora, automático todo dia, a lista dos backups do aparelho com
 * "Restaurar (juntar)", importar um backup de outro lugar e salvar uma cópia onde quiser.
 */
@Composable
fun BackupScreen(editor: Editor, onImport: () -> Unit, onSaveCopy: () -> Unit, onChanged: () -> Unit, onClose: () -> Unit) {
    val palette = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var confirm by remember { mutableStateOf<LocalBackups.Entry?>(null) }
    var auto by remember { mutableStateOf(LocalBackups.autoEnabled(ctx)) }
    var plan by remember { mutableStateOf(LocalBackups.plan(ctx)) }
    var pickingTime by remember { mutableStateOf(false) }
    val setPlan: (LocalBackups.Plan) -> Unit = { plan = it; LocalBackups.setPlan(ctx, it) }
    val backups by produceState(emptyList<LocalBackups.Entry>(), reload) {
        value = withContext(Dispatchers.IO) { runCatching { LocalBackups.list(ctx) }.getOrDefault(emptyList()) }
    }
    val last = remember(reload) { LocalBackups.lastBackup(ctx) }
    val now = remember(reload) { System.currentTimeMillis() }
    val doneMsg = stringResource(R.string.backup_done)
    val failMsg = stringResource(R.string.backup_failed)
    val mergedFmt = stringResource(R.string.backup_merged)
    BackHandler(onBack = onClose)

    fun backupNow() {
        val root = editor.browseRoot ?: return
        busy = 0 to 0
        scope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { LocalBackups.create(ctx, root) { d, t -> busy = d to t } } }.isSuccess
            busy = null
            editor.message = if (ok) doneMsg else failMsg
            reload++
        }
    }

    fun restore(e: LocalBackups.Entry) {
        val root = editor.browseRoot ?: return
        busy = 0 to 0
        scope.launch {
            val r = runCatching {
                withContext(Dispatchers.IO) {
                    LocalBackups.lock.lock()
                    try {
                        ctx.contentResolver.openInputStream(e.uri)!!.use { NotebookBackup.merge(ctx, root, it) }
                    } finally { LocalBackups.lock.unlock() }
                }
            }
            busy = null
            editor.message = r.fold({ String.format(mergedFmt, it.added, it.updated, it.kept) }, { it.message ?: failMsg })
            editor.refreshThumbnails()
            onChanged()
        }
    }

    Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor())) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_to_home), tint = palette.text.toComposeColor())
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.backup_title), color = palette.text.toComposeColor(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = NAV_SPACE + 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Painel escuro: o estado e as ações principais.
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(PANEL_DARK).border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(28.dp)).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0x2638BDF8)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Backup, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                if (last > 0) stringResource(R.string.backup_last, agoText(last, now)) else stringResource(R.string.backup_none),
                                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            )
                            Text(stringResource(R.string.backup_where, LocalBackups.shownPath(), LocalBackups.KEEP), color = Color(0x8CFFFFFF), fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    val b = busy
                    val frac by animateFloatAsState(if (b == null) 1f else if (b.second == 0) 0.05f else b.first.toFloat() / b.second, label = "progresso")
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0x1AFFFFFF))) {
                        Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF6EE7B7)))))
                    }
                    Spacer(Modifier.height(16.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(stringResource(if (b != null) R.string.backup_working else R.string.backup_now), Icons.Rounded.Backup, primary = true, onDark = true) { if (busy == null) backupNow() }
                        PillButton(stringResource(R.string.backup_import), Icons.Rounded.FileDownload, primary = false, onDark = true, onClick = onImport)
                        PillButton(stringResource(R.string.backup_save_copy), Icons.Rounded.SaveAlt, primary = false, onDark = true, onClick = onSaveCopy)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {
                        auto = !auto
                        LocalBackups.setAuto(ctx, auto)
                    }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.backup_auto), color = Color.White, fontSize = 14.sp)
                            Text(stringResource(R.string.backup_auto_sub), color = Color(0x73FFFFFF), fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        // Cores claras: o interruptor fica sobre o painel escuro.
                        Switch(auto, { auto = it; LocalBackups.setAuto(ctx, it) }, colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedTrackColor = Color.White, checkedThumbColor = Color.Black, checkedBorderColor = Color.White,
                            uncheckedTrackColor = Color(0x14FFFFFF), uncheckedThumbColor = Color(0x99FFFFFF), uncheckedBorderColor = Color(0x33FFFFFF),
                        ))
                    }
                    if (auto) {
                        Spacer(Modifier.height(10.dp))
                        ScheduleControls(plan, setPlan, onPickTime = { pickingTime = true })
                    }
                }

                // Os backups guardados no aparelho.
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.History)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.backup_list), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (backups.isEmpty()) {
                        Text(stringResource(R.string.backup_list_empty), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                    }
                    backups.forEach { e ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FolderZip, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale("pt", "BR")).format(java.util.Date(e.date)),
                                    color = palette.text.toComposeColor(), fontSize = 14.sp)
                                Text(formatBytes(e.size), color = palette.textDim.toComposeColor(), fontSize = 12.sp)
                            }
                            PillButton(stringResource(R.string.backup_restore), Icons.Rounded.Restore, primary = false) { if (busy == null) confirm = e }
                        }
                    }
                }

                // WebDAV (Nextcloud, ownCloud, Koofr…): não precisa de chave de API.
                WebDavCard(editor, onChanged = { reload++; onChanged() })

                // Google Drive: precisa do cadastro no Google Cloud antes de funcionar.
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.CloudOff)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(stringResource(R.string.backup_drive), color = palette.text.toComposeColor(), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.backup_drive_sub), color = palette.textDim.toComposeColor(), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    confirm?.let { e ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = { Text(stringResource(R.string.backup_restore_text)) },
            confirmButton = { TextButton(onClick = { confirm = null; restore(e) }) { Text(stringResource(R.string.backup_restore)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (pickingTime) {
        TimePickDialog(plan.hour, plan.minute, onDismiss = { pickingTime = false }) { h, m ->
            pickingTime = false
            setPlan(plan.copy(hour = h, minute = m))
        }
    }
    LaunchedEffect(Unit) { reload++ }
}

/** Pílula de escolha sobre o painel escuro: a escolhida fica branca. */
@Composable
private fun DarkChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(CircleShape)
            .background(if (selected) Color.White else Color(0x14FFFFFF))
            .border(1.dp, if (selected) Color.Transparent else Color(0x26FFFFFF), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
}

/** Todo dia ou uma vez por semana (com o dia), e o horário. */
@Composable
private fun ScheduleControls(plan: LocalBackups.Plan, onChange: (LocalBackups.Plan) -> Unit, onPickTime: () -> Unit) {
    val days = androidx.compose.ui.res.stringArrayResource(R.array.backup_days_short)
    val dayNames = androidx.compose.ui.res.stringArrayResource(R.array.backup_days_long)
    val everyDay = androidx.compose.ui.res.stringArrayResource(R.array.backup_days_every)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.backup_how_often), color = Color(0x8CFFFFFF), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DarkChoice(stringResource(R.string.backup_daily), !plan.weekly) { onChange(plan.copy(weekly = false)) }
            DarkChoice(stringResource(R.string.backup_weekly), plan.weekly) { onChange(plan.copy(weekly = true)) }
        }
        if (plan.weekly) {
            // Segunda a domingo, como no calendário brasileiro de trabalho (1 = segunda … 7 = domingo).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (d in 1..7) {
                    DarkChoice(days[d - 1], plan.day == d, Modifier.weight(1f).described(dayNames[d - 1])) { onChange(plan.copy(day = d)) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.backup_at_time), color = Color(0x8CFFFFFF), fontSize = 12.sp, modifier = Modifier.weight(1f))
            DarkChoice(String.format(java.util.Locale.ROOT, "%02d:%02d", plan.hour, plan.minute), true, onClick = onPickTime)
        }
        Text(
            if (plan.weekly) stringResource(R.string.backup_plan_weekly, everyDay[plan.day - 1], plan.hour, plan.minute)
            else stringResource(R.string.backup_plan_daily, plan.hour, plan.minute),
            color = Color(0x73FFFFFF), fontSize = 12.sp,
        )
    }
}

private fun Modifier.described(label: String): Modifier =
    this.then(Modifier.semantics { contentDescription = label })

/** Escolher o horário num relógio de 24 horas. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TimePickDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onPick: (Int, Int) -> Unit) {
    val state = androidx.compose.material3.rememberTimePickerState(hour, minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_pick_time)) },
        text = { androidx.compose.material3.TimePicker(state) },
        confirmButton = { TextButton(onClick = { onPick(state.hour, state.minute) }) { Text(stringResource(R.string.backup_time_set)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(if (palette.isDark) 0.dp else 10.dp, shape, ambientColor = Color(0x1A000000), spotColor = Color(0x1A000000))
            .clip(shape).background(if (palette.isDark) Color(0xFF141416) else Color.White).border(1.dp, palette.border.toComposeColor(), shape).padding(18.dp),
    ) { content() }
}

@Composable
private fun IconTile(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val palette = LocalPalette.current
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(palette.surface.toComposeColor()), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = palette.text.toComposeColor(), modifier = Modifier.size(20.dp))
    }
}
