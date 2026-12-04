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
    private Listener listener;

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
                activeCam.zoom = Math.max(0.22f, Math.min(10.0f, activeCam.zoom * f));
                if (listener != null) listener.onCameraModified(activeCam);
                invalidate();
                return true;
            }
        });
    }

    public void setListener(Listener l) { this.listener = l; }
    public void setProject(ProjectModel.Project p) {
        this.project = p;
        if (p != null) this.activeCam = p.evaluateCamera(currentTimeSec);
        invalidate();
    }
    public void setCurrentTime(float t) {
        this.currentTimeSec = t;
        if (project != null && camViewMode) {
            this.activeCam = project.evaluateCamera(t);
        }
        invalidate();
    }
    public void setCameraState(ProjectModel.CameraState cam) { this.activeCam = cam.copy(); invalidate(); }
    public ProjectModel.CameraState getCameraState() { return activeCam; }
    public void setSelectedId(String id) { this.selectedId = id; invalidate(); }
    public void setToolMode(String mode) { this.toolMode = mode; yarnSource = null; invalidate(); }
    public void setShowGuides(boolean g) { this.showGuides = g; invalidate(); }
    public void setLock2D(boolean l) { this.lock2D = l; }
    public void setCamViewMode(boolean c) {
        this.camViewMode = c;
        if (c && project != null) activeCam = project.evaluateCamera(currentTimeSec);
        invalidate();
    }
    public void releaseCaches() { renderer.releaseMediaCaches(); }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (project == null || getWidth() <= 0 || getHeight() <= 0) return;
        renderer.renderFrame(canvas, getWidth(), getHeight(), project, activeCam, currentTimeSec, selectedId, showGuides, false);
        if ("sketch".equals(toolMode) && liveSketchPts.size() >= 4) {
            sketchPreviewPaint.setStyle(android.graphics.Paint.Style.STROKE);
            sketchPreviewPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            sketchPreviewPaint.setStrokeWidth(6f);
            sketchPreviewPaint.setColor(0xFFE5383B);
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(liveSketchPts.get(0), liveSketchPts.get(1));
            for (int i = 2; i < liveSketchPts.size(); i += 2) p.lineTo(liveSketchPts.get(i), liveSketchPts.get(i + 1));
            canvas.save();
            canvas.concat(renderer.buildBoardMatrix(getWidth(), getHeight(), project, activeCam));
            canvas.drawPath(p, sketchPreviewPaint);
            canvas.restore();
        }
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
                if ("select".equals(toolMode) && selectedId != null) {
                    ProjectModel.BoardElement curSel = findById(selectedId);
                    if (curSel != null && !curSel.locked) {
                        int h = renderer.hitTestHandle(x, y, getWidth(), getHeight(), project, activeCam, curSel, currentTimeSec);
                        if (h != BoardRenderer.HANDLE_NONE) {
                            activeHandle = h;
                            origW = curSel.width;
                            origH = curSel.height;
                            origRot = curSel.rotation;
                            float[] bp = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                            origAngle = (float) Math.toDegrees(Math.atan2(bp[1] - curSel.y, bp[0] - curSel.x));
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
                if (activeHandle != BoardRenderer.HANDLE_NONE && selectedId != null) {
                    ProjectModel.BoardElement sel = findById(selectedId);
                    if (sel != null) {
                        float[] bp = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                        if (activeHandle == BoardRenderer.HANDLE_ROTATE) {
                            float ang = (float) Math.toDegrees(Math.atan2(bp[1] - sel.y, bp[0] - sel.x));
                            sel.rotation = origRot + (ang - origAngle);
                        } else {
                            float dW = Math.abs(bp[0] - sel.x) * 2f;
                            float dH = Math.abs(bp[1] - sel.y) * 2f;
                            sel.width = Math.max(80f, Math.min(1200f, dW));
                            sel.height = Math.max(60f, Math.min(900f, dH));
                        }
                        invalidate();
                    }
                } else if (isDraggingElement && selectedId != null) {
                    ProjectModel.BoardElement sel = findById(selectedId);
                    if (sel != null && !sel.locked) {
                        float[] p0 = renderer.screenToBoard(x - dx, y - dy, getWidth(), getHeight(), project, activeCam);
                        float[] p1 = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                        float mdx = p1[0] - p0[0];
                        float mdy = p1[1] - p0[1];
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
                        }
                        invalidate();
                    }
                } else if (isPanningCam) {
                    if ("orbit".equals(toolMode) && !lock2D && project.is3D) {
                        activeCam.yawY = Math.max(-45f, Math.min(45f, activeCam.yawY + dx * 0.22f));
                        activeCam.pitchX = Math.max(-35f, Math.min(35f, activeCam.pitchX - dy * 0.22f));
                    } else {
                        float scale = Math.max(0.2f, activeCam.zoom * (getWidth() / 1280f));
                        activeCam.posX -= dx / scale;
                        activeCam.posY -= dy / scale;
                    }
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
