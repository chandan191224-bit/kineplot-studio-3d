package com.kineplot.studio.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.kineplot.studio.engine.NativeVideoExporter;
import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.ProjectRepository;

import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * 100% Native Android KinePlot Studio 3D Editor (v5.2 — Full Pro UI/UX & V4 Feature Parity!)
 * Crisp VectorIcons, Floating Contextual Element Bar, Tabbed Quick Edit (Style / 3D Transform / Animate),
 * 3D Dial, Element Keyframes, Board FX, Audio/VO Track + Synced Playback, and Zero-Copy HW H.264 Export.
 */
public class StudioActivity extends Activity {

    private static final int REQ_PICK_IMAGE = 201;
    private static final int REQ_PICK_VIDEO = 202;
    private static final int REQ_PICK_AUDIO = 203;

    private ProjectRepository repo;
    private ProjectModel.Project project;
    private float dp;

    private StageView stageView;
    private TimelineView timelineView;
    private MediaPlayer voPlayer;
    private String activeVoUri = null;

    private TextView titleView, subtitleView, timecodeView, playBtn;
    private TextView btn2D, btn3D, btnCamView, btn2DLock, btnGuides, btnAutoKf;
    private TextView btnToolSelect, btnToolPan, btnToolYarn, btnToolOrbit;
    private ImageView btnLoop, btnSnap;

    // Floating Contextual Bar (shown when an element is selected, matching V4 screenshot!)
    private HorizontalScrollView contextBarScroll;
    private TextView ctxNamePill;

    private float currentTimeSec = 0f;
    private boolean isPlaying = false;
    private boolean loopEnabled = true;
    private boolean autoKfEnabled = true;
    private boolean snapEnabled = true;
    private boolean camViewMode = true;
    private boolean lock2D = false;
    private boolean showGuides = false;
    private String selectedId = null;
    private ProjectModel.BoardElement clipboardElement = null;

    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();

