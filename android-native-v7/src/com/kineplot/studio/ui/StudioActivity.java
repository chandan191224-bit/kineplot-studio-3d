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
import android.widget.SeekBar;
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
 * 100% Pure Native Android KinePlot Studio 3D Editor (v7.2.0 — Complete Web App Parity):
 * - Floating Cinema HUD + Live 60fps 3D Stage (all 5 aspect ratios, 31 surfaces, 20 3D meshes)
 * - Broadcast Transport + Multi-Track Timeline (Zoom/Fit, Colored Markers, VO + Music lanes)
 * - Dual Synchronized Audio Players (Voiceover + Music with live Auto-Ducking)
 * - Full In-Place Split-Deck Trays via StudioTraysHelper + SAF .kineplot.json Backup/Import
 */
public class StudioActivity extends Activity {

    static final int REQ_PICK_IMAGE = 201;
    static final int REQ_PICK_VIDEO = 202;
    static final int REQ_PICK_AUDIO = 203;
    static final int REQ_PICK_MUSIC = 204;
    static final int REQ_SAVE_JSON  = 205;
    static final int REQ_LOAD_JSON  = 206;

    ProjectRepository repo;
    ProjectModel.Project project;
    float dp;

    StageView stageView;
    TimelineView timelineView;
    private MediaPlayer voPlayer, musicPlayer;
    private String activeVoUri = null, activeMusicUri = null;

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

    private TextView titleView, subtitleView, timecodeView, trayPlayBtn;
    private ImageView playBtn;
    private TextView btn2D, btn3D, btnCamView, btn2DLock, btnGuides, btnAutoKf;
    private TextView btnToolSelect, btnToolPan, btnToolYarn, btnToolOrbit;
    private ImageView btnLoop, btnSnap;

    private HorizontalScrollView contextBarScroll;
    private TextView ctxNamePill;

    float currentTimeSec = 0f;
    private boolean isPlaying = false;
    private boolean loopEnabled = true;
    boolean autoKfEnabled = true;
    private boolean snapEnabled = true;
    private boolean camViewMode = true;
    private boolean lock2D = false;
    private boolean showGuides = false;
    String selectedId = null;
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
        sfxEngine.setVolume(project.sfxVolume);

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
        releaseAudioPlayers();
        if (stageView != null) stageView.releaseCaches();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (activeTrayKey != null) { closeSplitTray(); return; }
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
        titleView.setTextColor(Color.WHITE); titleView.setTextSize(14f);
        titleView.setSingleLine(true); titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setTypeface(KinePlotTheme.display(this));
        titleCol.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextColor(0xFF8A95AA); subtitleView.setTextSize(9.5f);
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
        dimToggle.addView(btn2D); dimToggle.addView(btn3D);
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
        exportBtn.setOnClickListener(v -> openSplitTray("export", "fx", "Export Master Video & PNG"));
        topBar.addView(exportBtn);
        root.addView(topBar);

        // 2. FLOATING TOOL CAPSULES (Inside Stage Top Margin!)
        HorizontalScrollView toolScroll = new HorizontalScrollView(this);
        toolScroll.setHorizontalScrollBarEnabled(false);
        toolScroll.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout toolRow = new LinearLayout(this);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        toolRow.setPadding(d(8), d(4), d(8), d(4));

        LinearLayout grp1 = new LinearLayout(this);
        grp1.setOrientation(LinearLayout.HORIZONTAL);
        grp1.setPadding(d(3), d(3), d(3), d(3));
        grp1.setBackground(KinePlotTheme.roundBg(0xD40A0C12, 0x22FFFFFF, 10, dp));

