package com.kineplot.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.kineplot.studio.model.ProjectModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Native 60fps Multi-Layer TimelineView (v7.4.0):
 * - Time ruler with timeline flag markers + red playhead
 * - Camera Keyframe diamond track + interactive Audio/VO waveform track (select, drag, trim)
 * - Gold Element Keyframe diamonds directly on clip bars
 * - Pinch-to-zoom timeline horizontally
 * - Independent vertical split-clip drag + strict same-layer zero-overlap guard
 */
public class TimelineView extends View {

    public interface Listener {
        void onTimeScrubbed(float timeSec);
        void onElementSelected(ProjectModel.BoardElement el);
        void onAudioClipSelected(ProjectModel.AudioClip ac);
        void onTrackRailTapped(String track);
        void onTimelineModified();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private ProjectModel.Project project;
    private float currentTimeSec = 0f;
    private String selectedId = null;
    private String selectedAudioId = null;
    private boolean snapEnabled = true;
    private Listener listener;

    private float dp, railW, rulerH, camRowH, voRowH, laneH, pxPerSec;
    private float scrollX = 0f, scrollY = 0f;
    private List<String> laneOrder = new ArrayList<>();

    private static final int MODE_NONE = 0, MODE_SCRUB = 1, MODE_SCROLL = 2, MODE_DRAG_CLIP = 3, MODE_TRIM_LEFT = 4, MODE_TRIM_RIGHT = 5;
    private static final int MODE_DRAG_AUDIO = 6, MODE_TRIM_AUDIO_LEFT = 7, MODE_TRIM_AUDIO_RIGHT = 8;
    private int touchMode = MODE_NONE;
    private float downX, downY, lastX, lastY;
    private ProjectModel.BoardElement activeClip = null;
    private ProjectModel.AudioClip activeAudio = null;
    private float origStartSec, origEndSec, origAudioOffset;
    private int dragTargetLaneIdx = -1;

    private final ScaleGestureDetector scaleDetector;

