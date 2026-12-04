package com.kineplot.studio.ui;

import android.app.Activity;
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

import com.kineplot.studio.engine.NativeSfxEngine;
import com.kineplot.studio.engine.NativeVideoExporter;
import java.util.HashSet;
import java.util.Set;
import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.AppSettings;
import com.kineplot.studio.storage.ProjectRepository;
import android.text.TextUtils;

import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * 100% Native Android KinePlot Studio 3D Editor (v5.4 — True Split-Deck In-Place Trays matching Web App UI/UX!)
 * - Zero modal AlertDialogs covering the 3D stage!
 * - Tapping Add / Edit / Board FX / Camera / Layers / Project / Export swaps the lower deck in-place
 *   into a sleek dark Pro Split-Deck Tray while the 60fps 3D Stage stays 100% LIVE & interactive above!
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

    // Lower Split-Deck containers (Timeline Deck vs In-Place Tool Tray)
    private LinearLayout timelineDeckContainer;
    private LinearLayout splitTrayContainer;
    private TextView splitTrayTitle;
    private ImageView splitTrayIcon;
    private LinearLayout splitTrayBody;
    private String activeTrayKey = null;

    // Bottom Nav Tab references for active highlight
    private final String[] navKeys = {"add", "edit", "fx", "camera", "layers", "project"};
    private final ImageView[] navIcons = new ImageView[6];
    private final TextView[] navLabels = new TextView[6];
    private final LinearLayout[] navCells = new LinearLayout[6];

    private TextView titleView, subtitleView, timecodeView, trayPlayBtn;
    private ImageView playBtn;
    private TextView btn2D, btn3D, btnCamView, btn2DLock, btnGuides, btnAutoKf;
    private TextView btnToolSelect, btnToolPan, btnToolYarn, btnToolOrbit;
    private ImageView btnLoop, btnSnap;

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
    private NativeSfxEngine sfxEngine;
    private boolean multiSelectMode = false;
    private final Set<String> multiSelectedIds = new HashSet<>();
    private final Set<String> playedSfxIds = new HashSet<>();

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
        getWindow().setNavigationBarColor(0xFF07080B);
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

    @Override
    public void onBackPressed() {
        if (activeTrayKey != null) {
            closeSplitTray();
            return;
        }
        super.onBackPressed();
    }

    private View buildStudioUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF07080B);

        // 1. TOP HEADER BAR
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(d(8), d(8), d(8), d(6));
        topBar.setBackgroundColor(0xFF0D0F14);

        ImageView backBtn = makeVecIconBtn("back", 0xFF141820, Color.WHITE, 34, 34);
        backBtn.setOnClickListener(v -> finish());
        topBar.addView(backBtn, lpFixed(34, 34, 0, 0, 0, 0));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(d(8), 0, d(6), 0);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(14f);
        titleView.setSingleLine(true); titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setTypeface(KinePlotTheme.display(this));
        titleCol.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextColor(0xFF8A95AA);
        subtitleView.setTextSize(9.5f);
        subtitleView.setSingleLine(true); subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        subtitleView.setTypeface(KinePlotTheme.mono(this));
        titleCol.addView(subtitleView);
        topBar.addView(titleCol);

        LinearLayout dimToggle = new LinearLayout(this);
        dimToggle.setBackground(makeBg(0xFF141925, 0x1EFFFFFF, 10));
        dimToggle.setPadding(d(2), d(2), d(2), d(2));
        btn2D = makeChip("2D", 0x00000000, 0xFF8C97AC);
        btn3D = makeChip("3D", 0xFF2E2414, 0xFFE9A84C);
        btn2D.setOnClickListener(v -> set3DMode(false));
        btn3D.setOnClickListener(v -> set3DMode(true));
        dimToggle.addView(btn2D);
        dimToggle.addView(btn3D);
        topBar.addView(dimToggle, lpMargin(4, 0, 4, 0));

        ImageView undoBtn = makeVecIconBtn("undo", 0xFF141820, Color.WHITE, 32, 32);
        undoBtn.setOnClickListener(v -> performUndo());
        topBar.addView(undoBtn, lpFixed(32, 32, 2, 0, 2, 0));

        ImageView redoBtn = makeVecIconBtn("redo", 0xFF141820, Color.WHITE, 32, 32);
        redoBtn.setOnClickListener(v -> performRedo());
        topBar.addView(redoBtn, lpFixed(32, 32, 2, 0, 4, 0));

        TextView rotBtn = makeChip("⤢", 0xFF141820, 0xFF9DA6B8);
        rotBtn.setOnClickListener(v -> {
            int cur = getResources().getConfiguration().orientation;
            setRequestedOrientation(cur == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        });
        topBar.addView(rotBtn, lpMargin(0, 0, 4, 0));

        TextView exportBtn = makeChip("Export ↑", Color.WHITE, 0xFF07080B);
        exportBtn.setTypeface(KinePlotTheme.display(this));
        exportBtn.setPadding(d(10), d(6), d(10), d(6));
        exportBtn.setOnClickListener(v -> openSplitTray("export", "fx", "Export Master Video"));
        topBar.addView(exportBtn);
        root.addView(topBar);

        // 2. GROUPED TOOL MODE STRIP (exact web app double-capsule style!)
        HorizontalScrollView toolScroll = new HorizontalScrollView(this);
        toolScroll.setHorizontalScrollBarEnabled(false);
        toolScroll.setBackgroundColor(0xFF0D0F14);
        LinearLayout toolRow = new LinearLayout(this);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        toolRow.setPadding(d(8), d(4), d(8), d(6));

        LinearLayout grp1 = new LinearLayout(this);
        grp1.setOrientation(LinearLayout.HORIZONTAL);
        grp1.setPadding(d(3), d(3), d(3), d(3));
        grp1.setBackground(makeBg(0xFF141820, 0x18FFFFFF, 10));

        btnCamView = makeChip("Cam View", 0xFF17273C, 0xFF4CC2FF);
        btnCamView.setOnClickListener(v -> {
            camViewMode = !camViewMode;
            stageView.setCamViewMode(camViewMode);
            btnCamView.setText(camViewMode ? "Cam View" : "Free View");
            btnCamView.setBackground(makeBg(camViewMode ? 0xFF17273C : 0xFF1A202D, 0xFF2B3A54, 8));
        });
        grp1.addView(btnCamView, lpMargin(0, 0, 4, 0));

        btn2DLock = makeChip("2D Lock", 0x00000000, 0xFFD0D8E8);
        btn2DLock.setOnClickListener(v -> {
            lock2D = !lock2D;
            stageView.setLock2D(lock2D);
            btn2DLock.setText(lock2D ? "2D Locked" : "2D Lock");
            btn2DLock.setBackground(makeBg(lock2D ? 0xFF3A2D12 : 0x00000000, lock2D ? 0xFFE9A84C : 0, 8));
            btn2DLock.setTextColor(lock2D ? 0xFFE9A84C : 0xFFD0D8E8);
        });
        grp1.addView(btn2DLock, lpMargin(0, 0, 4, 0));

        btnGuides = makeChip("Guides", 0x00000000, 0xFFD0D8E8);
        btnGuides.setOnClickListener(v -> {
            showGuides = !showGuides;
            stageView.setShowGuides(showGuides);
            btnGuides.setBackground(makeBg(showGuides ? 0xFF1D3557 : 0x00000000, 0, 8));
        });
        grp1.addView(btnGuides, lpMargin(0, 0, 4, 0));
        TextView btnMulti = makeChip("Multi", 0x00000000, 0xFFD0D8E8);
        btnMulti.setOnClickListener(v -> {
            multiSelectMode = !multiSelectMode;
            if (!multiSelectMode) multiSelectedIds.clear();
            btnMulti.setBackground(makeBg(multiSelectMode ? 0xFF3A2D12 : 0x00000000, multiSelectMode ? 0xFFE9A84C : 0, 8));
            btnMulti.setTextColor(multiSelectMode ? 0xFFE9A84C : 0xFFD0D8E8);
            Toast.makeText(this, multiSelectMode ? "Multi-Select ON: tap elements then Group" : "Multi-Select OFF", Toast.LENGTH_SHORT).show();
        });
        grp1.addView(btnMulti);
        toolRow.addView(grp1, lpMargin(0, 0, 8, 0));

        LinearLayout grp2 = new LinearLayout(this);
        grp2.setOrientation(LinearLayout.HORIZONTAL);
        grp2.setPadding(d(3), d(3), d(3), d(3));
        grp2.setBackground(makeBg(0xFF141820, 0x18FFFFFF, 10));

        btnToolSelect = makeChip("Select", 0xFF2C3548, Color.WHITE);
        btnToolPan = makeChip("Pan", 0x00000000, 0xFFB0BACB);
        btnToolYarn = makeChip("Yarn", 0x00000000, 0xFFB0BACB);
        btnToolOrbit = makeChip("Orbit", 0x00000000, 0xFFB0BACB);
        btnToolSelect.setOnClickListener(v -> setToolMode("select"));
        btnToolPan.setOnClickListener(v -> setToolMode("pan"));
        btnToolYarn.setOnClickListener(v -> setToolMode("yarn"));
        btnToolOrbit.setOnClickListener(v -> setToolMode("orbit"));
        grp2.addView(btnToolSelect, lpMargin(0, 0, 3, 0));
        grp2.addView(btnToolPan, lpMargin(0, 0, 3, 0));
        grp2.addView(btnToolYarn, lpMargin(0, 0, 3, 0));
        grp2.addView(btnToolOrbit);
        toolRow.addView(grp2);

        toolScroll.addView(toolRow);

        // 3. LIVE 60FPS 3D STAGE WITH FLOATING PRO CINEMA HUD OVERLAYS (Zero vertical waste!)
        FrameLayout stageWrap = new FrameLayout(this);
        stageWrap.setBackgroundColor(0xFF050609);
        stageView = new StageView(this);
        stageView.setListener(new StageView.Listener() {
            @Override public void onElementSelected(ProjectModel.BoardElement el) {
                selectedId = el != null ? el.id : null;
                if (multiSelectMode && el != null) {
                    if (multiSelectedIds.contains(el.id)) multiSelectedIds.remove(el.id);
                    else multiSelectedIds.add(el.id);
                    Toast.makeText(StudioActivity.this, multiSelectedIds.size() + " selected", Toast.LENGTH_SHORT).show();
                }
                timelineView.setSelectedId(selectedId);
                updateContextBar();
                if ("edit".equals(activeTrayKey)) populateSplitTray("edit");
            }
            @Override public void onBoardModified() { pushUndoState(); repo.saveProject(project); }
            @Override public void onCameraModified(ProjectModel.CameraState cam) {
                if (autoKfEnabled) { project.upsertCameraKeyframe(currentTimeSec, cam); timelineView.invalidate(); }
            }
            @Override public void onYarnConnected(ProjectModel.BoardElement from, ProjectModel.BoardElement to) {
                ProjectModel.YarnConnection c = new ProjectModel.YarnConnection();
                c.fromId = from.id; c.toId = to.id; c.label = "LINK"; c.color = 0xFFE53935;
                project.connections.add(c);
                pushUndoState(); repo.saveProject(project); stageView.invalidate();
                Toast.makeText(StudioActivity.this, "Connected " + from.title + " → " + to.title, Toast.LENGTH_SHORT).show();
            }
        });
        FrameLayout.LayoutParams svLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        svLp.gravity = Gravity.CENTER;
        stageWrap.addView(stageView, svLp);
        stageWrap.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or_, ob) -> {
            int pw = r - l - d(14), ph = b - t - d(84);
            if (pw <= 0 || ph <= 0 || project == null) return;
            float targetRatio = "9:16".equals(project.aspect) ? (9f / 16f) : ("1:1".equals(project.aspect) ? 1f : ("21:9".equals(project.aspect) ? (21f / 9f) : (16f / 9f)));
            int tw = pw, th = Math.round(pw / targetRatio);
            if (th > ph) { th = ph; tw = Math.round(ph * targetRatio); }
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) stageView.getLayoutParams();
            if (lp.width != tw || lp.height != th) {
                lp.width = tw; lp.height = th; lp.gravity = Gravity.CENTER;
                stageView.setLayoutParams(lp);
            }
        });

        // Float Top Tool Capsules directly inside Stage top margin (translucent obsidian glass)
        toolScroll.setBackgroundColor(Color.TRANSPARENT);
        grp1.setBackground(KinePlotTheme.roundBg(0xD40A0C12, 0x22FFFFFF, 10, dp));
        grp2.setBackground(KinePlotTheme.roundBg(0xD40A0C12, 0x22FFFFFF, 10, dp));
        FrameLayout.LayoutParams topHudLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topHudLp.gravity = Gravity.TOP;
        topHudLp.topMargin = d(4);
        stageWrap.addView(toolScroll, topHudLp);

        // Float Bottom HUD Stack (Contextual Selection Bar + Keyframe/Cam Quick Pill Row) inside Stage bottom margin!
        LinearLayout bottomHudCol = new LinearLayout(this);
        bottomHudCol.setOrientation(LinearLayout.VERTICAL);

        contextBarScroll = new HorizontalScrollView(this);
        contextBarScroll.setHorizontalScrollBarEnabled(false);
        contextBarScroll.setVisibility(View.GONE);
        LinearLayout ctxBar = new LinearLayout(this);
        ctxBar.setOrientation(LinearLayout.HORIZONTAL);
        ctxBar.setPadding(d(8), d(2), d(8), d(4));
        LinearLayout ctxPillGroup = new LinearLayout(this);
        ctxPillGroup.setOrientation(LinearLayout.HORIZONTAL);
        ctxPillGroup.setPadding(d(6), d(4), d(6), d(4));
        ctxPillGroup.setBackground(KinePlotTheme.roundBg(0xE80C0E14, 0x554CC2FF, 12, dp));

        ctxNamePill = makeChip("ELEMENT", 0xFF142A3E, 0xFF4CC2FF);
        ctxNamePill.setTypeface(KinePlotTheme.mono(this));
        ctxPillGroup.addView(ctxNamePill, lpMargin(0, 0, 5, 0));
        TextView ctxQuick = makeChip("Quick", 0xFF182436, Color.WHITE);
        ctxQuick.setOnClickListener(v -> openSplitTray("edit", "edit", "Element Studio"));
        ctxPillGroup.addView(ctxQuick, lpMargin(0, 0, 5, 0));
        TextView ctxDial = makeChip("Dial", 0xFF182436, Color.WHITE);
        ctxDial.setOnClickListener(v -> openSplitTray("dial", "fx", "3D Scrub Dial"));
        ctxPillGroup.addView(ctxDial, lpMargin(0, 0, 5, 0));
        TextView ctxSplit = makeChip("Split", 0xFF2B2214, 0xFFE9A84C);
        ctxSplit.setOnClickListener(v -> splitSelectedClip());
        ctxPillGroup.addView(ctxSplit, lpMargin(0, 0, 5, 0));
        TextView ctxDup = makeChip("Dup", 0xFF182436, Color.WHITE);
        ctxDup.setOnClickListener(v -> { copySelected(); pasteClipboard(); });
        ctxPillGroup.addView(ctxDup, lpMargin(0, 0, 5, 0));
        TextView ctxElKf = makeChip("◆ KF", 0xFF2C2312, 0xFFFFD54F);
        ctxElKf.setOnClickListener(v -> addElementKeyframeAtCurrent());
        ctxPillGroup.addView(ctxElKf, lpMargin(0, 0, 5, 0));
        TextView ctxDel = makeChip("Del", 0xFF2E1418, 0xFFFF6B6B);
        ctxDel.setOnClickListener(v -> deleteSelected());
        ctxPillGroup.addView(ctxDel);
        ctxBar.addView(ctxPillGroup);
        contextBarScroll.addView(ctxBar);
        bottomHudCol.addView(contextBarScroll);

        LinearLayout kfRow = new LinearLayout(this);
        kfRow.setOrientation(LinearLayout.HORIZONTAL); kfRow.setGravity(Gravity.CENTER_VERTICAL);
        kfRow.setPadding(d(8), d(2), d(8), d(6));

        TextView addCamKf = makeChip("◆ Cam", 0xD8112233, 0xFF4CC2FF);
        addCamKf.setOnClickListener(v -> {
            project.upsertCameraKeyframe(currentTimeSec, stageView.getCameraState());
            pushUndoState(); repo.saveProject(project); timelineView.invalidate();
            Toast.makeText(this, String.format(Locale.US, "Camera KF saved at %.2fs", currentTimeSec), Toast.LENGTH_SHORT).show();
        });
        kfRow.addView(addCamKf, lpMargin(0, 0, 5, 0));

        TextView addElKf = makeChip("◆ El", 0xD810131B, 0xFFFFD54F);
        addElKf.setOnClickListener(v -> addElementKeyframeAtCurrent());
        kfRow.addView(addElKf, lpMargin(0, 0, 5, 0));

        btnAutoKf = makeChip("● Auto", 0xD83A161E, 0xFFFF8A80);
        btnAutoKf.setOnClickListener(v -> {
            autoKfEnabled = !autoKfEnabled;
            btnAutoKf.setBackground(KinePlotTheme.rippleBg(autoKfEnabled ? 0xD83A161E : 0xD810131B, autoKfEnabled ? 0xFFE53935 : 0x22FFFFFF, 8, dp));
        });
        kfRow.addView(btnAutoKf, lpMargin(0, 0, 5, 0));

        TextView camQuickBtn = makeChip("Cam Quick", 0xD8132738, 0xFFBAE6FD);
        camQuickBtn.setOnClickListener(v -> openSplitTray("camera", "camera", "Quick Camera Settings"));
        kfRow.addView(camQuickBtn, lpMargin(0, 0, 5, 0));

        kfRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView focusBtn = makeChip("Focus", 0xD810131B, Color.WHITE);
        focusBtn.setOnClickListener(v -> focusSelectedElement());
        kfRow.addView(focusBtn);
        bottomHudCol.addView(kfRow);

        FrameLayout.LayoutParams botHudLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        botHudLp.gravity = Gravity.BOTTOM;
        stageWrap.addView(bottomHudCol, botHudLp);

        root.addView(stageWrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.15f));

        // 4. LOWER SPLIT-DECK HOST (Swaps smoothly between Timeline Deck and In-Place Tool Trays!)
        FrameLayout lowerDeckHost = new FrameLayout(this);
        lowerDeckHost.setBackgroundColor(0xFF0D0F14);

        // --- A. TIMELINE DECK ---
        timelineDeckContainer = new LinearLayout(this);
        timelineDeckContainer.setOrientation(LinearLayout.VERTICAL);

        View tlTopDiv = new View(this);
        tlTopDiv.setBackgroundColor(0x1CFFFFFF);
        timelineDeckContainer.addView(tlTopDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        // Pro Broadcast Transport Row (Crisp Circular White Play Button + Tabular Mono Timecode!)
        LinearLayout transRow = new LinearLayout(this);
        transRow.setOrientation(LinearLayout.HORIZONTAL); transRow.setGravity(Gravity.CENTER_VERTICAL);
        transRow.setPadding(d(10), d(6), d(10), d(6));

        playBtn = new ImageView(this);
        playBtn.setImageDrawable(VectorIcons.create("play_glyph", 0xFF07080B, dp));
        playBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        playBtn.setPadding(d(9), d(9), d(8), d(9));
        playBtn.setBackground(KinePlotTheme.rippleBg(Color.WHITE, 0, 99, dp));
        playBtn.setOnClickListener(v -> togglePlayback(!isPlaying));
        transRow.addView(playBtn, lpFixed(34, 34, 0, 0, 7, 0));

        ImageView stepBack = makeVecIconBtn("step_back", 0xFF141820, Color.WHITE, 30, 28);
        stepBack.setOnClickListener(v -> { currentTimeSec = Math.max(0f, currentTimeSec - (1f / project.fps)); updateTimeUi(); });
        transRow.addView(stepBack, lpFixed(30, 28, 0, 0, 4, 0));

        ImageView stepFwd = makeVecIconBtn("step_fwd", 0xFF141820, Color.WHITE, 30, 28);
        stepFwd.setOnClickListener(v -> { currentTimeSec = Math.min(project.durationSec, currentTimeSec + (1f / project.fps)); updateTimeUi(); });
        transRow.addView(stepFwd, lpFixed(30, 28, 0, 0, 8, 0));

        timecodeView = new TextView(this);
        timecodeView.setText("00:00.00"); timecodeView.setTextColor(Color.WHITE); timecodeView.setTextSize(12.5f);
        timecodeView.setTypeface(KinePlotTheme.mono(this));
        transRow.addView(timecodeView, lpMargin(0, 0, 8, 0));

        transRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        btnLoop = makeVecIconBtn("loop", Color.WHITE, 0xFF07080B, 31, 28);
        btnLoop.setOnClickListener(v -> {
            loopEnabled = !loopEnabled;
            btnLoop.setBackground(KinePlotTheme.rippleBg(loopEnabled ? Color.WHITE : 0xFF141820, 0x1EFFFFFF, 8, dp));
            btnLoop.setImageDrawable(VectorIcons.create("loop", loopEnabled ? 0xFF07080B : Color.WHITE, dp));
        });
        transRow.addView(btnLoop, lpFixed(31, 28, 0, 0, 5, 0));

        btnSnap = makeVecIconBtn("snap", Color.WHITE, 0xFFE53935, 31, 28);
        btnSnap.setOnClickListener(v -> {
            snapEnabled = !snapEnabled;
            timelineView.setSnapEnabled(snapEnabled);
            btnSnap.setBackground(KinePlotTheme.rippleBg(snapEnabled ? Color.WHITE : 0xFF141820, 0x1EFFFFFF, 8, dp));
            btnSnap.setImageDrawable(VectorIcons.create("snap", snapEnabled ? 0xFFE53935 : Color.WHITE, dp));
        });
        transRow.addView(btnSnap, lpFixed(31, 28, 0, 0, 5, 0));

        ImageView markerBtn = makeVecIconBtn("marker", 0xFF141820, 0xFFFF5252, 31, 28);
        markerBtn.setOnClickListener(v -> {
            ProjectModel.TimelineMarker mk = new ProjectModel.TimelineMarker();
            mk.timeSec = currentTimeSec; project.markers.add(mk);
            repo.saveProject(project); timelineView.invalidate();
            Toast.makeText(this, String.format(Locale.US, "Marker added at %.2fs", currentTimeSec), Toast.LENGTH_SHORT).show();
        });
        transRow.addView(markerBtn, lpFixed(31, 28, 0, 0, 0, 0));
        timelineDeckContainer.addView(transRow);

        // Edit Action Ribbon
        HorizontalScrollView ribScroll = new HorizontalScrollView(this);
        ribScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout ribRow = new LinearLayout(this);
        ribRow.setOrientation(LinearLayout.HORIZONTAL); ribRow.setGravity(Gravity.CENTER_VERTICAL);
        ribRow.setPadding(d(8), d(3), d(8), d(5));

        ImageView splitBtn = makeVecIconBtn("split", 0xFF2B2214, 0xFFE9A84C, 34, 28);
        splitBtn.setOnClickListener(v -> splitSelectedClip());
        ribRow.addView(splitBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView cutBtn = makeVecIconBtn("cut", 0xFF141820, Color.WHITE, 34, 28);
        cutBtn.setOnClickListener(v -> { copySelected(); deleteSelected(); });
        ribRow.addView(cutBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView copyBtn = makeVecIconBtn("copy", 0xFF141820, Color.WHITE, 34, 28);
        copyBtn.setOnClickListener(v -> copySelected());
        ribRow.addView(copyBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView pasteBtn = makeVecIconBtn("paste", 0xFF141820, Color.WHITE, 34, 28);
        pasteBtn.setOnClickListener(v -> pasteClipboard());
        ribRow.addView(pasteBtn, lpFixed(34, 28, 0, 0, 6, 0));

        TextView grpBtn = makeChip("Group", 0xFF262014, 0xFFE9A84C);
        grpBtn.setOnClickListener(v -> {
            if (multiSelectedIds.size() < 2) {
                Toast.makeText(this, "Turn on Multi & tap 2+ elements to Group", Toast.LENGTH_SHORT).show();
                return;
            }
            String gid = "grp_" + System.currentTimeMillis();
            for (ProjectModel.BoardElement e : project.elements) {
                if (multiSelectedIds.contains(e.id)) e.groupId = gid;
            }
            pushUndoState(); repo.saveProject(project);
            Toast.makeText(this, "Grouped " + multiSelectedIds.size() + " elements!", Toast.LENGTH_SHORT).show();
        });
        ribRow.addView(grpBtn, lpMargin(0, 0, 5, 0));

        TextView ungrpBtn = makeChip("Ungroup", 0xFF141820, 0xFFD0D8E8);
        ungrpBtn.setOnClickListener(v -> {
            ProjectModel.BoardElement sel = findSelected();
            if (sel != null && sel.groupId != null && !sel.groupId.isEmpty()) {
                String gid = sel.groupId;
                for (ProjectModel.BoardElement e : project.elements) if (gid.equals(e.groupId)) e.groupId = "";
                pushUndoState(); repo.saveProject(project);
                Toast.makeText(this, "Ungrouped elements", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Selected element is not in a group", Toast.LENGTH_SHORT).show();
            }
        });
        ribRow.addView(ungrpBtn, lpMargin(0, 0, 6, 0));

        ImageView layerUpBtn = makeVecIconBtn("layer_up", 0xFF162235, 0xFF4CC2FF, 34, 28);
        layerUpBtn.setOnClickListener(v -> timelineView.shiftSelectedLayer(-1));
        ribRow.addView(layerUpBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView layerDownBtn = makeVecIconBtn("layer_down", 0xFF162235, 0xFF4CC2FF, 34, 28);
        layerDownBtn.setOnClickListener(v -> timelineView.shiftSelectedLayer(1));
        ribRow.addView(layerDownBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView delBtn = makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 34, 28);
        delBtn.setOnClickListener(v -> deleteSelected());
        ribRow.addView(delBtn, lpFixed(34, 28, 0, 0, 0, 0));

        ribScroll.addView(ribRow);
        timelineDeckContainer.addView(ribScroll);

        // Timeline Canvas
        timelineView = new TimelineView(this);
        timelineView.setListener(new TimelineView.Listener() {
            @Override public void onTimeScrubbed(float timeSec) { currentTimeSec = timeSec; updateTimeUi(); }
            @Override public void onElementSelected(ProjectModel.BoardElement el) {
                selectedId = el != null ? el.id : null;
                stageView.setSelectedId(selectedId);
                updateContextBar();
            }
            @Override public void onTimelineModified() { pushUndoState(); repo.saveProject(project); stageView.invalidate(); }
        });
        timelineDeckContainer.addView(timelineView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        lowerDeckHost.addView(timelineDeckContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- B. IN-PLACE SPLIT-DECK TRAY (matching studio.html .kp-tray!) ---
        splitTrayContainer = new LinearLayout(this);
        splitTrayContainer.setOrientation(LinearLayout.VERTICAL);
        splitTrayContainer.setBackgroundColor(0xFF0D0F14);
        splitTrayContainer.setVisibility(View.GONE);

        // Grab pill
        LinearLayout grabWrap = new LinearLayout(this);
        grabWrap.setGravity(Gravity.CENTER);
        grabWrap.setPadding(0, d(6), 0, d(4));
        View grabPill = new View(this);
        grabPill.setBackground(makeBg(0x38FFFFFF, 0, 99));
        grabWrap.addView(grabPill, lpFixed(36, 4, 0, 0, 0, 0));
        splitTrayContainer.addView(grabWrap);

        // Tray Header: Cyan Icon + Title + Live Play + Timeline + Close
        LinearLayout trayHdr = new LinearLayout(this);
        trayHdr.setOrientation(LinearLayout.HORIZONTAL);
        trayHdr.setGravity(Gravity.CENTER_VERTICAL);
        trayHdr.setPadding(d(12), d(2), d(12), d(8));

        splitTrayIcon = new ImageView(this);
        splitTrayIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        splitTrayIcon.setPadding(d(5), d(5), d(5), d(5));
        splitTrayIcon.setBackground(makeBg(0xFF132638, 0xFF28557A, 7));
        trayHdr.addView(splitTrayIcon, lpFixed(26, 26, 0, 0, 8, 0));

        splitTrayTitle = new TextView(this);
        splitTrayTitle.setTextColor(Color.WHITE);
        splitTrayTitle.setTextSize(14f);
        splitTrayTitle.setTypeface(Typeface.DEFAULT_BOLD);
        splitTrayTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        trayHdr.addView(splitTrayTitle);

        trayPlayBtn = makeChip("▶ Play", 0xFF0A0C10, Color.WHITE);
        trayPlayBtn.setOnClickListener(v -> togglePlayback(!isPlaying));
        trayHdr.addView(trayPlayBtn, lpMargin(0, 0, 6, 0));

        TextView backToTl = makeChip("Timeline", 0xFF181E2B, 0xFFD0D8E8);
        backToTl.setOnClickListener(v -> closeSplitTray());
        trayHdr.addView(backToTl, lpMargin(0, 0, 6, 0));

        TextView closeTray = makeChip("✕", 0xFF1B2232, Color.WHITE);
        closeTray.setOnClickListener(v -> closeSplitTray());
        trayHdr.addView(closeTray);
        splitTrayContainer.addView(trayHdr);

        View trayDivider = new View(this);
        trayDivider.setBackgroundColor(0x16FFFFFF);
        splitTrayContainer.addView(trayDivider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        ScrollView trayScroll = new ScrollView(this);
        splitTrayBody = new LinearLayout(this);
        splitTrayBody.setOrientation(LinearLayout.VERTICAL);
        splitTrayBody.setPadding(d(12), d(10), d(12), d(16));
        trayScroll.addView(splitTrayBody);
        splitTrayContainer.addView(trayScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        lowerDeckHost.addView(splitTrayContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(lowerDeckHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.08f));

        // 5. BOTTOM NAVIGATION BAR (Active Cyan Highlight matching Web App!)
        View botDiv = new View(this);
        botDiv.setBackgroundColor(0x1CFFFFFF);
        root.addView(botDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(0xFF0D0F14);
        bottomBar.setPadding(d(4), d(6), d(4), d(8));

        String[] navTitles = {"Add", "Edit", "Board FX", "Camera", "Layers", "Project"};
        String[] trayHeaders = {"Add Elements & Media", "Quick Edit", "Board FX & Lighting", "Quick Camera Settings", "Layers Stack", "Project Settings"};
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

    private void openSplitTray(String key, String iconName, String title) {
        activeTrayKey = key;
        splitTrayTitle.setText(title);
        splitTrayTitle.setTypeface(KinePlotTheme.display(this));
        splitTrayIcon.setImageDrawable(VectorIcons.create(iconName, KinePlotTheme.CYAN, dp));
        timelineDeckContainer.setVisibility(View.GONE);
        splitTrayContainer.setVisibility(View.VISIBLE);
        splitTrayContainer.setAlpha(0f);
        splitTrayContainer.setTranslationY(d(16));
        splitTrayContainer.animate().alpha(1f).translationY(0f).setDuration(190).start();
        updateNavHighlight();
        populateSplitTray(key);
    }

    private void closeSplitTray() {
        activeTrayKey = null;
        splitTrayContainer.setVisibility(View.GONE);
        timelineDeckContainer.setVisibility(View.VISIBLE);
        timelineDeckContainer.setAlpha(0f);
        timelineDeckContainer.animate().alpha(1f).setDuration(160).start();
        updateNavHighlight();
    }

    private void updateNavHighlight() {
        for (int i = 0; i < 6; i++) {
            boolean act = navKeys[i].equals(activeTrayKey);
            navIcons[i].setImageDrawable(VectorIcons.create(navKeys[i], act ? KinePlotTheme.CYAN : 0xFF9DA6B8, dp));
            navLabels[i].setTextColor(act ? KinePlotTheme.CYAN : 0xFF7B859A);
            if (navCells[i] != null) {
                navCells[i].setBackground(act ? KinePlotTheme.roundBg(0x1C4CC2FF, 0x384CC2FF, 11, dp) : null);
            }
        }
    }

    private void populateSplitTray(String key) {
        splitTrayBody.removeAllViews();
        switch (key) {
            case "add": buildAddTray(splitTrayBody); break;
            case "edit": buildEditTray(splitTrayBody); break;
            case "dial": buildDialTray(splitTrayBody); break;
            case "fx": buildBoardFxTray(splitTrayBody); break;
            case "camera": buildCameraTray(splitTrayBody); break;
            case "layers": buildLayersTray(splitTrayBody); break;
            case "project": buildProjectTray(splitTrayBody); break;
            case "export": buildExportTray(splitTrayBody); break;
        }
    }

    // --- IN-PLACE TRAY BUILDERS (LIVE 3D STAGE ALWAYS VISIBLE ABOVE!) ---

    private void buildAddTray(LinearLayout body) {
        addTraySectionLabel(body, "ADD STUDIO ASSETS");
        // 3-Column Pro Gradient Icon-Badge Grid (matching Stitch Screen 13!)
        String[][] items = {
                {"polaroid",      "Polaroid",    "Framed photo",  "photo",          "#4CC2FF"},
                {"dossier",       "Dossier",     "Case report",   "doc",            "#E9A84C"},
                {"newspaper",     "Press Clip",  "Headline tear", "doc",            "#E9A84C"},
                {"radar",         "Map Intel",   "GPS sector",    "target",         "#4ADE80"},
                {"audio_card",    "Wiretap",     "Waveform card", "wave",           "#4ADE80"},
                {"text",          "Kinetic Txt", "Bold title",    "text_t",         "#E9A84C"},
                {"sticky",        "Sticky Note", "Handwritten",   "doc",            "#FBBF24"},
                {"stamp",         "Ink Stamp",   "Classified",    "target",         "#F87171"},
                {"marker_circle", "Red Marker",  "Circle draw",   "target",         "#F87171"},
                {"highlighter",   "Highlight",   "Yellow sweep",  "edit",           "#FBBF24"},
                {"arrow",         "Pointer",     "Animated line", "arrow_up_right", "#F87171"},
                {"yarn_tool",     "Yarn Thread", "Physics link",  "arrow_up_right", "#E5383B"},
        };
        for (int i = 0; i < items.length; i += 3) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                if (i + c < items.length) {
                    String[] it = items[i + c];
                    r.addView(makeProAssetTile(it[1], it[2], it[3], Color.parseColor(it[4]), () -> {
                        if ("yarn_tool".equals(it[0])) {
                            setToolMode("yarn");
                            closeSplitTray();
                            Toast.makeText(this, "Tap Source card → Tap Target card to tie Yarn", Toast.LENGTH_SHORT).show();
                        } else {
                            addElementOfType(it[0], it[1], "");
                            closeSplitTray();
                        }
                    }), lpGrid(c == 0 ? 0 : 3, c == 2 ? 0 : 3));
                } else {
                    r.addView(new View(this), lpGrid(3, 0));
                }
            }
            body.addView(r, lpRowMargin(0, 0, 0, 7));
        }

        addTraySectionLabel(body, "IMPORT FROM PHONE");
        LinearLayout mediaRow = new LinearLayout(this);
        mediaRow.setOrientation(LinearLayout.HORIZONTAL);
        mediaRow.addView(makeImportCard("Import Photo", "photo", KinePlotTheme.CYAN, () -> pickMedia("image/*", REQ_PICK_IMAGE)), lpGrid(0, 4));
        mediaRow.addView(makeImportCard("Video Clip", "video", 0xFFC084FC, () -> pickMedia("video/*", REQ_PICK_VIDEO)), lpGrid(4, 4));
        mediaRow.addView(makeImportCard("Voiceover", "mic", 0xFF4ADE80, () -> pickMedia("audio/*", REQ_PICK_AUDIO)), lpGrid(4, 0));
        body.addView(mediaRow, lpRowMargin(0, 0, 0, 8));
    }

    private View makeProAssetTile(String title, String sub, String iconName, int accentColor, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(d(8), d(9), d(8), d(9));
        card.setBackground(KinePlotTheme.rippleGradBg(new int[]{0xFF161A24, 0xFF10131B}, GradientDrawable.Orientation.TOP_BOTTOM, 0x18FFFFFF, 12, dp));

        ImageView ico = new ImageView(this);
        ico.setImageDrawable(VectorIcons.create(iconName, accentColor, dp));
        ico.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ico.setPadding(d(7), d(7), d(7), d(7));
        int tintFill = (accentColor & 0x00FFFFFF) | 0x20000000;
        int tintStroke = (accentColor & 0x00FFFFFF) | 0x44000000;
        ico.setBackground(KinePlotTheme.roundBg(tintFill, tintStroke, 8, dp));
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

    private View makeImportCard(String label, String iconName, int color, Runnable onClick) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER);
        c.setPadding(d(6), d(10), d(6), d(10));
        c.setBackground(KinePlotTheme.rippleBg(0xFF11151E, 0x2BFFFFFF, 11, dp));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, color, dp));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        c.addView(iv, lpFixed(18, 18, 0, 0, 0, 5));
        TextView tv = new TextView(this);
        tv.setText(label); tv.setTextColor(0xFFF5F6F8); tv.setTextSize(10f); tv.setTypeface(KinePlotTheme.bodyBold(this));
        c.addView(tv);
        c.setOnClickListener(v -> onClick.run());
        return c;
    }

    private void buildEditTray(LinearLayout body) {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) {
            // Stitch Screen 14: Quick-Select Element Picker when nothing is selected!
            TextView hdr = new TextView(this);
            hdr.setText("Select an Item to Inspect");
            hdr.setTextColor(Color.WHITE); hdr.setTextSize(13.5f); hdr.setTypeface(KinePlotTheme.display(this));
            body.addView(hdr, lpRowMargin(0, 2, 0, 3));
            TextView sub = new TextView(this);
            sub.setText("Tap any card on the live stage above, or pick a scene layer below:");
            sub.setTextColor(0xFF8C97AC); sub.setTextSize(11f); sub.setTypeface(KinePlotTheme.body(this));
            body.addView(sub, lpRowMargin(0, 0, 0, 10));

            for (int i = 0; i < project.elements.size(); i += 2) {
                LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 2 && (i + c) < project.elements.size(); c++) {
                    ProjectModel.BoardElement el = project.elements.get(i + c);
                    TextView chip = makeChip(el.type.toUpperCase(Locale.US) + " · " + el.title, 0xFF141820, 0xFFF5F6F8);
                    chip.setTypeface(KinePlotTheme.mono(this)); chip.setSingleLine(true); chip.setEllipsize(TextUtils.TruncateAt.END);
                    chip.setPadding(d(10), d(8), d(10), d(8));
                    chip.setOnClickListener(v -> {
                        selectedId = el.id; stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
                        updateContextBar(); populateSplitTray("edit");
                    });
                    row.addView(chip, lpGrid(c == 0 ? 0 : 4, c == 1 ? 0 : 4));
                }
                body.addView(row, lpRowMargin(0, 0, 0, 7));
            }
            LinearLayout foot = new LinearLayout(this); foot.setOrientation(LinearLayout.HORIZONTAL);
            TextView addB = makeChip("+ Add Element", 0xFF142438, KinePlotTheme.CYAN);
            addB.setGravity(Gravity.CENTER); addB.setPadding(d(12), d(9), d(12), d(9));
            addB.setOnClickListener(v -> openSplitTray("add", "add", "Add Studio Assets"));
            TextView fxB = makeChip("Board & FX", 0xFF181B22, Color.WHITE);
            fxB.setGravity(Gravity.CENTER); fxB.setPadding(d(12), d(9), d(12), d(9));
            fxB.setOnClickListener(v -> openSplitTray("fx", "fx", "Board & Cinema FX"));
            foot.addView(addB, lpGrid(0, 4)); foot.addView(fxB, lpGrid(4, 0));
            body.addView(foot, lpRowMargin(0, 8, 0, 0));
            return;
        }
        splitTrayTitle.setText("Edit • " + sel.title);

        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout tabContent = new LinearLayout(this);
        tabContent.setOrientation(LinearLayout.VERTICAL);

        TextView[] tabBtns = {
                makeChip("Style & Text", 0xFF1E3A5F, Color.WHITE),
                makeChip("Transform 3D", 0xFF141820, 0xFF9AA5B8),
                makeChip("Animate & KF", 0xFF141820, 0xFF9AA5B8)
        };
        Runnable[] builders = new Runnable[3];
        builders[0] = () -> {
            tabContent.removeAllViews();
            EditText titleEt = new EditText(this);
            titleEt.setText(sel.title); titleEt.setTextColor(Color.WHITE); titleEt.setTextSize(13);
            titleEt.setBackground(makeBg(0xFF181F2E, 0xFF2B354B, 8)); titleEt.setPadding(d(10), d(7), d(10), d(7));
            tabContent.addView(titleEt, lpRowMargin(0, 0, 0, 6));

            EditText bodyEt = new EditText(this);
            bodyEt.setText(sel.body); bodyEt.setTextColor(Color.WHITE); bodyEt.setTextSize(12.5f);
            bodyEt.setBackground(makeBg(0xFF181F2E, 0xFF2B354B, 8)); bodyEt.setPadding(d(10), d(7), d(10), d(7));
            tabContent.addView(bodyEt, lpRowMargin(0, 0, 0, 8));

            LinearLayout swRow = new LinearLayout(this);
            swRow.setOrientation(LinearLayout.HORIZONTAL);
            int[] cols = {0xFFE53935, 0xFFFFB300, 0xFF29B6F6, 0xFF26A69A, 0xFFAB47BC, 0xFFFFFFFF, 0xFF212121};
            for (int col : cols) {
                View sw = new View(this); sw.setBackground(makeBg(col, Color.WHITE, 14));
                sw.setOnClickListener(v -> { sel.accentColor = col; stageView.invalidate(); repo.saveProject(project); });
                swRow.addView(sw, lpFixed(26, 26, 0, 0, 8, 8));
            }
            tabContent.addView(swRow);
            addSlider(tabContent, "Opacity%", 10, 100, Math.round(sel.opacity * 100), v -> { sel.opacity = v / 100f; stageView.invalidate(); });

            TextView applyBtn = makeChip("✓ Apply Text", Color.WHITE, 0xFF07080B);
            applyBtn.setTypeface(Typeface.DEFAULT_BOLD); applyBtn.setGravity(Gravity.CENTER);
            applyBtn.setOnClickListener(v -> {
                sel.title = titleEt.getText().toString().trim();
                sel.body = bodyEt.getText().toString();
                pushUndoState(); repo.saveProject(project);
                stageView.invalidate(); timelineView.invalidate(); updateContextBar();
                Toast.makeText(this, "Applied!", Toast.LENGTH_SHORT).show();
            });
            tabContent.addView(applyBtn, lpRowMargin(0, 8, 0, 0));
        };
        builders[1] = () -> {
            tabContent.removeAllViews();
            addSlider(tabContent, "Width", 80, 1000, Math.round(sel.width), v -> { sel.width = v; stageView.invalidate(); });
            addSlider(tabContent, "Height", 40, 800, Math.round(sel.height), v -> { sel.height = v; stageView.invalidate(); });
            addSlider(tabContent, "Depth Z", -300, 400, Math.round(sel.z), v -> { sel.z = v; stageView.invalidate(); });
            addSlider(tabContent, "Rotate°", -180, 180, Math.round(sel.rotation), v -> { sel.rotation = v; stageView.invalidate(); });
            addSlider(tabContent, "Tilt X°", -45, 45, Math.round(sel.tiltX), v -> { sel.tiltX = v; stageView.invalidate(); });
            addSlider(tabContent, "Tilt Y°", -45, 45, Math.round(sel.tiltY), v -> { sel.tiltY = v; stageView.invalidate(); });
            LinearLayout alignRow = new LinearLayout(this); alignRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView cx = makeChip("Center X", 0xFF141820, Color.WHITE);
            cx.setOnClickListener(v -> { sel.x = 0; repo.saveProject(project); stageView.invalidate(); });
            TextView cy = makeChip("Center Y", 0xFF141820, Color.WHITE);
            cy.setOnClickListener(v -> { sel.y = 0; repo.saveProject(project); stageView.invalidate(); });
            TextView r0 = makeChip("0° Rot", 0xFF141820, Color.WHITE);
            r0.setOnClickListener(v -> { sel.rotation = 0; sel.tiltX = 0; sel.tiltY = 0; repo.saveProject(project); stageView.invalidate(); });
            TextView lk = makeChip(sel.locked ? "Unlock" : "Lock", 0xFF262014, 0xFFE9A84C);
            lk.setOnClickListener(v -> { sel.locked = !sel.locked; repo.saveProject(project); lk.setText(sel.locked ? "Unlock" : "Lock"); });
            alignRow.addView(cx, lpMargin(0, 8, 5, 0)); alignRow.addView(cy, lpMargin(0, 8, 5, 0));
            alignRow.addView(r0, lpMargin(0, 8, 5, 0)); alignRow.addView(lk, lpMargin(0, 8, 0, 0));
            tabContent.addView(alignRow);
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
            clrKf.setOnClickListener(v -> { sel.keyframes.clear(); repo.saveProject(project); timelineView.invalidate(); clrKf.setText("Clear KFs (0)"); });
            kfBtns.addView(addKf, lpMargin(0, 8, 8, 0));
            kfBtns.addView(clrKf, lpMargin(0, 8, 0, 0));
            tabContent.addView(kfBtns);
        };

        for (int i = 0; i < 3; i++) {
            final int ti = i;
            tabBtns[i].setOnClickListener(v -> {
                for (int j = 0; j < 3; j++) {
                    tabBtns[j].setBackground(makeBg(j == ti ? 0xFF1E3A5F : 0xFF141820, 0x1EFFFFFF, 8));
                    tabBtns[j].setTextColor(j == ti ? Color.WHITE : 0xFF9AA5B8);
                }
                builders[ti].run();
            });
            tabRow.addView(tabBtns[i], lpMargin(0, 0, 6, 10));
        }
        body.addView(tabRow);
        body.addView(tabContent);
        tabBtns[0].performClick();
    }

    private void buildDialTray(LinearLayout body) {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { closeSplitTray(); return; }
        splitTrayTitle.setText("3D Dial • " + sel.title);
        addSlider(body, "Spin Z°", -180, 180, Math.round(sel.rotation), v -> { sel.rotation = v; stageView.invalidate(); });
        addSlider(body, "Tilt X°", -45, 45, Math.round(sel.tiltX), v -> { sel.tiltX = v; stageView.invalidate(); });
        addSlider(body, "Tilt Y°", -45, 45, Math.round(sel.tiltY), v -> { sel.tiltY = v; stageView.invalidate(); });
        addSlider(body, "Depth Z", -300, 400, Math.round(sel.z), v -> { sel.z = v; stageView.invalidate(); });
        addSlider(body, "Opacity%", 10, 100, Math.round(sel.opacity * 100), v -> { sel.opacity = v / 100f; stageView.invalidate(); });
    }

    private void buildBoardFxTray(LinearLayout body) {
        // Sub-tab pill ribbon: Surface | Spotlight | Grade & FX (matching Stitch Screen 15!)
        LinearLayout subRow = new LinearLayout(this);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] sNames = {"Surface", "Spotlight", "Grade & FX"};
        TextView[] sBtns = new TextView[3];
        LinearLayout paneHost = new LinearLayout(this);
        paneHost.setOrientation(LinearLayout.VERTICAL);

        Runnable[] panes = new Runnable[3];
        panes[0] = () -> {
            paneHost.removeAllViews();
            addTraySectionLabel(paneHost, "BOARD SURFACE MATERIAL (16 NATIVE GPU SURFACES)");
            String[][] mats = KinePlotTheme.BOARD_SURFACES;
            for (int r = 0; r < mats.length; r += 4) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 4 && (r + c) < mats.length; c++) {
                    String[] m = mats[r + c];
                    boolean act = m[0].equals(project.boardStyle) || ("dark_grid".equals(project.boardStyle) && "noir".equals(m[0]));
                    LinearLayout tile = new LinearLayout(this);
                    tile.setOrientation(LinearLayout.VERTICAL);
                    tile.setGravity(Gravity.CENTER_HORIZONTAL);
                    tile.setPadding(d(6), d(6), d(6), d(7));
                    tile.setBackground(KinePlotTheme.roundBg(act ? 0x1E4CC2FF : 0xFF141820, act ? KinePlotTheme.CYAN : 0x1CFFFFFF, 11, dp));

                    View swatch = new View(this);
                    swatch.setBackground(KinePlotTheme.gradBg(
                            new int[]{Color.parseColor(m[2]), Color.parseColor(m[3])},
                            GradientDrawable.Orientation.TL_BR, 0x28FFFFFF, 7, dp));
                    LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(30));
                    swLp.bottomMargin = d(5);
                    tile.addView(swatch, swLp);

                    TextView lbl = new TextView(this);
                    lbl.setText(m[1]); lbl.setTextColor(act ? Color.WHITE : 0xFFCBD5E1);
                    lbl.setTextSize(9.5f); lbl.setSingleLine(true); lbl.setEllipsize(TextUtils.TruncateAt.END);
                    lbl.setTypeface(KinePlotTheme.bodyBold(this));
                    tile.addView(lbl);

                    tile.setOnClickListener(v -> {
                        project.boardStyle = m[0];
                        repo.saveProject(project);
                        stageView.invalidate();
                        panes[0].run();
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (c < 3) tlp.rightMargin = d(6);
                    row.addView(tile, tlp);
                }
                paneHost.addView(row, lpRowMargin(0, 0, 0, 7));
            }
        };
        panes[1] = () -> {
            paneHost.removeAllViews();
            addTraySectionLabel(paneHost, "SPOTLIGHT & GRID ATMOSPHERE");
            addSlider(paneHost, "Vignette%", 0, 100, Math.round(project.vignetteStrength * 100), v -> { project.vignetteStrength = v / 100f; stageView.invalidate(); });
            addSlider(paneHost, "Grid %", 0, 100, Math.round(project.gridOpacity * 100), v -> { project.gridOpacity = v / 100f; stageView.invalidate(); });
        };
        panes[2] = () -> {
            paneHost.removeAllViews();
            addTraySectionLabel(paneHost, "CINEMA MOTION & AUDIO FX");
            String[] shKeys = {"none", "subtle", "handheld"};
            int curSh = 1; for (int i = 0; i < shKeys.length; i++) if (shKeys[i].equals(project.cameraShake)) curSh = i;
            addChoiceRow(paneHost, "Shake", new String[]{"None", "Subtle", "Handheld"}, curSh, idx -> { project.cameraShake = shKeys[idx]; repo.saveProject(project); stageView.invalidate(); });
            addChoiceRow(paneHost, "Live SFX", new String[]{"SFX On", "Muted"}, (sfxEngine != null && sfxEngine.isEnabled()) ? 0 : 1, idx -> {
                if (sfxEngine != null) { sfxEngine.setEnabled(idx == 0); if (idx == 0) sfxEngine.playAsync("pop"); }
            });
        };

        for (int i = 0; i < 3; i++) {
            final int ti = i;
            sBtns[i] = makeChip(sNames[i], i == 0 ? Color.WHITE : 0xFF141820, i == 0 ? 0xFF07080B : 0xFF9DA6B8);
            sBtns[i].setTypeface(KinePlotTheme.bodyBold(this));
            sBtns[i].setPadding(d(12), d(6), d(12), d(6));
            sBtns[i].setBackground(KinePlotTheme.roundBg(i == 0 ? Color.WHITE : 0xFF141820, i == 0 ? 0 : 0x1CFFFFFF, 99, dp));
            sBtns[i].setOnClickListener(v -> {
                for (int j = 0; j < 3; j++) {
                    sBtns[j].setBackground(KinePlotTheme.roundBg(j == ti ? Color.WHITE : 0xFF141820, j == ti ? 0 : 0x1CFFFFFF, 99, dp));
                    sBtns[j].setTextColor(j == ti ? 0xFF07080B : 0xFF9DA6B8);
                }
                panes[ti].run();
            });
            subRow.addView(sBtns[i], lpMargin(0, 0, 6, 10));
        }
        body.addView(subRow);
        body.addView(paneHost);
        panes[0].run();
    }

    private void buildCameraTray(LinearLayout body) {
        ProjectModel.CameraState cam = stageView.getCameraState().copy();
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView saveKf = makeChip("◆ Save KF", 0xFF142A3E, 0xFF4CC2FF);
        saveKf.setOnClickListener(v -> {
            project.upsertCameraKeyframe(currentTimeSec, stageView.getCameraState());
            pushUndoState(); repo.saveProject(project); timelineView.invalidate();
            Toast.makeText(this, "Camera Keyframe Saved", Toast.LENGTH_SHORT).show();
        });
        TextView focus = makeChip("Focus", 0xFF141820, Color.WHITE);
        focus.setOnClickListener(v -> focusSelectedElement());
        TextView reset = makeChip("Reset Cam", 0xFF28181A, 0xFFFF8A80);
        reset.setOnClickListener(v -> {
            ProjectModel.CameraState def = new ProjectModel.CameraState();
            stageView.setCameraState(def);
            if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, def);
            timelineView.invalidate();
            populateSplitTray("camera");
        });
        actRow.addView(saveKf, lpMargin(0, 0, 8, 8));
        actRow.addView(focus, lpMargin(0, 0, 8, 8));
        actRow.addView(reset, lpMargin(0, 0, 0, 8));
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
        if (!project.cameraKeyframes.isEmpty()) {
            addTraySectionLabel(body, "CAMERA KEYFRAMES (" + project.cameraKeyframes.size() + ")");
            for (int ki = 0; ki < project.cameraKeyframes.size(); ki++) {
                ProjectModel.CameraKeyframe kf = project.cameraKeyframes.get(ki);
                LinearLayout krow = new LinearLayout(this);
                krow.setOrientation(LinearLayout.HORIZONTAL); krow.setGravity(Gravity.CENTER_VERTICAL);
                krow.setPadding(d(10), d(6), d(8), d(6));
                krow.setBackground(makeBg(0xFF141820, 0x18FFFFFF, 9));
                TextView klbl = new TextView(this);
                klbl.setText(String.format(Locale.US, "◆ %.2fs • Zoom %.2f× • Yaw %.0f°", kf.timeSec, kf.zoom, kf.yawY));
                klbl.setTextColor(0xFF4CC2FF); klbl.setTextSize(11.5f); klbl.setTypeface(Typeface.MONOSPACE);
                klbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                krow.addView(klbl);

                TextView jmp = makeChip("Jump", 0xFF1D2434, Color.WHITE);
                jmp.setOnClickListener(v -> { currentTimeSec = kf.timeSec; updateTimeUi(); });
                krow.addView(jmp, lpMargin(0, 0, 5, 0));

                ImageView kdel = makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                kdel.setOnClickListener(v -> {
                    project.cameraKeyframes.remove(kf); repo.saveProject(project);
                    timelineView.invalidate(); populateSplitTray("camera");
                });
                krow.addView(kdel, lpFixed(28, 26, 0, 0, 0, 0));
                body.addView(krow, lpRowMargin(0, 0, 0, 5));
            }
        }
    }

    private void buildLayersTray(LinearLayout body) {
        addTraySectionLabel(body, "BOARD LAYERS (" + project.elements.size() + ")");
        for (int i = project.elements.size() - 1; i >= 0; i--) {
            ProjectModel.BoardElement el = project.elements.get(i);
            boolean sel = el.id.equals(selectedId);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(d(10), d(8), d(8), d(8));
            row.setBackground(makeBg(sel ? 0xFF1A2940 : 0xFF141820, sel ? 0xFF42A5F5 : 0x18FFFFFF, 10));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView t = new TextView(this);
            t.setText(el.title); t.setTextColor(Color.WHITE); t.setTextSize(13); t.setTypeface(Typeface.DEFAULT_BOLD);
            TextView sub = new TextView(this);
            sub.setText(String.format(Locale.US, "%s • %.1fs–%.1fs", el.type.toUpperCase(), el.startSec, el.endSec));
            sub.setTextColor(0xFF8C97AC); sub.setTextSize(10.5f);
            info.addView(t); info.addView(sub);
            row.addView(info);

            TextView visBtn = makeChip(el.visible ? "Hide" : "Show", 0xFF1D2434, el.visible ? 0xFF81D4FA : 0xFF7B859A);
            visBtn.setOnClickListener(v -> { el.visible = !el.visible; repo.saveProject(project); stageView.invalidate(); populateSplitTray("layers"); });
            row.addView(visBtn, lpMargin(0, 0, 6, 0));

            ImageView del = makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 30, 28);
            del.setOnClickListener(v -> { selectedId = el.id; deleteSelected(); populateSplitTray("layers"); });
            row.addView(del, lpFixed(30, 28, 0, 0, 0, 0));

            row.setOnClickListener(v -> {
                selectedId = el.id; stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
                updateContextBar(); populateSplitTray("layers");
            });
            body.addView(row, lpRowMargin(0, 0, 0, 6));
        }
        if (!project.connections.isEmpty()) {
            addTraySectionLabel(body, "YARN CONNECTORS (" + project.connections.size() + ")");
            int[] yCols = {0xFFE5383B, 0xFFE9A84C, 0xFF4CC2FF, 0xFF22C55E, 0xFFFFFFFF};
            for (int ci = 0; ci < project.connections.size(); ci++) {
                ProjectModel.YarnConnection cn = project.connections.get(ci);
                LinearLayout crow = new LinearLayout(this);
                crow.setOrientation(LinearLayout.HORIZONTAL); crow.setGravity(Gravity.CENTER_VERTICAL);
                crow.setPadding(d(10), d(7), d(8), d(7));
                crow.setBackground(makeBg(0xFF141820, 0x18FFFFFF, 10));
                TextView clbl = new TextView(this);
                clbl.setText((cn.label.isEmpty() ? "YARN LINK" : cn.label) + (cn.dashed ? " (Dashed)" : " (Solid)"));
                clbl.setTextColor(cn.color); clbl.setTextSize(12f); clbl.setTypeface(Typeface.DEFAULT_BOLD);
                clbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                crow.addView(clbl);

                TextView styleBtn = makeChip(cn.dashed ? "Solid" : "Dash", 0xFF1D2434, Color.WHITE);
                styleBtn.setOnClickListener(v -> { cn.dashed = !cn.dashed; repo.saveProject(project); stageView.invalidate(); populateSplitTray("layers"); });
                crow.addView(styleBtn, lpMargin(0, 0, 5, 0));

                TextView colBtn = makeChip("Color", 0xFF1D2434, cn.color);
                colBtn.setOnClickListener(v -> {
                    int idx = 0; for (int k = 0; k < yCols.length; k++) if (yCols[k] == cn.color) idx = (k + 1) % yCols.length;
                    cn.color = yCols[idx]; repo.saveProject(project); stageView.invalidate(); populateSplitTray("layers");
                });
                crow.addView(colBtn, lpMargin(0, 0, 5, 0));

                ImageView cdel = makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                cdel.setOnClickListener(v -> { project.connections.remove(cn); repo.saveProject(project); stageView.invalidate(); populateSplitTray("layers"); });
                crow.addView(cdel, lpFixed(28, 26, 0, 0, 0, 0));
                body.addView(crow, lpRowMargin(0, 0, 0, 6));
            }
        }
    }

    private void buildProjectTray(LinearLayout body) {
        addTraySectionLabel(body, "BOARD TITLE");
        LinearLayout renRow = new LinearLayout(this);
        renRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText et = new EditText(this);
        et.setText(project.title); et.setTextColor(Color.WHITE); et.setTextSize(13.5f);
        et.setBackground(makeBg(0xFF181F2E, 0xFF2B354B, 8)); et.setPadding(d(10), d(8), d(10), d(8));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = d(8);
        TextView saveName = makeChip("Save", Color.WHITE, 0xFF07080B);
        saveName.setTypeface(KinePlotTheme.display(this));
        saveName.setOnClickListener(v -> { project.title = et.getText().toString().trim(); repo.saveProject(project); bindProjectToViews(); Toast.makeText(this, "Renamed!", Toast.LENGTH_SHORT).show(); });
        renRow.addView(et, etLp);
        renRow.addView(saveName);
        body.addView(renRow, lpRowMargin(0, 0, 0, 12));

        String[] ratios = {"16:9", "9:16", "1:1"};
        int curR = 0; for (int i = 0; i < 3; i++) if (ratios[i].equals(project.aspect)) curR = i;
        addChoiceRow(body, "Aspect", new String[]{"16:9 YouTube", "9:16 Shorts", "1:1 Square"}, curR, idx -> {
            project.aspect = ratios[idx]; repo.saveProject(project); bindProjectToViews();
        });

        addTraySectionLabel(body, "TIMELINE DURATION (" + Math.round(project.durationSec) + "s)");
        LinearLayout durRow = new LinearLayout(this);
        durRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int addS : new int[]{5, 15, 30, 60}) {
            TextView b = makeChip("+" + addS + "s", 0xFF182235, 0xFF81D4FA);
            b.setOnClickListener(v -> { project.durationSec += addS; repo.saveProject(project); timelineView.invalidate(); populateSplitTray("project"); });
            durRow.addView(b, lpMargin(0, 0, 6, 0));
        }
        body.addView(durRow);
    }

    private void buildExportTray(LinearLayout body) {
        togglePlayback(false);
        final int[] selRes = {AppSettings.getDefaultRes(this)};
        final int[] selFps = {AppSettings.getDefaultFps(this)};
        final int[] selBr = {18_000_000};
        final String[] selThermal = {AppSettings.getDefaultThermal(this)};

        // Emerald Hardware Engine Badge (matches Stitch Screen 19!)
        TextView engBadge = new TextView(this);
        engBadge.setText("⚡ Engine: Native MediaCodec H.264 MP4 (Zero-Copy HW 4K)");
        engBadge.setTextColor(0xFF4ADE80); engBadge.setTextSize(10.5f); engBadge.setTypeface(KinePlotTheme.mono(this));
        engBadge.setPadding(d(10), d(8), d(10), d(8));
        engBadge.setBackground(KinePlotTheme.roundBg(0x1E22C55E, 0x5522C55E, 10, dp));
        body.addView(engBadge, lpRowMargin(0, 0, 0, 7));

        TextView riskBadge = new TextView(this);
        Runnable updateRisk = () -> {
            int[] dims = project.getExportDimensions(selRes[0]);
            float estMB = (project.durationSec * selBr[0]) / 8f / (1024f * 1024f);
            riskBadge.setText(String.format(Locale.US, "%s MP4 · %d × %d (%s) · %d FPS · %.0fs · ~%.1f MB",
                    project.is3D ? "3D" : "2D", dims[0], dims[1], project.aspect, selFps[0], project.durationSec, estMB));
            riskBadge.setTextColor(KinePlotTheme.CYAN);
            riskBadge.setBackground(KinePlotTheme.roundBg(0xFF0A0F18, 0x334CC2FF, 9, dp));
        };
        riskBadge.setTextSize(10.5f); riskBadge.setTypeface(KinePlotTheme.mono(this));
        riskBadge.setPadding(d(10), d(7), d(10), d(7));
        updateRisk.run();
        body.addView(riskBadge, lpRowMargin(0, 0, 0, 10));

        addTraySectionLabel(body, "RESOLUTION");
        int resDef = selRes[0] == 720 ? 0 : (selRes[0] == 1440 ? 2 : (selRes[0] >= 2160 ? 3 : 1));
        body.addView(KinePlotTheme.makeSegmentedBar(this, new String[]{"720p", "1080p FHD", "1440p 2K", "4K UHD"},
                resDef, true, dp, (idx, l) -> { selRes[0] = idx == 0 ? 720 : (idx == 1 ? 1080 : (idx == 2 ? 1440 : 2160)); updateRisk.run(); }), lpRowMargin(0, 0, 0, 9));

        addTraySectionLabel(body, "FRAME RATE & BITRATE");
        int fpsDef = selFps[0] == 24 ? 0 : (selFps[0] == 60 ? 2 : 1);
        body.addView(KinePlotTheme.makeSegmentedBar(this, new String[]{"24 fps", "30 fps", "60 fps"},
                fpsDef, true, dp, (idx, l) -> { selFps[0] = idx == 0 ? 24 : (idx == 2 ? 60 : 30); updateRisk.run(); }), lpRowMargin(0, 0, 0, 7));

        body.addView(KinePlotTheme.makeSegmentedBar(this, new String[]{"8M", "12M", "18M", "30M", "50M"},
                2, false, dp, (idx, l) -> { int[] brs = {8_000_000, 12_000_000, 18_000_000, 30_000_000, 50_000_000}; selBr[0] = brs[idx]; updateRisk.run(); }), lpRowMargin(0, 0, 0, 9));

        addTraySectionLabel(body, "PHONE THERMAL & SMOOTHNESS PACING");
        int thDef = "cool".equals(selThermal[0]) ? 0 : ("fast".equals(selThermal[0]) ? 2 : 1);
        body.addView(KinePlotTheme.makeSegmentedBar(this, new String[]{"Cool (No Heat)", "Balanced", "Turbo"},
                thDef, true, dp, (idx, l) -> selThermal[0] = idx == 0 ? "cool" : (idx == 2 ? "fast" : "balanced")), lpRowMargin(0, 0, 0, 8));

        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100); pb.setProgress(0);
        body.addView(pb, lpRowMargin(0, 6, 0, 4));

        TextView statusTv = new TextView(this);
        statusTv.setText("Ready to render full timeline sequence to Downloads/KinePlot/");
        statusTv.setTextColor(0xFF9DA6B8); statusTv.setTextSize(11f); statusTv.setTypeface(KinePlotTheme.body(this));
        body.addView(statusTv, lpRowMargin(0, 0, 0, 10));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        NativeVideoExporter exporter = new NativeVideoExporter();

        TextView cancelBtn = makeChip("Cancel", 0xFF1A202D, Color.WHITE);
        cancelBtn.setPadding(d(14), d(10), d(14), d(10));
        cancelBtn.setOnClickListener(v -> { exporter.cancel(); closeSplitTray(); });

        TextView startBtn = makeChip("● Render & Save to Vault", KinePlotTheme.CRIMSON, Color.WHITE);
        startBtn.setTypeface(KinePlotTheme.display(this));
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setPadding(d(14), d(10), d(14), d(10));
        startBtn.setBackground(KinePlotTheme.roundBg(KinePlotTheme.CRIMSON, 0, 11, dp));
        startBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView shareBtn = makeChip("Share MP4", 0xFF1B3B2B, 0xFF4ADE80);
        shareBtn.setPadding(d(12), d(10), d(12), d(10));
        shareBtn.setVisibility(View.GONE);
        final Uri[] exportedUri = {null};

        shareBtn.setOnClickListener(v -> {
            if (exportedUri[0] != null) {
                Intent sh = new Intent(Intent.ACTION_SEND);
                sh.setType("video/mp4"); sh.putExtra(Intent.EXTRA_STREAM, exportedUri[0]);
                sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(sh, "Share KinePlot Video"));
            }
        });

        startBtn.setOnClickListener(v -> {
            startBtn.setEnabled(false); startBtn.setAlpha(0.55f);
            exporter.exportAsync(this, project, selRes[0], selFps[0], selBr[0], selThermal[0], new NativeVideoExporter.Callback() {
                @Override public void onProgress(int pct, String status) { runOnUiThread(() -> { pb.setProgress(pct); statusTv.setText(status); }); }
                @Override public void onComplete(Uri savedUri, String filename, long fileBytes) {
                    runOnUiThread(() -> {
                        exportedUri[0] = savedUri; pb.setProgress(100);
                        startBtn.setEnabled(true); startBtn.setAlpha(1f); shareBtn.setVisibility(View.VISIBLE);
                        Toast.makeText(StudioActivity.this, "Saved to Downloads/KinePlot/" + filename, Toast.LENGTH_LONG).show();
                    });
                }
                @Override public void onError(String message) {
                    runOnUiThread(() -> { statusTv.setText("⚠️ " + message); startBtn.setEnabled(true); startBtn.setAlpha(1f); });
                }
            });
        });
        btnRow.addView(cancelBtn, lpMargin(0, 0, 8, 0));
        btnRow.addView(startBtn);
        btnRow.addView(shareBtn, lpMargin(8, 0, 0, 0));
        body.addView(btnRow);
    }

    private void pickMedia(String mime, int reqCode) {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType(mime);
        startActivityForResult(it, reqCode);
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
        if (isPlaying && sfxEngine != null && sfxEngine.isEnabled() && project != null) {
            for (ProjectModel.BoardElement el : project.elements) {
                if (!el.visible) continue;
                if (currentTimeSec >= el.startSec && currentTimeSec < el.startSec + 0.14f && !playedSfxIds.contains(el.id)) {
                    playedSfxIds.add(el.id);
                    if ("stamp".equals(el.type)) sfxEngine.playAsync("slam");
                    else if ("radar".equals(el.type)) sfxEngine.playAsync("ping");
                    else if ("marker_circle".equals(el.type) || "highlighter".equals(el.type)) sfxEngine.playAsync("scribble");
                    else sfxEngine.playAsync("pop");
                }
            }
        }
    }

    private void togglePlayback(boolean play) {
        isPlaying = play;
        if (playBtn != null) {
            playBtn.setImageDrawable(VectorIcons.create(isPlaying ? "pause_glyph" : "play_glyph", 0xFF07080B, dp));
        }
        if (trayPlayBtn != null) {
            trayPlayBtn.setText(isPlaying ? "⏸ Pause" : "▶ Play");
        }
        lastFrameNs = 0L;
        if (isPlaying) { playedSfxIds.clear(); syncAudioPlayback(true); Choreographer.getInstance().postFrameCallback(playCallback); }
        else { syncAudioPlayback(false); Choreographer.getInstance().removeFrameCallback(playCallback); }
    }

    private void syncAudioPlayback(boolean shouldPlay) {
        if (!shouldPlay) { if (voPlayer != null && voPlayer.isPlaying()) try { voPlayer.pause(); } catch (Exception ignored) {} return; }
        ProjectModel.AudioClip clip = null;
        for (ProjectModel.AudioClip ac : project.audioClips) if (!ac.muted && ac.uri != null && !ac.uri.isEmpty()) { clip = ac; break; }
        if (clip == null) return;
        try {
            if (voPlayer == null || !clip.uri.equals(activeVoUri)) {
                releaseAudioPlayer();
                voPlayer = new MediaPlayer(); voPlayer.setDataSource(this, Uri.parse(clip.uri)); voPlayer.prepare();
                activeVoUri = clip.uri;
            }
            int seekMs = Math.max(0, Math.round((currentTimeSec - clip.startSec) * 1000f));
            if (seekMs < voPlayer.getDuration()) { voPlayer.seekTo(seekMs); voPlayer.start(); }
        } catch (Exception ignored) {}
    }

    private void releaseAudioPlayer() {
        if (voPlayer != null) { try { voPlayer.stop(); } catch (Exception ignored) {} try { voPlayer.release(); } catch (Exception ignored) {} voPlayer = null; activeVoUri = null; }
    }

    private void set3DMode(boolean is3D) {
        project.is3D = is3D;
        btn2D.setBackground(makeBg(!is3D ? 0xFF1F2B3E : 0x00000000, 0, 8)); btn2D.setTextColor(!is3D ? Color.WHITE : 0xFF8C97AC);
        btn3D.setBackground(makeBg(is3D ? 0xFF332612 : 0x00000000, 0, 8)); btn3D.setTextColor(is3D ? 0xFFE9A84C : 0xFF8C97AC);
        subtitleView.setText(String.format(Locale.US, "%s • %dp • %s", project.aspect, project.resolution, project.is3D ? "3D" : "2D"));
        stageView.invalidate();
    }

    private void setToolMode(String mode) {
        stageView.setToolMode(mode);
        TextView[] btns = {btnToolSelect, btnToolPan, btnToolYarn, btnToolOrbit};
        String[] keys = {"select", "pan", "yarn", "orbit"};
        for (int i = 0; i < btns.length; i++) {
            boolean active = keys[i].equals(mode);
            btns[i].setBackground(makeBg(active ? 0xFF2C3548 : 0x00000000, active ? 0xFF546E7A : 0, 7));
            btns[i].setTextColor(active ? Color.WHITE : 0xFFB0BACB);
        }
    }

    private void addElementKeyframeAtCurrent() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { Toast.makeText(this, "Select an element first", Toast.LENGTH_SHORT).show(); return; }
        sel.upsertKeyframe(currentTimeSec);
        pushUndoState(); repo.saveProject(project); timelineView.invalidate();
        Toast.makeText(this, String.format(Locale.US, "Element KF saved for %s at %.2fs", sel.title, currentTimeSec), Toast.LENGTH_SHORT).show();
    }

    private void splitSelectedClip() {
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
        timelineView.rebuildLanes(); timelineView.invalidate(); updateContextBar();
        Toast.makeText(this, "Split clip on same layer", Toast.LENGTH_SHORT).show();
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
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate(); updateContextBar();
    }

    private void deleteSelected() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) return;
        project.elements.remove(sel);
        project.connections.removeIf(c -> sel.id.equals(c.fromId) || sel.id.equals(c.toId));
        selectedId = null; pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(null); timelineView.setSelectedId(null);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate(); updateContextBar();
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

    private void addElementOfType(String type, String title, String mediaUri) {
        ProjectModel.BoardElement el = new ProjectModel.BoardElement();
        el.type = type; el.title = "stamp".equals(type) ? "CONFIDENTIAL" : title.toUpperCase(Locale.US);
        el.body = "Evidence note..."; el.x = stageView.getCameraState().posX; el.y = stageView.getCameraState().posY;
        el.startSec = currentTimeSec; el.endSec = Math.min(project.durationSec, currentTimeSec + 5f);
        if (el.endSec - el.startSec < 1f) { el.startSec = 0f; el.endSec = project.durationSec; }
        el.trackLaneId = "lane_" + System.currentTimeMillis(); el.layerOrder = project.elements.size(); el.mediaUri = mediaUri;
        if ("video".equals(type)) { el.width = 440; el.height = 250; }
        else if ("image".equals(type)) { el.width = 320; el.height = 240; }
        else if ("stamp".equals(type)) { el.width = 250; el.height = 84; el.rotation = -12f; el.inAnim = "slam"; }
        else if ("highlighter".equals(type)) { el.width = 260; el.height = 38; el.inAnim = "none"; }
        else if ("arrow".equals(type)) { el.width = 220; el.height = 60; el.inAnim = "none"; }
        project.elements.add(el); selectedId = el.id;
        pushUndoState(); repo.saveProject(project);
        stageView.setSelectedId(selectedId); timelineView.setSelectedId(selectedId);
        timelineView.rebuildLanes(); stageView.invalidate(); timelineView.invalidate(); updateContextBar();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        if (requestCode == REQ_PICK_IMAGE) { addElementOfType("image", "PHOTO", uri.toString()); closeSplitTray(); }
        else if (requestCode == REQ_PICK_VIDEO) { addElementOfType("video", "VIDEO CLIP", uri.toString()); closeSplitTray(); }
        else if (requestCode == REQ_PICK_AUDIO) {
            ProjectModel.AudioClip ac = new ProjectModel.AudioClip();
            ac.title = "Voiceover"; ac.uri = uri.toString(); ac.startSec = currentTimeSec;
            float dur = 10f;
            try {
                MediaMetadataRetriever mmr = new MediaMetadataRetriever(); mmr.setDataSource(this, uri);
                String ds = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (ds != null) dur = Math.max(1f, Long.parseLong(ds) / 1000f);
                mmr.release();
            } catch (Exception ignored) {}
            ac.endSec = currentTimeSec + dur;
            if (ac.endSec > project.durationSec) project.durationSec = ac.endSec;
            project.audioClips.add(ac);
            pushUndoState(); repo.saveProject(project); timelineView.invalidate(); closeSplitTray();
            Toast.makeText(this, String.format(Locale.US, "Audio track added (%.1fs)", dur), Toast.LENGTH_SHORT).show();
        }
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

    private void addTraySectionLabel(LinearLayout parent, String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt); tv.setTextColor(0xFF7B879D); tv.setTextSize(10f);
        tv.setTypeface(KinePlotTheme.mono(this));
        tv.setLetterSpacing(0.08f);
        tv.setPadding(0, d(2), 0, d(6));
        parent.addView(tv);
    }

    private View makeGridTile(String title, String sub, int accent, Runnable onClick) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(d(12), d(10), d(12), d(10));
        c.setBackground(makeBg(0xFF141820, accent, 12));
        TextView t = new TextView(this);
        t.setText(title); t.setTextColor(Color.WHITE); t.setTextSize(12.5f); t.setTypeface(Typeface.DEFAULT_BOLD); t.setSingleLine(true);
        TextView s = new TextView(this);
        s.setText(sub); s.setTextColor(0xFF9AA5B8); s.setTextSize(10f); s.setSingleLine(true);
        c.addView(t); c.addView(s);
        c.setOnClickListener(v -> onClick.run());
        return c;
    }

    private interface IntConsumer { void accept(int v); }

    private void addSlider(LinearLayout parent, String label, int min, int max, int cur, IntConsumer onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(d(8), d(5), d(8), d(5));
        row.setBackground(KinePlotTheme.roundBg(0xFF11141C, 0x12FFFFFF, 10, dp));
        TextView lbl = new TextView(this);
        lbl.setText(label); lbl.setTextColor(0xFF9DA6B8); lbl.setTextSize(10.5f);
        lbl.setTypeface(KinePlotTheme.bodyBold(this));
        lbl.setLayoutParams(new LinearLayout.LayoutParams(d(66), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(lbl);
        SeekBar sb = KinePlotTheme.makeCyanSeekBar(this, max - min, Math.max(0, Math.min(max - min, cur - min)), dp);
        sb.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(sb);
        TextView val = new TextView(this);
        val.setText(String.valueOf(cur)); val.setTextColor(KinePlotTheme.CYAN); val.setTextSize(10f);
        val.setTypeface(KinePlotTheme.mono(this)); val.setGravity(Gravity.CENTER);
        val.setPadding(d(5), d(2), d(5), d(2));
        val.setBackground(KinePlotTheme.roundBg(0x184CC2FF, 0, 5, dp));
        val.setLayoutParams(new LinearLayout.LayoutParams(d(46), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(val);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) { int v = min + p; val.setText(String.valueOf(v)); if (fromUser) onChange.accept(v); }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { repo.saveProject(project); }
        });
        parent.addView(row, lpRowMargin(0, 0, 0, 6));
    }

    private void addChoiceRow(LinearLayout parent, String label, String[] opts, int defIdx, IntConsumer onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, d(4), 0, d(4));
        TextView lbl = new TextView(this);
        lbl.setText(label); lbl.setTextColor(0xFFB0BACB); lbl.setTextSize(11.5f);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(d(68), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(lbl);
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout pillRow = new LinearLayout(this);
        pillRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] pills = new TextView[opts.length];
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            pills[i] = makeChip(opts[i], i == defIdx ? 0xFF1E3A5F : 0xFF141820, i == defIdx ? Color.WHITE : 0xFF9AA5B8);
            pills[i].setOnClickListener(v -> {
                for (int j = 0; j < pills.length; j++) {
                    pills[j].setBackground(makeBg(j == idx ? 0xFF1E3A5F : 0xFF141820, 0x1EFFFFFF, 8));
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

    private View makeNavTab(int idx, String iconName, String label, Runnable onClick) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER);
        col.setPadding(d(3), d(5), d(3), d(5));
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, 0xFF9DA6B8, dp));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setLayoutParams(new LinearLayout.LayoutParams(d(19), d(19)));
        TextView lb = new TextView(this);
        lb.setText(label); lb.setTextColor(0xFF7B859A); lb.setTextSize(9.5f); lb.setGravity(Gravity.CENTER);
        lb.setTypeface(KinePlotTheme.bodyBold(this));
        lb.setPadding(0, d(3), 0, 0);
        navIcons[idx] = ic; navLabels[idx] = lb; navCells[idx] = col;
        col.addView(ic); col.addView(lb);
        col.setOnClickListener(v -> onClick.run());
        return col;
    }

    private ImageView makeVecIconBtn(String iconName, int bg, int fg, int wDp, int hDp) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, fg, dp));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(d(6), d(5), d(6), d(5));
        iv.setBackground(KinePlotTheme.rippleBg(bg, 0x1CFFFFFF, 8, dp));
        iv.setLayoutParams(new LinearLayout.LayoutParams(d(wDp), d(hDp)));
        return iv;
    }

    private TextView makeChip(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(fg); tv.setTextSize(10.5f);
        tv.setTypeface(KinePlotTheme.bodyBold(this));
        tv.setPadding(d(9), d(5), d(9), d(5));
        tv.setBackground(bg == 0 ? null : KinePlotTheme.rippleBg(bg, 0x1CFFFFFF, 8, dp));
        return tv;
    }

    private GradientDrawable makeBg(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill); gd.setCornerRadius(radiusDp * dp);
        if (stroke != 0) gd.setStroke(Math.max(1, d(1)), stroke);
        return gd;
    }

    private LinearLayout.LayoutParams lpFixed(int wDp, int hDp, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(d(wDp), d(hDp));
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }

    private LinearLayout.LayoutParams lpMargin(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }

    private LinearLayout.LayoutParams lpRowMargin(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }

    private LinearLayout.LayoutParams lpGrid(int l, int r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(d(l), 0, d(r), 0);
        return lp;
    }

    private int d(int v) { return Math.round(v * dp); }
}
