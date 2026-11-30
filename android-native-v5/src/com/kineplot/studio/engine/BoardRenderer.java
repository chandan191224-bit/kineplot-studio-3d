package com.kineplot.studio.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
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

public class BoardRenderer {
    private final Context ctx;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Camera cam3d = new Camera();
    private final Matrix viewMatrix = new Matrix();
    private final Matrix invMatrix = new Matrix();

    // Bounded memory caches (prevents OOM even with many photos & videos)
    private final LruCache<String, Bitmap> imageCache = new LruCache<String, Bitmap>(24 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };
    private final Map<String, FastSequentialVideoDecoder> videoDecoders = new HashMap<>();
    private final Map<String, Bitmap> videoFrameCache = new HashMap<>();
    private final Map<String, Long> videoLastUs = new HashMap<>();
    private final Map<String, Boolean> videoBusy = new HashMap<>();
    private final java.util.concurrent.ExecutorService previewDecodePool = java.util.concurrent.Executors.newSingleThreadExecutor();
    private Runnable onAsyncFrameReady;

    public BoardRenderer(Context context) {
        this.ctx = context.getApplicationContext();
    }

    public void setOnAsyncFrameReady(Runnable cb) {
        this.onAsyncFrameReady = cb;
    }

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

    public ProjectModel.BoardElement hitTest(float sx, float sy, int width, int height, ProjectModel.Project proj, ProjectModel.CameraState cam, float timeSec) {
        float[] pt = screenToBoard(sx, sy, width, height, proj, cam);
        float bx = pt[0], by = pt[1];
        List<ProjectModel.BoardElement> sorted = new ArrayList<>(proj.elements);
        Collections.sort(sorted, (a, b) -> Integer.compare(b.layerOrder, a.layerOrder));
        for (ProjectModel.BoardElement el : sorted) {
            if (!el.visible) continue;
            if (timeSec < el.startSec || timeSec > el.endSec) continue;
            float dx = bx - el.x;
            float dy = by - el.y;
            double rad = Math.toRadians(-el.rotation);
            float lx = (float) (dx * Math.cos(rad) - dy * Math.sin(rad));
            float ly = (float) (dx * Math.sin(rad) + dy * Math.cos(rad));
            if (Math.abs(lx) <= el.width * 0.5f && Math.abs(ly) <= el.height * 0.5f) {
                return el;
            }
        }
        return null;
    }

