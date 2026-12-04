package com.kineplot.studio.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * KinePlot Pro Studio Vector Icon Library (v7.3.0 — Lucide / Alight Motion Optical Grade).
 * All icons drawn on a unified 24x24 optical grid with consistent 1.85dp rounded strokes,
 * crisp geometry, and zero raw emojis.
 */
public class VectorIcons extends Drawable {

    private final String name;
    private final int color;
    private final float dp;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static Drawable create(String name, int color, float dp) {
        return new VectorIcons(name, color, dp);
    }

    private VectorIcons(String name, int color, float dp) {
        this.name = name != null ? name : "add";
        this.color = color;
        this.dp = dp;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        fillP.setColor(color);
        fillP.setStyle(Paint.Style.FILL);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float size = Math.min(b.width(), b.height());
        if (size <= 0) return;

        c.save();
        c.translate(b.left + (b.width() - size) * 0.5f, b.top + (b.height() - size) * 0.5f);
        float s = size / 24f;
        p.setStrokeWidth(Math.max(1.35f, 1.85f * s));
        p.setColor(color);
        fillP.setColor(color);

        switch (name) {
            case "kineplot_logo":
                p.setStrokeWidth(2.1f * s);
                c.drawLine(5 * s, 17 * s, 11.5f * s, 7 * s, p);
                c.drawLine(11.5f * s, 7 * s, 19 * s, 15 * s, p);
                fillP.setColor(0xFFE5383B);
                c.drawCircle(11.5f * s, 7 * s, 2.7f * s, fillP);
                fillP.setColor(color);
                c.drawCircle(5 * s, 17 * s, 2.2f * s, fillP);
                c.drawCircle(19 * s, 15 * s, 2.2f * s, fillP);
                break;

            case "back":
                drawPath(c, s, 14.5f, 5.5f, 8f, 12f, 14.5f, 18.5f);
                break;

            case "close":
                c.drawLine(6.5f * s, 6.5f * s, 17.5f * s, 17.5f * s, p);
                c.drawLine(17.5f * s, 6.5f * s, 6.5f * s, 17.5f * s, p);
                break;

            case "chevron_down":
                drawPath(c, s, 6.5f, 9.5f, 12f, 15f, 17.5f, 9.5f);
                break;

            case "chevron_right":
                drawPath(c, s, 9.5f, 6.5f, 15f, 12f, 9.5f, 17.5f);
                break;

            case "undo":
                drawPath(c, s, 8.5f, 6.5f, 4.5f, 10.5f, 8.5f, 14.5f);
                c.drawArc(new RectF(5 * s, 10.5f * s, 19.5f * s, 20.5f * s), 270, 145, false, p);
                c.drawLine(4.5f * s, 10.5f * s, 14 * s, 10.5f * s, p);
                break;

            case "redo":
                drawPath(c, s, 15.5f, 6.5f, 19.5f, 10.5f, 15.5f, 14.5f);
                c.drawArc(new RectF(4.5f * s, 10.5f * s, 19 * s, 20.5f * s), 270, -145, false, p);
                c.drawLine(19.5f * s, 10.5f * s, 10 * s, 10.5f * s, p);
                break;

            case "export_up":
                drawPath(c, s, 8f, 8.5f, 12f, 4.5f, 16f, 8.5f);
                c.drawLine(12 * s, 4.5f * s, 12 * s, 15.5f * s, p);
                drawPath(c, s, 5f, 14.5f, 5f, 19f, 19f, 19f, 19f, 14.5f);
                break;

            case "fullscreen":
                drawPath(c, s, 4.5f, 9.5f, 4.5f, 4.5f, 9.5f, 4.5f);
                drawPath(c, s, 14.5f, 4.5f, 19.5f, 4.5f, 19.5f, 9.5f);
                drawPath(c, s, 19.5f, 14.5f, 19.5f, 19.5f, 14.5f, 19.5f);
                drawPath(c, s, 9.5f, 19.5f, 4.5f, 19.5f, 4.5f, 14.5f);
                break;

            case "play_glyph": {
                Path tri = new Path();
                tri.moveTo(8f * s, 5.2f * s);
                tri.lineTo(19f * s, 12f * s);
                tri.lineTo(8f * s, 18.8f * s);
                tri.close();
                c.drawPath(tri, fillP);
                break;
            }

            case "pause_glyph":
                c.drawRoundRect(new RectF(6.8f * s, 5.5f * s, 10.4f * s, 18.5f * s), 1.4f * s, 1.4f * s, fillP);
                c.drawRoundRect(new RectF(13.6f * s, 5.5f * s, 17.2f * s, 18.5f * s), 1.4f * s, 1.4f * s, fillP);
                break;

            case "step_back": {
                c.drawLine(6.2f * s, 6.5f * s, 6.2f * s, 17.5f * s, p);
                Path tri = new Path();
                tri.moveTo(17.5f * s, 6.5f * s);
                tri.lineTo(9.5f * s, 12f * s);
                tri.lineTo(17.5f * s, 17.5f * s);
                tri.close();
                c.drawPath(tri, fillP);
                break;
            }

            case "step_fwd": {
                c.drawLine(17.8f * s, 6.5f * s, 17.8f * s, 17.5f * s, p);
                Path tri = new Path();
                tri.moveTo(6.5f * s, 6.5f * s);
                tri.lineTo(14.5f * s, 12f * s);
                tri.lineTo(6.5f * s, 17.5f * s);
                tri.close();
                c.drawPath(tri, fillP);
                break;
            }

            case "loop":
                c.drawRoundRect(new RectF(4.5f * s, 7 * s, 19.5f * s, 17 * s), 5 * s, 5 * s, p);
                drawPath(c, s, 14.5f, 4.8f, 17.2f, 7f, 14.5f, 9.2f);
                drawPath(c, s, 9.5f, 14.8f, 6.8f, 17f, 9.5f, 19.2f);
                break;

            case "snap":
            case "magnet": {
                // Proper Pro Horseshoe Magnet with Pole Caps!
                c.drawArc(new RectF(5.5f * s, 8.5f * s, 18.5f * s, 20.5f * s), 0, 180, false, p);
                c.drawLine(5.5f * s, 14.5f * s, 5.5f * s, 5.5f * s, p);
                c.drawLine(18.5f * s, 14.5f * s, 18.5f * s, 5.5f * s, p);
                c.drawLine(5.5f * s, 5.5f * s, 9.5f * s, 5.5f * s, p);
                c.drawLine(14.5f * s, 5.5f * s, 18.5f * s, 5.5f * s, p);
                c.drawLine(9.5f * s, 5.5f * s, 9.5f * s, 14 * s, p);
                c.drawLine(14.5f * s, 5.5f * s, 14.5f * s, 14 * s, p);
                c.drawArc(new RectF(9.5f * s, 11.5f * s, 14.5f * s, 16.5f * s), 0, 180, false, p);
                c.drawLine(5.8f * s, 9 * s, 9.2f * s, 9 * s, p);
                c.drawLine(14.8f * s, 9 * s, 18.2f * s, 9 * s, p);
                break;
            }

            case "marker": {
                c.drawLine(6.5f * s, 4.5f * s, 6.5f * s, 20 * s, p);
                Path fl = new Path();
                fl.moveTo(6.5f * s, 5 * s); fl.lineTo(18 * s, 8.8f * s); fl.lineTo(6.5f * s, 13 * s); fl.close();
                c.drawPath(fl, p);
                break;
            }

            case "keyframe":
            case "keyframe_add": {
                Path d = new Path();
                d.moveTo(12 * s, 4 * s); d.lineTo(20 * s, 12 * s); d.lineTo(12 * s, 20 * s); d.lineTo(4 * s, 12 * s); d.close();
                c.drawPath(d, p);
                if ("keyframe_add".equals(name)) {
                    c.drawLine(9.2f * s, 12 * s, 14.8f * s, 12 * s, p);
                    c.drawLine(12 * s, 9.2f * s, 12 * s, 14.8f * s, p);
                } else {
                    c.drawCircle(12 * s, 12 * s, 2.2f * s, fillP);
                }
                break;
            }

            case "split":
                c.drawLine(12 * s, 3.5f * s, 12 * s, 20.5f * s, p);
                c.drawRoundRect(new RectF(3.5f * s, 7.5f * s, 9 * s, 16.5f * s), 2 * s, 2 * s, p);
                c.drawRoundRect(new RectF(15 * s, 7.5f * s, 20.5f * s, 16.5f * s), 2 * s, 2 * s, p);
                break;

            case "cut":
                c.drawCircle(7 * s, 17 * s, 2.6f * s, p);
                c.drawCircle(7 * s, 7 * s, 2.6f * s, p);
                c.drawLine(9.2f * s, 15.2f * s, 19.5f * s, 6.5f * s, p);
                c.drawLine(9.2f * s, 8.8f * s, 19.5f * s, 17.5f * s, p);
                break;

            case "copy":
                c.drawRoundRect(new RectF(9 * s, 9 * s, 19.5f * s, 19.5f * s), 2.2f * s, 2.2f * s, p);
                drawPath(c, s, 6.5f, 15f, 4.5f, 15f, 4.5f, 4.5f, 15f, 4.5f, 15f, 6.5f);
                break;

            case "paste":
                c.drawRoundRect(new RectF(5.5f * s, 6.5f * s, 18.5f * s, 20 * s), 2.2f * s, 2.2f * s, p);
                c.drawRoundRect(new RectF(9 * s, 4 * s, 15 * s, 8 * s), 1.5f * s, 1.5f * s, p);
                break;

            case "layer_up":
                drawPath(c, s, 7f, 12.5f, 12f, 7.5f, 17f, 12.5f);
                c.drawLine(12 * s, 7.5f * s, 12 * s, 18.5f * s, p);
                break;

            case "layer_down":
                drawPath(c, s, 7f, 11.5f, 12f, 16.5f, 17f, 11.5f);
                c.drawLine(12 * s, 5.5f * s, 12 * s, 16.5f * s, p);
                break;

            case "delete":
                c.drawLine(4.5f * s, 7 * s, 19.5f * s, 7 * s, p);
                c.drawLine(9.5f * s, 4.5f * s, 14.5f * s, 4.5f * s, p);
                c.drawRoundRect(new RectF(6.5f * s, 7 * s, 17.5f * s, 19.5f * s), 2 * s, 2 * s, p);
                c.drawLine(10.2f * s, 10.5f * s, 10.2f * s, 16 * s, p);
                c.drawLine(13.8f * s, 10.5f * s, 13.8f * s, 16 * s, p);
                break;

            case "plus":
                p.setStrokeWidth(Math.max(1.8f, 2.4f * s));
                c.drawLine(5.5f * s, 12 * s, 18.5f * s, 12 * s, p);
                c.drawLine(12 * s, 5.5f * s, 12 * s, 18.5f * s, p);
                break;

            case "add":
                c.drawCircle(12 * s, 12 * s, 8.8f * s, p);
                c.drawLine(8.2f * s, 12 * s, 15.8f * s, 12 * s, p);
                c.drawLine(12 * s, 8.2f * s, 12 * s, 15.8f * s, p);
                break;

            case "edit":
                // Crisp horizontal Alight-Motion / CapCut mixer sliders (3 tracks + circles!)
                c.drawLine(4.5f * s, 7 * s, 19.5f * s, 7 * s, p);
                c.drawLine(4.5f * s, 12 * s, 19.5f * s, 12 * s, p);
                c.drawLine(4.5f * s, 17 * s, 19.5f * s, 17 * s, p);
                c.drawCircle(9 * s, 7 * s, 2.2f * s, fillP);
                c.drawCircle(15.5f * s, 12 * s, 2.2f * s, fillP);
                c.drawCircle(10.5f * s, 17 * s, 2.2f * s, fillP);
                break;

            case "fx":
            case "sparkles": {
                // Pro 4-point Sparkle Star + small satellite sparkle (Alight Motion FX icon!)
                Path star = new Path();
                star.moveTo(11 * s, 3.5f * s);
                star.quadTo(11 * s, 11 * s, 18.5f * s, 11 * s);
                star.quadTo(11 * s, 11 * s, 11 * s, 18.5f * s);
                star.quadTo(11 * s, 11 * s, 3.5f * s, 11 * s);
                star.quadTo(11 * s, 11 * s, 11 * s, 3.5f * s);
                star.close();
                c.drawPath(star, p);
                c.drawLine(18 * s, 16 * s, 18 * s, 20.5f * s, p);
                c.drawLine(15.8f * s, 18.2f * s, 20.2f * s, 18.2f * s, p);
                break;
            }

            case "camera":
            case "video":
                c.drawRoundRect(new RectF(3.5f * s, 6.8f * s, 15.5f * s, 17.2f * s), 2.5f * s, 2.5f * s, p);
                drawPath(c, s, 15.5f, 10.2f, 20.5f, 7.2f, 20.5f, 16.8f, 15.5f, 13.8f);
                break;

            case "layers":
                drawPath(c, s, 12f, 4.5f, 20f, 8.8f, 12f, 13f, 4f, 8.8f, 12f, 4.5f);
                drawPath(c, s, 4f, 12.8f, 12f, 17f, 20f, 12.8f);
                drawPath(c, s, 4f, 16.4f, 12f, 20.4f, 20f, 16.4f);
                break;

            case "project":
            case "templates":
                c.drawRoundRect(new RectF(4 * s, 4 * s, 10.5f * s, 10.5f * s), 2f * s, 2f * s, p);
                c.drawRoundRect(new RectF(13.5f * s, 4 * s, 20 * s, 10.5f * s), 2f * s, 2f * s, p);
                c.drawRoundRect(new RectF(4 * s, 13.5f * s, 10.5f * s, 20 * s), 2f * s, 2f * s, p);
                c.drawRoundRect(new RectF(13.5f * s, 13.5f * s, 20 * s, 20 * s), 2f * s, 2f * s, p);
                break;

            case "home":
                drawPath(c, s, 4.5f, 10.8f, 12f, 4.5f, 19.5f, 10.8f);
                drawPath(c, s, 6.5f, 9.5f, 6.5f, 19.5f, 17.5f, 19.5f, 17.5f, 9.5f);
                break;

            case "folder":
                drawPath(c, s, 3.8f, 6.5f, 9.5f, 6.5f, 11.5f, 8.8f, 20.2f, 8.8f, 20.2f, 18.5f, 3.8f, 18.5f, 3.8f, 6.5f);
                break;

            case "settings":
                c.drawCircle(12 * s, 12 * s, 3.4f * s, p);
                c.drawCircle(12 * s, 12 * s, 6.6f * s, p);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    c.drawLine(12 * s + (float) Math.cos(a) * 6.8f * s, 12 * s + (float) Math.sin(a) * 6.8f * s,
                            12 * s + (float) Math.cos(a) * 9.4f * s, 12 * s + (float) Math.sin(a) * 9.4f * s, p);
                }
                break;

            case "search":
                c.drawCircle(10.5f * s, 10.5f * s, 6 * s, p);
                c.drawLine(15 * s, 15 * s, 19.8f * s, 19.8f * s, p);
                break;

            case "sun":
                c.drawCircle(12 * s, 12 * s, 4.2f * s, p);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    c.drawLine(12 * s + (float) Math.cos(a) * 6.8f * s, 12 * s + (float) Math.sin(a) * 6.8f * s,
                            12 * s + (float) Math.cos(a) * 9.5f * s, 12 * s + (float) Math.sin(a) * 9.5f * s, p);
                }
                break;

