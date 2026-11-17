package com.app.cadernodigital.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.cadernodigital.R
import com.app.cadernodigital.ui.BackstageView
import com.app.cadernodigital.ui.Editor
import com.app.cadernodigital.ui.theme.LocalPalette
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** As cinco abas da tela inicial, na ordem da barra inferior. */
enum class HomeTab { NOTAS, PASTAS, ARMAZENAMENTO, IA, PERFIL }

/** O que a tela inicial pede ao app (abrir arquivo, importar, escolher pasta, telas do explorador). */
class HomeActions(
    val openFile: (String) -> Unit,
    val importPdf: () -> Unit,
    val pickRoot: () -> Unit,
    /** Digitalizar um documento com a câmera; o resultado vira uma nota nova. */
    val scan: () -> Unit,
    /** Escolher um backup (.zip) de qualquer lugar e juntar com o caderno. */
    val importBackup: () -> Unit,
    /** Gravar um backup num lugar escolhido pelo usuário. */
    val saveBackupCopy: () -> Unit,
    val showBackstage: (BackstageView) -> Unit,
    val exitApp: () -> Unit,
)

/** Altura reservada para a barra inferior flutuante. */
val NAV_SPACE = 92.dp

/**
 * A tela inicial do Caderno Digital: barra superior translúcida, as abas Notas, Pastas,
 * Armazenamento, IA e Perfil com transição deslizante, e a navegação flutuante em pílula.
 * A aba Pastas é o explorador de arquivos ([folders]).
 */
@Composable
fun HomeShell(editor: Editor, actions: HomeActions, backstageView: BackstageView, folders: @Composable (createRequest: Int) -> Unit) {
    val palette = LocalPalette.current
    var tab by rememberSaveable { mutableIntStateOf(HomeTab.NOTAS.ordinal) }
    var createRequest by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    // Troca de aba sem animação quando logo em seguida abre outra tela (Nova nota, Digitalizar):
    // duas animações juntas deixavam a tela de criar meio transparente.
    var instant by remember { mutableStateOf(false) }
    var backupOpen by rememberSaveable { mutableStateOf(false) }
    // Agenda (ou cancela) o backup automático diário conforme a preferência.
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { com.app.cadernodigital.platform.LocalBackups.schedule(context) }
    // Um favorito tocado: espera a nota abrir e vai para a página dele.
    androidx.compose.runtime.LaunchedEffect(editor.noteOpen, editor.pageCount) {
        if (editor.noteOpen && editor.pendingPage != null) {
            kotlinx.coroutines.delay(250)
            editor.consumePendingPage()
        }
    }
    val root = editor.browseRoot
    val data by produceState<HomeData?>(null, root, editor.noteOpen, refresh) {
        value = root?.let { r -> withContext(Dispatchers.IO) { runCatching { loadHomeData(editor, r) }.getOrNull() } }
    }
    val go: (HomeTab) -> Unit = { t ->
        if (t == HomeTab.PASTAS) actions.showBackstage(BackstageView.HOME)
        instant = false
        tab = t.ordinal
    }
    val jump: (HomeTab) -> Unit = { t ->
        go(t)
        instant = true
    }
    // De onde veio quem abriu Configurações, Lixeira ou Sobre: ao voltar dessas telas, volta para lá.
    var returnTo by rememberSaveable { mutableStateOf<Int?>(null) }
    val toBackstage: (BackstageView) -> Unit = { v ->
        val from = tab
        jump(HomeTab.PASTAS) // volta o explorador ao início; por isso vem antes de abrir a tela pedida
        actions.showBackstage(v)
        returnTo = from
    }
    androidx.compose.runtime.LaunchedEffect(backstageView) {
        val back = returnTo
        if (backstageView == BackstageView.HOME && back != null) {
            returnTo = null
            instant = true
            tab = back
        }
    }
    // Fora de Pastas (que trata o próprio voltar), voltar leva às Notas e de lá sai do app.
    BackHandler(enabled = tab != HomeTab.PASTAS.ordinal) {
        if (tab != HomeTab.NOTAS.ordinal) tab = HomeTab.NOTAS.ordinal else actions.exitApp()
    }

    val tabs = listOf(
        PillTab(Icons.Rounded.EditNote, stringResource(R.string.home_tab_notes)),
        PillTab(Icons.Rounded.Folder, stringResource(R.string.home_tab_folders)),
        PillTab(Icons.Rounded.Storage, stringResource(R.string.home_tab_storage)),
        PillTab(Icons.Rounded.AutoAwesome, stringResource(R.string.home_tab_ai)),
        PillTab(Icons.Rounded.Person, stringResource(R.string.home_tab_profile)),
    )
    Box(Modifier.fillMaxSize().background(palette.bg.toComposeColor())) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                if (instant) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { it / 12 * dir } + fadeIn(tween(220)))
                    .togetherWith(slideOutHorizontally(tween(180)) { -it / 12 * dir } + fadeOut(tween(160)))
            },
            label = "abas",
        ) { t ->
            when (HomeTab.entries[t]) {
                HomeTab.PASTAS -> Box(Modifier.fillMaxSize().padding(bottom = NAV_SPACE)) { folders(createRequest) }
                else -> Column(Modifier.fillMaxSize()) {
                    TopBar(stringResource(when (HomeTab.entries[t]) {
                        HomeTab.NOTAS -> R.string.home_tab_notes
                        HomeTab.ARMAZENAMENTO -> R.string.home_tab_storage
                        HomeTab.IA -> R.string.home_tab_ai
                        else -> R.string.home_tab_profile
                    }), editor, onSearch = { go(HomeTab.PASTAS) })
                    Box(Modifier.weight(1f)) {
                        when (HomeTab.entries[t]) {
                            HomeTab.NOTAS -> androidx.compose.runtime.CompositionLocalProvider(LocalHomeEditor provides editor, LocalHomeOpen provides actions.openFile) {
                                NotesTab(editor, data, actions,
                                onNew = { jump(HomeTab.PASTAS); createRequest++ },
                                onFolders = { go(HomeTab.PASTAS) },
                                // A tela de nome da nota digitalizada aparece em Pastas.
                                onScan = { jump(HomeTab.PASTAS); actions.scan() },
                                onChanged = { refresh++ })
                            }
                            HomeTab.ARMAZENAMENTO -> StorageTab(editor, data, onChanged = { refresh++ }, onOpenTrash = { toBackstage(BackstageView.TRASH) }, onOpenPage = { uri, page -> editor.pendingPage = uri to page; actions.openFile(uri) })
                            HomeTab.IA -> AiTab(data, onOpenPage = { uri, page -> editor.pendingPage = uri to page; actions.openFile(uri) })
                            else -> ProfileTab(editor, data, toBackstage, onBackup = { backupOpen = true })
                        }
                    }
                }
            }
        }
        if (backupOpen) {
            BackupScreen(editor, actions.importBackup, actions.saveBackupCopy, onChanged = { refresh++ }, onClose = { backupOpen = false })
        } else if (!com.app.cadernodigital.ui.quick.QuickNav.visible) {
            PillNav(tabs, tab, { go(HomeTab.entries[it]) }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp))
        }
        // Notas rápidas em tela cheia (aberta pela aba Notas ou pela notificação de um lembrete).
        com.app.cadernodigital.ui.quick.QuickNotesOverlay(editor)
    }
}

