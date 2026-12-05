package com.kineplot.studio.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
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
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 100% Pure Native Android GPU Skia Board Renderer (v7.2.0 — Full Web App Parity):
 * - All 31 static & animated live board surfaces
 * - All 14 element types + 20 real 3D polyhedra shapes (Mesh3DRenderer)
 * - All 12 pin/tape attachments & all 12 yarn/connector styles + signal pulse
 * - All 14 kinetic text animations + 11 presets + 5 element LUTs + ColorMatrix
 * - Spotlight, 3D Ref Grid, Motion Path, 5 Particle Engines, 8 Color Grades,
 *   Film Grain, Light Leak, Chromatic Aberration, Scanlines, Letterbox & CCTV HUD.
 */
public class BoardRenderer {
    public static final int HANDLE_NONE = 0;
    public static final int HANDLE_ROTATE = 1;
    public static final int HANDLE_RESIZE_BR = 2;
    public static final int HANDLE_RESIZE_TL = 3;

    private final Context ctx;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mediaPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Camera cam3d = new Camera();
    private final Camera elCam3d = new Camera();
    private final Matrix viewMatrix = new Matrix();
    private final Matrix invMatrix = new Matrix();
    private final Matrix elTiltMatrix = new Matrix();

    private BitmapShader corkShader;
    private BitmapShader grainShader;
    private Bitmap mbScratchBmp;
    private Canvas mbScratchCanvas;
    private final Paint mbBlendPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private final LruCache<String, Bitmap> imageCache = new LruCache<String, Bitmap>(28 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return Math.max(1, value.getByteCount() / 1024); }
    };
    private final Map<String, FastSequentialVideoDecoder> videoDecoders = new HashMap<>();
    private final Map<String, Bitmap> videoFrameCache = new HashMap<>();
    private final Map<String, Long> videoLastUs = new HashMap<>();
    private final Map<String, Boolean> videoBusy = new HashMap<>();
    private final ExecutorService previewDecodePool = Executors.newSingleThreadExecutor();
    private Runnable onAsyncFrameReady;

    public BoardRenderer(Context context) {
        this.ctx = context.getApplicationContext();
        this.dp = this.ctx.getResources().getDisplayMetrics().density;
        initProceduralTextures();
    }

    public void invalidateVideoCache(String uri) {
        if (uri == null || uri.isEmpty()) return;
        FastSequentialVideoDecoder old = videoDecoders.remove(uri);
        if (old != null) try { old.release(); } catch (Exception ignored) {}
        videoFrameCache.remove(uri);
        videoLastUs.remove(uri);
        videoBusy.remove(uri);
    }

    private void initProceduralTextures() {
        Bitmap tile = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(tile);
        c.drawColor(0xFF7A5432);
        Paint p = new Paint();
        Random rng = new Random(1337);
        int[] tones = {0xFF6B4628, 0xFF8C623B, 0xFF5D3A1F, 0xFF9C7248, 0xFF4F3018};
        for (int i = 0; i < 620; i++) {
            p.setColor(tones[rng.nextInt(tones.length)]);
            p.setAlpha(90 + rng.nextInt(120));
            float x = rng.nextFloat() * 128f, y = rng.nextFloat() * 128f;
            c.drawOval(new RectF(x, y, x + 1.5f + rng.nextFloat() * 5.5f, y + 1.0f + rng.nextFloat() * 3.5f), p);
        }
        corkShader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);

        Bitmap gTile = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        int[] px = new int[96 * 96];
        for (int i = 0; i < px.length; i++) {
            int v = rng.nextInt(256);
            px[i] = Color.argb(42, v, v, v);
        }
        gTile.setPixels(px, 0, 96, 0, 0, 96, 96);
        grainShader = new BitmapShader(gTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    public void setOnAsyncFrameReady(Runnable cb) { this.onAsyncFrameReady = cb; }

    public void releaseMediaCaches() {
        imageCache.evictAll();
        previewDecodePool.shutdownNow();
        for (FastSequentialVideoDecoder dec : videoDecoders.values()) {
            try { dec.release(); } catch (Exception ignored) {}
        }
        videoDecoders.clear(); videoFrameCache.clear(); videoLastUs.clear(); videoBusy.clear();
    }

    public float getEffectiveScale(int width, int height, ProjectModel.Project proj, ProjectModel.CameraState cam) {
        float baseScale = Math.min(Math.max(1, width) / 1280f, Math.max(1, height) / 720f);
        float zFactor = proj.is3D ? (650f / Math.max(60f, cam.depthZ)) : 1f;
        float fovScale = 55f / Math.max(15f, Math.min(130f, cam.fov <= 1f ? 55f : cam.fov));
        // TRUE INFINITE ZOOM (0.0005x to 100,000x — no artificial 12x cap!)
        return Math.max(1e-5f, baseScale * Math.max(0.0005f, Math.min(100000f, cam.zoom * zFactor * fovScale)));
    }

    public Matrix buildBoardMatrix(int width, int height, ProjectModel.Project proj, ProjectModel.CameraState cam) {
        viewMatrix.reset();
        float totalScale = getEffectiveScale(width, height, proj, cam);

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
        float effScale = getEffectiveScale(width, height, proj, cam);
        float dpToBoard = dp / effScale;
        float[] pt = screenToBoard(sx, sy, width, height, proj, cam);
        float[] tr = el.evaluateTransform(timeSec);
        float zScale = proj.is3D ? Math.max(0.4f, 1f + (tr[2] / 800f)) : 1f;
        float dx = pt[0] - tr[0], dy = pt[1] - tr[1];
        double rad = Math.toRadians(-tr[3]);
        float lx = (float) (dx * Math.cos(rad) - dy * Math.sin(rad));
        float ly = (float) (dx * Math.sin(rad) + dy * Math.cos(rad));
        float pad = 5f * dpToBoard;
        float hw = el.width * 0.5f * tr[4] * zScale + pad;
        float hh = el.height * 0.5f * tr[4] * zScale + pad;
        float stem = 26f * dpToBoard;
        float tol = 26f * dpToBoard;
        if (Math.hypot(lx, ly - (-hh - stem)) <= tol) return HANDLE_ROTATE;
        if (Math.hypot(lx - hw, ly - hh) <= tol) return HANDLE_RESIZE_BR;
        if (Math.hypot(lx - (-hw), ly - (-hh)) <= tol) return HANDLE_RESIZE_TL;
        if (Math.hypot(lx - hw, ly - (-hh)) <= tol) return HANDLE_RESIZE_BR;
        if (Math.hypot(lx - (-hw), ly - hh) <= tol) return HANDLE_RESIZE_TL;
        return HANDLE_NONE;
    }

    public ProjectModel.BoardElement hitTest(float sx, float sy, int width, int height, ProjectModel.Project proj, ProjectModel.CameraState cam, float timeSec) {
        float effScale = getEffectiveScale(width, height, proj, cam);
        float minHalf = 14f * (dp / effScale);
        float[] pt = screenToBoard(sx, sy, width, height, proj, cam);
        float bx = pt[0], by = pt[1];
        List<ProjectModel.BoardElement> sorted = new ArrayList<>(proj.elements);
        Collections.sort(sorted, (a, b) -> Integer.compare(b.layerOrder, a.layerOrder));
        for (ProjectModel.BoardElement el : sorted) {
            if (!el.visible) continue;
            if (timeSec < el.startSec || timeSec > el.endSec) continue;
            float[] tr = el.evaluateTransform(timeSec);
            float zScale = proj.is3D ? Math.max(0.4f, 1f + (tr[2] / 800f)) : 1f;
            float dx = bx - tr[0], dy = by - tr[1];
            double rad = Math.toRadians(-tr[3]);
            float lx = (float) (dx * Math.cos(rad) - dy * Math.sin(rad));
            float ly = (float) (dx * Math.sin(rad) + dy * Math.cos(rad));
            float hitW = Math.max(minHalf, el.width * 0.5f * tr[4] * zScale);
            float hitH = Math.max(minHalf, el.height * 0.5f * tr[4] * zScale);
            if (Math.abs(lx) <= hitW && Math.abs(ly) <= hitH) return el;
        }
        return null;
    }

    public void renderFrame(Canvas canvas, int width, int height, ProjectModel.Project proj,
                            ProjectModel.CameraState cam, float timeSec,
                            String selectedId, boolean showGuides, boolean isExport) {
        renderFrame(canvas, width, height, proj, cam, timeSec, selectedId, showGuides, isExport, isExport);
    }

    public void renderFrame(Canvas canvas, int width, int height, ProjectModel.Project proj,
                            ProjectModel.CameraState cam, float timeSec,
                            String selectedId, boolean showGuides, boolean isExport, boolean allowMotionBlur) {
        // Real Whip-Pan Motion Blur (multi-sample temporal shutter blending when camera moves fast!)
        if (allowMotionBlur && proj.motionBlurStrength > 0.02f && !"transparent".equals(proj.boardStyle)
                && width > 16 && height > 16 && proj.cameraKeyframes.size() >= 2) {
            float dt = 1f / Math.max(12f, proj.fps);
            ProjectModel.CameraState cPrev = proj.evaluateCamera(Math.max(0f, timeSec - dt), false);
            float zSafe = Math.max(0.0005f, cam.zoom);
            float zpSafe = Math.max(0.0005f, cPrev.zoom);
            float vel = (float) Math.hypot((cam.posX - cPrev.posX) * zSafe, (cam.posY - cPrev.posY) * zSafe)
                    + Math.abs((float) Math.log(zSafe / zpSafe)) * 380f
                    + Math.abs(cam.spinZ - cPrev.spinZ) * 18f
                    + Math.abs(cam.depthZ - cPrev.depthZ) * 0.45f;
            if (vel > 18f) {
                int samples = isExport ? 5 : 3;
                float shutter = dt * Math.min(0.95f, proj.motionBlurStrength * (0.45f + Math.min(0.55f, vel / 240f)));
                if (mbScratchBmp == null || mbScratchBmp.getWidth() != width || mbScratchBmp.getHeight() != height || mbScratchBmp.isRecycled()) {
                    if (mbScratchBmp != null && !mbScratchBmp.isRecycled()) mbScratchBmp.recycle();
                    mbScratchBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                    mbScratchCanvas = new Canvas(mbScratchBmp);
                }
                for (int i = 0; i < samples; i++) {
                    float st = Math.max(0f, timeSec - shutter * (1f - i / (float) (samples - 1)));
                    ProjectModel.CameraState sc = (i == samples - 1) ? cam : proj.evaluateCamera(st, false);
                    renderFrameCore(mbScratchCanvas, width, height, proj, sc, st, selectedId, showGuides, isExport);
                    mbBlendPaint.setAlpha(Math.max(30, Math.min(255, Math.round(255f / (i + 1)))));
                    canvas.drawBitmap(mbScratchBmp, 0f, 0f, mbBlendPaint);
                }
                return;
            }
        }
        renderFrameCore(canvas, width, height, proj, cam, timeSec, selectedId, showGuides, isExport);
    }

    private void renderFrameCore(Canvas canvas, int width, int height, ProjectModel.Project proj,
                                 ProjectModel.CameraState cam, float timeSec,
                                 String selectedId, boolean showGuides, boolean isExport) {
        // Optional full-scene Color Grade layer
        int gradeSave = -1;
        ColorMatrix gradeCm = buildColorGradeMatrix(proj.colorGrade);
        if (gradeCm != null) {
            Paint gp = new Paint();
            gp.setColorFilter(new ColorMatrixColorFilter(gradeCm));
            gradeSave = canvas.saveLayer(0, 0, width, height, gp);
        }

        // 1. ALL 37 Board Surfaces (static + live animated!)
        drawBoardBackground(canvas, width, height, proj.boardStyle, timeSec, isExport);

        // 1B. Detective Board V7 Sun Window Shadows & World Whiteboard Frame
        if (proj.sunShadowStrength > 0.02f) {
            DetectiveV7Elements.drawSunWindowShadows(canvas, width, height, proj.sunShadowStrength, proj.sunShadowAngle);
        }
        if (proj.whiteboardFrame) {
            DetectiveV7Elements.drawWorldWhiteboardFrame(canvas, width, height);
        }

        // 2. Dynamic Spotlight Overlay
        if (proj.spotIntensity > 0.02f && !"transparent".equals(proj.boardStyle) && !"chroma".equals(proj.boardStyle)) {
            paint.reset(); paint.setAntiAlias(true);
            float spx = width * proj.spotX, spy = height * proj.spotY;
            float spr = Math.max(width, height) * Math.max(0.12f, Math.min(2.5f, proj.spotRadius));
            int hiA = Math.min(180, Math.round(proj.spotIntensity * 145));
            paint.setShader(new RadialGradient(spx, spy, spr, (hiA << 24) | 0xFFF3D6, 0x00000000, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, width, height, paint);
            paint.setShader(null);
        }

        canvas.save();
        float effScale = getEffectiveScale(width, height, proj, cam);
        float dpToBoard = dp / effScale;
        Matrix m = buildBoardMatrix(width, height, proj, cam);
        canvas.concat(m);

        // Infinite-Zoom Adaptive World Grid & 3D Reference Grid
        if (proj.gridOpacity > 0.02f) drawWorldGrid(canvas, proj.boardStyle, proj.gridOpacity, cam, effScale);
        if (proj.show3DGrid && !isExport) draw3DReferenceGrid(canvas, dpToBoard);

        List<ProjectModel.BoardElement> activeEls = new ArrayList<>();
        Map<String, ProjectModel.BoardElement> elMap = new HashMap<>();
        Map<String, float[]> trMap = new HashMap<>();
        for (ProjectModel.BoardElement el : proj.elements) {
            if (!el.visible) continue;
            if (timeSec < el.startSec || timeSec > el.endSec) continue;
            activeEls.add(el); elMap.put(el.id, el); trMap.put(el.id, el.evaluateTransform(timeSec));
        }
        // In 3D mode sort back-to-front by Z first, then layerOrder!
        Collections.sort(activeEls, (a, b) -> {
            if (proj.is3D) {
                int zc = Float.compare(trMap.get(a.id)[2], trMap.get(b.id)[2]);
                if (zc != 0) return zc;
            }
            return Integer.compare(a.layerOrder, b.layerOrder);
        });

        // Motion Path preview for keyframed elements
        if (!isExport) {
            for (ProjectModel.BoardElement el : activeEls) {
                if ((el.showMotionPath || el.id.equals(selectedId)) && el.keyframes.size() >= 2) {
                    drawMotionPath(canvas, el, dpToBoard);
                }
            }
        }

        // 3. Elements (with optional Vox/Stop-Motion Line Boil jitter + 3D Depth Optics!)
        float boilX = 0f, boilY = 0f;
        if (proj.lineBoilFps > 0) {
            int tick = (int) Math.floor(timeSec * proj.lineBoilFps);
            boilX = ((float) Math.sin(tick * 12.9898f) * 1.4f);
            boilY = ((float) Math.cos(tick * 78.233f) * 1.4f);
        }
        for (ProjectModel.BoardElement el : activeEls) {
            float[] tr = trMap.get(el.id);
            if (proj.lineBoilFps > 0) { tr[0] += boilX; tr[1] += boilY; }
            drawElement(canvas, el, tr, cam, proj.dofStrength, timeSec, isExport, proj.is3D, proj.shadowDepth);
        }

        // 4. All 12 Yarn / Connector Styles
        for (ProjectModel.YarnConnection conn : proj.connections) {
            ProjectModel.BoardElement a = elMap.get(conn.fromId);
            ProjectModel.BoardElement b = elMap.get(conn.toId);
            if (a != null && b != null) drawYarnConnection(canvas, a, trMap.get(a.id), b, trMap.get(b.id), conn, timeSec, proj.is3D);
        }

        // 5. Selection Gizmo (Screen-Space Invariant across 0.001x - 50,000x!)
        if (!isExport && selectedId != null && elMap.containsKey(selectedId)) {
            drawSelectionBox(canvas, elMap.get(selectedId), trMap.get(selectedId), proj.is3D, dpToBoard);
        }
        canvas.restore();

        // 6. ALL 5 Live Particle Engines + Radial Speed Lines
        if (proj.particleDensity > 0.02f) {
            drawParticles(canvas, width, height, proj.particleType, proj.particleDensity, timeSec);
        }
        if (proj.speedLinesStrength > 0.02f) {
            DetectiveV7Elements.drawRadialSpeedLines(canvas, width, height, proj.speedLinesStrength, proj.speedLinesColor, timeSec);
        }

        // 7. Light Leak & Chromatic Aberration Edge Fringe
        if (proj.lightLeak > 0.02f) drawLightLeak(canvas, width, height, proj.lightLeak, timeSec);
        if (proj.chromaticAberration > 0.02f) drawChromaticEdge(canvas, width, height, proj.chromaticAberration);

        // 8. Scanlines & Film Grain
        if (proj.scanlines > 0.02f) drawScanlines(canvas, width, height, proj.scanlines);
        if (proj.filmGrain && proj.filmGrainStrength > 0.01f && grainShader != null) {
            paint.reset();
            paint.setShader(grainShader);
            paint.setAlpha(Math.min(255, Math.round(proj.filmGrainStrength * 255)));
            canvas.save();
            canvas.translate((timeSec * 317f) % 96f, (timeSec * 211f) % 96f);
            canvas.drawRect(-96, -96, width + 96, height + 96, paint);
            canvas.restore();
            paint.setShader(null);
        }

        // 9. Cinematic Vignette
        if (proj.vignetteStrength > 0.02f && !"transparent".equals(proj.boardStyle)) {
            int edgeAlpha = Math.max(0, Math.min(235, Math.round(proj.vignetteStrength * 235)));
            paint.reset(); paint.setAntiAlias(true);
            paint.setShader(new RadialGradient(
                    width * 0.5f, height * 0.5f, Math.max(width, height) * 0.72f,
                    new int[]{0x00000000, (edgeAlpha / 3) << 24, edgeAlpha << 24},
                    new float[]{0.32f, 0.70f, 1.0f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, width, height, paint);
            paint.setShader(null);
        }

        if (gradeSave >= 0) canvas.restoreToCount(gradeSave);

        // 10. Cinema Letterbox (2.39 / 2.0 / 1.85)
        if (proj.letterbox != null && !"0".equals(proj.letterbox)) {
            drawLetterbox(canvas, width, height, proj.letterbox);
        }

        // 11. Live CCTV HUD Overlay
        if (proj.cctvHud) drawCctvHud(canvas, width, height, timeSec, proj.title);

        // 12. Rule-of-thirds guides
        if (!isExport && showGuides) {
            linePaint.reset(); linePaint.setColor(0x40FFFFFF); linePaint.setStrokeWidth(1.5f);
            canvas.drawLine(width / 3f, 0, width / 3f, height, linePaint);
            canvas.drawLine(width * 2f / 3f, 0, width * 2f / 3f, height, linePaint);
            canvas.drawLine(0, height / 3f, width, height / 3f, linePaint);
            canvas.drawLine(0, height * 2f / 3f, width, height * 2f / 3f, linePaint);
        }
    }

    // =========================================================================
    // ALL 31 BOARD SURFACES (1:1 PARITY WITH studio.html #b_surf!)
    // =========================================================================
    private void drawBoardBackground(Canvas canvas, int w, int h, String style, float timeSec, boolean isExport) {
        paint.reset(); paint.setAntiAlias(true);
        float maxR = Math.max(w, h) * 0.74f;
        String s = style == null ? "cork" : style;

        if ("transparent".equals(s)) {
            if (isExport) { canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR); return; }
            int sz = Math.max(16, Math.min(w, h) / 24);
            for (int y = 0; y < h; y += sz) {
                for (int x = 0; x < w; x += sz) {
                    paint.setColor((((x / sz) + (y / sz)) % 2 == 0) ? 0xFF2B2F3A : 0xFF1C2028);
                    canvas.drawRect(x, y, x + sz, y + sz, paint);
                }
            }
            return;
        }
        if ("chroma".equals(s)) { canvas.drawColor(0xFF00B140); return; }

        switch (s) {
            case "dark_grid":
            case "noir":
            case "slate":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.48f, maxR, 0xFF232833, 0xFF0C0E14, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "blueprint":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, maxR, 0xFF103A68, 0xFF07162B, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "felt":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFF213C30, 0xFF0C1A14, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "chalkboard":
            case "exp_chalkboard":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, maxR, 0xFF223A2E, 0xFF0E1A14, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "whiteboard":
            case "exp_whiteboard":
            case "cleanWhiteboard":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFFFFFFFF, 0xFFE8EDF3, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "whiteboardGrid":
            case "whiteboardMath":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, maxR, 0xFFFDFBF6, 0xFFECE6D9, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                linePaint.reset(); linePaint.setColor("whiteboardMath".equals(s) ? 0x332563EB : 0x221E293B); linePaint.setStrokeWidth(1.2f);
                for (float x = 0; x < w; x += 36) canvas.drawLine(x, 0, x, h, linePaint);
                for (float y = 0; y < h; y += 36) canvas.drawLine(0, y, w, y, linePaint);
                break;
            case "editorialPaper":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, maxR, 0xFFF6F1E4, 0xFFE2D8C2, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "notebookGrid":
                canvas.drawColor(0xFFFAF8F2);
                linePaint.reset(); linePaint.setColor(0x283B82F6); linePaint.setStrokeWidth(1.2f);
                for (float x = 0; x < w; x += 30) canvas.drawLine(x, 0, x, h, linePaint);
                for (float y = 0; y < h; y += 30) canvas.drawLine(0, y, w, y, linePaint);
                linePaint.setColor(0x66EF4444); linePaint.setStrokeWidth(2f);
                canvas.drawLine(w * 0.09f, 0, w * 0.09f, h, linePaint);
                paint.setColor(0xFFCBD5E1);
                for (float y = 55; y < h; y += 90) canvas.drawCircle(w * 0.042f, y, 10f, paint);
                break;
            case "cyberLab":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFF0A1E38, 0xFF030712, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                linePaint.reset(); linePaint.setColor(0x2238BDF8); linePaint.setStrokeWidth(1f);
                for (float x = 0; x < w; x += 48) canvas.drawLine(x, 0, x, h, linePaint);
                for (float y = 0; y < h; y += 48) canvas.drawLine(0, y, w, y, linePaint);
                break;
            case "exp_paper":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFFFBF7EE, 0xFFEBE2D0, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "exp_notebook":
                canvas.drawColor(0xFFFAF8F2);
                linePaint.reset(); linePaint.setColor(0x443B82F6); linePaint.setStrokeWidth(1.5f);
                for (float y = 36; y < h; y += 34) canvas.drawLine(0, y, w, y, linePaint);
                linePaint.setColor(0x77EF4444); linePaint.setStrokeWidth(2.2f);
                canvas.drawLine(w * 0.11f, 0, w * 0.11f, h, linePaint);
                break;
            case "exp_graph":
                canvas.drawColor(0xFFF4F8FB);
                linePaint.reset(); linePaint.setColor(0x302563EB); linePaint.setStrokeWidth(1f);
                for (float x = 0; x < w; x += 26) canvas.drawLine(x, 0, x, h, linePaint);
                for (float y = 0; y < h; y += 26) canvas.drawLine(0, y, w, y, linePaint);
                linePaint.setColor(0x552563EB); linePaint.setStrokeWidth(1.8f);
                for (float x = 0; x < w; x += 130) canvas.drawLine(x, 0, x, h, linePaint);
                for (float y = 0; y < h; y += 130) canvas.drawLine(0, y, w, y, linePaint);
                break;
            case "exp_dotgrid":
                canvas.drawColor(0xFFF6F5F0);
                paint.setColor(0x5564748B);
                for (float y = 20; y < h; y += 28) for (float x = 20; x < w; x += 28) canvas.drawCircle(x, y, 1.8f, paint);
                break;
            case "editorial":
            case "exp_newsprint":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, maxR, 0xFFF2ECE0, 0xFFDDD3BF, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "parchment":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFFE3D2AF, 0xFFB0986E, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "kraft":
            case "exp_kraft":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFFC09665, 0xFF7D5A37, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
            case "aurora":
            case "live_aurora":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.4f, maxR, 0xFF0E293B, 0xFF050B16, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                for (int i = 0; i < 3; i++) {
                    float cx = w * (0.25f + i * 0.25f + (float) Math.sin(timeSec * 0.4f + i) * 0.12f);
                    float cy = h * (0.35f + (float) Math.cos(timeSec * 0.35f + i * 1.7f) * 0.15f);
                    int col = i == 0 ? 0x4800E676 : (i == 1 ? 0x4400B0FF : 0x40A855F7);
                    paint.setShader(new RadialGradient(cx, cy, maxR * 0.52f, col, 0x00000000, Shader.TileMode.CLAMP));
                    canvas.drawRect(0, 0, w, h, paint);
                }
                break;
            case "embers":
            case "live_embers":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.8f, maxR, 0xFF471207, 0xFF0B0506, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
                for (int i = 0; i < 32; i++) {
                    float ex = ((i * 73f + (float) Math.sin(timeSec * 1.1f + i) * 34f) % Math.max(1, w));
                    if (ex < 0) ex += w;
                    float ey = h - ((i * 53f + timeSec * (45f + (i % 4) * 18f)) % Math.max(1, h));
                    paint.setColor(i % 2 == 0 ? 0xCCFF7043 : 0xCCFFD54F);
                    canvas.drawCircle(ex, ey, 2.2f + (i % 4) * 1.4f, paint);
                }
                break;
            case "live_matrix":
                canvas.drawColor(0xFF030B06);
                textPaint.reset(); textPaint.setAntiAlias(true);
                textPaint.setTypeface(Typeface.MONOSPACE); textPaint.setTextSize(Math.max(12f, w / 68f));
                String chars = "01AF9X7K2M8Z";
                int cols = 28;
                for (int i = 0; i < cols; i++) {
                    float x = (i + 0.5f) * (w / (float) cols);
                    float yHead = ((i * 97f + timeSec * (110f + (i % 5) * 32f)) % (h + 160)) - 80;
                    for (int k = 0; k < 7; k++) {
                        int a = Math.max(20, 210 - k * 30);
                        textPaint.setColor(k == 0 ? 0xFFE6FFFA : ((a << 24) | 0x22C55E));
                        char ch = chars.charAt((i * 7 + k + (int) (timeSec * 6f)) % chars.length());
                        canvas.drawText(String.valueOf(ch), x, yHead - k * 22f, textPaint);
                    }
                }
                break;
            case "live_cosmos":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.45f, maxR, 0xFF17133B, 0xFF04040C, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
                for (int i = 0; i < 48; i++) {
                    float sx = ((i * 193) % Math.max(1, w));
                    float sy = ((i * 127) % Math.max(1, h));
                    float tw = 0.4f + 0.6f * (float) Math.abs(Math.sin(timeSec * 1.6f + i));
                    paint.setColor(Color.argb(Math.round(tw * 220), 220, 235, 255));
                    canvas.drawCircle(sx, sy, 1.2f + (i % 3) * 1.1f, paint);
                }
                // Shooting comet
                float cx = ((timeSec * 220f) % (w + 300)) - 150;
                float cy = h * 0.22f + cx * 0.18f;
                linePaint.reset(); linePaint.setStrokeWidth(3f); linePaint.setColor(0xAA93C5FD);
                canvas.drawLine(cx - 85, cy - 16, cx, cy, linePaint);
                break;
            case "live_ocean":
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.2f, maxR, 0xFF0E4D64, 0xFF041421, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
                for (int i = 0; i < 6; i++) {
                    float ox = w * (0.12f + i * 0.16f + (float) Math.sin(timeSec * 0.7f + i) * 0.06f);
                    float oy = h * (0.35f + (float) Math.cos(timeSec * 0.55f + i * 1.4f) * 0.18f);
                    paint.setShader(new RadialGradient(ox, oy, maxR * 0.28f, 0x3538BDF8, 0x00000000, Shader.TileMode.CLAMP));
                    canvas.drawRect(0, 0, w, h, paint);
                }
                break;
            case "birthday":
            case "bday_gold":
            case "bday_pastel":
            case "bday_neon":
            case "bday_floral":
            case "bday_fiesta":
            case "bday_sprinkles":
            case "bday_carnival":
            case "bday_fireworks":
            case "bday_rainbow":
            case "bday_disco":
                drawCelebrationSurface(canvas, w, h, s, maxR, timeSec);
                break;
            case "studio_black":
                canvas.drawColor(0xFF05070B);
                break;
            default:
                paint.setShader(corkShader);
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, maxR, 0x38FFD9A0, 0x99241308, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                break;
        }
        paint.setShader(null);
    }

    private void drawCelebrationSurface(Canvas canvas, int w, int h, String s, float maxR, float timeSec) {
        int c1 = 0xFF4B1239, c2 = 0xFF16071A;
        int[] pal = {0x99FF6F61, 0x99FFD54F, 0x994CC2FF, 0x99E040FB};
        boolean balloons = false, fireworks = false;
        switch (s) {
            case "bday_gold": c1 = 0xFF2B200B; c2 = 0xFF0B0906; pal = new int[]{0x88FFD54F, 0x77FFB300, 0x66FFF8E1}; break;
            case "bday_pastel": c1 = 0xFFFCE4EC; c2 = 0xFFD9ECFF; pal = new int[]{0x88F48FB1, 0x7781D4FA, 0x77CE93D8}; break;
            case "bday_neon": c1 = 0xFF2B0B4E; c2 = 0xFF080417; pal = new int[]{0x88FF2E93, 0x7700E5FF, 0x77AA00FF}; break;
            case "bday_floral": c1 = 0xFF421C29; c2 = 0xFF1A0B12; pal = new int[]{0x77F8BBD0, 0x77FFAB91, 0x77FFD54F}; break;
            case "bday_fiesta": c1 = 0xFF3A1242; c2 = 0xFF100A24; balloons = true; break;
            case "bday_sprinkles": c1 = 0xFFFFF1F2; c2 = 0xFFE0F2FE; balloons = true; pal = new int[]{0xBBF43F5E, 0xBBF59E0B, 0xBB3B82F6, 0xBB10B981}; break;
            case "bday_carnival": c1 = 0xFF3E1420; c2 = 0xFF0F172A; balloons = true; break;
            case "bday_fireworks": c1 = 0xFF0F172A; c2 = 0xFF030712; fireworks = true; balloons = true; break;
            case "bday_rainbow": c1 = 0xFF3B0764; c2 = 0xFF0C4A6E; balloons = true; pal = new int[]{0xAAEF4444, 0xAAF59E0B, 0xAA22C55E, 0xAA38BDF8, 0xAAA855F7}; break;
            case "bday_disco": c1 = 0xFF1E1B4B; c2 = 0xFF09090B; fireworks = true; pal = new int[]{0xAAFDE047, 0xAAF472B6, 0xAA38BDF8, 0xFFFFFFFF}; break;
        }
        paint.setShader(new RadialGradient(w * 0.5f, h * 0.4f, maxR, c1, c2, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        for (int i = 0; i < 16; i++) {
            float phase = i * 1.73f + timeSec * (0.28f + (i % 4) * 0.11f);
            float bx = ((float) Math.sin(phase * 0.6f + i * 2.1f) * 0.46f + 0.5f) * w;
            float by = ((float) Math.cos(phase * 0.45f + i * 1.3f) * 0.44f + 0.5f) * h;
            float br = (16f + (i % 5) * 12f) * (Math.min(w, h) / 720f);
            paint.setColor((pal[i % pal.length] & 0x00FFFFFF) | 0x44000000);
            canvas.drawCircle(bx, by, br, paint);
        }
        if (balloons) {
            for (int i = 0; i < 9; i++) {
                float bx = ((i * 157f + (float) Math.sin(timeSec + i) * 28f) % Math.max(1, w));
                if (bx < 0) bx += w;
                float by = h + 60 - ((i * 93f + timeSec * (44f + (i % 3) * 14f)) % (h + 140));
                paint.setColor(pal[i % pal.length]);
                canvas.drawOval(new RectF(bx - 18, by - 24, bx + 18, by + 24), paint);
                linePaint.reset(); linePaint.setColor(0x77FFFFFF); linePaint.setStrokeWidth(1.4f);
                canvas.drawLine(bx, by + 24, bx + (float) Math.sin(timeSec * 3f + i) * 8f, by + 56, linePaint);
            }
        }
        if (fireworks) {
            for (int f = 0; f < 3; f++) {
                float cyc = (timeSec * 0.7f + f * 0.37f) % 1f;
                float fx = w * (0.22f + f * 0.28f);
                float fy = h * (0.25f + (f % 2) * 0.22f);
                float rad = cyc * Math.min(w, h) * 0.24f;
                int a = Math.round((1f - cyc) * 220);
                paint.setColor((a << 24) | (pal[f % pal.length] & 0x00FFFFFF));
                for (int r = 0; r < 14; r++) {
                    double ang = (r / 14.0) * Math.PI * 2.0;
                    canvas.drawCircle(fx + (float) Math.cos(ang) * rad, fy + (float) Math.sin(ang) * rad, 3.2f, paint);
                }
            }
        }
        for (int i = 0; i < 24; i++) {
            float cx = ((i * 97 + Math.round(timeSec * 22f * (i % 3 + 1))) % Math.max(1, w));
            float cy = ((i * 61 + Math.round(timeSec * 38f * (i % 2 + 1))) % Math.max(1, h));
            paint.setColor((pal[i % pal.length] & 0x00FFFFFF) | 0xAA000000);
            canvas.save(); canvas.translate(cx, cy); canvas.rotate(i * 35f + timeSec * 45f);
            canvas.drawRoundRect(-7f, -2.5f, 7f, 2.5f, 2f, 2f, paint);
            canvas.restore();
        }
    }

    private void drawWorldGrid(Canvas canvas, String style, float alpha, ProjectModel.CameraState cam, float effScale) {
        linePaint.reset(); linePaint.setAntiAlias(true);
        boolean lightBoard = "whiteboard".equals(style) || "exp_whiteboard".equals(style)
                || "cleanWhiteboard".equals(style) || "whiteboardGrid".equals(style) || "whiteboardMath".equals(style)
                || "editorialPaper".equals(style) || "notebookGrid".equals(style)
                || "editorial".equals(style) || "exp_newsprint".equals(style) || "exp_paper".equals(style)
                || "exp_notebook".equals(style) || "exp_graph".equals(style) || "exp_dotgrid".equals(style)
                || "parchment".equals(style) || "bday_pastel".equals(style) || "bday_sprinkles".equals(style);
        int a = Math.max(4, Math.min(180, Math.round(alpha * (lightBoard ? 95 : 180))));
        int rgb = lightBoard ? 0x1E293B : ("cork".equals(style) ? 0x000000 : ("blueprint".equals(style) ? 0x81D4FA : 0x7CA8FF));
        linePaint.setColor((a << 24) | rgb);
        // Infinite-zoom adaptive grid: spacing jumps by powers of 10 so it never vanishes or explodes at any zoom
        float sc = Math.max(1e-5f, effScale);
        double mag = Math.pow(10.0, Math.floor(Math.log10(110.0 / sc)));
        float step = (float) Math.max(0.0005, mag);
        float cx = Math.round(cam.posX / step) * step, cy = Math.round(cam.posY / step) * step;
        linePaint.setStrokeWidth(1.0f / sc);
        int n = 24;
        for (int i = -n; i <= n; i++) {
            float x = cx + i * step, y = cy + i * step;
            canvas.drawLine(x, cy - n * step, x, cy + n * step, linePaint);
            canvas.drawLine(cx - n * step, y, cx + n * step, y, linePaint);
        }
    }

    private void draw3DReferenceGrid(Canvas canvas, float dpToBoard) {
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStrokeWidth(1.3f * dpToBoard);
        linePaint.setColor(0x55E5383B); canvas.drawLine(-1200, 0, 1200, 0, linePaint);
        linePaint.setColor(0x5522C55E); canvas.drawLine(0, -800, 0, 800, linePaint);
        linePaint.setColor(0x444CC2FF); linePaint.setStyle(Paint.Style.STROKE);
        canvas.drawCircle(0, 0, 320, linePaint);
        canvas.drawCircle(0, 0, 640, linePaint);
    }

    private void drawMotionPath(Canvas canvas, ProjectModel.BoardElement el, float dpToBoard) {
        Path path = new Path();
        for (int i = 0; i < el.keyframes.size(); i++) {
            ProjectModel.ElementKeyframe k = el.keyframes.get(i);
            if (i == 0) path.moveTo(k.x, k.y); else path.lineTo(k.x, k.y);
        }
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(1.8f * dpToBoard); linePaint.setColor(0xCCFFD54F);
        linePaint.setPathEffect(new DashPathEffect(new float[]{7f * dpToBoard, 5f * dpToBoard}, 0));
        canvas.drawPath(path, linePaint);
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFFFFD54F);
        float nodeR = 4.2f * dpToBoard;
        for (ProjectModel.ElementKeyframe k : el.keyframes) canvas.drawCircle(k.x, k.y, nodeR, paint);
    }

    // =========================================================================
    // ELEMENT RENDERING (ALL 24 TYPES + LUTs + BLEND + 12 PINS/TAPES!)
    // =========================================================================
    // Detective Board V7 3D Depth Optics: Near-Camera Blur/Fade, Sharp Focus Window, Far Fade/Blur + Rack-Focus DOF
    private void drawElement(Canvas canvas, ProjectModel.BoardElement el, float[] trIn, ProjectModel.CameraState cam,
                             float dofStrength, float timeSec, boolean isExport, boolean is3D, float shadowDepth) {
        float[] tr = trIn.clone();
        float alphaMul = 1f, blur = Math.max(0f, el.blur);
        if (is3D) {
            float dist = cam.depthZ - tr[2];
            float nb = Math.max(0f, cam.nearBlur);
            float fr = Math.max(nb + 10f, Math.max(10f, cam.focusRange));
            float fd = Math.max(0f, cam.fadeRange);
            if (dist <= 14f) return; // Behind / inside the camera lens -> culled during fly-through (HTML nearClip=14)
            if (nb > 0f && dist < nb) {
                float t = Math.max(0f, (dist - 14f) / Math.max(1f, nb - 14f));
                alphaMul *= t;
                blur += (1f - t) * Math.min(40f, nb * 0.22f);
            }
            if (dist > fr) {
                float beyond = dist - fr;
                if (fd <= 1f) return;
                float u = Math.min(1f, beyond / fd);
                alphaMul *= (1f - u);
                blur += u * 14f;
            }
            if (dofStrength > 0.02f) {
                float focusPlane = (nb + fr) * 0.5f;
                blur += dofStrength * Math.min(22f, Math.abs(dist - focusPlane) / 38f);
            }
        }
        tr[5] = tr[5] * alphaMul;
        if (tr[5] <= 0.01f) return;
        if (blur > 1.3f) {
            blur = Math.min(blur, 48f);
            float diag = blur * 0.707f;
            float[][] taps = {{0, 0}, {blur, 0}, {-blur, 0}, {0, blur}, {0, -blur}, {diag, diag}, {-diag, -diag}};
            float[] weights = {0.34f, 0.14f, 0.14f, 0.14f, 0.14f, 0.12f, 0.12f};
            float baseOp = tr[5];
            for (int k = 0; k < taps.length; k++) {
                tr[5] = baseOp * weights[k];
                canvas.save();
                canvas.translate(taps[k][0], taps[k][1]);
                drawElementCore(canvas, el, tr, timeSec, isExport, is3D, shadowDepth);
                canvas.restore();
            }
            return;
        }
        drawElementCore(canvas, el, tr, timeSec, isExport, is3D, shadowDepth);
    }

    private boolean isMediaCardType(String t) {
        return "polaroid".equals(t) || "photo".equals(t) || "image".equals(t) || "video".equals(t) || "suspect".equals(t);
    }

    private void drawElementCore(Canvas canvas, ProjectModel.BoardElement el, float[] tr, float timeSec,
                             boolean isExport, boolean is3D, float shadowDepth) {
        float x = tr[0], y = tr[1], z = tr[2], rot = tr[3], sc = tr[4], op = tr[5];
        float tx = tr[6], ty = tr[7], wipeR = tr[8], wipeD = tr[9];
        if (op <= 0.01f || sc <= 0.01f) return;

        int saveCount = canvas.save();
        float zScale = is3D ? Math.max(0.4f, 1f + (z / 800f)) : 1f;
        canvas.translate(x, y);
        if (is3D && (Math.abs(tx) > 0.1f || Math.abs(ty) > 0.1f)) {
            elCam3d.save();
            elCam3d.rotateX(tx);
            elCam3d.rotateY(ty);
            elCam3d.getMatrix(elTiltMatrix);
            elCam3d.restore();
            canvas.concat(elTiltMatrix);
        }
        canvas.rotate(rot);
        if (Math.abs(el.skewX) > 0.01f) canvas.skew((float) Math.tan(Math.toRadians(el.skewX)), 0f);
        canvas.scale(sc * zScale, sc * zScale);

        float hw = el.width * 0.5f, hh = el.height * 0.5f;
        RectF rect = new RectF(-hw, -hh, hw, hh);

        // Apply Wipe Clip for wipeRight / wipeDown / wipeOut
        if (wipeR < 0.995f || wipeD < 0.995f) {
            canvas.clipRect(-hw - 20, -hh - 20, -hw + (el.width + 40) * wipeR, -hh + (el.height + 40) * wipeD);
        }

        // Per-element Opacity + Brightness / Contrast / Saturation + Blend Mode layer
        // (Media card LUTs are applied strictly to the photo/video inside drawBitmapFit so frames/pins stay crisp!)
        boolean applyLutOnLayer = !isMediaCardType(el.type) && el.lut != null && !"none".equals(el.lut);
        boolean needsLayer = op < 0.99f || applyLutOnLayer || Math.abs(el.brightness - 1f) > 0.02f
                || Math.abs(el.contrast - 1f) > 0.02f || Math.abs(el.saturation - 1f) > 0.02f
                || (el.blendMode != null && !"normal".equals(el.blendMode) && !"source-over".equals(el.blendMode));
        if (needsLayer) {
            Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            lp.setAlpha(Math.round(op * 255));
            ColorMatrix cm = buildElementColorMatrix(el, applyLutOnLayer);
            if (cm != null) lp.setColorFilter(new ColorMatrixColorFilter(cm));
            PorterDuff.Mode pm = mapBlendMode(el.blendMode);
            if (pm != null) lp.setXfermode(new PorterDuffXfermode(pm));
            float padX = Math.max(90f, el.glowBlur + 40f);
            float padBot = Math.max(90f, el.height * 0.85f);
            canvas.saveLayer(-hw - padX, -hh - padX, hw + padX, hh + padBot, lp);
        }

        // Element Glow Aura
        if (el.glowBlur > 0.5f) {
            paint.reset(); paint.setAntiAlias(true);
            paint.setColor((el.glowColor & 0x00FFFFFF) | 0x44000000);
            float g = Math.min(28f, el.glowBlur);
            canvas.drawRoundRect(new RectF(-hw - g, -hh - g, hw + g, hh + g), 14, 14, paint);
        }

        boolean hasCardShadow = !"marker_circle".equals(el.type) && !"marker".equals(el.type)
                && !"stamp".equals(el.type) && !"highlighter".equals(el.type)
                && !"arrow".equals(el.type) && !"connector".equals(el.type)
                && !"text".equals(el.type) && !"shape3d".equals(el.type)
                && !"doodle".equals(el.type) && !"sketch".equals(el.type)
                && !"timelineRail".equals(el.type) && !"dnaHelix".equals(el.type)
                && !"hudCallout".equals(el.type);
        if (hasCardShadow && shadowDepth > 0.02f) {
            paint.reset(); paint.setAntiAlias(true);
            paint.setColor((Math.min(180, Math.round(shadowDepth * 145)) << 24));
            float shOff = (8f + Math.max(0f, z * 0.08f)) * shadowDepth;
            canvas.drawRoundRect(new RectF(-hw + shOff, -hh + shOff + 4, hw + shOff, hh + shOff + 4), 6, 6, paint);
        }

        switch (el.type) {
            case "photo":
            case "polaroid": drawPolaroid(canvas, rect, el, timeSec, isExport); break;
            case "suspect": drawSuspectCard(canvas, rect, el, timeSec, isExport); break;
            case "sticky": drawSticky(canvas, rect, el); break;
            case "dossier": drawDossier(canvas, rect, el); break;
            case "wiretap":
            case "audio_card": drawAudioCard(canvas, rect, el, timeSec); break;
            case "map":
            case "radar": drawRadarCard(canvas, rect, el, timeSec); break;
            case "marker":
            case "marker_circle": DetectiveV7Elements.drawEditorialMarker(canvas, rect, el, timeSec, isExport); break;
            case "stamp": drawStamp(canvas, rect, el); break;
            case "highlighter": drawHighlighter(canvas, rect, el, timeSec, isExport); break;
            case "newspaper": drawNewspaper(canvas, rect, el); break;
            case "arrow":
            case "connector": drawSmartConnector(canvas, rect, el, timeSec); break;
            case "image": drawImageCard(canvas, rect, el, timeSec, isExport); break;
            case "video": drawVideoCard(canvas, rect, el, timeSec, isExport); break;
            case "shape3d": Mesh3DRenderer.draw(canvas, rect, el, timeSec); break;
            case "odometer": DetectiveV7Elements.drawOdometer(canvas, rect, el, timeSec); break;
            case "timelineRail": DetectiveV7Elements.drawTimelineRail(canvas, rect, el, timeSec); break;
            case "doodle": DetectiveV7Elements.drawDoodle(canvas, rect, el, timeSec); break;
            case "exhibitCase": DetectiveV7Elements.drawExhibitCase(canvas, rect, el, timeSec); break;
            case "infoCard": DetectiveV7Elements.drawInfoCard(canvas, rect, el, timeSec); break;
            case "sketch": DetectiveV7Elements.drawSketch(canvas, rect, el, timeSec); break;
            case "dnaHelix": DetectiveV7Elements.drawDnaHelix(canvas, rect, el, timeSec); break;
            case "hudCallout": DetectiveV7Elements.drawHudCallout(canvas, rect, el, timeSec); break;
            case "waveChart": DetectiveV7Elements.drawWaveChart(canvas, rect, el, timeSec); break;
            case "journalCard": DetectiveV7Elements.drawJournalCard(canvas, rect, el, timeSec); break;
            default: drawKineticText(canvas, rect, el, timeSec, isExport); break;
        }
        // Optional Top Label Sticker (Detective Board V7 #i_toplbl + auto-contrast #i_toplblbg)
        if (el.topLabel != null && !el.topLabel.trim().isEmpty()) {
            String lbl = el.topLabel.trim().toUpperCase(Locale.US);
            int bgCol = el.topLabelBg != 0 ? el.topLabelBg : 0xFF18181B;
            double lum = 0.299 * Color.red(bgCol) + 0.587 * Color.green(bgCol) + 0.114 * Color.blue(bgCol);
            int fgCol = lum < 150.0 ? Color.WHITE : 0xFF111827;
            canvas.save();
            canvas.translate(0f, -hh - 14f);
            canvas.rotate(-2.4f);
            textPaint.reset(); textPaint.setAntiAlias(true);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(11.5f);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = Math.min(el.width * 0.9f, textPaint.measureText(lbl) + 22f);
            paint.reset(); paint.setAntiAlias(true);
            paint.setColor(0x44000000);
            canvas.drawRoundRect(new RectF(-tw * 0.5f + 2f, -11f + 3f, tw * 0.5f + 2f, 11f + 3f), 4f, 4f, paint);
            paint.setColor(bgCol);
            canvas.drawRoundRect(new RectF(-tw * 0.5f, -11f, tw * 0.5f, 11f), 4f, 4f, paint);
            textPaint.setColor(fgCol);
            canvas.drawText(lbl, 0f, 4f, textPaint);
            canvas.restore();
        }
        canvas.restoreToCount(saveCount);
    }

    // =========================================================================
    // ALL 12 PIN & TAPE ATTACHMENT STYLES (1:1 PARITY WITH studio.html #i_pin!)
    // =========================================================================
    private void drawAttachment(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        String ps = el.pinStyle != null ? el.pinStyle : "pushpin";
        if ("none".equals(ps)) return;
        int pinCol = el.accentColor != 0 ? el.accentColor : 0xFFE53935;
        switch (ps) {
            case "pushpin":
                drawPushPin(canvas, r.centerX(), r.top + 10, pinCol);
                break;
            case "tape":
                drawTapeStrip(canvas, r.centerX(), r.top + 2, 74, 18, -3f, 0xB8E8DEC0, 0);
                break;
            case "tapeCorners":
                drawTapeStrip(canvas, r.left + 16, r.top + 10, 56, 15, -36f, 0xB8E8DEC0, 0);
                drawTapeStrip(canvas, r.right - 16, r.top + 10, 56, 15, 36f, 0xB8E8DEC0, 0);
                break;
            case "tapeFourCorners":
                drawTapeStrip(canvas, r.left + 16, r.top + 10, 52, 14, -36f, 0xB8E8DEC0, 0);
                drawTapeStrip(canvas, r.right - 16, r.top + 10, 52, 14, 36f, 0xB8E8DEC0, 0);
                drawTapeStrip(canvas, r.left + 16, r.bottom - 10, 52, 14, 36f, 0xB8E8DEC0, 0);
                drawTapeStrip(canvas, r.right - 16, r.bottom - 10, 52, 14, -36f, 0xB8E8DEC0, 0);
                break;
            case "tapeDouble":
                drawTapeStrip(canvas, r.left + r.width() * 0.28f, r.top + 2, 54, 15, -6f, 0xB8E8DEC0, 0);
                drawTapeStrip(canvas, r.right - r.width() * 0.28f, r.top + 2, 54, 15, 5f, 0xB8E8DEC0, 0);
                break;
            case "tapeCross":
                drawTapeStrip(canvas, r.centerX(), r.top + 4, 62, 14, -28f, 0xB8E8DEC0, 0);
                drawTapeStrip(canvas, r.centerX(), r.top + 4, 62, 14, 28f, 0xB8E8DEC0, 0);
                break;
            case "tapeClear":
                drawTapeStrip(canvas, r.centerX(), r.top + 2, 74, 18, -2f, 0x48FFFFFF, 0x55FFFFFF);
                break;
            case "tapeDuct":
                drawTapeStrip(canvas, r.centerX(), r.top + 2, 82, 20, -4f, 0xE694A3B8, 0x44FFFFFF);
                break;
            case "tapeCrime":
                drawTapeStrip(canvas, r.centerX(), r.top + 2, 92, 18, -3f, 0xFFFACC15, 0xFF111111);
                break;
            case "tapeRed":
                drawTapeStrip(canvas, r.centerX(), r.top + 2, 82, 17, -2f, 0xE6DC2626, 0x55FFFFFF);
                break;
            case "tapeBlack":
                drawTapeStrip(canvas, r.centerX(), r.top + 2, 82, 18, -3f, 0xEE18181B, 0x33FFFFFF);
                break;
        }
    }

    private void drawTapeStrip(Canvas canvas, float cx, float cy, float w, float h, float deg, int fill, int stripeOrBorder) {
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(deg);
        paint.reset(); paint.setAntiAlias(true); paint.setColor(fill);
        canvas.drawRect(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f, paint);
        if (stripeOrBorder != 0) {
            linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setColor(stripeOrBorder);
            if (fill == 0xFFFACC15) {
                linePaint.setStrokeWidth(4f);
                for (float x = -w * 0.45f; x < w * 0.45f; x += 14f) canvas.drawLine(x, -h * 0.5f, x + 7f, h * 0.5f, linePaint);
            } else {
                linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(1.2f);
                canvas.drawRect(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f, linePaint);
            }
        }
        canvas.restore();
    }

    private void drawPushPin(Canvas canvas, float cx, float cy, int color) {
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor(0x55000000); canvas.drawCircle(cx + 3, cy + 4, 8, paint);
        paint.setColor(color); canvas.drawCircle(cx, cy, 8, paint);
        paint.setColor(0xAAFFFFFF); canvas.drawCircle(cx - 2.5f, cy - 2.5f, 2.8f, paint);
    }

    // =========================================================================
    // UNIFIED MEDIA ENGINE — Photos AND Video Clips inside ANY card + 7 Frame Masks (V7 parity)
    // =========================================================================
    private boolean elementIsVideo(ProjectModel.BoardElement el) {
        return el.mediaIsVideo || "video".equals(el.type);
    }

    private float videoLocalSec(ProjectModel.BoardElement el, float timeSec) {
        float elapsed = Math.max(0f, timeSec - el.startSec);
        float full = el.mediaSourceDur > 0.05f ? el.mediaSourceDur : 0f;
        float outPt = el.mediaTrimEnd > el.mediaTrimStart + 0.05f ? el.mediaTrimEnd : full;
        float span = outPt > 0f ? Math.max(0.1f, outPt - el.mediaTrimStart) : 0f;
        if (span > 0f) {
            elapsed = el.videoLoop ? (elapsed % span) : Math.min(elapsed, span - 0.04f);
        }
        return el.mediaTrimStart + elapsed;
    }

    private Bitmap resolveMedia(ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        if (el.mediaUri == null || el.mediaUri.isEmpty()) return null;
        if (elementIsVideo(el)) return getVideoFrame(el, videoLocalSec(el, timeSec), isExport);
        return loadBitmapSafe(el.mediaUri);
    }

    private void drawMediaInBox(Canvas canvas, ProjectModel.BoardElement el, RectF box, float timeSec, boolean isExport) {
        Bitmap bmp = resolveMedia(el, timeSec, isExport);
        if (bmp != null && !bmp.isRecycled()) {
            canvas.save();
            canvas.clipRect(box);
            drawBitmapFit(canvas, bmp, box, el);
            canvas.restore();
            return;
        }
        boolean vid = elementIsVideo(el);
        paint.reset(); paint.setAntiAlias(true);
        paint.setShader(new LinearGradient(box.left, box.top, box.left, box.bottom, 0xFFD6CFC2, 0xFF8C8373, Shader.TileMode.CLAMP));
        canvas.drawRect(box, paint); paint.setShader(null);
        paint.setColor(0x3D18181B);
        Path hill = new Path();
        hill.moveTo(box.left, box.top + box.height() * 0.72f);
        hill.quadTo(box.left + box.width() * 0.28f, box.top + box.height() * 0.56f, box.left + box.width() * 0.55f, box.top + box.height() * 0.68f);
        hill.quadTo(box.left + box.width() * 0.82f, box.top + box.height() * 0.52f, box.right, box.top + box.height() * 0.66f);
        hill.lineTo(box.right, box.bottom); hill.lineTo(box.left, box.bottom); hill.close();
        canvas.drawPath(hill, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setColor(0xB8111827);
        textPaint.setTextSize(Math.max(12f, Math.min(24f, box.width() * 0.068f)));
        canvas.drawText(vid ? "UPLOAD VIDEO CLIP" : "UPLOAD PHOTO", box.centerX(), box.centerY(), textPaint);
    }

    private Path tornPaperPath(RectF r, int seed, float amp) {
        java.util.Random rnd = new java.util.Random(seed * 7919L + 13);
        Path p = new Path();
        float step = Math.max(10f, Math.min(r.width(), r.height()) / 11f);
        p.moveTo(r.left, r.top + rnd.nextFloat() * amp);
        for (float x = r.left + step; x < r.right; x += step) p.lineTo(x, r.top + rnd.nextFloat() * amp);
        p.lineTo(r.right, r.top + rnd.nextFloat() * amp);
        for (float y = r.top + step; y < r.bottom; y += step) p.lineTo(r.right - rnd.nextFloat() * amp, y);
        p.lineTo(r.right - rnd.nextFloat() * amp, r.bottom);
        for (float x = r.right - step; x > r.left; x -= step) p.lineTo(x, r.bottom - rnd.nextFloat() * amp);
        p.lineTo(r.left, r.bottom - rnd.nextFloat() * amp);
        for (float y = r.bottom - step; y > r.top; y -= step) p.lineTo(r.left + rnd.nextFloat() * amp, y);
        p.close();
        return p;
    }

    private Path thoughtCloudPath(RectF r, float inset) {
        float cx = r.centerX(), cy = r.centerY();
        float rx = r.width() * 0.5f - inset, ry = r.height() * 0.5f - inset;
        int bumps = 16;
        Path p = new Path();
        for (int i = 0; i <= bumps; i++) {
            double a0 = (i / (double) bumps) * Math.PI * 2.0;
            double a1 = ((i + 0.5) / bumps) * Math.PI * 2.0;
            float px = cx + (float) Math.cos(a0) * rx * 0.92f, py = cy + (float) Math.sin(a0) * ry * 0.92f;
            float qx = cx + (float) Math.cos(a1) * rx * 1.08f, qy = cy + (float) Math.sin(a1) * ry * 1.08f;
            if (i == 0) p.moveTo(px, py);
            else p.quadTo(qx, qy, px, py);
        }
        p.close();
        return p;
    }

    /** Returns true if a non-default frame was drawn (all 7 V7 media frame masks, border width + top tape label). */
    private boolean drawFramedMedia(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        String fs = el.frameStyle != null ? el.frameStyle : "default";
        if ("default".equals(fs)) return false;
        float bPad = Math.max(3f, el.frameBorderW);
        int fill = el.cardColor != 0 ? el.cardColor : 0xFFF7F5EF;
        int seed = el.id.hashCode();

        switch (fs) {
            case "tornPaper":
            case "tornTaped": {
                Path outer = tornPaperPath(r, seed, Math.max(4f, Math.min(9f, bPad * 0.52f)));
                paint.reset(); paint.setAntiAlias(true);
                paint.setColor(0x33000000);
                canvas.save(); canvas.translate(4f, 6f); canvas.drawPath(outer, paint); canvas.restore();
                paint.setColor(fill); canvas.drawPath(outer, paint);
                linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(1.2f); linePaint.setColor(0x48786F64);
                canvas.drawPath(outer, linePaint);
                RectF inner = new RectF(r.left + bPad, r.top + bPad, r.right - bPad, r.bottom - bPad);
                Path innerP = tornPaperPath(inner, seed + 5, Math.max(2.2f, bPad * 0.24f));
                canvas.save(); canvas.clipPath(innerP);
                drawMediaInBox(canvas, el, new RectF(inner.left - 4, inner.top - 4, inner.right + 4, inner.bottom + 4), timeSec, isExport);
                canvas.restore();
                if ("tornTaped".equals(fs)) {
                    float tw = Math.max(46f, Math.min(82f, r.width() * 0.19f)), th = Math.max(16f, Math.min(24f, r.height() * 0.09f));
                    float[][] cs = {{r.left + 6, r.top + 6, -41f}, {r.right - 6, r.top + 6, 41f}, {r.left + 6, r.bottom - 6, 41f}, {r.right - 6, r.bottom - 6, -41f}};
                    for (float[] c : cs) drawTapeStrip(canvas, c[0], c[1], tw, th, c[2], 0xBDEBE2CC, 0x38A89B82);
                }
                break;
            }
            case "roundedCard": {
                float rad = Math.max(8f, Math.min(28f, bPad * 1.4f));
                paint.reset(); paint.setAntiAlias(true); paint.setColor(0x33000000);
                canvas.drawRoundRect(new RectF(r.left + 4, r.top + 6, r.right + 4, r.bottom + 6), rad, rad, paint);
                Path rp = new Path(); rp.addRoundRect(r, rad, rad, Path.Direction.CW);
                canvas.save(); canvas.clipPath(rp);
                paint.setColor(0xFF111827); canvas.drawRect(r, paint);
                drawMediaInBox(canvas, el, r, timeSec, isExport);
                canvas.restore();
                break;
            }
            case "thoughtCloud": {
                Path cloud = thoughtCloudPath(r, 6f);
                paint.reset(); paint.setAntiAlias(true); paint.setColor(0x30000000);
                canvas.save(); canvas.translate(3f, 5f); canvas.drawPath(cloud, paint); canvas.restore();
                paint.setColor(fill); canvas.drawPath(cloud, paint);
                linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(3.2f); linePaint.setColor(0xFF18181B); canvas.drawPath(cloud, linePaint);
                Path inner = thoughtCloudPath(r, Math.max(8f, bPad) + 6f);
                canvas.save(); canvas.clipPath(inner);
                drawMediaInBox(canvas, el, r, timeSec, isExport);
                canvas.restore();
                linePaint.setStrokeWidth(2.2f); canvas.drawPath(inner, linePaint);
                float hw = r.width() * 0.5f, hh = r.height() * 0.5f;
                paint.setColor(fill);
                canvas.drawOval(new RectF(-hw * 0.04f - 13, hh * 1.08f - 9, -hw * 0.04f + 13, hh * 1.08f + 9), paint);
                canvas.drawOval(new RectF(-hw * 0.14f - 8.5f, hh * 1.22f - 6, -hw * 0.14f + 8.5f, hh * 1.22f + 6), paint);
                linePaint.setStrokeWidth(2.4f);
                canvas.drawOval(new RectF(-hw * 0.04f - 13, hh * 1.08f - 9, -hw * 0.04f + 13, hh * 1.08f + 9), linePaint);
                canvas.drawOval(new RectF(-hw * 0.14f - 8.5f, hh * 1.22f - 6, -hw * 0.14f + 8.5f, hh * 1.22f + 6), linePaint);
                linePaint.setPathEffect(new DashPathEffect(new float[]{12, 8}, -(timeSec * 28f)));
                Path tail = new Path(); tail.moveTo(-hw * 0.21f, hh * 1.30f); tail.quadTo(-hw * 0.45f, hh * 1.45f, -hw * 0.72f, hh * 1.62f);
                canvas.drawPath(tail, linePaint); linePaint.setPathEffect(null);
                break;
            }
            case "browserWindow": {
                float barH = Math.max(20f, Math.min(30f, r.height() * 0.12f));
                paint.reset(); paint.setAntiAlias(true); paint.setColor(0x33000000);
                canvas.drawRoundRect(new RectF(r.left + 4, r.top + 6, r.right + 4, r.bottom + 6), 8, 8, paint);
                Path rp = new Path(); rp.addRoundRect(r, 8, 8, Path.Direction.CW);
                canvas.save(); canvas.clipPath(rp);
                paint.setColor(Color.WHITE); canvas.drawRect(r, paint);
                paint.setColor(el.badgeColor != 0 ? el.badgeColor : 0xFF1D4ED8);
                canvas.drawRect(r.left, r.top, r.right, r.top + barH, paint);
                paint.setColor(0xFFEF4444); canvas.drawCircle(r.right - 12, r.top + barH / 2f, 4.5f, paint);
                paint.setColor(0xA6FFFFFF);
                canvas.drawRect(r.left + 10, r.top + barH * 0.34f, r.left + 10 + Math.min(110f, r.width() * 0.45f), r.top + barH * 0.66f, paint);
                drawMediaInBox(canvas, el, new RectF(r.left, r.top + barH, r.right, r.bottom), timeSec, isExport);
                canvas.restore();
                linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(1.5f); linePaint.setColor(0x520F172A);
                canvas.drawRoundRect(r, 8, 8, linePaint);
                break;
            }
            case "circleCutout": {
                float rad = Math.min(r.width(), r.height()) * 0.5f;
                paint.reset(); paint.setAntiAlias(true); paint.setColor(0x33000000);
                canvas.drawCircle(r.centerX() + 4, r.centerY() + 6, rad, paint);
                paint.setColor(fill); canvas.drawCircle(r.centerX(), r.centerY(), rad, paint);
                float innerR = Math.max(10f, rad - Math.max(4f, bPad * 0.6f));
                Path cp = new Path(); cp.addCircle(r.centerX(), r.centerY(), innerR, Path.Direction.CW);
                canvas.save(); canvas.clipPath(cp);
                drawMediaInBox(canvas, el, new RectF(r.centerX() - rad, r.centerY() - rad, r.centerX() + rad, r.centerY() + rad), timeSec, isExport);
                canvas.restore();
                linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(Math.max(3f, bPad * 0.45f));
                linePaint.setColor(el.badgeColor != 0 ? el.badgeColor : 0xFFE11D48);
                canvas.drawCircle(r.centerX(), r.centerY(), rad - 2f, linePaint);
                break;
            }
            default:
                return false;
        }
        drawAttachment(canvas, r, el);
        return true;
    }

    private void drawPolaroid(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        if (drawFramedMedia(canvas, r, el, timeSec, isExport)) return;
        paint.reset(); paint.setAntiAlias(true); paint.setColor(el.cardColor != 0 ? el.cardColor : 0xFFF3EFE6);
        canvas.drawRoundRect(r, 4, 4, paint);
        RectF photo = new RectF(r.left + 14, r.top + 16, r.right - 14, r.bottom - 56);
        Bitmap bmp = resolveMedia(el, timeSec, isExport);
        if (bmp != null && !bmp.isRecycled()) {
            canvas.save(); canvas.clipRect(photo);
            drawBitmapFit(canvas, bmp, photo, el);
            canvas.restore();
        } else {
            paint.setColor(0xFF1A2524); canvas.drawRect(photo, paint);
            paint.setColor(0xFF334945);
            canvas.drawCircle(photo.centerX(), photo.centerY() - 18, Math.min(photo.width(), photo.height()) * 0.22f, paint);
            canvas.drawOval(new RectF(photo.centerX() - 48, photo.centerY() + 14, photo.centerX() + 48, photo.bottom + 26), paint);
        }
        paint.setColor(el.accentColor != 0 ? el.accentColor : 0xFFD32F2F);
        canvas.drawRect(r.left + 14, r.bottom - 62, r.right - 14, r.bottom - 42, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(11.5f); textPaint.setTextAlign(Paint.Align.CENTER);
        String stripTxt = (el.subtitle != null && !el.subtitle.trim().isEmpty()) ? el.subtitle.trim()
                : ((el.body != null && !el.body.trim().isEmpty()) ? el.body.trim() : "EVIDENCE");
        canvas.drawText(stripTxt, r.centerX(), r.bottom - 48, textPaint);
        textPaint.setColor(0xFF222222); textPaint.setTextSize(16);
        canvas.drawText(el.title != null ? el.title : "", r.centerX(), r.bottom - 16, textPaint);
        drawAttachment(canvas, r, el);
    }

    private void drawSuspectCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(el.cardColor != 0 ? el.cardColor : 0xFF131822);
        canvas.drawRoundRect(r, 7, 7, paint);
        linePaint.reset(); linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(2f);
        linePaint.setColor(el.accentColor != 0 ? el.accentColor : 0xFFE5383B);
        canvas.drawRoundRect(r, 7, 7, linePaint);

        // Top classified banner
        paint.setColor(el.badgeColor != 0 ? el.badgeColor : 0xFFE5383B);
        canvas.drawRect(r.left + 10, r.top + 12, r.right - 10, r.top + 34, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(11);
        textPaint.setTextAlign(Paint.Align.CENTER);
        String badge = (el.badgeText != null && !el.badgeText.isEmpty()) ? el.badgeText : "SUSPECT FILE // ACTIVE";
        canvas.drawText(badge, r.centerX(), r.top + 27, textPaint);

        RectF mug = new RectF(r.left + 16, r.top + 44, r.right - 16, r.bottom - 72);
        Bitmap bmp = resolveMedia(el, timeSec, isExport);
        if (bmp != null && !bmp.isRecycled()) {
            canvas.save(); canvas.clipRect(mug);
            drawBitmapFit(canvas, bmp, mug, el);
            canvas.restore();
        } else {
            paint.setColor(0xFF1F2937); canvas.drawRect(mug, paint);
            // Height lines behind silhouette
            linePaint.reset(); linePaint.setColor(0x33FFFFFF); linePaint.setStrokeWidth(1f);
            for (float y = mug.top + 16; y < mug.bottom; y += 22) canvas.drawLine(mug.left, y, mug.right, y, linePaint);
            paint.setColor(0xFF475569);
            canvas.drawCircle(mug.centerX(), mug.centerY() - 16, Math.min(mug.width(), mug.height()) * 0.22f, paint);
            canvas.drawOval(new RectF(mug.centerX() - 46, mug.centerY() + 14, mug.centerX() + 46, mug.bottom + 20), paint);
        }
        textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(Color.WHITE); textPaint.setTextSize(15);
        canvas.drawText(el.title != null ? el.title : "", r.left + 16, r.bottom - 44, textPaint);
        textPaint.setColor(0xFF94A3B8); textPaint.setTextSize(11);
        String subLine = (el.subtitle != null && !el.subtitle.trim().isEmpty()) ? el.subtitle.trim() : "";
        if (subLine.isEmpty() && el.body != null && !el.body.isEmpty()) {
            String[] lines = el.body.split("\n");
            if (lines.length > 0) subLine = lines[0];
        }
        if (!subLine.isEmpty()) canvas.drawText(subLine, r.left + 16, r.bottom - 26, textPaint);
        if (el.coords != null && !el.coords.trim().isEmpty()) {
            textPaint.setColor(0xFF7DD3FC); textPaint.setTextSize(9.5f);
            canvas.drawText(el.coords.trim(), r.left + 16, r.bottom - 11, textPaint);
        }
        drawAttachment(canvas, r, el);
    }

    private void drawSticky(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true);
        int base = el.cardColor != 0 ? el.cardColor : (el.accentColor == 0xFFE53935 ? 0xFFFBC02D : el.accentColor);
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFFFFF59D, base, Shader.TileMode.CLAMP));
        canvas.drawRect(r, paint); paint.setShader(null);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFF261F10);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); textPaint.setTextSize(20);
        canvas.drawText(el.title, r.left + 18, r.top + 44, textPaint);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.ITALIC)); textPaint.setTextSize(15);
        float y = r.top + 74;
        for (String line : el.body.split("\n")) { canvas.drawText(line, r.left + 18, y, textPaint); y += 22; }
        drawAttachment(canvas, r, el);
    }

    private void drawDossier(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        Path paper = new Path();
        paper.moveTo(r.left, r.top); paper.lineTo(r.right, r.top); paper.lineTo(r.right, r.bottom - 6);
        int teeth = 18; float stepX = r.width() / teeth;
        for (int ti = teeth - 1; ti >= 0; ti--) paper.lineTo(r.left + ti * stepX, r.bottom - ((ti % 2 == 0) ? 1f : 7f));
        paper.close();
        paint.reset(); paint.setAntiAlias(true); paint.setColor(el.cardColor != 0 ? el.cardColor : 0xFFF4EFE2);
        canvas.drawPath(paper, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setColor(el.accentColor != 0 ? el.accentColor : 0xFFB71C1C);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(15);
        canvas.drawText(el.title, r.left + 16, r.top + 38, textPaint);

        String[] lines = el.body.split("\n");
        float y = r.top + 68;
        textPaint.setColor(0xFF242424); textPaint.setTypeface(Typeface.MONOSPACE); textPaint.setTextSize(12);
        for (int li = 0; li < lines.length; li++) {
            if (el.highlightLine == li || (el.highlightLine < 0 && li == 1)) {
                paint.setColor(0xAAFFEE58);
                canvas.drawRect(r.left + 14, y - 14, r.right - 20, y + 6, paint);
            }
            if (el.redacted && li % 2 == 1) {
                paint.setColor(0xFF111111);
                canvas.drawRect(r.left + 16, y - 13, r.right - 26, y + 4, paint);
            } else {
                canvas.drawText(lines[li], r.left + 16, y, textPaint);
            }
            y += 24;
        }
        if (el.redacted) {
            paint.setColor(0xFF111111);
            canvas.drawRect(r.left + 16, r.bottom - 44, r.left + 128, r.bottom - 28, paint);
        }
        drawAttachment(canvas, r, el);
    }

    private void drawNewspaper(Canvas canvas, RectF r, ProjectModel.BoardElement el) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(el.cardColor != 0 ? el.cardColor : 0xFFEAE3D2);
        canvas.drawRect(r, paint);
        paint.setColor(0xFF1A1A1A);
        canvas.drawRect(r.left + 14, r.top + 36, r.right - 14, r.top + 39, paint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(0xFF141414);
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); textPaint.setTextSize(18);
        textPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(el.title != null ? el.title : "", r.centerX(), r.top + 28, textPaint);
        float y = r.top + 56;
        if (el.subtitle != null && !el.subtitle.trim().isEmpty()) {
            textPaint.setTextSize(10f); textPaint.setColor(0xFF475569);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            canvas.drawText(el.subtitle.trim(), r.centerX(), y, textPaint);
            y += 18f;
        }
        textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFF141414);
        textPaint.setTextSize(12); textPaint.setTypeface(Typeface.SERIF);
        for (String line : (el.body != null ? el.body : "").split("\n")) { canvas.drawText(line, r.left + 16, y, textPaint); y += 20; }
        drawAttachment(canvas, r, el);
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
        textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(Math.max(16f, Math.min(34f, r.height() * 0.34f)));
        canvas.drawText(el.title != null ? el.title : "", r.centerX(), r.centerY() + 9, textPaint);
    }

    private void drawHighlighter(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        float prog = Math.max(0.02f, Math.min(1f, (timeSec - el.startSec) / 0.55f));
        int hiCol = el.accentColor == 0xFFE53935 ? 0xFFFEE058 : (el.accentColor != 0 ? el.accentColor : 0xFFFEE058);
        paint.reset(); paint.setAntiAlias(true);
        paint.setColor((hiCol & 0x00FFFFFF) | 0xAA000000);
        float curEnd = r.left + r.width() * prog;
        canvas.drawRoundRect(new RectF(r.left, r.top, curEnd, r.bottom), 4, 4, paint);
        if (el.markerPenTip && (!isExport || (prog > 0.01f && prog < 0.99f))) {
            DetectiveV7Elements.drawPenTip(canvas, curEnd, r.centerY(), hiCol);
        }
    }

    private void drawSmartConnector(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0.02f, Math.min(1f, (timeSec - el.startSec) / 0.5f));
        float ax = r.left + 10f, ay = r.centerY();
        float xEnd = ax + Math.max(4f, (r.width() - 20f) * prog);
        float mx = (ax + xEnd) * 0.5f;
        float sag = el.connSag != 0f ? el.connSag : (el.height * 0.5f * el.markerBend);
        float my = ay + sag;
        int col = el.accentColor != 0 ? el.accentColor : 0xFFFF3D00;
        float w = Math.max(2f, el.connWidth > 0.5f ? el.connWidth : 5f);
        drawStyledSegment(canvas, ax, ay, xEnd, ay, mx, my, col,
                el.connectorStyle != null ? el.connectorStyle : "arrow", w, el.connPulse, timeSec);
        if (el.connShowPins) {
            drawPushPin(canvas, ax, ay, col);
            if (prog > 0.85f) drawPushPin(canvas, xEnd, ay, col);
        }
        String lbl = (el.connLabel != null && !el.connLabel.trim().isEmpty()) ? el.connLabel.trim()
                : ((el.subtitle != null && !el.subtitle.trim().isEmpty()) ? el.subtitle.trim() : "");
        if (!lbl.isEmpty()) {
            textPaint.reset(); textPaint.setAntiAlias(true);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            textPaint.setTextSize(11f); textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = textPaint.measureText(lbl) + 18f;
            float ly = (ay + 2f * my + ay) * 0.25f;
            RectF pill = new RectF(mx - tw * 0.5f, ly - 11f, mx + tw * 0.5f, ly + 11f);
            paint.reset(); paint.setAntiAlias(true); paint.setColor(0xE8101622);
            canvas.drawRoundRect(pill, 4f, 4f, paint);
            linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(1.2f); linePaint.setColor(col);
            canvas.drawRoundRect(pill, 4f, 4f, linePaint);
            textPaint.setColor(Color.WHITE); canvas.drawText(lbl, mx, ly + 4f, textPaint);
        }
    }

    private void drawAudioCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(el.cardColor != 0 ? el.cardColor : 0xFF141B29);
        canvas.drawRoundRect(r, 6, 6, paint);
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2f); linePaint.setColor(0xFF2A3B58);
        canvas.drawRoundRect(r, 6, 6, linePaint);
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFF64B5F6);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(13);
        canvas.drawText("● WIRE TAP • " + (el.title != null ? el.title : ""), r.left + 16, r.top + 28, textPaint);
        if (el.subtitle != null && !el.subtitle.trim().isEmpty()) {
            textPaint.setColor(0x9994A3B8); textPaint.setTextSize(10f);
            canvas.drawText(el.subtitle.trim(), r.left + 16, r.top + 43, textPaint);
        }
        float midY = r.top + r.height() * 0.52f;
        int bars = 36; float barW = (r.width() - 32) / bars;
        paint.setColor(el.accentColor != 0 ? el.accentColor : 0xFF4FC3F7);
        for (int i = 0; i < bars; i++) {
            float phase = i * 0.45f + timeSec * 5.2f;
            float amp = (float) (0.25 + 0.75 * Math.abs(Math.sin(phase) * Math.cos(i * 0.22f)));
            float bh = 38f * amp;
            float x = r.left + 16 + i * barW;
            canvas.drawRect(x, midY - bh * 0.5f, x + barW * 0.58f, midY + bh * 0.5f, paint);
        }
        textPaint.setColor(0xFFDDE7F5); textPaint.setTypeface(Typeface.SANS_SERIF); textPaint.setTextSize(12);
        String bodyStr = el.body != null ? el.body : "";
        String quote = bodyStr.length() > 54 ? bodyStr.substring(0, 54) + "…" : bodyStr;
        canvas.drawText(quote, r.left + 16, r.bottom - 20, textPaint);
        drawAttachment(canvas, r, el);
    }

    private void drawRadarCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec) {
        paint.reset(); paint.setAntiAlias(true); paint.setColor(el.cardColor != 0 ? el.cardColor : 0xFF101D29);
        canvas.drawRoundRect(r, 6, 6, paint);
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setColor(0x334FC3F7); linePaint.setStrokeWidth(1f);
        for (float x = r.left + 20; x < r.right; x += 28) canvas.drawLine(x, r.top + 12, x, r.bottom - 42, linePaint);
        for (float y = r.top + 18; y < r.bottom - 42; y += 28) canvas.drawLine(r.left + 12, y, r.right - 12, y, linePaint);
        float cx = r.centerX(), cy = r.centerY() - 16;
        linePaint.setStyle(Paint.Style.STROKE); linePaint.setColor(0x884FC3F7); linePaint.setStrokeWidth(1.5f);
        canvas.drawCircle(cx, cy, 42, linePaint);
        // Rotating radar sweep beam
        double ang = timeSec * 1.9;
        linePaint.setColor(0xCC4ADE80); linePaint.setStrokeWidth(2.4f);
        canvas.drawLine(cx, cy, cx + (float) Math.cos(ang) * 44f, cy + (float) Math.sin(ang) * 44f, linePaint);
        linePaint.setColor(0xAAEF5350); linePaint.setStrokeWidth(1.5f);
        canvas.drawCircle(cx, cy, ((timeSec * 36f) % 52f), linePaint);
        paint.setColor(0xFFEF5350); canvas.drawCircle(cx, cy, 5, paint);

        String coordStr = (el.coords != null && !el.coords.trim().isEmpty()) ? el.coords.trim() : "";
        String subStr = (el.subtitle != null && !el.subtitle.trim().isEmpty()) ? el.subtitle.trim()
                : ((el.body != null && !el.body.trim().isEmpty()) ? el.body.trim() : "");
        if (!coordStr.isEmpty()) {
            textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.RIGHT);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            textPaint.setTextSize(10f); textPaint.setColor(0xFF4ADE80);
            canvas.drawText(coordStr, r.right - 12, r.top + 22, textPaint);
        }
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTextAlign(Paint.Align.LEFT); textPaint.setColor(0xFF81D4FA);
        textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); textPaint.setTextSize(13);
        canvas.drawText(el.title != null ? el.title : "", r.left + 14, r.bottom - 24, textPaint);
        textPaint.setTextSize(10); textPaint.setColor(0xBBFFFFFF);
        canvas.drawText(!subStr.isEmpty() ? subStr : coordStr, r.left + 14, r.bottom - 9, textPaint);
        drawAttachment(canvas, r, el);
    }

    private void drawImageCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        if (drawFramedMedia(canvas, r, el, timeSec, isExport)) return;
        Bitmap bmp = resolveMedia(el, timeSec, isExport);
        if (bmp != null && !bmp.isRecycled()) {
            drawBitmapFit(canvas, bmp, r, el);
        } else {
            paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFF263238);
            canvas.drawRoundRect(r, 6, 6, paint);
            textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(Color.WHITE);
            textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(16);
            canvas.drawText(el.title != null ? el.title : "", r.centerX(), r.centerY(), textPaint);
        }
        drawAttachment(canvas, r, el);
    }

    private void drawBitmapFit(Canvas canvas, Bitmap bmp, RectF dst, ProjectModel.BoardElement el) {
        mediaPaint.reset();
        mediaPaint.setAntiAlias(true);
        mediaPaint.setFilterBitmap(true);
        ColorMatrix lutCm = buildLutColorMatrix(el.lut);
        if (lutCm != null) mediaPaint.setColorFilter(new ColorMatrixColorFilter(lutCm));
        String mode = el.imgFit != null ? el.imgFit : "cover";
        if ("fill".equals(mode)) {
            canvas.drawBitmap(bmp, null, dst, mediaPaint);
            return;
        }
        float bw = bmp.getWidth(), bh = bmp.getHeight();
        float dw = dst.width(), dh = dst.height();
        if (bw <= 0 || bh <= 0 || dw <= 0 || dh <= 0) return;
        if ("contain".equals(mode)) {
            float sc = Math.min(dw / bw, dh / bh);
            float w = bw * sc, h = bh * sc;
            float l = dst.centerX() - w * 0.5f, t = dst.centerY() - h * 0.5f;
            canvas.drawBitmap(bmp, null, new RectF(l, t, l + w, t + h), mediaPaint);
        } else {
            // cover (center-crop)
            float sc = Math.max(dw / bw, dh / bh);
            float sw = dw / sc, sh = dh / sc;
            int sl = Math.max(0, Math.round((bw - sw) * 0.5f));
            int st = Math.max(0, Math.round((bh - sh) * 0.5f));
            Rect src = new Rect(sl, st, Math.min(bmp.getWidth(), sl + Math.round(sw)), Math.min(bmp.getHeight(), st + Math.round(sh)));
            canvas.drawBitmap(bmp, src, dst, mediaPaint);
        }
    }

    private void drawVideoCard(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        if (drawFramedMedia(canvas, r, el, timeSec, isExport)) return;
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFF0E1218);
        canvas.drawRoundRect(r, 6, 6, paint);
        RectF inner = new RectF(r.left + 6, r.top + 6, r.right - 6, r.bottom - 6);
        Bitmap frame = resolveMedia(el, timeSec, isExport);
        if (frame != null && !frame.isRecycled()) {
            drawBitmapFit(canvas, frame, inner, el);
        } else {
            paint.setColor(0xFF1B2330); canvas.drawRect(inner, paint);
            textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setColor(0xFF90CAF9);
            textPaint.setTextAlign(Paint.Align.CENTER); textPaint.setTextSize(16);
            canvas.drawText("▶ VIDEO • " + (el.title != null ? el.title : ""), r.centerX(), r.centerY(), textPaint);
        }
        drawAttachment(canvas, r, el);
    }

    // =========================================================================
    // ALL 16 KINETIC TEXT ANIMATIONS + MULTI-LINE (\n) + LINE HEIGHT + PRESETS
    // =========================================================================
    private void drawKineticText(Canvas canvas, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        if (el.textBgEnabled && Color.alpha(el.textBgColor) > 4) {
            paint.reset(); paint.setAntiAlias(true); paint.setColor(el.textBgColor);
            canvas.drawRoundRect(r, 10, 10, paint);
            linePaint.reset(); linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(2f);
            linePaint.setColor(el.accentColor != 0 ? el.accentColor : 0xFF4CC2FF);
            canvas.drawRoundRect(r, 10, 10, linePaint);
        }
        DetectiveV7Elements.drawTextDecoration(canvas, r, el, timeSec, isExport);

        String raw = el.title == null ? "" : (el.textUppercase ? el.title.toUpperCase(Locale.US) : el.title);
        float localT = Math.max(0f, (timeSec - el.startSec) * Math.max(0.25f, el.textSpeed));
        float prog = Math.max(0f, Math.min(1f, localT / 1.15f));
        String anim = el.textAnim != null ? el.textAnim : "none";

        textPaint.reset(); textPaint.setAntiAlias(true);
        int baseTxtCol = el.textColor != 0 ? el.textColor : (el.accentColor == 0 ? Color.WHITE : ("vox".equals(el.textPreset) ? 0xFF090B0F : Color.WHITE));
        textPaint.setColor(baseTxtCol);
        if (el.textGlow > 0.5f) textPaint.setShadowLayer(Math.min(48f, el.textGlow), 0f, 0f, el.textGlowColor);
        Typeface tf = "serif".equals(el.textFont) ? Typeface.create(Typeface.SERIF, Typeface.BOLD)
                : ("mono".equals(el.textFont) ? Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                : Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        textPaint.setTypeface(tf);
        float fontSize = Math.max(10f, Math.min(240f, el.textSize > 1f ? el.textSize : 32f));
        textPaint.setTextSize(fontSize);
        float track = el.textTracking;
        if ("trackingExpand".equals(anim)) track += (1f - MotionEngine.ease("easeOutExpo", prog)) * 0.28f;
        textPaint.setLetterSpacing(track);

        Paint.Align align = "left".equals(el.textAlign) ? Paint.Align.LEFT
                : ("right".equals(el.textAlign) ? Paint.Align.RIGHT : Paint.Align.CENTER);
        textPaint.setTextAlign(align);
        float drawX = align == Paint.Align.LEFT ? r.left + 18 : (align == Paint.Align.RIGHT ? r.right - 18 : r.centerX());
        float lineHeight = Math.max(0.75f, Math.min(3.0f, el.textLineHeight > 0.1f ? el.textLineHeight : 1.2f));
        float lineStep = fontSize * lineHeight;

        String shown = raw;
        float offsetX = 0f, offsetY = 0f;
        float animScale = 1f;
        boolean wordHighlightMode = false;

        if ("typewriter".equals(anim)) {
            int cnt = Math.max(0, Math.min(raw.length(), Math.round(raw.length() * prog)));
            shown = raw.substring(0, cnt) + (cnt < raw.length() && ((int) (timeSec * 6) % 2 == 0) ? "▌" : "");
        } else if ("letterPop".equals(anim)) {
            int cnt = Math.max(0, Math.min(raw.length(), (int) Math.ceil(raw.length() * MotionEngine.ease("easeOutCubic", prog))));
            shown = raw.substring(0, cnt);
            float frac = (raw.length() * prog) - Math.max(0, cnt - 1);
            animScale = 0.92f + 0.08f * MotionEngine.ease("easeOutBack", Math.max(0f, Math.min(1f, frac)));
        } else if ("wordPop".equals(anim) || "wordHighlight".equals(anim)) {
            // Preserve \n line breaks while revealing words progressively
            String[] rawLines = raw.split("\n", -1);
            int totalWords = 0;
            for (String ln : rawLines) {
                String tln = ln.trim();
                if (!tln.isEmpty()) totalWords += tln.split("\\s+").length;
            }
            int keepWords = Math.max(1, Math.min(Math.max(1, totalWords), (int) Math.ceil(totalWords * prog)));
            StringBuilder sb = new StringBuilder();
            int used = 0;
            for (int li = 0; li < rawLines.length; li++) {
                if (li > 0 && used < keepWords) sb.append('\n');
                String tln = rawLines[li].trim();
                if (tln.isEmpty()) continue;
                String[] ws = tln.split("\\s+");
                for (int wi = 0; wi < ws.length && used < keepWords; wi++) {
                    if (wi > 0) sb.append(' ');
                    sb.append(ws[wi]);
                    used++;
                }
                if (used >= keepWords) break;
            }
            shown = sb.toString();
            wordHighlightMode = "wordHighlight".equals(anim);
        } else if ("glitchDecode".equals(anim)) {
            String pool = "#$%&@01X9K";
            int locked = Math.round(raw.length() * prog);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < raw.length(); i++) {
                char ch = raw.charAt(i);
                if (ch == '\n' || ch == ' ') sb.append(ch);
                else sb.append(i < locked ? ch : pool.charAt((i * 7 + (int) (timeSec * 22)) % pool.length()));
            }
            shown = sb.toString();
        } else if ("counter".equals(anim)) {
            String digits = raw.replaceAll("[^0-9]", "");
            if (!digits.isEmpty()) {
                try {
                    long target = Long.parseLong(digits);
                    long cur = Math.round(target * MotionEngine.ease("easeOutExpo", prog));
                    shown = raw.replaceFirst("[0-9]+", String.valueOf(cur));
                } catch (Exception ignored) {}
            }
        } else if ("charSlideUp".equals(anim) || "charCascade".equals(anim)) {
            offsetY = (1f - MotionEngine.ease("easeOutExpo", prog)) * 34f;
        } else if ("charWave".equals(anim)) {
            offsetY = (float) Math.sin(timeSec * 5f) * 6f;
        } else if ("whipBlur".equals(anim)) {
            float e = MotionEngine.ease("easeOutExpo", prog);
            offsetX = (1f - e) * 68f;
            int a = Math.max(20, Math.min(255, Math.round(Color.alpha(baseTxtCol) * Math.min(1f, prog * 2.2f))));
            textPaint.setColor((a << 24) | (baseTxtCol & 0x00FFFFFF));
        } else if ("blurFocus".equals(anim)) {
            float e = MotionEngine.ease("easeOutExpo", prog);
            animScale = 1.14f - 0.14f * e;
            int a = Math.max(20, Math.min(255, Math.round(Color.alpha(baseTxtCol) * e)));
            textPaint.setColor((a << 24) | (baseTxtCol & 0x00FFFFFF));
        } else if ("elasticBounce".equals(anim)) {
            animScale = Math.max(0.2f, MotionEngine.ease("easeOutElastic", prog));
        }

        String[] lines = shown.split("\n", -1);
        boolean hasSub = el.subtitle != null && !el.subtitle.trim().isEmpty();
        float totalH = (lines.length - 1) * lineStep + (hasSub ? fontSize * 0.65f : 0f);
        float startY = r.centerY() - totalH * 0.5f + fontSize * 0.34f + offsetY;

        int saved = canvas.save();
        if ("splitReveal".equals(anim)) {
            float half = r.width() * 0.5f * MotionEngine.ease("easeOutExpo", prog);
            canvas.clipRect(r.centerX() - half, r.top, r.centerX() + half, r.bottom);
        }
        if (Math.abs(animScale - 1f) > 0.002f) {
            canvas.scale(animScale, animScale, r.centerX(), r.centerY());
        }

        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i];
            float ly = startY + i * lineStep;
            float lx = drawX + offsetX;
            if ("charCascade".equals(anim) && lines.length > 1) {
                float lp = Math.max(0f, Math.min(1f, prog * lines.length - i * 0.45f));
                ly += (1f - MotionEngine.ease("easeOutExpo", lp)) * 22f;
            }
            if (wordHighlightMode && !ln.isEmpty()) {
                float tw = textPaint.measureText(ln);
                paint.reset(); paint.setAntiAlias(true); paint.setColor(0xDDFDE047);
                float bx = align == Paint.Align.CENTER ? lx - tw * 0.5f - 8f : (align == Paint.Align.RIGHT ? lx - tw - 8f : lx - 8f);
                canvas.drawRoundRect(bx, ly - fontSize * 0.88f, bx + tw + 16f, ly + fontSize * 0.22f, 6f, 6f, paint);
                textPaint.setColor(0xFF090B0F);
            }
            drawTextWithStroke(canvas, ln, lx, ly, el);
        }

        if (hasSub) {
            Paint sp = new Paint(textPaint);
            sp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            sp.setTextSize(Math.max(10f, fontSize * 0.34f));
            sp.setLetterSpacing(0.08f);
            sp.setColor(el.accentColor != 0 ? el.accentColor : 0xFF94A3B8);
            float subY = startY + (lines.length - 1) * lineStep + fontSize * 0.56f;
            canvas.drawText(el.subtitle.trim().toUpperCase(Locale.US), drawX + offsetX, subY, sp);
        }
        canvas.restoreToCount(saved);

        if ("redactedSweep".equals(anim) && prog < 0.99f) {
            paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFF0A0A0A);
            float left = r.left + r.width() * MotionEngine.ease("easeInOutCubic", prog);
            canvas.drawRect(left, r.top + 8, r.right - 8, r.bottom - 8, paint);
        }
    }

    private void drawTextWithStroke(Canvas canvas, String txt, float x, float y, ProjectModel.BoardElement el) {
        if (el.textStrokeWidth > 0.5f) {
            Paint sp = new Paint(textPaint);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(el.textStrokeWidth * 2f);
            sp.setColor(el.textStrokeColor);
            canvas.drawText(txt, x, y, sp);
        }
        canvas.drawText(txt, x, y, textPaint);
    }

    // =========================================================================
    // ALL 12 CONNECTOR / YARN STYLES + ANIMATED SIGNAL PULSE
    // =========================================================================
    private void drawYarnConnection(Canvas canvas, ProjectModel.BoardElement a, float[] trA,
                                    ProjectModel.BoardElement b, float[] trB,
                                    ProjectModel.YarnConnection conn, float timeSec, boolean is3D) {
        float zA = is3D ? Math.max(0.4f, 1f + (trA[2] / 800f)) : 1f;
        float zB = is3D ? Math.max(0.4f, 1f + (trB[2] / 800f)) : 1f;
        float ax = trA[0], ay = trA[1] - (a.height * 0.5f - 10f) * trA[4] * zA;
        float bx = trB[0], by = trB[1] - (b.height * 0.5f - 10f) * trB[4] * zB;
        float mx = (ax + bx) * 0.5f;
        float my = (ay + by) * 0.5f + conn.sag;

        String style = conn.style != null ? conn.style : (conn.dashed ? "dashed" : "yarn");
        drawStyledSegment(canvas, ax, ay, bx, by, mx, my, conn.color, style, Math.max(1.8f, conn.width), conn.pulse, timeSec);

        if (conn.showPins) {
            drawPushPin(canvas, ax, ay, conn.color);
            drawPushPin(canvas, bx, by, conn.color);
        }

        if (conn.label != null && !conn.label.isEmpty()) {
            textPaint.reset(); textPaint.setAntiAlias(true);
            textPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            textPaint.setTextSize(11); textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = textPaint.measureText(conn.label) + 18;
            float ly = (ay + 2 * my + by) * 0.25f;
            RectF pill = new RectF(mx - tw * 0.5f, ly - 11, mx + tw * 0.5f, ly + 11);
            paint.reset(); paint.setAntiAlias(true); paint.setColor(0xE8101622);
            canvas.drawRoundRect(pill, 4, 4, paint);
            linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(1.2f); linePaint.setColor(conn.color);
            canvas.drawRoundRect(pill, 4, 4, linePaint);
            textPaint.setColor(Color.WHITE); canvas.drawText(conn.label, mx, ly + 4, textPaint);
        }
    }

    private void drawStyledSegment(Canvas canvas, float ax, float ay, float bx, float by, float mx, float my,
                                   int color, String style, float width, boolean pulse, float timeSec) {
        Path path = new Path();
        if ("lightning".equals(style)) {
            path.moveTo(ax, ay);
            int segs = 9;
            for (int i = 1; i < segs; i++) {
                float u = i / (float) segs;
                float px = ax + (bx - ax) * u;
                float py = ay + (by - ay) * u + ((i % 2 == 0) ? 14f : -14f);
                path.lineTo(px, py);
            }
            path.lineTo(bx, by);
        } else {
            path.moveTo(ax, ay);
            path.quadTo(mx, my, bx, by);
        }

        boolean isNeon = "neon".equals(style) || "neonArrow".equals(style);
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        // Ambient glow
        linePaint.setStrokeWidth(isNeon ? width * 3.2f : width * 2.1f);
        linePaint.setColor((color & 0x00FFFFFF) | (isNeon ? 0x66000000 : 0x35000000));
        canvas.drawPath(path, linePaint);

        linePaint.setStrokeWidth(width);
        linePaint.setColor(color);
        if ("dashed".equals(style) || "dashedArrow".equals(style)) {
            linePaint.setPathEffect(new DashPathEffect(new float[]{14, 9}, 0));
        } else if ("dotted".equals(style)) {
            linePaint.setPathEffect(new DashPathEffect(new float[]{3, 9}, 0));
        } else if ("chain".equals(style)) {
            linePaint.setPathEffect(new DashPathEffect(new float[]{12, 5, 4, 5}, 0));
        }
        canvas.drawPath(path, linePaint);

        if ("doubleLine".equals(style)) {
            Path p2 = new Path(); p2.moveTo(ax, ay + 6); p2.quadTo(mx, my + 6, bx, by + 6);
            canvas.drawPath(p2, linePaint);
        }
        if (isNeon) {
            linePaint.setPathEffect(null); linePaint.setStrokeWidth(width * 0.4f); linePaint.setColor(Color.WHITE);
            canvas.drawPath(path, linePaint);
        }

        // Arrow heads
        if ("arrow".equals(style) || "doubleArrow".equals(style) || "dashedArrow".equals(style) || "neonArrow".equals(style) || "handDrawn".equals(style)) {
            drawArrowHead(canvas, mx, my, bx, by, color, width + 3f);
        }
        if ("doubleArrow".equals(style)) {
            drawArrowHead(canvas, mx, my, ax, ay, color, width + 3f);
        }

        // Animated glowing pulse bead along curve
        if (pulse) {
            float u = (timeSec * 0.65f) % 1f;
            float inv = 1f - u;
            float px = inv * inv * ax + 2 * inv * u * mx + u * u * bx;
            float py = inv * inv * ay + 2 * inv * u * my + u * u * by;
            paint.reset(); paint.setAntiAlias(true);
            paint.setColor((color & 0x00FFFFFF) | 0x66000000); canvas.drawCircle(px, py, 10f, paint);
            paint.setColor(Color.WHITE); canvas.drawCircle(px, py, 4.5f, paint);
        }
    }

    private void drawArrowHead(Canvas canvas, float fromX, float fromY, float tipX, float tipY, int col, float sz) {
        double ang = Math.atan2(tipY - fromY, tipX - fromX);
        float len = Math.max(14f, sz * 2.2f);
        Path hd = new Path();
        hd.moveTo(tipX - (float) Math.cos(ang - 0.5) * len, tipY - (float) Math.sin(ang - 0.5) * len);
        hd.lineTo(tipX, tipY);
        hd.lineTo(tipX - (float) Math.cos(ang + 0.5) * len, tipY - (float) Math.sin(ang + 0.5) * len);
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND); linePaint.setStrokeWidth(Math.max(3f, sz * 0.5f)); linePaint.setColor(col);
        canvas.drawPath(hd, linePaint);
    }

    // =========================================================================
    // POST-FX: 5 PARTICLES, 8 COLOR GRADES, LIGHT LEAK, CA, SCANLINES, LETTERBOX, CCTV
    // =========================================================================
    private void drawParticles(Canvas canvas, int w, int h, String type, float density, float t) {
        int count = Math.max(6, Math.round(density * 65));
        String pt = type != null ? type : "dust";
        paint.reset(); paint.setAntiAlias(true);
        linePaint.reset(); linePaint.setAntiAlias(true);
        for (int i = 0; i < count; i++) {
            float seed = i * 137.5f;
            switch (pt) {
                case "rain": {
                    float x = (seed * 3.1f + t * 80f) % w;
                    float y = (seed * 5.7f + t * 520f) % h;
                    linePaint.setColor(0x6693C5FD); linePaint.setStrokeWidth(1.5f);
                    canvas.drawLine(x, y, x - 4, y + 22, linePaint);
                    break;
                }
                case "embers": {
                    float x = ((seed * 2.3f + (float) Math.sin(t * 1.6f + i) * 35f) % w + w) % w;
                    float y = h - ((seed * 4.1f + t * 90f) % h);
                    paint.setColor(i % 2 == 0 ? 0xCCFF6D00 : 0xCCFFD54F);
                    canvas.drawCircle(x, y, 2f + (i % 3), paint);
                    break;
                }
                case "ash": {
                    float x = ((seed * 2.7f + (float) Math.sin(t * 0.9f + i) * 28f) % w + w) % w;
                    float y = (seed * 3.9f + t * 48f) % h;
                    paint.setColor(0x77CBD5E1);
                    canvas.drawCircle(x, y, 2.2f + (i % 3), paint);
                    break;
                }
                case "matrix": {
                    float x = (i * (w / (float) count));
                    float y = (seed * 5.3f + t * 180f) % h;
                    paint.setColor(0x9922C55E);
                    canvas.drawRect(x, y, x + 3, y + 14, paint);
                    break;
                }
                case "dust":
                default: {
                    float x = ((seed * 4.7f + (float) Math.sin(t * 0.5f + i) * 40f) % w + w) % w;
                    float y = ((seed * 2.9f + (float) Math.cos(t * 0.4f + i) * 32f) % h + h) % h;
                    paint.setColor(0x55FFF8DC);
                    canvas.drawCircle(x, y, 1.8f + (i % 4) * 0.9f, paint);
                    break;
                }
            }
        }
    }

    private void drawLightLeak(Canvas canvas, int w, int h, float amt, float t) {
        paint.reset(); paint.setAntiAlias(true);
        int a = Math.min(180, Math.round(amt * 150));
        float ox = w * (0.08f + (float) Math.sin(t * 0.5f) * 0.06f);
        paint.setShader(new RadialGradient(ox, h * 0.18f, Math.max(w, h) * 0.6f, (a << 24) | 0xFF6B2B, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(new RadialGradient(w * 0.94f, h * 0.85f, Math.max(w, h) * 0.45f, ((a / 2) << 24) | 0xF59E0B, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
    }

    private void drawChromaticEdge(Canvas canvas, int w, int h, float amt) {
        int a = Math.min(130, Math.round(amt * 110));
        linePaint.reset(); linePaint.setStyle(Paint.Style.STROKE); linePaint.setStrokeWidth(Math.max(4f, amt * 16f));
        linePaint.setColor((a << 24) | 0xFF0040); canvas.drawRect(2, 2, w - 6, h - 2, linePaint);
        linePaint.setColor((a << 24) | 0x00E5FF); canvas.drawRect(6, 2, w - 2, h - 2, linePaint);
    }

    private void drawScanlines(Canvas canvas, int w, int h, float amt) {
        linePaint.reset(); linePaint.setStrokeWidth(1.5f);
        linePaint.setColor((Math.min(140, Math.round(amt * 110)) << 24));
        for (int y = 0; y < h; y += 5) canvas.drawLine(0, y, w, y, linePaint);
    }

    private void drawLetterbox(Canvas canvas, int w, int h, String mode) {
        float target = "2.39".equals(mode) ? 2.39f : ("2".equals(mode) ? 2.0f : 1.85f);
        float cur = w / (float) Math.max(1, h);
        if (cur >= target) return;
        float visH = w / target;
        float bar = Math.max(0f, (h - visH) * 0.5f);
        paint.reset(); paint.setColor(0xFF000000);
        canvas.drawRect(0, 0, w, bar, paint);
        canvas.drawRect(0, h - bar, w, h, paint);
    }

    private void drawCctvHud(Canvas canvas, int w, int h, float timeSec, String title) {
        float pad = Math.min(w, h) * 0.04f;
        float arm = Math.min(w, h) * 0.06f;
        linePaint.reset(); linePaint.setColor(0xBB4ADE80); linePaint.setStrokeWidth(2.4f);
        canvas.drawLine(pad, pad, pad + arm, pad, linePaint); canvas.drawLine(pad, pad, pad, pad + arm, linePaint);
        canvas.drawLine(w - pad, pad, w - pad - arm, pad, linePaint); canvas.drawLine(w - pad, pad, w - pad, pad + arm, linePaint);
        canvas.drawLine(pad, h - pad, pad + arm, h - pad, linePaint); canvas.drawLine(pad, h - pad, pad, h - pad - arm, linePaint);
        canvas.drawLine(w - pad, h - pad, w - pad - arm, h - pad, linePaint); canvas.drawLine(w - pad, h - pad, w - pad, h - pad - arm, linePaint);

        if (((int) (timeSec * 2f)) % 2 == 0) {
            paint.reset(); paint.setColor(0xFFEF4444);
            canvas.drawCircle(pad + 18, pad + 22, 6, paint);
        }
        textPaint.reset(); textPaint.setAntiAlias(true); textPaint.setTypeface(Typeface.MONOSPACE);
        textPaint.setTextSize(Math.max(13f, Math.min(w, h) * 0.025f));
        textPaint.setColor(0xFF4ADE80); textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("REC  CAM-04 // " + (title != null ? title.toUpperCase(Locale.US) : "KINEPLOT"), pad + 32, pad + 27, textPaint);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        int mins = (int) (timeSec / 60f);
        float secs = timeSec - mins * 60f;
        canvas.drawText(String.format(Locale.US, "TC %02d:%05.2f  30FPS", mins, secs), w - pad - 12, h - pad - 14, textPaint);
    }

    private ColorMatrix buildColorGradeMatrix(String grade) {
        if (grade == null || "none".equals(grade)) return null;
        ColorMatrix cm = new ColorMatrix();
        switch (grade) {
            case "noir":
                cm.setSaturation(0.35f);
                cm.postConcat(contrastMatrix(1.22f, -12f));
                return cm;
            case "tealOrange":
                return new ColorMatrix(new float[]{
                        1.14f, 0, 0, 0, 6,
                        0, 1.02f, 0, 0, 0,
                        0, 0.08f, 1.12f, 0, -6,
                        0, 0, 0, 1, 0});
            case "coldCrime":
                cm.setSaturation(0.75f);
                cm.postConcat(new ColorMatrix(new float[]{
                        0.90f, 0, 0, 0, -6,
                        0, 1.02f, 0, 0, 2,
                        0, 0, 1.18f, 0, 10,
                        0, 0, 0, 1, 0}));
                return cm;
            case "vintage70s":
                return new ColorMatrix(new float[]{
                        1.12f, 0.14f, 0, 0, 8,
                        0.04f, 1.02f, 0, 0, 4,
                        0, 0, 0.82f, 0, -8,
                        0, 0, 0, 1, 0});
            case "cyber":
                return new ColorMatrix(new float[]{
                        0.95f, 0, 0.12f, 0, 0,
                        0, 1.08f, 0.08f, 0, 4,
                        0.12f, 0.06f, 1.24f, 0, 10,
                        0, 0, 0, 1, 0});
            case "highContrastBW":
                cm.setSaturation(0f);
                cm.postConcat(contrastMatrix(1.45f, -24f));
                return cm;
            case "bleachBypass":
                cm.setSaturation(0.28f);
                cm.postConcat(contrastMatrix(1.32f, -16f));
                return cm;
            default:
                return null;
        }
    }

    private ColorMatrix buildLutColorMatrix(String lut) {
        if (lut == null || "none".equals(lut) || lut.isEmpty()) return null;
        ColorMatrix lcm = new ColorMatrix();
        switch (lut) {
            case "noir": lcm.setSaturation(0f); lcm.postConcat(contrastMatrix(1.25f, -10)); return lcm;
            case "sepia": lcm.set(new float[]{0.393f,0.769f,0.189f,0,0, 0.349f,0.686f,0.168f,0,0, 0.272f,0.534f,0.131f,0,0, 0,0,0,1,0}); return lcm;
            case "cold": lcm.set(new float[]{0.88f,0,0,0,0, 0,1.02f,0,0,0, 0,0,1.2f,0,8, 0,0,0,1,0}); return lcm;
            case "cctv": lcm.set(new float[]{0.2f,0.4f,0.1f,0,0, 0.3f,0.95f,0.2f,0,10, 0.1f,0.3f,0.2f,0,0, 0,0,0,1,0}); return lcm;
            default: return null;
        }
    }

    private ColorMatrix buildElementColorMatrix(ProjectModel.BoardElement el, boolean includeLut) {
        boolean hasLut = includeLut && el.lut != null && !"none".equals(el.lut);
        boolean hasAdj = Math.abs(el.brightness - 1f) > 0.02f || Math.abs(el.contrast - 1f) > 0.02f || Math.abs(el.saturation - 1f) > 0.02f;
        if (!hasLut && !hasAdj) return null;
        ColorMatrix cm = new ColorMatrix();
        if (Math.abs(el.saturation - 1f) > 0.02f) cm.setSaturation(el.saturation);
        if (Math.abs(el.contrast - 1f) > 0.02f || Math.abs(el.brightness - 1f) > 0.02f) {
            float bOff = (el.brightness - 1f) * 120f;
            cm.postConcat(contrastMatrix(el.contrast, bOff));
        }
        if (hasLut) {
            ColorMatrix lcm = buildLutColorMatrix(el.lut);
            if (lcm != null) cm.postConcat(lcm);
        }
        return cm;
    }

    private static ColorMatrix contrastMatrix(float c, float offset) {
        float t = (1f - c) * 128f + offset;
        return new ColorMatrix(new float[]{c,0,0,0,t, 0,c,0,0,t, 0,0,c,0,t, 0,0,0,1,0});
    }

    private static PorterDuff.Mode mapBlendMode(String m) {
        if (m == null) return null;
        switch (m) {
            case "screen": return PorterDuff.Mode.SCREEN;
            case "multiply": return PorterDuff.Mode.MULTIPLY;
            case "overlay": return PorterDuff.Mode.OVERLAY;
            case "lighter":
            case "add": return PorterDuff.Mode.ADD;
            default: return null;
        }
    }

    private void drawSelectionBox(Canvas canvas, ProjectModel.BoardElement el, float[] tr, boolean is3D, float dpToBoard) {
        canvas.save();
        canvas.translate(tr[0], tr[1]);
        canvas.rotate(tr[3]);
        float zScale = is3D ? Math.max(0.4f, 1f + (tr[2] / 800f)) : 1f;
        float pad = 5f * dpToBoard;
        float hw = el.width * 0.5f * tr[4] * zScale + pad;
        float hh = el.height * 0.5f * tr[4] * zScale + pad;
        float stem = 26f * dpToBoard;
        float rotR = 9.5f * dpToBoard;
        float strokeW = 1.8f * dpToBoard;
        linePaint.reset(); linePaint.setAntiAlias(true); linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(strokeW); linePaint.setColor(0xFF42A5F5);
        canvas.drawRect(-hw, -hh, hw, hh, linePaint);
        linePaint.setColor(0xFFFFB74D);
        canvas.drawLine(0f, -hh, 0f, -hh - stem, linePaint);
        paint.reset(); paint.setAntiAlias(true); paint.setColor(0xFFFF9800);
        canvas.drawCircle(0f, -hh - stem, rotR, paint);
        linePaint.setColor(Color.WHITE); linePaint.setStrokeWidth(1.4f * dpToBoard);
        canvas.drawCircle(0f, -hh - stem, rotR, linePaint);
        paint.setColor(0xFF42A5F5);
        float s = 6f * dpToBoard;
        float[][] corners = {{-hw, -hh}, {hw, -hh}, {-hw, hh}, {hw, hh}};
        for (float[] c : corners) {
            canvas.drawRect(c[0] - s, c[1] - s, c[0] + s, c[1] + s, paint);
            canvas.drawRect(c[0] - s, c[1] - s, c[0] + s, c[1] + s, linePaint);
        }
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
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(is, null, opts); }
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
        } catch (Exception e) { return null; }
    }

    private Bitmap getVideoFrame(ProjectModel.BoardElement el, float localSec, boolean isExport) {
        String uriStr = el.mediaUri;
        if (uriStr == null || uriStr.isEmpty()) return null;
        long targetUs = Math.max(0L, (long) (localSec * 1_000_000L));
        Long prevUs = videoLastUs.get(uriStr);
        Bitmap cached = videoFrameCache.get(uriStr);
        if (isExport) {
            if (cached != null && !cached.isRecycled() && prevUs != null && Math.abs(prevUs - targetUs) < 16_000L) return cached;
            FastSequentialVideoDecoder dec = videoDecoders.get(uriStr);
            if (dec == null) {
                dec = new FastSequentialVideoDecoder(ctx, uriStr);
                videoDecoders.put(uriStr, dec);
                if (el.mediaSourceDur <= 0.05f && dec.getDurationSec() > 0.05f) el.mediaSourceDur = dec.getDurationSec();
            }
            Bitmap bmp = dec.getFrameAtUs(targetUs, true);
            if (bmp != null) { videoFrameCache.put(uriStr, bmp); videoLastUs.put(uriStr, targetUs); return bmp; }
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
                        if (el.mediaSourceDur <= 0.05f && dec.getDurationSec() > 0.05f) el.mediaSourceDur = dec.getDurationSec();
                    }
                    Bitmap bmp = dec.getFrameAtUs(targetUs, false);
                    if (bmp != null) {
                        videoFrameCache.put(uriStr, bmp); videoLastUs.put(uriStr, targetUs);
                        if (onAsyncFrameReady != null) onAsyncFrameReady.run();
                    }
                } catch (Exception ignored) {
                } finally { videoBusy.put(uriStr, Boolean.FALSE); }
            });
        }
        return cached;
    }
}