            case "phone_vertical":
                c.drawRoundRect(new RectF(7 * s, 3.5f * s, 17 * s, 20.5f * s), 2.5f * s, 2.5f * s, p);
                c.drawLine(10.5f * s, 17.5f * s, 13.5f * s, 17.5f * s, p);
                break;

            case "guide":
                c.drawCircle(12 * s, 12 * s, 8.8f * s, p);
                c.drawArc(new RectF(9.5f * s, 7.2f * s, 14.5f * s, 11.8f * s), 180, 240, false, p);
                c.drawLine(12 * s, 12f * s, 12 * s, 13.6f * s, p);
                c.drawCircle(12 * s, 16.4f * s, 1.1f * s, fillP);
                break;

            case "photo":
                c.drawRoundRect(new RectF(3.5f * s, 4.5f * s, 20.5f * s, 19.5f * s), 2.5f * s, 2.5f * s, p);
                c.drawCircle(9 * s, 9.2f * s, 1.6f * s, fillP);
                drawPath(c, s, 4.5f, 17f, 9.5f, 12.2f, 13f, 15.5f, 16f, 12.8f, 19.8f, 17f);
                break;

            case "mic":
                c.drawRoundRect(new RectF(9 * s, 3.5f * s, 15 * s, 13.5f * s), 3 * s, 3 * s, p);
                c.drawArc(new RectF(6 * s, 8.5f * s, 18 * s, 16.8f * s), 0, 180, false, p);
                c.drawLine(12 * s, 16.8f * s, 12 * s, 20.5f * s, p);
                c.drawLine(8.8f * s, 20.5f * s, 15.2f * s, 20.5f * s, p);
                break;

