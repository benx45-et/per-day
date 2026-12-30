package com.perday.app;

/** The widget looks a user can pick. The first two styles are free for guests. */
final class WidgetStyle {
    static final int FREE = 2;
    static final String[] STYLES = {"Ocean", "Sunset", "Forest", "Berry", "Night"};
    static final String[] SHAPES = {"Rounded", "Square", "Capsule"};
    private static final int[][] BACKGROUNDS = {
            {R.drawable.w_ocean_round, R.drawable.w_ocean_square, R.drawable.w_ocean_capsule},
            {R.drawable.w_sunset_round, R.drawable.w_sunset_square, R.drawable.w_sunset_capsule},
            {R.drawable.w_forest_round, R.drawable.w_forest_square, R.drawable.w_forest_capsule},
            {R.drawable.w_berry_round, R.drawable.w_berry_square, R.drawable.w_berry_capsule},
            {R.drawable.w_night_round, R.drawable.w_night_square, R.drawable.w_night_capsule}};

    static int style(Store s) {
        int n = s.get("local.widget.style", 0);
        return s.guest() && n >= FREE ? 0 : n;
    }

    static int shape(Store s) { return s.get("local.widget.shape", 0); }

    static int background(int style, int shape) { return BACKGROUNDS[style][shape]; }
}
