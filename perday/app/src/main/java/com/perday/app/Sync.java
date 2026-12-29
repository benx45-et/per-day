package com.perday.app;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Merges two copies of a user's data. Plain Java, so it can be tested.
 * Lines: "K key updatedMillis value" or "H item event millis", separated by tabs.
 */
public final class Sync {
    public static String merge(String a, String b) {
        Map<String, String[]> out = new LinkedHashMap<>();
        for (String line : (a + "\n" + b).split("\n")) {
            String[] f = line.split("\t", -1);
            if (f.length != 4) continue;
            if (f[0].equals("H")) {
                out.put(line, f); // history is never overwritten
                continue;
            }
            String id = "K\t" + f[1];
            String[] old = out.get(id);
            if (old == null || wins(f, old)) out.put(id, f);
        }
        StringBuilder s = new StringBuilder();
        for (String[] f : out.values()) s.append(String.join("\t", f)).append('\n');
        return s.toString();
    }

    /** Daily positions never go backwards. Everything else: the newest change wins. */
    private static boolean wins(String[] f, String[] old) {
        String k = f[1];
        if (k.endsWith(".day") || k.endsWith(".start") || k.endsWith(".far")) {
            return Long.parseLong(f[3]) > Long.parseLong(old[3]);
        }
        return Long.parseLong(f[2]) > Long.parseLong(old[2]);
    }
}