            case "music":
                c.drawLine(9 * s, 17 * s, 9 * s, 6.5f * s, p);
                c.drawLine(18 * s, 15 * s, 18 * s, 4.5f * s, p);
                c.drawLine(9 * s, 6.5f * s, 18 * s, 4.5f * s, p);
                c.drawCircle(6.8f * s, 17.5f * s, 2.3f * s, p);
                c.drawCircle(15.8f * s, 15.5f * s, 2.3f * s, p);
                break;

            case "doc":
                c.drawRoundRect(new RectF(5.5f * s, 3.5f * s, 18.5f * s, 20.5f * s), 2 * s, 2 * s, p);
                c.drawLine(8.5f * s, 9 * s, 15.5f * s, 9 * s, p);
                c.drawLine(8.5f * s, 12.8f * s, 15.5f * s, 12.8f * s, p);
                c.drawLine(8.5f * s, 16.4f * s, 13 * s, 16.4f * s, p);
                break;

            case "text_t":
                c.drawLine(5.5f * s, 6 * s, 18.5f * s, 6 * s, p);
                c.drawLine(12 * s, 6 * s, 12 * s, 19 * s, p);
                c.drawLine(8.8f * s, 19 * s, 15.2f * s, 19 * s, p);
                break;

            case "wave":
                c.drawLine(4.5f * s, 10 * s, 4.5f * s, 14 * s, p);
                c.drawLine(8.2f * s, 6.5f * s, 8.2f * s, 17.5f * s, p);
                c.drawLine(12 * s, 4 * s, 12 * s, 20 * s, p);
                c.drawLine(15.8f * s, 7.5f * s, 15.8f * s, 16.5f * s, p);
                c.drawLine(19.5f * s, 10 * s, 19.5f * s, 14 * s, p);
                break;