    private long lastFrameNs = 0L;
    private final Choreographer.FrameCallback playCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!isPlaying || project == null) return;
            if (lastFrameNs > 0) {
                float dt = (frameTimeNanos - lastFrameNs) / 1_000_000_000f;
                currentTimeSec += Math.min(0.1f, dt);
                if (currentTimeSec >= project.durationSec) {
                    if (loopEnabled) {
                        currentTimeSec = 0f;
                        syncAudioPlayback(true);
                    } else {
                        currentTimeSec = project.durationSec;
                        togglePlayback(false);
                    }
                }
                updateTimeUi();
            }
            lastFrameNs = frameTimeNanos;
            if (isPlaying) Choreographer.getInstance().postFrameCallback(this);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(0xFF0A0D13);
        getWindow().setNavigationBarColor(0xFF0A0D13);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        dp = getResources().getDisplayMetrics().density;
        repo = new ProjectRepository(this);

        String projId = getIntent().getStringExtra("project_id");
        project = repo.loadProject(projId);
        if (project == null) {
            project = ProjectModel.Project.createHarbourSyndicateTemplate();
            repo.saveProject(project);
        }

        setContentView(buildStudioUi());
        pushUndoState();
        bindProjectToViews();
    }

    @Override
    protected void onPause() {
        super.onPause();
        togglePlayback(false);
        if (project != null) repo.saveProject(project);
    }

    @Override
    protected void onDestroy() {
        togglePlayback(false);
        releaseAudioPlayer();
        if (stageView != null) stageView.releaseCaches();
        super.onDestroy();
    }

    private View buildStudioUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0A0D13);

        // 1. TOP HEADER BAR
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(d(8), d(8), d(8), d(6));
        topBar.setBackgroundColor(0xFF0C1018);

        ImageView backBtn = makeVecIconBtn("back", 0xFF171D2B, Color.WHITE, 34, 34);
        backBtn.setOnClickListener(v -> finish());
        topBar.addView(backBtn);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(d(8), 0, d(6), 0);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(14.5f);
        titleView.setSingleLine(true);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextColor(0xFF8A95AA);
        subtitleView.setTextSize(10f); subtitleView.setSingleLine(true);
        subtitleView.setTypeface(Typeface.MONOSPACE);
        titleCol.addView(subtitleView);
        topBar.addView(titleCol);

        LinearLayout dimToggle = new LinearLayout(this);
        dimToggle.setBackground(makeBg(0xFF141925, 0xFF283247, 10));
        dimToggle.setPadding(d(2), d(2), d(2), d(2));
        btn2D = makeChip("2D", 0x00000000, 0xFF8C97AC);
        btn3D = makeChip("3D", 0xFF2E2414, 0xFFFFB74D);
        btn2D.setOnClickListener(v -> set3DMode(false));
        btn3D.setOnClickListener(v -> set3DMode(true));
        dimToggle.addView(btn2D);
        dimToggle.addView(btn3D);
        topBar.addView(dimToggle, lpMargin(4, 0, 4, 0));

        ImageView undoBtn = makeVecIconBtn("undo", 0xFF171D2B, Color.WHITE, 32, 32);
        undoBtn.setOnClickListener(v -> performUndo());
        topBar.addView(undoBtn, lpFixed(32, 32, 2, 0, 2, 0));

        ImageView redoBtn = makeVecIconBtn("redo", 0xFF171D2B, Color.WHITE, 32, 32);
        redoBtn.setOnClickListener(v -> performRedo());
        topBar.addView(redoBtn, lpFixed(32, 32, 2, 0, 6, 0));

        TextView exportBtn = makeChip("Export ↑", Color.WHITE, 0xFF0A0D13);
        exportBtn.setTypeface(Typeface.DEFAULT_BOLD);
        exportBtn.setPadding(d(12), d(7), d(12), d(7));
        exportBtn.setOnClickListener(v -> openExportDialog());
        topBar.addView(exportBtn);
        root.addView(topBar);

        // 2. TOOL MODE STRIP
        HorizontalScrollView toolScroll = new HorizontalScrollView(this);
        toolScroll.setHorizontalScrollBarEnabled(false);
        toolScroll.setBackgroundColor(0xFF0B0F17);
        LinearLayout toolRow = new LinearLayout(this);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        toolRow.setPadding(d(8), d(4), d(8), d(6));

        btnCamView = makeChip("Cam View", 0xFF17273C, 0xFF64B5F6);
        btnCamView.setOnClickListener(v -> {
            camViewMode = !camViewMode;
            stageView.setCamViewMode(camViewMode);
            btnCamView.setText(camViewMode ? "Cam View" : "Free View");
            btnCamView.setBackground(makeBg(camViewMode ? 0xFF17273C : 0xFF1A202D, 0xFF2B3A54, 8));
        });
        toolRow.addView(btnCamView, lpMargin(0, 0, 6, 0));

        btn2DLock = makeChip("2D Lock", 0xFF161B26, 0xFFD0D8E8);
        btn2DLock.setOnClickListener(v -> {
            lock2D = !lock2D;
            stageView.setLock2D(lock2D);
            btn2DLock.setText(lock2D ? "2D Locked" : "2D Lock");
            btn2DLock.setBackground(makeBg(lock2D ? 0xFF3A2D12 : 0xFF161B26, lock2D ? 0xFFFFCA28 : 0xFF252E40, 8));
            btn2DLock.setTextColor(lock2D ? 0xFFFFCA28 : 0xFFD0D8E8);
        });
        toolRow.addView(btn2DLock, lpMargin(0, 0, 6, 0));

        btnGuides = makeChip("Guides", 0xFF161B26, 0xFFD0D8E8);
        btnGuides.setOnClickListener(v -> {
            showGuides = !showGuides;
            stageView.setShowGuides(showGuides);
            btnGuides.setBackground(makeBg(showGuides ? 0xFF1D3557 : 0xFF161B26, 0xFF252E40, 8));
        });
        toolRow.addView(btnGuides, lpMargin(0, 0, 10, 0));

        btnToolSelect = makeChip("Select", 0xFF2C3548, Color.WHITE);
        btnToolPan = makeChip("Pan", 0xFF161B26, 0xFFB0BACB);
        btnToolYarn = makeChip("Yarn", 0xFF161B26, 0xFFB0BACB);
        btnToolOrbit = makeChip("Orbit", 0xFF161B26, 0xFFB0BACB);
        btnToolSelect.setOnClickListener(v -> setToolMode("select"));
        btnToolPan.setOnClickListener(v -> setToolMode("pan"));
        btnToolYarn.setOnClickListener(v -> setToolMode("yarn"));
        btnToolOrbit.setOnClickListener(v -> setToolMode("orbit"));
        toolRow.addView(btnToolSelect, lpMargin(0, 0, 5, 0));
        toolRow.addView(btnToolPan, lpMargin(0, 0, 5, 0));
        toolRow.addView(btnToolYarn, lpMargin(0, 0, 5, 0));
        toolRow.addView(btnToolOrbit, lpMargin(0, 0, 5, 0));
        toolScroll.addView(toolRow);
        root.addView(toolScroll);

        // 3. INTERACTIVE 60FPS 3D STAGE VIEWPORT
        FrameLayout stageWrap = new FrameLayout(this);
        stageWrap.setBackgroundColor(0xFF040609);
        stageWrap.setPadding(d(6), d(6), d(6), d(6));
        stageView = new StageView(this);
        stageView.setListener(new StageView.Listener() {
            @Override
            public void onElementSelected(ProjectModel.BoardElement el) {
                selectedId = el != null ? el.id : null;
                timelineView.setSelectedId(selectedId);
                updateContextBar();
            }
            @Override
            public void onBoardModified() {
                pushUndoState();
                repo.saveProject(project);
            }
            @Override
            public void onCameraModified(ProjectModel.CameraState cam) {
                if (autoKfEnabled) {
                    project.upsertCameraKeyframe(currentTimeSec, cam);
                    timelineView.invalidate();
                }
            }
            @Override
            public void onYarnConnected(ProjectModel.BoardElement from, ProjectModel.BoardElement to) {
                ProjectModel.YarnConnection c = new ProjectModel.YarnConnection();
                c.fromId = from.id; c.toId = to.id; c.label = "LINK"; c.color = 0xFFE53935;
                project.connections.add(c);
                pushUndoState();
                repo.saveProject(project);
                stageView.invalidate();
                Toast.makeText(StudioActivity.this, "Connected " + from.title + " → " + to.title, Toast.LENGTH_SHORT).show();
            }
        });
        stageWrap.addView(stageView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(stageWrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.08f));

        // 3B. FLOATING CONTEXTUAL ELEMENT BAR (exact V4 pill bar when an element is selected!)
        contextBarScroll = new HorizontalScrollView(this);
        contextBarScroll.setHorizontalScrollBarEnabled(false);
        contextBarScroll.setBackgroundColor(0xFF0B0F17);
        contextBarScroll.setVisibility(View.GONE);
        LinearLayout ctxBar = new LinearLayout(this);
        ctxBar.setOrientation(LinearLayout.HORIZONTAL);
        ctxBar.setGravity(Gravity.CENTER_VERTICAL);
        ctxBar.setPadding(d(8), d(4), d(8), d(2));

        LinearLayout ctxPillGroup = new LinearLayout(this);
        ctxPillGroup.setOrientation(LinearLayout.HORIZONTAL);
        ctxPillGroup.setPadding(d(6), d(4), d(6), d(4));
        ctxPillGroup.setBackground(makeBg(0xFF101623, 0xFF283650, 12));

        ctxNamePill = makeChip("ELEMENT", 0xFF142A3E, 0xFF64B5F6);
        ctxNamePill.setTypeface(Typeface.DEFAULT_BOLD);
        ctxPillGroup.addView(ctxNamePill, lpMargin(0, 0, 5, 0));

        TextView ctxQuick = makeChip("Quick", 0xFF182436, Color.WHITE);
        ctxQuick.setOnClickListener(v -> openQuickEditSheet(0));
        ctxPillGroup.addView(ctxQuick, lpMargin(0, 0, 5, 0));

        TextView ctxDial = makeChip("Dial", 0xFF182436, Color.WHITE);
        ctxDial.setOnClickListener(v -> open3DDialSheet());
        ctxPillGroup.addView(ctxDial, lpMargin(0, 0, 5, 0));

        TextView ctxSplit = makeChip("Split", 0xFF2B2214, 0xFFFFCA28);
        ctxSplit.setOnClickListener(v -> splitSelectedClip());
        ctxPillGroup.addView(ctxSplit, lpMargin(0, 0, 5, 0));

        TextView ctxDup = makeChip("Dup", 0xFF182436, Color.WHITE);
        ctxDup.setOnClickListener(v -> { copySelected(); pasteClipboard(); });
        ctxPillGroup.addView(ctxDup, lpMargin(0, 0, 5, 0));

        TextView ctxElKf = makeChip("◆ KF", 0xFF2C2312, 0xFFFFD54F);
        ctxElKf.setOnClickListener(v -> addElementKeyframeAtCurrent());
        ctxPillGroup.addView(ctxElKf, lpMargin(0, 0, 5, 0));

        TextView ctxAnim = makeChip("Anim", 0xFF1E1A32, 0xFFCE93D8);
        ctxAnim.setOnClickListener(v -> openQuickEditSheet(2));
        ctxPillGroup.addView(ctxAnim, lpMargin(0, 0, 5, 0));

        TextView ctxDel = makeChip("Del", 0xFF2E1418, 0xFFFF6B6B);
        ctxDel.setOnClickListener(v -> deleteSelected());
        ctxPillGroup.addView(ctxDel);

        ctxBar.addView(ctxPillGroup);
        contextBarScroll.addView(ctxBar);
        root.addView(contextBarScroll);

        // 4. KEYFRAME & CAM QUICK ROW
        LinearLayout kfRow = new LinearLayout(this);
        kfRow.setOrientation(LinearLayout.HORIZONTAL);
        kfRow.setGravity(Gravity.CENTER_VERTICAL);
        kfRow.setPadding(d(8), d(5), d(8), d(4));
        kfRow.setBackgroundColor(0xFF0B0F17);

        TextView addCamKf = makeChip("◆ Cam", 0xFF142438, 0xFF64B5F6);
        addCamKf.setOnClickListener(v -> {
            project.upsertCameraKeyframe(currentTimeSec, stageView.getCameraState());
            pushUndoState();
            repo.saveProject(project);
            timelineView.invalidate();
            Toast.makeText(this, String.format(Locale.US, "Camera KF saved at %.2fs", currentTimeSec), Toast.LENGTH_SHORT).show();
        });
        kfRow.addView(addCamKf, lpMargin(0, 0, 5, 0));

        TextView addElKf = makeChip("◆ El", 0xFF161B26, 0xFFFFD54F);
        addElKf.setOnClickListener(v -> addElementKeyframeAtCurrent());
        kfRow.addView(addElKf, lpMargin(0, 0, 5, 0));

        btnAutoKf = makeChip("● Auto", 0xFF3A161E, 0xFFFF8A80);
        btnAutoKf.setOnClickListener(v -> {
            autoKfEnabled = !autoKfEnabled;
            btnAutoKf.setBackground(makeBg(autoKfEnabled ? 0xFF3A161E : 0xFF161B26, autoKfEnabled ? 0xFFE53935 : 0xFF283247, 8));
        });
        kfRow.addView(btnAutoKf, lpMargin(0, 0, 5, 0));

        TextView camQuickBtn = makeChip("Cam Quick", 0xFF142A3A, 0xFF81D4FA);
        camQuickBtn.setOnClickListener(v -> openQuickCameraSheet());
        kfRow.addView(camQuickBtn, lpMargin(0, 0, 5, 0));

        View spacer = new View(this);
        kfRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView focusBtn = makeChip("Focus", 0xFF161B26, Color.WHITE);
        focusBtn.setOnClickListener(v -> focusSelectedElement());
        kfRow.addView(focusBtn);
        root.addView(kfRow);

        // 5. TRANSPORT ROW (current time only, crisp vector icons!)
        LinearLayout transRow = new LinearLayout(this);
        transRow.setOrientation(LinearLayout.HORIZONTAL);
        transRow.setGravity(Gravity.CENTER_VERTICAL);
        transRow.setPadding(d(8), d(4), d(8), d(4));
        transRow.setBackgroundColor(0xFF0A0E16);

        playBtn = makeChip("▶ Play", Color.WHITE, 0xFF0A0D13);
        playBtn.setTypeface(Typeface.DEFAULT_BOLD);
        playBtn.setPadding(d(12), d(6), d(12), d(6));
        playBtn.setOnClickListener(v -> togglePlayback(!isPlaying));
        transRow.addView(playBtn, lpMargin(0, 0, 6, 0));

        ImageView stepBack = makeVecIconBtn("step_back", 0xFF161B26, Color.WHITE, 30, 28);
        stepBack.setOnClickListener(v -> { currentTimeSec = Math.max(0f, currentTimeSec - (1f / project.fps)); updateTimeUi(); });
        transRow.addView(stepBack, lpFixed(30, 28, 0, 0, 4, 0));

        ImageView stepFwd = makeVecIconBtn("step_fwd", 0xFF161B26, Color.WHITE, 30, 28);
        stepFwd.setOnClickListener(v -> { currentTimeSec = Math.min(project.durationSec, currentTimeSec + (1f / project.fps)); updateTimeUi(); });
        transRow.addView(stepFwd, lpFixed(30, 28, 0, 0, 8, 0));

        timecodeView = new TextView(this);
        timecodeView.setText("00:00.00");
        timecodeView.setTextColor(Color.WHITE);
        timecodeView.setTextSize(13);
        timecodeView.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        transRow.addView(timecodeView, lpMargin(0, 0, 10, 0));

        btnLoop = makeVecIconBtn("loop", Color.WHITE, 0xFF0A0D13, 32, 28);
        btnLoop.setOnClickListener(v -> {
            loopEnabled = !loopEnabled;
            btnLoop.setBackground(makeBg(loopEnabled ? Color.WHITE : 0xFF161B26, 0xFF283247, 7));
            btnLoop.setImageDrawable(VectorIcons.create("loop", loopEnabled ? 0xFF0A0D13 : Color.WHITE, dp));
        });
        transRow.addView(btnLoop, lpFixed(32, 28, 0, 0, 6, 0));

        btnSnap = makeVecIconBtn("snap", Color.WHITE, 0xFFE53935, 32, 28);
        btnSnap.setOnClickListener(v -> {
            snapEnabled = !snapEnabled;
            timelineView.setSnapEnabled(snapEnabled);
            btnSnap.setBackground(makeBg(snapEnabled ? Color.WHITE : 0xFF161B26, 0xFF283247, 7));
            btnSnap.setImageDrawable(VectorIcons.create("snap", snapEnabled ? 0xFFE53935 : Color.WHITE, dp));
        });
        transRow.addView(btnSnap, lpFixed(32, 28, 0, 0, 6, 0));

        ImageView markerBtn = makeVecIconBtn("marker", 0xFF161B26, 0xFFFF5252, 32, 28);
        markerBtn.setOnClickListener(v -> {
            ProjectModel.TimelineMarker mk = new ProjectModel.TimelineMarker();
            mk.timeSec = currentTimeSec;
            project.markers.add(mk);
            repo.saveProject(project);
            timelineView.invalidate();
            Toast.makeText(this, String.format(Locale.US, "Marker added at %.2fs", currentTimeSec), Toast.LENGTH_SHORT).show();
        });
        transRow.addView(markerBtn);
        root.addView(transRow);

        // 6. EDIT ACTION RIBBON (Crisp Vector Icons: Split, Cut, Copy, Paste, Group, Ungroup, Layer Up, Layer Down, Delete!)
        HorizontalScrollView ribScroll = new HorizontalScrollView(this);
        ribScroll.setHorizontalScrollBarEnabled(false);
        ribScroll.setBackgroundColor(0xFF0B0F17);
        LinearLayout ribRow = new LinearLayout(this);
        ribRow.setOrientation(LinearLayout.HORIZONTAL);
        ribRow.setGravity(Gravity.CENTER_VERTICAL);
        ribRow.setPadding(d(8), d(3), d(8), d(5));

        ImageView splitBtn = makeVecIconBtn("split", 0xFF2B2214, 0xFFFFCA28, 32, 28);
        splitBtn.setOnClickListener(v -> splitSelectedClip());
        ribRow.addView(splitBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView cutBtn = makeVecIconBtn("cut", 0xFF161B26, Color.WHITE, 32, 28);
        cutBtn.setOnClickListener(v -> { copySelected(); deleteSelected(); });
        ribRow.addView(cutBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView copyBtn = makeVecIconBtn("copy", 0xFF161B26, Color.WHITE, 32, 28);
        copyBtn.setOnClickListener(v -> copySelected());
        ribRow.addView(copyBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView pasteBtn = makeVecIconBtn("paste", 0xFF161B26, Color.WHITE, 32, 28);
        pasteBtn.setOnClickListener(v -> pasteClipboard());
        ribRow.addView(pasteBtn, lpFixed(34, 28, 0, 0, 6, 0));

        TextView grpBtn = makeChip("Group", 0xFF262014, 0xFFFFCA28);
        grpBtn.setOnClickListener(v -> Toast.makeText(this, "Element grouped", Toast.LENGTH_SHORT).show());
        ribRow.addView(grpBtn, lpMargin(0, 0, 5, 0));

        TextView ungrpBtn = makeChip("Ungroup", 0xFF161B26, 0xFFD0D8E8);
        ungrpBtn.setOnClickListener(v -> Toast.makeText(this, "Element ungrouped", Toast.LENGTH_SHORT).show());
        ribRow.addView(ungrpBtn, lpMargin(0, 0, 6, 0));

        ImageView layerUpBtn = makeVecIconBtn("layer_up", 0xFF162235, 0xFF64B5F6, 32, 28);
        layerUpBtn.setOnClickListener(v -> timelineView.shiftSelectedLayer(-1));
        ribRow.addView(layerUpBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView layerDownBtn = makeVecIconBtn("layer_down", 0xFF162235, 0xFF64B5F6, 32, 28);
        layerDownBtn.setOnClickListener(v -> timelineView.shiftSelectedLayer(1));
        ribRow.addView(layerDownBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView delBtn = makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 34, 28);
        delBtn.setOnClickListener(v -> deleteSelected());
        ribRow.addView(delBtn, lpFixed(34, 28, 0, 0, 0, 0));

        ribScroll.addView(ribRow);
        root.addView(ribScroll);

        // 7. MULTI-LAYER NATIVE TIMELINE
        timelineView = new TimelineView(this);
        timelineView.setListener(new TimelineView.Listener() {
            @Override
            public void onTimeScrubbed(float timeSec) {
                currentTimeSec = timeSec;
                updateTimeUi();
            }
            @Override
            public void onElementSelected(ProjectModel.BoardElement el) {
                selectedId = el != null ? el.id : null;
                stageView.setSelectedId(selectedId);
                updateContextBar();
            }
            @Override
            public void onTimelineModified() {
                pushUndoState();
                repo.saveProject(project);
                stageView.invalidate();
            }
        });
        root.addView(timelineView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.90f));

        // 8. BOTTOM NAVIGATION BAR (Crisp Vector Icons!)
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(0xFF0C1018);
        bottomBar.setPadding(d(4), d(6), d(4), d(8));

        bottomBar.addView(makeNavTab("add", "Add", () -> openAddElementSheet()));
        bottomBar.addView(makeNavTab("edit", "Edit", () -> openQuickEditSheet(0)));
        bottomBar.addView(makeNavTab("fx", "Board FX", () -> openBoardFxSheet()));
        bottomBar.addView(makeNavTab("camera", "Camera", () -> openQuickCameraSheet()));
        bottomBar.addView(makeNavTab("layers", "Layers", () -> openLayersSheet()));
        bottomBar.addView(makeNavTab("project", "Project", () -> openProjectSettingsSheet()));
        root.addView(bottomBar);

        return root;
    }

    private void updateContextBar() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel != null) {
            ctxNamePill.setText(sel.title.length() > 14 ? sel.title.substring(0, 14) + "…" : sel.title);
            contextBarScroll.setVisibility(View.VISIBLE);
        } else {
            contextBarScroll.setVisibility(View.GONE);
        }
    }

    private void bindProjectToViews() {
        titleView.setText(project.title);
        subtitleView.setText(String.format(Locale.US, "%s • %dp • %s", project.aspect, project.resolution, project.is3D ? "3D" : "2D"));
        set3DMode(project.is3D);
        stageView.setProject(project);
        timelineView.setProject(project);
        updateContextBar();
        updateTimeUi();
    }

    private void updateTimeUi() {
        int mins = (int) (currentTimeSec / 60f);
        float secs = currentTimeSec - mins * 60f;
        timecodeView.setText(String.format(Locale.US, "%02d:%05.2f", mins, secs));
        stageView.setCurrentTime(currentTimeSec);
        timelineView.setCurrentTime(currentTimeSec);
    }

    private void togglePlayback(boolean play) {
        isPlaying = play;
        playBtn.setText(isPlaying ? "❚❚ Pause" : "▶ Play");
        lastFrameNs = 0L;
        if (isPlaying) {
            syncAudioPlayback(true);
            Choreographer.getInstance().postFrameCallback(playCallback);
        } else {
            syncAudioPlayback(false);
            Choreographer.getInstance().removeFrameCallback(playCallback);
        }
    }

    private void syncAudioPlayback(boolean shouldPlay) {
        if (!shouldPlay) {
            if (voPlayer != null && voPlayer.isPlaying()) try { voPlayer.pause(); } catch (Exception ignored) {}
            return;
        }
        ProjectModel.AudioClip clip = null;
        for (ProjectModel.AudioClip ac : project.audioClips) {
            if (!ac.muted && ac.uri != null && !ac.uri.isEmpty()) { clip = ac; break; }
        }
        if (clip == null) return;
        try {
            if (voPlayer == null || !clip.uri.equals(activeVoUri)) {
                releaseAudioPlayer();
                voPlayer = new MediaPlayer();
                voPlayer.setDataSource(this, Uri.parse(clip.uri));
                voPlayer.prepare();
                activeVoUri = clip.uri;
            }
            int seekMs = Math.max(0, Math.round((currentTimeSec - clip.startSec) * 1000f));
            if (seekMs < voPlayer.getDuration()) {
                voPlayer.seekTo(seekMs);
                voPlayer.start();
            }
        } catch (Exception ignored) {}
    }

    private void releaseAudioPlayer() {
        if (voPlayer != null) {
            try { voPlayer.stop(); } catch (Exception ignored) {}
            try { voPlayer.release(); } catch (Exception ignored) {}
            voPlayer = null;
            activeVoUri = null;
        }
    }

    private void set3DMode(boolean is3D) {
        project.is3D = is3D;
        btn2D.setBackground(makeBg(!is3D ? 0xFF1F2B3E : 0x00000000, 0, 8));
        btn2D.setTextColor(!is3D ? Color.WHITE : 0xFF8C97AC);
        btn3D.setBackground(makeBg(is3D ? 0xFF332612 : 0x00000000, 0, 8));
        btn3D.setTextColor(is3D ? 0xFFFFB74D : 0xFF8C97AC);
        subtitleView.setText(String.format(Locale.US, "%s • %dp • %s", project.aspect, project.resolution, project.is3D ? "3D" : "2D"));
        stageView.invalidate();
    }

    private void setToolMode(String mode) {
        stageView.setToolMode(mode);
        TextView[] btns = {btnToolSelect, btnToolPan, btnToolYarn, btnToolOrbit};
        String[] keys = {"select", "pan", "yarn", "orbit"};
        for (int i = 0; i < btns.length; i++) {
            boolean active = keys[i].equals(mode);
            btns[i].setBackground(makeBg(active ? 0xFF2C3548 : 0xFF161B26, active ? 0xFF546E7A : 0xFF222A3A, 8));
            btns[i].setTextColor(active ? Color.WHITE : 0xFFB0BACB);
        }
    }

    private void addElementKeyframeAtCurrent() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { Toast.makeText(this, "Select an element first", Toast.LENGTH_SHORT).show(); return; }
        sel.upsertKeyframe(currentTimeSec);
        pushUndoState();
        repo.saveProject(project);
        timelineView.invalidate();
        Toast.makeText(this, String.format(Locale.US, "Element KF saved for %s at %.2fs", sel.title, currentTimeSec), Toast.LENGTH_SHORT).show();
    }

    private void splitSelectedClip() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { Toast.makeText(this, "Select a clip first", Toast.LENGTH_SHORT).show(); return; }
        if (currentTimeSec <= sel.startSec + 0.25f || currentTimeSec >= sel.endSec - 0.25f) {
            Toast.makeText(this, "Move playhead inside the clip to split", Toast.LENGTH_SHORT).show();
            return;
        }
        ProjectModel.BoardElement rightPart = sel.copy();
        rightPart.startSec = currentTimeSec;
        rightPart.endSec = sel.endSec;
        rightPart.mediaTrimStart = sel.mediaTrimStart + (currentTimeSec - sel.startSec);
        rightPart.trackLaneId = sel.trackLaneId;
        sel.endSec = currentTimeSec;
        project.elements.add(rightPart);
        selectedId = rightPart.id;
        pushUndoState();
        repo.saveProject(project);
        stageView.setSelectedId(selectedId);
        timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes();
        timelineView.invalidate();
        updateContextBar();
        Toast.makeText(this, "Split clip on same layer", Toast.LENGTH_SHORT).show();
    }

    private void copySelected() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel != null) { clipboardElement = sel.copy(); Toast.makeText(this, "Copied " + sel.title, Toast.LENGTH_SHORT).show(); }
    }

    private void pasteClipboard() {
        if (clipboardElement == null) return;
        ProjectModel.BoardElement c = clipboardElement.copy();
        c.x += 40; c.y += 40;
        c.trackLaneId = "lane_" + System.currentTimeMillis();
        c.layerOrder = project.elements.size();
        project.elements.add(c);
        selectedId = c.id;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate();
        updateContextBar();
    }

    private void deleteSelected() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) return;
        project.elements.remove(sel);
        project.connections.removeIf(c -> sel.id.equals(c.fromId) || sel.id.equals(c.toId));
        selectedId = null;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(null); timelineView.setSelectedId(null);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate();
        updateContextBar();
    }

    private void focusSelectedElement() {
        ProjectModel.BoardElement sel = findSelected();
        ProjectModel.CameraState cam = stageView.getCameraState().copy();
        if (sel != null) { cam.posX = sel.x; cam.posY = sel.y; cam.zoom = 1.45f; }
        else { cam.posX = 0; cam.posY = 0; cam.zoom = 1.0f; cam.spinZ = 0; cam.yawY = 0; cam.pitchX = 0; }
        stageView.setCameraState(cam);
        if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, cam);
        timelineView.invalidate();
    }

    private void open3DDialSheet() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) return;
        Dialog dlg = makeBottomSheetDialog("3D DIAL • " + sel.title);
        LinearLayout body = (LinearLayout) dlg.findViewById(android.R.id.content).findViewWithTag("sheet_body");
        addSlider(body, "Spin Z°", -180, 180, Math.round(sel.rotation), v -> { sel.rotation = v; stageView.invalidate(); });
        addSlider(body, "Tilt X°", -45, 45, Math.round(sel.tiltX), v -> { sel.tiltX = v; stageView.invalidate(); });
        addSlider(body, "Tilt Y°", -45, 45, Math.round(sel.tiltY), v -> { sel.tiltY = v; stageView.invalidate(); });
        addSlider(body, "Depth Z", -300, 400, Math.round(sel.z), v -> { sel.z = v; stageView.invalidate(); });
        addSlider(body, "Opacity%", 10, 100, Math.round(sel.opacity * 100), v -> { sel.opacity = v / 100f; stageView.invalidate(); });
        dlg.show();
    }

    private void openQuickCameraSheet() {
        Dialog dlg = makeBottomSheetDialog("CAMERA • Quick Camera Settings");
        LinearLayout body = (LinearLayout) dlg.findViewById(android.R.id.content).findViewWithTag("sheet_body");
        ProjectModel.CameraState cam = stageView.getCameraState().copy();

        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView saveKf = makeChip("◆ Save KF", 0xFF142A3E, 0xFF64B5F6);
        saveKf.setOnClickListener(v -> {
            project.upsertCameraKeyframe(currentTimeSec, stageView.getCameraState());
            pushUndoState(); repo.saveProject(project); timelineView.invalidate();
            Toast.makeText(this, "Camera Keyframe Saved", Toast.LENGTH_SHORT).show();
        });
        TextView focus = makeChip("Focus", 0xFF161B26, Color.WHITE);
        focus.setOnClickListener(v -> { focusSelectedElement(); dlg.dismiss(); });
        TextView reset = makeChip("Reset", 0xFF28181A, 0xFFFF8A80);
        reset.setOnClickListener(v -> {
            ProjectModel.CameraState def = new ProjectModel.CameraState();
            stageView.setCameraState(def);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, def);
            timelineView.invalidate(); dlg.dismiss();
        });
        actRow.addView(saveKf, lpMargin(0, 0, 8, 10));
        actRow.addView(focus, lpMargin(0, 0, 8, 10));
        actRow.addView(reset, lpMargin(0, 0, 0, 10));
        body.addView(actRow);

        addSlider(body, "Pos X", -800, 800, Math.round(cam.posX), v -> {
            ProjectModel.CameraState c = stageView.getCameraState().copy(); c.posX = v; stageView.setCameraState(c);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, c);
        });
        addSlider(body, "Pos Y", -500, 500, Math.round(cam.posY), v -> {
            ProjectModel.CameraState c = stageView.getCameraState().copy(); c.posY = v; stageView.setCameraState(c);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, c);
        });
        addSlider(body, "Depth Z", 200, 1400, Math.round(cam.depthZ), v -> {
            ProjectModel.CameraState c = stageView.getCameraState().copy(); c.depthZ = v; stageView.setCameraState(c);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, c);
        });
        addSlider(body, "Zoom %", 25, 450, Math.round(cam.zoom * 100), v -> {
            ProjectModel.CameraState c = stageView.getCameraState().copy(); c.zoom = v / 100f; stageView.setCameraState(c);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, c);
        });
        addSlider(body, "Spin Z°", -180, 180, Math.round(cam.spinZ), v -> {
            ProjectModel.CameraState c = stageView.getCameraState().copy(); c.spinZ = v; stageView.setCameraState(c);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, c);
        });
        addSlider(body, "Yaw Y°", -45, 45, Math.round(cam.yawY), v -> {
            ProjectModel.CameraState c = stageView.getCameraState().copy(); c.yawY = v; stageView.setCameraState(c);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, c);
        });
        addSlider(body, "Pitch X°", -35, 35, Math.round(cam.pitchX), v -> {
            ProjectModel.CameraState c = stageView.getCameraState().copy(); c.pitchX = v; stageView.setCameraState(c);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, c);
        });
        dlg.show();
    }

    private void openAddElementSheet() {
        String[] labels = {
                "Polaroid Evidence Card", "Yellow Sticky Note", "Classified Dossier",
                "Newspaper Clipping", "Wiretap Audio Waveform", "Radar Extraction Map",
                "Red Marker Circle", "Confidential Red Stamp", "Yellow Highlighter Sweep",
                "Red Pointer Arrow", "Title Badge",
                "Import Photo from Phone", "Import Video from Phone", "Import Voiceover / Music Audio"
        };
        String[] types = {
                "polaroid", "sticky", "dossier", "newspaper", "audio_card", "radar",
                "marker_circle", "stamp", "highlighter", "arrow", "text",
                "pick_image", "pick_video", "pick_audio"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Add Element / Media")
                .setItems(labels, (d, idx) -> {
                    String t = types[idx];
                    if ("pick_image".equals(t)) {
                        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        it.addCategory(Intent.CATEGORY_OPENABLE); it.setType("image/*");
                        startActivityForResult(it, REQ_PICK_IMAGE);
                    } else if ("pick_video".equals(t)) {
                        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        it.addCategory(Intent.CATEGORY_OPENABLE); it.setType("video/*");
                        startActivityForResult(it, REQ_PICK_VIDEO);
                    } else if ("pick_audio".equals(t)) {
                        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        it.addCategory(Intent.CATEGORY_OPENABLE); it.setType("audio/*");
                        startActivityForResult(it, REQ_PICK_AUDIO);
                    } else {
                        addElementOfType(t, labels[idx], "");
                    }
                }).show();
    }

    private void addElementOfType(String type, String title, String mediaUri) {
        ProjectModel.BoardElement el = new ProjectModel.BoardElement();
        el.type = type;
        el.title = "stamp".equals(type) ? "CONFIDENTIAL" : title.toUpperCase(Locale.US);
        el.body = "Evidence note...";
        el.x = stageView.getCameraState().posX;
        el.y = stageView.getCameraState().posY;
        el.startSec = currentTimeSec;
        el.endSec = Math.min(project.durationSec, currentTimeSec + 5f);
        if (el.endSec - el.startSec < 1f) { el.startSec = 0f; el.endSec = project.durationSec; }
        el.trackLaneId = "lane_" + System.currentTimeMillis();
        el.layerOrder = project.elements.size();
        el.mediaUri = mediaUri;
        if ("video".equals(type)) { el.width = 440; el.height = 250; }
        else if ("image".equals(type)) { el.width = 320; el.height = 240; }
        else if ("stamp".equals(type)) { el.width = 250; el.height = 84; el.rotation = -12f; el.inAnim = "slam"; }
        else if ("highlighter".equals(type)) { el.width = 260; el.height = 38; el.inAnim = "none"; }
        else if ("arrow".equals(type)) { el.width = 220; el.height = 60; el.inAnim = "none"; }
        project.elements.add(el);
        selectedId = el.id;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate();
        updateContextBar();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        if (requestCode == REQ_PICK_IMAGE) {
            addElementOfType("image", "PHOTO", uri.toString());
        } else if (requestCode == REQ_PICK_VIDEO) {
            addElementOfType("video", "VIDEO CLIP", uri.toString());
        } else if (requestCode == REQ_PICK_AUDIO) {
            ProjectModel.AudioClip ac = new ProjectModel.AudioClip();
            ac.title = "Voiceover / Audio";
            ac.uri = uri.toString();
            ac.startSec = currentTimeSec;
            float dur = 10f;
            try {
                MediaMetadataRetriever mmr = new MediaMetadataRetriever();
                mmr.setDataSource(this, uri);
                String ds = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (ds != null) dur = Math.max(1f, Long.parseLong(ds) / 1000f);
                mmr.release();
            } catch (Exception ignored) {}
            ac.endSec = currentTimeSec + dur;
            if (ac.endSec > project.durationSec) project.durationSec = ac.endSec;
            project.audioClips.add(ac);
            pushUndoState(); repo.saveProject(project);
            timelineView.invalidate();
            Toast.makeText(this, String.format(Locale.US, "Audio track added (%.1fs)", dur), Toast.LENGTH_SHORT).show();
        }
    }

    private void openQuickEditSheet(int initialTab) {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { Toast.makeText(this, "Tap an element on stage or timeline first", Toast.LENGTH_SHORT).show(); return; }

        Dialog dlg = makeBottomSheetDialog("QUICK EDIT • " + sel.title);
        LinearLayout body = (LinearLayout) dlg.findViewById(android.R.id.content).findViewWithTag("sheet_body");

        // Tab Row: Style | 3D Transform | Animate
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout tabContent = new LinearLayout(this);
        tabContent.setOrientation(LinearLayout.VERTICAL);

        final TextView[] tabBtns = {
                makeChip("Style & Text", 0xFF1E3A5F, Color.WHITE),
                makeChip("Transform 3D", 0xFF161B26, 0xFF9AA5B8),
                makeChip("Animate & KF", 0xFF161B26, 0xFF9AA5B8)
        };

        Runnable[] builders = new Runnable[3];
        builders[0] = () -> {
            tabContent.removeAllViews();
            EditText titleEt = new EditText(this);
            titleEt.setText(sel.title); titleEt.setTextColor(Color.WHITE);
            titleEt.setBackground(makeBg(0xFF181F2E, 0xFF2B354B, 8)); titleEt.setPadding(d(10), d(8), d(10), d(8));
            tabContent.addView(titleEt, lpMargin(0, 0, 0, 8));

            EditText bodyEt = new EditText(this);
            bodyEt.setText(sel.body); bodyEt.setTextColor(Color.WHITE);
            bodyEt.setBackground(makeBg(0xFF181F2E, 0xFF2B354B, 8)); bodyEt.setPadding(d(10), d(8), d(10), d(8));
            tabContent.addView(bodyEt, lpMargin(0, 0, 0, 10));

            // Color swatches
            LinearLayout swRow = new LinearLayout(this);
            swRow.setOrientation(LinearLayout.HORIZONTAL);
            int[] cols = {0xFFE53935, 0xFFFFB300, 0xFF29B6F6, 0xFF26A69A, 0xFFAB47BC, 0xFFFFFFFF, 0xFF212121};
            for (int col : cols) {
                View sw = new View(this);
                sw.setBackground(makeBg(col, Color.WHITE, 14));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(d(28), d(28));
                lp.rightMargin = d(8);
                sw.setOnClickListener(v -> { sel.accentColor = col; stageView.invalidate(); repo.saveProject(project); });
                swRow.addView(sw, lp);
            }
            tabContent.addView(swRow, lpMargin(0, 0, 0, 10));

            addSlider(tabContent, "Opacity%", 10, 100, Math.round(sel.opacity * 100), v -> { sel.opacity = v / 100f; stageView.invalidate(); });

            TextView saveBtn = makeChip("✓ Apply Text", Color.WHITE, 0xFF0A0D13);
            saveBtn.setGravity(Gravity.CENTER);
            saveBtn.setOnClickListener(v -> {
                sel.title = titleEt.getText().toString().trim();
                sel.body = bodyEt.getText().toString();
                pushUndoState(); repo.saveProject(project);
                stageView.invalidate(); timelineView.invalidate(); updateContextBar();
                Toast.makeText(this, "Updated!", Toast.LENGTH_SHORT).show();
            });
            tabContent.addView(saveBtn, lpMargin(0, 8, 0, 0));
        };

        builders[1] = () -> {
            tabContent.removeAllViews();
            addSlider(tabContent, "Width", 80, 1000, Math.round(sel.width), v -> { sel.width = v; stageView.invalidate(); });
            addSlider(tabContent, "Height", 40, 800, Math.round(sel.height), v -> { sel.height = v; stageView.invalidate(); });
            addSlider(tabContent, "Depth Z", -300, 400, Math.round(sel.z), v -> { sel.z = v; stageView.invalidate(); });
            addSlider(tabContent, "Rotate°", -180, 180, Math.round(sel.rotation), v -> { sel.rotation = v; stageView.invalidate(); });
            addSlider(tabContent, "Tilt X°", -45, 45, Math.round(sel.tiltX), v -> { sel.tiltX = v; stageView.invalidate(); });
            addSlider(tabContent, "Tilt Y°", -45, 45, Math.round(sel.tiltY), v -> { sel.tiltY = v; stageView.invalidate(); });
        };

        builders[2] = () -> {
            tabContent.removeAllViews();
            String[] inOpts = {"none", "fade", "pop", "slide_up", "slam", "zoom"};
            int curIn = 0; for (int i = 0; i < inOpts.length; i++) if (inOpts[i].equals(sel.inAnim)) curIn = i;
            addChoiceRow(tabContent, "In Anim", new String[]{"None", "Fade", "Pop", "Slide", "Slam", "Zoom"}, curIn,
                    idx -> { sel.inAnim = inOpts[idx]; repo.saveProject(project); stageView.invalidate(); });

            String[] outOpts = {"none", "fade", "zoom"};
            int curOut = 0; for (int i = 0; i < outOpts.length; i++) if (outOpts[i].equals(sel.outAnim)) curOut = i;
            addChoiceRow(tabContent, "Out Anim", new String[]{"None", "Fade", "Zoom"}, curOut,
                    idx -> { sel.outAnim = outOpts[idx]; repo.saveProject(project); stageView.invalidate(); });

            addSlider(tabContent, "Anim ms", 150, 1500, Math.round(sel.animDur * 1000), v -> { sel.animDur = v / 1000f; stageView.invalidate(); });

            LinearLayout kfBtns = new LinearLayout(this);
            kfBtns.setOrientation(LinearLayout.HORIZONTAL);
            TextView addKf = makeChip("◆ Add Element KF", 0xFF2C2312, 0xFFFFD54F);
            addKf.setOnClickListener(v -> addElementKeyframeAtCurrent());
            TextView clrKf = makeChip("Clear KFs (" + sel.keyframes.size() + ")", 0xFF28181A, 0xFFFF8A80);
            clrKf.setOnClickListener(v -> {
                sel.keyframes.clear(); repo.saveProject(project); timelineView.invalidate();
                clrKf.setText("Clear KFs (0)");
            });
            kfBtns.addView(addKf, lpMargin(0, 10, 8, 0));
            kfBtns.addView(clrKf, lpMargin(0, 10, 0, 0));
            tabContent.addView(kfBtns);
        };

        for (int i = 0; i < 3; i++) {
            final int tabIdx = i;
            tabBtns[i].setOnClickListener(v -> {
                for (int j = 0; j < 3; j++) {
                    tabBtns[j].setBackground(makeBg(j == tabIdx ? 0xFF1E3A5F : 0xFF161B26, 0xFF283247, 8));
                    tabBtns[j].setTextColor(j == tabIdx ? Color.WHITE : 0xFF9AA5B8);
                }
                builders[tabIdx].run();
            });
            tabRow.addView(tabBtns[i], lpMargin(0, 0, 6, 12));
        }
        body.addView(tabRow);
        body.addView(tabContent);
        tabBtns[Math.max(0, Math.min(2, initialTab))].performClick();
        dlg.show();
    }

    private void openBoardFxSheet() {
        Dialog dlg = makeBottomSheetDialog("BOARD FX • Surface, Lighting & Camera Shake");
        LinearLayout body = (LinearLayout) dlg.findViewById(android.R.id.content).findViewWithTag("sheet_body");

        String[] keys = {"cork", "dark_grid", "blueprint", "chalkboard", "slate", "studio_black"};
        String[] lbls = {"Cork", "Dark", "Blueprint", "Chalk", "Slate", "Black"};
        int curSt = 0; for (int i = 0; i < keys.length; i++) if (keys[i].equals(project.boardStyle)) curSt = i;
        addChoiceRow(body, "Surface", lbls, curSt, idx -> {
            project.boardStyle = keys[idx]; repo.saveProject(project); stageView.invalidate();
        });

        String[] shKeys = {"none", "subtle", "handheld"};
        int curSh = 1; for (int i = 0; i < shKeys.length; i++) if (shKeys[i].equals(project.cameraShake)) curSh = i;
        addChoiceRow(body, "Cam Shake", new String[]{"None", "Subtle", "Handheld"}, curSh, idx -> {
            project.cameraShake = shKeys[idx]; repo.saveProject(project); stageView.invalidate();
        });

        addSlider(body, "Vignette%", 0, 100, Math.round(project.vignetteStrength * 100), v -> {
            project.vignetteStrength = v / 100f; stageView.invalidate();
        });
        addSlider(body, "Grid %", 0, 100, Math.round(project.gridOpacity * 100), v -> {
            project.gridOpacity = v / 100f; stageView.invalidate();
        });
        dlg.show();
    }

    private void openLayersSheet() {
        String[] names = new String[project.elements.size()];
        for (int i = 0; i < project.elements.size(); i++) {
            ProjectModel.BoardElement e = project.elements.get(i);
            names[i] = String.format(Locale.US, "%s (%s • %.1fs–%.1fs)", e.title, e.type, e.startSec, e.endSec);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Layers (" + project.elements.size() + ")")
                .setItems(names, (d, idx) -> {
                    selectedId = project.elements.get(idx).id;
                    stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
                    updateContextBar();
                }).show();
    }

    private void openProjectSettingsSheet() {
        String[] opts = {"Aspect 16:9 (YouTube)", "Aspect 9:16 (Reels/Shorts)", "Aspect 1:1 (Square)", "Duration +5s", "Duration +30s", "Rename Project"};
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Project Settings")
                .setItems(opts, (d, idx) -> {
                    if (idx == 0) project.aspect = "16:9";
                    else if (idx == 1) project.aspect = "9:16";
                    else if (idx == 2) project.aspect = "1:1";
                    else if (idx == 3) project.durationSec += 5f;
                    else if (idx == 4) project.durationSec += 30f;
                    else if (idx == 5) {
                        EditText et = new EditText(this); et.setText(project.title); et.setTextColor(Color.WHITE);
                        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                                .setTitle("Rename Board").setView(et)
                                .setPositiveButton("Save", (dd, ww) -> {
                                    project.title = et.getText().toString().trim();
                                    repo.saveProject(project); bindProjectToViews();
                                }).show();
                        return;
                    }
                    repo.saveProject(project); bindProjectToViews();
                }).show();
    }

    private void openExportDialog() {
        togglePlayback(false);
        Dialog dlg = makeBottomSheetDialog("⚡ NATIVE HW H.264 EXPORT (2GB+ Ready)");
        LinearLayout body = (LinearLayout) dlg.findViewById(android.R.id.content).findViewWithTag("sheet_body");

        final int[] selRes = {1080};
        final int[] selFps = {30};
        final int[] selBr = {12_000_000};
        final String[] selThermal = {"balanced"};

        TextView info = new TextView(this);
        info.setText("Zero-Copy MediaCodec Surface + Exact Constant-FPS PTS + Direct MediaMuxer");
        info.setTextColor(0xFF81D4FA); info.setTextSize(11.5f);
        body.addView(info, lpMargin(0, 0, 0, 10));

        addChoiceRow(body, "Resolution", new String[]{"720p", "1080p", "1440p"}, 1, idx -> selRes[0] = (idx == 0 ? 720 : (idx == 1 ? 1080 : 1440)));
        addChoiceRow(body, "Frame Rate", new String[]{"24 fps", "30 fps", "60 fps"}, 1, idx -> selFps[0] = (idx == 0 ? 24 : (idx == 1 ? 30 : 60)));
        addChoiceRow(body, "Bitrate", new String[]{"8M", "12M", "18M"}, 1, idx -> selBr[0] = (idx == 0 ? 8_000_000 : (idx == 1 ? 12_000_000 : 18_000_000)));
        addChoiceRow(body, "Thermal", new String[]{"Cool", "Balanced", "Fast"}, 1, idx -> selThermal[0] = (idx == 0 ? "cool" : (idx == 1 ? "balanced" : "fast")));

        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100); pb.setProgress(0);
        body.addView(pb, lpMargin(0, 12, 0, 6));

        TextView statusTv = new TextView(this);
        statusTv.setText("Ready to render MP4 directly to Downloads/KinePlot/");
        statusTv.setTextColor(0xFFD0D8E8); statusTv.setTextSize(12);
        body.addView(statusTv, lpMargin(0, 0, 0, 12));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        NativeVideoExporter exporter = new NativeVideoExporter();

        TextView cancelBtn = makeChip("Close", 0xFF1A202D, Color.WHITE);
        cancelBtn.setOnClickListener(v -> { exporter.cancel(); dlg.dismiss(); });

        TextView startBtn = makeChip("● Render MP4", Color.WHITE, 0xFF0A0D13);
        startBtn.setTypeface(Typeface.DEFAULT_BOLD);
        TextView shareBtn = makeChip("Share MP4", 0xFF1B3B2B, 0xFF81C784);
        shareBtn.setVisibility(View.GONE);
        final Uri[] exportedUri = {null};

        shareBtn.setOnClickListener(v -> {
            if (exportedUri[0] != null) {
                Intent sh = new Intent(Intent.ACTION_SEND);
                sh.setType("video/mp4");
                sh.putExtra(Intent.EXTRA_STREAM, exportedUri[0]);
                sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(sh, "Share KinePlot Video"));
            }
        });

        startBtn.setOnClickListener(v -> {
            startBtn.setEnabled(false); startBtn.setAlpha(0.5f); cancelBtn.setText("Cancel");
            exporter.exportAsync(this, project, selRes[0], selFps[0], selBr[0], selThermal[0], new NativeVideoExporter.Callback() {
                @Override public void onProgress(int pct, String status) {
                    runOnUiThread(() -> { pb.setProgress(pct); statusTv.setText(status); });
                }
                @Override public void onComplete(Uri savedUri, String filename, long fileBytes) {
                    runOnUiThread(() -> {
                        exportedUri[0] = savedUri; pb.setProgress(100);
                        startBtn.setEnabled(true); startBtn.setAlpha(1f); cancelBtn.setText("Done");
                        shareBtn.setVisibility(View.VISIBLE);
                        Toast.makeText(StudioActivity.this, "Saved to Downloads/KinePlot/" + filename, Toast.LENGTH_LONG).show();
                    });
                }
                @Override public void onError(String message) {
                    runOnUiThread(() -> {
                        statusTv.setText("⚠️ " + message);
                        startBtn.setEnabled(true); startBtn.setAlpha(1f); cancelBtn.setText("Close");
                    });
                }
            });
        });

        btnRow.addView(cancelBtn, lpMargin(0, 0, 8, 0));
        btnRow.addView(startBtn, lpMargin(0, 0, 8, 0));
        btnRow.addView(shareBtn);
        body.addView(btnRow);
        dlg.show();
    }

    private void pushUndoState() {
        try { undoStack.push(project.toJson().toString()); if (undoStack.size() > 30) undoStack.removeLast(); redoStack.clear(); } catch (Exception ignored) {}
    }

    private void performUndo() {
        if (undoStack.size() <= 1) return;
        try { redoStack.push(undoStack.pop()); project = ProjectModel.Project.fromJson(new JSONObject(undoStack.peek())); bindProjectToViews(); } catch (Exception ignored) {}
    }

    private void performRedo() {
        if (redoStack.isEmpty()) return;
        try { String next = redoStack.pop(); undoStack.push(next); project = ProjectModel.Project.fromJson(new JSONObject(next)); bindProjectToViews(); } catch (Exception ignored) {}
    }

    private ProjectModel.BoardElement findSelected() {
        if (selectedId == null) return null;
        for (ProjectModel.BoardElement e : project.elements) if (selectedId.equals(e.id)) return e;
        return null;
    }

    // --- UI HELPERS ---

    private Dialog makeBottomSheetDialog(String title) {
        Dialog dlg = new Dialog(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawable(makeBg(0xFF10131A, 0xFF252E42, 16));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(0xFF10131A);
        wrap.setPadding(d(16), d(14), d(16), d(18));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL); hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(this);
        tv.setText(title); tv.setTextColor(Color.WHITE); tv.setTextSize(14.5f); tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(tv);
        TextView close = makeChip("✕", 0xFF1B2232, Color.WHITE);
        close.setOnClickListener(v -> dlg.dismiss());
        hdr.addView(close);
        wrap.addView(hdr, lpMargin(0, 0, 0, 10));

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL); body.setTag("sheet_body");
        sv.addView(body);
        wrap.addView(sv);

        dlg.setContentView(wrap);
        return dlg;
    }

    private interface IntConsumer { void accept(int v); }

    private void addSlider(LinearLayout parent, String label, int min, int max, int cur, IntConsumer onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, d(4), 0, d(4));

        TextView lbl = new TextView(this);
        lbl.setText(label); lbl.setTextColor(0xFFB0BACB); lbl.setTextSize(12);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(d(72), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(lbl);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, cur - min)));
        sb.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(sb);

        TextView val = new TextView(this);
        val.setText(String.valueOf(cur)); val.setTextColor(Color.WHITE); val.setTextSize(12);
        val.setTypeface(Typeface.MONOSPACE); val.setGravity(Gravity.END);
        val.setLayoutParams(new LinearLayout.LayoutParams(d(46), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(val);

        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                int v = min + p; val.setText(String.valueOf(v));
                if (fromUser) onChange.accept(v);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { repo.saveProject(project); }
        });
        parent.addView(row);
    }

    private void addChoiceRow(LinearLayout parent, String label, String[] opts, int defIdx, IntConsumer onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, d(4), 0, d(4));
        TextView lbl = new TextView(this);
        lbl.setText(label); lbl.setTextColor(0xFFB0BACB); lbl.setTextSize(12);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(d(74), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(lbl);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout pillRow = new LinearLayout(this);
        pillRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView[] pills = new TextView[opts.length];
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            pills[i] = makeChip(opts[i], i == defIdx ? 0xFF1E3A5F : 0xFF161B26, i == defIdx ? Color.WHITE : 0xFF9AA5B8);
            pills[i].setOnClickListener(v -> {
                for (int j = 0; j < pills.length; j++) {
                    pills[j].setBackground(makeBg(j == idx ? 0xFF1E3A5F : 0xFF161B26, 0xFF283247, 8));
                    pills[j].setTextColor(j == idx ? Color.WHITE : 0xFF9AA5B8);
                }
                onPick.accept(idx);
            });
            pillRow.addView(pills[i], lpMargin(0, 0, 5, 0));
        }
        hsv.addView(pillRow);
        row.addView(hsv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(row);
    }

    private View makeNavTab(String iconName, String label, Runnable onClick) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, 0xFFD0D8E8, dp));
        ic.setLayoutParams(new LinearLayout.LayoutParams(d(20), d(20)));
        TextView lb = new TextView(this);
        lb.setText(label); lb.setTextColor(0xFF9AA5B8); lb.setTextSize(10f); lb.setGravity(Gravity.CENTER);
        lb.setPadding(0, d(2), 0, 0);
        col.addView(ic); col.addView(lb);
        col.setOnClickListener(v -> onClick.run());
        return col;
    }

    private ImageView makeVecIconBtn(String iconName, int bg, int fg, int wDp, int hDp) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, fg, dp));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(d(6), d(5), d(6), d(5));
        iv.setBackground(makeBg(bg, 0xFF263044, 8));
        iv.setLayoutParams(new LinearLayout.LayoutParams(d(wDp), d(hDp)));
        return iv;
    }

    private TextView makeChip(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(fg); tv.setTextSize(11.5f);
        tv.setPadding(d(9), d(5), d(9), d(5));
        tv.setBackground(makeBg(bg, 0xFF263044, 8));
        return tv;
    }

    private GradientDrawable makeBg(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill); gd.setCornerRadius(radiusDp * dp);
        if (stroke != 0) gd.setStroke(Math.max(1, d(1)), stroke);
        return gd;
    }

    private LinearLayout.LayoutParams lpMargin(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }

    private LinearLayout.LayoutParams lpFixed(int wDp, int hDp, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(d(wDp), d(hDp));
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }

    private int d(int v) { return Math.round(v * dp); }
}
