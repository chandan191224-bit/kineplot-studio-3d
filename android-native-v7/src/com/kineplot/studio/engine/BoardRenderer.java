package com.kineplot.studio.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.LruCache;

import com.kineplot.studio.model.ProjectModel;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BoardRenderer {
    public static final int HANDLE_NONE = 0;
    public static final int HANDLE_ROTATE = 1;
    public static final int HANDLE_RESIZE_BR = 2;
    public static final int HANDLE_RESIZE_TL = 3;

    private final Context ctx;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Camera cam3d = new Camera();
    private final Camera elCam3d = new Camera();
    private final Matrix viewMatrix = new Matrix();
    private final Matrix invMatrix = new Matrix();
    private final Matrix elTiltMatrix = new Matrix();

    private BitmapShader corkShader;

    private final LruCache<String, Bitmap> imageCache = new LruCache<String, Bitmap>(28 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };
    private final Map<String, FastSequentialVideoDecoder> videoDecoders = new HashMap<>();
    private final Map<String, Bitmap> videoFrameCache = new HashMap<>();
    private final Map<String, Long> videoLastUs = new HashMap<>();
    private final Map<String, Boolean> videoBusy = new HashMap<>();
    private final ExecutorService previewDecodePool = Executors.newSingleThreadExecutor();
    private Runnable onAsyncFrameReady;

    public BoardRenderer(Context context) {
        this.ctx = context.getApplicationContext();
        initCorkPattern();
    }

    private void initCorkPattern() {
        Bitmap tile = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(tile);
        c.drawColor(0xFF7A5432);
        Paint p = new Paint();
        Random rng = new Random(1337);
        int[] tones = {0xFF6B4628, 0xFF8C623B, 0xFF5D3A1F, 0xFF9C7248, 0xFF4F3018};
        for (int i = 0; i < 620; i++) {
            p.setColor(tones[rng.nextInt(tones.length)]);
            p.setAlpha(90 + rng.nextInt(120));
            float x = rng.nextFloat() * 128f;
            float y = rng.nextFloat() * 128f;
            float rx = 1.5f + rng.nextFloat() * 5.5f;
            float ry = 1.0f + rng.nextFloat() * 3.5f;
            c.drawOval(new RectF(x, y, x + rx, y + ry), p);
        }
        corkShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    public void setOnAsyncFrameReady(Runnable cb) { this.onAsyncFrameReady = cb; }

    public void releaseMediaCaches() {
        imageCache.evictAll();
        previewDecodePool.shutdownNow();
        for (FastSequentialVideoDecoder dec : videoDecoders.values()) {
            try { dec.release(); } catch (Exception ignored) {}
        }
        videoDecoders.clear();
        videoFrameCache.clear();
        videoLastUs.clear();
        videoBusy.clear();
    }

    public Matrix buildBoardMatrix(int width, int height, ProjectModel.Project proj, ProjectModel.CameraState cam) {
        viewMatrix.reset();
        float baseScale = Math.min(width / 1280f, height / 720f);
        float zFactor = 650f / Math.max(140f, cam.depthZ);
        float totalScale = baseScale * Math.max(0.15f, Math.min(12f, cam.zoom * zFactor));

        if (proj.is3D && (Math.abs(cam.yawY) > 0.05f || Math.abs(cam.pitchX) > 0.05f)) {
            cam3d.save();
            cam3d.setLocation(0, 0, -28f);
            cam3d.rotateX(cam.pitchX);
            cam3d.rotateY(cam.yawY);
            cam3d.getMatrix(viewMatrix);
            cam3d.restore();
        }
        viewMatrix.preRotate(-cam.spinZ);
        viewMatrix.preScale(totalScale, totalScale);
        viewMatrix.preTranslate(-cam.posX, -cam.posY);
        viewMatrix.postTranslate(width * 0.5f, height * 0.5f);
        return viewMatrix;
    }

    public float[] screenToBoard(float sx, float sy, int width, int height, ProjectModel.Project proj, ProjectModel.CameraState cam) {
        buildBoardMatrix(width, height, proj, cam);
        if (viewMatrix.invert(invMatrix)) {
            float[] pts = new float[]{sx, sy};
            invMatrix.mapPoints(pts);
            return pts;
        }
        return new float[]{0f, 0f};
    }

    public int hitTestHandle(float sx, float sy, int width, int height, ProjectModel.Project proj,
                             ProjectModel.CameraState cam, ProjectModel.BoardElement el, float timeSec) {
        if (el == null) return HANDLE_NONE;
        float[] pt = screenToBoard(sx, sy, width, height, proj, cam);
        float[] tr = el.evaluateTransform(timeSec);
        float dx = pt[0] - tr[0];
        float dy = pt[1] - tr[1];
        double rad = Math.toRadians(-tr[3]);
        float lx = (float) (dx * Math.cos(rad) - dy * Math.sin(rad));
        float ly = (float) (dx * Math.sin(rad) + dy * Math.cos(rad));
        float hw = el.width * 0.5f * tr[4] + 8f;
        float hh = el.height * 0.5f * tr[4] + 8f;

        // Top-center rotation knob
        if (Math.hypot(lx, ly - (-hh - 36f)) <= 28f) return HANDLE_ROTATE;
        // Bottom-right resize knob
        if (Math.hypot(lx - hw, ly - hh) <= 28f) return HANDLE_RESIZE_BR;
        // Top-left resize knob
        if (Math.hypot(lx - (-hw), ly - (-hh)) <= 28f) return HANDLE_RESIZE_TL;
        return HANDLE_NONE;
    }

    public ProjectModel.BoardElement hitTest(float sx, float sy, int width, int height, ProjectModel.Project proj, ProjectModel.CameraState cam, float timeSec) {
        float[] pt = screenToBoard(sx, sy, width, height, proj, cam);
        float bx = pt[0], by = pt[1];
        List<ProjectModel.BoardElement> sorted = new ArrayList<>(proj.elements);
        Collections.sort(sorted, (a, b) -> Integer.compare(b.layerOrder, a.layerOrder));
        for (ProjectModel.BoardElement el : sorted) {
            if (!el.visible) continue;
            if (timeSec < el.startSec || timeSec > el.endSec) continue;
            float[] tr = el.evaluateTransform(timeSec);
            float dx = bx - tr[0];
            float dy = by - tr[1];
            double rad = Math.toRadians(-tr[3]);
            float lx = (float) (dx * Math.cos(rad) - dy * Math.sin(rad));
            float ly = (float) (dx * Math.sin(rad) + dy * Math.cos(rad));
            if (Math.abs(lx) <= el.width * 0.5f * tr[4] && Math.abs(ly) <= el.height * 0.5f * tr[4]) {
                return el;
            }
        }
        return null;
    }

    public void renderFrame(Canvas canvas, int width, int height, ProjectModel.Project proj,
                            ProjectModel.CameraState cam, float timeSec,
                            String selectedId, boolean showGuides, boolean isExport) {
        // 1. Background Surface (supports all 16 static + animated live boards!)
        drawBoardBackground(canvas, width, height, proj.boardStyle, timeSec);

        canvas.save();
        Matrix m = buildBoardMatrix(width, height, proj, cam);
        canvas.concat(m);

        // World Grid
        if (proj.gridOpacity > 0.02f) {
            drawWorldGrid(canvas, proj.boardStyle, proj.gridOpacity);
        }

        List<ProjectModel.BoardElement> activeEls = new ArrayList<>();
        Map<String, ProjectModel.BoardElement> elMap = new HashMap<>();
        Map<String, float[]> trMap = new HashMap<>();
        for (ProjectModel.BoardElement el : proj.elements) {
            if (!el.visible) continue;
            if (timeSec < el.startSec || timeSec > el.endSec) continue;
            activeEls.add(el);
            elMap.put(el.id, el);
            trMap.put(el.id, el.evaluateTransform(timeSec));
        }
        Collections.sort(activeEls, Comparator.comparingInt(e -> e.layerOrder));

        // 2. Render Elements
        for (ProjectModel.BoardElement el : activeEls) {
            drawElement(canvas, el, trMap.get(el.id), timeSec, isExport, proj.is3D);
        }

        // 3. Render Yarn Connectors pinned to transformed tops
        for (ProjectModel.YarnConnection conn : proj.connections) {
            ProjectModel.BoardElement a = elMap.get(conn.fromId);
            ProjectModel.BoardElement b = elMap.get(conn.toId);
            if (a != null && b != null) {
                drawYarnConnection(canvas, a, trMap.get(a.id), b, trMap.get(b.id), conn);
            }
        }

        // 4. Selection Gizmo with Resize & Rotate Handles (editor only)
        if (!isExport && selectedId != null && elMap.containsKey(selectedId)) {
            drawSelectionBox(canvas, elMap.get(selectedId), trMap.get(selectedId));
        }

        canvas.restore();

        // 5. Cinematic Vignette
        if (proj.vignetteStrength > 0.02f) {
            int edgeAlpha = Math.max(0, Math.min(235, Math.round(proj.vignetteStrength * 235)));
            paint.reset();
            paint.setAntiAlias(true);
            paint.setShader(new RadialGradient(
                    width * 0.5f, height * 0.5f, Math.max(width, height) * 0.72f,
                    new int[]{0x00000000, (edgeAlpha / 3) << 24, edgeAlpha << 24},
                    new float[]{0.32f, 0.70f, 1.0f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRect(0, 0, width, height, paint);
            paint.setShader(null);
        }

        // 6. Rule-of-thirds guides
        if (!isExport && showGuides) {
            linePaint.reset(); linePaint.setColor(0x40FFFFFF); linePaint.setStrokeWidth(1.5f);
            canvas.drawLine(width / 3f, 0, width / 3f, height, linePaint);
            canvas.drawLine(width * 2f / 3f, 0, width * 2f / 3f, height, linePaint);
            canvas.drawLine(0, height / 3f, width, height / 3f, linePaint);
            canvas.drawLine(0, height * 2f / 3f, width, height * 2f / 3f, linePaint);
        }
    }

    private void drawBoardBackground(Canvas canvas, int w, int h, String style, float timeSec) {
        paint.reset();
        paint.setAntiAlias(true);
        float maxR = Math.max(w, h) * 0.74f;
        if ("dark_grid".equals(style) || "noir".equals(style) || "slate".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.48f, maxR, 0xFF232833, 0xFF0C0E14, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("blueprint".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, maxR, 0xFF103A68, 0xFF07162B, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("felt".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFF213C30, 0xFF0C1A14, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("chalkboard".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, maxR, 0xFF223A2E, 0xFF0E1A14, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("whiteboard".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFFFFFFFF, 0xFFE8EDF3, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("editorial".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, maxR, 0xFFF7F2E9, 0xFFE5DCCB, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("parchment".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFFE3D2AF, 0xFFB0986E, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("kraft".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFFC09665, 0xFF7D5A37, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        } else if ("birthday".equals(style) || "bday_gold".equals(style) || "bday_pastel".equals(style)
                || "bday_neon".equals(style) || "bday_floral".equals(style)) {
            int c1, c2;
            int[] bokehColors;
            if ("bday_gold".equals(style)) {
                c1 = 0xFF2B200B; c2 = 0xFF0B0906;
                bokehColors = new int[]{0x55FFD54F, 0x44FFB300, 0x38FFF8E1};
            } else if ("bday_pastel".equals(style)) {
                c1 = 0xFFFCE4EC; c2 = 0xFFD9ECFF;
                bokehColors = new int[]{0x66F48FB1, 0x5581D4FA, 0x55CE93D8};
            } else if ("bday_neon".equals(style)) {
                c1 = 0xFF2B0B4E; c2 = 0xFF080417;
                bokehColors = new int[]{0x66FF2E93, 0x5500E5FF, 0x55AA00FF};
            } else if ("bday_floral".equals(style)) {
                c1 = 0xFF421C29; c2 = 0xFF1A0B12;
                bokehColors = new int[]{0x55F8BBD0, 0x44FFAB91, 0x44FFD54F};
            } else {
                c1 = 0xFF4B1239; c2 = 0xFF16071A;
                bokehColors = new int[]{0x55FF6F61, 0x55FFD54F, 0x484CC2FF, 0x48E040FB};
            }
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.4f, maxR, c1, c2, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            // Animated bokeh orbs + celebratory confetti ribbons
            for (int i = 0; i < 18; i++) {
                float phase = i * 1.73f + timeSec * (0.28f + (i % 4) * 0.11f);
                float bx = ((float) Math.sin(phase * 0.6f + i * 2.1f) * 0.46f + 0.5f) * w;
                float by = ((float) Math.cos(phase * 0.45f + i * 1.3f) * 0.44f + 0.5f) * h;
                float br = (18f + (i % 5) * 14f) * (Math.min(w, h) / 720f);
                paint.setColor(bokehColors[i % bokehColors.length]);
                canvas.drawCircle(bx, by, br, paint);
            }
            for (int i = 0; i < 24; i++) {
                float cx = ((i * 97 + Math.round(timeSec * 22f * (i % 3 + 1))) % Math.max(1, w));
                float cy = ((i * 61 + Math.round(timeSec * 38f * (i % 2 + 1))) % Math.max(1, h));
                paint.setColor((bokehColors[i % bokehColors.length] & 0x00FFFFFF) | 0xAA000000);
                canvas.save();
                canvas.translate(cx, cy);
                canvas.rotate(i * 35f + timeSec * 45f);
                canvas.drawRoundRect(-7f, -2.5f, 7f, 2.5f, 2f, 2f, paint);
                canvas.restore();
            }
        } else if ("aurora".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.4f, maxR, 0xFF0E293B, 0xFF050B16, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            for (int i = 0; i < 3; i++) {
                float cx = w * (0.25f + i * 0.25f + (float) Math.sin(timeSec * 0.4f + i) * 0.12f);
                float cy = h * (0.35f + (float) Math.cos(timeSec * 0.35f + i * 1.7f) * 0.15f);
                int col = i == 0 ? 0x4800E676 : (i == 1 ? 0x4400B0FF : 0x40A855F7);
                paint.setShader(new RadialGradient(cx, cy, maxR * 0.52f, col, 0x00000000, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
            }
        } else if ("embers".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.8f, maxR, 0xFF471207, 0xFF0B0506, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            for (int i = 0; i < 28; i++) {
                float ex = ((i * 73f + (float) Math.sin(timeSec * 1.1f + i) * 34f) % Math.max(1, w));
                if (ex < 0) ex += w;
                float ey = h - ((i * 53f + timeSec * (45f + (i % 4) * 18f)) % Math.max(1, h));
                float r = 2.2f + (i % 4) * 1.4f;
                paint.setColor(i % 2 == 0 ? 0xCCFF7043 : 0xCCFFD54F);
                canvas.drawCircle(ex, ey, r, paint);
            }
        } else if ("studio_black".equals(style)) {
            canvas.drawColor(0xFF05070B);
        } else {
            // Realistic Procedural Corkboard + warm overhead lamp
            paint.setShader(corkShader);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, maxR,
                    0x38FFD9A0, 0x99241308, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
        }
        paint.setShader(null);
    }

    private void drawWorldGrid(Canvas canvas, String style, float alpha) {
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStrokeWidth(1.2f);
        boolean lightBoard = "whiteboard".equals(style) || "editorial".equals(style)
                || "parchment".equals(style) || "bday_pastel".equals(style);
        int a = Math.max(4, Math.min(180, Math.round(alpha * (lightBoard ? 95 : 180))));
        int rgb = lightBoard ? 0x1E293B : ("cork".equals(style) ? 0x000000 : ("blueprint".equals(style) ? 0x81D4FA : 0x7CA8FF));
        linePaint.setColor((a << 24) | rgb);
        for (float x = -1400; x <= 1400; x += 100f) canvas.drawLine(x, -900, x, 900, linePaint);
        for (float y = -900; y <= 900; y += 100f) canvas.drawLine(-1400, y, 1400, y, linePaint);
    }

    private void drawElement(Canvas canvas, ProjectModel.BoardElement el, float[] tr, float timeSec, boolean isExport, boolean is3D) {
        float x = tr[0], y = tr[1], z = tr[2], rot = tr[3], sc = tr[4], op = tr[5];
        if (op <= 0.01f || sc <= 0.01f) return;

        int saveCount = canvas.save();
        float zScale = is3D ? Math.max(0.4f, 1f + (z / 800f)) : 1f;
        canvas.translate(x, y);
        if (is3D && (Math.abs(el.tiltX) > 0.1f || Math.abs(el.tiltY) > 0.1f)) {
            elCam3d.save();
            elCam3d.rotateX(el.tiltX);
            elCam3d.rotateY(el.tiltY);
            elCam3d.getMatrix(elTiltMatrix);
            elCam3d.restore();
            canvas.concat(elTiltMatrix);
        }
        canvas.rotate(rot);
        canvas.scale(sc * zScale, sc * zScale);

        float hw = el.width * 0.5f;
        float hh = el.height * 0.5f;
        RectF rect = new RectF(-hw, -hh, hw, hh);

        if (op < 0.99f) {
            canvas.saveLayerAlpha(-hw - 30, -hh - 30, hw + 30, hh + 30, Math.round(op * 255));
        }

        boolean hasCardShadow = !"marker_circle".equals(el.type) && !"stamp".equals(el.type)
                && !"highlighter".equals(el.type) && !"arrow".equals(el.type) && !"text".equals(el.type);
        if (hasCardShadow) {
            paint.reset(); paint.setAntiAlias(true); paint.setColor(0x66000000);
            float shOff = 10f + Math.max(0f, z * 0.08f);
            canvas.drawRoundRect(new RectF(-hw + shOff, -hh + shOff + 4, hw + shOff, hh + shOff + 4), 6, 6, paint);
        }

        switch (el.type) {
            case "polaroid": drawPolaroid(canvas, rect, el); break;
            case "sticky": drawSticky(canvas, rect, el); break;
            case "dossier": drawDossier(canvas, rect, el); break;
            case "audio_card": drawAudioCard(canvas, rect, el, timeSec); break;
            case "radar": drawRadarCard(canvas, rect, el, timeSec); break;
            case "marker_circle": drawMarkerCircle(canvas, rect, el, timeSec); break;
            case "stamp": drawStamp(canvas, rect, el); break;
            case "highlighter": drawHighlighter(canvas, rect, el, timeSec); break;
            case "newspaper": drawNewspaper(canvas, rect, el); break;
            case "arrow": drawArrow(canvas, rect, el, timeSec); break;
            case "image": drawImageCard(canvas, rect, el); break;
            case "video": drawVideoCard(canvas, rect, el, timeSec, isExport); break;
            default: drawTextBadge(canvas, rect, el); break;
        }
        canvas.restoreToCount(saveCount);
    }

    private void drawPushPin(Canvas canvas, float cx, float cy, int color) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0x55000000); canvas.drawCircle(cx + 3, cy + 4, 8, paint);
        paint.setColor(color); canvas.drawCircle(cx, cy, 8, paint);
        paint.setColor(0xAAFFFFFF); canvas.drawCircle(cx - 2.5f, cy - 2.5f, 2.8f, paint);
    }

    private void drawPolaroid(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFFF3EFE6);
        canvas.drawRoundRect(r, 4, 4, paint);
        RectF photo = new RectF(r.left + 14, r.top + 16, r.right - 14, r.bottom - 56);
        paint.setColor(0xFF1A2524); canvas.drawRect(photo, paint);
        paint.setColor(0xFF334945);
        canvas.drawCircle(photo.centerX(), photo.centerY() - 18, Math.min(photo.width(), photo.height()) * 0.22f, paint);
        canvas.drawOval(new RectF(photo.centerX() - 48, photo.centerY() + 14, photo.centerX() + 48, photo.bottom + 26), paint);
        paint.setColor(el.accentColor != 0 ? el.accentColor : 0xFFD32F2F);
        canvas.drawRect(r.left + 14, r.bottom - 62, r.right - 14, r.bottom - 42, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(12); textPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(el.body.isEmpty() ? "EVIDENCE" : el.body, r.centerX(), r.bottom - 48, textPaint);
        textPaint.setColor(0xFF222222); textPaint.setTextSize(16);
        canvas.drawText(el.title, r.centerX(), r.bottom - 16, textPaint);
        // Translucent masking tape strip at top-left corner + pushpin
        canvas.save();
        canvas.translate(r.left + 26, r.top + 8);
        canvas.rotate(-22f);
        paint.setColor(0x88E8DEC0);
        canvas.drawRect(-26, -7, 26, 7, paint);
        canvas.restore();
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFFE53935);
    }

    private void drawSticky(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFFFFF59D, 0xFFFBC02D, Shader.TileMode.CLAMP));
        canvas.drawRect(r, paint); paint.setShader(null);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFF261F10);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); textPaint.setTextSize(20);
        canvas.drawText(el.title, r.left + 18, r.top + 44, textPaint);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC)); textPaint.setTextSize(15);
        float y = r.top + 74;
        for (String line : el.body.split("\n")) { canvas.drawText(line, r.left + 18, y, textPaint); y += 22; }
        drawPushPin(canvas, r.centerX(), r.top + 12, 0xFFE53935);
    }

    private void drawDossier(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        // Authentic torn-paper bottom edge path (matching Detective Board V4 paper shader!)
        Path paper = new Path();
        paper.moveTo(r.left, r.top);
        paper.lineTo(r.right, r.top);
        paper.lineTo(r.right, r.bottom - 6);
        int teeth = 18;
        float stepX = r.width() / teeth;
        for (int ti = teeth - 1; ti >= 0; ti--) {
            float tx = r.left + ti * stepX;
            float ty = r.bottom - ((ti % 2 == 0) ? 1f : 7f);
            paper.lineTo(tx, ty);
        }
        paper.close();
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFFF4EFE2);
        canvas.drawPath(paper, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFFB71C1C);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(15);
        canvas.drawText(el.title, r.left + 16, r.top + 38, textPaint);
        paint.setColor(0xAAFFEE58); canvas.drawRect(r.left + 14, r.top + 72, r.right - 22, r.top + 96, paint);
        textPaint.setColor(0xFF242424); textPaint.setTypeface(Typeface.MONOSPACE); textPaint.setTextSize(12);
        float y = r.top + 66;
        for (String line : el.body.split("\n")) { canvas.drawText(line, r.left + 16, y, textPaint); y += 24; }
        paint.setColor(0xFF111111); canvas.drawRect(r.left + 16, r.bottom - 48, r.left + 115, r.bottom - 32, paint);
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFFE53935);
    }

    private void drawNewspaper(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFFEAE3D2);
        canvas.drawRect(r, paint);
        paint.setColor(0xFF1A1A1A);
        canvas.drawRect(r.left + 14, r.top + 36, r.right - 14, r.top + 39, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(0xFF141414);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); textPaint.setTextSize(18);
        textPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(el.title, r.centerX(), r.top + 28, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setTextSize(12);
        textPaint.setTypeface(Typeface.SERIF);
        float y = r.top + 62;
        for (String line : el.body.split("\n")) { canvas.drawText(line, r.left + 16, y, textPaint); y += 20; }
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFFE53935);
    }

    private void drawStamp(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        int col = el.accentColor != 0 ? el.accentColor : 0xFFD50000;
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(5f); linePaint.setColor(col);
        canvas.drawRoundRect(r, 8, 8, linePaint);
        linePaint.setStrokeWidth(2f);
        canvas.drawRoundRect(new RectF(r.left + 6, r.top + 6, r.right - 6, r.bottom - 6), 5, 5, linePaint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(col);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(26);
        canvas.drawText(el.title, r.centerX(), r.centerY() + 9, textPaint);
    }

    private void drawHighlighter(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0f, Math.min(1f, (timeSec - el.startSec) / 0.55f));
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xAAFFEE58);
        canvas.drawRoundRect(new RectF(r.left, r.top, r.left + r.width() * prog, r.bottom), 4, 4, paint);
    }

    private void drawArrow(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0f, Math.min(1f, (timeSec - el.startSec) / 0.45f));
        int col = el.accentColor != 0 ? el.accentColor : 0xFFFF3D00;
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(7f); linePaint.setStrokeCap(Paint.Cap.ROUND); linePaint.setColor(col);
        float xEnd = r.left + r.width() * prog;
        canvas.drawLine(r.left, r.centerY(), xEnd, r.centerY(), linePaint);
        if (prog > 0.7f) {
            Path head = new Path();
            head.moveTo(xEnd - 24, r.centerY() - 18);
            head.lineTo(xEnd, r.centerY());
            head.lineTo(xEnd - 24, r.centerY() + 18);
            canvas.drawPath(head, linePaint);
        }
    }

    private void drawAudioCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFF141B29);
        canvas.drawRoundRect(r, 6, 6, paint);
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2f); linePaint.setColor(0xFF2A3B58);
        canvas.drawRoundRect(r, 6, 6, linePaint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFF64B5F6);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(13);
        canvas.drawText("● WIRE TAP • " + el.title, r.left + 16, r.top + 28, textPaint);
        float midY = r.top + r.height() * 0.46f;
        int bars = 36; float barW = (r.width() - 32) / bars;
        paint.setColor(0xFF4FC3F7);
        for (int i = 0; i < bars; i++) {
            float phase = i * 0.45f + timeSec * 5.2f;
            float amp = (float) (0.25 + 0.75 * Math.abs(Math.sin(phase) * Math.cos(i * 0.22f)));
            float bh = 38f * amp;
            float x = r.left + 16 + i * barW;
            canvas.drawRect(x, midY - bh * 0.5f, x + barW * 0.58f, midY + bh * 0.5f, paint);
        }
        textPaint.setColor(0xFFDDE7F5); textPaint.setTypeface(Typeface.SANS_SERIF); textPaint.setTextSize(12);
        String quote = el.body.length() > 54 ? el.body.substring(0, 54) + "…" : el.body;
        canvas.drawText(quote, r.left + 16, r.bottom - 22, textPaint);
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFF29B6F6);
    }

    private void drawRadarCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFF101D29);
        canvas.drawRoundRect(r, 6, 6, paint);
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setColor(0x334FC3F7); linePaint.setStrokeWidth(1f);
        for (float x = r.left + 20; x < r.right; x += 28) canvas.drawLine(x, r.top + 12, x, r.bottom - 38, linePaint);
        for (float y = r.top + 18; y < r.bottom - 38; y += 28) canvas.drawLine(r.left + 12, y, r.right - 12, y, linePaint);
        float cx = r.centerX(), cy = r.centerY() - 14;
        linePaint.setStyle(Paint.Style.STROKE); linePaint.setColor(0x884FC3F7); linePaint.setStrokeWidth(1.5f);
        canvas.drawCircle(cx, cy, 42, linePaint);
        linePaint.setColor(0xAAEF5350); canvas.drawCircle(cx, cy, ((timeSec * 36f) % 52f), linePaint);
        paint.setColor(0xFFEF5350); canvas.drawCircle(cx, cy, 5, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFF81D4FA);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(13);
        canvas.drawText(el.title, r.left + 14, r.bottom - 22, textPaint);
        textPaint.setTextSize(10); textPaint.setColor(0xAAFFFFFF);
        canvas.drawText(el.body, r.left + 14, r.bottom - 8, textPaint);
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFFFFCA28);
    }

    private void drawMarkerCircle(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0f, Math.min(1f, (timeSec - el.startSec) / 0.65f));
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(7f); linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setColor(el.accentColor != 0 ? el.accentColor : 0xFFD50000);
        canvas.drawArc(r, -110f, 380f * prog, false, linePaint);
    }

    private void drawImageCard(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFFF4F1EA);
        canvas.drawRoundRect(r, 4, 4, paint);
        RectF inner = new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 8);
        Bitmap bmp = loadBitmapSafe(el.mediaUri);
        if (bmp != null && !bmp.isRecycled()) {
            canvas.drawBitmap(bmp, null, inner, paint);
        } else {
            paint.setColor(0xFF263238); canvas.drawRect(inner, paint);
            textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(Color.WHITE);
            textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(16);
            canvas.drawText(el.title, r.centerX(), r.centerY(), textPaint);
        }
        drawPushPin(canvas, r.centerX(), r.top + 8, 0xFFE53935);
    }

    private void drawVideoCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFF0E1218);
        canvas.drawRoundRect(r, 6, 6, paint);
        RectF inner = new RectF(r.left + 6, r.top + 6, r.right - 6, r.bottom - 6);
        float localSec = Math.max(0f, (timeSec - el.startSec) + el.mediaTrimStart);
        Bitmap frame = getVideoFrame(el.mediaUri, localSec, isExport);
        if (frame != null && !frame.isRecycled()) {
            canvas.drawBitmap(frame, null, inner, paint);
        } else {
            paint.setColor(0xFF1B2330); canvas.drawRect(inner, paint);
            textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(0xFF90CAF9);
            textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(16);
            canvas.drawText("▶ VIDEO • " + el.title, r.centerX(), r.centerY(), textPaint);
        }
    }

    private void drawTextBadge(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xDD111622);
        canvas.drawRoundRect(r, 8, 8, paint);
        linePaint.reset(); linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(2f);
        linePaint.setColor(el.accentColor != 0 ? el.accentColor : 0xFF42A5F5);
        canvas.drawRoundRect(r, 8, 8, linePaint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(26);
        canvas.drawText(el.title, r.centerX(), r.centerY() + 9, textPaint);
    }

    private void drawYarnConnection(Canvas canvas, ProjectModel.BoardElement a, float[] trA,
                                    ProjectModel.BoardElement b, float[] trB, ProjectModel.YarnConnection conn) {
        float ax = trA[0], ay = trA[1] - a.height * 0.5f * trA[4] + 10;
        float bx = trB[0], by = trB[1] - b.height * 0.5f * trB[4] + 10;
        float mx = (ax + bx) * 0.5f;
        float my = (ay + by) * 0.5f + 22f;

        Path path = new Path(); path.moveTo(ax, ay); path.quadTo(mx, my, bx, by);
        // Subtle ambient glow pass under yarn thread
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(8.5f); linePaint.setColor((conn.color & 0x00FFFFFF) | 0x38000000);
        canvas.drawPath(path, linePaint);
        linePaint.setStrokeWidth(3.2f); linePaint.setColor(conn.color);
        if (conn.dashed) linePaint.setPathEffect(new DashPathEffect(new float[]{12, 8}, 0));
        canvas.drawPath(path, linePaint);

        if (conn.label != null && !conn.label.isEmpty()) {
            textPaint.reset(); textPaint.setAntiAlias(true);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            textPaint.setTextSize(11); textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = textPaint.measureText(conn.label) + 18;
            RectF pill = new RectF(mx - tw * 0.5f, my - 11, mx + tw * 0.5f, my + 11);
            paint.reset(); paint.setAntiAlias(true); paint.setColor(0xE8101622);
            canvas.drawRoundRect(pill, 4, 4, paint);
            linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(1.2f); linePaint.setColor(conn.color);
            canvas.drawRoundRect(pill, 4, 4, linePaint);
            textPaint.setColor(Color.WHITE); canvas.drawText(conn.label, mx, my + 4, textPaint);
        }
    }

    private void drawSelectionBox(Canvas canvas, ProjectModel.BoardElement el, float[] tr) {
        canvas.save();
        canvas.translate(tr[0], tr[1]);
        canvas.rotate(tr[3]);
        float hw = el.width * 0.5f * tr[4] + 8f;
        float hh = el.height * 0.5f * tr[4] + 8f;

        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.6f); linePaint.setColor(0xFF42A5F5);
        canvas.drawRect(-hw, -hh, hw, hh, linePaint);

        // Top Rotation Stem + Orange Rotate Knob (matching KinePlot V4 gizmo!)
        linePaint.setColor(0xFFFFB74D);
        canvas.drawLine(0, -hh, 0, -hh - 36f, linePaint);
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFFFF9800);
        canvas.drawCircle(0, -hh - 36f, 14f, paint);
        linePaint.setColor(Color.WHITE); linePaint.setStrokeWidth(2f);
        canvas.drawCircle(0, -hh - 36f, 14f, linePaint);

        // Corner Resize Handles
        paint.setColor(0xFF42A5F5);
        float s = 9f;
        canvas.drawRect(-hw - s, -hh - s, -hw + s, -hh + s, paint);
        canvas.drawRect(hw - s, -hh - s, hw + s, -hh + s, paint);
        canvas.drawRect(-hw - s, hh - s, -hw + s, hh + s, paint);
        canvas.drawRect(hw - s, hh - s, hw + s, hh + s, paint);
        canvas.restore();
    }

    private Bitmap loadBitmapSafe(String uriStr) {
        if (uriStr == null || uriStr.isEmpty()) return null;
        Bitmap cached = imageCache.get(uriStr);
        if (cached != null && !cached.isRecycled()) return cached;
        try {
            Uri uri = Uri.parse(uriStr);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is, null, opts);
            }
            int sample = 1;
            int maxDim = Math.max(opts.outWidth, opts.outHeight);
            while (maxDim / sample > 1280) sample *= 2;
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                Bitmap b = BitmapFactory.decodeStream(is, null, dec);
                if (b != null) imageCache.put(uriStr, b);
                return b;
            }
        } catch (Exception e) {
            return null;
        }
    }

    private Bitmap getVideoFrame(String uriStr, float localSec, boolean isExport) {
        if (uriStr == null || uriStr.isEmpty()) return null;
        long targetUs = Math.max(0L, (long) (localSec * 1_000_000L));
        Long prevUs = videoLastUs.get(uriStr);
        Bitmap cached = videoFrameCache.get(uriStr);

        if (isExport) {
            if (cached != null && !cached.isRecycled() && prevUs != null && Math.abs(prevUs - targetUs) < 16_000L) {
                return cached;
            }
            FastSequentialVideoDecoder dec = videoDecoders.get(uriStr);
            if (dec == null) {
                dec = new FastSequentialVideoDecoder(ctx, uriStr);
                videoDecoders.put(uriStr, dec);
            }
            Bitmap bmp = dec.getFrameAtUs(targetUs, true);
            if (bmp != null) {
                videoFrameCache.put(uriStr, bmp);
                videoLastUs.put(uriStr, targetUs);
                return bmp;
            }
            return cached;
        }

        boolean needFetch = (cached == null || cached.isRecycled() || prevUs == null || Math.abs(prevUs - targetUs) >= 48_000L);
        if (needFetch && !Boolean.TRUE.equals(videoBusy.get(uriStr))) {
            videoBusy.put(uriStr, Boolean.TRUE);
            previewDecodePool.execute(() -> {
                try {
                    FastSequentialVideoDecoder dec = videoDecoders.get(uriStr);
                    if (dec == null) {
                        dec = new FastSequentialVideoDecoder(ctx, uriStr);
                        videoDecoders.put(uriStr, dec);
                    }
                    Bitmap bmp = dec.getFrameAtUs(targetUs, false);
                    if (bmp != null) {
                        videoFrameCache.put(uriStr, bmp);
                        videoLastUs.put(uriStr, targetUs);
                        if (onAsyncFrameReady != null) onAsyncFrameReady.run();
                    }
                } catch (Exception ignored) {
                } finally {
                    videoBusy.put(uriStr, Boolean.FALSE);
                }
            });
        }
        return cached;
    }
}
