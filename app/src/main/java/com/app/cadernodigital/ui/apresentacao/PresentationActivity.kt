package com.app.cadernodigital.ui.apresentacao

import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.util.LruCache
import android.view.Display
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.app.cadernodigital.R
import com.app.cadernodigital.core.apresentacao.PresentationInk
import com.app.cadernodigital.platform.StoredNotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Modo apresentação: a nota em tela cheia, uma página por vez, sem barras. Laser e caneta
 * temporária por cima; muda de página com toque nas laterais, deslizar, teclas de volume,
 * setas/Page Up/Page Down (passadores de slide) e o botão da caneta. Com uma tela externa
 * (TV, projetor, monitor), a página vai para ela e o tablet fica com os controles.
 */
class PresentationActivity : ComponentActivity() {

    private val ink = PresentationInk()
    private var loaded: Deck? = null
    private val renderLock = Mutex()
    private val cache = object : LruCache<Int, Bitmap>(4) {}
    private var renderHeight = 1600

    private var page by mutableIntStateOf(0)
    private var count by mutableIntStateOf(0)
    private var current by mutableStateOf<Bitmap?>(null)
    private var failed by mutableStateOf(false)
    private var externalName by mutableStateOf<String?>(null)
    private var lastTouch by mutableLongStateOf(System.currentTimeMillis())
    private var mode by mutableStateOf(PresentationInk.Mode.NAVIGATE)
    /** O nome do quadro mostrado numa tela infinita ("Visão geral" ou o ponto de navegação). */
    private var slideName by mutableStateOf<String?>(null)

    private var stage: PresentationStageView? = null
    private var presentation: StagePresentation? = null
    private lateinit var displays: DisplayManager

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = updateExternal()
        override fun onDisplayRemoved(displayId: Int) = updateExternal()
        override fun onDisplayChanged(displayId: Int) = updateExternal()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.getStringExtra(EXTRA_URI) ?: return finish()
        page = savedInstanceState?.getInt("pagina") ?: intent.getIntExtra(EXTRA_PAGE, 0)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        displays = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        renderHeight = maxOf(resources.displayMetrics.heightPixels, resources.displayMetrics.widthPixels).coerceIn(800, 2400)

        val view = PresentationStageView(this, ink, interactive = true).apply {
            onStep = { go(page + it) }
            onTouched = { lastTouch = System.currentTimeMillis() }
        }
        stage = view
        setContent { Screen(view) }

        lifecycleScope.launch {
            val canvas = intent.getBooleanExtra(EXTRA_CANVAS, false)
            val dm = resources.displayMetrics
            val l = withContext(Dispatchers.IO) {
                runCatching {
                    if (canvas) CanvasDeck.open(applicationContext, android.net.Uri.parse(uri), maxOf(dm.widthPixels, dm.heightPixels).toDouble(), minOf(dm.widthPixels, dm.heightPixels).toDouble(), getString(R.string.midia_apresentar_geral))
                    else StoredNotes.read(applicationContext, uri)?.let { NoteDeck(it) }
                }.getOrNull()
            }
            if (l == null) { failed = true; return@launch }
            loaded = l
            count = l.pageCount
            page = PresentationInk.step(page, 0, count)
            show(page)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("pagina", page)
    }

    override fun onStart() {
        super.onStart()
        displays.registerDisplayListener(displayListener, null)
        updateExternal()
    }

    override fun onStop() {
        displays.unregisterDisplayListener(displayListener)
        presentation?.dismiss()
        presentation = null
        externalName = null
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        val l = loaded
        loaded = null
        // Fecha a leitura (apaga a pasta temporária) depois do último desenho.
        if (l != null) kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { renderLock.withLock { l.close() } }
        cache.evictAll()
    }

    /** Uma tela de apresentação ligada (HDMI, sem fio): a página vai para ela. */
    private fun updateExternal() {
        val target: Display? = displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull()
        val shown = presentation
        if (shown != null && shown.display.displayId == target?.displayId) return
        shown?.dismiss()
        presentation = null
        externalName = null
        if (target == null) return
        runCatching {
            StagePresentation(this, target, ink).also {
                it.show()
                it.stage.bitmap = current
                presentation = it
                externalName = target.name
            }
        }
    }

    private fun go(to: Int) {
        val next = PresentationInk.step(to, 0, count)
        if (next == page && current != null) return
        page = next
        ink.clear()
        show(next)
    }

    private fun show(index: Int) {
        lifecycleScope.launch {
            val bmp = render(index) ?: return@launch
            if (index != page) return@launch
            current = bmp
            slideName = loaded?.name(index)
            stage?.bitmap = bmp
            presentation?.stage?.bitmap = bmp
            // As vizinhas já ficam prontas para virar sem espera.
            render(index + 1)
            render(index - 1)
        }
    }

