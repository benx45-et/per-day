package com.perday.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Local SQLite database. Keys starting with "local." stay on this phone;
 * all other keys are synced for signed-in users.
 */
final class Store implements Core.Memory {
    static final String[] STATUSES = {"Not learned", "Learning", "Learned", "Needs review"};
    private static SQLiteOpenHelper helper;

    final List<Core.Item> all = new ArrayList<>();
    private final Context context;
    private final SQLiteDatabase db;

    Store(Context c) {
        context = c.getApplicationContext();
        synchronized (Store.class) {
            if (helper == null) helper = new SQLiteOpenHelper(context, "perday.db", null, 1) {
                @Override public void onCreate(SQLiteDatabase d) {
                    d.execSQL("CREATE TABLE kv (key TEXT PRIMARY KEY, value TEXT NOT NULL, updated INTEGER NOT NULL)");
                    d.execSQL("CREATE TABLE history (item TEXT, event TEXT, at INTEGER, UNIQUE(item, event, at))");
                }
                @Override public void onUpgrade(SQLiteDatabase d, int from, int to) {}
            };
        }
        db = helper.getWritableDatabase();
        load();
    }

    /** Bundled items, replaced or extended by the downloaded library, then the user's own. */
    void load() {
        Map<String, Core.Item> items = new LinkedHashMap<>();
        try {
            read(context.getAssets().open("content.txt"), items);
        } catch (IOException e) {
            throw new IllegalStateException("content.txt is missing", e);
        }
        try {
            read(context.openFileInput("library.txt"), items);
        } catch (IOException e) {
            // nothing downloaded yet
        }
        all.clear();
        all.addAll(items.values());
        try (Cursor q = db.rawQuery("SELECT value FROM kv WHERE key LIKE 'item.%' AND value != '' ORDER BY key", null)) {
            while (q.moveToNext()) all.add(new Core.Item(q.getString(0)));
        }
    }

