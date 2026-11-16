package fix.backup;

import android.accounts.AccountManager;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Configuracoes > Copia de seguranca em nuvem (Google Drive). */
public class BackupActivity extends Activity {
    static final int REQ_ACCOUNT = 10, REQ_FILE_BACKUP = 1, REQ_FILE_RESTORE = 2;
    final Handler ui = new Handler(Looper.getMainLooper());
    boolean busy, dark;
    DriveSync.Info cloud;
    TextView accSub, accAction, status, lastTv, restoreSub, restoreAction, manualAction, chkAny, chkWifi;
    Switch auto, localAuto;
    TextView localLast, localStatus, navLocal, navCloud;
    LinearLayout panelLocal, panelCloud;
    int cText, cSub, cAccent, cCard, cBg, cNav;
    public static final String EXTRA_TAB = "tab";

    @Override protected void onCreate(Bundle b) {
        setTheme(android.R.style.Theme_DeviceDefault_DayNight);
        super.onCreate(b);
        setTitle("Cópia de segurança em nuvem");
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        cBg = dark ? 0xFF000000 : 0xFFF2F2F7;
        cCard = dark ? 0xFF1C1C1E : 0xFFFFFFFF;
        cText = dark ? 0xFFFFFFFF : 0xFF111111;
        cSub = dark ? 0xFF9A9AA0 : 0xFF6B6B70;
        cAccent = dark ? 0xFF5EB0FF : 0xFF1A73E8;

        cNav = dark ? 0xFF111113 : 0xFFE9E9EE;
        panelCloud = panel(); panelLocal = panel();
        buildCloud();
        buildLocal();

        boolean wide = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg);
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(wide ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(cNav);
        nav.setPadding(dp(8), dp(wide ? 20 : 6), dp(8), dp(6));
        if (wide) {
            TextView h = new TextView(this);
            h.setText("Cópia de segurança"); h.setTextColor(cText); h.setTextSize(22); h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setPadding(dp(14), 0, dp(14), dp(18));
            nav.addView(h);
        }
        navLocal = navItem(nav, "Cópia de segurança local", wide, v -> show(false));
        navCloud = navItem(nav, "Cópia de segurança em nuvem", wide, v -> show(true));
        root.addView(nav, wide ? new LinearLayout.LayoutParams(dp(290), -1) : new LinearLayout.LayoutParams(-1, -2));
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(cBg);
        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        holder.addView(panelLocal); holder.addView(panelCloud);
        sv.addView(holder);
        root.addView(sv, wide ? new LinearLayout.LayoutParams(0, -1, 1f) : new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        getWindow().setStatusBarColor(cNav);
        getWindow().setNavigationBarColor(cBg);
        show("cloud".equals(getIntent().getStringExtra(EXTRA_TAB)));
    }

    void buildCloud() {
        LinearLayout col = panelCloud;
        col.addView(title("Cópia de segurança em nuvem"));

        col.addView(section("Caminho da cópia de segurança"));
        col.addView(note("Tudo é salvo: notas, pastas, PDFs, imagens, áudios, lixeira e configurações.\n"
                + "Caminho: Meu Drive / " + DriveSync.FOLDER));

        // conta Google
        LinearLayout acc = card();
        View[] r = row(acc, "Google Drive", "", "Vincular", v -> toggleAccount());
        accSub = (TextView) r[0]; accAction = (TextView) r[1];
        col.addView(acc);

        col.addView(section("Cópia de segurança em nuvem"));
        LinearLayout autoCard = card();
        LinearLayout ar = rowBase(autoCard);
        ar.addView(titleBlock("Cópia de segurança automática", "Uma vez por dia, quando houver conexão"), weight());
        auto = new Switch(this);
        auto.setChecked(BackupCore.prefs(this).getBoolean("auto_drive", false));
        auto.setOnCheckedChangeListener((s, on) -> {
            if (on && DriveSync.account(this) == null) { toast("Vincule uma conta Google primeiro."); s.setChecked(false); return; }
            BackupCore.prefs(this).edit().putBoolean("auto_drive", on).apply();
            BackupJobService.schedule(this, on);
        });
        ar.addView(auto);
        col.addView(autoCard);

        LinearLayout net = card();
        chkAny = checkRow(net, "Fazer backup em Wi-Fi/Dados móveis", v -> setWifiOnly(false));
        divider(net);
        chkWifi = checkRow(net, "Fazer backup apenas em Wi-Fi", v -> setWifiOnly(true));
        col.addView(net);

        LinearLayout man = card();
        View[] m = row(man, "Cópia de segurança manual", "", "Fazer agora", v -> doBackup());
        lastTv = (TextView) m[0]; manualAction = (TextView) m[1];
        col.addView(man);

        col.addView(section("Restaurar do Google Drive"));
        col.addView(note("Baixa o último backup desta conta e junta com as notas deste aparelho (você também pode escolher substituir tudo)."));
        LinearLayout res = card();
        View[] rr = row(res, "Restaurar do Google Drive", "", "Restaurar", v -> confirmRestore());
        restoreSub = (TextView) rr[0]; restoreAction = (TextView) rr[1];
        col.addView(res);

        status = new TextView(this);
        status.setTextColor(cAccent); status.setTextSize(14);
        status.setPadding(dp(6), dp(14), dp(6), 0);
        col.addView(status);

    }

    void buildLocal() {
        LinearLayout col = panelLocal;
        col.addView(title("Cópia de segurança local"));
        localLast = note("");
        col.addView(localLast);
        LinearLayout ac = card();
        LinearLayout ar = rowBase(ac);
        ar.addView(titleBlock("Cópia de segurança automática", "Uma vez por dia, neste aparelho"), weight());
        localAuto = new Switch(this);
        localAuto.setChecked(BackupCore.prefs(this).getBoolean("local_auto", false));
        localAuto.setOnCheckedChangeListener((sw, on) -> {
            BackupCore.prefs(this).edit().putBoolean("local_auto", on).apply();
            BackupJobService.scheduleLocal(this, on);
        });
        ar.addView(localAuto);
        col.addView(ac);
        LinearLayout mc = card();
        row(mc, "Cópia de segurança manual", "", "Fazer agora", v -> doLocalBackup());
        col.addView(mc);

        col.addView(section("Importação local"));
        col.addView(note("Os arquivos importados são juntados com as notas existentes (ou, se preferir, substituem tudo)."));
        LinearLayout ic = card();
        row(ic, "Importar cópia de segurança", "Escolha um arquivo .zip de backup", "Importar", v -> pickFileRestore());
        col.addView(ic);

        col.addView(section("Caminho da cópia de segurança"));
        LinearLayout pc = card();
        LinearLayout pr = rowBase(pc);
        TextView pt = new TextView(this);
        pt.setText("Armazenamento interno"); pt.setTextColor(cText); pt.setTextSize(16);
        pr.addView(pt, weight());
        TextView ck = new TextView(this);
        ck.setText("✓"); ck.setTextColor(cAccent); ck.setTextSize(20);
        pr.addView(ck);
        col.addView(pc);
        col.addView(note("Caminho: " + LocalBackup.path()));
        LinearLayout oc = card();
        row(oc, "Salvar uma cópia em outro local", "Pen drive, cartão, outro app de arquivos", "Salvar", v -> pickFileBackup());
        col.addView(oc);

        localStatus = new TextView(this);
        localStatus.setTextColor(cAccent); localStatus.setTextSize(14);
        localStatus.setPadding(dp(6), dp(14), dp(6), 0);
        col.addView(localStatus);
    }

    LinearLayout panel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(18), dp(12), dp(18), dp(32));
        return p;
    }

    TextView title(String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextColor(cText); t.setTextSize(20); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(0, dp(10), 0, dp(14));
        return t;
    }

    TextView navItem(LinearLayout nav, String text, boolean wide, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextSize(16); t.setTextColor(cText);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        t.setGravity(wide ? Gravity.CENTER_VERTICAL : Gravity.CENTER);
        t.setOnClickListener(l);
        nav.addView(t, wide ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -2, 1f));
        return t;
    }

    void show(boolean cloudTab) {
        panelCloud.setVisibility(cloudTab ? View.VISIBLE : View.GONE);
        panelLocal.setVisibility(cloudTab ? View.GONE : View.VISIBLE);
        for (TextView t : new TextView[]{navLocal, navCloud}) {
            boolean sel = (t == navCloud) == cloudTab;
            t.setTextColor(sel ? cAccent : cText);
            t.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(14));
            g.setColor(sel ? (dark ? 0xFF1C2A3D : 0xFFDCE8FB) : 0x00000000);
            t.setBackground(g);
        }
        setTitle(cloudTab ? "Cópia de segurança em nuvem" : "Cópia de segurança local");
        refresh();
        if (cloudTab && cloud == null && DriveSync.account(this) != null && !busy) loadCloudInfo();
    }

    void doLocalBackup() {
        setBusy(true, "");
        localStatus.setText("Fazendo cópia de segurança...");
        new Thread(() -> {
            String msg;
            try { msg = "Cópia salva (" + LocalBackup.backup(this, mm -> ui.post(() -> localStatus.setText(mm))) + " arquivos)."; }
            catch (Throwable t) { msg = "Falha: " + t.getMessage(); }
            final String mm = msg;
            ui.post(() -> { setBusy(false, ""); localStatus.setText(mm); });
        }).start();
    }

    // ---------- componentes visuais ----------
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, -2, 1f); }

    TextView section(String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextColor(cSub); t.setTextSize(15); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(6), dp(22), dp(6), dp(6));
        return t;
    }
    TextView note(String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextColor(cSub); t.setTextSize(13);
        t.setPadding(dp(6), 0, dp(6), dp(10));
        return t;
    }
    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(cCard); g.setCornerRadius(dp(18));
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8); c.setLayoutParams(lp);
        return c;
    }
    LinearLayout rowBase(LinearLayout parent) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(18), dp(14), dp(18), dp(14));
        r.setMinimumHeight(dp(60));
        parent.addView(r);
        return r;
    }
    LinearLayout titleBlock(String title, String sub) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title); t.setTextColor(cText); t.setTextSize(16);
        v.addView(t);
        TextView s = new TextView(this);
        s.setText(sub); s.setTextColor(cSub); s.setTextSize(13);
        s.setVisibility(sub == null || sub.isEmpty() ? View.GONE : View.VISIBLE);
        v.addView(s);
        v.setTag(s);
        return v;
    }
    /** Linha com titulo, subtitulo e acao azul a direita. Retorna {subtitulo, acao}. */
    View[] row(LinearLayout parent, String title, String sub, String action, View.OnClickListener l) {
        LinearLayout r = rowBase(parent);
        LinearLayout tb = titleBlock(title, sub);
        r.addView(tb, weight());
        TextView a = new TextView(this);
        a.setText(action); a.setTextColor(cAccent); a.setTextSize(15); a.setTypeface(Typeface.DEFAULT_BOLD);
        a.setPadding(dp(12), dp(6), 0, dp(6));
        r.addView(a);
        r.setOnClickListener(v -> { if (!busy) l.onClick(v); });
        r.setBackground(ripple());
        return new View[]{(View) tb.getTag(), a};
    }
    TextView checkRow(LinearLayout parent, String title, View.OnClickListener l) {
        LinearLayout r = rowBase(parent);
        TextView t = new TextView(this);
        t.setText(title); t.setTextColor(cText); t.setTextSize(16);
        r.addView(t, weight());
        TextView c = new TextView(this);
        c.setText("✓"); c.setTextColor(cAccent); c.setTextSize(20);
        r.addView(c);
        r.setOnClickListener(l);
        r.setBackground(ripple());
        return c;
    }
    void divider(LinearLayout parent) {
        View d = new View(this);
        d.setBackgroundColor(dark ? 0xFF2C2C2E : 0xFFE5E5EA);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2));
        lp.leftMargin = dp(18); lp.rightMargin = dp(18);
        parent.addView(d, lp);
    }
    android.graphics.drawable.Drawable ripple() {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        return getDrawable(tv.resourceId);
    }

    // ---------- estado ----------
    void setWifiOnly(boolean w) {
        BackupCore.prefs(this).edit().putBoolean("wifi_only", w).apply();
        if (BackupCore.prefs(this).getBoolean("auto_drive", false)) BackupJobService.schedule(this, true);
        refresh();
    }

    void refresh() {
        if (localLast != null) {
            String err = BackupCore.prefs(this).getString("local_error", null);
            localLast.setText("Hora da última cópia de segurança: " + LocalBackup.last(this) + (err != null ? "\n" + err : ""));
        }
        if (accSub == null) return;
        String acc = DriveSync.account(this);
        boolean has = acc != null;
        accSub.setVisibility(View.VISIBLE);
        accSub.setText(has ? acc : "Nenhuma conta vinculada");
        accAction.setText(has ? "Desvincular" : "Vincular");
        boolean wifi = BackupCore.prefs(this).getBoolean("wifi_only", true);
        chkWifi.setVisibility(wifi ? View.VISIBLE : View.INVISIBLE);
        chkAny.setVisibility(wifi ? View.INVISIBLE : View.VISIBLE);
        float on = 1f, off = 0.4f;
        manualAction.setAlpha(has && !busy ? on : off);
        restoreAction.setAlpha(has && !busy && cloud != null ? on : off);
        lastTv.setVisibility(View.VISIBLE);
        restoreSub.setVisibility(View.VISIBLE);
        if (!has) { lastTv.setText("Vincule uma conta Google"); restoreSub.setText("Vincule uma conta Google"); }
        else if (cloud == null) { lastTv.setText("Nenhum backup ainda"); restoreSub.setText("Nenhum backup nesta conta"); }
        else {
            String w = "Último backup: " + DriveSync.when(cloud.modified);
            lastTv.setText(w);
            StringBuilder s = new StringBuilder(w);
            if (cloud.size > 0) s.append(" · ").append(DriveSync.size(cloud.size));
            if (cloud.device != null) s.append("\nAparelho: ").append(cloud.device);
            restoreSub.setText(s);
        }
    }

    void setBusy(boolean b, String msg) {
        busy = b; if (status != null && (msg != null && (!msg.isEmpty() || !b))) status.setText(msg); refresh();
        if (b) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ---------- conta ----------
    void toggleAccount() {
        if (DriveSync.account(this) != null) {
            new AlertDialog.Builder(this)
                    .setTitle("Desvincular Google Drive?")
                    .setMessage("O backup automático será desligado. Os backups já salvos continuam no seu Drive.")
                    .setPositiveButton("Desvincular", (d, w) -> {
                        BackupCore.prefs(this).edit().remove("g_account").putBoolean("auto_drive", false).apply();
                        BackupJobService.schedule(this, false);
                        auto.setChecked(false); cloud = null; status.setText(""); refresh();
                    })
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        Intent i = AccountManager.newChooseAccountIntent(null, null, new String[]{"com.google"},
                null, null, null, null);
        startActivityForResult(i, REQ_ACCOUNT);
    }

    void loadCloudInfo() {
        if (DriveSync.account(this) == null) return;
        setBusy(true, "Conectando ao Google Drive...");
        new Thread(() -> {
            String msg;
            try { cloud = DriveSync.latest(this, this); msg = ""; }
            catch (Throwable t) { cloud = null; msg = "Não foi possível acessar o Google Drive: " + t.getMessage(); }
            final String m = msg;
            ui.post(() -> setBusy(false, m));
        }).start();
    }

    // ---------- backup / restauracao ----------
    void doBackup() {
        if (DriveSync.account(this) == null) { toast("Vincule uma conta Google primeiro."); return; }
        setBusy(true, "Fazendo backup...");
        new Thread(() -> {
            String msg;
            try {
                int n = DriveSync.backup(this, this, mm -> ui.post(() -> status.setText(mm)));
                cloud = DriveSync.latest(this, this);
                msg = "Backup salvo no Google Drive (" + n + " arquivos).";
            } catch (Throwable t) { msg = "Falha no backup: " + t.getMessage(); }
            final String mm = msg;
            ui.post(() -> setBusy(false, mm));
        }).start();
    }

    void confirmRestore() {
        if (DriveSync.account(this) == null) { toast("Vincule uma conta Google primeiro."); return; }
        if (cloud == null) { toast("Nenhum backup nesta conta."); return; }
        String info = "Backup de " + DriveSync.when(cloud.modified)
                + (cloud.device != null ? "\nAparelho: " + cloud.device : "")
                + (cloud.size > 0 ? "\nTamanho: " + DriveSync.size(cloud.size) : "");
        askMode(info, merge -> doRestore(merge));
    }

    interface Mode { void go(boolean merge); }

    /** Pergunta se junta (mantendo as notas do aparelho) ou substitui tudo. */
    void askMode(String info, Mode m) {
        new AlertDialog.Builder(this)
                .setTitle("Restaurar backup")
                .setMessage(info + "\n\nJuntar: mantém as notas deste aparelho e adiciona as do backup. "
                        + "Se a mesma nota estiver nos dois, fica a versão mais recente.\n\n"
                        + "Substituir tudo: apaga as notas deste aparelho e deixa só as do backup.")
                .setPositiveButton("Juntar", (d, w) -> m.go(true))
                .setNeutralButton("Substituir tudo", (d, w) -> new AlertDialog.Builder(this)
                        .setTitle("Substituir tudo?")
                        .setMessage("As notas que existem só neste aparelho serão APAGADAS.")
                        .setPositiveButton("Substituir", (d2, w2) -> m.go(false))
                        .setNegativeButton("Cancelar", null).show())
                .setNegativeButton("Cancelar", null).show();
    }

    void doRestore(boolean merge) {
        final DriveSync.Info info = cloud;
        setBusy(true, "Baixando do Google Drive...");
        new Thread(() -> {
            try {
                int n = DriveSync.restore(this, this, info, mm -> ui.post(() -> status.setText(mm)), merge);
                ui.post(() -> restored(n));
            } catch (Throwable t) { ui.post(() -> setBusy(false, "Falha ao restaurar: " + t.getMessage())); }
        }).start();
    }

    void restored(int n) {
        setBusy(false, "Restaurado: " + n + " arquivos.");
        new AlertDialog.Builder(this)
                .setTitle("Backup restaurado")
                .setMessage(BackupCore.lastSummary + "\n\nO Samsung Notes será aberto agora.")
                .setCancelable(false)
                .setPositiveButton("Abrir notas", (d, w) -> openNotesAndExit())
                .show();
    }

    void pickFileBackup() {
        String name = "SamsungNotes-backup-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".zip";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(i, REQ_FILE_BACKUP);
    }

    boolean fileMerge = true;

    void pickFileRestore() {
        askMode("Escolha um arquivo .zip de backup.", merge -> {
            fileMerge = merge;
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
            i.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(
                    "content://com.android.externalstorage.documents/document/primary%3ADocuments%2FSamsungNotes%2Fbackup"));
            startActivityForResult(i, REQ_FILE_RESTORE);
        });
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_ACCOUNT) {
            String name = data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
            if (name != null) { DriveSync.setAccount(this, name); cloud = null; refresh(); loadCloudInfo(); }
            return;
        }
        Uri u = data.getData();
        if (u == null) return;
        if (req == REQ_FILE_BACKUP) {
            setBusy(true, "Salvando arquivo...");
            new Thread(() -> {
                String msg;
                try { msg = "Arquivo salvo (" + BackupCore.backup(this, u, null) + " arquivos)."; }
                catch (Throwable t) { msg = "Falha: " + t.getMessage(); }
                final String mm = msg; ui.post(() -> { setBusy(false, ""); localStatus.setText(mm); });
            }).start();
        } else if (req == REQ_FILE_RESTORE) {
            setBusy(true, "Restaurando...");
            new Thread(() -> {
                try { int n = BackupCore.restore(this, u, mm -> ui.post(() -> localStatus.setText(mm)), fileMerge); ui.post(() -> restored(n)); }
                catch (Throwable t) { ui.post(() -> setBusy(false, "Falha ao restaurar: " + t.getMessage())); }
            }).start();
        }
    }

    void openNotesAndExit() {
        Intent i = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); startActivity(i); }
        finishAndRemoveTask();
        ui.postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 500);
    }
}
