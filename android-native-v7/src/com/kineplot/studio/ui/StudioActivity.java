package com.kineplot.studio.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.kineplot.studio.engine.NativeSfxEngine;
import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.AppSettings;
import com.kineplot.studio.storage.ProjectRepository;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * KinePlot Studio 3D — Alight Motion / CapCut Pro-Grade Native Android Workspace (v7.3.0):
 * - Clean 46dp Top Header (full readable title, Undo/Redo, 2D/3D, Export)
 * - Unobstructed 60fps 3D Viewport with sleek right-edge Vertical Glass Tool Rail (Select/Pan/Yarn/Sketch/Orbit/Focus)
 * - Broadcast Transport Strip (centered Play/Pause, tabular Mono TC, smart Keyframe, Loop, Horseshoe Magnet, Marker)
 * - Pure-Icon NLE Timeline Action Strip + Multi-Track Timeline Canvas
 * - Grouped Alight Motion Split-Deck Control Panels via StudioTraysHelper & ProUiWidgets
 */
public class StudioActivity extends Activity {

    static final int REQ_PICK_IMAGE = 201;
    static final int REQ_PICK_VIDEO = 202;
    static final int REQ_PICK_AUDIO = 203;
    static final int REQ_PICK_MUSIC = 204;
    static final int REQ_SAVE_JSON  = 205;
    static final int REQ_LOAD_JSON  = 206;
    static final int REQ_REPLACE_IMAGE = 207;
    static final int REQ_REPLACE_VIDEO = 208;
    static final int REQ_REPLACE_AUDIO = 209;

    ProjectRepository repo;
    ProjectModel.Project project;
    float dp;

    StageView stageView;
    TimelineView timelineView;
    private MediaPlayer voPlayer, musicPlayer, videoAudioPlayer;
    private String activeVoUri = null, activeMusicUri = null, activeVideoAudioUri = null;
    private String activeVoId = null, activeMusicId = null, activeVideoElId = null;

    private LinearLayout timelineDeckContainer;
    private LinearLayout splitTrayContainer;
    TextView splitTrayTitle;
    private ImageView splitTrayIcon;
    private LinearLayout splitTrayBody;
    private String activeTrayKey = null;

    private final String[] navKeys = {"add", "edit", "fx", "camera", "layers", "project"};
    private final ImageView[] navIcons = new ImageView[6];
    private final TextView[] navLabels = new TextView[6];
    private final LinearLayout[] navCells = new LinearLayout[6];

    private TextView titleView, subtitleView, timecodeView, durationView, dimTogglePill;
    private ImageView playBtn, trayPlayIcon, btnLoop, btnSnap, btnSmartKf;
    private ImageView btnCamViewIco, btnGuidesIco, btnMultiIco;
    private final ImageView[] railTools = new ImageView[5];
    private final String[] railModes = {"select", "pan", "yarn", "sketch", "orbit"};

    private LinearLayout selActionStrip;
    private TextView selNameLbl, selEditBtn, selDialBtn, selSplitBtn, selDupBtn;

    float currentTimeSec = 0f;
    private boolean isPlaying = false;
    private boolean loopEnabled = true;
    boolean autoKfEnabled = true;
    private boolean snapEnabled = true;
    private boolean camViewMode = true;
    private boolean showGuides = false;
    String selectedId = null;
    String selectedAudioId = null;
    String activeCamEase = "easeInOutCubic";
    private ProjectModel.BoardElement clipboardElement = null;
    NativeSfxEngine sfxEngine;
    private boolean multiSelectMode = false;
    final Set<String> multiSelectedIds = new HashSet<>();
    private final Set<String> playedSfxIds = new HashSet<>();

    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();

    private static final int[] MARKER_PALETTE = {0xFFFBBF24, 0xFF38BDF8, 0xFFF43F5E, 0xFF4ADE80, 0xFFC084FC};

