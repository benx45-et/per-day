package com.perday.app;

import android.Manifest;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Screen {
    private static final String[] TABS = {"Home", "Learn", "Saved", "Settings"};
    static final String[] NAMES = {"Vocabulary", "Grammar", "Mathematics"};

    private Store store;
    private Cloud cloud;
    private int tab = 0, category = 0, formLevel = 0;
    private String openId = null, editId = null, query = "";
    private boolean editing = false, mineOnly = false;
    private int levelFilter = -1; // -1 = my level

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        cloud = new Cloud(this);
        openId = getIntent().getStringExtra("id");
        Reminder.schedule(this);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        openId = i.getStringExtra("id");
        editing = false;
    }

    @Override protected void onResume() {
        super.onResume();
        store.load();
        if (!editing) render(); // picks up changes made from the widget
    }

    @Override public void onBackPressed() {
        if (editing) { editing = false; render(); }
        else if (openId != null) { openId = null; render(); }
        else if (tab != 0) { tab = 0; render(); }
        else super.onBackPressed();
    }

    private void render() {
        LinearLayout root = column();
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        ScrollView scroll = new ScrollView(this);
        page = column();
        page.setPadding(dp(20), dp(16), dp(20), dp(24));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(Color.WHITE);
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = text(TABS[i], 13, i == tab ? BLUE : MUTED, i == tab);
            t.setGravity(Gravity.CENTER);
            tap(t, () -> { tab = n; openId = null; editing = false; query = ""; render(); });
            nav.addView(t, new LinearLayout.LayoutParams(0, dp(60), 1));
        }
        root.addView(nav);
        setContentView(root);

        Core.Item open = openId == null ? null : store.find(openId);
        if (editing) form();
        else if (open != null) detail(open);
        else if (tab == 0) home();
        else if (tab == 1) learn();
        else if (tab == 2) saved();
        else settings();
    }

    private void open(String id) {
        openId = id;
        store.opened(id);
        render();
    }

    private void home() {
        int hour = java.time.LocalTime.now().getHour();
        heading(hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening",
                LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")));
        for (int c = 0; c < 3; c++) {
            final String cat = Core.CATEGORIES[c];
            Core.Item item = store.current(cat);
            if (item == null) continue;
            LinearLayout card = card(true);
            card.addView(text(NAMES[c] + "   " + store.badge(cat), 13, PALE, true));
            card.addView(text(item.title, 24, Color.WHITE, true));
            card.addView(text(item.main, 15, Color.WHITE, false));
            tap(card, () -> open(item.id));
        }
        LinearLayout progress = card(false);
        progress.addView(text("Progress", 17, NAVY, true));
        for (int c = 0; c < 3; c++) {
            int learned = 0, review = 0, total = 0;
            for (Core.Item i : store.all) {
                if (!i.category.equals(Core.CATEGORIES[c])) continue;
                total++;
                if (store.status(i.id) == 2) learned++;
                if (store.status(i.id) == 3) review++;
            }
            progress.addView(text(NAMES[c] + ": " + learned + " of " + total + " learned, "
                    + review + " to review", 14, INK, false));
        }
        List<String> recent = store.history(null, 5);
        if (!recent.isEmpty()) {
            LinearLayout activity = card(false);
            activity.addView(text("Recent activity", 17, NAVY, true));
            for (String line : recent) activity.addView(text(line, 13, MUTED, false));
        }
        button("Saved items", () -> { tab = 2; render(); });
    }

    private void learn() {
        String cat = Core.CATEGORIES[category];
        int level = levelFilter < 0 ? store.level(cat) : levelFilter;
        heading("Learn", NAMES[category] + " · " + (mineOnly ? "My items" : Core.LEVELS[level]));
        LinearLayout chips = new LinearLayout(this);
        for (int c = 0; c < 3; c++) {
            final int n = c;
            TextView chip = chip(NAMES[c], c == category);
            tap(chip, () -> { category = n; query = ""; levelFilter = -1; render(); });
            chips.addView(chip, new LinearLayout.LayoutParams(0, -2, 1));
        }
        page.addView(chips, spaced());
        LinearLayout levels = new LinearLayout(this);
        for (int l = 0; l < 3; l++) {
            final int n = l;
            TextView chip = chip(Core.LEVELS[l], !mineOnly && l == level);
            tap(chip, () -> { levelFilter = n; mineOnly = false; render(); });
            levels.addView(chip, new LinearLayout.LayoutParams(0, -2, 1));
        }
        TextView mine = chip("Mine", mineOnly);
        tap(mine, () -> { mineOnly = !mineOnly; render(); });
        levels.addView(mine, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(levels);

        EditText search = field("Search", query, false);
        button("+ Create my own", () -> {
            if (store.guest() && store.ownCount(cat) >= Core.GUEST_LIMIT) {
                toast("Guests can create " + Core.GUEST_LIMIT + " items per category. An approved account removes the limit.");
                return;
            }
            editId = null;
            formLevel = level;
            editing = true;
            render();
        });
        LinearLayout list = column();
        list.setPadding(0, dp(12), 0, 0);
        page.addView(list);
        fill(list, false);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString();
                fill(list, false);
            }
            public void afterTextChanged(Editable e) {}
        });
    }

    private void saved() {
        heading("Saved", "Your bookmarks, available offline");
        EditText search = field("Search saved", query, false);
        LinearLayout list = column();
        page.addView(list);
        fill(list, true);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString();
                fill(list, true);
            }
            public void afterTextChanged(Editable e) {}
        });
    }

    private void fill(LinearLayout list, boolean savedOnly) {
        list.removeAllViews();
        String q = query.trim().toLowerCase(Locale.ROOT);
        String cat = Core.CATEGORIES[category];
        int level = levelFilter < 0 ? store.level(cat) : levelFilter;
        List<Core.Item> source = savedOnly ? store.all
                : mineOnly ? Core.accessible(store.all, cat, store.guest())
                : Core.pool(store.all, cat, level, store.guest());
        for (Core.Item i : source) {
            if (savedOnly && !store.saved(i.id)) continue;
            if (!savedOnly && mineOnly && !Core.isOwn(i)) continue;
            if (!(i.title + " " + i.main).toLowerCase(Locale.ROOT).contains(q)) continue;
            list.addView(row(i.title + (store.saved(i.id) ? "  ★" : "") + "\n"
                    + Store.STATUSES[store.status(i.id)], () -> open(i.id)), spaced());
        }
        if (list.getChildCount() == 0) {
            list.addView(text(savedOnly ? "No saved items found." : "Nothing found.", 15, MUTED, false));
        }
    }

    static String[] labels(String category) {
        if (category.equals("vocab")) return new String[] {"Word", "Part of speech", "Meaning", "Synonyms", "Antonyms", "Example sentence"};
        if (category.equals("grammar")) return new String[] {"Lesson title", "Topic", "Rule", "Structure", "Common mistake", "Example"};
        return new String[] {"Formula name", "Formula", "When to use it", "Symbols", "Conditions", "Worked example"};
    }

    private void detail(Core.Item i) {
        LinearLayout top = card(true);
        top.addView(text(i.title, 28, Color.WHITE, true));
        top.addView(text(i.kind, i.category.equals("math") ? 20 : 14, PALE, false));

        String[] labels = labels(i.category);
        String[] values = {i.main, i.second, i.third, i.example};
        for (int n = 0; n < 4; n++) {
            if (values[n].isEmpty()) continue;
            LinearLayout c = card(false);
            c.addView(text(labels[n + 2], 13, BLUE, true));
            c.addView(text(values[n], 17, INK, false));
        }

        button(store.saved(i.id) ? "★ Saved (tap to remove)" : "☆ Save", () -> { store.toggleSaved(i.id); changed(); });
        button("Status: " + Store.STATUSES[store.status(i.id)], () -> new AlertDialog.Builder(this)
                .setTitle("Learning status")
                .setItems(Store.STATUSES, (d, n) -> { store.setStatus(i.id, n); changed(); })
                .show());
        button("I reviewed this (" + store.reviews(i.id) + ")", () -> { store.log(i.id, "Reviewed"); changed(); });

        Core.Item now = store.current(i.category);
        if (now != null && now.id.equals(i.id)) {
            button("Next →", () -> step(i.category, 1));
            button("← Previous", () -> step(i.category, -1));
        }
        if (Core.isOwn(i)) {
            button("Edit", () -> { editId = i.id; formLevel = i.level; editing = true; render(); });
            button("Delete", () -> new AlertDialog.Builder(this)
                    .setMessage("Delete “" + i.title + "”?")
                    .setPositiveButton("Delete", (d, n) -> { store.deleteOwn(i.id); openId = null; changed(); })
                    .setNegativeButton("Keep", null)
                    .show());
        }
        List<String> history = store.history(i.id, 10);
        if (!history.isEmpty()) {
            LinearLayout h = card(false);
            h.addView(text("History", 13, BLUE, true));
            for (String line : history) h.addView(text(line, 13, MUTED, false));
        }
    }

    private void step(String cat, int delta) {
        store.move(cat, delta);
        PerDayWidget.refresh(this);
        open(store.current(cat).id);
    }

    private void form() {
        Core.Item old = editId == null ? null : store.find(editId);
        String cat = old == null ? Core.CATEGORIES[category] : old.category;
        heading(old == null ? "New item" : "Edit item", "Private to you");
        String[] labels = labels(cat);
        String[] values = old == null ? new String[] {"", "", "", "", "", ""}
                : new String[] {old.title, old.kind, old.main, old.second, old.third, old.example};
        EditText[] fields = new EditText[6];
        for (int n = 0; n < 6; n++) fields[n] = field(labels[n], values[n], false);
        TextView level = button("Level: " + Core.LEVELS[formLevel], () -> {});
        tap(level, () -> {
            formLevel = (formLevel + 1) % 3;
            level.setText("Level: " + Core.LEVELS[formLevel]);
        });
        button("Save", () -> {
            if (value(fields[0]).isEmpty() || value(fields[2]).isEmpty()) {
                toast(labels[0] + " and " + labels[2] + " are required.");
                return;
            }
            String[] data = new String[6];
            for (int n = 0; n < 6; n++) data[n] = value(fields[n]);
            store.saveOwn(editId, cat, formLevel, data);
            editing = false;
            changed();
        });
    }

    private void settings() {
        boolean guest = store.guest();
        heading("Settings", guest ? "Guest · up to " + Core.GUEST_LIMIT + " items per category" : "Approved account");
        account();

        for (int c = 0; c < 3; c++) {
            final String cat = Core.CATEGORIES[c];
            page.addView(text(NAMES[c] + " level", 16, INK, true), spaced());
            LinearLayout row = new LinearLayout(this);
            for (int l = 0; l < 3; l++) {
                final int level = l;
                TextView chip = chip(Core.LEVELS[l], store.level(cat) == l);
                tap(chip, () -> { store.put("level." + cat, level); changed(); });
                row.addView(chip, new LinearLayout.LayoutParams(0, -2, 1));
            }
            page.addView(row);
        }

        page.addView(text("Daily reminder", 16, INK, true), spaced());
        boolean on = store.get("local.reminder.on", 0) == 1;
        int minutes = store.get("local.reminder.minutes", 19 * 60);
        button(on ? "Reminder is ON (tap to turn off)" : "Reminder is OFF (tap to turn on)", () -> {
            if (!on && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
                return;
            }
            store.put("local.reminder.on", on ? 0 : 1);
            Reminder.schedule(this);
            render();
        });
        button(String.format(Locale.ROOT, "Time: %02d:%02d", minutes / 60, minutes % 60), () ->
                new TimePickerDialog(this, (picker, h, m) -> {
                    store.put("local.reminder.minutes", h * 60 + m);
                    Reminder.schedule(this);
                    render();
                }, minutes / 60, minutes % 60, true).show());

        LinearLayout about = card(false);
        about.addView(text("Offline and privacy", 16, NAVY, true));
        about.addView(text("Items on this phone work offline. New shared items need one sync. "
                + "Guest data stays on this phone. Signed-in data is also stored online, "
                + "where only your account can read it through the app. The project owner can see the database.", 13, MUTED, false));
        about.addView(text("Per Day 0.2 · Learn a little every day", 13, MUTED, false));
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            store.put("local.reminder.on", 1);
            Reminder.schedule(this);
        } else {
            toast("Notifications are blocked. You can allow them in Android settings.");
        }
        render();
    }

    private void account() {
        LinearLayout box = card(false);
        if (!cloud.configured()) {
            box.addView(text("Accounts are not set up yet. Guest learning works offline.", 14, MUTED, false));
            return;
        }
        if (!cloud.signedIn()) {
            box.addView(text("Create an account to remove guest limits, get the shared library and sync "
                    + "between phones. An administrator must approve it.", 14, INK, false));
            EditText name = field("Full name (new accounts)", "", false);
            EditText email = field("Email", "", false);
            EditText password = field("Password (8 or more characters)", "", true);
            button("Sign in", () -> background(() -> {
                cloud.signIn(value(email), value(password));
                return cloud.sync();
            }, this::reload));
            button("Request an account", () -> {
                if (value(name).isEmpty() || !value(email).contains("@") || value(password).length() < 8) {
                    toast("Enter your name, a valid email and 8 or more characters.");
                    return;
                }
                background(() -> {
                    cloud.signUp(value(name), value(email), value(password));
                    return "Request sent. Sign in to check whether it is approved.";
                }, this::render);
            });
            return;
        }
        String status = store.string("local.status", "pending");
        box.addView(text(cloud.email() + "\nStatus: " + status, 15, INK, true));
        if (status.equals("pending")) box.addView(text("An administrator has not approved your request yet. You can keep learning as a guest.", 13, MUTED, false));
        if (status.equals("rejected")) box.addView(text("Your request was not approved. Contact the administrator.", 13, RED, false));
        if (status.equals("suspended")) box.addView(text("Your account is suspended. Contact the administrator.", 13, RED, false));
        long synced = Long.parseLong(store.string("local.synced", "0"));
        if (synced > 0) box.addView(text("Last sync: " + DateFormat.getDateTimeInstance().format(new Date(synced)), 12, MUTED, false));
        button("Sync now", () -> background(cloud::sync, this::reload));
        if (store.string("local.admin", "0").equals("1")) {
            button("Admin dashboard", () -> startActivity(new Intent(this, AdminActivity.class)));
        }
        button("Sign out", () -> background(() -> {
            cloud.signOut();
            return "Signed out";
        }, this::reload));
    }

    private void reload() {
        store.load();
        changed();
    }

    private void changed() {
        PerDayWidget.refresh(this);
        render();
    }
}
