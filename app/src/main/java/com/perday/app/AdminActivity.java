package com.perday.app;

import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import java.net.URLEncoder;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Admin screens. Hiding the button is only for tidiness: the database rules in
 * supabase/schema.sql are what stop other users.
 */
public class AdminActivity extends Screen {
    private static final String[] FIELDS = {"title", "kind", "main", "second", "third", "example"};
    private Cloud cloud;
    private JSONArray users = new JSONArray(), content = new JSONArray(), log = new JSONArray();
    private String view = "menu", search = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cloud = new Cloud(this);
        render();
        load();
    }

    private void load() {
        background(() -> {
            users = new JSONArray(cloud.call("GET", "/rest/v1/profiles?select=*&order=created_at.desc", null, null));
            JSONArray rows = new JSONArray();
            for (int from = 0; ; from += 1000) {
                JSONArray part = new JSONArray(cloud.call("GET",
                        "/rest/v1/content?select=*&order=category,level,title&limit=1000&offset=" + from, null, null));
                for (int n = 0; n < part.length(); n++) rows.put(part.get(n));
                if (part.length() < 1000) break;
            }
            content = rows;
            log = new JSONArray(cloud.call("GET", "/rest/v1/audit_log?select=*&order=at.desc&limit=50", null, null));
            return null;
        }, this::render);
    }

    /** Runs one change on the server, then reloads. */
    private void change(String method, String path, String body, String prefer) {
        background(() -> {
            cloud.call(method, path, body, prefer);
            return "Done";
        }, () -> { view = view.equals("edit") || view.equals("import") ? "content" : view; render(); load(); });
    }

    @Override public void onBackPressed() {
        if (view.equals("menu")) super.onBackPressed();
        else { view = view.equals("edit") || view.equals("import") ? "content" : "menu"; render(); }
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFitsSystemWindows(true);
        page = column();
        page.setPadding(dp(20), dp(16), dp(20), dp(24));
        scroll.addView(page);
        setContentView(scroll);
        try {
            if (view.equals("users")) users();
            else if (view.equals("content")) content();
            else if (view.equals("edit")) return;
            else if (view.equals("import")) bulk();
            else if (view.equals("settings")) settings();
            else if (view.equals("log")) logView();
            else menu();
        } catch (JSONException e) {
            toast(e.getMessage());
        }
    }

    private void go(String next) { view = next; render(); }

    private void menu() throws JSONException {
        heading("Admin", "Manage Per Day");
        int pending = 0, approved = 0, suspended = 0, published = 0;
        for (int n = 0; n < users.length(); n++) {
            String s = users.getJSONObject(n).getString("status");
            if (s.equals("pending")) pending++;
            if (s.equals("approved")) approved++;
            if (s.equals("suspended")) suspended++;
        }
        int[][] count = new int[3][3];
        for (int n = 0; n < content.length(); n++) {
            JSONObject c = content.getJSONObject(n);
            if (c.getBoolean("published")) published++;
            for (int k = 0; k < 3; k++) {
                if (Core.CATEGORIES[k].equals(c.getString("category"))) count[k][c.getInt("level")]++;
            }
        }
        {
            android.widget.LinearLayout stats = card(false);
            stats.addView(text("Users: " + users.length() + " · pending " + pending + " · approved " + approved
                    + " · suspended " + suspended, 14, INK, true));
            stats.addView(text("Shared items: " + content.length() + " · published " + published, 14, INK, true));
            for (int k = 0; k < 3; k++) {
                stats.addView(text(MainActivity.NAMES[k] + ": " + count[k][0] + " / " + count[k][1] + " / "
                        + count[k][2] + " (beginner / intermediate / advanced)", 13, MUTED, false));
            }
        }
        button("Users and requests", () -> go("users"));
        button("Shared content", () -> go("content"));
        button("App settings", () -> go("settings"));
        button("Audit log", () -> go("log"));
        button("Reload", this::load);
    }

    private void users() throws JSONException {
        heading("Users", "Tap a person to change their status");
        for (int n = 0; n < users.length(); n++) {
            JSONObject u = users.getJSONObject(n);
            String id = u.getString("id");
            page.addView(row(u.getString("full_name") + "\n" + u.getString("email") + "\n"
                    + u.getString("status") + " · joined " + u.getString("created_at").substring(0, 10), () -> {
                String[] choices = {"approved", "rejected", "suspended"};
                new AlertDialog.Builder(this).setTitle("Set status")
                        .setItems(new String[] {"Approve", "Reject", "Suspend"}, (d, k) -> {
                            try {
                                change("POST", "/rest/v1/rpc/admin_set_status",
                                        new JSONObject().put("target", id).put("new_status", choices[k]).toString(), null);
                            } catch (JSONException e) {
                                toast(e.getMessage());
                            }
                        }).show();
            }), spaced());
        }
    }

    private void content() throws JSONException {
        heading("Content", "First 100 matches are shown");
        EditText box = field("Search title, category or topic", search, false);
        button("Search", () -> { search = value(box); render(); });
        button("+ New item", () -> edit(null));
        button("Bulk import", () -> go("import"));
        int shown = 0;
        String q = search.toLowerCase();
        for (int n = 0; n < content.length() && shown < 100; n++) {
            JSONObject c = content.getJSONObject(n);
            String text = c.getString("title") + " " + c.getString("category") + " " + c.getString("kind");
            if (!text.toLowerCase().contains(q)) continue;
            shown++;
            page.addView(row(c.getString("title") + "\n" + c.getString("category") + " · "
                    + Core.LEVELS[c.getInt("level")] + " · " + (c.getBoolean("published") ? "Published" : "Draft"),
                    () -> edit(c)), spaced());
        }
    }

    private void edit(JSONObject old) {
        view = "edit";
        render();
        heading(old == null ? "New shared item" : "Edit shared item", "Check facts before publishing");
        int[] category = {0}, level = {old == null ? 0 : old.optInt("level")};
        boolean[] published = {old != null && old.optBoolean("published")};
        for (int n = 0; n < 3; n++) {
            if (old != null && Core.CATEGORIES[n].equals(old.optString("category"))) category[0] = n;
        }
        TextView c = button(MainActivity.NAMES[category[0]], () -> {});
        EditText[] fields = new EditText[6];
        String[] labels = MainActivity.labels(Core.CATEGORIES[category[0]]);
        for (int n = 0; n < 6; n++) fields[n] = field(labels[n], old == null ? "" : old.optString(FIELDS[n]), false);
        tap(c, () -> {
            category[0] = (category[0] + 1) % 3;
            c.setText(MainActivity.NAMES[category[0]]);
            String[] next = MainActivity.labels(Core.CATEGORIES[category[0]]);
            for (int n = 0; n < 6; n++) fields[n].setHint(next[n]);
        });
        TextView l = button(Core.LEVELS[level[0]], () -> {});
        tap(l, () -> { level[0] = (level[0] + 1) % 3; l.setText(Core.LEVELS[level[0]]); });
        TextView p = button(published[0] ? "Published" : "Draft", () -> {});
        tap(p, () -> { published[0] = !published[0]; p.setText(published[0] ? "Published" : "Draft"); });
        button("Save", () -> {
            try {
                JSONObject row = new JSONObject()
                        .put("id", old == null ? "s-" + UUID.randomUUID() : old.getString("id"))
                        .put("category", Core.CATEGORIES[category[0]])
                        .put("level", level[0]).put("published", published[0]);
                for (int n = 0; n < 6; n++) row.put(FIELDS[n], Core.clean(value(fields[n])));
                change("POST", "/rest/v1/content", row.toString(), "resolution=merge-duplicates");
            } catch (JSONException e) {
                toast(e.getMessage());
            }
        });
        if (old != null) {
            button("Delete", () -> new AlertDialog.Builder(this).setMessage("Delete this item for everyone?")
                    .setPositiveButton("Delete", (d, k) -> {
                        try {
                            change("DELETE", "/rest/v1/content?id=eq."
                                    + URLEncoder.encode(old.optString("id"), "UTF-8"), null, null);
                        } catch (java.io.UnsupportedEncodingException e) {
                            toast(e.getMessage());
                        }
                    })
                    .setNegativeButton("Keep", null).show());
        }
    }

    private void bulk() {
        heading("Bulk import", "One item per line, 9 parts separated by ~ :\n"
                + "id~category~level(0,1,2)~title~kind~main~second~third~example\n"
                + "Imported items are drafts until you publish them.");
        EditText box = field("Paste lines here", "", false);
        box.setMinLines(8);
        button("Check and import", () -> {
            JSONArray rows = new JSONArray();
            String[] lines = value(box).split("\n");
            for (int n = 0; n < lines.length; n++) {
                if (lines[n].trim().isEmpty()) continue;
                try {
                    Core.Item i = new Core.Item(lines[n].trim());
                    if (i.title.isEmpty() || i.main.isEmpty() || i.level < 0 || i.level > 2) {
                        throw new IllegalArgumentException("missing value");
                    }
                    rows.put(new JSONObject().put("id", i.id).put("category", i.category).put("level", i.level)
                            .put("title", i.title).put("kind", i.kind).put("main", i.main).put("second", i.second)
                            .put("third", i.third).put("example", i.example).put("published", false));
                } catch (IllegalArgumentException | JSONException e) {
                    toast("Line " + (n + 1) + " is not valid. Nothing was imported.");
                    return;
                }
            }
            change("POST", "/rest/v1/content", rows.toString(), "resolution=merge-duplicates");
        });
        button("Publish ALL drafts", () -> new AlertDialog.Builder(this)
                .setMessage("Have you checked every draft?")
                .setPositiveButton("Publish", (d, k) ->
                        change("PATCH", "/rest/v1/content?published=is.false", "{\"published\":true}", null))
                .setNegativeButton("Not yet", null).show());
    }

    private void settings() {
        heading("App settings", "Phones receive these at their next sync");
        String[] keys = {"target.vocab", "target.grammar", "target.math", "reminder_message"};
        String[] hints = {"Words per day (5)", "Grammar lessons per day (1)", "Formulas per day (1)", "Reminder message"};
        EditText[] fields = new EditText[4];
        for (int n = 0; n < 4; n++) fields[n] = field(hints[n], "", false);
        button("Save filled fields", () -> {
            JSONArray rows = new JSONArray();
            try {
                for (int n = 0; n < 4; n++) {
                    String v = value(fields[n]);
                    if (v.isEmpty()) continue;
                    if (n < 3 && !v.matches("[1-9]|1[0-9]|20")) {
                        toast("Daily targets must be from 1 to 20.");
                        return;
                    }
                    rows.put(new JSONObject().put("key", keys[n]).put("value", Core.clean(v)));
                }
            } catch (JSONException e) {
                toast(e.getMessage());
                return;
            }
            change("POST", "/rest/v1/app_settings", rows.toString(), "resolution=merge-duplicates");
        });
    }

    private void logView() throws JSONException {
        heading("Audit log", "Last 50 admin changes");
        for (int n = 0; n < log.length(); n++) {
            JSONObject a = log.getJSONObject(n);
            page.addView(text(a.getString("at").substring(0, 16).replace('T', ' ') + " UTC\n"
                    + a.getString("action") + " · " + a.getString("target"), 13, INK, false), spaced());
        }
    }
}
