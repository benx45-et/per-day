package com.perday.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** One widget, three tabs. */
public class PerDayWidget extends AppWidgetProvider {
    private static final String TAB = "com.perday.app.TAB", MOVE = "com.perday.app.MOVE";

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        refresh(c);
    }

    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String action = i.getAction();
        if (TAB.equals(action)) {
            new Store(c).put("local.widget.tab", i.getIntExtra("value", 0));
            refresh(c);
        } else if (MOVE.equals(action)) {
            Store s = new Store(c);
            s.move(Core.CATEGORIES[s.get("local.widget.tab", 0)], i.getIntExtra("value", 1));
            refresh(c);
        }
    }

    static void refresh(Context c) {
        Store s = new Store(c);
        int tab = s.get("local.widget.tab", 0);
        String cat = Core.CATEGORIES[tab];
        Core.Item item = s.current(cat);

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setInt(R.id.root, "setBackgroundResource",
                WidgetStyle.background(WidgetStyle.style(s), WidgetStyle.shape(s)));
        float dp = c.getResources().getDisplayMetrics().density;
        int side = Math.round((WidgetStyle.shape(s) == 2 ? 26 : 12) * dp), edge = Math.round(12 * dp);
        v.setViewPadding(R.id.root, side, edge, side, edge);
        int[] tabs = {R.id.tab_vocab, R.id.tab_grammar, R.id.tab_math};
        for (int n = 0; n < 3; n++) {
            v.setInt(tabs[n], "setBackgroundResource", n == tab ? R.drawable.pill : 0);
            v.setOnClickPendingIntent(tabs[n], send(c, TAB, n, 10 + n));
        }
        v.setOnClickPendingIntent(R.id.previous, send(c, MOVE, -1, 20));
        v.setOnClickPendingIntent(R.id.next, send(c, MOVE, 1, 21));

        if (item != null) {
            String[] left = {"Word", "Rule", "Formula"};
            String[] right = {"Similar words", "Structure and example", "Symbols"};
            v.setTextViewText(R.id.badge, s.badge(cat));
            v.setTextViewText(R.id.left_label, left[tab]);
            v.setTextViewText(R.id.title, tab == 2 ? item.kind : item.title);
            v.setTextViewText(R.id.meaning, item.main);
            v.setTextViewText(R.id.right_label, right[tab]);
            v.setTextViewText(R.id.side, tab == 0 ? item.second.replace(", ", "\n")
                    : tab == 1 ? item.second + "\n" + item.example : item.second);

            Intent open = new Intent(c, MainActivity.class)
                    .putExtra("id", item.id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            v.setOnClickPendingIntent(R.id.content, PendingIntent.getActivity(c, 30, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        AppWidgetManager.getInstance(c)
                .updateAppWidget(new ComponentName(c, PerDayWidget.class), v);
    }

    private static PendingIntent send(Context c, String action, int value, int code) {
        Intent i = new Intent(c, PerDayWidget.class).setAction(action).putExtra("value", value);
        return PendingIntent.getBroadcast(c, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
