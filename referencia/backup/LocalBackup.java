package fix.backup;

import android.content.Context;
import android.os.Environment;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Copia de seguranca local em Documentos/SamsungNotes/backup (guarda as 5 mais recentes). */
public final class LocalBackup {
    static final int KEEP = 5;

    public static File dir() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SamsungNotes/backup");
    }

    public static String path() { return dir().getAbsolutePath(); }

    public static int backup(Context c, BackupCore.Progress p) throws IOException {
        synchronized (BackupCore.LOCK) { return backupLocked(c, p); }
    }

    static int backupLocked(Context c, BackupCore.Progress p) throws IOException {
        File d = dir();
        if (!d.isDirectory() && !d.mkdirs()) throw new IOException("Não foi possível criar a pasta " + path());
        String name = "SamsungNotes-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".zip";
        File tmp = new File(d, name + ".tmp");
        int n;
        try (OutputStream o = new FileOutputStream(tmp)) { n = BackupCore.backup(c, o, p); }
        File out = new File(d, name);
        if (!tmp.renameTo(out)) throw new IOException("Não foi possível salvar o backup");
        BackupCore.prefs(c).edit().putLong("local_last", System.currentTimeMillis()).apply();
        prune(d);
        return n;
    }

    static void prune(File d) {
        File[] fs = d.listFiles((x, nm) -> nm.startsWith("SamsungNotes-") && nm.endsWith(".zip"));
        if (fs == null || fs.length <= KEEP) return;
        Arrays.sort(fs, (a, b) -> b.getName().compareTo(a.getName()));
        for (int i = KEEP; i < fs.length; i++) fs[i].delete();
    }

    public static String last(Context c) {
        long t = BackupCore.prefs(c).getLong("local_last", 0);
        return t == 0 ? "nunca" : new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", new Locale("pt", "BR")).format(new Date(t));
    }
}