    public void renderFrame(Canvas canvas, int width, int height, ProjectModel.Project proj,
                            ProjectModel.CameraState cam, float timeSec,
                            String selectedId, boolean showGuides, boolean isExport) {
        // 1. Background surface (Corkboard / Dark Grid / Slate)
        drawBoardBackground(canvas, width, height, proj.boardStyle);

        canvas.save();
        Matrix m = buildBoardMatrix(width, height, proj, cam);
        canvas.concat(m);

        // Subtle board grid lines in world space
        drawWorldGrid(canvas, proj.boardStyle);

        // Map visible elements for yarn connectors
        List<ProjectModel.BoardElement> activeEls = new ArrayList<>();
        Map<String, ProjectModel.BoardElement> elMap = new HashMap<>();
        for (ProjectModel.BoardElement el : proj.elements) {
            if (!el.visible) continue;
            if (timeSec < el.startSec || timeSec > el.endSec) continue;
            activeEls.add(el);
            elMap.put(el.id, el);
        }
        Collections.sort(activeEls, Comparator.comparingInt(e -> e.layerOrder));

        // 2. Render Elements
        for (ProjectModel.BoardElement el : activeEls) {
            drawElement(canvas, el, timeSec, isExport);
        }

        // 3. Render Yarn Connectors on top of elements
        for (ProjectModel.YarnConnection conn : proj.connections) {
            ProjectModel.BoardElement a = elMap.get(conn.fromId);
            ProjectModel.BoardElement b = elMap.get(conn.toId);
            if (a != null && b != null) {
                drawYarnConnection(canvas, a, b, conn);
            }
        }

        // 4. Selection Gizmo (editor only)
        if (!isExport && selectedId != null && elMap.containsKey(selectedId)) {
            drawSelectionBox(canvas, elMap.get(selectedId));
        }

        canvas.restore();

        // 5. Cinematic Vignette
        paint.reset();
        paint.setAntiAlias(true);
        paint.setShader(new RadialGradient(
                width * 0.5f, height * 0.5f, Math.max(width, height) * 0.72f,
                new int[]{0x00000000, 0x30000000, 0xB8000000},
                new float[]{0.35f, 0.72f, 1.0f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);

        // 6. Rule-of-thirds guides (editor only)
        if (!isExport && showGuides) {
            linePaint.reset();
            linePaint.setColor(0x38FFFFFF);
            linePaint.setStrokeWidth(1.5f);
            canvas.drawLine(width / 3f, 0, width / 3f, height, linePaint);
            canvas.drawLine(width * 2f / 3f, 0, width * 2f / 3f, height, linePaint);
            canvas.drawLine(0, height / 3f, width, height / 3f, linePaint);
            canvas.drawLine(0, height * 2f / 3f, width, height * 2f / 3f, linePaint);
        }
    }

    private void drawBoardBackground(Canvas canvas, int w, int h, String style) {
        paint.reset();
        if ("dark_grid".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, Math.max(w, h) * 0.7f,
                    0xFF1A2230, 0xFF0B0F17, Shader.TileMode.CLAMP));
        } else if ("slate".equals(style)) {
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, Math.max(w, h) * 0.7f,
                    0xFF23272F, 0xFF101318, Shader.TileMode.CLAMP));
        } else {
            // Classic Detective Corkboard
            paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, Math.max(w, h) * 0.7f,
                    0xFF8C6239, 0xFF422A16, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
    }

    private void drawWorldGrid(Canvas canvas, String style) {
        linePaint.reset();
        linePaint.setAntiAlias(true);
        linePaint.setStrokeWidth(1.2f);
        linePaint.setColor("cork".equals(style) ? 0x16000000 : 0x1E7CA8FF);
        float step = 100f;
        for (float x = -1400; x <= 1400; x += step) {
            canvas.drawLine(x, -900, x, 900, linePaint);
        }
        for (float y = -900; y <= 900; y += step) {
            canvas.drawLine(-1400, y, 1400, y, linePaint);
        }
    }

    private void drawElement(Canvas canvas, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        canvas.save();
        canvas.translate(el.x, el.y);
        canvas.rotate(el.rotation);

        float hw = el.width * 0.5f;
        float hh = el.height * 0.5f;
        RectF rect = new RectF(-hw, -hh, hw, hh);

        // Drop shadow for cards
        if (!"marker_circle".equals(el.type) && !"text".equals(el.type)) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(0x66000000);
            canvas.drawRoundRect(new RectF(-hw + 8, -hh + 12, hw + 8, hh + 12), 6, 6, paint);
        }

        switch (el.type) {
            case "polaroid":
                drawPolaroid(canvas, rect, el);
                break;
            case "sticky":
                drawSticky(canvas, rect, el);
                break;
            case "dossier":
                drawDossier(canvas, rect, el);
                break;
            case "audio_card":
                drawAudioCard(canvas, rect, el, timeSec);
                break;
            case "radar":
                drawRadarCard(canvas, rect, el, timeSec);
                break;
            case "marker_circle":
                drawMarkerCircle(canvas, rect, el, timeSec);
                break;
            case "image":
                drawImageCard(canvas, rect, el);
                break;
            case "video":
                drawVideoCard(canvas, rect, el, timeSec, isExport);
                break;
            default:
                drawTextBadge(canvas, rect, el);
                break;
        }

        canvas.restore();
    }

    private void drawPushPin(Canvas canvas, float cx, float cy, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(0x55000000);
        canvas.drawCircle(cx + 3, cy + 4, 8, paint);
        paint.setColor(color);
        canvas.drawCircle(cx, cy, 8, paint);
        paint.setColor(0x99FFFFFF);
        canvas.drawCircle(cx - 2.5f, cy - 2.5f, 2.8f, paint);
    }

    private void drawPolaroid(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xFFF3EFE6);
        canvas.drawRoundRect(r, 4, 4, paint);

        RectF photo = new RectF(r.left + 14, r.top + 16, r.right - 14, r.bottom - 56);
        paint.setColor(0xFF1A2524);
        canvas.drawRect(photo, paint);

        // Silhouette portrait
        paint.setColor(0xFF334945);
        canvas.drawCircle(photo.centerX(), photo.centerY() - 18, Math.min(photo.width(), photo.height()) * 0.22f, paint);
        canvas.drawOval(new RectF(photo.centerX() - 48, photo.centerY() + 14, photo.centerX() + 48, photo.bottom + 26), paint);

        // Red stamp strip
        paint.setColor(0xFFD32F2F);
        canvas.drawRect(r.left + 14, r.bottom - 62, r.right - 14, r.bottom - 42, paint);
        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(12);
        textPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(el.body.isEmpty() ? "EVIDENCE" : el.body, r.centerX(), r.bottom - 48, textPaint);

        textPaint.setColor(0xFF222222);
        textPaint.setTextSize(16);
        canvas.drawText(el.title, r.centerX(), r.bottom - 16, textPaint);
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFFE53935);
    }

    private void drawSticky(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFFFFF59D, 0xFFFBC02D, Shader.TileMode.CLAMP));
        canvas.drawRect(r, paint);
        paint.setShader(null);

        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(0xFF261F10);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        textPaint.setTextSize(20);
        canvas.drawText(el.title, r.left + 18, r.top + 44, textPaint);

        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC));
        textPaint.setTextSize(15);
        String[] lines = el.body.split("\n");
        float y = r.top + 74;
        for (String line : lines) {
            canvas.drawText(line, r.left + 18, y, textPaint);
            y += 22;
        }
        drawPushPin(canvas, r.centerX(), r.top + 12, 0xFFE53935);
    }

    private void drawDossier(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xFFF5F1E6);
        canvas.drawRoundRect(r, 3, 3, paint);

        // Top classified header
        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(0xFFB71C1C);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(15);
        canvas.drawText(el.title, r.left + 16, r.top + 38, textPaint);

        // Yellow highlighter band
        paint.setColor(0xAAFFEE58);
        canvas.drawRect(r.left + 14, r.top + 72, r.right - 22, r.top + 96, paint);

        textPaint.setColor(0xFF242424);
        textPaint.setTypeface(Typeface.MONOSPACE);
        textPaint.setTextSize(12);
        String[] lines = el.body.split("\n");
        float y = r.top + 66;
        for (String line : lines) {
            canvas.drawText(line, r.left + 16, y, textPaint);
            y += 24;
        }
        // Redaction bar
        paint.setColor(0xFF111111);
        canvas.drawRect(r.left + 16, r.bottom - 48, r.left + 115, r.bottom - 32, paint);
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFFE53935);
    }

    private void drawAudioCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xFF141B29);
        canvas.drawRoundRect(r, 6, 6, paint);
        linePaint.reset(); linePaint.setAntiAlias(true);
        linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(2f); linePaint.setColor(0xFF2A3B58);
        canvas.drawRoundRect(r, 6, 6, linePaint);

        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(0xFF64B5F6);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(13);
        canvas.drawText("● WIRE TAP • " + el.title, r.left + 16, r.top + 28, textPaint);

        // Animated waveform
        float midY = r.top + r.height() * 0.46f;
        int bars = 36;
        float barW = (r.width() - 32) / bars;
        paint.setColor(0xFF4FC3F7);
        for (int i = 0; i < bars; i++) {
            float phase = i * 0.45f + timeSec * 5.2f;
            float amp = (float) (0.25 + 0.75 * Math.abs(Math.sin(phase) * Math.cos(i * 0.22f)));
            float bh = 38f * amp;
            float x = r.left + 16 + i * barW;
            canvas.drawRect(x, midY - bh * 0.5f, x + barW * 0.58f, midY + bh * 0.5f, paint);
        }

        textPaint.setColor(0xFFDDE7F5);
        textPaint.setTypeface(Typeface.SANS_SERIF);
        textPaint.setTextSize(12);
        String quote = el.body.length() > 54 ? el.body.substring(0, 54) + "…" : el.body;
        canvas.drawText(quote, r.left + 16, r.bottom - 22, textPaint);
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFF29B6F6);
    }

    private void drawRadarCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xFF101D29);
        canvas.drawRoundRect(r, 6, 6, paint);

        linePaint.reset(); linePaint.setAntiAlias(true);
        linePaint.setColor(0x334FC3F7); linePaint.setStrokeWidth(1f);
        for (float x = r.left + 20; x < r.right; x += 28) canvas.drawLine(x, r.top + 12, x, r.bottom - 38, linePaint);
        for (float y = r.top + 18; y < r.bottom - 38; y += 28) canvas.drawLine(r.left + 12, y, r.right - 12, y, linePaint);

        float cx = r.centerX(), cy = r.centerY() - 14;
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setColor(0x884FC3F7); linePaint.setStrokeWidth(1.5f);
        canvas.drawCircle(cx, cy, 42, linePaint);
        float pulse = ((timeSec * 36f) % 52f);
        linePaint.setColor(0xAAEF5350);
        canvas.drawCircle(cx, cy, pulse, linePaint);

        paint.setColor(0xFFEF5350);
        canvas.drawCircle(cx, cy, 5, paint);

        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(0xFF81D4FA);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        textPaint.setTextSize(13);
        canvas.drawText(el.title, r.left + 14, r.bottom - 22, textPaint);
        textPaint.setTextSize(10); textPaint.setColor(0xAAFFFFFF);
        canvas.drawText(el.body, r.left + 14, r.bottom - 8, textPaint);
        drawPushPin(canvas, r.centerX(), r.top + 10, 0xFFFFCA28);
    }

    private void drawMarkerCircle(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0f, Math.min(1f, (timeSec - el.startSec) / 0.65f));
        linePaint.reset(); linePaint.setAntiAlias(true);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(7f);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setColor(el.accentColor != 0 ? el.accentColor : 0xFFD50000);
        canvas.drawArc(r, -110f, 380f * prog, false, linePaint);
    }

    private void drawImageCard(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xFFF4F1EA);
        canvas.drawRoundRect(r, 4, 4, paint);
        RectF inner = new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 8);
        Bitmap bmp = loadBitmapSafe(el.mediaUri);
        if (bmp != null && !bmp.isRecycled()) {
            canvas.drawBitmap(bmp, null, inner, paint);
        } else {
            paint.setColor(0xFF263238);
            canvas.drawRect(inner, paint);
            textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(Color.WHITE);
            textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(16);
            canvas.drawText(el.title, r.centerX(), r.centerY(), textPaint);
        }
        drawPushPin(canvas, r.centerX(), r.top + 8, 0xFFE53935);
    }

    private void drawVideoCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xFF0E1218);
        canvas.drawRoundRect(r, 6, 6, paint);
        RectF inner = new RectF(r.left + 6, r.top + 6, r.right - 6, r.bottom - 6);

        float localSec = Math.max(0f, (timeSec - el.startSec) + el.mediaTrimStart);
        Bitmap frame = getVideoFrame(el.mediaUri, localSec, isExport);
        if (frame != null && !frame.isRecycled()) {
            canvas.drawBitmap(frame, null, inner, paint);
        } else {
            paint.setColor(0xFF1B2330);
            canvas.drawRect(inner, paint);
            textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(0xFF90CAF9);
            textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(16);
            canvas.drawText("▶ VIDEO • " + el.title, r.centerX(), r.centerY(), textPaint);
        }
    }

    private void drawTextBadge(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0xDD111622);
        canvas.drawRoundRect(r, 8, 8, paint);
        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(26);
        canvas.drawText(el.title, r.centerX(), r.centerY() + 9, textPaint);
    }

    private void drawYarnConnection(Canvas canvas, ProjectModel.BoardElement a, ProjectModel.BoardElement b, ProjectModel.YarnConnection conn) {
        float ax = a.x, ay = a.y - a.height * 0.5f + 10;
        float bx = b.x, by = b.y - b.height * 0.5f + 10;
        float mx = (ax + bx) * 0.5f;
        float my = (ay + by) * 0.5f + 22f;

        Path path = new Path();
        path.moveTo(ax, ay);
        path.quadTo(mx, my, bx, by);

        linePaint.reset(); linePaint.setAntiAlias(true);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(3.2f);
        linePaint.setColor(conn.color);
        if (conn.dashed) linePaint.setPathEffect(new DashPathEffect(new float[]{12, 8}, 0));
        canvas.drawPath(path, linePaint);

        if (conn.label != null && !conn.label.isEmpty()) {
            textPaint.reset(); textPaint.setAntiAlias(true);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            textPaint.setTextSize(11);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = textPaint.measureText(conn.label) + 18;
            RectF pill = new RectF(mx - tw * 0.5f, my - 11, mx + tw * 0.5f, my + 11);
            paint.reset(); paint.setAntiAlias(true); paint.setColor(0xE8101622);
            canvas.drawRoundRect(pill, 4, 4, paint);
            linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(1.2f); linePaint.setColor(conn.color);
            canvas.drawRoundRect(pill, 4, 4, linePaint);
            textPaint.setColor(Color.WHITE);
            canvas.drawText(conn.label, mx, my + 4, textPaint);
        }
    }

    private void drawSelectionBox(Canvas canvas, ProjectModel.BoardElement el) {
        canvas.save();
        canvas.translate(el.x, el.y);
        canvas.rotate(el.rotation);
        float hw = el.width * 0.5f + 6;
        float hh = el.height * 0.5f + 6;
        linePaint.reset(); linePaint.setAntiAlias(true);
        linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(2.6f); linePaint.setColor(0xFF42A5F5);
        canvas.drawRect(-hw, -hh, hw, hh, linePaint);
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFF42A5F5);
        float s = 7;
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
            // Fast sequential hardware MediaCodec decode (forward-only, zero per-frame GOP re-seek!)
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

        // LIVE PREVIEW: NEVER block UI thread! Return latest cached frame at 60fps & decode next frame async!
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
