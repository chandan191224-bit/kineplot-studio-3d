package com.kineplot.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.kineplot.studio.engine.BoardRenderer;
import com.kineplot.studio.model.ProjectModel;

public class StageView extends View {

    public interface Listener {
        void onElementSelected(ProjectModel.BoardElement el);
        void onBoardModified();
        void onCameraModified(ProjectModel.CameraState cam);
        void onYarnConnected(ProjectModel.BoardElement from, ProjectModel.BoardElement to);
        void onSketchCompleted(java.util.List<Float> worldPoints);
    }

    private final BoardRenderer renderer;
    private ProjectModel.Project project;
    private ProjectModel.CameraState activeCam = new ProjectModel.CameraState();
    private float currentTimeSec = 0f;
    private String selectedId = null;
    private String toolMode = "select";
    private boolean showGuides = false;
    private boolean lock2D = false;
    private boolean camViewMode = true;
    private boolean isPlayingPreview = false;
    private Listener listener;
    private final android.graphics.Paint hudBgPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Paint hudTxtPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF hudRect = new android.graphics.RectF();

    private float lastX, lastY, downX, downY;
    private boolean isDraggingElement = false;
    private boolean isPanningCam = false;
    private int activeHandle = BoardRenderer.HANDLE_NONE;
    private float origW, origH, origRot, origAngle;
    private ProjectModel.BoardElement yarnSource = null;
    private final java.util.List<Float> liveSketchPts = new java.util.ArrayList<>();
    private final android.graphics.Paint sketchPreviewPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

    private final ScaleGestureDetector scaleDetector;

