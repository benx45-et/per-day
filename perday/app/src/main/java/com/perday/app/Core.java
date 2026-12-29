package com.perday.app;

import java.util.ArrayList;
import java.util.List;

/** Learning rules in plain Java (no Android), so they can be tested on any computer. */
public final class Core {
    public static final String[] CATEGORIES = {"vocab", "grammar", "math"};
    public static final String[] LEVELS = {"Beginner", "Intermediate", "Advanced"};
    public static final int GUEST_LIMIT = 25;

    public static final class Item {
        public final String id, category, title, kind, main, second, third, example;
        public final int level;

        /** Line format: id~category~level~title~kind~main~second~third~example */
        public Item(String line) {
            String[] f = line.split("~", -1);
            if (f.length != 9) throw new IllegalArgumentException("Bad content line: " + line);
            id = f[0]; category = f[1]; level = Integer.parseInt(f[2]); title = f[3];
            kind = f[4]; main = f[5]; second = f[6]; third = f[7]; example = f[8];
        }
    }

    public interface Memory {
        int get(String key, int fallback);
        void put(String key, int value);
    }

    /** Daily target. The admin can change it. */
    public static int target(Memory m, String category) {
        return Math.max(1, m.get("target." + category, category.equals("vocab") ? 5 : 1));
    }

    /** Removes characters that would break the saved line format. */
    public static String clean(String text) {
        return text.replace('~', '-').replaceAll("[\\t\\r\\n]+", " ").trim();
    }

    public static boolean isOwn(Item i) {
        return i.id.startsWith("u-");
    }

    /** Guests see the first 25 shared items of a category, plus up to 25 of their own. */
    public static List<Item> accessible(List<Item> all, String category, boolean guest) {
        List<Item> out = new ArrayList<>();
        int shared = 0, own = 0;
        for (Item i : all) {
            if (!i.category.equals(category)) continue;
            int count = isOwn(i) ? ++own : ++shared;
            if (!guest || count <= GUEST_LIMIT) out.add(i);
        }
        return out;
    }

    public static List<Item> pool(List<Item> all, String category, int level, boolean guest) {
        List<Item> out = new ArrayList<>();
        for (Item i : accessible(all, category, guest)) {
            if (i.level == level) out.add(i);
        }
        return out;
    }

    /*
     * Positions only ever count upward; the list index is position % size.
     * That is why the library restarts from item 1 by itself.
     * Each category and level keeps its own position.
     */
    private static void roll(Memory m, String k, int today, int target) {
        int day = m.get(k + "day", -1);
        if (day == today) return;
        if (day != -1) {
            int start = Math.max(m.get(k + "start", 0) + target, m.get(k + "far", 0));
            m.put(k + "start", start);
            m.put(k + "cursor", start);
            m.put(k + "far", start);
        }
        m.put(k + "day", today);
    }

    public static int cursor(Memory m, String category, int level, int today) {
        String k = category + level + ".";
        roll(m, k, today, target(m, category));
        return m.get(k + "cursor", 0);
    }

    /** delta is +1 for Next and -1 for Previous. */
    public static void move(Memory m, String category, int level, int today, int delta) {
        String k = category + level + ".";
        int cursor = Math.max(0, cursor(m, category, level, today) + delta);
        m.put(k + "cursor", cursor);
        m.put(k + "far", Math.max(m.get(k + "far", 0), cursor));
    }

    /** "2/5" inside today's set, otherwise "Extra". */
    public static String badge(Memory m, String category, int level, int today) {
        int offset = cursor(m, category, level, today) - m.get(category + level + ".start", 0);
        int target = target(m, category);
        return offset >= 0 && offset < target ? (offset + 1) + "/" + target : "Extra";
    }
}
