package com.perday.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** The shared design system: colors, cards, buttons and fields. */
abstract class Screen extends Activity {
    static final int NAVY = 0xFF010E4A, BLUE = 0xFF216CFF, BG = 0xFFF5F7FC,
            INK = 0xFF14213D, MUTED = 0xFF5B6580, RED = 0xFFD32F2F, PALE = 0xFFD6E4FF;

    interface Job { String run() throws Exception; }

    LinearLayout page;
    private boolean busy;

    /** Runs network work off the main thread and shows the result. */
    void background(Job job, Runnable after) {
        if (busy) return;
        busy = true;
        toast("Please wait…");
        new Thread(() -> {
            String message;
            boolean ok = true;
            try {
                message = job.run();
            } catch (Exception e) {
                message = e.getMessage();
                ok = false;
            }
            final String shown = message;
            final boolean success = ok;
            runOnUiThread(() -> {
                busy = false;
                if (shown != null) toast(shown);
                if (success && after != null && !isDestroyed()) after.run();
            });
        }).start();
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    void heading(String title, String sub) {
        page.addView(text(title, 30, NAVY, true));
        page.addView(text(sub, 14, MUTED, false), spaced());
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout card(boolean brand) {
        LinearLayout c = column();
        c.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable d = round(Color.WHITE);
        if (brand) {
            d.setOrientation(GradientDrawable.Orientation.TL_BR);
            d.setColors(new int[] {NAVY, BLUE});
        }
        c.setBackground(d);
        page.addView(c, spaced());
        return c;
    }

    TextView button(String label, Runnable action) {
        TextView b = chip(label, true);
        tap(b, action);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        page.addView(b, p);
        return b;
    }

    EditText field(String hint, String value, boolean password) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(password
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setMinHeight(dp(52));
        page.addView(e, spaced());
        return e;
    }

    static String value(EditText e) { return e.getText().toString().trim(); }

    TextView chip(String label, boolean on) {
        TextView t = text(label, 14, on ? Color.WHITE : INK, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        t.setBackground(round(on ? BLUE : Color.WHITE));
        return t;
    }

    TextView row(String label, Runnable action) {
        TextView t = text(label, 16, INK, false);
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setBackground(round(Color.WHITE));
        tap(t, action);
        return t;
    }

    TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(3), 0, dp(3));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    GradientDrawable round(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(20));
        return d;
    }

    LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        return p;
    }

    void tap(View v, Runnable r) {
        v.setOnClickListener(x -> x.animate().scaleX(0.97f).scaleY(0.97f).setDuration(60).withEndAction(() -> {
            x.setScaleX(1f);
            x.setScaleY(1f);
            r.run();
        }));
    }

    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