            case "target":
            case "focus":
                c.drawCircle(12 * s, 12 * s, 7.5f * s, p);
                c.drawCircle(12 * s, 12 * s, 2.6f * s, p);
                c.drawLine(12 * s, 2.5f * s, 12 * s, 5.5f * s, p);
                c.drawLine(12 * s, 18.5f * s, 12 * s, 21.5f * s, p);
                c.drawLine(2.5f * s, 12 * s, 5.5f * s, 12 * s, p);
                c.drawLine(18.5f * s, 12 * s, 21.5f * s, 12 * s, p);
                break;

            case "arrow_up_right":
            case "yarn_link":
                c.drawLine(6 * s, 18 * s, 18 * s, 6 * s, p);
                drawPath(c, s, 9.5f, 6f, 18f, 6f, 18f, 14.5f);
                break;

            case "pointer": {
                Path ptr = new Path();
                ptr.moveTo(6 * s, 4.5f * s); ptr.lineTo(18.5f * s, 12.2f * s);
                ptr.lineTo(12.2f * s, 13.4f * s); ptr.lineTo(9.2f * s, 19.5f * s); ptr.close();
                c.drawPath(ptr, p);
                break;
            }

            case "pan_hand":
                c.drawLine(12 * s, 4 * s, 12 * s, 20 * s, p);
                c.drawLine(4 * s, 12 * s, 20 * s, 12 * s, p);
                drawPath(c, s, 9.5f, 6.5f, 12f, 4f, 14.5f, 6.5f);
                drawPath(c, s, 9.5f, 17.5f, 12f, 20f, 14.5f, 17.5f);
                drawPath(c, s, 6.5f, 9.5f, 4f, 12f, 6.5f, 14.5f);
                drawPath(c, s, 17.5f, 9.5f, 20f, 12f, 17.5f, 14.5f);
                break;

