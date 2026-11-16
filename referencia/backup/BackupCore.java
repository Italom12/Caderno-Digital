package fix.backup;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Process;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.zip.*;

/** Cria e restaura um backup .zip com todos os dados do app (notas, pastas, anexos, configurações). */
public final class BackupCore {
    public static final String PREFS = "fix_backup";
    static final String MARKER = "notes_backup_info.txt";
    // pastas do diretorio de dados do app que nao entram no backup
    static final Set<String> SKIP_TOP = new HashSet<>(Arrays.asList(
            "cache", "code_cache", "lib", "restore_tmp", "restore_old", "fix_tmp"));
    static final String OWN_PREFS = "shared_prefs/" + PREFS + ".xml";

    public interface Progress { void update(String msg); }

    /** Impede dois backups/restauracoes ao mesmo tempo (manual + automatico). */
    public static final Object LOCK = new Object();

    /** Pasta temporaria propria (fora do cache, que o Samsung Notes limpa sozinho). */
    public static File tmpFile(Context c, String prefix) throws IOException {
        File d = new File(dataDir(c), "fix_tmp");
        if (!d.isDirectory() && !d.mkdirs()) throw new IOException("Não foi possível criar a pasta temporária");
        File[] old = d.listFiles();
        long now = System.currentTimeMillis();
        if (old != null) for (File f : old) if (now - f.lastModified() > 6L * 3600 * 1000) f.delete();
        return File.createTempFile(prefix, ".zip", d);
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static File dataDir(Context c) { return new File(c.getApplicationInfo().dataDir); }

    /** Grava o backup completo no destino (por exemplo um arquivo no Google Drive). Retorna o numero de arquivos. */
    public static int backup(Context c, Uri dest, Progress p) throws IOException {
        OutputStream raw = c.getContentResolver().openOutputStream(dest, "wt");
        if (raw == null) throw new IOException("Não foi possível abrir o destino");
        return backup(c, raw, p);
    }

    public static int backup(Context c, OutputStream raw, Progress p) throws IOException {
        File root = dataDir(c);
        List<String> files = new ArrayList<>();
        File[] tops = root.listFiles();
        if (tops != null) for (File t : tops) {
            if (SKIP_TOP.contains(t.getName())) continue;
            collect(root, t, files);
        }
        files.remove(OWN_PREFS);
        int n = 0;
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(raw, 1 << 16))) {
            zip.putNextEntry(new ZipEntry(MARKER));
            String info = "Backup do Samsung Notes\napp=" + c.getPackageName() + "\ndata="
                    + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())
                    + "\narquivos=" + files.size() + "\n";
            zip.write(info.getBytes("UTF-8"));
            zip.closeEntry();
            byte[] buf = new byte[1 << 16];
            for (String rel : files) {
                File f = new File(root, rel);
                if (!f.isFile()) continue;
                ZipEntry e = new ZipEntry("data/" + rel);
                e.setTime(f.lastModified());
                zip.putNextEntry(e);
                try (InputStream in = new FileInputStream(f)) {
                    int r; while ((r = in.read(buf)) > 0) zip.write(buf, 0, r);
                } catch (IOException ignored) { /* arquivo sumiu durante o backup */ }
                zip.closeEntry();
                n++;
                if (p != null && n % 50 == 0) p.update("Copiando arquivos... " + n + "/" + files.size());
            }
        }
        return n;
    }

    static void collect(File root, File f, List<String> out) {
        if (f.isDirectory()) {
            File[] ch = f.listFiles();
            if (ch != null) for (File x : ch) collect(root, x, out);
        } else if (f.isFile()) {
            out.add(root.toURI().relativize(f.toURI()).getPath());
        }
    }

    /** Restaura o backup. Fecha o app principal antes de substituir os dados. */
    public static int restore(Context c, Uri src, Progress p, boolean merge) throws IOException {
        InputStream raw = c.getContentResolver().openInputStream(src);
        if (raw == null) throw new IOException("Não foi possível abrir o arquivo de backup");
        return restore(c, raw, p, merge);
    }

    /** Ultimo resumo da juncao (notas adicionadas/atualizadas). */
    public static String lastSummary = "";

    public static int restore(Context c, InputStream raw, Progress p, boolean merge) throws IOException {
        File root = dataDir(c);
        File tmp = new File(root, "restore_tmp");
        deleteRec(tmp);
        if (!tmp.mkdirs()) throw new IOException("Sem espaço para restaurar");
        int n = 0; boolean marker = false;
        String canonTmp = tmp.getCanonicalPath() + File.separator;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(raw, 1 << 16))) {
            ZipEntry e; byte[] buf = new byte[1 << 16];
            while ((e = zip.getNextEntry()) != null) {
                String name = e.getName();
                if (name.equals(MARKER)) { marker = true; continue; }
                if (!name.startsWith("data/") || e.isDirectory()) continue;
                String rel = name.substring(5);
                File out = new File(tmp, rel);
                if (!out.getCanonicalPath().startsWith(canonTmp)) continue; // protege contra caminhos invalidos
                out.getParentFile().mkdirs();
                try (OutputStream o = new FileOutputStream(out)) {
                    int r; while ((r = zip.read(buf)) > 0) o.write(buf, 0, r);
                }
                if (e.getTime() > 0) out.setLastModified(e.getTime());
                n++;
                if (p != null && n % 50 == 0) p.update("Baixando e extraindo... " + n);
            }
        }
        if (!marker || n == 0) { deleteRec(tmp); throw new IOException("Este arquivo não é um backup do Samsung Notes"); }

        if (p != null) p.update("Fechando o app de notas...");
        killOtherProcesses(c);

        if (merge) {
            Merge m = new Merge(root, tmp, p);
            m.run();
            lastSummary = m.added + " notas adicionadas, " + m.updated + " atualizadas. As notas deste aparelho foram mantidas.";
        } else {
            // troca os dados antigos pelos restaurados
            File[] tops = root.listFiles();
            if (tops != null) for (File t : tops) {
                String nm = t.getName();
                if (SKIP_TOP.contains(nm)) continue;
                if (nm.equals("shared_prefs")) {
                    File[] ps = t.listFiles();
                    if (ps != null) for (File x : ps) if (!x.getName().equals(PREFS + ".xml")) deleteRec(x);
                } else deleteRec(t);
            }
            File[] restored = tmp.listFiles();
            if (restored != null) for (File t : restored) moveInto(t, new File(root, t.getName()));
            lastSummary = "Dados substituídos pelos do backup.";
        }
        deleteRec(tmp);
        return n;
    }

    static void moveInto(File from, File to) throws IOException {
        if (from.isDirectory()) {
            to.mkdirs();
            File[] ch = from.listFiles();
            if (ch != null) for (File x : ch) moveInto(x, new File(to, x.getName()));
            from.delete();
        } else {
            if (to.exists()) to.delete();
            if (!from.renameTo(to)) throw new IOException("Falha ao mover " + to.getName());
        }
    }

    static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) { File[] ch = f.listFiles(); if (ch != null) for (File x : ch) deleteRec(x); }
        f.delete();
    }

    static void killOtherProcesses(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return;
        List<ActivityManager.RunningAppProcessInfo> list = am.getRunningAppProcesses();
        if (list == null) return;
        int me = Process.myPid();
        for (ActivityManager.RunningAppProcessInfo i : list) {
            if (i.pid != me && i.uid == Process.myUid()) Process.killProcess(i.pid);
        }
        try { Thread.sleep(800); } catch (InterruptedException ignored) {}
    }

    public static String now() {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("pt", "BR")).format(new Date());
    }
}