    private void read(InputStream in, Map<String, Core.Item> into) throws IOException {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                Core.Item item = new Core.Item(line);
                into.put(item.id, item);
            }
        }
    }

    void saveLibrary(String lines) throws IOException {
        try (OutputStream out = context.openFileOutput("library.txt", Context.MODE_PRIVATE)) {
            out.write(lines.getBytes(StandardCharsets.UTF_8));
        }
        load();
    }

    String string(String key, String fallback) {
        try (Cursor q = db.rawQuery("SELECT value FROM kv WHERE key = ?", new String[] {key})) {
            return q.moveToFirst() ? q.getString(0) : fallback;
        }
    }

    private void write(String key, String value, long updated) {
        ContentValues v = new ContentValues();
        v.put("key", key);
        v.put("value", value);
        v.put("updated", updated);
        db.insertWithOnConflict("kv", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    void set(String key, String value) {
        if (!value.equals(string(key, null))) write(key, value, System.currentTimeMillis());
    }

    @Override public int get(String key, int fallback) {
        String s = string(key, null);
        return s == null ? fallback : Integer.parseInt(s);
    }

    @Override public void put(String key, int value) { set(key, String.valueOf(value)); }

    static int today() { return (int) LocalDate.now().toEpochDay(); }

    /** Guest until an administrator has approved the signed-in account. */
    boolean guest() { return !string("local.status", "").equals("approved"); }

    int level(String category) { return get("level." + category, 0); }

    List<Core.Item> pool(String category) {
        return Core.pool(all, category, level(category), guest());
    }

    Core.Item current(String category) {
        List<Core.Item> p = pool(category);
        if (p.isEmpty()) return null;
        return p.get(Core.cursor(this, category, level(category), today()) % p.size());
    }

    void move(String category, int delta) {
        Core.move(this, category, level(category), today(), delta);
    }

    String badge(String category) {
        return Core.badge(this, category, level(category), today());
    }

    Core.Item find(String id) {
        for (Core.Item i : all) if (i.id.equals(id)) return i;
        return null;
    }

    // ---- own items ----

    int ownCount(String category) {
        int n = 0;
        for (Core.Item i : all) if (Core.isOwn(i) && i.category.equals(category)) n++;
        return n;
    }

    /** fields: title, kind, main, second, third, example. id is null for a new item. */
    void saveOwn(String id, String category, int level, String[] fields) {
        if (id == null) id = "u-" + UUID.randomUUID();
        StringBuilder line = new StringBuilder(id + "~" + category + "~" + level);
        for (String f : fields) line.append('~').append(Core.clean(f));
        set("item." + id, line.toString());
        load();
    }

    void deleteOwn(String id) {
        set("item." + id, ""); // an empty value also deletes it on other devices
        load();
    }

    // ---- bookmarks, status, history ----

    boolean saved(String id) { return get("saved." + id, 0) == 1; }
    void toggleSaved(String id) { put("saved." + id, saved(id) ? 0 : 1); }
    int status(String id) { return get("status." + id, 0); }

    void setStatus(String id, int status) {
        put("status." + id, status);
        log(id, STATUSES[status]);
    }

    void log(String item, String event) {
        db.execSQL("INSERT OR IGNORE INTO history VALUES (?, ?, ?)",
                new Object[] {item, event, System.currentTimeMillis()});
    }

    /** "Opened" is recorded at most once a day for each item. */
    void opened(String item) {
        long dayAgo = System.currentTimeMillis() - 86_400_000L;
        try (Cursor q = db.rawQuery("SELECT 1 FROM history WHERE item = ? AND event = 'Opened' AND at > ?",
                new String[] {item, String.valueOf(dayAgo)})) {
            if (!q.moveToFirst()) log(item, "Opened");
        }
    }

    int reviews(String item) {
        try (Cursor q = db.rawQuery("SELECT COUNT(*) FROM history WHERE item = ? AND event = 'Reviewed'",
                new String[] {item})) {
            q.moveToFirst();
            return q.getInt(0);
        }
    }

    /** Newest first. item == null means all items. */
    List<String> history(String item, int limit) {
        List<String> out = new ArrayList<>();
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        String where = item == null ? "" : " WHERE item = ?";
        String[] args = item == null ? null : new String[] {item};
        try (Cursor q = db.rawQuery("SELECT item, event, at FROM history" + where
                + " ORDER BY at DESC LIMIT " + limit, args)) {
            while (q.moveToNext()) {
                Core.Item i = find(q.getString(0));
                String name = item == null && i != null ? i.title + " · " : "";
                out.add(name + q.getString(1) + " · " + format.format(new Date(q.getLong(2))));
            }
        }
        return out;
    }

    /** Days in a row, ending today or yesterday, with any learning activity. */
    int streak() {
        TreeSet<Long> days = new TreeSet<>();
        try (Cursor q = db.rawQuery("SELECT at FROM history", null)) {
            while (q.moveToNext()) {
                days.add(Instant.ofEpochMilli(q.getLong(0)).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay());
            }
        }
        long day = today();
        if (!days.contains(day)) day--;
        int n = 0;
        while (days.contains(day - n)) n++;
        return n;
    }

    // ---- sync ----

    String export() {
        StringBuilder s = new StringBuilder();
        try (Cursor q = db.rawQuery("SELECT key, updated, value FROM kv WHERE key NOT LIKE 'local.%' "
                + "AND key NOT LIKE 'target.%'", null)) {
            while (q.moveToNext()) {
                s.append("K\t").append(q.getString(0)).append('\t').append(q.getLong(1))
                        .append('\t').append(q.getString(2)).append('\n');
            }
        }
        try (Cursor q = db.rawQuery("SELECT item, event, at FROM history", null)) {
            while (q.moveToNext()) {
                s.append("H\t").append(q.getString(0)).append('\t').append(q.getString(1))
                        .append('\t').append(q.getLong(2)).append('\n');
            }
        }
        return s.toString();
    }

    void apply(String data) {
        db.beginTransaction();
        try {
            for (String line : data.split("\n")) {
                String[] f = line.split("\t", -1);
                if (f.length != 4) continue;
                if (f[0].equals("K")) write(f[1], f[3], Long.parseLong(f[2]));
                else db.execSQL("INSERT OR IGNORE INTO history VALUES (?, ?, ?)",
                        new Object[] {f[1], f[2], Long.parseLong(f[3])});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        load();
    }

    /** Removes the account's data from this phone. */
    void wipeUser() {
        db.execSQL("DELETE FROM kv WHERE key NOT LIKE 'local.reminder%'");
        db.execSQL("DELETE FROM history");
        context.deleteFile("library.txt");
        load();
    }
}
