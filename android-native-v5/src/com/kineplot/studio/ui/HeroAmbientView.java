package com.kineplot.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Live ambient 3D detective board canvas rendered behind the Hub Hero Card (matches index.html .hero-ambient!).
 */
public class HeroAmbientView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float phase = 0f;
    private boolean running = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            phase += 0.018f;
            invalidate();
            postDelayed(this, 42); // ~24fps silky low-power ambient motion
        }
    };

    public HeroAmbientView(Context ctx) {
        super(ctx);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Warm dark radial studio backdrop
        p.reset(); p.setAntiAlias(true);
        p.setShader(new RadialGradient(w * 0.72f, h * 0.22f, Math.max(w, h) * 0.85f,
                0xFF28191D, 0xFF0C0E13, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Subtle perspective grid
        lineP.reset(); lineP.setAntiAlias(true);
        lineP.setColor(0x12FFFFFF); lineP.setStrokeWidth(1f);
        float step = Math.max(24f, w / 11f);
        for (float x = 0; x < w; x += step) c.drawLine(x, 0, x, h, lineP);
        for (float y = 0; y < h; y += step) c.drawLine(0, y, w, y, lineP);

        // Animated floating mini cards & pins
        float x1 = w * 0.16f + (float) Math.sin(phase) * 6f;
        float y1 = h * 0.24f + (float) Math.cos(phase * 0.8f) * 4f;
        float x2 = w * 0.56f + (float) Math.cos(phase * 0.7f) * 8f;
        float y2 = h * 0.18f + (float) Math.sin(phase * 1.1f) * 5f;
        float x3 = w * 0.84f + (float) Math.sin(phase * 0.9f) * 6f;
        float y3 = h * 0.42f + (float) Math.cos(phase * 0.6f) * 6f;

        drawGhostCard(c, x1, y1, 56, 42, -6f);
        drawGhostCard(c, x2, y2, 68, 46, 3f);
        drawGhostCard(c, x3, y3, 52, 60, -4f);

        // Glowing crimson & gold yarn threads
        lineP.setStyle(Paint.Style.STROKE);
        lineP.setStrokeWidth(2.2f);
        lineP.setColor(0xAAE5383B);
        Path yPath = new Path();
        yPath.moveTo(x1, y1 - 14);
        yPath.quadTo((x1 + x2) * 0.5f, (y1 + y2) * 0.5f + 14, x2, y2 - 14);
        yPath.quadTo((x2 + x3) * 0.5f, (y2 + y3) * 0.5f + 16, x3, y3 - 18);
        c.drawPath(yPath, lineP);

        // Glowing pins
        drawPin(c, x1, y1 - 14, 0xFFE5383B);
        drawPin(c, x2, y2 - 14, 0xFFE9A84C);
        drawPin(c, x3, y3 - 18, 0xFF4CC2FF);

        // Exact Web App .hero-inner gradient scrim (top light -> bottom deep obsidian)
        p.reset();
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x2E0D0F14, 0xB80D0F14, 0xF20B0D12},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private void drawGhostCard(Canvas c, float cx, float cy, float w, float h, float rot) {
        c.save();
        c.translate(cx, cy);
        c.rotate(rot);
        p.reset(); p.setAntiAlias(true);
        p.setColor(0x22FFFFFF);
        c.drawRoundRect(new RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f), 5, 5, p);
        lineP.reset(); lineP.setAntiAlias(true); lineP.setStyle(Paint.Style.STROKE);
        lineP.setStrokeWidth(1f); lineP.setColor(0x28FFFFFF);
        c.drawRoundRect(new RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f), 5, 5, lineP);
        c.restore();
    }

    private void drawPin(Canvas c, float x, float y, int col) {
        p.reset(); p.setAntiAlias(true);
        p.setColor((col & 0x00FFFFFF) | 0x44000000);
        c.drawCircle(x, y, 8f, p);
        p.setColor(col);
        c.drawCircle(x, y, 3.6f, p);
    }
}
