package fix.backup;

import android.accounts.*;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/**
 * Backup na nuvem do Google Drive usando a conta Google do aparelho.
 * O arquivo fica em "Meu Drive/Samsung Notes Backup". Permissao drive.file: o app so enxerga
 * os arquivos que ele mesmo criou.
 */
public final class DriveSync {
    static final String SCOPE = "oauth2:https://www.googleapis.com/auth/drive.file";
    static final String FOLDER = "Samsung Notes Backup";
    static final String NAME = "samsung-notes-backup.zip";
    static final String API = "https://www.googleapis.com/drive/v3/files";
    static final String UPLOAD = "https://www.googleapis.com/upload/drive/v3/files";

    public static final class Info {
        public String id; public long size; public Date modified; public String device; public int files;
    }

    public static String account(Context c) { return BackupCore.prefs(c).getString("g_account", null); }

    public static void setAccount(Context c, String name) {
        BackupCore.prefs(c).edit().putString("g_account", name).apply();
    }

    static Account acc(Context c) throws IOException {
        String n = account(c);
        if (n == null) throw new IOException("Escolha uma conta Google primeiro");
        return new Account(n, "com.google");
    }

    /** Pega o token de acesso. Com activity, o Android mostra a tela de permissao na primeira vez. */
    static String token(Context c, Activity a) throws Exception {
        AccountManager am = AccountManager.get(c);
        AccountManagerFuture<Bundle> f = a != null
                ? am.getAuthToken(acc(c), SCOPE, null, a, null, null)
                : am.getAuthToken(acc(c), SCOPE, null, true, null, null);
        Bundle b = f.getResult();
        String t = b.getString(AccountManager.KEY_AUTHTOKEN);
        if (t == null) throw new IOException("Permissão do Google não concedida");
        return t;
    }

    static void invalidate(Context c, String t) {
        AccountManager.get(c).invalidateAuthToken("com.google", t);
    }

    interface Call<T> { T run(String token) throws Exception; }

    /** Executa a chamada e, se o token expirou (401), pega outro e tenta de novo. */
    static <T> T withToken(Context c, Activity a, Call<T> call) throws Exception {
        String t = token(c, a);
        try { return call.run(t); }
        catch (HttpError e) {
            if (e.code != 401) throw e;
            invalidate(c, t);
            return call.run(token(c, a));
        }
    }

    static final class HttpError extends IOException {
        final int code;
        HttpError(int code, String body) { super(explain(code, body)); this.code = code; }
    }

    static String explain(int code, String body) {
        String b = body == null ? "" : body;
        if (code == 403 && b.contains("accessNotConfigured"))
            return "A Google Drive API não está ativada no seu projeto do Google Cloud.";
        if (code == 403 && b.contains("storageQuotaExceeded"))
            return "Seu Google Drive está sem espaço.";
        if (code == 401 || b.contains("UNREGISTERED_ON_API_CONSOLE") || b.contains("unregistered"))
            return "App não autorizado no Google Cloud (confira o pacote e o SHA-1).";
        return "Erro do Google Drive (" + code + "): " + (b.length() > 300 ? b.substring(0, 300) : b);
    }