    private long lastFrameNs = 0L;
    private final Choreographer.FrameCallback playCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!isPlaying || project == null) return;
            if (lastFrameNs > 0) {
                float dt = (frameTimeNanos - lastFrameNs) / 1_000_000_000f;
                currentTimeSec += Math.min(0.1f, dt);
                if (currentTimeSec >= project.durationSec) {
                    if (loopEnabled) { currentTimeSec = 0f; playedSfxIds.clear(); syncAudioPlayback(true); }
                    else { currentTimeSec = project.durationSec; togglePlayback(false); }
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
        getWindow().setStatusBarColor(0xFF07080B);
        getWindow().setNavigationBarColor(0xFF090B0F);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        dp = getResources().getDisplayMetrics().density;
        KinePlotTheme.ensureFonts(this);
        repo = new ProjectRepository(this);
        sfxEngine = new NativeSfxEngine();
        sfxEngine.setEnabled(AppSettings.getSfxEnabled(this));
        autoKfEnabled = AppSettings.getAutoKf(this);
        snapEnabled = AppSettings.getSnapEnabled(this);

        String projId = getIntent().getStringExtra("project_id");
        project = repo.loadProject(projId);
        if (project == null) {
            project = ProjectModel.Project.createHarbourSyndicateTemplate();
            repo.saveProject(project);
        }
        sfxEngine.setVolume(project.sfxVolume);

        setContentView(buildStudioUi());
        pushUndoState();
        bindProjectToViews();
    }

    @Override protected void onPause() { super.onPause(); togglePlayback(false); if (project != null) repo.saveProject(project); }
    @Override protected void onDestroy() { togglePlayback(false); releaseAudioPlayers(); if (stageView != null) stageView.releaseCaches(); super.onDestroy(); }
    @Override public void onBackPressed() { if (activeTrayKey != null) { closeSplitTray(); return; } super.onBackPressed(); }

    private View buildStudioUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF07080B);

        // =====================================================================
        // 1. SLEEK 48dp PRO TOP APP BAR (Full Readable Title + Compact Icons)
        // =====================================================================
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(d(10), d(8), d(10), d(8));
        topBar.setBackgroundColor(0xFF0B0D12);

        ImageView backBtn = makeVecIconBtn("back", 0xFF151923, Color.WHITE, 34, 34);
        backBtn.setOnClickListener(v -> finish());
        topBar.addView(backBtn, lpFixed(34, 34, 0, 0, 8, 0));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE); titleView.setTextSize(14.5f);
        titleView.setSingleLine(true); titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setTypeface(KinePlotTheme.display(this));
        titleCol.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextColor(0xFF7B859A); subtitleView.setTextSize(9.5f);
        subtitleView.setSingleLine(true); subtitleView.setTypeface(KinePlotTheme.mono(this));
        titleCol.addView(subtitleView);
        topBar.addView(titleCol);

        dimTogglePill = makeChip("3D", 0xFF2E2212, 0xFFE9A84C);
        dimTogglePill.setTypeface(KinePlotTheme.mono(this));
        dimTogglePill.setPadding(d(9), d(6), d(9), d(6));
        dimTogglePill.setOnClickListener(v -> set3DMode(!project.is3D));
        topBar.addView(dimTogglePill, lpMargin(4, 0, 5, 0));

        ImageView undoBtn = makeVecIconBtn("undo", 0xFF151923, Color.WHITE, 32, 32);
        undoBtn.setOnClickListener(v -> performUndo());
        topBar.addView(undoBtn, lpFixed(32, 32, 0, 0, 4, 0));

        ImageView redoBtn = makeVecIconBtn("redo", 0xFF151923, Color.WHITE, 32, 32);
        redoBtn.setOnClickListener(v -> performRedo());
        topBar.addView(redoBtn, lpFixed(32, 32, 0, 0, 6, 0));

        LinearLayout expPill = new LinearLayout(this);
        expPill.setOrientation(LinearLayout.HORIZONTAL); expPill.setGravity(Gravity.CENTER);
        expPill.setPadding(d(10), d(6), d(11), d(6));
        expPill.setBackground(KinePlotTheme.rippleBg(Color.WHITE, 0, 9, dp));
        ImageView expIc = new ImageView(this);
        expIc.setImageDrawable(VectorIcons.create("export_up", 0xFF090A0D, dp));
        expPill.addView(expIc, lpFixed(14, 14, 0, 0, 4, 0));
        TextView expTxt = new TextView(this);
        expTxt.setText("Export"); expTxt.setTextColor(0xFF090A0D); expTxt.setTextSize(11.5f);
        expTxt.setTypeface(KinePlotTheme.display(this));
        expPill.addView(expTxt);
        expPill.setOnClickListener(v -> openSplitTray("export", "export_up", "Export Master Video"));
        topBar.addView(expPill);
        root.addView(topBar);

        // =====================================================================
        // 2. UNOBSTRUCTED 60FPS 3D STAGE + RIGHT-EDGE GLASS ICON TOOL RAIL
        // =====================================================================
        FrameLayout stageWrap = new FrameLayout(this);
        stageWrap.setBackgroundColor(0xFF050609);

        stageView = new StageView(this);
        stageView.setListener(new StageView.Listener() {
            @Override public void onElementSelected(ProjectModel.BoardElement el) {
                selectedId = el != null ? el.id : null;
                selectedAudioId = null;
                if (multiSelectMode && el != null) {
                    if (multiSelectedIds.contains(el.id)) multiSelectedIds.remove(el.id);
                    else multiSelectedIds.add(el.id);
                    Toast.makeText(StudioActivity.this, multiSelectedIds.size() + " selected", Toast.LENGTH_SHORT).show();
                }
                timelineView.setSelectedId(selectedId);
                updateSelectionChrome();
                if ("edit".equals(activeTrayKey)) populateSplitTray("edit");
            }
            @Override public void onBoardModified() { pushUndoState(); repo.saveProject(project); }
            @Override public void onCameraModified(ProjectModel.CameraState cam) {
                project.baseCamera = cam.copy();
                if (autoKfEnabled) { project.upsertCameraKeyframe(currentTimeSec, cam, activeCamEase); timelineView.invalidate(); }
            }
            @Override public void onYarnConnected(ProjectModel.BoardElement from, ProjectModel.BoardElement to) {
                ProjectModel.YarnConnection c = new ProjectModel.YarnConnection();
                c.fromId = from.id; c.toId = to.id; c.label = "LINK"; c.color = 0xFFE53935; c.style = "yarn";
                project.connections.add(c);
                pushUndoState(); repo.saveProject(project); stageView.invalidate();
                Toast.makeText(StudioActivity.this, "Linked " + from.title + " → " + to.title, Toast.LENGTH_SHORT).show();
            }
            @Override public void onSketchCompleted(List<Float> worldPoints) {
                createFreehandSketchElement(worldPoints);
            }
        });
        FrameLayout.LayoutParams svLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        svLp.gravity = Gravity.CENTER;
        stageWrap.addView(stageView, svLp);
        stageWrap.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or_, ob) -> {
            int pw = r - l - d(16), ph = b - t - d(18);
            if (pw <= 0 || ph <= 0 || project == null) return;
            float targetRatio = project.getAspectFloat();
            int tw = pw, th = Math.round(pw / targetRatio);
            if (th > ph) { th = ph; tw = Math.round(ph * targetRatio); }
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) stageView.getLayoutParams();
            if (lp.width != tw || lp.height != th) {
                lp.width = tw; lp.height = th; lp.gravity = Gravity.CENTER;
                stageView.setLayoutParams(lp);
            }
        });

        // Subtle Top-Left Micro Viewport Controls (Cam View, Guides, Multi, Fullscreen Rotate — tiny 28dp glass circles!)
        LinearLayout topLeftHud = new LinearLayout(this);
        topLeftHud.setOrientation(LinearLayout.HORIZONTAL);
        topLeftHud.setPadding(d(4), d(3), d(4), d(3));
        topLeftHud.setBackground(KinePlotTheme.roundBg(0xB80A0C12, 0x1EFFFFFF, 99, dp));

        btnCamViewIco = makeMiniRailBtn("camera", KinePlotTheme.CYAN, () -> {
            camViewMode = !camViewMode; stageView.setCamViewMode(camViewMode);
            btnCamViewIco.setImageDrawable(VectorIcons.create("camera", camViewMode ? KinePlotTheme.CYAN : 0xFF7B859A, dp));
            Toast.makeText(this, camViewMode ? "Camera Preview ON" : "Free Roam View", Toast.LENGTH_SHORT).show();
        });
        btnGuidesIco = makeMiniRailBtn("grid", 0xFF9DA6B8, () -> {
            showGuides = !showGuides; stageView.setShowGuides(showGuides);
            btnGuidesIco.setImageDrawable(VectorIcons.create("grid", showGuides ? KinePlotTheme.CYAN : 0xFF9DA6B8, dp));
        });
        btnMultiIco = makeMiniRailBtn("group", 0xFF9DA6B8, () -> {
            multiSelectMode = !multiSelectMode; if (!multiSelectMode) multiSelectedIds.clear();
            btnMultiIco.setImageDrawable(VectorIcons.create("group", multiSelectMode ? 0xFFE9A84C : 0xFF9DA6B8, dp));
            Toast.makeText(this, multiSelectMode ? "Multi-Select ON" : "Multi-Select OFF", Toast.LENGTH_SHORT).show();
        });
        ImageView rotIco = makeMiniRailBtn("fullscreen", 0xFF9DA6B8, () -> {
            int cur = getResources().getConfiguration().orientation;
            setRequestedOrientation(cur == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        });
        topLeftHud.addView(btnCamViewIco, lpFixed(28, 28, 1, 0, 2, 0));
        topLeftHud.addView(btnGuidesIco, lpFixed(28, 28, 1, 0, 2, 0));
        topLeftHud.addView(btnMultiIco, lpFixed(28, 28, 1, 0, 2, 0));
        topLeftHud.addView(rotIco, lpFixed(28, 28, 1, 0, 1, 0));

        FrameLayout.LayoutParams tlLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlLp.gravity = Gravity.TOP | Gravity.START; tlLp.setMargins(d(8), d(8), 0, 0);
        stageWrap.addView(topLeftHud, tlLp);

        // Sleek Right-Edge Vertical Glass Tool Rail (Alight Motion / Procreate Style: Select, Pan, Yarn, Sketch, Orbit, Focus)
        LinearLayout rightRail = new LinearLayout(this);
        rightRail.setOrientation(LinearLayout.VERTICAL);
        rightRail.setGravity(Gravity.CENTER_HORIZONTAL);
        rightRail.setPadding(d(3), d(4), d(3), d(4));
        rightRail.setBackground(KinePlotTheme.roundBg(0xC00A0C12, 0x20FFFFFF, 16, dp));

        String[] railIcons = {"pointer", "pan_hand", "yarn_link", "pen_sketch", "orbit_3d"};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            railTools[i] = makeMiniRailBtn(railIcons[i], i == 0 ? KinePlotTheme.CYAN : 0xFF9DA6B8, () -> setToolMode(railModes[idx]));
            if (i == 0) railTools[i].setBackground(KinePlotTheme.roundBg(0x284CC2FF, 0x554CC2FF, 10, dp));
            rightRail.addView(railTools[i], lpFixed(30, 30, 0, 1, 0, 2));
        }
        View rDiv = new View(this); rDiv.setBackgroundColor(0x22FFFFFF);
        rightRail.addView(rDiv, lpFixed(18, 1, 0, 2, 0, 3));
        ImageView focusIco = makeMiniRailBtn("focus", 0xFFCBD5E1, this::focusSelectedElement);
        rightRail.addView(focusIco, lpFixed(30, 30, 0, 1, 0, 1));

        FrameLayout.LayoutParams rrLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rrLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL; rrLp.setMargins(0, 0, d(8), 0);
        stageWrap.addView(rightRail, rrLp);

        root.addView(stageWrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.32f));

        // =====================================================================
        // 3. CONTEXTUAL SELECTION MICRO-BAR (Slim 34dp Strip — Only Visible When Selected!)
        // =====================================================================
        selActionStrip = new LinearLayout(this);
        selActionStrip.setOrientation(LinearLayout.HORIZONTAL);
        selActionStrip.setGravity(Gravity.CENTER_VERTICAL);
        selActionStrip.setBackgroundColor(0xFF10141E);
        selActionStrip.setPadding(d(10), d(4), d(10), d(4));
        selActionStrip.setVisibility(View.GONE);

        selNameLbl = new TextView(this);
        selNameLbl.setTextColor(KinePlotTheme.CYAN); selNameLbl.setTextSize(10.5f);
        selNameLbl.setTypeface(KinePlotTheme.mono(this));
        selNameLbl.setSingleLine(true); selNameLbl.setEllipsize(TextUtils.TruncateAt.END);
        selNameLbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        selActionStrip.addView(selNameLbl);

        selEditBtn = makeChip("Inspect", 0xFF1A2538, Color.WHITE); selEditBtn.setOnClickListener(v -> {
            if (selectedAudioId != null && selectedId == null) openSplitTray("fx_audio", "music", "Audio & SFX Mixer");
            else openSplitTray("edit", "edit", "Element Inspector");
        });
        selDialBtn = makeChip("3D Dial", 0xFF171C28, 0xFFCBD5E1); selDialBtn.setOnClickListener(v -> openSplitTray("dial", "orbit_3d", "3D Transform Dial"));
        selSplitBtn = makeChip("Split", 0xFF2B2214, 0xFFE9A84C); selSplitBtn.setOnClickListener(v -> {
            if (selectedAudioId != null && selectedId == null) splitSelectedAudioClip();
            else splitSelectedClip();
        });
        selDupBtn = makeChip("Dup", 0xFF171C28, 0xFFCBD5E1); selDupBtn.setOnClickListener(v -> {
            if (selectedAudioId != null && selectedId == null) duplicateSelectedAudioClip();
            else { copySelected(); pasteClipboard(); }
        });
        selActionStrip.addView(selEditBtn, lpMargin(4, 0, 4, 0));
        selActionStrip.addView(selDialBtn, lpMargin(0, 0, 4, 0));
        selActionStrip.addView(selSplitBtn, lpMargin(0, 0, 4, 0));
        selActionStrip.addView(selDupBtn);
        root.addView(selActionStrip);

        // =====================================================================
        // 4. LOWER SPLIT-DECK HOST (NLE Timeline Deck vs Pro Inspector Trays)
        // =====================================================================
        FrameLayout lowerDeckHost = new FrameLayout(this);
        lowerDeckHost.setBackgroundColor(0xFF0C0E14);

        // --- A. TIMELINE DECK ---
        timelineDeckContainer = new LinearLayout(this);
        timelineDeckContainer.setOrientation(LinearLayout.VERTICAL);

        View tlDiv = new View(this); tlDiv.setBackgroundColor(0x1CFFFFFF);
        timelineDeckContainer.addView(tlDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        // Pro Broadcast Transport Bar (Left TC | Center Play/Step | Right Keyframe, Loop, Magnet, Marker)
        LinearLayout transRow = new LinearLayout(this);
        transRow.setOrientation(LinearLayout.HORIZONTAL); transRow.setGravity(Gravity.CENTER_VERTICAL);
        transRow.setPadding(d(10), d(6), d(10), d(6));

        LinearLayout tcCol = new LinearLayout(this); tcCol.setOrientation(LinearLayout.VERTICAL);
        timecodeView = new TextView(this);
        timecodeView.setText("00:00.00"); timecodeView.setTextColor(Color.WHITE); timecodeView.setTextSize(12f);
        timecodeView.setTypeface(KinePlotTheme.mono(this));
        durationView = new TextView(this);
        durationView.setText("/ 00:14.0"); durationView.setTextColor(0xFF6B768B); durationView.setTextSize(9f);
        durationView.setTypeface(KinePlotTheme.mono(this));
        tcCol.addView(timecodeView); tcCol.addView(durationView);
        transRow.addView(tcCol);

        transRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        ImageView stepBack = makeVecIconBtn("step_back", 0xFF151923, Color.WHITE, 30, 30);
        stepBack.setOnClickListener(v -> { currentTimeSec = Math.max(0f, currentTimeSec - (1f / project.fps)); updateTimeUi(); });
        transRow.addView(stepBack, lpFixed(30, 30, 0, 0, 6, 0));

        playBtn = new ImageView(this);
        playBtn.setImageDrawable(VectorIcons.create("play_glyph", 0xFF07080B, dp));
        playBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        playBtn.setPadding(d(9), d(9), d(8), d(9));
        playBtn.setBackground(KinePlotTheme.rippleBg(Color.WHITE, 0, 99, dp));
        playBtn.setOnClickListener(v -> togglePlayback(!isPlaying));
        transRow.addView(playBtn, lpFixed(36, 36, 0, 0, 6, 0));

        ImageView stepFwd = makeVecIconBtn("step_fwd", 0xFF151923, Color.WHITE, 30, 30);
        stepFwd.setOnClickListener(v -> { currentTimeSec = Math.min(project.durationSec, currentTimeSec + (1f / project.fps)); updateTimeUi(); });
        transRow.addView(stepFwd, lpFixed(30, 30, 0, 0, 0, 0));

        transRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        btnSmartKf = makeVecIconBtn("keyframe_add", 0xFF142438, KinePlotTheme.CYAN, 31, 30);
        btnSmartKf.setOnClickListener(v -> {
            if (selectedId != null) addElementKeyframeAtCurrent();
            else {
                project.upsertCameraKeyframe(currentTimeSec, stageView.getCameraState(), activeCamEase);
                pushUndoState(); repo.saveProject(project); timelineView.invalidate();
                Toast.makeText(this, String.format(Locale.US, "Camera KF saved at %.2fs", currentTimeSec), Toast.LENGTH_SHORT).show();
            }
        });
        transRow.addView(btnSmartKf, lpFixed(31, 30, 0, 0, 4, 0));

        btnLoop = makeVecIconBtn("loop", 0xFF1D2434, Color.WHITE, 30, 30);
        btnLoop.setOnClickListener(v -> {
            loopEnabled = !loopEnabled;
            btnLoop.setImageDrawable(VectorIcons.create("loop", loopEnabled ? Color.WHITE : 0xFF6B768B, dp));
            btnLoop.setBackground(KinePlotTheme.rippleBg(loopEnabled ? 0xFF1D2434 : 0xFF12151E, 0x1CFFFFFF, 8, dp));
        });
        transRow.addView(btnLoop, lpFixed(30, 30, 0, 0, 4, 0));

        btnSnap = makeVecIconBtn("magnet", 0xFF142438, KinePlotTheme.CYAN, 30, 30);
        btnSnap.setOnClickListener(v -> {
            snapEnabled = !snapEnabled; timelineView.setSnapEnabled(snapEnabled);
            btnSnap.setImageDrawable(VectorIcons.create("magnet", snapEnabled ? KinePlotTheme.CYAN : 0xFF6B768B, dp));
            btnSnap.setBackground(KinePlotTheme.rippleBg(snapEnabled ? 0xFF142438 : 0xFF12151E, 0x1CFFFFFF, 8, dp));
        });
        transRow.addView(btnSnap, lpFixed(30, 30, 0, 0, 4, 0));

        ImageView markerBtn = makeVecIconBtn("marker", 0xFF151923, 0xFFFBBF24, 30, 30);
        markerBtn.setOnClickListener(v -> {
            ProjectModel.TimelineMarker mk = new ProjectModel.TimelineMarker();
            mk.timeSec = currentTimeSec;
            mk.color = MARKER_PALETTE[project.markers.size() % MARKER_PALETTE.length];
            project.markers.add(mk); repo.saveProject(project); timelineView.invalidate();
            Toast.makeText(this, String.format(Locale.US, "Marker at %.2fs", currentTimeSec), Toast.LENGTH_SHORT).show();
        });
        transRow.addView(markerBtn, lpFixed(30, 30, 0, 0, 0, 0));
        timelineDeckContainer.addView(transRow);

        // Clean Pure-Icon Timeline Action Strip (Zero Clunky Boxes!)
        HorizontalScrollView ribScroll = new HorizontalScrollView(this); ribScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout ribRow = new LinearLayout(this); ribRow.setOrientation(LinearLayout.HORIZONTAL); ribRow.setGravity(Gravity.CENTER_VERTICAL);
        ribRow.setPadding(d(10), d(2), d(10), d(5));

        addRibIcon(ribRow, "split", 0xFFE9A84C, this::splitSelectedClip);
        addRibIcon(ribRow, "cut", 0xFFCBD5E1, () -> { copySelected(); deleteSelected(); });
        addRibIcon(ribRow, "copy", 0xFFCBD5E1, this::copySelected);
        addRibIcon(ribRow, "paste", 0xFFCBD5E1, this::pasteClipboard);
        addRibDivider(ribRow);
        addRibIcon(ribRow, "layer_up", KinePlotTheme.CYAN, () -> timelineView.shiftSelectedLayer(-1));
        addRibIcon(ribRow, "layer_down", KinePlotTheme.CYAN, () -> timelineView.shiftSelectedLayer(1));
        addRibIcon(ribRow, "group", 0xFFE9A84C, this::groupSelected);
        addRibDivider(ribRow);
        addRibIcon(ribRow, "zoom_in", 0xFF9DA6B8, () -> timelineView.zoomIn());
        addRibIcon(ribRow, "zoom_out", 0xFF9DA6B8, () -> timelineView.zoomOut());
        addRibIcon(ribRow, "fullscreen", 0xFF9DA6B8, () -> timelineView.zoomFit());
        addRibDivider(ribRow);
        addRibIcon(ribRow, "mic", 0xFF4ADE80, () -> pickMedia("audio/*", REQ_PICK_AUDIO));
        addRibIcon(ribRow, "music", 0xFFC084FC, () -> pickMedia("audio/*", REQ_PICK_MUSIC));
        addRibDivider(ribRow);
        addRibIcon(ribRow, "delete", 0xFFFF6B6B, this::deleteSelected);

        ribScroll.addView(ribRow);
        timelineDeckContainer.addView(ribScroll);

        timelineView = new TimelineView(this);
        timelineView.setListener(new TimelineView.Listener() {
            @Override public void onTimeScrubbed(float timeSec) { currentTimeSec = timeSec; updateTimeUi(); }
            @Override public void onElementSelected(ProjectModel.BoardElement el) {
                selectedId = el != null ? el.id : null;
                selectedAudioId = null;
                stageView.setSelectedId(selectedId);
                updateSelectionChrome();
            }
            @Override public void onAudioClipSelected(ProjectModel.AudioClip ac) {
                selectedId = null;
                selectedAudioId = ac != null ? ac.id : null;
                stageView.setSelectedId(null);
                updateSelectionChrome();
                if ("fx".equals(activeTrayKey) || "fx_audio".equals(activeTrayKey)) populateSplitTray(activeTrayKey);
            }
            @Override public void onTrackRailTapped(String track) {
                if ("audio".equals(track)) openSplitTray("fx_audio", "music", "Audio & SFX Mixer");
                else if ("camera".equals(track)) openSplitTray("camera", "camera", "Camera Studio");
            }
            @Override public void onTimelineModified() { pushUndoState(); repo.saveProject(project); stageView.invalidate(); refreshLiveAudio(); }
        });
        timelineDeckContainer.addView(timelineView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        lowerDeckHost.addView(timelineDeckContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- B. PRO SPLIT-DECK INSPECTOR TRAY ---
        splitTrayContainer = new LinearLayout(this);
        splitTrayContainer.setOrientation(LinearLayout.VERTICAL);
        splitTrayContainer.setBackgroundColor(0xFF0C0E14);
        splitTrayContainer.setVisibility(View.GONE);

        LinearLayout grabWrap = new LinearLayout(this); grabWrap.setGravity(Gravity.CENTER); grabWrap.setPadding(0, d(6), 0, d(2));
        View grabPill = new View(this); grabPill.setBackground(KinePlotTheme.roundBg(0x36FFFFFF, 0, 99, dp));
        grabWrap.addView(grabPill, lpFixed(34, 3, 0, 0, 0, 0));
        splitTrayContainer.addView(grabWrap);

        LinearLayout trayHdr = new LinearLayout(this);
        trayHdr.setOrientation(LinearLayout.HORIZONTAL); trayHdr.setGravity(Gravity.CENTER_VERTICAL);
        trayHdr.setPadding(d(12), d(4), d(12), d(8));

        splitTrayIcon = new ImageView(this);
        splitTrayIcon.setScaleType(ImageView.ScaleType.FIT_CENTER); splitTrayIcon.setPadding(d(5), d(5), d(5), d(5));
        splitTrayIcon.setBackground(KinePlotTheme.roundBg(0x1E4CC2FF, 0x384CC2FF, 8, dp));
        trayHdr.addView(splitTrayIcon, lpFixed(26, 26, 0, 0, 8, 0));

        splitTrayTitle = new TextView(this);
        splitTrayTitle.setTextColor(Color.WHITE); splitTrayTitle.setTextSize(14f);
        splitTrayTitle.setSingleLine(true); splitTrayTitle.setEllipsize(TextUtils.TruncateAt.END);
        splitTrayTitle.setTypeface(KinePlotTheme.display(this));
        splitTrayTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        trayHdr.addView(splitTrayTitle);

        trayPlayIcon = makeVecIconBtn("play_glyph", Color.WHITE, 0xFF090A0D, 30, 30);
        trayPlayIcon.setBackground(KinePlotTheme.rippleBg(Color.WHITE, 0, 99, dp));
        trayPlayIcon.setPadding(d(8), d(8), d(7), d(8));
        trayPlayIcon.setOnClickListener(v -> togglePlayback(!isPlaying));
        trayHdr.addView(trayPlayIcon, lpFixed(30, 30, 0, 0, 6, 0));

        ImageView closeTray = makeVecIconBtn("close", 0xFF171C28, 0xFF9DA6B8, 30, 30);
        closeTray.setOnClickListener(v -> closeSplitTray());
        trayHdr.addView(closeTray, lpFixed(30, 30, 0, 0, 0, 0));
        splitTrayContainer.addView(trayHdr);

        View trayDivider = new View(this); trayDivider.setBackgroundColor(0x16FFFFFF);
        splitTrayContainer.addView(trayDivider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        ScrollView trayScroll = new ScrollView(this);
        splitTrayBody = new LinearLayout(this);
        splitTrayBody.setOrientation(LinearLayout.VERTICAL);
        splitTrayBody.setPadding(d(12), d(10), d(12), d(16));
        trayScroll.addView(splitTrayBody);
        splitTrayContainer.addView(trayScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        lowerDeckHost.addView(splitTrayContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(lowerDeckHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.05f));

        // =====================================================================
        // 5. ALIGHT MOTION / CAPCUT PRO BOTTOM DOCK (56dp)
        // =====================================================================
        View botDiv = new View(this); botDiv.setBackgroundColor(0x1CFFFFFF);
        root.addView(botDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(0xFF090B0F);
        bottomBar.setPadding(d(4), d(6), d(4), d(8));

        String[] navTitles = {"Add", "Edit", "Board FX", "Camera", "Layers", "Project"};
        String[] trayHeaders = {"Add Studio Assets", "Element Inspector", "Board FX & Audio", "Camera Studio", "Layers & Links", "Project & Templates"};
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            bottomBar.addView(makeNavTab(idx, navKeys[i], navTitles[i], () -> {
                if (navKeys[idx].equals(activeTrayKey)) closeSplitTray();
                else openSplitTray(navKeys[idx], navKeys[idx], trayHeaders[idx]);
            }));
        }
        root.addView(bottomBar);
        return root;
    }

    private void addRibIcon(LinearLayout parent, String icon, int color, Runnable onClick) {
        ImageView iv = makeVecIconBtn(icon, 0xFF151923, color, 32, 28);
        iv.setOnClickListener(v -> onClick.run());
        parent.addView(iv, lpFixed(32, 28, 0, 0, 5, 0));
    }

    private void addRibDivider(LinearLayout parent) {
        View v = new View(this); v.setBackgroundColor(0x1EFFFFFF);
        parent.addView(v, lpFixed(1, 18, 2, 0, 7, 0));
    }

    private ImageView makeMiniRailBtn(String icon, int color, Runnable onClick) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(icon, color, dp));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(d(6), d(6), d(6), d(6));
        iv.setOnClickListener(v -> onClick.run());
        return iv;
    }

    private void createFreehandSketchElement(List<Float> worldPoints) {
        if (worldPoints == null || worldPoints.size() < 6) return;
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < worldPoints.size(); i += 2) {
            minX = Math.min(minX, worldPoints.get(i)); maxX = Math.max(maxX, worldPoints.get(i));
            minY = Math.min(minY, worldPoints.get(i + 1)); maxY = Math.max(maxY, worldPoints.get(i + 1));
        }
        float cx = (minX + maxX) * 0.5f, cy = (minY + maxY) * 0.5f;
        ProjectModel.BoardElement el = new ProjectModel.BoardElement();
        el.type = "sketch"; el.title = "SKETCH"; el.x = cx; el.y = cy;
        el.width = Math.max(80f, (maxX - minX) + 32f); el.height = Math.max(60f, (maxY - minY) + 32f);
        for (int i = 0; i < worldPoints.size(); i += 2) {
            el.sketchPoints.add(worldPoints.get(i) - cx);
            el.sketchPoints.add(worldPoints.get(i + 1) - cy);
        }
        el.startSec = currentTimeSec; el.endSec = Math.min(project.durationSec, currentTimeSec + 6f);
        if (el.endSec - el.startSec < 1f) { el.startSec = 0f; el.endSec = project.durationSec; }
        el.trackLaneId = "lane_" + System.currentTimeMillis(); el.layerOrder = project.elements.size();
        project.elements.add(el); selectedId = el.id;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate();
        updateSelectionChrome();
    }

    private void groupSelected() {
        if (multiSelectedIds.size() < 2) {
            ProjectModel.BoardElement sel = findSelected();
            if (sel != null && sel.groupId != null && !sel.groupId.isEmpty()) {
                String gid = sel.groupId;
                for (ProjectModel.BoardElement e : project.elements) if (gid.equals(e.groupId)) e.groupId = "";
                pushUndoState(); repo.saveProject(project);
                Toast.makeText(this, "Ungrouped", Toast.LENGTH_SHORT).show();
            } else Toast.makeText(this, "Turn on Multi-Select & tap 2+ elements to Group", Toast.LENGTH_SHORT).show();
            return;
        }
        String gid = "grp_" + System.currentTimeMillis();
        for (ProjectModel.BoardElement e : project.elements) if (multiSelectedIds.contains(e.id)) e.groupId = gid;
        pushUndoState(); repo.saveProject(project);
        Toast.makeText(this, "Grouped " + multiSelectedIds.size() + " elements", Toast.LENGTH_SHORT).show();
    }

    void openSplitTray(String key, String iconName, String title) {
        activeTrayKey = key;
        splitTrayTitle.setText(title);
        splitTrayIcon.setImageDrawable(VectorIcons.create(iconName, KinePlotTheme.CYAN, dp));
        timelineDeckContainer.setVisibility(View.GONE);
        splitTrayContainer.setVisibility(View.VISIBLE);
        splitTrayContainer.setAlpha(0f); splitTrayContainer.setTranslationY(d(14));
        splitTrayContainer.animate().alpha(1f).translationY(0f).setDuration(180).start();
        updateNavHighlight();
        populateSplitTray(key);
    }

    void closeSplitTray() {
        activeTrayKey = null;
        splitTrayContainer.setVisibility(View.GONE);
        timelineDeckContainer.setVisibility(View.VISIBLE);
        timelineDeckContainer.setAlpha(0f);
        timelineDeckContainer.animate().alpha(1f).setDuration(150).start();
        updateNavHighlight();
    }

    private void updateNavHighlight() {
        for (int i = 0; i < 6; i++) {
            boolean act = navKeys[i].equals(activeTrayKey) || ("fx".equals(navKeys[i]) && "fx_audio".equals(activeTrayKey));
            navIcons[i].setImageDrawable(VectorIcons.create(navKeys[i], act ? KinePlotTheme.CYAN : (i == 0 ? 0xFFF24C4F : 0xFF9DA6B8), dp));
            navLabels[i].setTextColor(act ? KinePlotTheme.CYAN : 0xFF7B859A);
            if (navCells[i] != null) navCells[i].setBackground(act ? KinePlotTheme.roundBg(0x1C4CC2FF, 0x384CC2FF, 11, dp) : null);
        }
    }

    void populateSplitTray(String key) {
        splitTrayBody.removeAllViews();
        switch (key) {
            case "add": StudioTraysHelper.buildAddTray(this, splitTrayBody); break;
            case "edit": StudioTraysHelper.buildEditTray(this, splitTrayBody); break;
            case "dial": buildDialTray(splitTrayBody); break;
            case "fx": StudioTraysHelper.buildBoardFxTray(this, splitTrayBody, 0); break;
            case "fx_audio": StudioTraysHelper.buildBoardFxTray(this, splitTrayBody, 3); break;
            case "camera": StudioTraysHelper.buildCameraTray(this, splitTrayBody); break;
            case "layers": StudioTraysHelper.buildLayersTray(this, splitTrayBody); break;
            case "project": StudioTraysHelper.buildProjectTray(this, splitTrayBody); break;
            case "export": StudioTraysHelper.buildExportTray(this, splitTrayBody); break;
        }
    }

    private void buildDialTray(LinearLayout body) {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { closeSplitTray(); return; }
        Runnable save = () -> repo.saveProject(project);
        LinearLayout card = ProUiWidgets.makeSectionCard(this, "3D SCRUB DIAL · " + sel.title, dp);
        card.addView(ProUiWidgets.makeProSliderRow(this, "Rotate Z", -180, 180, Math.round(sel.rotation), 0, "°", dp, v -> { sel.rotation = v; stageView.invalidate(); }, save));
        card.addView(ProUiWidgets.makeProSliderRow(this, "Tilt X", -65, 65, Math.round(sel.tiltX), 0, "°", dp, v -> { sel.tiltX = v; stageView.invalidate(); }, save));
        card.addView(ProUiWidgets.makeProSliderRow(this, "Tilt Y", -65, 65, Math.round(sel.tiltY), 0, "°", dp, v -> { sel.tiltY = v; stageView.invalidate(); }, save));
        card.addView(ProUiWidgets.makeProSliderRow(this, "Depth Z", -400, 500, Math.round(sel.z), 0, "", dp, v -> { sel.z = v; stageView.invalidate(); }, save));
        card.addView(ProUiWidgets.makeProSliderRow(this, "Scale", 20, 300, Math.round(sel.scale * 100), 100, "%", dp, v -> { sel.scale = v / 100f; stageView.invalidate(); }, save));
        card.addView(ProUiWidgets.makeProSliderRow(this, "Opacity", 10, 100, Math.round(sel.opacity * 100), 100, "%", dp, v -> { sel.opacity = v / 100f; stageView.invalidate(); }, save));
        body.addView(card);
    }

    // --- MULTI-SELECT / GROUP OPERATIONS ---
    List<ProjectModel.BoardElement> getMultiOrGroupTargets() {
        List<ProjectModel.BoardElement> out = new ArrayList<>();
        if (multiSelectedIds.size() >= 2) {
            for (ProjectModel.BoardElement e : project.elements) if (multiSelectedIds.contains(e.id)) out.add(e);
            return out;
        }
        ProjectModel.BoardElement sel = findSelected();
        if (sel != null && sel.groupId != null && !sel.groupId.isEmpty()) {
            for (ProjectModel.BoardElement e : project.elements) if (sel.groupId.equals(e.groupId)) out.add(e);
            return out;
        }
        if (sel != null) out.add(sel);
        return out;
    }

    void alignTargets(List<ProjectModel.BoardElement> targets, int mode) {
        if (targets.size() < 2) { Toast.makeText(this, "Select 2+ items (Multi mode)", Toast.LENGTH_SHORT).show(); return; }
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (ProjectModel.BoardElement e : targets) { minX = Math.min(minX, e.x); maxX = Math.max(maxX, e.x); minY = Math.min(minY, e.y); maxY = Math.max(maxY, e.y); }
        float midX = (minX + maxX) * 0.5f, midY = (minY + maxY) * 0.5f;
        for (ProjectModel.BoardElement e : targets) {
            if (mode == 0) e.x = minX; else if (mode == 1) e.x = midX; else if (mode == 2) e.x = maxX;
            else if (mode == 3) e.y = minY; else if (mode == 4) e.y = midY; else e.y = maxY;
        }
        pushUndoState(); repo.saveProject(project); stageView.invalidate();
    }

    void distributeTargets(List<ProjectModel.BoardElement> targets, boolean horizontal) {
        if (targets.size() < 3) { Toast.makeText(this, "Select 3+ items to Distribute", Toast.LENGTH_SHORT).show(); return; }
        List<ProjectModel.BoardElement> sorted = new ArrayList<>(targets);
        Collections.sort(sorted, Comparator.comparingDouble(e -> horizontal ? e.x : e.y));
        float first = horizontal ? sorted.get(0).x : sorted.get(0).y;
        float last = horizontal ? sorted.get(sorted.size() - 1).x : sorted.get(sorted.size() - 1).y;
        float step = (last - first) / (sorted.size() - 1);
        for (int i = 0; i < sorted.size(); i++) { if (horizontal) sorted.get(i).x = first + step * i; else sorted.get(i).y = first + step * i; }
        pushUndoState(); repo.saveProject(project); stageView.invalidate();
    }

    void staggerTargets(List<ProjectModel.BoardElement> targets, float stepSec) {
        if (targets.size() < 2) return;
        float t0 = targets.get(0).startSec;
        for (int i = 0; i < targets.size(); i++) {
            ProjectModel.BoardElement e = targets.get(i);
            float dur = Math.max(1f, e.endSec - e.startSec);
            e.startSec = Math.min(project.durationSec - 1f, t0 + i * stepSec);
            e.endSec = Math.min(project.durationSec, e.startSec + dur);
        }
        pushUndoState(); repo.saveProject(project); timelineView.invalidate(); stageView.invalidate();
    }

    void syncTargetEnds(List<ProjectModel.BoardElement> targets) {
        if (targets.size() < 2) return;
        float maxEnd = 0f;
        for (ProjectModel.BoardElement e : targets) maxEnd = Math.max(maxEnd, e.endSec);
        for (ProjectModel.BoardElement e : targets) e.endSec = maxEnd;
        pushUndoState(); repo.saveProject(project); timelineView.invalidate();
    }

    void jumpElementKeyframe(ProjectModel.BoardElement el, int dir) {
        if (el == null || el.keyframes.isEmpty()) return;
        Collections.sort(el.keyframes, Comparator.comparingDouble(k -> k.timeSec));
        if (dir > 0) { for (ProjectModel.ElementKeyframe k : el.keyframes) if (k.timeSec > currentTimeSec + 0.08f) { currentTimeSec = k.timeSec; updateTimeUi(); return; } }
        else { for (int i = el.keyframes.size() - 1; i >= 0; i--) if (el.keyframes.get(i).timeSec < currentTimeSec - 0.08f) { currentTimeSec = el.keyframes.get(i).timeSec; updateTimeUi(); return; } }
    }

    void exportProjectJsonFile() {
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT); it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/json"); it.putExtra(Intent.EXTRA_TITLE, project.title.replaceAll("[^A-Za-z0-9._-]", "_") + ".kineplot.json");
        startActivityForResult(it, REQ_SAVE_JSON);
    }

    void importProjectJsonFile() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT); it.addCategory(Intent.CATEGORY_OPENABLE); it.setType("*/*");
        startActivityForResult(it, REQ_LOAD_JSON);
    }

    void pickMedia(String mime, int reqCode) {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT); it.addCategory(Intent.CATEGORY_OPENABLE); it.setType(mime);
        startActivityForResult(it, reqCode);
    }

    void updateSelectionChrome() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel != null) {
            selNameLbl.setText((sel.title != null ? sel.title : sel.type).toUpperCase(Locale.US));
            if (selEditBtn != null) selEditBtn.setText("Inspect");
            if (selDialBtn != null) selDialBtn.setVisibility(View.VISIBLE);
            selActionStrip.setVisibility(View.VISIBLE);
            if (btnSmartKf != null) {
                btnSmartKf.setImageDrawable(VectorIcons.create("keyframe_add", 0xFFFFD54F, dp));
                btnSmartKf.setBackground(KinePlotTheme.rippleBg(0xFF2C2312, 0x44FFD54F, 8, dp));
            }
            return;
        }
        ProjectModel.AudioClip selAud = findSelectedAudio();
        if (selAud != null) {
            boolean isMus = "music".equals(selAud.trackType);
            selNameLbl.setText((isMus ? "MUSIC · " : "VO · ") + (selAud.title != null ? selAud.title : "AUDIO").toUpperCase(Locale.US));
            if (selEditBtn != null) selEditBtn.setText("Audio Mixer");
            if (selDialBtn != null) selDialBtn.setVisibility(View.GONE);
            selActionStrip.setVisibility(View.VISIBLE);
            if (btnSmartKf != null) {
                btnSmartKf.setImageDrawable(VectorIcons.create("keyframe_add", KinePlotTheme.CYAN, dp));
                btnSmartKf.setBackground(KinePlotTheme.rippleBg(0xFF142438, 0x444CC2FF, 8, dp));
            }
            return;
        }
        selActionStrip.setVisibility(View.GONE);
        if (btnSmartKf != null) {
            btnSmartKf.setImageDrawable(VectorIcons.create("keyframe_add", KinePlotTheme.CYAN, dp));
            btnSmartKf.setBackground(KinePlotTheme.rippleBg(0xFF142438, 0x444CC2FF, 8, dp));
        }
    }

    ProjectModel.AudioClip findSelectedAudio() {
        if (selectedAudioId == null || project == null) return null;
        for (ProjectModel.AudioClip ac : project.audioClips) if (selectedAudioId.equals(ac.id)) return ac;
        return null;
    }

    void splitSelectedAudioClip() {
        ProjectModel.AudioClip ac = findSelectedAudio();
        if (ac == null) return;
        if (currentTimeSec <= ac.startSec + 0.2f || currentTimeSec >= ac.endSec - 0.2f) {
            Toast.makeText(this, "Move playhead inside the audio clip to split", Toast.LENGTH_SHORT).show();
            return;
        }
        ProjectModel.AudioClip right = ac.copy();
        right.startSec = currentTimeSec;
        right.sourceOffset = ac.sourceOffset + (currentTimeSec - ac.startSec) * Math.max(0.5f, ac.speed);
        right.fadeInSec = 0f;
        ac.endSec = currentTimeSec;
        ac.fadeOutSec = 0f;
        project.audioClips.add(right);
        selectedAudioId = right.id;
        timelineView.setSelectedAudioId(selectedAudioId);
        pushUndoState(); repo.saveProject(project); timelineView.invalidate(); updateSelectionChrome(); refreshLiveAudio();
    }

    void duplicateSelectedAudioClip() {
        ProjectModel.AudioClip ac = findSelectedAudio();
        if (ac == null) return;
        ProjectModel.AudioClip dup = ac.copy();
        float len = Math.max(0.5f, ac.endSec - ac.startSec);
        dup.startSec = ac.endSec; dup.endSec = ac.endSec + len;
        if (dup.endSec > project.durationSec) project.durationSec = dup.endSec;
        project.audioClips.add(dup);
        selectedAudioId = dup.id;
        timelineView.setSelectedAudioId(selectedAudioId);
        pushUndoState(); repo.saveProject(project); timelineView.invalidate(); updateSelectionChrome();
    }

    void bindProjectToViews() {
        titleView.setText(project.title);
        subtitleView.setText(String.format(Locale.US, "%s · %dp · %s", project.aspect, project.resolution, project.is3D ? "3D" : "2D"));
        durationView.setText(String.format(Locale.US, "/ %02d:%04.1f", (int) (project.durationSec / 60f), project.durationSec % 60f));
        set3DMode(project.is3D);
        stageView.setProject(project);
        timelineView.setProject(project);
        updateSelectionChrome();
        updateTimeUi();
    }

    void updateTimeUi() {
        int mins = (int) (currentTimeSec / 60f);
        float secs = currentTimeSec - mins * 60f;
        timecodeView.setText(String.format(Locale.US, "%02d:%05.2f", mins, secs));
        stageView.setCurrentTime(currentTimeSec);
        timelineView.setCurrentTime(currentTimeSec);
        if (isPlaying) {
            updateAudioDuckingEnvelopes();
            if (sfxEngine != null && sfxEngine.isEnabled() && project != null) {
                for (ProjectModel.BoardElement el : project.elements) {
                    if (!el.visible) continue;
                    if (currentTimeSec >= el.startSec && currentTimeSec < el.startSec + 0.14f && !playedSfxIds.contains(el.id)) {
                        playedSfxIds.add(el.id);
                        if ("stamp".equals(el.type)) sfxEngine.playAsync("slam");
                        else if ("radar".equals(el.type)) sfxEngine.playAsync("ping");
                        else if ("marker_circle".equals(el.type) || "highlighter".equals(el.type) || "sketch".equals(el.type)) sfxEngine.playAsync("scribble");
                        else if ("text".equals(el.type) || "odometer".equals(el.type)) sfxEngine.playAsync("type");
                        else sfxEngine.playAsync("pop");
                    }
                }
            }
        }
    }

    void togglePlayback(boolean play) {
        isPlaying = play;
        if (playBtn != null) playBtn.setImageDrawable(VectorIcons.create(isPlaying ? "pause_glyph" : "play_glyph", 0xFF07080B, dp));
        if (trayPlayIcon != null) trayPlayIcon.setImageDrawable(VectorIcons.create(isPlaying ? "pause_glyph" : "play_glyph", 0xFF07080B, dp));
        lastFrameNs = 0L;
        if (stageView != null) stageView.setPlaying(isPlaying);
        if (isPlaying) { playedSfxIds.clear(); syncAudioPlayback(true); Choreographer.getInstance().postFrameCallback(playCallback); }
        else { syncAudioPlayback(false); Choreographer.getInstance().removeFrameCallback(playCallback); }
    }

    private boolean anySolo() {
        for (ProjectModel.AudioClip ac : project.audioClips) if (ac.solo && !ac.muted) return true;
        return false;
    }

    private boolean clipAudible(ProjectModel.AudioClip ac, boolean soloMode) {
        if (ac.muted || ac.uri == null || ac.uri.isEmpty()) return false;
        return !soloMode || ac.solo;
    }

    private float fadeCurve(String curve, float u) {
        u = Math.max(0f, Math.min(1f, u));
        if ("exp".equals(curve)) return u * u;
        if ("linear".equals(curve)) return u;
        return u * u * (3f - 2f * u);
    }

    private float clipEnvelope(ProjectModel.AudioClip ac) {
        float t = currentTimeSec;
        if (t < ac.startSec - 0.01f || t > ac.endSec + 0.01f) return 0f;
        float v = 1f;
        if (ac.fadeInSec > 0.02f && t < ac.startSec + ac.fadeInSec) v *= fadeCurve(ac.fadeCurve, (t - ac.startSec) / ac.fadeInSec);
        if (ac.fadeOutSec > 0.02f && t > ac.endSec - ac.fadeOutSec) v *= fadeCurve(ac.fadeCurve, (ac.endSec - t) / ac.fadeOutSec);
        return v;
    }

    private void applyClipVolume(MediaPlayer mp, ProjectModel.AudioClip ac, float extraMul) {
        float base = Math.max(0f, ac.volume * clipEnvelope(ac) * extraMul);
        float l = base * (ac.pan > 0f ? 1f - ac.pan : 1f);
        float r = base * (ac.pan < 0f ? 1f + ac.pan : 1f);
        try { mp.setVolume(Math.min(1f, l), Math.min(1f, r)); } catch (Exception ignored) {}
    }

    private void applyClipSpeed(MediaPlayer mp, ProjectModel.AudioClip ac) {
        try {
            if (Math.abs(ac.speed - 1f) > 0.01f) mp.setPlaybackParams(new android.media.PlaybackParams().setSpeed(Math.max(0.5f, Math.min(2f, ac.speed))));
        } catch (Exception ignored) {}
    }

    void refreshLiveAudio() {
        if (isPlaying) syncAudioPlayback(true);
    }

    private ProjectModel.AudioClip findActiveAudioClip(String trackType, boolean soloMode) {
        if (project == null) return null;
        for (ProjectModel.AudioClip ac : project.audioClips) {
            if (!clipAudible(ac, soloMode)) continue;
            boolean isMus = "music".equals(ac.trackType);
            if (("music".equals(trackType) && isMus) || (!"music".equals(trackType) && !isMus)) {
                if (currentTimeSec >= ac.startSec - 0.02f && currentTimeSec <= ac.endSec + 0.02f) return ac;
            }
        }
        return null;
    }

    private ProjectModel.BoardElement findActiveVideoAudioElement() {
        if (project == null) return null;
        for (int i = project.elements.size() - 1; i >= 0; i--) {
            ProjectModel.BoardElement el = project.elements.get(i);
            if (!el.visible || el.videoMuted || el.videoVolume <= 0.01f) continue;
            if (!(el.mediaIsVideo || "video".equals(el.type))) continue;
            if (el.mediaUri == null || el.mediaUri.isEmpty()) continue;
            if (currentTimeSec >= el.startSec - 0.02f && currentTimeSec <= el.endSec + 0.02f) return el;
        }
        return null;
    }

    private float videoElementLocalSec(ProjectModel.BoardElement el) {
        float elapsed = Math.max(0f, currentTimeSec - el.startSec);
        float full = el.mediaSourceDur > 0.05f ? el.mediaSourceDur : 0f;
        float outPt = el.mediaTrimEnd > el.mediaTrimStart + 0.05f ? el.mediaTrimEnd : full;
        float span = outPt > 0f ? Math.max(0.1f, outPt - el.mediaTrimStart) : 0f;
        if (span > 0f) elapsed = el.videoLoop ? (elapsed % span) : Math.min(elapsed, span - 0.04f);
        return el.mediaTrimStart + elapsed;
    }

    private void syncAudioPlayback(boolean shouldPlay) {
        if (!shouldPlay) {
            if (voPlayer != null && voPlayer.isPlaying()) try { voPlayer.pause(); } catch (Exception ignored) {}
            if (musicPlayer != null && musicPlayer.isPlaying()) try { musicPlayer.pause(); } catch (Exception ignored) {}
            if (videoAudioPlayer != null && videoAudioPlayer.isPlaying()) try { videoAudioPlayer.pause(); } catch (Exception ignored) {}
            return;
        }
        boolean solo = anySolo();
        ProjectModel.AudioClip vo = findActiveAudioClip("vo", solo);
        ProjectModel.AudioClip mus = findActiveAudioClip("music", solo);
        ProjectModel.BoardElement vidEl = solo ? null : findActiveVideoAudioElement();

        if (vo != null) {
            try {
                boolean reloaded = false;
                if (voPlayer == null || !vo.uri.equals(activeVoUri)) {
                    if (voPlayer != null) try { voPlayer.release(); } catch (Exception ignored) {}
                    voPlayer = new MediaPlayer(); voPlayer.setDataSource(this, Uri.parse(vo.uri)); voPlayer.prepare(); activeVoUri = vo.uri;
                    reloaded = true;
                }
                voPlayer.setLooping(vo.loop);
                int dur = Math.max(1, voPlayer.getDuration());
                int rawSeekMs = Math.max(0, Math.round(((currentTimeSec - vo.startSec) * Math.max(0.5f, vo.speed) + vo.sourceOffset) * 1000f));
                int seekMs = vo.loop ? (rawSeekMs % dur) : rawSeekMs;
                if (seekMs < dur) {
                    applyClipVolume(voPlayer, vo, 1f);
                    if (reloaded || !vo.id.equals(activeVoId) || !voPlayer.isPlaying() || Math.abs(voPlayer.getCurrentPosition() - seekMs) > 350) {
                        voPlayer.seekTo(seekMs);
                    }
                    activeVoId = vo.id;
                    if (!voPlayer.isPlaying()) voPlayer.start();
                    applyClipSpeed(voPlayer, vo);
                } else if (voPlayer.isPlaying()) {
                    voPlayer.pause();
                }
            } catch (Exception ignored) {}
        } else {
            activeVoId = null;
            if (voPlayer != null && voPlayer.isPlaying()) try { voPlayer.pause(); } catch (Exception ignored) {}
        }

        if (mus != null) {
            try {
                boolean reloaded = false;
                if (musicPlayer == null || !mus.uri.equals(activeMusicUri)) {
                    if (musicPlayer != null) try { musicPlayer.release(); } catch (Exception ignored) {}
                    musicPlayer = new MediaPlayer(); musicPlayer.setDataSource(this, Uri.parse(mus.uri)); musicPlayer.prepare(); activeMusicUri = mus.uri;
                    reloaded = true;
                }
                musicPlayer.setLooping(mus.loop);
                int dur = Math.max(1, musicPlayer.getDuration());
                int rawSeekMs = Math.max(0, Math.round(((currentTimeSec - mus.startSec) * Math.max(0.5f, mus.speed) + mus.sourceOffset) * 1000f));
                int seekMs = mus.loop ? (rawSeekMs % dur) : rawSeekMs;
                if (seekMs < dur) {
                    if (reloaded || !mus.id.equals(activeMusicId) || !musicPlayer.isPlaying() || Math.abs(musicPlayer.getCurrentPosition() - seekMs) > 350) {
                        musicPlayer.seekTo(seekMs);
                    }
                    activeMusicId = mus.id;
                    if (!musicPlayer.isPlaying()) musicPlayer.start();
                    applyClipSpeed(musicPlayer, mus);
                } else if (musicPlayer.isPlaying()) {
                    musicPlayer.pause();
                }
            } catch (Exception ignored) {}
        } else {
            activeMusicId = null;
            if (musicPlayer != null && musicPlayer.isPlaying()) try { musicPlayer.pause(); } catch (Exception ignored) {}
        }

        if (vidEl != null) {
            try {
                boolean reloaded = false;
                if (videoAudioPlayer == null || !vidEl.mediaUri.equals(activeVideoAudioUri)) {
                    if (videoAudioPlayer != null) try { videoAudioPlayer.release(); } catch (Exception ignored) {}
                    videoAudioPlayer = new MediaPlayer(); videoAudioPlayer.setDataSource(this, Uri.parse(vidEl.mediaUri)); videoAudioPlayer.prepare();
                    activeVideoAudioUri = vidEl.mediaUri;
                    reloaded = true;
                }
                int dur = Math.max(1, videoAudioPlayer.getDuration());
                int seekMs = Math.max(0, Math.min(dur - 20, Math.round(videoElementLocalSec(vidEl) * 1000f)));
                float vol = Math.max(0f, Math.min(1f, vidEl.videoVolume));
                videoAudioPlayer.setVolume(vol, vol);
                if (reloaded || !vidEl.id.equals(activeVideoElId) || !videoAudioPlayer.isPlaying() || Math.abs(videoAudioPlayer.getCurrentPosition() - seekMs) > 400) {
                    videoAudioPlayer.seekTo(seekMs);
                }
                activeVideoElId = vidEl.id;
                if (!videoAudioPlayer.isPlaying()) videoAudioPlayer.start();
            } catch (Exception ignored) {}
        } else {
            activeVideoElId = null;
            if (videoAudioPlayer != null && videoAudioPlayer.isPlaying()) try { videoAudioPlayer.pause(); } catch (Exception ignored) {}
        }
        updateAudioDuckingEnvelopes();
    }

    private void updateAudioDuckingEnvelopes() {
        boolean solo = anySolo();
        ProjectModel.AudioClip vo = findActiveAudioClip("vo", solo);
        ProjectModel.AudioClip mus = findActiveAudioClip("music", solo);
        ProjectModel.BoardElement vidEl = solo ? null : findActiveVideoAudioElement();

        // Trigger seamless audio clip enter/exit switches as playhead crosses clip boundaries
        boolean voChanged = (vo == null) != (activeVoId == null) || (vo != null && !vo.id.equals(activeVoId));
        boolean musChanged = (mus == null) != (activeMusicId == null) || (mus != null && !mus.id.equals(activeMusicId));
        boolean vidChanged = (vidEl == null) != (activeVideoElId == null) || (vidEl != null && !vidEl.id.equals(activeVideoElId));
        if (isPlaying && (voChanged || musChanged || vidChanged)) {
            syncAudioPlayback(true);
            return;
        }

        boolean voSpeaking = (vo != null);
        if (voPlayer != null && vo != null && voPlayer.isPlaying()) applyClipVolume(voPlayer, vo, 1f);
        if (musicPlayer != null && mus != null && musicPlayer.isPlaying()) {
            float mul = (mus.autoDuck && voSpeaking) ? Math.max(0.05f, 1f - mus.duckAmount) : 1f;
            applyClipVolume(musicPlayer, mus, mul);
        }
        if (videoAudioPlayer != null && vidEl != null && videoAudioPlayer.isPlaying()) {
            float v = Math.max(0f, Math.min(1f, vidEl.videoVolume));
            try { videoAudioPlayer.setVolume(v, v); } catch (Exception ignored) {}
        }
    }

    private void releaseAudioPlayers() {
        if (voPlayer != null) { try { voPlayer.stop(); } catch (Exception ignored) {} try { voPlayer.release(); } catch (Exception ignored) {} voPlayer = null; activeVoUri = null; activeVoId = null; }
        if (musicPlayer != null) { try { musicPlayer.stop(); } catch (Exception ignored) {} try { musicPlayer.release(); } catch (Exception ignored) {} musicPlayer = null; activeMusicUri = null; activeMusicId = null; }
        if (videoAudioPlayer != null) { try { videoAudioPlayer.stop(); } catch (Exception ignored) {} try { videoAudioPlayer.release(); } catch (Exception ignored) {} videoAudioPlayer = null; activeVideoAudioUri = null; activeVideoElId = null; }
    }

    private void set3DMode(boolean is3D) {
        project.is3D = is3D;
        if (dimTogglePill != null) {
            dimTogglePill.setText(is3D ? "3D" : "2D");
            dimTogglePill.setTextColor(is3D ? 0xFFE9A84C : KinePlotTheme.CYAN);
            dimTogglePill.setBackground(KinePlotTheme.rippleBg(is3D ? 0xFF2E2212 : 0xFF142438, is3D ? 0x44E9A84C : 0x444CC2FF, 8, dp));
        }
        subtitleView.setText(String.format(Locale.US, "%s · %dp · %s", project.aspect, project.resolution, project.is3D ? "3D" : "2D"));
        stageView.invalidate();
    }

    void setToolMode(String mode) {
        stageView.setToolMode(mode);
        String[] railIcons = {"pointer", "pan_hand", "yarn_link", "pen_sketch", "orbit_3d"};
        for (int i = 0; i < railTools.length; i++) {
            boolean act = railModes[i].equals(mode);
            if (railTools[i] != null) {
                railTools[i].setImageDrawable(VectorIcons.create(railIcons[i], act ? KinePlotTheme.CYAN : 0xFF9DA6B8, dp));
                railTools[i].setBackground(act ? KinePlotTheme.roundBg(0x284CC2FF, 0x554CC2FF, 10, dp) : null);
            }
        }
    }

    void addElementKeyframeAtCurrent() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { Toast.makeText(this, "Select an element first", Toast.LENGTH_SHORT).show(); return; }
        sel.upsertKeyframe(currentTimeSec, activeCamEase);
        pushUndoState(); repo.saveProject(project); timelineView.invalidate(); stageView.invalidate();
        Toast.makeText(this, String.format(Locale.US, "Keyframe saved for %s at %.2fs", sel.title, currentTimeSec), Toast.LENGTH_SHORT).show();
    }

    void splitSelectedClip() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { Toast.makeText(this, "Select a clip first", Toast.LENGTH_SHORT).show(); return; }
        if (currentTimeSec <= sel.startSec + 0.25f || currentTimeSec >= sel.endSec - 0.25f) { Toast.makeText(this, "Move playhead inside the clip to split", Toast.LENGTH_SHORT).show(); return; }
        ProjectModel.BoardElement rightPart = sel.copy();
        rightPart.startSec = currentTimeSec; rightPart.endSec = sel.endSec;
        rightPart.mediaTrimStart = sel.mediaTrimStart + (currentTimeSec - sel.startSec);
        rightPart.trackLaneId = sel.trackLaneId; sel.endSec = currentTimeSec;
        project.elements.add(rightPart); selectedId = rightPart.id;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes(); timelineView.invalidate(); updateSelectionChrome();
    }

    private void copySelected() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel != null) { clipboardElement = sel.copy(); Toast.makeText(this, "Copied " + sel.title, Toast.LENGTH_SHORT).show(); }
    }

    private void pasteClipboard() {
        if (clipboardElement == null) return;
        ProjectModel.BoardElement c = clipboardElement.copy();
        c.x += 40; c.y += 40; c.trackLaneId = "lane_" + System.currentTimeMillis(); c.layerOrder = project.elements.size();
        project.elements.add(c); selectedId = c.id;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate(); updateSelectionChrome();
    }

    void deleteSelected() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel != null) {
            project.elements.remove(sel);
            project.connections.removeIf(c -> sel.id.equals(c.fromId) || sel.id.equals(c.toId));
            selectedId = null; pushUndoState(); repo.saveProject(project);
            stageView.setSelectedId(null); timelineView.setSelectedId(null);
            timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate(); updateSelectionChrome();
            refreshLiveAudio();
            return;
        }
        ProjectModel.AudioClip selAud = findSelectedAudio();
        if (selAud != null) {
            project.audioClips.remove(selAud);
            selectedAudioId = null; pushUndoState(); repo.saveProject(project);
            timelineView.setSelectedAudioId(null); timelineView.invalidate(); updateSelectionChrome();
            refreshLiveAudio();
            if ("fx".equals(activeTrayKey) || "fx_audio".equals(activeTrayKey)) populateSplitTray(activeTrayKey);
        }
    }

    private void focusSelectedElement() {
        ProjectModel.BoardElement sel = findSelected();
        ProjectModel.CameraState cam = stageView.getCameraState().copy();
        if (sel != null) { cam.posX = sel.x; cam.posY = sel.y; cam.zoom = 1.45f; }
        else { cam.posX = 0; cam.posY = 0; cam.zoom = 1.0f; cam.spinZ = 0; cam.yawY = 0; cam.pitchX = 0; }
        stageView.setCameraState(cam);
        if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, cam, activeCamEase);
        timelineView.invalidate();
    }

    void addElementOfType(String type, String title, String mediaUri) {
        ProjectModel.BoardElement el = new ProjectModel.BoardElement();
        el.type = type; el.title = "stamp".equals(type) ? "CONFIDENTIAL" : title.toUpperCase(Locale.US);
        el.body = "timelineRail".equals(type) ? "1990, 2000, 2010, 2020, TODAY" : "Evidence detail...";
        el.x = stageView.getCameraState().posX; el.y = stageView.getCameraState().posY;
        el.startSec = currentTimeSec; el.endSec = Math.min(project.durationSec, currentTimeSec + 5f);
        if (el.endSec - el.startSec < 1f) { el.startSec = 0f; el.endSec = project.durationSec; }
        el.trackLaneId = "lane_" + System.currentTimeMillis(); el.layerOrder = project.elements.size(); el.mediaUri = mediaUri;
        if ("video".equals(type)) { el.width = 440; el.height = 250; el.mediaIsVideo = true; el.mediaSourceDur = probeVideoDuration(mediaUri); }
        else if ("image".equals(type)) { el.width = 320; el.height = 240; el.pinStyle = "none"; }
        else if ("suspect".equals(type)) { el.width = 255; el.height = 295; el.badgeText = "SUSPECT // ACTIVE"; }
        else if ("shape3d".equals(type)) { el.width = 220; el.height = 220; el.accentColor = 0xFF4CC2FF; }
        else if ("odometer".equals(type)) { el.width = 320; el.height = 105; el.odoEnd = 2026; }
        else if ("timelineRail".equals(type)) { el.width = 460; el.height = 95; }
        else if ("doodle".equals(type)) { el.width = 180; el.height = 180; }
        else if ("exhibitCase".equals(type)) { el.width = 240; el.height = 290; }
        else if ("infoCard".equals(type)) { el.width = 220; el.height = 220; }
        else if ("dnaHelix".equals(type)) { el.width = 260; el.height = 300; el.accentColor = 0xFF38BDF8; }
        else if ("hudCallout".equals(type)) { el.width = 280; el.height = 130; el.accentColor = 0xFF38BDF8; }
        else if ("waveChart".equals(type)) { el.width = 340; el.height = 160; el.accentColor = 0xFF38BDF8; }
        else if ("journalCard".equals(type)) { el.width = 300; el.height = 220; }
        else if ("text".equals(type)) { el.width = 420; el.height = 96; el.textAnim = "letterPop"; }
        else if ("stamp".equals(type)) { el.width = 250; el.height = 84; el.rotation = -12f; el.inAnim = "stampSlam"; }
        else if ("highlighter".equals(type)) { el.width = 260; el.height = 38; el.inAnim = "none"; }
        else if ("connector".equals(type) || "arrow".equals(type)) { el.width = 240; el.height = 60; el.inAnim = "none"; }
        project.elements.add(el); selectedId = el.id;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate(); updateSelectionChrome();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_SAVE_JSON) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) { os.write(project.toJson().toString(2).getBytes(StandardCharsets.UTF_8)); Toast.makeText(this, "Saved .kineplot.json", Toast.LENGTH_LONG).show(); }
            } catch (Exception e) { Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            return;
        }
        if (requestCode == REQ_LOAD_JSON) {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n;
                    while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
                    project = ProjectModel.Project.fromJson(new JSONObject(bos.toString("UTF-8")));
                    repo.saveProject(project); pushUndoState(); bindProjectToViews(); closeSplitTray();
                    Toast.makeText(this, "Loaded: " + project.title, Toast.LENGTH_LONG).show();
                }
            } catch (Exception e) { Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            return;
        }
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        if (requestCode == REQ_REPLACE_IMAGE || requestCode == REQ_REPLACE_VIDEO) {
            ProjectModel.BoardElement tgt = findSelected();
            if (tgt != null) {
                boolean vid = requestCode == REQ_REPLACE_VIDEO;
                String old = tgt.mediaUri;
                tgt.mediaUri = uri.toString();
                tgt.mediaIsVideo = vid;
                tgt.mediaTrimStart = 0f; tgt.mediaTrimEnd = 0f;
                tgt.mediaSourceDur = vid ? probeVideoDuration(tgt.mediaUri) : 0f;
                if (vid && tgt.mediaSourceDur > 0.2f) {
                    // Fit clip length to the uploaded video (capped to project length)
                    tgt.endSec = Math.min(project.durationSec, tgt.startSec + tgt.mediaSourceDur);
                    if (tgt.endSec - tgt.startSec < 1f) tgt.endSec = Math.min(project.durationSec, tgt.startSec + 1f);
                }
                stageView.invalidateVideoCache(old);
                pushUndoState(); repo.saveProject(project);
                timelineView.invalidate(); stageView.invalidate();
                Toast.makeText(this, (vid ? "Video clip" : "Photo") + " placed inside " + tgt.title, Toast.LENGTH_SHORT).show();
                if ("edit".equals(activeTrayKey)) populateSplitTray("edit");
            }
            return;
        }
        if (requestCode == REQ_PICK_IMAGE) { addElementOfType("image", "PHOTO", uri.toString()); closeSplitTray(); }
        else if (requestCode == REQ_PICK_VIDEO) { addElementOfType("video", "VIDEO CLIP", uri.toString()); closeSplitTray(); }
        else if (requestCode == REQ_PICK_AUDIO || requestCode == REQ_PICK_MUSIC) {
            boolean isMus = (requestCode == REQ_PICK_MUSIC);
            ProjectModel.AudioClip ac = new ProjectModel.AudioClip();
            ac.trackType = isMus ? "music" : "vo"; ac.title = isMus ? "Music Track" : "Voiceover";
            ac.volume = isMus ? 0.55f : 1.0f; ac.loop = isMus; ac.uri = uri.toString(); ac.startSec = currentTimeSec;
            float dur = 10f;
            try {
                MediaMetadataRetriever mmr = new MediaMetadataRetriever(); mmr.setDataSource(this, uri);
                String ds = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (ds != null) dur = Math.max(1f, Long.parseLong(ds) / 1000f);
                mmr.release();
            } catch (Exception ignored) {}
            ac.endSec = currentTimeSec + dur;
            if (ac.endSec > project.durationSec) project.durationSec = ac.endSec;
            project.audioClips.add(ac); selectedAudioId = ac.id; timelineView.setSelectedAudioId(selectedAudioId);
            pushUndoState(); repo.saveProject(project); timelineView.invalidate(); updateSelectionChrome();
            if ("fx".equals(activeTrayKey) || "fx_audio".equals(activeTrayKey)) populateSplitTray(activeTrayKey); else closeSplitTray();
            Toast.makeText(this, String.format(Locale.US, "%s added (%.1fs)", ac.title, dur), Toast.LENGTH_SHORT).show();
        }
    }

    float probeVideoDuration(String uriStr) {
        try {
            MediaMetadataRetriever mmr = new MediaMetadataRetriever();
            mmr.setDataSource(this, Uri.parse(uriStr));
            String ds = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            mmr.release();
            if (ds != null) return Math.max(0.1f, Long.parseLong(ds) / 1000f);
        } catch (Exception ignored) {}
        return 0f;
    }

    void pushUndoState() { try { undoStack.push(project.toJson().toString()); if (undoStack.size() > 30) undoStack.removeLast(); redoStack.clear(); } catch (Exception ignored) {} }
    private void performUndo() { if (undoStack.size() <= 1) return; try { redoStack.push(undoStack.pop()); project = ProjectModel.Project.fromJson(new JSONObject(undoStack.peek())); bindProjectToViews(); } catch (Exception ignored) {} }
    private void performRedo() { if (redoStack.isEmpty()) return; try { String next = redoStack.pop(); undoStack.push(next); project = ProjectModel.Project.fromJson(new JSONObject(next)); bindProjectToViews(); } catch (Exception ignored) {} }
    ProjectModel.BoardElement findSelected() { if (selectedId == null) return null; for (ProjectModel.BoardElement e : project.elements) if (selectedId.equals(e.id)) return e; return null; }

    // --- SHARED UI HELPERS ---
    View makeProAssetTile(String title, String sub, String iconName, int accentColor, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL); card.setPadding(d(8), d(9), d(8), d(9));
        card.setBackground(KinePlotTheme.rippleGradBg(new int[]{0xFF161A24, 0xFF10131B}, GradientDrawable.Orientation.TOP_BOTTOM, 0x18FFFFFF, 12, dp));

        ImageView ico = new ImageView(this);
        ico.setImageDrawable(VectorIcons.create(iconName, accentColor, dp));
        ico.setScaleType(ImageView.ScaleType.FIT_CENTER); ico.setPadding(d(6), d(6), d(6), d(6));
        ico.setBackground(KinePlotTheme.roundBg((accentColor & 0x00FFFFFF) | 0x20000000, (accentColor & 0x00FFFFFF) | 0x44000000, 8, dp));
        card.addView(ico, lpFixed(28, 28, 0, 0, 0, 6));

        TextView t = new TextView(this);
        t.setText(title); t.setTextColor(0xFFF5F6F8); t.setTextSize(10.5f);
        t.setTypeface(KinePlotTheme.display(this)); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
        TextView s = new TextView(this);
        s.setText(sub); s.setTextColor(0xFF6B768B); s.setTextSize(8.5f);
        s.setTypeface(KinePlotTheme.body(this)); s.setSingleLine(true); s.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(t); card.addView(s);
        card.setOnClickListener(v -> onClick.run());
        return card;
    }

    View makeImportCard(String label, String iconName, int color, Runnable onClick) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER); c.setPadding(d(5), d(9), d(5), d(9));
        c.setBackground(KinePlotTheme.rippleBg(0xFF11151E, 0x22FFFFFF, 11, dp));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, color, dp)); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        c.addView(iv, lpFixed(18, 18, 0, 0, 0, 4));
        TextView tv = new TextView(this);
        tv.setText(label); tv.setTextColor(0xFFF5F6F8); tv.setTextSize(9.5f); tv.setTypeface(KinePlotTheme.bodyBold(this));
        c.addView(tv);
        c.setOnClickListener(v -> onClick.run());
        return c;
    }

    private View makeNavTab(int idx, String iconName, String label, Runnable onClick) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER); col.setPadding(d(3), d(5), d(3), d(5));
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, idx == 0 ? 0xFFF24C4F : 0xFF9DA6B8, dp));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setLayoutParams(new LinearLayout.LayoutParams(d(20), d(20)));
        TextView lb = new TextView(this);
        lb.setText(label); lb.setTextColor(0xFF7B859A); lb.setTextSize(9.2f); lb.setGravity(Gravity.CENTER);
        lb.setSingleLine(true); lb.setTypeface(KinePlotTheme.bodyBold(this)); lb.setPadding(0, d(3), 0, 0);
        navIcons[idx] = ic; navLabels[idx] = lb; navCells[idx] = col;
        col.addView(ic); col.addView(lb);
        col.setOnClickListener(v -> onClick.run());
        return col;
    }

    ImageView makeVecIconBtn(String iconName, int bg, int fg, int wDp, int hDp) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, fg, dp)); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(d(6), d(6), d(6), d(6));
        iv.setBackground(KinePlotTheme.rippleBg(bg, 0x1CFFFFFF, 9, dp));
        iv.setLayoutParams(new LinearLayout.LayoutParams(d(wDp), d(hDp)));
        return iv;
    }

    TextView makeChip(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(fg); tv.setTextSize(10.5f); tv.setTypeface(KinePlotTheme.bodyBold(this));
        tv.setPadding(d(9), d(5), d(9), d(5));
        tv.setBackground(bg == 0 ? null : KinePlotTheme.rippleBg(bg, 0x1CFFFFFF, 8, dp));
        return tv;
    }

    LinearLayout.LayoutParams lpFixed(int wDp, int hDp, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(d(wDp), d(hDp));
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }
    LinearLayout.LayoutParams lpMargin(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }
    LinearLayout.LayoutParams lpRowMargin(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }
    LinearLayout.LayoutParams lpGrid(int l, int r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(d(l), 0, d(r), 0);
        return lp;
    }
    int d(int v) { return Math.round(v * dp); }
}