            case "orbit_3d":
                c.drawCircle(12 * s, 12 * s, 7.5f * s, p);
                c.drawOval(new RectF(4.5f * s, 8.8f * s, 19.5f * s, 15.2f * s), p);
                c.drawOval(new RectF(8.8f * s, 4.5f * s, 15.2f * s, 19.5f * s), p);
                break;

            case "pen_sketch":
                drawPath(c, s, 4.5f, 19.5f, 6.2f, 14.2f, 16.5f, 4f, 20f, 7.5f, 9.8f, 17.8f, 4.5f, 19.5f);
                break;

            case "cube_3d":
                drawPath(c, s, 12f, 3.5f, 19.5f, 7.8f, 19.5f, 16.2f, 12f, 20.5f, 4.5f, 16.2f, 4.5f, 7.8f, 12f, 3.5f);
                c.drawLine(12 * s, 12 * s, 12 * s, 20.5f * s, p);
                c.drawLine(12 * s, 12 * s, 4.5f * s, 7.8f * s, p);
                c.drawLine(12 * s, 12 * s, 19.5f * s, 7.8f * s, p);
                break;

            case "dna":
                c.drawArc(new RectF(7 * s, 3.5f * s, 17 * s, 12 * s), -70, 140, false, p);
                c.drawArc(new RectF(7 * s, 3.5f * s, 17 * s, 12 * s), 110, 140, false, p);
                c.drawArc(new RectF(7 * s, 12 * s, 17 * s, 20.5f * s), -70, 140, false, p);
                c.drawArc(new RectF(7 * s, 12 * s, 17 * s, 20.5f * s), 110, 140, false, p);
                c.drawLine(8.5f * s, 7.5f * s, 15.5f * s, 7.5f * s, p);
                c.drawLine(8.5f * s, 16.5f * s, 15.5f * s, 16.5f * s, p);
                break;

