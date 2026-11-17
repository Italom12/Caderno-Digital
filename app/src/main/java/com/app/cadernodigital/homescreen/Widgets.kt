package com.app.cadernodigital.homescreen

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.app.cadernodigital.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val textColor = ColorProvider(R.color.widget_text)
private val dimColor = ColorProvider(R.color.widget_text_dim)

/** Altura (px) em que a página é desenhada para o widget: nítida sem pesar no limite de memória dos widgets. */
private const val WIDGET_PAGE_PX = 900

// --- Widget de uma página ------------------------------------------------------------------------

/**
 * Widget de uma nota numa página escolhida: mostra a página, o nome e setas para trocar de página;
 * um toque abre a nota nessa página. Nota bloqueada não aparece (mostra só o cadeado).
 */
class NotePageWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val pin = PagePins.widget(context, appWidgetId)
        val locked = pin != null && com.app.cadernodigital.security.AppLock.isMarked(context, pin.uri)
        val (bmp, count) = withContext(Dispatchers.IO) {
            if (pin == null || locked) null to 0
            else runCatching { PageImages.page(context, pin.uri, pin.page, WIDGET_PAGE_PX) to PageImages.pageCount(context, pin.uri) }.getOrDefault(null to 0)
        }
        provideContent { PageContent(context, pin, bmp, count, locked, appWidgetId) }
    }
}

@Composable
private fun PageContent(ctx: Context, pin: PagePin?, bmp: Bitmap?, count: Int, locked: Boolean, appWidgetId: Int) {
    Column(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).cornerRadius(24.dp).padding(10.dp),
    ) {
        // Sem nota escolhida, um toque abre a escolha (o widget fixado pelo app não passa pela configuração).
        val open = pin?.let { actionStartActivity(OpenNoteRequest.intent(ctx, it.uri, it.page)) }
            ?: actionStartActivity(
                android.content.Intent(ctx, WidgetConfigActivity::class.java)
                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        Box(
            GlanceModifier.defaultWeight().fillMaxWidth().cornerRadius(16.dp).clickable(open),
            contentAlignment = Alignment.Center,
        ) {
            when {
                pin == null -> Text(ctx.getString(R.string.widget_not_set), style = TextStyle(color = dimColor, fontSize = 13.sp))
                locked -> Text(ctx.getString(R.string.widget_locked), style = TextStyle(color = dimColor, fontSize = 13.sp))
                bmp == null -> Text(ctx.getString(R.string.widget_missing), style = TextStyle(color = dimColor, fontSize = 13.sp))
                else -> Image(ImageProvider(bmp), ctx.getString(R.string.widget_page_of, pin.page + 1, count), GlanceModifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        if (pin != null) {
            Spacer(GlanceModifier.height(6.dp))
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight().padding(start = 4.dp)) {
                    Text(pin.name, maxLines = 1, style = TextStyle(color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                    if (count > 0) Text(ctx.getString(R.string.widget_page_of, pin.page + 1, count), maxLines = 1, style = TextStyle(color = dimColor, fontSize = 11.sp))
                }
                if (count > 1 && !locked) {
                    Arrow(R.drawable.ic_widget_prev, ctx.getString(R.string.widget_prev), -1)
                    Spacer(GlanceModifier.width(4.dp))
                    Arrow(R.drawable.ic_widget_next, ctx.getString(R.string.widget_next), 1)
                }
            }
        }
    }
}

@Composable
private fun Arrow(icon: Int, desc: String, step: Int) {
    Box(
        GlanceModifier.size(36.dp).background(ImageProvider(R.drawable.widget_pill)).cornerRadius(18.dp)
            .clickable(actionRunCallback<PageStepAction>(actionParametersOf(PageStepAction.STEP to step))),
        contentAlignment = Alignment.Center,
    ) { Image(ImageProvider(icon), desc, GlanceModifier.size(20.dp)) }
}

/** Seta do widget: avança ou volta uma página (sem sair da nota). */
class PageStepAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val step = parameters[STEP] ?: return
        val id = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val pin = PagePins.widget(context, id) ?: return
        val count = withContext(Dispatchers.IO) { PageImages.pageCount(context, pin.uri) }
        if (count <= 0) return
        val page = (pin.page + step).coerceIn(0, count - 1)
        if (page == pin.page) return
        PagePins.setWidget(context, id, pin.copy(page = page, lastModifiedAt = System.currentTimeMillis()))
        NotePageWidget().update(context, glanceId)
    }

    companion object {
        val STEP = ActionParameters.Key<Int>("passo")
    }
}

class NotePageWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NotePageWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        HomeScreenRefresh.schedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { PagePins.removeWidget(context, it) }
    }
}