    static HttpURLConnection open(String url, String method, String token) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setRequestMethod(method);
        h.setConnectTimeout(30000);
        h.setReadTimeout(120000);
        h.setRequestProperty("Authorization", "Bearer " + token);
        return h;
    }

    static String read(HttpURLConnection h) throws IOException {
        int code = h.getResponseCode();
        InputStream in = code >= 400 ? h.getErrorStream() : h.getInputStream();
        String body = "";
        if (in != null) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int r;
            while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
            in.close();
            body = bo.toString("UTF-8");
        }
        if (code >= 400) throw new HttpError(code, body);
        return body;
    }

    /** Ultimo backup salvo no Drive desta conta (ou null se nao existir). */
    public static Info latest(Context c, Activity a) throws Exception {
        return withToken(c, a, t -> {
            String q = URLEncoder.encode("name='" + NAME + "' and trashed=false", "UTF-8");
            String url = API + "?spaces=drive&orderBy=modifiedTime%20desc&pageSize=10&q=" + q
                    + "&fields=" + URLEncoder.encode("files(id,size,modifiedTime,appProperties)", "UTF-8");
            JSONArray arr = new JSONObject(read(open(url, "GET", t))).optJSONArray("files");
            if (arr == null || arr.length() == 0) return null;
            JSONObject o = arr.getJSONObject(0);
            Info i = new Info();
            i.id = o.getString("id");
            i.size = o.optLong("size", 0);
            i.modified = parseDate(o.optString("modifiedTime", null));
            JSONObject ap = o.optJSONObject("appProperties");
            if (ap != null) { i.device = ap.optString("device", null); i.files = ap.optInt("files", 0); }
            return i;
        });
    }

    static Date parseDate(String s) {
        if (s == null) return null;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(s.length() >= 19 ? s.substring(0, 19) : s);
        } catch (Exception e) { return null; }
    }

    public static String device() {
        String m = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER;
        String model = Build.MODEL == null ? "" : Build.MODEL;
        return model.toLowerCase(Locale.ROOT).startsWith(m.toLowerCase(Locale.ROOT)) ? model : (m + " " + model).trim();
    }

    /** Cria o backup e envia para o Drive, substituindo o anterior. Retorna o numero de arquivos. */
    public static int backup(Context c, Activity a, BackupCore.Progress p) throws Exception {
        synchronized (BackupCore.LOCK) { return backupLocked(c, a, p); }
    }

    static int backupLocked(Context c, Activity a, BackupCore.Progress p) throws Exception {
        if (p != null) p.update("Conectando ao Google Drive...");
        token(c, a); // pede a permissao antes de gastar tempo montando o zip
        File zip = BackupCore.tmpFile(c, "drive-backup-");
        if (p != null) p.update("Preparando o backup...");
        int n;
        try (OutputStream o = new FileOutputStream(zip)) { n = BackupCore.backup(c, o, p); }
        try {
            final int files = n;
            withToken(c, a, t -> { upload(c, a, t, zip, files, p); return null; });
        } finally { zip.delete(); }
        return n;
    }

    /** Acha ou cria a pasta "Samsung Notes Backup" no Meu Drive. */
    static String folder(String t) throws Exception {
        String q = URLEncoder.encode("name='" + FOLDER + "' and mimeType='application/vnd.google-apps.folder' and trashed=false", "UTF-8");
        JSONArray arr = new JSONObject(read(open(API + "?spaces=drive&fields=files(id)&q=" + q, "GET", t))).optJSONArray("files");
        if (arr != null && arr.length() > 0) return arr.getJSONObject(0).getString("id");
        HttpURLConnection h = open(API + "?fields=id", "POST", t);
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        byte[] body = new JSONObject().put("name", FOLDER).put("mimeType", "application/vnd.google-apps.folder")
                .toString().getBytes("UTF-8");
        h.setFixedLengthStreamingMode(body.length);
        try (OutputStream o = h.getOutputStream()) { o.write(body); }
        return new JSONObject(read(h)).getString("id");
    }

    static void upload(Context c, Activity a, String t, File zip, int files, BackupCore.Progress p) throws Exception {
        Info old = latest(c, a);
        JSONObject meta = new JSONObject();
        JSONObject ap = new JSONObject();
        ap.put("device", device()); ap.put("files", String.valueOf(files));
        meta.put("appProperties", ap);
        String url; String method;
        if (old == null) {
            meta.put("name", NAME);
            meta.put("parents", new JSONArray().put(folder(t)));
            url = UPLOAD + "?uploadType=resumable&fields=id"; method = "POST";
        } else {
            url = UPLOAD + "/" + old.id + "?uploadType=resumable&fields=id"; method = "PATCH";
        }
        HttpURLConnection h = open(url, method.equals("PATCH") ? "POST" : method, t);
        if (method.equals("PATCH")) h.setRequestProperty("X-HTTP-Method-Override", "PATCH");
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        h.setRequestProperty("X-Upload-Content-Type", "application/zip");
        h.setRequestProperty("X-Upload-Content-Length", String.valueOf(zip.length()));
        byte[] mb = meta.toString().getBytes("UTF-8");
        h.setFixedLengthStreamingMode(mb.length);
        try (OutputStream o = h.getOutputStream()) { o.write(mb); }
        read(h);
        String session = h.getHeaderField("Location");
        if (session == null) throw new IOException("O Google Drive não iniciou o envio");

        long total = zip.length(), sent = 0;
        HttpURLConnection u = (HttpURLConnection) new URL(session).openConnection();
        u.setRequestMethod("PUT");
        u.setConnectTimeout(30000); u.setReadTimeout(300000);
        u.setDoOutput(true);
        u.setRequestProperty("Content-Type", "application/zip");
        u.setFixedLengthStreamingMode(total);
        byte[] buf = new byte[1 << 16]; int r; long lastPct = -1;
        try (InputStream in = new FileInputStream(zip); OutputStream o = u.getOutputStream()) {
            while ((r = in.read(buf)) > 0) {
                o.write(buf, 0, r); sent += r;
                long pct = total == 0 ? 100 : sent * 100 / total;
                if (p != null && pct != lastPct) { lastPct = pct; p.update("Enviando para o Google Drive... " + pct + "%"); }
            }
        }
        read(u);
    }

    /** Baixa o ultimo backup do Drive e restaura. */
    public static int restore(Context c, Activity a, Info info, BackupCore.Progress p, boolean merge) throws Exception {
        synchronized (BackupCore.LOCK) { return restoreLocked(c, a, info, p, merge); }
    }

    static int restoreLocked(Context c, Activity a, Info info, BackupCore.Progress p, boolean merge) throws Exception {
        File zip = BackupCore.tmpFile(c, "drive-restore-");
        withToken(c, a, t -> {
            HttpURLConnection h = open(API + "/" + info.id + "?alt=media", "GET", t);
            int code = h.getResponseCode();
            if (code >= 400) read(h);
            long total = h.getContentLengthLong() > 0 ? h.getContentLengthLong() : info.size, got = 0, last = -1;
            byte[] buf = new byte[1 << 16]; int r;
            try (InputStream in = h.getInputStream(); OutputStream o = new FileOutputStream(zip)) {
                while ((r = in.read(buf)) > 0) {
                    o.write(buf, 0, r); got += r;
                    long pct = total > 0 ? got * 100 / total : -1;
                    if (p != null && pct != last) { last = pct; p.update("Baixando do Google Drive... " + (pct >= 0 ? pct + "%" : (got / 1024) + " KB")); }
                }
            }
            return null;
        });
        try (InputStream in = new FileInputStream(zip)) { return BackupCore.restore(c, in, p, merge); }
        finally { zip.delete(); }
    }

    public static String size(long b) {
        if (b <= 0) return "";
        if (b < 1024 * 1024) return String.format(Locale.US, "%.0f KB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(Locale.US, "%.2f GB", b / 1073741824.0);
    }

    public static String when(Date d) {
        return d == null ? "?" : new SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", new Locale("pt", "BR")).format(d);
    }
}
