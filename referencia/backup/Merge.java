package fix.backup;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

/**
 * Junta um backup extraido (pasta tmp) com os dados atuais do app, sem apagar as notas do aparelho.
 * - Nota so no backup: adicionada. Nota so no aparelho: mantida.
 * - Mesma nota (mesmo UUID) nos dois: fica a versao com lastModifiedAt mais recente.
 * - Pastas/categorias e demais registros com UUID: adicionados se faltarem.
 * - Arquivos: copiados se faltarem; os arquivos das notas atualizadas pelo backup sao substituidos.
 */
final class Merge {
    static final String[] DOC_COLS = {"sdocUUID", "documentUUID", "docUUID"};
    static final Set<String> SKIP_TABLES = new HashSet<>(Arrays.asList(
            "sqlite_sequence", "android_metadata", "room_master_table", "sqlite_stat1", "sqlite_stat4"));
    static final String[] DB_SIDE = {"", "-wal", "-shm", "-journal"};

    final File root, tmp;
    final BackupCore.Progress p;
    /** UUIDs das notas que vem do backup (novas ou mais recentes). */
    final Set<String> importDocs = new HashSet<>();
    /** UUIDs das notas do aparelho que serao trocadas pela versao do backup. */
    final Set<String> replaceDocs = new HashSet<>();
    /** Caminhos (relativos) de arquivos das notas atualizadas, que devem ser sobrescritos. */
    final Set<String> overwrite = new HashSet<>();
    int added, updated;

    Merge(File root, File tmp, BackupCore.Progress p) { this.root = root; this.tmp = tmp; this.p = p; }

    void run() throws IOException {
        File bakDbs = new File(tmp, "databases"), liveDbs = new File(root, "databases");
        // 1) descobre quais notas importar a partir do sdoc.db
        File bakSdoc = new File(bakDbs, "sdoc.db"), liveSdoc = new File(liveDbs, "sdoc.db");
        if (bakSdoc.isFile() && liveSdoc.isFile()) planDocs(liveSdoc, bakSdoc);
        // 2) junta cada banco de dados
        File[] dbs = bakDbs.listFiles();
        if (dbs != null) for (File b : dbs) {
            String n = b.getName();
            if (n.endsWith("-wal") || n.endsWith("-shm") || n.endsWith("-journal") || !b.isFile()) continue;
            File live = new File(liveDbs, n);
            if (!live.isFile()) { // banco que nao existe aqui: copia inteiro
                liveDbs.mkdirs();
                for (String s : DB_SIDE) { File f = new File(bakDbs, n + s); if (f.isFile()) copy(f, new File(liveDbs, n + s), true); }
                continue;
            }
            if (p != null) p.update("Juntando " + n + "...");
            try { mergeDb(live, b); } catch (Exception e) { android.util.Log.e("BackupMerge", "merge " + n, e); }
        }
        // 3) arquivos: copia os que faltam; sobrescreve os das notas atualizadas
        if (p != null) p.update("Copiando arquivos das notas...");
        copyTree(tmp, root, "");
    }

    void copyTree(File from, File to, String rel) throws IOException {
        File[] ch = from.listFiles();
        if (ch == null) return;
        for (File f : ch) {
            String r = rel.isEmpty() ? f.getName() : rel + "/" + f.getName();
            if (r.equals("databases")) continue; // ja tratado
            File dst = new File(to, f.getName());
            if (f.isDirectory()) { dst.mkdirs(); copyTree(f, dst, r); }
            else {
                boolean force = false;
                for (String o : overwrite) if (r.equals(o) || r.startsWith(o + "/")) { force = true; break; }
                if (force || !dst.exists()) copy(f, dst, true);
            }
        }
    }

    static void copy(File a, File b, boolean overwrite) throws IOException {
        if (b.exists() && !overwrite) return;
        b.getParentFile().mkdirs();
        try (InputStream in = new FileInputStream(a); OutputStream o = new FileOutputStream(b)) {
            byte[] buf = new byte[1 << 16]; int r;
            while ((r = in.read(buf)) > 0) o.write(buf, 0, r);
        }
        b.setLastModified(a.lastModified());
    }

