package com.kineplot.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import com.kineplot.studio.model.ProjectModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Native 60fps Multi-Layer Timeline View matching KinePlot's exact visual layout:
 * - Time ruler with red playhead + triangle handle
 * - Camera Keyframe diamond track + Audio/VO track
 * - Slim 34dp left dragger rail
 * - Independent vertical drag of any split clip across layers
 * - Strict same-layer zero-overlap collision guard on horizontal drag & trim
 */
public class TimelineView extends View {

    public interface Listener {
        void onTimeScrubbed(float timeSec);
        void onElementSelected(ProjectModel.BoardElement el);
        void onTimelineModified();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private ProjectModel.Project project;
    private float currentTimeSec = 0f;
    private String selectedId = null;
    private boolean snapEnabled = true;
    private Listener listener;

    private float dp;
    private float railW;
    private float rulerH;
    private float camRowH;
    private float voRowH;
    private float laneH;
    private float pxPerSec;
    private float scrollX = 0f;
    private float scrollY = 0f;

    private List<String> laneOrder = new ArrayList<>();

    // Touch state
    private static final int MODE_NONE = 0;
    private static final int MODE_SCRUB = 1;
    private static final int MODE_SCROLL = 2;
    private static final int MODE_DRAG_CLIP = 3;
    private static final int MODE_TRIM_LEFT = 4;
    private static final int MODE_TRIM_RIGHT = 5;

    private int touchMode = MODE_NONE;
    private float downX, downY, lastX, lastY;
    private ProjectModel.BoardElement activeClip = null;
    private float origStartSec, origEndSec;
    private int dragTargetLaneIdx = -1;

    public TimelineView(Context context) {
        super(context);
        dp = context.getResources().getDisplayMetrics().density;
        railW = 34f * dp;
        rulerH = 26f * dp;
        camRowH = 30f * dp;
        voRowH = 26f * dp;
        laneH = 34f * dp;
        pxPerSec = 56f * dp;
    }

    public void setListener(Listener l) { this.listener = l; }
    public void setProject(ProjectModel.Project p) { this.project = p; rebuildLanes(); invalidate(); }
    public void setCurrentTime(float t) { this.currentTimeSec = t; invalidate(); }
    public void setSelectedId(String id) { this.selectedId = id; invalidate(); }
    public void setSnapEnabled(boolean s) { this.snapEnabled = s; }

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
        // Check zero-overlap on target lane; if occupied at this time range, detach into a fresh layer between them
        if (wouldOverlap(sel, targetLane, sel.startSec, sel.endSec)) {
            sel.trackLaneId = "lane_" + System.currentTimeMillis();
        } else {
            sel.trackLaneId = targetLane;
        }
        // Reassign layerOrder cleanly from top (highest) to bottom (lowest)
        int maxOrder = project.elements.size() + 2;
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
        for (int i = 0; i < project.elements.size(); i++) {
            project.elements.get(i).layerOrder = i;
        }
    }

    private boolean wouldOverlap(ProjectModel.BoardElement moving, String laneId, float candStart, float candEnd) {
        for (ProjectModel.BoardElement o : project.elements) {
            if (o == moving) continue;
            if (!laneId.equals(o.trackLaneId)) continue;
            if (candStart < o.endSec - 0.02f && candEnd > o.startSec + 0.02f) {
                return true;
            }
        }
        return false;
    }