/** Barra superior: selo do app, título da aba, busca em pílula (telas largas) e o alternador de tema. */
@Composable
private fun TopBar(title: String, editor: Editor, onSearch: () -> Unit) {
    val palette = LocalPalette.current
    val ink = palette.text.toComposeColor()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(ink), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AutoStories, null, tint = palette.bg.toComposeColor(), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.app_name), color = palette.textDim.toComposeColor(), fontSize = 11.sp)
                AnimatedContent(title, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "título") {
                    Text(it, color = ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (wide) {
                Row(
                    Modifier.height(42.dp).width(300.dp).clip(CircleShape).background(palette.surface.toComposeColor())
                        .border(1.dp, palette.border.toComposeColor(), CircleShape).clickable(onClick = onSearch).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Search, null, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.home_search_hint), color = palette.textDim.toComposeColor(), fontSize = 14.sp, maxLines = 1)
                }
                Spacer(Modifier.width(12.dp))
            } else {
                Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onSearch), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, stringResource(R.string.home_search_hint), tint = ink, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(8.dp))
            }
            ThemeToggleFor(editor)
        }
    }
}

/** O alternador de tema ligado às preferências: alterna claro ↔ escuro (fora do "seguir o aparelho"). */
@Composable
fun ThemeToggleFor(editor: Editor, big: Boolean = false) {
    val palette = LocalPalette.current
    val label = stringResource(R.string.home_theme_toggle)
    PixelThemeToggle(palette.isDark, label, {
        val p = editor.preferences
        editor.applyPreferences(p.copy(uiAppearance = if (palette.isDark) "light" else "dark"))
    }, big)
}
