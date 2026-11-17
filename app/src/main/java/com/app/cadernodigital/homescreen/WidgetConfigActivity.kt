package com.app.cadernodigital.homescreen

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.app.cadernodigital.R
import com.app.cadernodigital.settings.LiveSettings
import com.app.cadernodigital.settings.SettingsRepository
import com.app.cadernodigital.ui.theme.Palette
import com.app.cadernodigital.ui.theme.XnotesTheme
import com.app.cadernodigital.ui.theme.toComposeColor
import kotlinx.coroutines.launch

/** Escolha da nota e da página de um widget, ao colocá-lo na tela inicial (ou ao reconfigurar). */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Sair sem escolher não cria o widget.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val prefs = runCatching { LiveSettings.get(SettingsRepository(this)).prefs }.getOrNull()
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val appearance = when (val a = prefs?.uiAppearance ?: "system") { "system" -> if (night) "dark" else "light"; else -> a }
        val palette = Palette.neutral(appearance)
        setContent {
            XnotesTheme(palette) {
                Column(Modifier.fillMaxSize().background(palette.bg.toComposeColor()).statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
                    Text(stringResource(R.string.widget_config_title), color = palette.text.toComposeColor(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(14.dp))
                    NotePagePicker(stringResource(R.string.widget_config_done), Modifier.weight(1f)) { note, page -> done(id, note, page) }
                }
            }
        }
    }

    private fun done(id: Int, note: NoteChoice, page: Int) {
        PagePins.setWidget(this, id, PagePin.new(note.uri, note.name, page))
        lifecycleScope.launch {
            runCatching {
                val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(id)
                NotePageWidget().update(this@WidgetConfigActivity, glanceId)
            }
            HomeScreenRefresh.schedule(this@WidgetConfigActivity)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        }
    }
}