    private float[] clampNoOverlapMove(ProjectModel.BoardElement moving, String laneId, float candStart, float dur) {
        float minStart = 0f;
        float maxStart = Math.max(0f, project.durationSec - dur);
        float s = Math.max(minStart, Math.min(maxStart, candStart));
        float e = s + dur;
        for (ProjectModel.BoardElement o : project.elements) {
            if (o == moving || !laneId.equals(o.trackLaneId)) continue;
            if (s < o.endSec - 0.01f && e > o.startSec + 0.01f) {
                // Push cleanly to whichever side we came from
                if (origStartSec + (origEndSec - origStartSec) * 0.5f <= o.startSec + (o.endSec - o.startSec) * 0.5f) {
                    e = Math.min(e, o.startSec);
                    s = Math.max(0f, e - dur);
                } else {
                    s = Math.max(s, o.endSec);
                    e = Math.min(project.durationSec, s + dur);
                    s = Math.max(0f, e - dur);
                }
            }
        }
        // Final hard check
        if (wouldOverlap(moving, laneId, s, s + dur)) {
            return new float[]{moving.startSec, moving.endSec};
        }
        return new float[]{s, s + dur};
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Background
        canvas.drawColor(0xFF090C12);
        if (project == null) return;
        rebuildLanes();

        float topTracksY = rulerH + camRowH + voRowH;

        // 1. Ruler Bar
        paint.reset(); paint.setColor(0xFF101520);
        canvas.drawRect(0, 0, w, rulerH, paint);
        linePaint.reset(); linePaint.setColor(0xFF1F2736); linePaint.setStrokeWidth(1f * dp);
        canvas.drawLine(0, rulerH, w, rulerH, linePaint);

        textPaint.reset(); textPaint.setAntiAlias(true);
        textPaint.setColor(0xFF8C97AC); textPaint.setTextSize(10f * dp);
        textPaint.setTypeface(Typeface.MONOSPACE);

        int maxSec = (int) Math.ceil(project.durationSec) + 2;
        for (int sec = 0; sec <= maxSec; sec++) {
            float sx = railW + sec * pxPerSec - scrollX;
            if (sx < railW - 20 * dp || sx > w + 20 * dp) continue;
            canvas.drawLine(sx, rulerH - 8 * dp, sx, rulerH, linePaint);
            canvas.drawText(sec + "s", sx + 3 * dp, rulerH - 10 * dp, textPaint);
        }

        // 2. Camera Keyframe Track Row
        float camY = rulerH;
        paint.setColor(0xFF0D121B);
        canvas.drawRect(railW, camY, w, camY + camRowH, paint);
        canvas.drawLine(0, camY + camRowH, w, camY + camRowH, linePaint);
        for (ProjectModel.CameraKeyframe kf : project.cameraKeyframes) {
            float kx = railW + kf.timeSec * pxPerSec - scrollX;
            if (kx < railW || kx > w) continue;
            float ky = camY + camRowH * 0.5f;
            boolean near = Math.abs(kf.timeSec - currentTimeSec) < 0.15f;
            float r = 6.5f * dp;
            Path diamond = new Path();
            diamond.moveTo(kx, ky - r);
            diamond.lineTo(kx + r, ky);
            diamond.lineTo(kx, ky + r);
            diamond.lineTo(kx - r, ky);
            diamond.close();
            paint.setColor(near ? 0xFFFFCA28 : 0xFF4FC3F7);
            canvas.drawPath(diamond, paint);
            linePaint.setStyle(Paint.Style.STROKE); linePaint.setColor(Color.WHITE); linePaint.setStrokeWidth(1.2f * dp);
            canvas.drawPath(diamond, linePaint);
            linePaint.setStyle(Paint.Style.FILL);
        }

        // 3. Audio / VO Track Row
        float voY = rulerH + camRowH;
        paint.setColor(0xFF0A1412);
        canvas.drawRect(railW, voY, w, voY + voRowH, paint);
        linePaint.setColor(0xFF1F2736); linePaint.setStrokeWidth(1f * dp);
        canvas.drawLine(0, voY + voRowH, w, voY + voRowH, linePaint);

        // 4. Element Lanes
        canvas.save();
        canvas.clipRect(0, topTracksY, w, h);
        for (int li = 0; li < laneOrder.size(); li++) {
            String laneId = laneOrder.get(li);
            float ly = topTracksY + li * laneH - scrollY;
            if (ly + laneH < topTracksY || ly > h) continue;

            // Highlight target lane during vertical drag
            if (touchMode == MODE_DRAG_CLIP && dragTargetLaneIdx == li) {
                paint.setColor(0x3342A5F5);
                canvas.drawRect(railW, ly, w, ly + laneH, paint);
            } else {
                paint.setColor((li % 2 == 0) ? 0xFF0B0E15 : 0xFF0E121B);
                canvas.drawRect(railW, ly, w, ly + laneH, paint);
            }
            linePaint.setColor(0xFF1A202D);
            canvas.drawLine(0, ly + laneH, w, ly + laneH, linePaint);

            // Draw all clips belonging to this lane
            for (ProjectModel.BoardElement el : project.elements) {
                if (!laneId.equals(el.trackLaneId)) continue;
                float x1 = railW + el.startSec * pxPerSec - scrollX;
                float x2 = railW + el.endSec * pxPerSec - scrollX;
                if (x2 < railW || x1 > w) continue;

                RectF bar = new RectF(Math.max(railW + 1, x1), ly + 3 * dp, Math.min(w, x2), ly + laneH - 3 * dp);
                boolean sel = el.id.equals(selectedId);
                paint.setColor(sel ? 0xFFE53935 : 0xFFB71C1C);
                if ("video".equals(el.type)) paint.setColor(sel ? 0xFF1E88E5 : 0xFF1565C0);
                else if ("image".equals(el.type)) paint.setColor(sel ? 0xFF00897B : 0xFF00695C);
                canvas.drawRoundRect(bar, 5 * dp, 5 * dp, paint);

                if (sel) {
                    linePaint.setStyle(Paint.Style.STROKE);
                    linePaint.setColor(Color.WHITE);
                    linePaint.setStrokeWidth(1.6f * dp);
                    canvas.drawRoundRect(bar, 5 * dp, 5 * dp, linePaint);
                    linePaint.setStyle(Paint.Style.FILL);
                    // Trim handles
                    paint.setColor(Color.WHITE);
                    canvas.drawRoundRect(new RectF(bar.left + 2 * dp, bar.top + 6 * dp, bar.left + 5 * dp, bar.bottom - 6 * dp), 2 * dp, 2 * dp, paint);
                    canvas.drawRoundRect(new RectF(bar.right - 5 * dp, bar.top + 6 * dp, bar.right - 2 * dp, bar.bottom - 6 * dp), 2 * dp, 2 * dp, paint);
                }

                // Clip label
                canvas.save();
                canvas.clipRect(bar);
                textPaint.setColor(Color.WHITE);
                textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
                textPaint.setTextSize(10.5f * dp);
                String lbl = String.format("%.1fs • %s", el.startSec, el.title.toUpperCase());
                canvas.drawText(lbl, bar.left + 9 * dp, bar.centerY() + 4 * dp, textPaint);
                canvas.restore();
            }

            // Slim 34dp left dragger handle cell (⋮⋮)
            paint.setColor(0xFF111622);
            canvas.drawRect(0, ly, railW, ly + laneH, paint);
            drawGripDots(canvas, railW * 0.5f, ly + laneH * 0.5f);
        }
        canvas.restore();

        // 5. Left rail headers for Ruler, Camera, VO
        paint.setColor(0xFF111622);
        canvas.drawRect(0, 0, railW, topTracksY, paint);
        linePaint.setColor(0xFF232C3D);
        canvas.drawLine(railW, 0, railW, h, linePaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(12f * dp);
        textPaint.setColor(0xFFB0BEC5);
        canvas.drawText("⋮⋮", railW * 0.5f, rulerH * 0.68f, textPaint);
        canvas.drawText("🎥", railW * 0.5f, camY + camRowH * 0.68f, textPaint);
        canvas.drawText("🎙", railW * 0.5f, voY + voRowH * 0.68f, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);

        // 6. Red Playhead Line + Top Triangle
        float phX = railW + currentTimeSec * pxPerSec - scrollX;
        if (phX >= railW && phX <= w) {
            paint.setColor(0xFFFF4D4D);
            canvas.drawRect(phX - 1f * dp, 0, phX + 1f * dp, h, paint);
            Path tri = new Path();
            tri.moveTo(phX - 6 * dp, 0);
            tri.lineTo(phX + 6 * dp, 0);
            tri.lineTo(phX, 9 * dp);
            tri.close();
            canvas.drawPath(tri, paint);
        }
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
        float x = ev.getX();
        float y = ev.getY();
        float topTracksY = rulerH + camRowH + voRowH;

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = x;
                downY = lastY = y;
                touchMode = MODE_NONE;
                activeClip = null;
                dragTargetLaneIdx = -1;

                if (y < topTracksY && x >= railW) {
                    touchMode = MODE_SCRUB;
                    scrubToX(x);
                    return true;
                }

                if (y >= topTracksY && x >= railW) {
                    int li = (int) Math.floor((y - topTracksY + scrollY) / laneH);
                    if (li >= 0 && li < laneOrder.size()) {
                        String laneId = laneOrder.get(li);
                        float tAtX = (x - railW + scrollX) / pxPerSec;
                        for (ProjectModel.BoardElement el : project.elements) {
                            if (laneId.equals(el.trackLaneId) && tAtX >= el.startSec - 0.15f && tAtX <= el.endSec + 0.15f) {
                                activeClip = el;
                                selectedId = el.id;
                                origStartSec = el.startSec;
                                origEndSec = el.endSec;
                                dragTargetLaneIdx = li;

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
                    touchMode = MODE_SCROLL;
                    return true;
                }
                touchMode = MODE_SCROLL;
                return true;

            case MotionEvent.ACTION_MOVE:
                float dx = x - lastX;
                float dy = y - lastY;
                lastX = x; lastY = y;

                if (touchMode == MODE_SCRUB) {
                    scrubToX(x);
                } else if (touchMode == MODE_SCROLL) {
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
                    activeClip.startSec = clamped[0];
                    activeClip.endSec = clamped[1];

                    // Track vertical target lane for independent split-clip layer shifting
                    int targetLi = (int) Math.floor((y - topTracksY + scrollY) / laneH);
                    dragTargetLaneIdx = Math.max(0, Math.min(laneOrder.size() - 1, targetLi));
                    invalidate();
                } else if (touchMode == MODE_TRIM_LEFT && activeClip != null) {
                    float dt = (x - downX) / pxPerSec;
                    float cand = Math.max(0f, Math.min(activeClip.endSec - 0.3f, origStartSec + dt));
                    if (snapEnabled) cand = Math.round(cand * 10f) / 10f;
                    if (!wouldOverlap(activeClip, activeClip.trackLaneId, cand, activeClip.endSec)) {
                        activeClip.startSec = cand;
                    }
                    invalidate();
                } else if (touchMode == MODE_TRIM_RIGHT && activeClip != null) {
                    float dt = (x - downX) / pxPerSec;
                    float cand = Math.max(activeClip.startSec + 0.3f, Math.min(project.durationSec, origEndSec + dt));
                    if (snapEnabled) cand = Math.round(cand * 10f) / 10f;
                    if (!wouldOverlap(activeClip, activeClip.trackLaneId, activeClip.startSec, cand)) {
                        activeClip.endSec = cand;
                    }
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (touchMode == MODE_DRAG_CLIP && activeClip != null && dragTargetLaneIdx >= 0 && dragTargetLaneIdx < laneOrder.size()) {
                    int origLi = laneOrder.indexOf(activeClip.trackLaneId);
                    if (dragTargetLaneIdx != origLi) {
                        String targetLane = laneOrder.get(dragTargetLaneIdx);
                        if (!wouldOverlap(activeClip, targetLane, activeClip.startSec, activeClip.endSec)) {
                            activeClip.trackLaneId = targetLane;
                        } else {
                            // Detach into its own clean lane so zero overlap is guaranteed
                            activeClip.trackLaneId = "lane_" + System.currentTimeMillis();
                        }
                        // Update layerOrder so visual z-order matches timeline position
                        activeClip.layerOrder = Math.max(0, laneOrder.size() - dragTargetLaneIdx);
                        normalizeLayerOrders();
                        rebuildLanes();
                    }
                }
                if ((touchMode == MODE_DRAG_CLIP || touchMode == MODE_TRIM_LEFT || touchMode == MODE_TRIM_RIGHT) && listener != null) {
                    listener.onTimelineModified();
                }
                touchMode = MODE_NONE;
                activeClip = null;
                dragTargetLaneIdx = -1;
                invalidate();
                return true;
        }
        return true;
    }

    private void scrubToX(float x) {
        float t = (x - railW + scrollX) / pxPerSec;
        currentTimeSec = Math.max(0f, Math.min(project.durationSec, t));
        if (listener != null) listener.onTimeScrubbed(currentTimeSec);
        invalidate();
    }

    private ProjectModel.BoardElement findById(String id) {
        for (ProjectModel.BoardElement e : project.elements) {
            if (id.equals(e.id)) return e;
        }
        return null;
    }
}