    private suspend fun render(index: Int): Bitmap? {
        if (index !in 0 until count) return null
        cache.get(index)?.let { return it }
        return withContext(Dispatchers.IO) {
            renderLock.withLock {
                cache.get(index) ?: loaded?.render(index, renderHeight)?.also { cache.put(index, it) }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_PAGE_DOWN,
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_NEXT -> { go(page + 1); return true }
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_PAGE_UP,
            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { go(page - 1); return true }
            KeyEvent.KEYCODE_MOVE_HOME -> { go(0); return true }
            KeyEvent.KEYCODE_MOVE_END -> { go(count - 1); return true }
            KeyEvent.KEYCODE_ESCAPE -> { finish(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    // As teclas de volume não mudam o volume enquanto apresenta.
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) true else super.onKeyUp(keyCode, event)

    @Composable
    private fun Screen(view: PresentationStageView) {
        // Os controles somem depois de alguns segundos parados e voltam a qualquer toque.
        var visible by androidx.compose.runtime.remember { mutableStateOf(true) }
        LaunchedEffect(lastTouch, externalName) {
            visible = true
            if (externalName == null) { delay(3500); visible = false }
        }
        val a by animateFloatAsState(if (visible) 1f else 0.12f, label = "controles")
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView({ view }, Modifier.fillMaxSize())
            when {
                failed -> Text(stringResource(R.string.present_failed), color = Color.White, modifier = Modifier.align(Alignment.Center))
                current == null -> Text(stringResource(R.string.present_loading), color = Color(0x99FFFFFF), modifier = Modifier.align(Alignment.Center))
            }
            externalName?.let {
                Text(
                    stringResource(R.string.present_external, it), color = Color(0xB3FFFFFF), fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp).clip(CircleShape).background(Color(0xCC0C0C0E)).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp).alpha(a),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                slideName?.let { Text(it, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp)) }
                if (mode == PresentationInk.Mode.NAVIGATE && visible) {
                    Text(stringResource(R.string.present_hint), color = Color(0x99FFFFFF), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
                Row(
                    Modifier.clip(CircleShape).background(Color(0xE60C0C0E)).border(1.dp, Color(0x26FFFFFF), CircleShape).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Control(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.present_prev), false) { lastTouch = System.currentTimeMillis(); go(page - 1) }
                    Text(
                        if (count > 0) stringResource(R.string.present_page, page + 1, count) else "",
                        color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    Control(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.present_next), false) { lastTouch = System.currentTimeMillis(); go(page + 1) }
                    Spacer(Modifier.width(6.dp))
                    Control(Icons.Rounded.PanTool, stringResource(R.string.present_mode_nav), mode == PresentationInk.Mode.NAVIGATE) { chooseMode(PresentationInk.Mode.NAVIGATE) }
                    Control(Icons.Rounded.TrackChanges, stringResource(R.string.present_mode_laser), mode == PresentationInk.Mode.LASER) { chooseMode(PresentationInk.Mode.LASER) }
                    Control(Icons.Rounded.Edit, stringResource(R.string.present_mode_pen), mode == PresentationInk.Mode.PEN) { chooseMode(PresentationInk.Mode.PEN) }
                    Spacer(Modifier.width(6.dp))
                    Control(Icons.Rounded.Close, stringResource(R.string.present_exit), false) { finish() }
                }
            }
        }
    }

    private fun chooseMode(m: PresentationInk.Mode) {
        lastTouch = System.currentTimeMillis()
        mode = m
        ink.mode = m
    }

    @Composable
    private fun Control(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (selected) Color.White else Color.Transparent).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, tint = if (selected) Color.Black else Color.White, modifier = Modifier.size(22.dp)) }
    }

    /** A página na tela externa: só o palco, espelhando o laser e a caneta do tablet. */
    private class StagePresentation(ctx: Context, display: Display, ink: PresentationInk) : Presentation(ctx, display) {
        val stage = PresentationStageView(context, ink, interactive = false)
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(stage)
        }
    }

    /** O que é apresentado: as páginas de um caderno ou os quadros de uma tela infinita. */
    private interface Deck : java.io.Closeable {
        val pageCount: Int
        fun render(index: Int, heightPx: Int): Bitmap?
        fun name(index: Int): String? = null
    }

    private class NoteDeck(private val l: StoredNotes.Loaded) : Deck {
        override val pageCount: Int get() = l.pageCount
        override fun render(index: Int, heightPx: Int): Bitmap? = StoredNotes.renderPage(l, index, heightPx)
        override fun close() = l.close()
    }

    /** Uma tela infinita: a visão geral e depois um quadro por ponto de navegação, na proporção da tela. */
    private class CanvasDeck(
        private val c: com.app.cadernodigital.platform.midia.MidiaArquivos.CanvasLido,
        private val quadros: List<com.app.cadernodigital.core.midia.ApresentacaoCanvas.Quadro>,
        private val aspect: Double,
        private val overview: String,
    ) : Deck {
        override val pageCount: Int get() = quadros.size
        override fun render(index: Int, heightPx: Int): Bitmap? {
            val q = quadros.getOrNull(index) ?: return null
            val w = (heightPx * aspect).toInt().coerceIn(1, 4096)
            return com.app.cadernodigital.platform.midia.MidiaArquivos.desenharArea(c.doc, q.area, w, heightPx)
        }
        override fun name(index: Int): String? = quadros.getOrNull(index)?.let { it.nome ?: overview }
        override fun close() = c.close()

        companion object {
            fun open(ctx: Context, uri: android.net.Uri, screenW: Double, screenH: Double, overview: String): CanvasDeck? {
                val c = com.app.cadernodigital.platform.midia.MidiaArquivos.lerCanvas(ctx, uri) ?: return null
                val q = com.app.cadernodigital.core.midia.ApresentacaoCanvas.quadros(c.doc.contentBounds(), c.doc.waypoints.toList(), screenW, screenH)
                return CanvasDeck(c, q, screenW / screenH.coerceAtLeast(1.0), overview)
            }
        }
    }

    companion object {
        const val EXTRA_URI = "uri"
        const val EXTRA_PAGE = "pagina"
        const val EXTRA_CANVAS = "tela_infinita"

        fun start(ctx: Context, uri: String, page: Int = 0, canvas: Boolean = false) {
            ctx.startActivity(
                Intent(ctx, PresentationActivity::class.java).putExtra(EXTRA_URI, uri).putExtra(EXTRA_PAGE, page).putExtra(EXTRA_CANVAS, canvas),
            )
        }
    }
}
