package com.kineplot.studio.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Crisp procedural vector icons matching KinePlot's exact Web App SVGs (index.html & studio.html).
 */
public class VectorIcons {

    public static Drawable create(String name, int color, float density) {
        return new IconDrawable(name, color, density);
    }

    private static class IconDrawable extends Drawable {
        private final String name;
        private final int baseColor;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dp;

        IconDrawable(String name, int color, float dp) {
            this.name = name;
            this.baseColor = color;
            this.dp = dp;
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(1.75f * dp);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), h = b.height(), s = Math.min(w, h);
            float cx = b.centerX(), cy = b.centerY(), r = s * 0.34f;
            p.setColor(baseColor);
            p.setStrokeWidth(Math.max(1.5f * dp, s * 0.085f));
            p.setStyle(Paint.Style.STROKE);

            Path path = new Path();
            switch (name) {
                case "kineplot_logo":
                    // Exact KinePlot Red-Thread 3-Pin Brand Mark from index.html!
                    p.setColor(0xFFE5383B);
                    p.setStrokeWidth(Math.max(2.0f * dp, s * 0.10f));
                    path.moveTo(cx - r * 0.78f, cy + r * 0.65f);
                    path.lineTo(cx, cy - r * 0.58f);
                    path.lineTo(cx + r * 0.78f, cy + r * 0.22f);
                    c.drawPath(path, p);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0xFFE5383B);
                    c.drawCircle(cx, cy - r * 0.58f, r * 0.32f, p);
                    p.setColor(Color.WHITE);
                    c.drawCircle(cx, cy - r * 0.58f, r * 0.12f, p);
                    p.setColor(0xFFF5F6F8);
                    c.drawCircle(cx - r * 0.78f, cy + r * 0.65f, r * 0.24f, p);
                    c.drawCircle(cx + r * 0.78f, cy + r * 0.22f, r * 0.24f, p);
                    break;
                case "home":
                    path.moveTo(cx - r * 0.85f, cy - r * 0.1f);
                    path.lineTo(cx, cy - r * 0.85f);
                    path.lineTo(cx + r * 0.85f, cy - r * 0.1f);
                    path.lineTo(cx + r * 0.85f, cy + r * 0.82f);
                    path.lineTo(cx - r * 0.85f, cy + r * 0.82f);
                    path.close();
                    c.drawPath(path, p);
                    c.drawRect(cx - r * 0.26f, cy + r * 0.15f, cx + r * 0.26f, cy + r * 0.82f, p);
                    break;
                case "folder":
                    path.moveTo(cx - r * 0.88f, cy - r * 0.62f);
                    path.lineTo(cx - r * 0.22f, cy - r * 0.62f);
                    path.lineTo(cx, cy - r * 0.35f);
                    path.lineTo(cx + r * 0.88f, cy - r * 0.35f);
                    path.lineTo(cx + r * 0.88f, cy + r * 0.72f);
                    path.lineTo(cx - r * 0.88f, cy + r * 0.72f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                case "settings":
                    // Precision 8-tooth studio gear icon
                    c.drawCircle(cx, cy, r * 0.34f, p);
                    c.drawCircle(cx, cy, r * 0.66f, p);
                    for (int a = 0; a < 360; a += 45) {
                        double rad = Math.toRadians(a);
                        c.drawLine(cx + (float) Math.cos(rad) * r * 0.68f, cy + (float) Math.sin(rad) * r * 0.68f,
                                cx + (float) Math.cos(rad) * r * 0.96f, cy + (float) Math.sin(rad) * r * 0.96f, p);
                    }
                    break;
                case "play_glyph":
                    p.setStyle(Paint.Style.FILL);
                    path.moveTo(cx - r * 0.42f, cy - r * 0.65f);
                    path.lineTo(cx + r * 0.68f, cy);
                    path.lineTo(cx - r * 0.42f, cy + r * 0.65f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                case "pause_glyph":
                    p.setStyle(Paint.Style.FILL);
                    c.drawRoundRect(new RectF(cx - r * 0.56f, cy - r * 0.62f, cx - r * 0.16f, cy + r * 0.62f), 1.5f * dp, 1.5f * dp, p);
                    c.drawRoundRect(new RectF(cx + r * 0.16f, cy - r * 0.62f, cx + r * 0.56f, cy + r * 0.62f), 1.5f * dp, 1.5f * dp, p);
                    break;
                case "photo":
                    c.drawRoundRect(new RectF(cx - r * 0.85f, cy - r * 0.78f, cx + r * 0.85f, cy + r * 0.78f), 2.5f * dp, 2.5f * dp, p);
                    c.drawCircle(cx - r * 0.32f, cy - r * 0.28f, r * 0.15f, p);
                    path.moveTo(cx - r * 0.72f, cy + r * 0.52f);
                    path.lineTo(cx - r * 0.18f, cy + r * 0.02f);
                    path.lineTo(cx + r * 0.18f, cy + r * 0.32f);
                    path.lineTo(cx + r * 0.48f, cy - r * 0.05f);
                    path.lineTo(cx + r * 0.78f, cy + r * 0.52f);
                    c.drawPath(path, p);
                    break;
                case "video":
                    c.drawRoundRect(new RectF(cx - r * 0.88f, cy - r * 0.62f, cx + r * 0.32f, cy + r * 0.62f), 2.5f * dp, 2.5f * dp, p);
                    path.moveTo(cx + r * 0.36f, cy - r * 0.22f);
                    path.lineTo(cx + r * 0.90f, cy - r * 0.52f);
                    path.lineTo(cx + r * 0.90f, cy + r * 0.52f);
                    path.lineTo(cx + r * 0.36f, cy + r * 0.22f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                case "mic":
                    c.drawRoundRect(new RectF(cx - r * 0.32f, cy - r * 0.85f, cx + r * 0.32f, cy + r * 0.12f), r * 0.32f, r * 0.32f, p);
                    c.drawArc(new RectF(cx - r * 0.62f, cy - r * 0.32f, cx + r * 0.62f, cy + r * 0.45f), 0, 180, false, p);
                    c.drawLine(cx, cy + r * 0.45f, cx, cy + r * 0.85f, p);
                    c.drawLine(cx - r * 0.35f, cy + r * 0.85f, cx + r * 0.35f, cy + r * 0.85f, p);
                    break;
                case "doc":
                    path.moveTo(cx - r * 0.66f, cy - r * 0.85f);
                    path.lineTo(cx + r * 0.22f, cy - r * 0.85f);
                    path.lineTo(cx + r * 0.66f, cy - r * 0.42f);
                    path.lineTo(cx + r * 0.66f, cy + r * 0.85f);
                    path.lineTo(cx - r * 0.66f, cy + r * 0.85f);
                    path.close();
                    c.drawPath(path, p);
                    c.drawLine(cx - r * 0.32f, cy, cx + r * 0.32f, cy, p);
                    c.drawLine(cx - r * 0.32f, cy + r * 0.38f, cx + r * 0.18f, cy + r * 0.38f, p);
                    break;
                case "text_t":
                    c.drawLine(cx - r * 0.72f, cy - r * 0.72f, cx + r * 0.72f, cy - r * 0.72f, p);
                    c.drawLine(cx, cy - r * 0.72f, cx, cy + r * 0.78f, p);
                    c.drawLine(cx - r * 0.32f, cy + r * 0.78f, cx + r * 0.32f, cy + r * 0.78f, p);
                    break;
                case "wave":
                    path.moveTo(cx - r * 0.88f, cy);
                    path.lineTo(cx - r * 0.52f, cy);
                    path.lineTo(cx - r * 0.28f, cy - r * 0.68f);
                    path.lineTo(cx + r * 0.04f, cy + r * 0.68f);
                    path.lineTo(cx + r * 0.34f, cy - r * 0.42f);
                    path.lineTo(cx + r * 0.56f, cy + r * 0.22f);
                    path.lineTo(cx + r * 0.88f, cy);
                    c.drawPath(path, p);
                    break;
                case "target":
                    c.drawCircle(cx, cy, r * 0.82f, p);
                    c.drawCircle(cx, cy, r * 0.42f, p);
                    c.drawLine(cx, cy - r * 0.95f, cx, cy - r * 0.58f, p);
                    c.drawLine(cx, cy + r * 0.58f, cx, cy + r * 0.95f, p);
                    break;
                case "arrow_up_right":
                    c.drawLine(cx - r * 0.65f, cy + r * 0.65f, cx + r * 0.65f, cy - r * 0.65f, p);
                    path.moveTo(cx - r * 0.12f, cy - r * 0.65f);
                    path.lineTo(cx + r * 0.65f, cy - r * 0.65f);
                    path.lineTo(cx + r * 0.65f, cy + r * 0.12f);
                    c.drawPath(path, p);
                    break;
                case "search":
                    c.drawCircle(cx - r * 0.15f, cy - r * 0.15f, r * 0.62f, p);
                    c.drawLine(cx + r * 0.32f, cy + r * 0.32f, cx + r * 0.85f, cy + r * 0.85f, p);
                    break;
                case "sun":
                    c.drawCircle(cx, cy, r * 0.38f, p);
                    for (int a = 0; a < 360; a += 45) {
                        double rad = Math.toRadians(a);
                        c.drawLine(cx + (float) Math.cos(rad) * r * 0.62f, cy + (float) Math.sin(rad) * r * 0.62f,
                                cx + (float) Math.cos(rad) * r * 0.92f, cy + (float) Math.sin(rad) * r * 0.92f, p);
                    }
                    break;
                case "phone_vertical":
                    c.drawRoundRect(new RectF(cx - r * 0.56f, cy - r * 0.9f, cx + r * 0.56f, cy + r * 0.9f), 2.5f * dp, 2.5f * dp, p);
                    c.drawLine(cx - r * 0.2f, cy + r * 0.62f, cx + r * 0.2f, cy + r * 0.62f, p);
                    break;
                case "guide":
                    c.drawCircle(cx, cy, r * 0.85f, p);
                    c.drawArc(new RectF(cx - r * 0.3f, cy - r * 0.48f, cx + r * 0.3f, cy + r * 0.05f), -170, 250, false, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx, cy + r * 0.42f, r * 0.1f, p);
                    break;
                case "plus":
                    p.setStrokeWidth(Math.max(2.2f * dp, s * 0.11f));
                    c.drawLine(cx, cy - r * 0.72f, cx, cy + r * 0.72f, p);
                    c.drawLine(cx - r * 0.72f, cy, cx + r * 0.72f, cy, p);
                    break;
                case "back":
                    path.moveTo(cx + r * 0.35f, cy - r * 0.85f);
                    path.lineTo(cx - r * 0.45f, cy);
                    path.lineTo(cx + r * 0.35f, cy + r * 0.85f);
                    c.drawPath(path, p);
                    break;
                case "undo":
                    path.moveTo(cx - r * 0.7f, cy - r * 0.1f);
                    path.lineTo(cx - r * 0.2f, cy - r * 0.6f);
                    path.moveTo(cx - r * 0.7f, cy - r * 0.1f);
                    path.lineTo(cx - r * 0.2f, cy + r * 0.4f);
                    c.drawPath(path, p);
                    c.drawArc(new RectF(cx - r * 0.65f, cy - r * 0.1f, cx + r * 0.8f, cy + r * 0.9f), -90, 180, false, p);
                    break;
                case "redo":
                    path.moveTo(cx + r * 0.7f, cy - r * 0.1f);
                    path.lineTo(cx + r * 0.2f, cy - r * 0.6f);
                    path.moveTo(cx + r * 0.7f, cy - r * 0.1f);
                    path.lineTo(cx + r * 0.2f, cy + r * 0.4f);
                    c.drawPath(path, p);
                    c.drawArc(new RectF(cx - r * 0.8f, cy - r * 0.1f, cx + r * 0.65f, cy + r * 0.9f), -90, -180, false, p);
                    break;
                case "split":
                    c.drawLine(cx, cy - r, cx, cy + r, p);
                    c.drawRoundRect(new RectF(cx - r * 0.95f, cy - r * 0.55f, cx - r * 0.28f, cy + r * 0.55f), 2 * dp, 2 * dp, p);
                    c.drawRoundRect(new RectF(cx + r * 0.28f, cy - r * 0.55f, cx + r * 0.95f, cy + r * 0.55f), 2 * dp, 2 * dp, p);
                    break;
                case "cut":
                    c.drawCircle(cx - r * 0.52f, cy + r * 0.52f, r * 0.28f, p);
                    c.drawCircle(cx + r * 0.52f, cy + r * 0.52f, r * 0.28f, p);
                    c.drawLine(cx - r * 0.35f, cy + r * 0.3f, cx + r * 0.65f, cy - r * 0.75f, p);
                    c.drawLine(cx + r * 0.35f, cy + r * 0.3f, cx - r * 0.65f, cy - r * 0.75f, p);
                    break;
                case "copy":
                    c.drawRoundRect(new RectF(cx - r * 0.3f, cy - r * 0.3f, cx + r * 0.85f, cy + r * 0.85f), 2 * dp, 2 * dp, p);
                    path.moveTo(cx - r * 0.3f, cy + r * 0.35f);
                    path.lineTo(cx - r * 0.8f, cy + r * 0.35f);
                    path.lineTo(cx - r * 0.8f, cy - r * 0.8f);
                    path.lineTo(cx + r * 0.35f, cy - r * 0.8f);
                    path.lineTo(cx + r * 0.35f, cy - r * 0.3f);
                    c.drawPath(path, p);
                    break;
                case "paste":
                    c.drawRoundRect(new RectF(cx - r * 0.68f, cy - r * 0.65f, cx + r * 0.68f, cy + r * 0.85f), 2 * dp, 2 * dp, p);
                    c.drawRoundRect(new RectF(cx - r * 0.32f, cy - r * 0.9f, cx + r * 0.32f, cy - r * 0.45f), 1.5f * dp, 1.5f * dp, p);
                    break;
                case "layer_up":
                    c.drawLine(cx, cy + r * 0.85f, cx, cy - r * 0.85f, p);
                    path.moveTo(cx - r * 0.6f, cy - r * 0.2f);
                    path.lineTo(cx, cy - r * 0.85f);
                    path.lineTo(cx + r * 0.6f, cy - r * 0.2f);
                    c.drawPath(path, p);
                    break;
                case "layer_down":
                    c.drawLine(cx, cy - r * 0.85f, cx, cy + r * 0.85f, p);
                    path.moveTo(cx - r * 0.6f, cy + r * 0.2f);
                    path.lineTo(cx, cy + r * 0.85f);
                    path.lineTo(cx + r * 0.6f, cy + r * 0.2f);
                    c.drawPath(path, p);
                    break;
                case "delete":
                    c.drawLine(cx - r * 0.85f, cy - r * 0.55f, cx + r * 0.85f, cy - r * 0.55f, p);
                    c.drawLine(cx - r * 0.32f, cy - r * 0.85f, cx + r * 0.32f, cy - r * 0.85f, p);
                    path.moveTo(cx - r * 0.62f, cy - r * 0.55f);
                    path.lineTo(cx - r * 0.48f, cy + r * 0.85f);
                    path.lineTo(cx + r * 0.48f, cy + r * 0.85f);
                    path.lineTo(cx + r * 0.62f, cy - r * 0.55f);
                    c.drawPath(path, p);
                    c.drawLine(cx - r * 0.18f, cy - r * 0.2f, cx - r * 0.14f, cy + r * 0.5f, p);
                    c.drawLine(cx + r * 0.18f, cy - r * 0.2f, cx + r * 0.14f, cy + r * 0.5f, p);
                    break;
                case "loop":
                    c.drawRoundRect(new RectF(cx - r * 0.85f, cy - r * 0.52f, cx + r * 0.85f, cy + r * 0.52f), r * 0.45f, r * 0.45f, p);
                    path.moveTo(cx + r * 0.15f, cy - r * 0.8f);
                    path.lineTo(cx + r * 0.45f, cy - r * 0.52f);
                    path.lineTo(cx + r * 0.15f, cy - r * 0.24f);
                    c.drawPath(path, p);
                    break;
                case "snap":
                    c.drawArc(new RectF(cx - r * 0.62f, cy - r * 0.2f, cx + r * 0.62f, cy + r * 0.85f), 0, 180, false, p);
                    c.drawLine(cx - r * 0.62f, cy + r * 0.35f, cx - r * 0.62f, cy - r * 0.75f, p);
                    c.drawLine(cx + r * 0.62f, cy + r * 0.35f, cx + r * 0.62f, cy - r * 0.75f, p);
                    break;
                case "marker":
                    c.drawLine(cx - r * 0.45f, cy - r * 0.85f, cx - r * 0.45f, cy + r * 0.85f, p);
                    path.moveTo(cx - r * 0.45f, cy - r * 0.8f);
                    path.lineTo(cx + r * 0.75f, cy - r * 0.35f);
                    path.lineTo(cx - r * 0.45f, cy + r * 0.1f);
                    p.setStyle(Paint.Style.FILL);
                    c.drawPath(path, p);
                    break;
                case "step_back":
                    p.setStyle(Paint.Style.FILL);
                    path.moveTo(cx + r * 0.45f, cy - r * 0.65f);
                    path.lineTo(cx - r * 0.55f, cy);
                    path.lineTo(cx + r * 0.45f, cy + r * 0.65f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                case "step_fwd":
                    p.setStyle(Paint.Style.FILL);
                    path.moveTo(cx - r * 0.45f, cy - r * 0.65f);
                    path.lineTo(cx + r * 0.55f, cy);
                    path.lineTo(cx - r * 0.45f, cy + r * 0.65f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                case "add":
                    c.drawRoundRect(new RectF(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f), 4 * dp, 4 * dp, p);
                    c.drawLine(cx - r * 0.42f, cy, cx + r * 0.42f, cy, p);
                    c.drawLine(cx, cy - r * 0.42f, cx, cy + r * 0.42f, p);
                    break;
                case "edit":
                    c.drawLine(cx - r * 0.6f, cy - r * 0.75f, cx - r * 0.6f, cy + r * 0.75f, p);
                    c.drawLine(cx, cy - r * 0.75f, cx, cy + r * 0.75f, p);
                    c.drawLine(cx + r * 0.6f, cy - r * 0.75f, cx + r * 0.6f, cy + r * 0.75f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx - r * 0.6f, cy - r * 0.2f, 2.6f * dp, p);
                    c.drawCircle(cx, cy + r * 0.25f, 2.6f * dp, p);
                    c.drawCircle(cx + r * 0.6f, cy - r * 0.1f, 2.6f * dp, p);
                    break;
                case "fx":
                    c.drawCircle(cx, cy, r * 0.82f, p);
                    c.drawLine(cx, cy - r * 0.82f, cx, cy + r * 0.82f, p);
                    c.drawLine(cx, cy, cx + r * 0.7f, cy - r * 0.45f, p);
                    break;
                case "camera":
                    c.drawRoundRect(new RectF(cx - r * 0.9f, cy - r * 0.55f, cx + r * 0.35f, cy + r * 0.55f), 2.5f * dp, 2.5f * dp, p);
                    path.moveTo(cx + r * 0.35f, cy - r * 0.2f);
                    path.lineTo(cx + r * 0.95f, cy - r * 0.5f);
                    path.lineTo(cx + r * 0.95f, cy + r * 0.5f);
                    path.lineTo(cx + r * 0.35f, cy + r * 0.2f);
                    c.drawPath(path, p);
                    break;
                case "layers":
                    path.moveTo(cx, cy - r * 0.85f);
                    path.lineTo(cx + r * 0.9f, cy - r * 0.3f);
                    path.lineTo(cx, cy + r * 0.2f);
                    path.lineTo(cx - r * 0.9f, cy - r * 0.3f);
                    path.close();
                    c.drawPath(path, p);
                    Path p2 = new Path();
                    p2.moveTo(cx - r * 0.85f, cy + r * 0.25f);
                    p2.lineTo(cx, cy + r * 0.75f);
                    p2.lineTo(cx + r * 0.85f, cy + r * 0.25f);
                    c.drawPath(p2, p);
                    break;
                case "project":
                case "templates":
                    float g = r * 0.18f, box = r * 0.68f;
                    c.drawRoundRect(new RectF(cx - box - g, cy - box - g, cx - g, cy - g), 2 * dp, 2 * dp, p);
                    c.drawRoundRect(new RectF(cx + g, cy - box - g, cx + box + g, cy - g), 2 * dp, 2 * dp, p);
                    c.drawRoundRect(new RectF(cx - box - g, cy + g, cx - g, cy + box + g), 2 * dp, 2 * dp, p);
                    c.drawRoundRect(new RectF(cx + g, cy + g, cx + box + g, cy + box + g), 2 * dp, 2 * dp, p);
                    break;
                default:
                    c.drawCircle(cx, cy, r * 0.6f, p);
                    break;
            }
        }

        @Override public int getIntrinsicWidth() { return Math.round(18f * dp); }
        @Override public int getIntrinsicHeight() { return Math.round(18f * dp); }
        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