    // ---------- notas ----------
    void planDocs(File live, File bak) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(live.getPath(), null, SQLiteDatabase.OPEN_READONLY);
        try {
            db.execSQL("ATTACH DATABASE ? AS bak", new Object[]{bak.getPath()});
            boolean hasMod = cols(db, "bak", "sdoc").contains("lastModifiedAt") && cols(db, "main", "sdoc").contains("lastModifiedAt");
            try (Cursor c = db.rawQuery("SELECT b.UUID, " + (hasMod ? "b.lastModifiedAt, m.lastModifiedAt" : "0, 0")
                    + ", m.UUID, b.filePath, b.absolutePath FROM bak.sdoc b LEFT JOIN main.sdoc m ON m.UUID = b.UUID", null)) {
                while (c.moveToNext()) {
                    String u = c.getString(0);
                    if (u == null || u.isEmpty()) continue;
                    boolean exists = !c.isNull(3);
                    if (!exists) { importDocs.add(u); added++; }
                    else if (c.getLong(1) > c.getLong(2)) {
                        importDocs.add(u); replaceDocs.add(u); updated++;
                        addOverwrite(c.getString(4)); addOverwrite(c.getString(5));
                    }
                }
            } catch (Exception e) { // banco sem absolutePath, por exemplo
                importDocs.clear(); replaceDocs.clear(); added = updated = 0;
                try (Cursor c = db.rawQuery("SELECT b.UUID, m.UUID, b.filePath FROM bak.sdoc b LEFT JOIN main.sdoc m ON m.UUID = b.UUID", null)) {
                    while (c.moveToNext()) if (c.isNull(1) && c.getString(0) != null) { importDocs.add(c.getString(0)); added++; }
                }
            }
            // arquivos de anexos das notas atualizadas
            if (!replaceDocs.isEmpty() && tableExists(db, "bak", "content")) {
                Set<String> cc = cols(db, "bak", "content");
                if (cc.contains("sdocUUID")) {
                    String sel = (cc.contains("filePath") ? "filePath" : "NULL") + ", " + (cc.contains("_data") ? "_data" : "NULL");
                    try (Cursor c = db.rawQuery("SELECT sdocUUID, " + sel + " FROM bak.content", null)) {
                        while (c.moveToNext()) if (replaceDocs.contains(c.getString(0))) { addOverwrite(c.getString(1)); addOverwrite(c.getString(2)); }
                    }
                }
            }
        } finally { db.close(); }
    }

    void addOverwrite(String path) {
        if (path == null || path.isEmpty()) return;
        String rp = root.getPath();
        String rel = null;
        if (path.startsWith(rp + "/")) rel = path.substring(rp.length() + 1);
        else {
            int i = path.indexOf("/com.samsung.android.app.notes/");
            if (i >= 0) rel = path.substring(i + "/com.samsung.android.app.notes/".length());
        }
        if (rel != null && !rel.isEmpty() && !rel.startsWith("databases")) overwrite.add(rel);
    }

    // ---------- bancos ----------
    void mergeDb(File live, File bak) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(live.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
        try {
            db.execSQL("ATTACH DATABASE ? AS bak", new Object[]{bak.getPath()});
            db.execSQL("CREATE TEMP TABLE IF NOT EXISTS fix_imp(u TEXT PRIMARY KEY)");
            db.execSQL("CREATE TEMP TABLE IF NOT EXISTS fix_rep(u TEXT PRIMARY KEY)");
            db.execSQL("DELETE FROM fix_imp"); db.execSQL("DELETE FROM fix_rep");
            db.beginTransaction();
            try {
                for (String u : importDocs) db.execSQL("INSERT OR IGNORE INTO fix_imp VALUES (?)", new Object[]{u});
                for (String u : replaceDocs) db.execSQL("INSERT OR IGNORE INTO fix_rep VALUES (?)", new Object[]{u});
                List<String> tables = new ArrayList<>();
                try (Cursor c = db.rawQuery("SELECT name FROM bak.sqlite_master WHERE type='table'", null)) {
                    while (c.moveToNext()) tables.add(c.getString(0));
                }
                // apaga a versao antiga das notas que serao atualizadas
                if (!replaceDocs.isEmpty()) for (String t : tables) {
                    if (SKIP_TABLES.contains(t) || !tableExists(db, "main", t)) continue;
                    Set<String> mc = cols(db, "main", t);
                    String dc = t.equals("sdoc") || t.equals("new_sdoc") ? "UUID" : docCol(mc);
                    if (dc != null) db.execSQL("DELETE FROM main." + q(t) + " WHERE " + q(dc) + " IN (SELECT u FROM fix_rep)");
                }
                for (String t : tables) {
                    if (SKIP_TABLES.contains(t) || t.startsWith("sqlite_") || !tableExists(db, "main", t)) continue;
                    mergeTable(db, t);
                }
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        } finally { db.close(); }
    }

    void mergeTable(SQLiteDatabase db, String t) {
        List<String[]> info = new ArrayList<>(); // nome, pk
        try (Cursor c = db.rawQuery("PRAGMA main.table_info(" + q(t) + ")", null)) {
            while (c.moveToNext()) info.add(new String[]{c.getString(1), String.valueOf(c.getInt(5))});
        }
        Set<String> bc = cols(db, "bak", t);
        List<String> common = new ArrayList<>(); List<String> pk = new ArrayList<>();
        for (String[] i : info) if (bc.contains(i[0])) { common.add(i[0]); if (!"0".equals(i[1])) pk.add(i[0]); }
        if (common.isEmpty()) return;
        boolean autoId = pk.size() == 1 && pk.get(0).equals("_id");
        List<String> ins = new ArrayList<>(common);
        if (autoId) ins.remove("_id");
        if (ins.isEmpty()) return;
        StringBuilder cl = new StringBuilder();
        for (String c : ins) { if (cl.length() > 0) cl.append(", "); cl.append(q(c)); }
        Set<String> cs = new HashSet<>(common);
        String where;
        if (t.equals("sdoc") || t.equals("new_sdoc")) where = "UUID IN (SELECT u FROM fix_imp)";
        else if (docCol(cs) != null) where = q(docCol(cs)) + " IN (SELECT u FROM fix_imp)";
        else if (cs.contains("UUID")) where = "UUID NOT IN (SELECT UUID FROM main." + q(t) + " WHERE UUID IS NOT NULL)";
        else if (!autoId && !pk.isEmpty()) where = "1"; // chave natural: INSERT OR IGNORE resolve
        else return; // sem como identificar duplicados (caches, indices de busca): mantem o do aparelho
        db.execSQL("INSERT OR IGNORE INTO main." + q(t) + " (" + cl + ") SELECT " + cl + " FROM bak." + q(t) + " WHERE " + where);
    }

    static String docCol(Set<String> cols) {
        for (String d : DOC_COLS) if (cols.contains(d)) return d;
        return null;
    }

    static Set<String> cols(SQLiteDatabase db, String schema, String t) {
        Set<String> s = new HashSet<>();
        try (Cursor c = db.rawQuery("PRAGMA " + schema + ".table_info(" + q(t) + ")", null)) {
            while (c.moveToNext()) s.add(c.getString(1));
        }
        return s;
    }

    static boolean tableExists(SQLiteDatabase db, String schema, String t) {
        try (Cursor c = db.rawQuery("SELECT 1 FROM " + schema + ".sqlite_master WHERE type='table' AND name=?", new String[]{t})) {
            return c.moveToFirst();
        }
    }

    static String q(String id) { return "\"" + id.replace("\"", "\"\"") + "\""; }
}