            case "odometer":
                c.drawRoundRect(new RectF(3.5f * s, 6.5f * s, 20.5f * s, 17.5f * s), 2.5f * s, 2.5f * s, p);
                c.drawLine(9.2f * s, 6.5f * s, 9.2f * s, 17.5f * s, p);
                c.drawLine(14.8f * s, 6.5f * s, 14.8f * s, 17.5f * s, p);
                break;

            case "chart":
                c.drawLine(4.5f * s, 19.5f * s, 19.5f * s, 19.5f * s, p);
                c.drawLine(4.5f * s, 5 * s, 4.5f * s, 19.5f * s, p);
                drawPath(c, s, 6.5f, 15.5f, 10.5f, 11f, 14f, 13.5f, 19f, 7f);
                break;

            case "lock":
                c.drawRoundRect(new RectF(5.5f * s, 11 * s, 18.5f * s, 20 * s), 2.2f * s, 2.2f * s, p);
                c.drawArc(new RectF(8 * s, 4.5f * s, 16 * s, 12.5f * s), 180, 180, false, p);
                break;

            case "unlock":
                c.drawRoundRect(new RectF(5.5f * s, 11 * s, 18.5f * s, 20 * s), 2.2f * s, 2.2f * s, p);
                c.drawArc(new RectF(8 * s, 4.5f * s, 16 * s, 12.5f * s), 180, 135, false, p);
                break;

            case "eye_on":
                c.drawArc(new RectF(3.5f * s, 6.5f * s, 20.5f * s, 17.5f * s), 180, 180, false, p);
                c.drawArc(new RectF(3.5f * s, 6.5f * s, 20.5f * s, 17.5f * s), 0, 180, false, p);
                c.drawCircle(12 * s, 12 * s, 2.5f * s, fillP);
                break;

            case "eye_off":
                c.drawLine(4.5f * s, 4.5f * s, 19.5f * s, 19.5f * s, p);
                c.drawArc(new RectF(4.5f * s, 7 * s, 19.5f * s, 17 * s), 195, 130, false, p);
                break;

            case "zoom_in":
                c.drawCircle(10.5f * s, 10.5f * s, 6 * s, p);
                c.drawLine(15 * s, 15 * s, 19.8f * s, 19.8f * s, p);
                c.drawLine(8 * s, 10.5f * s, 13 * s, 10.5f * s, p);
                c.drawLine(10.5f * s, 8 * s, 10.5f * s, 13 * s, p);
                break;

            case "zoom_out":
                c.drawCircle(10.5f * s, 10.5f * s, 6 * s, p);
                c.drawLine(15 * s, 15 * s, 19.8f * s, 19.8f * s, p);
                c.drawLine(8 * s, 10.5f * s, 13 * s, 10.5f * s, p);
                break;

            case "grid":
                c.drawLine(9 * s, 4 * s, 9 * s, 20 * s, p);
                c.drawLine(15 * s, 4 * s, 15 * s, 20 * s, p);
                c.drawLine(4 * s, 9 * s, 20 * s, 9 * s, p);
                c.drawLine(4 * s, 15 * s, 20 * s, 15 * s, p);
                break;

            case "group":
                c.drawRoundRect(new RectF(4 * s, 4 * s, 13 * s, 13 * s), 2 * s, 2 * s, p);
                c.drawRoundRect(new RectF(11 * s, 11 * s, 20 * s, 20 * s), 2 * s, 2 * s, p);
                break;

            default:
                c.drawCircle(12 * s, 12 * s, 7.5f * s, p);
                break;
        }
        c.restore();
    }

    private void drawPath(Canvas c, float s, float... pts) {
        Path path = new Path();
        path.moveTo(pts[0] * s, pts[1] * s);
        for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i] * s, pts[i + 1] * s);
        c.drawPath(path, p);
    }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); fillP.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter colorFilter) { p.setColorFilter(colorFilter); fillP.setColorFilter(colorFilter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
