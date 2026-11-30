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
    }

    private final BoardRenderer renderer;
    private ProjectModel.Project project;
    private ProjectModel.CameraState activeCam = new ProjectModel.CameraState();
    private float currentTimeSec = 0f;
    private String selectedId = null;
    private String toolMode = "select"; // select, pan, yarn, orbit
    private boolean showGuides = false;
    private boolean lock2D = false;
    private boolean camViewMode = true;
    private Listener listener;

    private float lastX, lastY;
    private float downX, downY;
    private boolean isDraggingElement = false;
    private boolean isPanningCam = false;
    private ProjectModel.BoardElement yarnSource = null;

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
                activeCam.zoom = Math.max(0.25f, Math.min(8.0f, activeCam.zoom * f));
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
    public void setCameraState(ProjectModel.CameraState cam) {
        this.activeCam = cam.copy();
        invalidate();
    }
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

    public void releaseCaches() {
        renderer.releaseMediaCaches();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (project == null || getWidth() <= 0 || getHeight() <= 0) return;
        renderer.renderFrame(canvas, getWidth(), getHeight(), project, activeCam, currentTimeSec, selectedId, showGuides, false);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (project == null) return false;
        scaleDetector.onTouchEvent(ev);
        if (scaleDetector.isInProgress()) {
            isDraggingElement = false;
            isPanningCam = false;
            return true;
        }

        float x = ev.getX();
        float y = ev.getY();

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = x;
                downY = lastY = y;
                isDraggingElement = false;
                isPanningCam = false;

                if ("pan".equals(toolMode) || "orbit".equals(toolMode)) {
                    isPanningCam = true;
                    return true;
                }

                ProjectModel.BoardElement hit = renderer.hitTest(x, y, getWidth(), getHeight(), project, activeCam, currentTimeSec);
                if ("yarn".equals(toolMode)) {
                    if (hit != null) {
                        if (yarnSource == null) {
                            yarnSource = hit;
                            selectedId = hit.id;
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

                if (isDraggingElement && selectedId != null) {
                    ProjectModel.BoardElement sel = findById(selectedId);
                    if (sel != null && !sel.locked) {
                        float[] p0 = renderer.screenToBoard(x - dx, y - dy, getWidth(), getHeight(), project, activeCam);
                        float[] p1 = renderer.screenToBoard(x, y, getWidth(), getHeight(), project, activeCam);
                        sel.x += (p1[0] - p0[0]);
                        sel.y += (p1[1] - p0[1]);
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
                if (isDraggingElement && (Math.abs(x - downX) > 4 || Math.abs(y - downY) > 4)) {
                    if (listener != null) listener.onBoardModified();
                }
                isDraggingElement = false;
                isPanningCam = false;
                return true;
        }
        return true;
    }

    private ProjectModel.BoardElement findById(String id) {
        if (project == null || id == null) return null;
        for (ProjectModel.BoardElement e : project.elements) {
            if (id.equals(e.id)) return e;
        }
        return null;
    }
}