        btnCamView = makeChip("Cam View", 0xFF17273C, KinePlotTheme.CYAN);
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
            Toast.makeText(this, multiSelectMode ? "Multi-Select ON: tap elements then Align/Group" : "Multi-Select OFF", Toast.LENGTH_SHORT).show();
        });
        grp1.addView(btnMulti);
        toolRow.addView(grp1, lpMargin(0, 0, 8, 0));

        LinearLayout grp2 = new LinearLayout(this);
        grp2.setOrientation(LinearLayout.HORIZONTAL);
        grp2.setPadding(d(3), d(3), d(3), d(3));
        grp2.setBackground(KinePlotTheme.roundBg(0xD40A0C12, 0x22FFFFFF, 10, dp));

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

        // 3. LIVE 60FPS 3D STAGE WITH FLOATING CINEMA HUD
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
                if (autoKfEnabled) { project.upsertCameraKeyframe(currentTimeSec, cam, activeCamEase); timelineView.invalidate(); }
            }
            @Override public void onYarnConnected(ProjectModel.BoardElement from, ProjectModel.BoardElement to) {
                ProjectModel.YarnConnection c = new ProjectModel.YarnConnection();
                c.fromId = from.id; c.toId = to.id; c.label = "LINK"; c.color = 0xFFE53935; c.style = "yarn";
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
            float targetRatio = project.getAspectFloat();
            int tw = pw, th = Math.round(pw / targetRatio);
            if (th > ph) { th = ph; tw = Math.round(ph * targetRatio); }
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) stageView.getLayoutParams();
            if (lp.width != tw || lp.height != th) {
                lp.width = tw; lp.height = th; lp.gravity = Gravity.CENTER;
                stageView.setLayoutParams(lp);
            }
        });

        FrameLayout.LayoutParams topHudLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topHudLp.gravity = Gravity.TOP; topHudLp.topMargin = d(4);
        stageWrap.addView(toolScroll, topHudLp);

        // Floating Bottom HUD Stack (Contextual Selection Bar + Keyframe/Cam Quick Pill Row)
        LinearLayout bottomHudCol = new LinearLayout(this);
        bottomHudCol.setOrientation(LinearLayout.VERTICAL);

        contextBarScroll = new HorizontalScrollView(this);
        contextBarScroll.setHorizontalScrollBarEnabled(false);
        contextBarScroll.setVisibility(View.GONE);
        LinearLayout ctxBar = new LinearLayout(this);
        ctxBar.setOrientation(LinearLayout.HORIZONTAL); ctxBar.setPadding(d(8), d(2), d(8), d(4));
        LinearLayout ctxPillGroup = new LinearLayout(this);
        ctxPillGroup.setOrientation(LinearLayout.HORIZONTAL); ctxPillGroup.setPadding(d(6), d(4), d(6), d(4));
        ctxPillGroup.setBackground(KinePlotTheme.roundBg(0xE80C0E14, 0x554CC2FF, 12, dp));

        ctxNamePill = makeChip("ELEMENT", 0xFF142A3E, KinePlotTheme.CYAN);
        ctxNamePill.setTypeface(KinePlotTheme.mono(this));
        ctxPillGroup.addView(ctxNamePill, lpMargin(0, 0, 5, 0));
        TextView ctxQuick = makeChip("Inspect", 0xFF182436, Color.WHITE);
        ctxQuick.setOnClickListener(v -> openSplitTray("edit", "edit", "Element Studio"));
        ctxPillGroup.addView(ctxQuick, lpMargin(0, 0, 5, 0));
        TextView ctxDial = makeChip("3D Dial", 0xFF182436, Color.WHITE);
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

        TextView addCamKf = makeChip("◆ Cam", 0xD8112233, KinePlotTheme.CYAN);
        addCamKf.setOnClickListener(v -> {
            project.upsertCameraKeyframe(currentTimeSec, stageView.getCameraState(), activeCamEase);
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
        camQuickBtn.setOnClickListener(v -> openSplitTray("camera", "camera", "Camera & Choreograph"));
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

        // 4. LOWER SPLIT-DECK HOST (Timeline Deck vs In-Place Tool Trays)
        FrameLayout lowerDeckHost = new FrameLayout(this);
        lowerDeckHost.setBackgroundColor(0xFF0D0F14);

        // --- A. TIMELINE DECK ---
        timelineDeckContainer = new LinearLayout(this);
        timelineDeckContainer.setOrientation(LinearLayout.VERTICAL);

        View tlTopDiv = new View(this); tlTopDiv.setBackgroundColor(0x1CFFFFFF);
        timelineDeckContainer.addView(tlTopDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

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
            mk.timeSec = currentTimeSec;
            mk.color = MARKER_PALETTE[project.markers.size() % MARKER_PALETTE.length];
            project.markers.add(mk);
            repo.saveProject(project); timelineView.invalidate();
            Toast.makeText(this, String.format(Locale.US, "Marker added at %.2fs", currentTimeSec), Toast.LENGTH_SHORT).show();
        });
        transRow.addView(markerBtn, lpFixed(31, 28, 0, 0, 0, 0));
        timelineDeckContainer.addView(transRow);

        // Full Edit Action Ribbon (Split, Cut, Copy, Paste, Group, Ungroup, Layer, Zoom +/-/Fit, Markers, +VO, +Music, Delete)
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
            if (multiSelectedIds.size() < 2) { Toast.makeText(this, "Turn on Multi & tap 2+ elements to Group", Toast.LENGTH_SHORT).show(); return; }
            String gid = "grp_" + System.currentTimeMillis();
            for (ProjectModel.BoardElement e : project.elements) if (multiSelectedIds.contains(e.id)) e.groupId = gid;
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
            } else Toast.makeText(this, "Selected element is not in a group", Toast.LENGTH_SHORT).show();
        });
        ribRow.addView(ungrpBtn, lpMargin(0, 0, 6, 0));

        ImageView layerUpBtn = makeVecIconBtn("layer_up", 0xFF162235, KinePlotTheme.CYAN, 34, 28);
        layerUpBtn.setOnClickListener(v -> timelineView.shiftSelectedLayer(-1));
        ribRow.addView(layerUpBtn, lpFixed(34, 28, 0, 0, 5, 0));

        ImageView layerDownBtn = makeVecIconBtn("layer_down", 0xFF162235, KinePlotTheme.CYAN, 34, 28);
        layerDownBtn.setOnClickListener(v -> timelineView.shiftSelectedLayer(1));
        ribRow.addView(layerDownBtn, lpFixed(34, 28, 0, 0, 6, 0));

        TextView zIn = makeChip("Z+", 0xFF141820, 0xFF9DA6B8); zIn.setOnClickListener(v -> timelineView.zoomIn());
        TextView zOut = makeChip("Z−", 0xFF141820, 0xFF9DA6B8); zOut.setOnClickListener(v -> timelineView.zoomOut());
        TextView zFit = makeChip("Fit", 0xFF141820, 0xFF9DA6B8); zFit.setOnClickListener(v -> timelineView.zoomFit());
        ribRow.addView(zIn, lpMargin(0, 0, 4, 0)); ribRow.addView(zOut, lpMargin(0, 0, 4, 0)); ribRow.addView(zFit, lpMargin(0, 0, 6, 0));

        TextView prevMk = makeChip("◀◆", 0xFF141820, 0xFFFBBF24); prevMk.setOnClickListener(v -> jumpMarker(-1));
        TextView nextMk = makeChip("◆▶", 0xFF141820, 0xFFFBBF24); nextMk.setOnClickListener(v -> jumpMarker(1));
        ribRow.addView(prevMk, lpMargin(0, 0, 4, 0)); ribRow.addView(nextMk, lpMargin(0, 0, 6, 0));

        TextView addVoB = makeChip("+VO", 0xFF123528, 0xFF4ADE80); addVoB.setOnClickListener(v -> pickMedia("audio/*", REQ_PICK_AUDIO));
        TextView addMusB = makeChip("+Music", 0xFF2D1B4E, 0xFFC084FC); addMusB.setOnClickListener(v -> pickMedia("audio/*", REQ_PICK_MUSIC));
        ribRow.addView(addVoB, lpMargin(0, 0, 4, 0)); ribRow.addView(addMusB, lpMargin(0, 0, 6, 0));

        ImageView delBtn = makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 34, 28);
        delBtn.setOnClickListener(v -> deleteSelected());
        ribRow.addView(delBtn, lpFixed(34, 28, 0, 0, 0, 0));

        ribScroll.addView(ribRow);
        timelineDeckContainer.addView(ribScroll);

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

        // --- B. IN-PLACE SPLIT-DECK TRAY ---
        splitTrayContainer = new LinearLayout(this);
        splitTrayContainer.setOrientation(LinearLayout.VERTICAL);
        splitTrayContainer.setBackgroundColor(0xFF0D0F14);
        splitTrayContainer.setVisibility(View.GONE);

        LinearLayout grabWrap = new LinearLayout(this); grabWrap.setGravity(Gravity.CENTER); grabWrap.setPadding(0, d(6), 0, d(4));
        View grabPill = new View(this); grabPill.setBackground(makeBg(0x38FFFFFF, 0, 99));
        grabWrap.addView(grabPill, lpFixed(36, 4, 0, 0, 0, 0));
        splitTrayContainer.addView(grabWrap);

        LinearLayout trayHdr = new LinearLayout(this);
        trayHdr.setOrientation(LinearLayout.HORIZONTAL); trayHdr.setGravity(Gravity.CENTER_VERTICAL);
        trayHdr.setPadding(d(12), d(2), d(12), d(8));

        splitTrayIcon = new ImageView(this);
        splitTrayIcon.setScaleType(ImageView.ScaleType.FIT_CENTER); splitTrayIcon.setPadding(d(5), d(5), d(5), d(5));
        splitTrayIcon.setBackground(makeBg(0xFF132638, 0xFF28557A, 7));
        trayHdr.addView(splitTrayIcon, lpFixed(26, 26, 0, 0, 8, 0));

        splitTrayTitle = new TextView(this);
        splitTrayTitle.setTextColor(Color.WHITE); splitTrayTitle.setTextSize(14f);
        splitTrayTitle.setTypeface(KinePlotTheme.display(this));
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

        View trayDivider = new View(this); trayDivider.setBackgroundColor(0x16FFFFFF);
        splitTrayContainer.addView(trayDivider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        ScrollView trayScroll = new ScrollView(this);
        splitTrayBody = new LinearLayout(this);
        splitTrayBody.setOrientation(LinearLayout.VERTICAL);
        splitTrayBody.setPadding(d(12), d(10), d(12), d(16));
        trayScroll.addView(splitTrayBody);
        splitTrayContainer.addView(trayScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        lowerDeckHost.addView(splitTrayContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(lowerDeckHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.08f));

        // 5. BOTTOM NAVIGATION DOCK
        View botDiv = new View(this); botDiv.setBackgroundColor(0x1CFFFFFF);
        root.addView(botDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1)));

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(0xFF0D0F14);
        bottomBar.setPadding(d(4), d(6), d(4), d(8));

        String[] navTitles = {"Add", "Edit", "Board FX", "Camera", "Layers", "Project"};
        String[] trayHeaders = {"Add Studio Assets", "Element Inspector", "Board FX & Audio", "Camera & Choreograph", "Layers & Connectors", "Project & Templates"};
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

    void openSplitTray(String key, String iconName, String title) {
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

    void closeSplitTray() {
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
            if (navCells[i] != null) navCells[i].setBackground(act ? KinePlotTheme.roundBg(0x1C4CC2FF, 0x384CC2FF, 11, dp) : null);
        }
    }

    void populateSplitTray(String key) {
        splitTrayBody.removeAllViews();
        switch (key) {
            case "add": StudioTraysHelper.buildAddTray(this, splitTrayBody); break;
            case "edit": StudioTraysHelper.buildEditTray(this, splitTrayBody); break;
            case "dial": buildDialTray(splitTrayBody); break;
            case "fx": StudioTraysHelper.buildBoardFxTray(this, splitTrayBody); break;
            case "camera": StudioTraysHelper.buildCameraTray(this, splitTrayBody); break;
            case "layers": StudioTraysHelper.buildLayersTray(this, splitTrayBody); break;
            case "project": StudioTraysHelper.buildProjectTray(this, splitTrayBody); break;
            case "export": StudioTraysHelper.buildExportTray(this, splitTrayBody); break;
        }
    }

    private void buildDialTray(LinearLayout body) {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { closeSplitTray(); return; }
        splitTrayTitle.setText("3D Dial • " + sel.title);
        addSlider(body, "Spin Z°", -180, 180, Math.round(sel.rotation), v -> { sel.rotation = v; stageView.invalidate(); });
        addSlider(body, "Tilt X°", -65, 65, Math.round(sel.tiltX), v -> { sel.tiltX = v; stageView.invalidate(); });
        addSlider(body, "Tilt Y°", -65, 65, Math.round(sel.tiltY), v -> { sel.tiltY = v; stageView.invalidate(); });
        addSlider(body, "Depth Z", -400, 500, Math.round(sel.z), v -> { sel.z = v; stageView.invalidate(); });
        addSlider(body, "Scale %", 20, 300, Math.round(sel.scale * 100), v -> { sel.scale = v / 100f; stageView.invalidate(); });
        addSlider(body, "Opacity%", 10, 100, Math.round(sel.opacity * 100), v -> { sel.opacity = v / 100f; stageView.invalidate(); });
    }

    // --- MULTI-SELECT / GROUP OPERATIONS (Align 6-Way, Distribute, Stagger, Sync Ends) ---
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
        for (ProjectModel.BoardElement e : targets) {
            minX = Math.min(minX, e.x); maxX = Math.max(maxX, e.x);
            minY = Math.min(minY, e.y); maxY = Math.max(maxY, e.y);
        }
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
        for (int i = 0; i < sorted.size(); i++) {
            if (horizontal) sorted.get(i).x = first + step * i; else sorted.get(i).y = first + step * i;
        }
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
        Toast.makeText(this, "Staggered " + targets.size() + " items", Toast.LENGTH_SHORT).show();
    }

    void syncTargetEnds(List<ProjectModel.BoardElement> targets) {
        if (targets.size() < 2) return;
        float maxEnd = 0f;
        for (ProjectModel.BoardElement e : targets) maxEnd = Math.max(maxEnd, e.endSec);
        for (ProjectModel.BoardElement e : targets) e.endSec = maxEnd;
        pushUndoState(); repo.saveProject(project); timelineView.invalidate();
        Toast.makeText(this, "Synced end times to " + String.format(Locale.US, "%.1fs", maxEnd), Toast.LENGTH_SHORT).show();
    }

    void jumpElementKeyframe(ProjectModel.BoardElement el, int dir) {
        if (el == null || el.keyframes.isEmpty()) return;
        Collections.sort(el.keyframes, Comparator.comparingDouble(k -> k.timeSec));
        if (dir > 0) {
            for (ProjectModel.ElementKeyframe k : el.keyframes) if (k.timeSec > currentTimeSec + 0.08f) { currentTimeSec = k.timeSec; updateTimeUi(); return; }
        } else {
            for (int i = el.keyframes.size() - 1; i >= 0; i--) if (el.keyframes.get(i).timeSec < currentTimeSec - 0.08f) { currentTimeSec = el.keyframes.get(i).timeSec; updateTimeUi(); return; }
        }
    }

    private void jumpMarker(int dir) {
        if (project.markers.isEmpty()) { Toast.makeText(this, "No timeline markers yet", Toast.LENGTH_SHORT).show(); return; }
        Collections.sort(project.markers, Comparator.comparingDouble(m -> m.timeSec));
        if (dir > 0) {
            for (ProjectModel.TimelineMarker m : project.markers) if (m.timeSec > currentTimeSec + 0.08f) { currentTimeSec = m.timeSec; updateTimeUi(); return; }
            currentTimeSec = project.markers.get(0).timeSec; updateTimeUi();
        } else {
            for (int i = project.markers.size() - 1; i >= 0; i--) if (project.markers.get(i).timeSec < currentTimeSec - 0.08f) { currentTimeSec = project.markers.get(i).timeSec; updateTimeUi(); return; }
            currentTimeSec = project.markers.get(project.markers.size() - 1).timeSec; updateTimeUi();
        }
    }

    // --- SAF PROJECT JSON EXPORT / IMPORT ---
    void exportProjectJsonFile() {
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/json");
        it.putExtra(Intent.EXTRA_TITLE, project.title.replaceAll("[^A-Za-z0-9._-]", "_") + ".kineplot.json");
        startActivityForResult(it, REQ_SAVE_JSON);
    }

    void importProjectJsonFile() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("*/*");
        startActivityForResult(it, REQ_LOAD_JSON);
    }

    void pickMedia(String mime, int reqCode) {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType(mime);
        startActivityForResult(it, reqCode);
    }

    void updateContextBar() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel != null) {
            ctxNamePill.setText(sel.title.length() > 14 ? sel.title.substring(0, 14) + "…" : sel.title);
            contextBarScroll.setVisibility(View.VISIBLE);
        } else {
            contextBarScroll.setVisibility(View.GONE);
        }
    }

    void bindProjectToViews() {
        titleView.setText(project.title);
        subtitleView.setText(String.format(Locale.US, "%s • %dp • %s", project.aspect, project.resolution, project.is3D ? "3D" : "2D"));
        set3DMode(project.is3D);
        stageView.setProject(project);
        timelineView.setProject(project);
        updateContextBar();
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
                        else if ("marker_circle".equals(el.type) || "highlighter".equals(el.type)) sfxEngine.playAsync("scribble");
                        else if ("text".equals(el.type)) sfxEngine.playAsync("type");
                        else sfxEngine.playAsync("pop");
                    }
                }
            }
        }
    }

    void togglePlayback(boolean play) {
        isPlaying = play;
        if (playBtn != null) playBtn.setImageDrawable(VectorIcons.create(isPlaying ? "pause_glyph" : "play_glyph", 0xFF07080B, dp));
        if (trayPlayBtn != null) trayPlayBtn.setText(isPlaying ? "⏸ Pause" : "▶ Play");
        lastFrameNs = 0L;
        if (isPlaying) { playedSfxIds.clear(); syncAudioPlayback(true); Choreographer.getInstance().postFrameCallback(playCallback); }
        else { syncAudioPlayback(false); Choreographer.getInstance().removeFrameCallback(playCallback); }
    }

    private void syncAudioPlayback(boolean shouldPlay) {
        if (!shouldPlay) {
            if (voPlayer != null && voPlayer.isPlaying()) try { voPlayer.pause(); } catch (Exception ignored) {}
            if (musicPlayer != null && musicPlayer.isPlaying()) try { musicPlayer.pause(); } catch (Exception ignored) {}
            return;
        }
        ProjectModel.AudioClip vo = null, mus = null;
        for (ProjectModel.AudioClip ac : project.audioClips) {
            if (ac.muted || ac.uri == null || ac.uri.isEmpty()) continue;
            if ("music".equals(ac.trackType)) { if (mus == null) mus = ac; }
            else { if (vo == null) vo = ac; }
        }
        if (vo != null) {
            try {
                if (voPlayer == null || !vo.uri.equals(activeVoUri)) {
                    if (voPlayer != null) { try { voPlayer.release(); } catch (Exception ignored) {} }
                    voPlayer = new MediaPlayer(); voPlayer.setDataSource(this, Uri.parse(vo.uri)); voPlayer.prepare();
                    activeVoUri = vo.uri;
                }
                int seekMs = Math.max(0, Math.round((currentTimeSec - vo.startSec + vo.sourceOffset) * 1000f));
                if (seekMs < voPlayer.getDuration()) { voPlayer.setVolume(vo.volume, vo.volume); voPlayer.seekTo(seekMs); voPlayer.start(); }
            } catch (Exception ignored) {}
        }
        if (mus != null) {
            try {
                if (musicPlayer == null || !mus.uri.equals(activeMusicUri)) {
                    if (musicPlayer != null) { try { musicPlayer.release(); } catch (Exception ignored) {} }
                    musicPlayer = new MediaPlayer(); musicPlayer.setDataSource(this, Uri.parse(mus.uri)); musicPlayer.prepare();
                    activeMusicUri = mus.uri;
                }
                musicPlayer.setLooping(mus.loop);
                int dur = Math.max(1, musicPlayer.getDuration());
                int seekMs = Math.max(0, Math.round((currentTimeSec - mus.startSec + mus.sourceOffset) * 1000f)) % dur;
                musicPlayer.seekTo(seekMs); musicPlayer.start();
                updateAudioDuckingEnvelopes();
            } catch (Exception ignored) {}
        }
    }

    private void updateAudioDuckingEnvelopes() {
        if (musicPlayer == null || !musicPlayer.isPlaying()) return;
        boolean voSpeaking = false;
        ProjectModel.AudioClip mus = null;
        for (ProjectModel.AudioClip ac : project.audioClips) {
            if (ac.muted) continue;
            if ("music".equals(ac.trackType) && mus == null) mus = ac;
            else if (!"music".equals(ac.trackType) && currentTimeSec >= ac.startSec && currentTimeSec <= ac.endSec) voSpeaking = true;
        }
        if (mus != null) {
            float v = Math.max(0f, Math.min(1f, mus.volume));
            if (mus.autoDuck && voSpeaking) v *= Math.max(0.12f, 1f - mus.duckAmount);
            try { musicPlayer.setVolume(v, v); } catch (Exception ignored) {}
        }
    }

    private void releaseAudioPlayers() {
        if (voPlayer != null) { try { voPlayer.stop(); } catch (Exception ignored) {} try { voPlayer.release(); } catch (Exception ignored) {} voPlayer = null; activeVoUri = null; }
        if (musicPlayer != null) { try { musicPlayer.stop(); } catch (Exception ignored) {} try { musicPlayer.release(); } catch (Exception ignored) {} musicPlayer = null; activeMusicUri = null; }
    }

    private void set3DMode(boolean is3D) {
        project.is3D = is3D;
        btn2D.setBackground(makeBg(!is3D ? 0xFF1F2B3E : 0x00000000, 0, 8)); btn2D.setTextColor(!is3D ? Color.WHITE : 0xFF8C97AC);
        btn3D.setBackground(makeBg(is3D ? 0xFF332612 : 0x00000000, 0, 8)); btn3D.setTextColor(is3D ? 0xFFE9A84C : 0xFF8C97AC);
        subtitleView.setText(String.format(Locale.US, "%s • %dp • %s", project.aspect, project.resolution, project.is3D ? "3D" : "2D"));
        stageView.invalidate();
    }

    void setToolMode(String mode) {
        stageView.setToolMode(mode);
        TextView[] btns = {btnToolSelect, btnToolPan, btnToolYarn, btnToolOrbit};
        String[] keys = {"select", "pan", "yarn", "orbit"};
        for (int i = 0; i < btns.length; i++) {
            boolean active = keys[i].equals(mode);
            btns[i].setBackground(makeBg(active ? 0xFF2C3548 : 0x00000000, active ? 0xFF546E7A : 0, 7));
            btns[i].setTextColor(active ? Color.WHITE : 0xFFB0BACB);
        }
    }

    void addElementKeyframeAtCurrent() {
        ProjectModel.BoardElement sel = findSelected();
        if (sel == null) { Toast.makeText(this, "Select an element first", Toast.LENGTH_SHORT).show(); return; }
        sel.upsertKeyframe(currentTimeSec, activeCamEase);
        pushUndoState(); repo.saveProject(project); timelineView.invalidate(); stageView.invalidate();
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

    void deleteSelected() {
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
        if (autoKfEnabled) project.upsertCameraKeyframe(currentTimeSec, cam, activeCamEase);
        timelineView.invalidate();
    }

    void addElementOfType(String type, String title, String mediaUri) {
        ProjectModel.BoardElement el = new ProjectModel.BoardElement();
        el.type = type; el.title = "stamp".equals(type) ? "CONFIDENTIAL" : title.toUpperCase(Locale.US);
        el.body = "Evidence detail..."; el.x = stageView.getCameraState().posX; el.y = stageView.getCameraState().posY;
        el.startSec = currentTimeSec; el.endSec = Math.min(project.durationSec, currentTimeSec + 5f);
        if (el.endSec - el.startSec < 1f) { el.startSec = 0f; el.endSec = project.durationSec; }
        el.trackLaneId = "lane_" + System.currentTimeMillis(); el.layerOrder = project.elements.size(); el.mediaUri = mediaUri;
        if ("video".equals(type)) { el.width = 440; el.height = 250; }
        else if ("image".equals(type)) { el.width = 320; el.height = 240; el.pinStyle = "none"; }
        else if ("suspect".equals(type)) { el.width = 255; el.height = 295; el.badgeText = "SUSPECT // ACTIVE"; }
        else if ("shape3d".equals(type)) { el.width = 220; el.height = 220; el.accentColor = 0xFF4CC2FF; el.shape3dType = "cube"; el.shape3dStyle = "solidWire"; }
        else if ("text".equals(type)) { el.width = 420; el.height = 96; el.textAnim = "typewriter"; el.textPreset = "netflix"; }
        else if ("stamp".equals(type)) { el.width = 250; el.height = 84; el.rotation = -12f; el.inAnim = "slam"; }
        else if ("highlighter".equals(type)) { el.width = 260; el.height = 38; el.inAnim = "none"; }
        else if ("connector".equals(type) || "arrow".equals(type)) { el.width = 240; el.height = 60; el.inAnim = "none"; el.connectorStyle = "arrow"; }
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
        if (requestCode == REQ_SAVE_JSON) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) { os.write(project.toJson().toString(2).getBytes(StandardCharsets.UTF_8)); Toast.makeText(this, "Exported .kineplot.json!", Toast.LENGTH_LONG).show(); }
            } catch (Exception e) { Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            return;
        }
        if (requestCode == REQ_LOAD_JSON) {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
                    ProjectModel.Project loaded = ProjectModel.Project.fromJson(new JSONObject(bos.toString("UTF-8")));
                    project = loaded; repo.saveProject(project); pushUndoState(); bindProjectToViews(); closeSplitTray();
                    Toast.makeText(this, "Loaded project: " + project.title, Toast.LENGTH_LONG).show();
                }
            } catch (Exception e) { Toast.makeText(this, "Load failed: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            return;
        }
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        if (requestCode == REQ_PICK_IMAGE) { addElementOfType("image", "PHOTO", uri.toString()); closeSplitTray(); }
        else if (requestCode == REQ_PICK_VIDEO) { addElementOfType("video", "VIDEO CLIP", uri.toString()); closeSplitTray(); }
        else if (requestCode == REQ_PICK_AUDIO || requestCode == REQ_PICK_MUSIC) {
            boolean isMus = (requestCode == REQ_PICK_MUSIC);
            ProjectModel.AudioClip ac = new ProjectModel.AudioClip();
            ac.trackType = isMus ? "music" : "vo";
            ac.title = isMus ? "Music Track" : "Voiceover";
            ac.volume = isMus ? 0.55f : 1.0f;
            ac.loop = isMus;
            ac.uri = uri.toString(); ac.startSec = currentTimeSec;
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
            pushUndoState(); repo.saveProject(project); timelineView.invalidate();
            if ("fx".equals(activeTrayKey)) populateSplitTray("fx"); else closeSplitTray();
            Toast.makeText(this, String.format(Locale.US, "%s added (%.1fs)", ac.title, dur), Toast.LENGTH_SHORT).show();
        }
    }

    void pushUndoState() {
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

    ProjectModel.BoardElement findSelected() {
        if (selectedId == null) return null;
        for (ProjectModel.BoardElement e : project.elements) if (selectedId.equals(e.id)) return e;
        return null;
    }

    // --- UI HELPERS (Shared with StudioTraysHelper) ---
    View makeProAssetTile(String title, String sub, String iconName, int accentColor, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL); card.setPadding(d(8), d(9), d(8), d(9));
        card.setBackground(KinePlotTheme.rippleGradBg(new int[]{0xFF161A24, 0xFF10131B}, GradientDrawable.Orientation.TOP_BOTTOM, 0x18FFFFFF, 12, dp));

        ImageView ico = new ImageView(this);
        ico.setImageDrawable(VectorIcons.create(iconName, accentColor, dp));
        ico.setScaleType(ImageView.ScaleType.FIT_CENTER); ico.setPadding(d(7), d(7), d(7), d(7));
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
        c.setBackground(KinePlotTheme.rippleBg(0xFF11151E, 0x2BFFFFFF, 11, dp));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, color, dp)); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        c.addView(iv, lpFixed(17, 17, 0, 0, 0, 4));
        TextView tv = new TextView(this);
        tv.setText(label); tv.setTextColor(0xFFF5F6F8); tv.setTextSize(9.5f); tv.setTypeface(KinePlotTheme.bodyBold(this));
        c.addView(tv);
        c.setOnClickListener(v -> onClick.run());
        return c;
    }

    void addTraySectionLabel(LinearLayout parent, String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt); tv.setTextColor(0xFF7B879D); tv.setTextSize(9.8f);
        tv.setTypeface(KinePlotTheme.mono(this)); tv.setLetterSpacing(0.08f);
        tv.setPadding(0, d(3), 0, d(6));
        parent.addView(tv);
    }

    interface IntConsumer { void accept(int v); }

    void addSlider(LinearLayout parent, String label, int min, int max, int cur, IntConsumer onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(d(8), d(5), d(8), d(5));
        row.setBackground(KinePlotTheme.roundBg(0xFF11141C, 0x12FFFFFF, 10, dp));
        TextView lbl = new TextView(this);
        lbl.setText(label); lbl.setTextColor(0xFF9DA6B8); lbl.setTextSize(10.5f); lbl.setTypeface(KinePlotTheme.bodyBold(this));
        lbl.setLayoutParams(new LinearLayout.LayoutParams(d(66), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(lbl);
        SeekBar sb = KinePlotTheme.makeCyanSeekBar(this, max - min, Math.max(0, Math.min(max - min, cur - min)), dp);
        sb.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(sb);
        TextView val = new TextView(this);
        val.setText(String.valueOf(cur)); val.setTextColor(KinePlotTheme.CYAN); val.setTextSize(10f);
        val.setTypeface(KinePlotTheme.mono(this)); val.setGravity(Gravity.CENTER);
        val.setPadding(d(5), d(2), d(5), d(2)); val.setBackground(KinePlotTheme.roundBg(0x184CC2FF, 0, 5, dp));
        val.setLayoutParams(new LinearLayout.LayoutParams(d(46), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(val);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) { int v = min + p; val.setText(String.valueOf(v)); if (fromUser) onChange.accept(v); }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { repo.saveProject(project); }
        });
        parent.addView(row, lpRowMargin(0, 0, 0, 6));
    }

    void addChoiceRow(LinearLayout parent, String label, String[] opts, int defIdx, IntConsumer onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, d(4), 0, d(4));
        TextView lbl = new TextView(this);
        lbl.setText(label); lbl.setTextColor(0xFFB0BACB); lbl.setTextSize(11f); lbl.setTypeface(KinePlotTheme.bodyBold(this));
        lbl.setLayoutParams(new LinearLayout.LayoutParams(d(66), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(lbl);
        HorizontalScrollView hsv = new HorizontalScrollView(this); hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout pillRow = new LinearLayout(this); pillRow.setOrientation(LinearLayout.HORIZONTAL);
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
        col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER); col.setPadding(d(3), d(5), d(3), d(5));
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, 0xFF9DA6B8, dp)); ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setLayoutParams(new LinearLayout.LayoutParams(d(19), d(19)));
        TextView lb = new TextView(this);
        lb.setText(label); lb.setTextColor(0xFF7B859A); lb.setTextSize(9.5f); lb.setGravity(Gravity.CENTER);
        lb.setTypeface(KinePlotTheme.bodyBold(this)); lb.setPadding(0, d(3), 0, 0);
        navIcons[idx] = ic; navLabels[idx] = lb; navCells[idx] = col;
        col.addView(ic); col.addView(lb);
        col.setOnClickListener(v -> onClick.run());
        return col;
    }

    ImageView makeVecIconBtn(String iconName, int bg, int fg, int wDp, int hDp) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, fg, dp)); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(d(6), d(5), d(6), d(5));
        iv.setBackground(KinePlotTheme.rippleBg(bg, 0x1CFFFFFF, 8, dp));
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

    GradientDrawable makeBg(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill); gd.setCornerRadius(radiusDp * dp);
        if (stroke != 0) gd.setStroke(Math.max(1, d(1)), stroke);
        return gd;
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
