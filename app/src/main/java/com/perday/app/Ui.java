package com.perday.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import java.util.Random;

/** Drawn pieces and effects. */
final class Ui {
    static final int GOLD = 0xFFFFCF5C;

    static int darker(int color) {
        return 0xFF000000 | ((color >> 16 & 255) * 7 / 10) << 16 | ((color >> 8 & 255) * 7 / 10) << 8
                | ((color & 255) * 7 / 10);
    }

    /** Fills up from zero when it appears. */
    abstract static class Growing extends View {
        float grow = 1;

        Growing(Context c) { super(c); }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0, 1);
            a.setDuration(800);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(x -> {
                grow = (float) x.getAnimatedValue();
                invalidate();
            });
            a.start();
        }
    }

    static final class Ring extends Growing {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int percent, color;

        Ring(Context c, int percent, int color) {
            super(c);
            this.percent = percent;
            this.color = color;
            setContentDescription(percent + " percent learned");
        }

        @Override protected void onDraw(Canvas canvas) {
            float size = Math.min(getWidth(), getHeight()), stroke = size * 0.08f;
            RectF oval = new RectF(stroke, stroke, size - stroke, size - stroke);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor((color & 0x00FFFFFF) | 0x55000000);
            canvas.drawOval(oval, paint);
            paint.setColor(color);
            canvas.drawArc(oval, -90, 360f * percent / 100 * grow, false, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size * 0.26f);
            paint.setFakeBoldText(true);
            canvas.drawText(Math.round(percent * grow) + "%", size / 2, size / 2 + size * 0.09f, paint);
        }
    }

    static final class Bar extends Growing {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float fraction;
        private final int color;

        Bar(Context c, float fraction, int color) {
            super(c);
            this.fraction = fraction;
            this.color = color;
        }

        @Override protected void onDraw(Canvas canvas) {
            float h = getHeight(), w = getWidth();
            paint.setColor(0xFFE3E5EC);
            canvas.drawRoundRect(0, 0, w, h, h / 2, h / 2, paint);
            paint.setColor(color);
            if (fraction > 0) canvas.drawRoundRect(0, 0, Math.max(h, w * fraction * grow), h, h / 2, h / 2, paint);
        }
    }

    /** Gradient header with soft circles. Members also get gold sparkles. */
    static final class Header extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private final float radius;
        private final boolean member;

        Header(int color, float radius, boolean member) {
            this.color = color;
            this.radius = radius;
            this.member = member;
        }

        @Override public void draw(Canvas canvas) {
            float w = getBounds().width(), h = getBounds().height();
            Path shape = new Path();
            shape.addRoundRect(new RectF(0, 0, w, h),
                    new float[] {0, 0, 0, 0, radius, radius, radius, radius}, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(shape);
            paint.setShader(new LinearGradient(0, 0, w, h, color, darker(color), Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            paint.setColor(0x1FFFFFFF);
            canvas.drawCircle(w * 0.85f, h * 0.15f, w * 0.28f, paint);
            canvas.drawCircle(w * 0.62f, h * 0.75f, w * 0.18f, paint);
            if (member) {
                paint.setColor(GOLD);
                float[][] stars = {{0.72f, 0.16f, 0.018f}, {0.93f, 0.46f, 0.012f}, {0.55f, 0.34f, 0.009f}};
                for (float[] s : stars) sparkle(canvas, w * s[0], h * s[1], w * s[2]);
            }
            canvas.restore();
        }

        private void sparkle(Canvas canvas, float x, float y, float r) {
            Path p = new Path();
            p.moveTo(x, y - r);
            p.quadTo(x, y, x + r, y);
            p.quadTo(x, y, x, y + r);
            p.quadTo(x, y, x - r, y);
            p.quadTo(x, y, x, y - r);
            canvas.drawPath(p, paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** A short burst of paper pieces, shown when something is learned. */
    static final class Confetti extends View {
        private static final int[] COLORS = {0xFFFFAB2B, 0xFF00A857, 0xFF0A84D6, 0xFFFF6B63, GOLD};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float t;

        private Confetti(Context c) { super(c); }

        static void burst(ViewGroup over) {
            Confetti view = new Confetti(over.getContext());
            over.addView(view, new ViewGroup.LayoutParams(-1, -1));
            ValueAnimator a = ValueAnimator.ofFloat(0, 1);
            a.setDuration(1100);
            a.addUpdateListener(x -> {
                view.t = (float) x.getAnimatedValue();
                view.invalidate();
                if (view.t >= 1) view.post(() -> over.removeView(view));
            });
            a.start();
        }

        @Override protected void onDraw(Canvas canvas) {
            Random random = new Random(7);
            float w = getWidth(), h = getHeight(), size = w * 0.018f;
            for (int i = 0; i < 70; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                float speed = 0.2f + random.nextFloat() * 0.5f;
                float x = w / 2 + (float) Math.cos(angle) * w * speed * t;
                float y = h * 0.55f + (float) Math.sin(angle) * w * speed * t + h * 0.3f * t * t;
                paint.setColor(COLORS[i % COLORS.length]);
                paint.setAlpha((int) (255 * (1 - t)));
                canvas.drawRect(x, y, x + size, y + size * 1.6f, paint);
            }
        }
    }
}