// --- Widget "Continuar lendo" ----------------------------------------------------------------------

/** "Continuar lendo": a nota lida por último na página onde parou, com o progresso, e mais duas abaixo. */
class ContinueReadingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    private class Item(val uri: String, val name: String, val page: Int, val pages: Int, val fraction: Float)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (items, bmp) = withContext(Dispatchers.IO) {
            val list = runCatching { PageImages.recents(context) }.getOrDefault(emptyList())
                .filter { !it.first.locked }.take(3)
                .map { (n, p) -> Item(n.uri, n.name, p?.page ?: 0, p?.pages ?: 0, p?.fraction ?: 0f) }
            list to list.firstOrNull()?.let { runCatching { PageImages.page(context, it.uri, it.page, 600) }.getOrNull() }
        }
        provideContent {
            Column(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).cornerRadius(24.dp).padding(12.dp)) {
                Text(context.getString(R.string.continue_reading), style = TextStyle(color = textColor, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.height(8.dp))
                val first = items.firstOrNull()
                if (first == null) {
                    Text(context.getString(R.string.widget_continue_empty), style = TextStyle(color = dimColor, fontSize = 13.sp))
                } else {
                    Row(
                        GlanceModifier.fillMaxWidth().defaultWeight().clickable(actionStartActivity(OpenNoteRequest.intent(context, first.uri, first.page))),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (bmp != null) {
                            Image(ImageProvider(bmp), null, GlanceModifier.width(72.dp).fillMaxHeight().cornerRadius(12.dp), contentScale = ContentScale.Crop)
                            Spacer(GlanceModifier.width(12.dp))
                        }
                        Column(GlanceModifier.defaultWeight()) {
                            Text(first.name, maxLines = 2, style = TextStyle(color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                            if (first.pages > 0) {
                                Text(context.getString(R.string.widget_page_of, first.page + 1, first.pages), style = TextStyle(color = dimColor, fontSize = 12.sp))
                                Spacer(GlanceModifier.height(6.dp))
                                LinearProgressIndicator(first.fraction, GlanceModifier.fillMaxWidth().height(4.dp), color = textColor, backgroundColor = ColorProvider(R.color.widget_surface))
                            }
                        }
                    }
                    items.drop(1).forEach { it ->
                        Spacer(GlanceModifier.height(6.dp))
                        Row(
                            GlanceModifier.fillMaxWidth().background(ImageProvider(R.drawable.widget_pill)).cornerRadius(14.dp).padding(horizontal = 10.dp, vertical = 6.dp)
                                .clickable(actionStartActivity(OpenNoteRequest.intent(context, it.uri, it.page))),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(it.name, maxLines = 1, modifier = GlanceModifier.defaultWeight(), style = TextStyle(color = textColor, fontSize = 12.sp))
                            if (it.pages > 0) Text(context.getString(R.string.widget_page_short, it.page + 1, it.pages), style = TextStyle(color = dimColor, fontSize = 11.sp))
                        }
                    }
                }
            }
        }
    }
}

class ContinueReadingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContinueReadingWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        HomeScreenRefresh.schedule(context)
    }
}

/** Redesenha todos os widgets do app (depois de mudar uma nota, um bloqueio ou o tema). */
suspend fun updateAllWidgets(ctx: Context) {
    runCatching { NotePageWidget().updateAll(ctx) }
    runCatching { ContinueReadingWidget().updateAll(ctx) }
}

/** Se há algum widget do app na tela inicial. */
fun hasAnyWidget(ctx: Context): Boolean = runCatching {
    val m = AppWidgetManager.getInstance(ctx)
    listOf(NotePageWidgetReceiver::class.java, ContinueReadingWidgetReceiver::class.java).any {
        m.getAppWidgetIds(android.content.ComponentName(ctx, it)).isNotEmpty()
    }
}.getOrDefault(false)