    public StageView(Context context) {
        super(context);
        this.renderer = new BoardRenderer(context);
        this.renderer.setOnAsyncFrameReady(this::postInvalidate);
        setLayerType(LAYER_TYPE_HARDWARE, null);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                if (project == null) return false;
                float f = detector.getScaleFactor();
                if (Float.isNaN(f) || Float.isInfinite(f) || f <= 0.05f || f > 10f) return false;
                float fx = detector.getFocusX();
                float fy = detector.getFocusY();
                // Focal-centered TRUE INFINITE ZOOM (0.001x to 50,000x!)
                float[] before = renderer.screenToBoard(fx, fy, getWidth(), getHeight(), project, activeCam);
                activeCam.zoom = Math.max(0.001f, Math.min(50000f, activeCam.zoom * f));
                float[] after = renderer.screenToBoard(fx, fy, getWidth(), getHeight(), project, activeCam);
                if (Float.isFinite(before[0]) && Float.isFinite(after[0])) {
                    activeCam.posX += (before[0] - after[0]);
                    activeCam.posY += (before[1] - after[1]);
                }
                if (project.cameraKeyframes.isEmpty()) project.baseCamera = activeCam.copy();
                if (listener != null) listener.onCameraModified(activeCam);
                invalidate();
                return true;
            }
        });
    }

    public void setListener(Listener l) { this.listener = l; }
    public void setProject(ProjectModel.Project p) {
        this.project = p;
        if (p != null) {
            this.activeCam = p.evaluateCamera(currentTimeSec, isPlayingPreview);
            this.lock2D = p.lock2D;
        }
        invalidate();
    }
    public void setPlaying(boolean playing) {
        this.isPlayingPreview = playing;
        if (project != null && camViewMode) this.activeCam = project.evaluateCamera(currentTimeSec, playing);
        invalidate();
    }
    public void setCurrentTime(float t) {
        this.currentTimeSec = t;
        if (project != null && camViewMode) {
            this.activeCam = project.evaluateCamera(t, isPlayingPreview);
        }
        invalidate();
    }
    public void setCameraState(ProjectModel.CameraState cam) {
        this.activeCam = cam.copy();
        if (project != null && project.cameraKeyframes.isEmpty()) project.baseCamera = this.activeCam.copy();
        invalidate();
    }
    public ProjectModel.CameraState getCameraState() { return activeCam; }
    public void setSelectedId(String id) { this.selectedId = id; invalidate(); }
    public void setToolMode(String mode) { this.toolMode = mode; yarnSource = null; invalidate(); }
    public void setShowGuides(boolean g) { this.showGuides = g; invalidate(); }
    public void setLock2D(boolean l) { this.lock2D = l; }
    public void setCamViewMode(boolean c) {
        this.camViewMode = c;
        if (c && project != null) activeCam = project.evaluateCamera(currentTimeSec, isPlayingPreview);
        invalidate();
    }
    public void releaseCaches() { renderer.releaseMediaCaches(); }
    public void invalidateVideoCache(String uri) { renderer.invalidateVideoCache(uri); }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (project == null || getWidth() <= 0 || getHeight() <= 0) return;
        renderer.renderFrame(canvas, getWidth(), getHeight(), project, activeCam, currentTimeSec, selectedId, showGuides, false, isPlayingPreview && camViewMode);
        float dp = getResources().getDisplayMetrics().density;
        if ("sketch".equals(toolMode) && liveSketchPts.size() >= 4) {
            float effScale = renderer.getEffectiveScale(getWidth(), getHeight(), project, activeCam);
            sketchPreviewPaint.setStyle(android.graphics.Paint.Style.STROKE);
            sketchPreviewPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            sketchPreviewPaint.setStrokeWidth(3.5f * dp / Math.max(1e-5f, effScale));
            sketchPreviewPaint.setColor(0xFFE5383B);
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(liveSketchPts.get(0), liveSketchPts.get(1));
            for (int i = 2; i < liveSketchPts.size(); i += 2) p.lineTo(liveSketchPts.get(i), liveSketchPts.get(i + 1));
            canvas.save();
            canvas.concat(renderer.buildBoardMatrix(getWidth(), getHeight(), project, activeCam));
            canvas.drawPath(p, sketchPreviewPaint);
            canvas.restore();
        }
        // Subtle Live Infinite-Zoom & 3D Camera Telemetry Badge (Bottom-Left)
        String hud = project.is3D
                ? String.format(java.util.Locale.US, "%s · Z:%d", ProUiWidgets.formatZoom(activeCam.zoom), Math.round(activeCam.depthZ))
                : ProUiWidgets.formatZoom(activeCam.zoom);
        hudTxtPaint.setColor(0xCCBAE6FD);
        hudTxtPaint.setTextSize(9.5f * dp);
        hudTxtPaint.setTypeface(android.graphics.Typeface.MONOSPACE);
        float tw = hudTxtPaint.measureText(hud);
        float px = 8f * dp, py = getHeight() - 8f * dp;
        hudBgPaint.setColor(0xA807090F);
        hudRect.set(px, py - 18f * dp, px + tw + 14f * dp, py);
        canvas.drawRoundRect(hudRect, 6f * dp, 6f * dp, hudBgPaint);
        canvas.drawText(hud, px + 7f * dp, py - 5.5f * dp, hudTxtPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (project == null) return false;
        scaleDetector.onTouchEvent(ev);
        if (scaleDetector.isInProgress()) {
            isDraggingElement = false;
            isPanningCam = false;
            activeHandle = BoardRenderer.HANDLE_NONE;
            return true;
        }

        float x = ev.getX();
        float y = ev.getY();

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = x; downY = lastY = y;
                isDraggingElement = false;
                isPanningCam = false;
                activeHandle = BoardRenderer.HANDLE_NONE;

                if ("sketch".equals(toolMode)) {
                    liveSketchPts.clear();
                    float[] bp = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                    liveSketchPts.add(bp[0]); liveSketchPts.add(bp[1]);
                    invalidate();
                    return true;
                }
                if ("pan".equals(toolMode) || "orbit".equals(toolMode)) {
                    isPanningCam = true;
                    return true;
                }

                // Check on-stage resize/rotate gizmo handles on currently selected element first!
                boolean locked2DIn3D = (lock2D || project.lock2D) && project.is3D;
                if ("select".equals(toolMode) && selectedId != null && !locked2DIn3D) {
                    ProjectModel.BoardElement curSel = findById(selectedId);
                    if (curSel != null && !curSel.locked) {
                        int h = renderer.hitTestHandle(x, y, getWidth(), getHeight(), project, activeCam, curSel, currentTimeSec);
                        if (h != BoardRenderer.HANDLE_NONE) {
                            activeHandle = h;
                            origW = curSel.width;
                            origH = curSel.height;
                            origRot = curSel.rotation;
                            float[] bp = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                            float[] tr = curSel.evaluateTransform(currentTimeSec);
                            origAngle = (float) Math.toDegrees(Math.atan2(bp[1] - tr[1], bp[0] - tr[0]));
                            return true;
                        }
                    }
                }

                ProjectModel.BoardElement hit = renderer.hitTest(x, y, getWidth(), getHeight(), project, activeCam, currentTimeSec);
                if ("yarn".equals(toolMode)) {
                    if (hit != null) {
                        if (yarnSource == null) {
                            yarnSource = hit; selectedId = hit.id;
                            if (listener != null) listener.onElementSelected(hit);
                        } else if (!yarnSource.id.equals(hit.id)) {
                            if (listener != null) listener.onYarnConnected(yarnSource, hit);
                            yarnSource = null;
                        }
                        invalidate();
                    }
                    return true;
                }

                if (hit != null) {
                    selectedId = hit.id;
                    if (!hit.locked) isDraggingElement = true;
                    if (listener != null) listener.onElementSelected(hit);
                    invalidate();
                } else {
                    selectedId = null;
                    isPanningCam = true;
                    if (listener != null) listener.onElementSelected(null);
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                if (ev.getPointerCount() > 1) return true;
                float dx = x - lastX;
                float dy = y - lastY;
                lastX = x; lastY = y;

                if ("sketch".equals(toolMode)) {
                    float[] bp = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                    liveSketchPts.add(bp[0]); liveSketchPts.add(bp[1]);
                    invalidate();
                    return true;
                }
                boolean locked2DIn3DMove = (lock2D || project.lock2D) && project.is3D;
                if (activeHandle != BoardRenderer.HANDLE_NONE && selectedId != null && !locked2DIn3DMove) {
                    ProjectModel.BoardElement sel = findById(selectedId);
                    if (sel != null && !sel.locked) {
                        float[] bp = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                        float[] tr = sel.evaluateTransform(currentTimeSec);
                        if (activeHandle == BoardRenderer.HANDLE_ROTATE) {
                            float ang = (float) Math.toDegrees(Math.atan2(bp[1] - tr[1], bp[0] - tr[0]));
                            sel.rotation = origRot + (ang - origAngle);
                        } else {
                            // Infinite-scale unrotated local resize accounting for scale & 3D zScale!
                            float rdx = bp[0] - tr[0], rdy = bp[1] - tr[1];
                            double rad = Math.toRadians(-tr[3]);
                            float lx = (float) (rdx * Math.cos(rad) - rdy * Math.sin(rad));
                            float ly = (float) (rdx * Math.sin(rad) + rdy * Math.cos(rad));
                            float zScale = project.is3D ? Math.max(0.4f, 1f + (tr[2] / 800f)) : 1f;
                            float scDen = Math.max(0.02f, tr[4] * zScale);
                            float dW = Math.abs(lx) * 2f / scDen;
                            float dH = Math.abs(ly) * 2f / scDen;
                            if (Float.isFinite(dW)) sel.width = Math.max(4f, Math.min(1_000_000f, dW));
                            if (Float.isFinite(dH)) sel.height = Math.max(4f, Math.min(1_000_000f, dH));
                        }
                        invalidate();
                    }
                } else if (isDraggingElement && selectedId != null) {
                    ProjectModel.BoardElement sel = findById(selectedId);
                    if (sel != null && !sel.locked && !locked2DIn3DMove) {
                        float[] p0 = renderer.screenToBoard(x - dx, y - dy, getWidth(), getHeight(), project, activeCam);
                        float[] p1 = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                        float mdx = p1[0] - p0[0];
                        float mdy = p1[1] - p0[1];
                        if (Float.isFinite(mdx) && Float.isFinite(mdy)) {
                            if (sel.groupId != null && !sel.groupId.isEmpty()) {
                                for (ProjectModel.BoardElement ge : project.elements) {
                                    if (sel.groupId.equals(ge.groupId) && !ge.locked) {
                                        ge.x += mdx;
                                        ge.y += mdy;
                                    }
                                }
                            } else {
                                sel.x += mdx;
                                sel.y += mdy;
                                if (project.snapToGrid) {
                                    sel.x = Math.round(sel.x / 20f) * 20f;
                                    sel.y = Math.round(sel.y / 20f) * 20f;
                                }
                            }
                        }
                        invalidate();
                    }
                } else if (isPanningCam) {
                    if ("orbit".equals(toolMode) && !locked2DIn3DMove && project.is3D) {
                        activeCam.yawY = Math.max(-60f, Math.min(60f, activeCam.yawY + dx * 0.22f));
                        activeCam.pitchX = Math.max(-60f, Math.min(60f, activeCam.pitchX - dy * 0.22f));
                    } else {
                        // True 1:1 Infinite-Zoom World Panning using exact inverse screenToBoard delta!
                        float[] p0 = renderer.screenToBoard(x - dx, y - dy, getWidth(), getHeight(), project, activeCam);
                        float[] p1 = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                        if (Float.isFinite(p0[0]) && Float.isFinite(p1[0])) {
                            activeCam.posX -= (p1[0] - p0[0]);
                            activeCam.posY -= (p1[1] - p0[1]);
                        }
                    }
                    if (project.cameraKeyframes.isEmpty()) project.baseCamera = activeCam.copy();
                    if (listener != null) listener.onCameraModified(activeCam);
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if ("sketch".equals(toolMode) && liveSketchPts.size() >= 6) {
                    if (listener != null) listener.onSketchCompleted(new java.util.ArrayList<>(liveSketchPts));
                    liveSketchPts.clear();
                    invalidate();
                    return true;
                }
                liveSketchPts.clear();
                if ((isDraggingElement || activeHandle != BoardRenderer.HANDLE_NONE)
                        && (Math.abs(x - downX) > 4 || Math.abs(y - downY) > 4)) {
                    if (listener != null) listener.onBoardModified();
                }
                isDraggingElement = false;
                isPanningCam = false;
                activeHandle = BoardRenderer.HANDLE_NONE;
                return true;
        }
        return true;
    }

    private ProjectModel.BoardElement findById(String id) {
        if (project == null || id == null) return null;
        for (ProjectModel.BoardElement e : project.elements) if (id.equals(e.id)) return e;
        return null;
    }
}