    public TimelineView(Context context) {
        super(context);
        dp = context.getResources().getDisplayMetrics().density;
        railW = 34f * dp;
        rulerH = 26f * dp;
        camRowH = 30f * dp;
        voRowH = 28f * dp;
        laneH = 34f * dp;
        pxPerSec = 56f * dp;

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                pxPerSec = Math.max(24f * dp, Math.min(200f * dp, pxPerSec * d.getScaleFactor()));
                invalidate();
                return true;
            }
        });
    }

    public void setListener(Listener l) { this.listener = l; }
    public void setProject(ProjectModel.Project p) { this.project = p; rebuildLanes(); invalidate(); }
    public void setCurrentTime(float t) { this.currentTimeSec = t; invalidate(); }
    public void setSelectedId(String id) { this.selectedId = id; if (id != null) this.selectedAudioId = null; invalidate(); }
    public void setSelectedAudioId(String id) { this.selectedAudioId = id; if (id != null) this.selectedId = null; invalidate(); }
    public void setSnapEnabled(boolean s) { this.snapEnabled = s; }

    public void zoomIn() {
        pxPerSec = Math.min(200f * dp, pxPerSec * 1.28f);
        invalidate();
    }

    public void zoomOut() {
        pxPerSec = Math.max(20f * dp, pxPerSec / 1.28f);
        invalidate();
    }

    public void zoomFit() {
        if (project == null || getWidth() <= railW + 20) return;
        float avail = getWidth() - railW - 18f * dp;
        pxPerSec = Math.max(18f * dp, Math.min(180f * dp, avail / Math.max(2f, project.durationSec)));
        scrollX = 0f;
        invalidate();
    }

    public void rebuildLanes() {
        laneOrder.clear();
        if (project == null) return;
        List<ProjectModel.BoardElement> sorted = new ArrayList<>(project.elements);
        Collections.sort(sorted, (a, b) -> Integer.compare(b.layerOrder, a.layerOrder));
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (ProjectModel.BoardElement el : sorted) {
            if (el.trackLaneId == null || el.trackLaneId.isEmpty()) el.trackLaneId = el.id;
            seen.put(el.trackLaneId, true);
        }
        laneOrder.addAll(seen.keySet());
    }

    public void shiftSelectedLayer(int delta) {
        if (project == null || selectedId == null) return;
        ProjectModel.BoardElement sel = findById(selectedId);
        if (sel == null) return;
        rebuildLanes();
        int curIdx = laneOrder.indexOf(sel.trackLaneId);
        if (curIdx < 0) return;
        int targetIdx = Math.max(0, Math.min(laneOrder.size() - 1, curIdx + delta));
        if (targetIdx == curIdx) return;

        String targetLane = laneOrder.get(targetIdx);
        if (wouldOverlap(sel, targetLane, sel.startSec, sel.endSec)) {
            sel.trackLaneId = "lane_" + System.currentTimeMillis();
        } else {
            sel.trackLaneId = targetLane;
        }
        if (delta < 0) sel.layerOrder += 2;
        else sel.layerOrder = Math.max(0, sel.layerOrder - 2);
        normalizeLayerOrders();
        rebuildLanes();
        if (listener != null) listener.onTimelineModified();
        invalidate();
    }

    private void normalizeLayerOrders() {
        if (project == null) return;
        Collections.sort(project.elements, Comparator.comparingInt(e -> e.layerOrder));
        for (int i = 0; i < project.elements.size(); i++) project.elements.get(i).layerOrder = i;
    }

    private boolean wouldOverlap(ProjectModel.BoardElement moving, String laneId, float candStart, float candEnd) {
        for (ProjectModel.BoardElement o : project.elements) {
            if (o == moving || !laneId.equals(o.trackLaneId)) continue;
            if (candStart < o.endSec - 0.02f && candEnd > o.startSec + 0.02f) return true;
        }
        return false;
    }

    private float[] clampNoOverlapMove(ProjectModel.BoardElement moving, String laneId, float candStart, float dur) {
        float s = Math.max(0f, Math.min(Math.max(0f, project.durationSec - dur), candStart));
        float e = s + dur;
        for (ProjectModel.BoardElement o : project.elements) {
            if (o == moving || !laneId.equals(o.trackLaneId)) continue;
            if (s < o.endSec - 0.01f && e > o.startSec + 0.01f) {
                if (origStartSec + (origEndSec - origStartSec) * 0.5f <= o.startSec + (o.endSec - o.startSec) * 0.5f) {
                    e = Math.min(e, o.startSec); s = Math.max(0f, e - dur);
                } else {
                    s = Math.max(s, o.endSec); e = Math.min(project.durationSec, s + dur); s = Math.max(0f, e - dur);
                }
            }
        }
        if (wouldOverlap(moving, laneId, s, s + dur)) return new float[]{moving.startSec, moving.endSec};
        return new float[]{s, s + dur};
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawColor(0xFF07080B);
        if (project == null) return;
        rebuildLanes();

        float topTracksY = rulerH + camRowH + voRowH;
        float maxScrollX = Math.max(0f, (project.durationSec + 2f) * pxPerSec - Math.max(1f, w - railW));
        scrollX = Math.max(0f, Math.min(maxScrollX, scrollX));
        float maxScrollY = Math.max(0f, laneOrder.size() * laneH - Math.max(1f, h - topTracksY));
        scrollY = Math.max(0f, Math.min(maxScrollY, scrollY));

        // 1. Ruler Bar + Red Beat Markers
        paint.reset(); paint.setColor(0xFF0D0F14);
        canvas.drawRect(0, 0, w, rulerH, paint);
        linePaint.reset(); linePaint.setColor(0x18FFFFFF); linePaint.setStrokeWidth(1f * dp);
        canvas.drawLine(0, rulerH, w, rulerH, linePaint);

        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(0xFF6B768B); textPaint.setTextSize(9.5f * dp);
        textPaint.setTypeface(KinePlotTheme.mono(getContext()));

        int maxSec = (int) Math.ceil(project.durationSec) + 2;
        for (int sec = 0; sec <= maxSec; sec++) {
            float sx = railW + sec * pxPerSec - scrollX;
            if (sx >= railW - 20 * dp && sx <= w + 20 * dp) {
                linePaint.setColor(0x24FFFFFF);
                canvas.drawLine(sx, rulerH - 9 * dp, sx, rulerH, linePaint);
                canvas.drawText(sec + "s", sx + 4 * dp, rulerH - 11 * dp, textPaint);
            }
            float halfX = sx + pxPerSec * 0.5f;
            if (halfX >= railW && halfX <= w) {
                linePaint.setColor(0x14FFFFFF);
                canvas.drawLine(halfX, rulerH - 4.5f * dp, halfX, rulerH, linePaint);
            }
        }
        for (ProjectModel.TimelineMarker mk : project.markers) {
            float mx = railW + mk.timeSec * pxPerSec - scrollX;
            if (mx < railW || mx > w) continue;
            paint.setColor(mk.color != 0 ? mk.color : 0xFFFF5252);
            canvas.drawRect(mx - 1 * dp, 2 * dp, mx + 1 * dp, rulerH, paint);
            canvas.drawCircle(mx, 6 * dp, 3.5f * dp, paint);
        }

        // 2. Camera Keyframe Track
        float camY = rulerH;
        paint.setColor(0xFF0B0D12);
        canvas.drawRect(railW, camY, w, camY + camRowH, paint);
        canvas.drawLine(0, camY + camRowH, w, camY + camRowH, linePaint);
        for (ProjectModel.CameraKeyframe kf : project.cameraKeyframes) {
            float kx = railW + kf.timeSec * pxPerSec - scrollX;
            if (kx < railW || kx > w) continue;
            float ky = camY + camRowH * 0.5f;
            boolean near = Math.abs(kf.timeSec - currentTimeSec) < 0.15f;
            drawDiamond(canvas, kx, ky, 6.2f * dp, near ? 0xFFFFCA28 : 0xFF4CC2FF);
        }

        // 3. Audio / VO Track with waveform clips
        float voY = rulerH + camRowH;
        paint.setColor(0xFF091513);
        canvas.drawRect(railW, voY, w, voY + voRowH, paint);
        linePaint.setColor(0x18FFFFFF); linePaint.setStrokeWidth(1f * dp);
        canvas.drawLine(0, voY + voRowH, w, voY + voRowH, linePaint);

        for (ProjectModel.AudioClip ac : project.audioClips) {
            float rawX1 = railW + ac.startSec * pxPerSec - scrollX;
            float rawX2 = railW + ac.endSec * pxPerSec - scrollX;
            if (rawX2 < railW || rawX1 > w) continue;
            float x1 = Math.max(railW + 1, rawX1);
            float x2 = Math.min(w, rawX2);
            boolean isMus = "music".equals(ac.trackType);
            boolean selAud = ac.id != null && ac.id.equals(selectedAudioId);
            RectF ab = new RectF(x1, voY + 3 * dp, x2, voY + voRowH - 3 * dp);
            paint.setColor(ac.muted ? 0xFF2E3B39 : (isMus ? (selAud ? 0xFF7C3AED : 0xFF5B21B6) : (selAud ? 0xFF0D9488 : 0xFF00695C)));
            canvas.drawRoundRect(ab, 4 * dp, 4 * dp, paint);
            paint.setColor(isMus ? 0x88C4B5FD : 0x8880CBC4);
            float step = 4 * dp;
            float startBar = rawX1 + step;
            if (startBar < ab.left + step) {
                startBar += (float) Math.ceil((ab.left + step - startBar) / step) * step;
            }
            for (float wx = startBar; wx < ab.right - step; wx += step) {
                float localPx = wx - rawX1;
                float bh = (3 + (float) Math.abs(Math.sin(localPx * 0.15f)) * 9) * dp;
                canvas.drawRect(wx, ab.centerY() - bh * 0.5f, wx + 2 * dp, ab.centerY() + bh * 0.5f, paint);
            }
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setColor(selAud ? 0xFFFFFFFF : 0x26FFFFFF);
            linePaint.setStrokeWidth((selAud ? 1.7f : 0.8f) * dp);
            canvas.drawRoundRect(ab, 4 * dp, 4 * dp, linePaint);
            linePaint.setStyle(Paint.Style.FILL);
            if (selAud) {
                paint.setColor(0x554CC2FF);
                canvas.drawRoundRect(new RectF(ab.left, ab.top, Math.min(ab.right, ab.left + 9 * dp), ab.bottom), 4 * dp, 4 * dp, paint);
                canvas.drawRoundRect(new RectF(Math.max(ab.left, ab.right - 9 * dp), ab.top, ab.right, ab.bottom), 4 * dp, 4 * dp, paint);
            }
            textPaint.setColor(Color.WHITE); textPaint.setTextSize(9.5f * dp);
            canvas.save(); canvas.clipRect(ab);
            String aTitle = ac.title != null ? ac.title : "Audio";
            canvas.drawText((isMus ? "MUS · " : "VO · ") + aTitle, ab.left + (selAud ? 11 : 6) * dp, ab.centerY() + 3.5f * dp, textPaint);
            canvas.restore();
        }

        // 4. Element Lanes
        canvas.save();
        canvas.clipRect(0, topTracksY, w, h);
        for (int li = 0; li < laneOrder.size(); li++) {
            String laneId = laneOrder.get(li);
            float ly = topTracksY + li * laneH - scrollY;
            if (ly + laneH < topTracksY || ly > h) continue;

            paint.setColor((touchMode == MODE_DRAG_CLIP && dragTargetLaneIdx == li)
                    ? 0x3342A5F5 : ((li % 2 == 0) ? 0xFF0A0C10 : 0xFF0D0F14));
            canvas.drawRect(railW, ly, w, ly + laneH, paint);
            linePaint.setColor(0x12FFFFFF);
            canvas.drawLine(0, ly + laneH, w, ly + laneH, linePaint);

            for (ProjectModel.BoardElement el : project.elements) {
                if (!laneId.equals(el.trackLaneId)) continue;
                float x1 = railW + el.startSec * pxPerSec - scrollX;
                float x2 = railW + el.endSec * pxPerSec - scrollX;
                if (x2 < railW || x1 > w) continue;

                RectF bar = new RectF(Math.max(railW + 1, x1), ly + 3.5f * dp, Math.min(w, x2), ly + laneH - 3.5f * dp);
                boolean sel = el.id.equals(selectedId);
                int cStart = sel ? 0xFFB91C1C : 0xFF88161B;
                int cEnd   = sel ? 0xFFEF4444 : 0xFFC5262C;
                if ("video".equals(el.type)) { cStart = 0xFF4338CA; cEnd = 0xFF7C3AED; }
                else if ("image".equals(el.type)) { cStart = 0xFF0F766E; cEnd = 0xFF14B8A6; }
                else if ("stamp".equals(el.type) || "highlighter".equals(el.type) || "sticky".equals(el.type)) {
                    cStart = 0xFFB45309; cEnd = 0xFFF59E0B;
                } else if ("audio_card".equals(el.type) || "radar".equals(el.type)) {
                    cStart = 0xFF0369A1; cEnd = 0xFF0EA5E9;
                }
                paint.setShader(new android.graphics.LinearGradient(
                        bar.left, bar.top, bar.right, bar.top, cStart, cEnd, android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRoundRect(bar, 6 * dp, 6 * dp, paint);
                paint.setShader(null);

                // Subtle top highlight edge for broadcast NLE depth
                linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setColor(sel ? 0xFFFFFFFF : 0x2EFFFFFF);
                linePaint.setStrokeWidth((sel ? 1.8f : 0.9f) * dp);
                canvas.drawRoundRect(bar, 6 * dp, 6 * dp, linePaint);
                linePaint.setStyle(Paint.Style.FILL);

                if (sel) {
                    paint.setColor(0x554CC2FF);
                    canvas.drawRoundRect(new RectF(bar.left, bar.top, Math.min(bar.right, bar.left + 11 * dp), bar.bottom), 6 * dp, 6 * dp, paint);
                    canvas.drawRoundRect(new RectF(Math.max(bar.left, bar.right - 11 * dp), bar.top, bar.right, bar.bottom), 6 * dp, 6 * dp, paint);
                    paint.setColor(Color.WHITE);
                    canvas.drawRoundRect(new RectF(bar.left + 3.5f * dp, bar.top + 6 * dp, bar.left + 6.5f * dp, bar.bottom - 6 * dp), 2 * dp, 2 * dp, paint);
                    canvas.drawRoundRect(new RectF(bar.right - 6.5f * dp, bar.top + 6 * dp, bar.right - 3.5f * dp, bar.bottom - 6 * dp), 2 * dp, 2 * dp, paint);
                }

                // Draw Element Keyframe gold diamonds inside clip bar
                for (ProjectModel.ElementKeyframe ekf : el.keyframes) {
                    float ekx = railW + ekf.timeSec * pxPerSec - scrollX;
                    if (ekx >= bar.left + 4 * dp && ekx <= bar.right - 4 * dp) {
                        drawDiamond(canvas, ekx, bar.centerY(), 4.5f * dp, 0xFFFFD54F);
                    }
                }

                canvas.save();
                canvas.clipRect(bar);
                textPaint.setColor(Color.WHITE);
                textPaint.setTypeface(KinePlotTheme.bodyBold(getContext()));
                textPaint.setTextSize(10f * dp);
                String safeTitle = el.title != null ? el.title : "";
                String lbl = String.format(Locale.US, "%.1fs · %s", el.startSec, safeTitle.toUpperCase(Locale.US));
                canvas.drawText(lbl, bar.left + (sel ? 14 : 9) * dp, bar.centerY() + 3.6f * dp, textPaint);
                canvas.restore();
            }

            paint.setColor(0xFF0D0F14);
            canvas.drawRect(0, ly, railW, ly + laneH, paint);
            drawGripDots(canvas, railW * 0.5f, ly + laneH * 0.5f);
        }
        canvas.restore();

        // 5. Left Rail Headers (Clean Crisp Vector Icons — zero crude emojis!)
        paint.setColor(0xFF0D0F14);
        canvas.drawRect(0, 0, railW, topTracksY, paint);
        linePaint.setColor(0x18FFFFFF);
        canvas.drawLine(railW, 0, railW, h, linePaint);

        drawGripDots(canvas, railW * 0.5f, rulerH * 0.5f);
        android.graphics.drawable.Drawable camIc = VectorIcons.create("video", 0xFF4CC2FF, dp);
        int icSz = Math.round(14 * dp);
        int icL = Math.round(railW * 0.5f - icSz * 0.5f);
        int camT = Math.round(camY + camRowH * 0.5f - icSz * 0.5f);
        camIc.setBounds(icL, camT, icL + icSz, camT + icSz);
        camIc.draw(canvas);

        android.graphics.drawable.Drawable micIc = VectorIcons.create("mic", 0xFF4ADE80, dp);
        int micT = Math.round(voY + voRowH * 0.5f - icSz * 0.5f);
        micIc.setBounds(icL, micT, icL + icSz, micT + icSz);
        micIc.draw(canvas);

        // 6. Glowing Crimson Playhead Needle
        float phX = railW + currentTimeSec * pxPerSec - scrollX;
        if (phX >= railW && phX <= w) {
            paint.setColor(0x38F24C4F);
            canvas.drawRect(phX - 3.5f * dp, 0, phX + 3.5f * dp, h, paint);
            paint.setColor(0xFFF24C4F);
            canvas.drawRect(phX - 1f * dp, 0, phX + 1f * dp, h, paint);
            Path tri = new Path();
            tri.moveTo(phX - 6.5f * dp, 0);
            tri.lineTo(phX + 6.5f * dp, 0);
            tri.lineTo(phX + 6.5f * dp, 4f * dp);
            tri.lineTo(phX, 11f * dp);
            tri.lineTo(phX - 6.5f * dp, 4f * dp);
            tri.close();
            canvas.drawPath(tri, paint);
        }
    }

    private void drawDiamond(Canvas c, float cx, float cy, float r, int color) {
        Path d = new Path();
        d.moveTo(cx, cy - r); d.lineTo(cx + r, cy); d.lineTo(cx, cy + r); d.lineTo(cx - r, cy); d.close();
        paint.setColor(color); c.drawPath(d, paint);
        linePaint.setStyle(Paint.Style.STROKE); linePaint.setColor(Color.WHITE); linePaint.setStrokeWidth(1.1f * dp);
        c.drawPath(d, linePaint);
        linePaint.setStyle(Paint.Style.FILL);
    }

    private void drawGripDots(Canvas c, float cx, float cy) {
        paint.setColor(0xFF5D6A82);
        float r = 1.4f * dp;
        for (int row = -1; row <= 1; row++) {
            c.drawCircle(cx - 3.2f * dp, cy + row * 4.5f * dp, r, paint);
            c.drawCircle(cx + 3.2f * dp, cy + row * 4.5f * dp, r, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (project == null) return false;
        scaleDetector.onTouchEvent(ev);
        if (scaleDetector.isInProgress()) {
            touchMode = MODE_NONE;
            return true;
        }
        float x = ev.getX(), y = ev.getY();
        float topTracksY = rulerH + camRowH + voRowH;

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = x; downY = lastY = y;
                touchMode = MODE_NONE; activeClip = null; activeAudio = null; dragTargetLaneIdx = -1;

                // Left rail quick-open shortcuts (Camera track -> Camera Studio, Audio track -> Audio Mixer)
                if (x < railW) {
                    if (y >= rulerH && y < rulerH + camRowH) {
                        if (listener != null) listener.onTrackRailTapped("camera");
                        return true;
                    }
                    if (y >= rulerH + camRowH && y < topTracksY) {
                        if (listener != null) listener.onTrackRailTapped("audio");
                        return true;
                    }
                    touchMode = MODE_SCROLL;
                    return true;
                }

                // Ruler & Camera row -> Scrub
                if (y < rulerH + camRowH && x >= railW) { touchMode = MODE_SCRUB; scrubToX(x); return true; }

                // Audio / VO track -> Select, Drag, or Trim AudioClip (or scrub empty space)
                if (y >= rulerH + camRowH && y < topTracksY && x >= railW) {
                    float tAtX = (x - railW + scrollX) / pxPerSec;
                    for (int ai = project.audioClips.size() - 1; ai >= 0; ai--) {
                        ProjectModel.AudioClip ac = project.audioClips.get(ai);
                        if (tAtX >= ac.startSec - 0.15f && tAtX <= ac.endSec + 0.15f) {
                            activeAudio = ac; selectedAudioId = ac.id; selectedId = null;
                            origStartSec = ac.startSec; origEndSec = ac.endSec; origAudioOffset = ac.sourceOffset;
                            float x1 = railW + ac.startSec * pxPerSec - scrollX;
                            float x2 = railW + ac.endSec * pxPerSec - scrollX;
                            if (Math.abs(x - x1) < 16 * dp) touchMode = MODE_TRIM_AUDIO_LEFT;
                            else if (Math.abs(x - x2) < 16 * dp) touchMode = MODE_TRIM_AUDIO_RIGHT;
                            else touchMode = MODE_DRAG_AUDIO;
                            if (listener != null) listener.onAudioClipSelected(ac);
                            invalidate();
                            return true;
                        }
                    }
                    touchMode = MODE_SCRUB; scrubToX(x); return true;
                }

                if (y >= topTracksY && x >= railW) {
                    int li = (int) Math.floor((y - topTracksY + scrollY) / laneH);
                    if (li >= 0 && li < laneOrder.size()) {
                        String laneId = laneOrder.get(li);
                        float tAtX = (x - railW + scrollX) / pxPerSec;
                        for (ProjectModel.BoardElement el : project.elements) {
                            if (laneId.equals(el.trackLaneId) && tAtX >= el.startSec - 0.15f && tAtX <= el.endSec + 0.15f) {
                                activeClip = el; selectedId = el.id; selectedAudioId = null;
                                origStartSec = el.startSec; origEndSec = el.endSec; dragTargetLaneIdx = li;
                                float x1 = railW + el.startSec * pxPerSec - scrollX;
                                float x2 = railW + el.endSec * pxPerSec - scrollX;
                                if (Math.abs(x - x1) < 16 * dp) touchMode = MODE_TRIM_LEFT;
                                else if (Math.abs(x - x2) < 16 * dp) touchMode = MODE_TRIM_RIGHT;
                                else touchMode = MODE_DRAG_CLIP;
                                if (listener != null) listener.onElementSelected(el);
                                invalidate();
                                return true;
                            }
                        }
                    }
                    touchMode = MODE_SCROLL; return true;
                }
                touchMode = MODE_SCROLL; return true;

            case MotionEvent.ACTION_MOVE:
                if (ev.getPointerCount() > 1) return true;
                float dx = x - lastX, dy = y - lastY;
                lastX = x; lastY = y;
                if (touchMode == MODE_SCRUB) { scrubToX(x); }
                else if (touchMode == MODE_SCROLL) {
                    float maxScrollX = Math.max(0f, (project.durationSec + 2f) * pxPerSec - (getWidth() - railW));
                    scrollX = Math.max(0f, Math.min(maxScrollX, scrollX - dx));
                    float maxScrollY = Math.max(0f, laneOrder.size() * laneH - (getHeight() - topTracksY));
                    scrollY = Math.max(0f, Math.min(maxScrollY, scrollY - dy));
                    invalidate();
                } else if (touchMode == MODE_DRAG_CLIP && activeClip != null) {
                    float dt = (x - downX) / pxPerSec;
                    float dur = origEndSec - origStartSec;
                    float candStart = origStartSec + dt;
                    if (snapEnabled) candStart = Math.round(candStart * 10f) / 10f;
                    float[] clamped = clampNoOverlapMove(activeClip, activeClip.trackLaneId, candStart, dur);
                    activeClip.startSec = clamped[0]; activeClip.endSec = clamped[1];
                    int targetLi = (int) Math.floor((y - topTracksY + scrollY) / laneH);
                    dragTargetLaneIdx = Math.max(0, Math.min(laneOrder.size() - 1, targetLi));
                    invalidate();
                } else if (touchMode == MODE_TRIM_LEFT && activeClip != null) {
                    float cand = Math.max(0f, Math.min(activeClip.endSec - 0.3f, origStartSec + (x - downX) / pxPerSec));
                    if (snapEnabled) cand = Math.round(cand * 10f) / 10f;
                    if (!wouldOverlap(activeClip, activeClip.trackLaneId, cand, activeClip.endSec)) activeClip.startSec = cand;
                    invalidate();
                } else if (touchMode == MODE_TRIM_RIGHT && activeClip != null) {
                    float cand = Math.max(activeClip.startSec + 0.3f, Math.min(project.durationSec, origEndSec + (x - downX) / pxPerSec));
                    if (snapEnabled) cand = Math.round(cand * 10f) / 10f;
                    if (!wouldOverlap(activeClip, activeClip.trackLaneId, activeClip.startSec, cand)) activeClip.endSec = cand;
                    invalidate();
                } else if (touchMode == MODE_DRAG_AUDIO && activeAudio != null) {
                    float dt = (x - downX) / pxPerSec;
                    float dur = Math.max(0.15f, origEndSec - origStartSec);
                    float candStart = Math.max(0f, Math.min(Math.max(0f, project.durationSec - dur), origStartSec + dt));
                    if (snapEnabled) candStart = Math.round(candStart * 10f) / 10f;
                    activeAudio.startSec = candStart;
                    activeAudio.endSec = candStart + dur;
                    invalidate();
                } else if (touchMode == MODE_TRIM_AUDIO_LEFT && activeAudio != null) {
                    float cand = Math.max(0f, Math.min(activeAudio.endSec - 0.2f, origStartSec + (x - downX) / pxPerSec));
                    if (snapEnabled) cand = Math.round(cand * 10f) / 10f;
                    activeAudio.startSec = cand;
                    activeAudio.sourceOffset = Math.max(0f, origAudioOffset + (cand - origStartSec) * Math.max(0.5f, activeAudio.speed));
                    invalidate();
                } else if (touchMode == MODE_TRIM_AUDIO_RIGHT && activeAudio != null) {
                    float cand = Math.max(activeAudio.startSec + 0.2f, Math.min(project.durationSec, origEndSec + (x - downX) / pxPerSec));
                    if (snapEnabled) cand = Math.round(cand * 10f) / 10f;
                    activeAudio.endSec = cand;
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (touchMode == MODE_DRAG_CLIP && activeClip != null && dragTargetLaneIdx >= 0 && dragTargetLaneIdx < laneOrder.size()) {
                    int origLi = laneOrder.indexOf(activeClip.trackLaneId);
                    if (dragTargetLaneIdx != origLi) {
                        String targetLane = laneOrder.get(dragTargetLaneIdx);
                        activeClip.trackLaneId = !wouldOverlap(activeClip, targetLane, activeClip.startSec, activeClip.endSec)
                                ? targetLane : ("lane_" + System.currentTimeMillis());
                        activeClip.layerOrder = Math.max(0, laneOrder.size() - dragTargetLaneIdx);
                        normalizeLayerOrders();
                        rebuildLanes();
                    }
                }
                if ((touchMode == MODE_DRAG_CLIP || touchMode == MODE_TRIM_LEFT || touchMode == MODE_TRIM_RIGHT
                        || touchMode == MODE_DRAG_AUDIO || touchMode == MODE_TRIM_AUDIO_LEFT || touchMode == MODE_TRIM_AUDIO_RIGHT)
                        && listener != null) {
                    listener.onTimelineModified();
                }
                touchMode = MODE_NONE; activeClip = null; activeAudio = null; dragTargetLaneIdx = -1;
                invalidate();
                return true;
        }
        return true;
    }

    private void scrubToX(float x) {
        currentTimeSec = Math.max(0f, Math.min(project.durationSec, (x - railW + scrollX) / pxPerSec));
        if (listener != null) listener.onTimeScrubbed(currentTimeSec);
        invalidate();
    }

    private ProjectModel.BoardElement findById(String id) {
        for (ProjectModel.BoardElement e : project.elements) if (id.equals(e.id)) return e;
        return null;
    }
}
