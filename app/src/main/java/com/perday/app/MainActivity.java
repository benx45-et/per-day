package com.perday.app;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.text.DateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Screen {
    private static final String[] TABS = {"Home", "Learn", "Saved", "Settings"};
    static final String[] NAMES = {"Vocabulary", "Grammar", "Mathematics"};

    private Store store;
    private Cloud cloud;
    private int tab = 0, category = 0, formLevel = 0;
    private int setOpen = -1, section = 0, welcome = 0;
    private float touchX;
    private String lastScreen = "";
    private int lastSection = 0;
    private boolean popSave;
    private String openId = null, editId = null, query = "";
    private boolean editing = false, mineOnly = false;
    private int levelFilter = -1; // -1 = my level

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        cloud = new Cloud(this);
        openId = getIntent().getStringExtra("id");
        Reminder.schedule(this);
        handleLink(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        openId = i.getStringExtra("id");
        editing = false;
        handleLink(i);
    }

    private void handleLink(Intent i) {
        Uri link = i.getData();
        if (link == null || !"perday".equals(link.getScheme())) return;
        i.setData(null); // handle each link once
        store.put("local.onboarded", 1);
        tab = 3;
        background(() -> cloud.acceptLink(link.getEncodedFragment()), this::reload);
    }

    @Override protected void onResume() {
        super.onResume();
        store.load();
        if (!editing) render(); // picks up changes made from the widget
    }

    @Override public void onBackPressed() {
        if (editing) { editing = false; render(); }
        else if (openId != null) { openId = null; render(); }
        else if (setOpen >= 0) { setOpen = -1; render(); }
        else if (tab != 0) { tab = 0; render(); }
        else super.onBackPressed();
    }

    private static final int[] COLORS = {ORANGE, GREEN, BLUE};

    private void render() {
        if (store.get("local.onboarded", 0) == 0 && openId == null) {
            welcome();
            return;
        }
        Core.Item open = openId == null ? null : store.find(openId);
        int top = BG;
        if (!editing && open != null) top = color(open.category);
        else if (!editing && tab == 1) top = COLORS[category];
        else if (!editing && tab > 1) top = ROYAL;
        bars(top);

        LinearLayout root = column();
        root.setBackgroundColor(BG);
        ScrollView scroll = new ScrollView(this);
        LinearLayout whole = column();
        scroll.addView(whole);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        page = whole;

        if (editing) { body(whole); form(); }
        else if (open != null) detail(whole, open);
        else if (tab == 0) { body(whole); home(); }
        else if (tab == 1) learn(whole);
        else if (tab == 2) { header(whole, ROYAL, "Saved", "Your bookmarks, available offline"); body(whole); saved(); }
        else { header(whole, ROYAL, "Profile", "Your account and settings"); body(whole); settings(); }

        root.addView(navigation());
        setContentView(root);

        String screen = tab + "/" + openId + "/" + setOpen + "/" + editing + "/" + category;
        if (!screen.equals(lastScreen)) {
            for (int n = 0; n < page.getChildCount(); n++) enter(page.getChildAt(n), n);
        }
        lastScreen = screen;
    }

    private void enter(View v, int order) {
        v.setAlpha(0);
        v.setTranslationY(dp(28));
        v.animate().alpha(1).translationY(0).setStartDelay(Math.min(order, 8) * 55L).setDuration(320)
                .setInterpolator(new DecelerateInterpolator());
    }

    private LinearLayout navigation() {
        int[] icons = {R.drawable.ic_home, R.drawable.ic_learn, R.drawable.ic_saved, R.drawable.ic_settings};
        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(member() ? DARK : Color.WHITE);
        nav.setElevation(dp(8));
        int on = member() ? Ui.GOLD : BLUE, off = member() ? 0xFFB9B8D6 : MUTED;
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            LinearLayout item = column();
            item.setGravity(Gravity.CENTER);
            ImageView icon = image(icons[i]);
            icon.setColorFilter(i == tab ? on : off);
            icon.setPadding(dp(14), dp(3), dp(14), dp(3));
            if (i == tab) {
                icon.setBackground(pill((on & 0x00FFFFFF) | 0x26000000));
                icon.setScaleX(0.6f);
                icon.animate().scaleX(1).setDuration(250).setInterpolator(new OvershootInterpolator());
            }
            item.addView(icon, new LinearLayout.LayoutParams(dp(52), dp(28)));
            TextView label = text(i == 3 ? "Profile" : TABS[i], 11, i == tab ? on : off, i == tab);
            label.setGravity(Gravity.CENTER);
            item.addView(label);
            tap(item, () -> { tab = n; openId = null; editing = false; setOpen = -1; query = ""; render(); });
            nav.addView(item, new LinearLayout.LayoutParams(0, dp(64), 1));
        }
        return nav;
    }

    private void bars(int color) {
        getWindow().setStatusBarColor(color);
        boolean light = color == BG || color == AQUA || color == PINK;
        getWindow().getDecorView().setSystemUiVisibility(light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
    }

    private void open(String id) {
        openId = id;
        section = 0;
        store.opened(id);
        render();
    }

    // ---- welcome pages ----

    private void welcome() {
        int[] back = {ROYAL, AQUA, PINK};
        int[] art = {R.drawable.art_study, R.drawable.art_grad, R.drawable.art_group};
        String[] titles = {"Per Day", "Your level", "Every day"};
        String[] lines = {"Words, grammar and formulas.\nLearn something new.",
                "Choose a level for each subject\nand move at your own speed.",
                "Small daily steps for national\nexams and the SAT."};
        int ink = welcome == 0 ? Color.WHITE : NAVY;
        bars(back[welcome]);

        LinearLayout root = column();
        root.setBackgroundColor(back[welcome]);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(28), dp(48), dp(28), dp(28));
        root.addView(centered(titles[welcome], 26, ink, true));
        ImageView picture = image(art[welcome]);
        root.addView(picture, new LinearLayout.LayoutParams(-1, 0, 1));
        floating(picture);
        root.addView(centered(lines[welcome], 14, ink, false));

        TextView start = centered("GET STARTED", 14, NAVY, true);
        start.setBackground(pill(welcome == 0 ? PINK : welcome == 1 ? 0xFF5FA8D3 : 0xFFD9F6FC));
        tap(start, () -> { store.put("local.onboarded", 1); render(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(200), dp(52));
        p.topMargin = dp(28);
        root.addView(start, p);
        root.addView(dots(3, welcome, ink, n -> { welcome = n; render(); }));
        swipe(root, 3, () -> welcome, n -> { welcome = n; render(); });
        setContentView(root);
    }

    // ---- home ----

    private void home() {
        LinearLayout person = row();
        person.addView(avatar(48), new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout who = column();
        who.setPadding(dp(12), 0, 0, 0);
        who.addView(text(displayName(), 14, INK, true));
        who.addView(text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), 12, MUTED, false));
        person.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
        person.addView(badge());
        tap(person, () -> { tab = 3; render(); });
        page.addView(person, spaced());
        page.addView(text("Welcome back!", 26, INK, true), spaced());

        Core.Item word = store.current("vocab");
        if (word != null) {
            LinearLayout challenge = row();
            challenge.setBackground(member() ? premium() : round(Color.WHITE));
            challenge.setElevation(dp(member() ? 8 : 3));
            challenge.setPadding(dp(16), dp(16), dp(8), dp(8));
            LinearLayout words = column();
            words.addView(tag(Core.LEVELS[store.level("vocab")], 0xFFDCEEFF, BLUE));
            words.addView(text("Today's\nchallenge", 22, member() ? Color.WHITE : INK, false));
            words.addView(text(word.title + "  " + store.badge("vocab"), 16, member() ? Ui.GOLD : GREEN, true));
            challenge.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            challenge.addView(image(R.drawable.art_teacher), new LinearLayout.LayoutParams(dp(140), dp(140)));
            tap(challenge, () -> open(word.id));
            page.addView(challenge, spaced());
        }

        page.addView(text("Your courses", 16, INK, true), spaced());
        HorizontalScrollView sideways = new HorizontalScrollView(this);
        sideways.setHorizontalScrollBarEnabled(false);
        LinearLayout courses = row();
        courses.setGravity(Gravity.TOP);
        for (int c = 0; c < 3; c++) {
            final int n = c;
            String cat = Core.CATEGORIES[c];
            LinearLayout card = column();
            card.setBackground(round(COLORS[c]));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.addView(text(NAMES[c], 15, Color.WHITE, true));
            card.addView(text(Core.LEVELS[store.level(cat)], 12, Color.WHITE, false));
            LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(dp(52), dp(52));
            r.gravity = Gravity.END;
            r.topMargin = dp(8);
            card.addView(new Ui.Ring(this, percent(store.pool(cat)), Color.WHITE), r);
            tap(card, () -> { tab = 1; category = n; setOpen = -1; levelFilter = -1; mineOnly = false; query = ""; render(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(150), -2);
            p.rightMargin = dp(12);
            courses.addView(card, p);
        }
        sideways.addView(courses);
        page.addView(sideways, spaced());

        for (int c = 1; c < 3; c++) {
            Core.Item item = store.current(Core.CATEGORIES[c]);
            if (item == null) continue;
            LinearLayout today = card(false);
            today.addView(text("Today's " + (c == 1 ? "lesson" : "formula"), 12, COLORS[c], true));
            today.addView(text(item.title, 17, INK, true));
            today.addView(text(item.main, 13, MUTED, false));
            tap(today, () -> open(item.id));
        }
        List<String> recent = store.history(null, 3);
        if (!recent.isEmpty()) {
            page.addView(text("Recent activity", 16, INK, true), spaced());
            for (String line : recent) page.addView(text(line, 12, MUTED, false));
        }
    }

    // ---- course screen ----

    private void learn(LinearLayout whole) {
        String cat = Core.CATEGORIES[category];
        int color = COLORS[category];
        int level = levelFilter < 0 ? store.level(cat) : levelFilter;
        List<Core.Item> items = mineOnly ? new ArrayList<>() : Core.pool(store.all, cat, level, store.guest());
        if (mineOnly) for (Core.Item i : Core.accessible(store.all, cat, store.guest())) if (Core.isOwn(i)) items.add(i);

        LinearLayout head = column();
        head.setBackground(headerLook(color));
        head.setPadding(dp(20), dp(14), dp(20), dp(24));
        LinearLayout chips = row();
        for (int c = 0; c < 3; c++) {
            final int n = c;
            TextView chip = tag(NAMES[c], c == category ? Color.WHITE : 0x33FFFFFF, c == category ? INK : Color.WHITE);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(dp(40));
            tap(chip, () -> { category = n; setOpen = -1; levelFilter = -1; mineOnly = false; query = ""; render(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.rightMargin = dp(6);
            chips.addView(chip, p);
        }
        head.addView(chips, spaced());
        LinearLayout title = row();
        LinearLayout words = column();
        words.addView(text(NAMES[category], 28, Color.WHITE, true));
        TextView picker = tag((mineOnly ? "My items" : Core.LEVELS[level]) + "  ▾", Color.WHITE, INK);
        picker.setMinHeight(dp(40));
        picker.setGravity(Gravity.CENTER);
        tap(picker, () -> new AlertDialog.Builder(this)
                .setItems(new String[] {Core.LEVELS[0], Core.LEVELS[1], Core.LEVELS[2], "My items"}, (d, n) -> {
                    mineOnly = n == 3;
                    if (n < 3) levelFilter = n;
                    setOpen = -1;
                    render();
                }).show());
        words.addView(picker, new LinearLayout.LayoutParams(-2, -2));
        title.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        title.addView(new Ui.Ring(this, percent(items), Color.WHITE), new LinearLayout.LayoutParams(dp(92), dp(92)));
        head.addView(title);
        whole.addView(head);
        body(whole);

        EditText search = field("Search", query, false);
        search.setBackground(round(Color.WHITE));
        search.setPadding(dp(16), dp(8), dp(16), dp(8));
        LinearLayout list = column();
        page.addView(list);
        fillCourse(list, items, color);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString();
                fillCourse(list, items, color);
            }
            public void afterTextChanged(Editable e) {}
        });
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
    }

    /** A tile for every five items; searching or opening a tile shows the list. */
    private void fillCourse(LinearLayout list, List<Core.Item> items, int color) {
        list.removeAllViews();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (items.isEmpty()) {
            list.addView(text("Nothing here yet.", 14, MUTED, false));
        } else if (!q.isEmpty() || setOpen >= 0) {
            if (q.isEmpty()) list.addView(row("‹  All sets", () -> { setOpen = -1; render(); }), spaced());
            int from = q.isEmpty() ? setOpen * 5 : 0;
            int to = q.isEmpty() ? Math.min(items.size(), from + 5) : items.size();
            for (int n = from; n < to; n++) {
                Core.Item i = items.get(n);
                if ((i.title + " " + i.main).toLowerCase(Locale.ROOT).contains(q)) list.addView(itemRow(i), spaced());
            }
        } else {
            LinearLayout line = null;
            for (int set = 0; set * 5 < items.size(); set++) {
                final int n = set;
                List<Core.Item> part = items.subList(set * 5, Math.min(items.size(), set * 5 + 5));
                int learned = learned(part);
                LinearLayout tile = column();
                tile.setGravity(Gravity.CENTER_HORIZONTAL);
                tile.setBackground(round(Color.WHITE));
                tile.setElevation(dp(3));
                tile.setPadding(dp(14), dp(16), dp(14), dp(14));
                TextView icon = centered(part.get(0).title.substring(0, 1).toUpperCase(Locale.ROOT), 18, color, true);
                icon.setBackground(pill(Color.WHITE));
                icon.setElevation(dp(4));
                tile.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
                tile.addView(centered("Set " + (set + 1), 14, INK, false));
                tile.addView(centered(learned + " /" + part.size(), 12, MUTED, false));
                tile.addView(new Ui.Bar(this, learned / (float) part.size(), color),
                        new LinearLayout.LayoutParams(-1, dp(5)));
                tap(tile, () -> { setOpen = n; render(); });
                if (set % 2 == 0) {
                    line = row();
                    list.addView(line, spaced());
                }
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
                p.setMargins(dp(4), 0, dp(4), 0);
                line.addView(tile, p);
            }
            if (line != null && line.getChildCount() == 1) line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        }
    }

    private TextView itemRow(Core.Item i) {
        TextView t = row(i.title + (store.saved(i.id) ? "  ★" : "") + "\n" + Store.STATUSES[store.status(i.id)],
                () -> open(i.id));
        t.setElevation(dp(2));
        return t;
    }

    private void saved() {
        EditText search = field("Search saved", query, false);
        LinearLayout list = column();
        page.addView(list);
        fillSaved(list);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString();
                fillSaved(list);
            }
            public void afterTextChanged(Editable e) {}
        });
    }

    private void fillSaved(LinearLayout list) {
        list.removeAllViews();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (Core.Item i : store.all) {
            if (store.saved(i.id) && (i.title + " " + i.main).toLowerCase(Locale.ROOT).contains(q)) {
                list.addView(itemRow(i), spaced());
            }
        }
        if (list.getChildCount() == 0) list.addView(text("No saved items found.", 14, MUTED, false));
    }

    static String[] labels(String category) {
        if (category.equals("vocab")) return new String[] {"Word", "Part of speech", "Meaning", "Synonyms", "Antonyms", "Example sentence"};
        if (category.equals("grammar")) return new String[] {"Lesson title", "Topic", "Rule", "Structure", "Common mistake", "Example"};
        return new String[] {"Formula name", "Formula", "When to use it", "Symbols", "Conditions", "Worked example"};
    }

    private void detail(LinearLayout whole, Core.Item i) {
        int color = color(i.category);
        List<String[]> parts = new ArrayList<>();
        String[] labels = labels(i.category);
        String[] values = {i.main, i.second, i.third, i.example};
        for (int n = 0; n < 4; n++) if (!values[n].isEmpty()) parts.add(new String[] {labels[n + 2], values[n]});
        if (section >= parts.size()) section = 0;

        LinearLayout head = column();
        head.setBackground(headerLook(color));
        head.setPadding(dp(20), dp(10), dp(20), dp(72));
        LinearLayout top = row();
        ImageView back = image(R.drawable.ic_back);
        back.setPadding(0, dp(12), dp(24), dp(12));
        back.setContentDescription("Back");
        tap(back, () -> { openId = null; render(); });
        top.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        top.addView(centered("Lesson", 14, Color.WHITE, false), new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(new View(this), new LinearLayout.LayoutParams(dp(48), 1));
        head.addView(top);
        head.addView(text(i.title, 28, Color.WHITE, true));
        head.addView(text(i.kind, i.category.equals("math") ? 20 : 14, Color.WHITE, false));
        whole.addView(head);
        body(whole);

        LinearLayout quote = column();
        quote.setBackground(round(Color.WHITE));
        quote.setElevation(dp(6));
        quote.setPadding(dp(20), dp(12), dp(20), dp(12));
        quote.setMinimumHeight(dp(190));
        quote.addView(text("\u201C", 34, color, true));
        if (!parts.isEmpty()) {
            quote.addView(text(parts.get(section)[0], 12, color, true));
            quote.addView(text(parts.get(section)[1], 20, INK, false));
        }
        TextView end = text("\u201D", 34, color, true);
        end.setGravity(Gravity.END);
        quote.addView(end);
        LinearLayout.LayoutParams p = spaced();
        p.topMargin = -dp(68);
        page.addView(quote, p);
        if (section != lastSection) {
            quote.setTranslationX(dp(section > lastSection ? 60 : -60));
            quote.setAlpha(0);
            quote.animate().translationX(0).alpha(1).setDuration(250);
        }
        lastSection = section;
        int count = parts.size();
        page.addView(dots(count, section, color, n -> { section = n; render(); }));
        swipe(quote, count, () -> section, n -> { section = n; render(); });

        boolean today = store.current(i.category) != null && store.current(i.category).id.equals(i.id);
        LinearLayout actions = row();
        actions.setGravity(Gravity.CENTER);
        if (today) actions.addView(round(R.drawable.ic_back, "Previous item", NAVY, () -> step(i.category, -1)), space());
        ImageView save = round(R.drawable.ic_saved, "Save", store.saved(i.id) ? ORANGE : MUTED,
                () -> { store.toggleSaved(i.id); popSave = store.saved(i.id); changed(); });
        if (popSave) {
            popSave = false;
            save.setScaleX(0.4f);
            save.setScaleY(0.4f);
            save.animate().scaleX(1).scaleY(1).setDuration(400).setInterpolator(new OvershootInterpolator(3));
        }
        actions.addView(save, space());
        actions.addView(round(R.drawable.ic_check, "Mark as learned", store.status(i.id) == 2 ? GREEN : BLUE,
                () -> {
                    store.setStatus(i.id, 2);
                    toast("Marked as learned");
                    changed();
                    Ui.Confetti.burst((ViewGroup) getWindow().getDecorView());
                }), space());
        if (today) actions.addView(round(R.drawable.ic_next, "Next item", NAVY, () -> step(i.category, 1)), space());
        page.addView(actions, spaced());

        button("Status: " + Store.STATUSES[store.status(i.id)], () -> new AlertDialog.Builder(this)
                .setTitle("Learning status")
                .setItems(Store.STATUSES, (d, n) -> { store.setStatus(i.id, n); changed(); })
                .show());
        button("I reviewed this (" + store.reviews(i.id) + ")", () -> { store.log(i.id, "Reviewed"); changed(); });
        if (Core.isOwn(i)) {
            button("Edit", () -> { editId = i.id; formLevel = i.level; editing = true; render(); });
            button("Delete", () -> new AlertDialog.Builder(this)
                    .setMessage("Delete \u201C" + i.title + "\u201D?")
                    .setPositiveButton("Delete", (d, n) -> { store.deleteOwn(i.id); openId = null; changed(); })
                    .setNegativeButton("Keep", null)
                    .show());
        }
        List<String> history = store.history(i.id, 5);
        for (String line : history) page.addView(text(line, 12, MUTED, false));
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
        profile();
        LinearLayout whole = page;

        page = section("Account");
        account();

        page = whole;
        page = section("Learning levels");
        for (int c = 0; c < 3; c++) {
            final String cat = Core.CATEGORIES[c];
            page.addView(text(NAMES[c], 13, COLORS[c], true));
            LinearLayout row = row();
            for (int l = 0; l < 3; l++) {
                final int level = l;
                TextView chip = choice(Core.LEVELS[l], store.level(cat) == l, COLORS[c]);
                tap(chip, () -> { store.put("level." + cat, level); changed(); });
                row.addView(chip, weighted());
            }
            page.addView(row, spaced());
        }

        page = whole;
        page = section("Widget studio");
        widgetStudio();

        page = whole;
        page = section("Daily reminder");
        boolean on = store.get("local.reminder.on", 0) == 1;
        int minutes = store.get("local.reminder.minutes", 19 * 60);
        Switch remind = new Switch(this);
        remind.setText("Remind me every day");
        remind.setTextColor(INK);
        remind.setMinHeight(dp(48));
        remind.setChecked(on);
        remind.setOnCheckedChangeListener((view, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
                return;
            }
            store.put("local.reminder.on", checked ? 1 : 0);
            Reminder.schedule(this);
        });
        page.addView(remind);
        button(String.format(Locale.ROOT, "Time: %02d:%02d", minutes / 60, minutes % 60), () ->
                new TimePickerDialog(this, (picker, h, m) -> {
                    store.put("local.reminder.minutes", h * 60 + m);
                    Reminder.schedule(this);
                    render();
                }, minutes / 60, minutes % 60, true).show());

        page = whole;
        page = section("Offline and privacy");
        page.addView(text("Items on this phone work offline. New shared items need one sync. "
                + "Guest data stays on this phone. Member data is also stored online, "
                + "where only your account can read it through the app. The project owner can see the database.", 13, MUTED, false));
        page.addView(text("Per Day 0.4 · Learn a little every day", 13, MUTED, false));
        page = whole;
    }

    private void profile() {
        boolean member = member();
        LinearLayout hero = column();
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(20), dp(20), dp(20), dp(20));
        hero.setBackground(member ? premium() : round(Color.WHITE));
        hero.setElevation(dp(member ? 10 : 3));
        hero.addView(avatar(76), new LinearLayout.LayoutParams(dp(84), dp(84)));
        hero.addView(centered(displayName(), 18, member ? Color.WHITE : INK, true));
        hero.addView(badge());

        int learned = 0, saved = 0;
        for (Core.Item i : store.all) {
            if (store.status(i.id) == 2) learned++;
            if (store.saved(i.id)) saved++;
        }
        int[] numbers = {learned, saved, store.streak()};
        String[] names = {"Learned", "Saved", "Day streak"};
        LinearLayout stats = row();
        stats.setPadding(0, dp(12), 0, 0);
        for (int n = 0; n < 3; n++) {
            LinearLayout one = column();
            one.addView(centered(String.valueOf(numbers[n]), 22, member ? Ui.GOLD : BLUE, true));
            one.addView(centered(names[n], 12, member ? Color.WHITE : MUTED, false));
            stats.addView(one, new LinearLayout.LayoutParams(0, -2, 1));
        }
        hero.addView(stats, new LinearLayout.LayoutParams(-1, -2));
        page.addView(hero, spaced());

        if (!member) {
            LinearLayout join = card(false);
            join.setBackground(premium());
            join.addView(text("\u2605 Join the Per Day community", 16, Ui.GOLD, true));
            join.addView(text("Members get no 25-item limit, the shared library, sync between phones, "
                    + "3 more widget styles and the gold member look. Free, with admin approval.", 13, Color.WHITE, false));
        }
    }

    private void widgetStudio() {
        int style = WidgetStyle.style(store), shape = WidgetStyle.shape(store);
        LinearLayout preview = column();
        preview.setBackgroundResource(WidgetStyle.background(style, shape));
        preview.setPadding(dp(shape == 2 ? 30 : 18), dp(14), dp(18), dp(14));
        preview.addView(text("Words    Grammar    Formulas", 12, Color.WHITE, true));
        Core.Item word = store.current("vocab");
        if (word != null) {
            preview.addView(text(word.title, 18, Color.WHITE, true));
            preview.addView(text(word.main, 12, Color.WHITE, false));
        }
        page.addView(preview, spaced());

        page.addView(text("Style", 13, MUTED, true));
        LinearLayout swatches = row();
        for (int n = 0; n < WidgetStyle.STYLES.length; n++) {
            final int k = n;
            boolean locked = store.guest() && n >= WidgetStyle.FREE;
            LinearLayout one = column();
            one.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView dot = centered(locked ? "\u2605" : n == style ? "\u2713" : "", 16, Color.WHITE, true);
            dot.setBackgroundResource(WidgetStyle.background(n, 0));
            dot.setContentDescription(WidgetStyle.STYLES[n] + (locked ? ", members only" : ""));
            one.addView(dot, new LinearLayout.LayoutParams(dp(48), dp(48)));
            one.addView(centered(WidgetStyle.STYLES[n], 11, INK, n == style));
            tap(one, () -> {
                if (locked) toast(WidgetStyle.STYLES[k] + " is a member style.");
                else { store.put("local.widget.style", k); changed(); }
            });
            swatches.addView(one, new LinearLayout.LayoutParams(0, -2, 1));
        }
        page.addView(swatches, spaced());

        page.addView(text("Shape", 13, MUTED, true));
        LinearLayout shapes = row();
        for (int n = 0; n < WidgetStyle.SHAPES.length; n++) {
            final int k = n;
            TextView chip = choice(WidgetStyle.SHAPES[n], n == shape, NAVY);
            tap(chip, () -> { store.put("local.widget.shape", k); changed(); });
            shapes.addView(chip, weighted());
        }
        page.addView(shapes);
    }

    // ---- identity: guest or member ----

    private boolean member() { return !store.guest(); }

    private String displayName() {
        if (!cloud.signedIn()) return "Guest learner";
        String name = store.string("local.name", "");
        return name.isEmpty() ? cloud.email() : name;
    }

    private TextView avatar(int size) {
        TextView a = centered(cloud.signedIn() ? displayName().substring(0, 1).toUpperCase(Locale.ROOT) : "G",
                size / 3, member() ? DARK : Color.WHITE, true);
        GradientDrawable d = pill(member() ? Ui.GOLD : 0xFF9AA0B5);
        d.setStroke(dp(3), member() ? 0xFFFFF0C2 : 0xFFE3E5EC);
        a.setBackground(d);
        return a;
    }

    private TextView badge() {
        TextView t = tag(member() ? "\u2605 MEMBER" : "GUEST", member() ? Ui.GOLD : 0xFFE3E5EC, member() ? DARK : MUTED);
        return t;
    }

    private GradientDrawable premium() {
        GradientDrawable d = round(DARK);
        d.setOrientation(GradientDrawable.Orientation.TL_BR);
        d.setColors(new int[] {DARK, 0xFF4B2A86});
        d.setStroke(dp(1), Ui.GOLD);
        return d;
    }

    private Ui.Header headerLook(int color) {
        return new Ui.Header(color, dp(36), member());
    }

    private LinearLayout section(String title) {
        LinearLayout box = card(false);
        box.addView(text(title, 16, NAVY, true));
        return box;
    }

    private TextView choice(String label, boolean on, int color) {
        TextView t = centered(label, 12, on ? Color.WHITE : INK, true);
        t.setMinHeight(dp(44));
        t.setBackground(pill(on ? color : 0xFFEEEFF4));
        return t;
    }

    private LinearLayout.LayoutParams weighted() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        return p;
    }

    private void floating(View v) {
        ObjectAnimator a = ObjectAnimator.ofFloat(v, "translationY", dp(6), -dp(10));
        a.setDuration(1800);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View view) { a.start(); }
            public void onViewDetachedFromWindow(View view) { a.cancel(); }
        });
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
        LinearLayout box = column();
        page.addView(box);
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
            button("Email me a sign-in link", () -> {
                if (!value(email).contains("@")) {
                    toast("Enter your email first.");
                    return;
                }
                background(() -> {
                    cloud.sendLink(value(name), value(email));
                    return "Check your email and open the link on this phone.";
                }, null);
            });
            button("Sign in with password", () -> background(() -> {
                cloud.signIn(value(email), value(password));
                return cloud.sync();
            }, this::reload));
            button("Request an account with password", () -> {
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

    // ---- small helpers ----

    private interface Pick { void pick(int n); }
    private interface Now { int get(); }

    private static int color(String category) {
        return category.equals("vocab") ? ORANGE : category.equals("grammar") ? GREEN : BLUE;
    }

    private int learned(List<Core.Item> items) {
        int n = 0;
        for (Core.Item i : items) if (store.status(i.id) == 2) n++;
        return n;
    }

    private int percent(List<Core.Item> items) {
        return items.isEmpty() ? 0 : learned(items) * 100 / items.size();
    }

    private void body(LinearLayout whole) {
        page = column();
        page.setPadding(dp(20), dp(16), dp(20), dp(24));
        page.setClipToPadding(false);
        page.setClipChildren(false);
        whole.setClipChildren(false);
        whole.addView(page);
    }

    private void header(LinearLayout whole, int color, String title, String sub) {
        LinearLayout head = column();
        head.setBackground(headerLook(color));
        head.setPadding(dp(20), dp(24), dp(20), dp(28));
        head.addView(text(title, 28, Color.WHITE, true));
        head.addView(text(sub, 13, Color.WHITE, false));
        whole.addView(head);
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setClipChildren(false);
        return l;
    }

    private TextView centered(String s, int sp, int color, boolean bold) {
        TextView t = text(s, sp, color, bold);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private GradientDrawable pill(int color) {
        GradientDrawable d = round(color);
        d.setCornerRadius(dp(100));
        return d;
    }

    private TextView tag(String label, int back, int front) {
        TextView t = text(label, 12, front, true);
        t.setBackground(pill(back));
        t.setPadding(dp(14), dp(4), dp(14), dp(4));
        t.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        return t;
    }

    private ImageView image(int res) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        return v;
    }

    private ImageView round(int icon, String name, int color, Runnable action) {
        ImageView v = image(icon);
        v.setColorFilter(color);
        v.setPadding(dp(17), dp(17), dp(17), dp(17));
        v.setBackground(pill(Color.WHITE));
        v.setElevation(dp(6));
        v.setContentDescription(name);
        tap(v, action);
        return v;
    }

    private LinearLayout.LayoutParams space() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(60), dp(60));
        p.setMargins(dp(8), dp(8), dp(8), dp(8));
        return p;
    }

    private LinearLayout dots(int count, int active, int color, Pick pick) {
        LinearLayout line = row();
        line.setGravity(Gravity.CENTER);
        for (int n = 0; n < count; n++) {
            final int k = n;
            TextView dot = centered("\u25CF", 12, n == active ? color : (color & 0x00FFFFFF) | 0x55000000, false);
            dot.setContentDescription("Page " + (n + 1));
            dot.setOnClickListener(v -> pick.pick(k));
            line.addView(dot, new LinearLayout.LayoutParams(dp(28), dp(40)));
        }
        return line;
    }

    /** Swipe left or right to change page. */
    private void swipe(View v, int count, Now now, Pick pick) {
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) touchX = e.getX();
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float moved = e.getX() - touchX;
                int next = now.get() + (moved < 0 ? 1 : -1);
                if (Math.abs(moved) > dp(50) && next >= 0 && next < count) pick.pick(next);
            }
            return true;
        });
    }
}
