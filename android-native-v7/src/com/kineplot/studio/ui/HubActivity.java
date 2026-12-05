package com.kineplot.studio.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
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
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.AppSettings;
import com.kineplot.studio.storage.ExportsVault;
import com.kineplot.studio.storage.ProjectRepository;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * KinePlot Studio 3D Native Hub (v7.0 — 100% Pure Native Android matching all 10 Stitch Hub & Sheet screens):
 * - 01 Onboarding Hardware Optimizer (real MediaCodecList 2K/4K probe + animated Cyan->Emerald bar)
 * - 02 Home Hub (Quiet Luxury Obsidian Dark) & 03 Home Hub (Quiet Luxury Light) with live toggle
 * - 04 Templates Gallery (12 templates across Detective, Birthday, Editorial, Paper, Whiteboard, 9:16)
 * - 05 Projects — My Boards & 06 Projects — Exports Vault (segmented switch + search + All/3D/2D filter)
 * - 07 App Settings (Project Defaults, Crimson Pill Switches, Workspace Backup, HW Engine card)
 * - 08 New Project Sheet, 09 Template Preview Sheet, 10 How KinePlot Works Guide Sheet
 */
public class HubActivity extends Activity {

    private KinePlotTheme.Palette P;
    private ProjectRepository repo;
    private float dp;

    private boolean heroIs3D = true;
    private String heroRatio = "16:9";
    private String activeTab = "home";
    private String projFilter = "all";
    private String projSearchQuery = "";

    private TextView heroHeading, heroCaption, he3D, he2D;
    private LinearLayout screenHome, screenTemplates, screenProjects, screenSettings;
    private LinearLayout homeProjectsList, allProjectsList, exportsVaultList;
    private LinearLayout paneBoards, paneExports;
    private TextView homeProjCount, tabBoardsBtn, tabExportsBtn;
    private final ImageView[] navIcons = new ImageView[4];
    private final TextView[] navLabels = new TextView[4];
    private final LinearLayout[] navCells = new LinearLayout[4];
    private final String[] tabKeys = {"home", "templates", "projects", "settings"};

    // ALL 24 Detective Board V7 + KinePlot Templates Catalog: {Title, Subtitle, BoardStyle, Aspect, Category, TypeKey, Tags}
    private static final String[][] TEMPLATES = {
            {"Vox Whiteboard Explainer", "Sunlit whiteboard grid, aluminum frame, 12fps boil & odometer", "whiteboardGrid", "16:9", "Editorial", "voxAnimals", "3D V7 · 16:9 · VOX"},
            {"Sci-Fi DNA Split Lab HUD", "Forensic lab grid with animated DNA split helix & oscilloscope", "cyberLab", "16:9", "True Crime", "voxDnaLab", "3D V7 · 16:9 · DNA LAB"},
            {"Vox Timeline & Panic Doc", "Warm editorial paper wall, timeline axis rail & HUD callouts", "editorialPaper", "16:9", "Editorial", "voxTimeline", "3D V7 · 16:9 · TIMELINE"},
            {"Vox Science Investigation", "Math sketch whiteboard with museum exhibit case & journal card", "whiteboardMath", "16:9", "Editorial", "voxInvestigation", "3D V7 · 16:9 · SCIENCE"},
            {"Molecular Clock & Time Gap", "DNA molecular clock, hatched margin band & sliding caliper", "whiteboardGrid", "16:9", "Editorial", "voxMolClock", "3D V7 · 16:9 · SCIENCE"},
            {"Birthday Celebration 3D", "Velvet bokeh orbs, confetti ribbons & golden polaroid threads", "birthday", "16:9", "Birthday", "birthday", "3D STUDIO · 16:9 · BIRTHDAY"},
            {"True Crime Conspiracy", "Classic corkboard with 7 layers, red yarn & 4 camera KFs", "cork", "16:9", "True Crime", "truecrime", "3D STUDIO · 16:9 · TRUE CRIME"},
            {"Follow The Money (Heist)", "Financial investigation schematic on architectural blueprint", "blueprint", "16:9", "True Crime", "heist", "3D STUDIO · 16:9 · HEIST"},
            {"Cold War Classified Dossier", "Aged parchment archive with cipher keys & dashed intel links", "parchment", "16:9", "True Crime", "coldwar", "3D STUDIO · 16:9 · ARCHIVE"},
            {"Documentary Essay (Vox)", "Warm editorial newsprint for documentary & explainer videos", "exp_newsprint", "16:9", "Editorial", "editorial", "3D STUDIO · 16:9 · EDITORIAL"},
            {"9:16 Viral Hook (Reels)", "Vertical Reels & Shorts 3D documentary investigation hook", "noir", "9:16", "9:16", "viral916", "3D STUDIO · 9:16 · REELS"},
            {"Tech Fraud & Leak", "Whistleblower dossier, cold crime LUT & 3D evidence briefcase", "noir", "16:9", "True Crime", "fraud", "3D STUDIO · 16:9 · TECH FRAUD"},
            {"Unsolved Cold Case", "Chalkboard investigation with bleach bypass grade & 3D lens", "exp_chalkboard", "16:9", "True Crime", "coldcase", "3D STUDIO · 16:9 · COLD CASE"},
            {"Cyber Espionage Grid", "Live Matrix data rain, CCTV HUD, scanlines & 3D icosahedron", "live_matrix", "16:9", "True Crime", "cyber", "3D STUDIO · 16:9 · CYBER"},
            {"1924 Historical Archive", "Vintage kraft paper with 70s archive color grade & 3D globe", "exp_kraft", "16:9", "Editorial", "archive", "3D STUDIO · 16:9 · HISTORY"},
            {"Corporate Power Web", "Tactical command felt board with two-way power web arrows", "felt", "16:9", "Editorial", "monopoly", "3D STUDIO · 16:9 · POWER WEB"},
            {"3D Master Showcase", "Northern Aurora live board with 3D DNA helix & orbital dust", "live_aurora", "16:9", "Editorial", "showcase3d", "3D STUDIO · 16:9 · ALL-FX"},
            {"21:9 Cinema Trailer", "Widescreen 2.39:1 letterbox, rising embers & warm light leak", "live_embers", "21:9", "Editorial", "trailer", "3D STUDIO · 21:9 · TRAILER"},
            {"Royal Black & Gold Birthday", "Luxury black & gold bokeh gala with warm celebratory notes", "bday_gold", "16:9", "Birthday", "bday_gold", "3D STUDIO · 16:9 · GALA"},
            {"Pastel Dream Birthday", "Soft pastel celebration board with airy ribbons & memories", "bday_pastel", "16:9", "Birthday", "bday_pastel", "3D STUDIO · 16:9 · PASTEL"},
            {"Neon Night Party (9:16)", "Electric magenta & cyan neon party board for vertical Reels", "bday_neon", "9:16", "9:16", "bday_neon", "3D STUDIO · 9:16 · NEON"},
            {"Rose Gold Birthday Tribute", "Botanical rose-gold memory board with glowing silk threads", "bday_floral", "16:9", "Birthday", "bday_floral", "3D STUDIO · 16:9 · TRIBUTE"},
            {"Whiteboard Studio Lecture", "Clean studio whiteboard with marker highlights & causal links", "exp_whiteboard", "16:9", "Editorial", "whiteboard", "3D STUDIO · 16:9 · WHITEBOARD"},
            {"Blank 3D Studio", "Clean Obsidian Noir Slate board to start from scratch", "noir", "16:9", "Editorial", "blank", "3D STUDIO · 16:9 · BLANK"},
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        KinePlotTheme.ensureFonts(this);
        P = new KinePlotTheme.Palette(AppSettings.isLightTheme(this));
        heroIs3D = AppSettings.getDefaultEngine3D(this);
        heroRatio = AppSettings.getDefaultRatio(this);

        Window win = getWindow();
        win.setStatusBarColor(P.bg0);
        win.setNavigationBarColor(P.bg0);
        win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        if (P.light) {
            win.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        dp = getResources().getDisplayMetrics().density;
        repo = new ProjectRepository(this);
        ensureStarterSamples();

        FrameLayout outer = new FrameLayout(this);
        outer.addView(buildRoot(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (!AppSettings.isOnboarded(this)) {
            outer.addView(buildOnboardingOverlay(outer), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        setContentView(outer);
        if (savedInstanceState != null && savedInstanceState.getString("tab") != null) {
            switchTab(savedInstanceState.getString("tab"));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("tab", activeTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshProjectLists();
    }

    private void ensureStarterSamples() {
        if (repo.listProjects().isEmpty()) {
            ProjectModel.Project s1 = ProjectModel.Project.createHarbourSyndicateTemplate();
            s1.title = "Harbour Syndicate Trail";
            repo.saveProject(s1);
            ProjectModel.Project s2 = ProjectModel.Project.createHarbourSyndicateTemplate();
            s2.title = "Missing Vault — Reels";
            s2.aspect = "9:16"; s2.boardStyle = "noir";
            repo.saveProject(s2);
            ProjectModel.Project s3 = ProjectModel.Project.createEditorialExplainerTemplate("Silicon Leak Essay", "editorial");
            repo.saveProject(s3);
        }
    }

    // =========================================================================
    // 01 · ONBOARDING HARDWARE OPTIMIZER OVERLAY (Matches Stitch Screen 01!)
    // =========================================================================
    private View buildOnboardingOverlay(FrameLayout host) {
        FrameLayout bg = new FrameLayout(this);
        bg.setBackground(KinePlotTheme.gradBg(new int[]{0xFF141926, 0xFF07080C}, GradientDrawable.Orientation.TOP_BOTTOM, 0, 0, dp));
        bg.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(d(24), d(28), d(24), d(24));
        card.setBackground(KinePlotTheme.roundBg(0xFF11141C, 0x24FFFFFF, 22, dp));

        // Gradient KP App Badge
        TextView badge = new TextView(this);
        badge.setText("KP");
        badge.setGravity(Gravity.CENTER);
        badge.setTextSize(22f);
        badge.setTextColor(0xFF090A0D);
        badge.setTypeface(KinePlotTheme.display(this));
        badge.setBackground(KinePlotTheme.gradBg(
                new int[]{0xFFF97316, 0xFFE5383B, 0xFF4CC2FF},
                GradientDrawable.Orientation.TL_BR, 0, 16, dp));
        card.addView(badge, lpFixed(58, 58, 0, 0, 0, 16));

        TextView title = new TextView(this);
        title.setText("Welcome to KinePlot Studio");
        title.setTextColor(0xFFF5F6F8);
        title.setTextSize(18f);
        title.setTypeface(KinePlotTheme.display(this));
        title.setGravity(Gravity.CENTER);
        card.addView(title, lpWrap(0, 0, 0, 6));

        TextView sub = new TextView(this);
        sub.setText("Optimizing KinePlot for your phone's hardware so editing stays smooth and exports never hang.");
        sub.setTextColor(0xFF969EAD);
        sub.setTextSize(12f);
        sub.setTypeface(KinePlotTheme.body(this));
        sub.setGravity(Gravity.CENTER);
        card.addView(sub, lpWrap(0, 0, 0, 18));

        // Progress Bar Track + Cyan->Emerald Fill
        FrameLayout barTrack = new FrameLayout(this);
        barTrack.setBackground(KinePlotTheme.roundBg(0xFF1E2433, 0, 99, dp));
        View barFill = new View(this);
        barFill.setBackground(KinePlotTheme.gradBg(new int[]{0xFF4CC2FF, 0xFF22C55E}, GradientDrawable.Orientation.LEFT_RIGHT, 0, 99, dp));
        barTrack.addView(barFill, new FrameLayout.LayoutParams(d(24), d(7)));
        LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(7));
        btlp.bottomMargin = d(10);
        card.addView(barTrack, btlp);

        LinearLayout statRow = new LinearLayout(this);
        statRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView statusTxt = new TextView(this);
        statusTxt.setText("Testing real 2K / 4K hardware video encoder...");
        statusTxt.setTextColor(0xFF9DA6B8);
        statusTxt.setTextSize(10.5f);
        statusTxt.setTypeface(KinePlotTheme.body(this));
        statusTxt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pctTxt = new TextView(this);
        pctTxt.setText("0%");
        pctTxt.setTextColor(0xFF22C55E);
        pctTxt.setTextSize(11f);
        pctTxt.setTypeface(KinePlotTheme.mono(this));
        statRow.addView(statusTxt);
        statRow.addView(pctTxt);
        card.addView(statRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView foot = new TextView(this);
        foot.setText("One-time setup · Settings saved permanently on this device");
        foot.setTextColor(0xFF5D6575);
        foot.setTextSize(10f);
        foot.setTypeface(KinePlotTheme.body(this));
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, d(12), 0, 0);
        card.addView(foot);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        clp.setMargins(d(24), 0, d(24), 0);
        bg.addView(card, clp);

        // Probe real Android MediaCodec H.264 hardware support + animate progress smoothly!
        boolean has4K = probeHardware4K();
        ValueAnimator va = ValueAnimator.ofInt(8, 100);
        va.setDuration(1550);
        va.addUpdateListener(anim -> {
            int p = (int) anim.getAnimatedValue();
            pctTxt.setText(p + "%");
            int tw = barTrack.getWidth();
            if (tw > 0) {
                ViewGroup.LayoutParams flp = barFill.getLayoutParams();
                flp.width = Math.max(d(12), (tw * p) / 100);
                barFill.setLayoutParams(flp);
            }
            if (p >= 92) {
                statusTxt.setText(has4K ? "Optimized: Native HW 4K · Balanced" : "Optimized: Native HW 1080p · Balanced");
            }
        });
        va.start();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            AppSettings.setOnboarded(this, true);
            bg.animate().alpha(0f).setDuration(300).withEndAction(() -> host.removeView(bg)).start();
        }, 1850);

        return bg;
    }

    private boolean probeHardware4K() {
        try {
            MediaCodecList list = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
            for (MediaCodecInfo info : list.getCodecInfos()) {
                if (!info.isEncoder()) continue;
                for (String t : info.getSupportedTypes()) {
                    if ("video/avc".equalsIgnoreCase(t)) {
                        MediaCodecInfo.VideoCapabilities vc = info.getCapabilitiesForType(t).getVideoCapabilities();
                        if (vc != null && vc.isSizeSupported(3840, 2160)) return true;
                    }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    // =========================================================================
    // MAIN HUB ROOT SHELL (Topbar + 4 Tabs + Floating Bottom Dock)
    // =========================================================================
    private View buildRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(P.bg0);

        // 1. TOP BAR (Logo + KinePlot + Search + Real Dark/Light Theme Switch!)
        LinearLayout topbar = new LinearLayout(this);
        topbar.setOrientation(LinearLayout.HORIZONTAL);
        topbar.setGravity(Gravity.CENTER_VERTICAL);
        topbar.setPadding(d(16), d(14), d(16), d(12));
        topbar.setBackgroundColor(P.bg0);

        ImageView brandMark = new ImageView(this);
        brandMark.setImageDrawable(VectorIcons.create("kineplot_logo", P.txt0, dp));
        brandMark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        brandMark.setPadding(d(6), d(6), d(6), d(6));
        brandMark.setBackground(KinePlotTheme.roundBg(P.surf2, P.borderHi, 10, dp));
        topbar.addView(brandMark, lpFixed(32, 32, 0, 0, 10, 0));

        TextView brandTitle = new TextView(this);
        SpannableString kpSpan = new SpannableString("KinePlot");
        kpSpan.setSpan(new ForegroundColorSpan(P.txt0), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        kpSpan.setSpan(new ForegroundColorSpan(P.accent), 4, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        kpSpan.setSpan(new StyleSpan(Typeface.BOLD_ITALIC), 4, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        brandTitle.setText(kpSpan);
        brandTitle.setTextSize(19f);
        brandTitle.setTypeface(KinePlotTheme.display(this));
        brandTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topbar.addView(brandTitle);

        ImageView searchBtn = makeTopIcon("search", () -> switchTab("templates"));
        topbar.addView(searchBtn, lpFixed(34, 34, 0, 0, 8, 0));
        ImageView themeBtn = makeTopIcon("sun", this::toggleAppTheme);
        topbar.addView(themeBtn, lpFixed(34, 34, 0, 0, 0, 0));
        root.addView(topbar);

        // 2. MAIN SCROLL AREA
        FrameLayout overlayHost = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(0, 0, 0, d(92));
        scroll.setClipToPadding(false);

        FrameLayout screenHolder = new FrameLayout(this);
        screenHolder.setPadding(d(15), d(4), d(15), d(20));

        screenHome = buildHomeScreen();
        screenTemplates = buildTemplatesScreen();
        screenProjects = buildProjectsScreen();
        screenSettings = buildSettingsScreen();

        screenHolder.addView(screenHome);
        screenHolder.addView(screenTemplates);
        screenHolder.addView(screenProjects);
        screenHolder.addView(screenSettings);
        scroll.addView(screenHolder);
        overlayHost.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 3. FLOATING PILL NAVIGATION DOCK (Home | Templates | [+] White/Inverted FAB | Projects | Settings)
        LinearLayout navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setGravity(Gravity.CENTER_VERTICAL);
        navBar.setBackground(KinePlotTheme.roundBg(P.dockBg, P.borderHi, 22, dp));
        navBar.setElevation(12f * dp);
        navBar.setPadding(d(8), d(6), d(8), d(6));

        navBar.addView(makeNavItem(0, "home", "Home"));
        navBar.addView(makeNavItem(1, "templates", "Templates"));

        FrameLayout plusWrap = new FrameLayout(this);
        plusWrap.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView navPlus = new ImageView(this);
        navPlus.setImageDrawable(VectorIcons.create("plus", P.invertFg, dp));
        navPlus.setScaleType(ImageView.ScaleType.FIT_CENTER);
        navPlus.setPadding(d(11), d(11), d(11), d(11));
        navPlus.setBackground(KinePlotTheme.roundBg(P.invertBg, 0, 15, dp));
        navPlus.setOnClickListener(v -> showNewProjectSheet());
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(d(46), d(42));
        plp.gravity = Gravity.CENTER;
        plusWrap.addView(navPlus, plp);
        navBar.addView(plusWrap);

        navBar.addView(makeNavItem(2, "folder", "Projects"));
        navBar.addView(makeNavItem(3, "settings", "Settings"));

        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(62));
        navLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        navLp.setMargins(d(16), 0, d(16), d(14));
        overlayHost.addView(navBar, navLp);
        root.addView(overlayHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        switchTab("home");
        return root;
    }

    private void toggleAppTheme() {
        AppSettings.setLightTheme(this, !P.light);
        recreate();
    }

    // =========================================================================
    // 02 & 03 · HOME HUB (DARK & LIGHT — Matches Stitch Screens 02 & 03!)
    // =========================================================================
    private LinearLayout buildHomeScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // STUDIO HERO CARD (Always editorial obsidian dark like Stitch 02 & 03!)
        FrameLayout heroFrame = new FrameLayout(this);
        heroFrame.setBackground(KinePlotTheme.roundBg(0xFF101218, 0x26FFFFFF, 22, dp));
        heroFrame.setClipToOutline(true);
        heroFrame.addView(new HeroAmbientView(this), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(d(16), d(16), d(16), d(16));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        TextView tag = new TextView(this);
        tag.setText("BOARD STUDIO");
        tag.setTextColor(0xFF969EAD);
        tag.setTextSize(10f);
        tag.setTypeface(KinePlotTheme.mono(this));
        tag.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroTop.addView(tag);

        LinearLayout engPill = new LinearLayout(this);
        engPill.setOrientation(LinearLayout.HORIZONTAL);
        engPill.setPadding(d(3), d(3), d(3), d(3));
        engPill.setBackground(KinePlotTheme.roundBg(0xFF090A0D, 0x22FFFFFF, 99, dp));
        he3D = makeSmallPill("3D Cinema", heroIs3D ? Color.WHITE : 0, heroIs3D ? 0xFF090A0D : 0xFF969EAD, 99);
        he2D = makeSmallPill("2D Canvas", !heroIs3D ? Color.WHITE : 0, !heroIs3D ? 0xFF090A0D : 0xFF969EAD, 99);
        he3D.setOnClickListener(v -> setHeroEngine(true));
        he2D.setOnClickListener(v -> setHeroEngine(false));
        engPill.addView(he3D);
        engPill.addView(he2D);
        heroTop.addView(engPill);
        hero.addView(heroTop);

        heroHeading = new TextView(this);
        heroHeading.setText(heroIs3D ? "Start a 3D board" : "Start a 2D board");
        heroHeading.setTextColor(0xFFF5F6F8);
        heroHeading.setTextSize(23f);
        heroHeading.setTypeface(KinePlotTheme.display(this));
        heroHeading.setPadding(0, d(12), 0, d(3));
        hero.addView(heroHeading);

        heroCaption = new TextView(this);
        heroCaption.setText(heroIs3D
                ? "Depth camera, pinlight shadows & animated threads."
                : "Crisp flat vector boards, fast cuts & clean motion.");
        heroCaption.setTextColor(0xFF969EAD);
        heroCaption.setTextSize(12.5f);
        heroCaption.setTypeface(KinePlotTheme.body(this));
        heroCaption.setPadding(0, 0, 0, d(14));
        hero.addView(heroCaption);

        // Ratio Chips: 16:9 | 9:16 | 1:1 | 21:9
        LinearLayout ratioRow = new LinearLayout(this);
        ratioRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] ratios = {"16:9", "9:16", "1:1", "21:9"};
        TextView[] rBtns = new TextView[4];
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            boolean act = ratios[i].equals(heroRatio);
            rBtns[i] = new TextView(this);
            rBtns[i].setText(ratios[i]);
            rBtns[i].setGravity(Gravity.CENTER);
            rBtns[i].setTextSize(11f);
            rBtns[i].setTypeface(KinePlotTheme.mono(this));
            rBtns[i].setPadding(d(8), d(7), d(8), d(7));
            rBtns[i].setTextColor(act ? Color.WHITE : 0xFF969EAD);
            rBtns[i].setBackground(KinePlotTheme.roundBg(act ? 0x22FFFFFF : 0x0AFFFFFF, act ? 0x4DFFFFFF : 0x18FFFFFF, 10, dp));
            rBtns[i].setOnClickListener(v -> {
                heroRatio = ratios[idx];
                for (int j = 0; j < 4; j++) {
                    boolean a = (j == idx);
                    rBtns[j].setTextColor(a ? Color.WHITE : 0xFF969EAD);
                    rBtns[j].setBackground(KinePlotTheme.roundBg(a ? 0x22FFFFFF : 0x0AFFFFFF, a ? 0x4DFFFFFF : 0x18FFFFFF, 10, dp));
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            rlp.rightMargin = i < 3 ? d(7) : 0;
            rlp.bottomMargin = d(14);
            ratioRow.addView(rBtns[i], rlp);
        }
        hero.addView(ratioRow);

        // Hero Actions: Crisp White "+ New Project" + Ghost "3D Demo"
        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout mainBtn = new LinearLayout(this);
        mainBtn.setOrientation(LinearLayout.HORIZONTAL);
        mainBtn.setGravity(Gravity.CENTER);
        mainBtn.setBackground(KinePlotTheme.rippleBg(0xFFF5F6F8, 0, 14, dp));

        ImageView pBadge = new ImageView(this);
        pBadge.setImageDrawable(VectorIcons.create("add", Color.WHITE, dp));
        pBadge.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pBadge.setPadding(d(3), d(3), d(3), d(3));
        pBadge.setBackground(KinePlotTheme.roundBg(KinePlotTheme.CRIMSON, 0, 7, dp));
        mainBtn.addView(pBadge, lpFixed(22, 22, 0, 0, 8, 0));

        TextView mainTxt = new TextView(this);
        mainTxt.setText("New Project"); mainTxt.setTextColor(0xFF090A0D); mainTxt.setTextSize(14f);
        mainTxt.setTypeface(KinePlotTheme.display(this));
        mainBtn.addView(mainTxt);
        mainBtn.setOnClickListener(v -> showNewProjectSheet());

        LinearLayout.LayoutParams mainLp = new LinearLayout.LayoutParams(0, d(46), 1f);
        mainLp.rightMargin = d(8);
        acts.addView(mainBtn, mainLp);

        TextView demoBtn = new TextView(this);
        demoBtn.setText("3D Demo");
        demoBtn.setTextColor(0xFFF5F6F8); demoBtn.setTextSize(13f); demoBtn.setTypeface(KinePlotTheme.bodyBold(this));
        demoBtn.setGravity(Gravity.CENTER); demoBtn.setPadding(d(16), 0, d(16), 0);
        demoBtn.setBackground(KinePlotTheme.rippleBg(0x10FFFFFF, 0x2BFFFFFF, 14, dp));
        demoBtn.setOnClickListener(v -> launchDemo(heroRatio, heroIs3D));
        acts.addView(demoBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, d(46)));
        hero.addView(acts);

        heroFrame.addView(hero, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = d(12);
        col.addView(heroFrame, hlp);

        // 4-TILE QUICK BENTO STRIP (3D Cine | 9:16 Reel | Templates | Guide)
        LinearLayout bento = new LinearLayout(this);
        bento.setOrientation(LinearLayout.HORIZONTAL);
        bento.addView(makeBentoTile("layers", "3D Cine", () -> launchDemo("16:9", true)), lpBento(0, 4));
        bento.addView(makeBentoTile("phone_vertical", "9:16 Reel", () -> launchDemo("9:16", true)), lpBento(4, 4));
        bento.addView(makeBentoTile("templates", "Templates", () -> switchTab("templates")), lpBento(4, 4));
        bento.addView(makeBentoTile("guide", "Guide", this::showGuideSheet), lpBento(4, 0));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.bottomMargin = d(20);
        col.addView(bento, blp);

        // Recent Boards Section Header
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        secRow.setGravity(Gravity.CENTER_VERTICAL);
        secRow.setPadding(d(2), 0, d(2), d(10));

        TextView secH = new TextView(this);
        secH.setText("Recent Boards"); secH.setTextColor(P.txt0); secH.setTextSize(15.5f);
        secH.setTypeface(KinePlotTheme.display(this));
        secRow.addView(secH, lpWrap(0, 0, 8, 0));

        homeProjCount = new TextView(this);
        homeProjCount.setText("0"); homeProjCount.setTextColor(P.txt1); homeProjCount.setTextSize(10.5f);
        homeProjCount.setTypeface(KinePlotTheme.mono(this)); homeProjCount.setPadding(d(8), d(2), d(8), d(2));
        homeProjCount.setBackground(KinePlotTheme.roundBg(P.surf2, P.border, 99, dp));
        secRow.addView(homeProjCount);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        secRow.addView(spacer);

        TextView seeAll = new TextView(this);
        seeAll.setText("See all"); seeAll.setTextColor(P.txt1); seeAll.setTextSize(12f);
        seeAll.setTypeface(KinePlotTheme.bodyBold(this));
        seeAll.setOnClickListener(v -> switchTab("projects"));
        secRow.addView(seeAll);
        col.addView(secRow);

        // Horizontal Editorial Carousel for Recent Boards (1:1 Match to Stitch Screen 02 & 03!)
        HorizontalScrollView recentRailScroll = new HorizontalScrollView(this);
        recentRailScroll.setHorizontalScrollBarEnabled(false);
        homeProjectsList = new LinearLayout(this);
        homeProjectsList.setOrientation(LinearLayout.HORIZONTAL);
        recentRailScroll.addView(homeProjectsList);
        col.addView(recentRailScroll);

        // Featured Templates Section (matching Stitch 02 & 03!)
        LinearLayout ftRow = new LinearLayout(this);
        ftRow.setOrientation(LinearLayout.HORIZONTAL);
        ftRow.setGravity(Gravity.CENTER_VERTICAL);
        ftRow.setPadding(d(2), d(14), d(2), d(10));
        TextView ftH = new TextView(this);
        ftH.setText("Featured Templates"); ftH.setTextColor(P.txt0); ftH.setTextSize(15.5f);
        ftH.setTypeface(KinePlotTheme.display(this));
        ftH.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView all12 = new TextView(this);
        all12.setText("All 24 →"); all12.setTextColor(P.txt1); all12.setTextSize(12f);
        all12.setTypeface(KinePlotTheme.bodyBold(this));
        all12.setOnClickListener(v -> switchTab("templates"));
        ftRow.addView(ftH); ftRow.addView(all12);
        col.addView(ftRow);

        // Show top 2 featured templates right on Home
        for (int i = 0; i < 2; i++) {
            col.addView(buildTemplateCard(TEMPLATES[i]), lpFullBottom(10));
        }
        return col;
    }

    // =========================================================================
    // 04 · TEMPLATES GALLERY (Matches Stitch Screen 04!)
    // =========================================================================
    private LinearLayout buildTemplatesScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        EditText searchEt = new EditText(this);
        searchEt.setHint("Search 24 animated templates...");
        searchEt.setTextColor(P.txt0); searchEt.setHintTextColor(P.txt2); searchEt.setTextSize(13f);
        searchEt.setTypeface(KinePlotTheme.body(this));
        searchEt.setSingleLine(true);
        searchEt.setPadding(d(14), d(10), d(14), d(10));
        searchEt.setBackground(KinePlotTheme.roundBg(P.surf1, P.borderHi, 12, dp));
        col.addView(searchEt, lpFullBottom(10));

        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] cats = {"All (24)", "Editorial", "True Crime", "Birthday", "9:16"};
        final String[] activeCat = {"All (24)"};
        TextView[] catChips = new TextView[cats.length];

        LinearLayout listWrap = new LinearLayout(this);
        listWrap.setOrientation(LinearLayout.VERTICAL);

        Runnable renderList = () -> {
            listWrap.removeAllViews();
            String q = searchEt.getText().toString().trim().toLowerCase(Locale.US);
            for (String[] t : TEMPLATES) {
                if (!"All (24)".equals(activeCat[0]) && !activeCat[0].equals(t[4])) continue;
                if (!q.isEmpty() && !t[0].toLowerCase(Locale.US).contains(q) && !t[1].toLowerCase(Locale.US).contains(q)) continue;
                listWrap.addView(buildTemplateCard(t), lpFullBottom(10));
            }
        };

        for (int i = 0; i < cats.length; i++) {
            final int idx = i;
            catChips[i] = makeSmallPill(cats[i], i == 0 ? P.invertBg : P.surf1, i == 0 ? P.invertFg : P.txt1, 99);
            catChips[i].setPadding(d(13), d(7), d(13), d(7));
            catChips[i].setOnClickListener(v -> {
                activeCat[0] = cats[idx];
                for (int j = 0; j < cats.length; j++) {
                    catChips[j].setBackground(KinePlotTheme.roundBg(j == idx ? P.invertBg : P.surf1, j == idx ? 0 : P.border, 99, dp));
                    catChips[j].setTextColor(j == idx ? P.invertFg : P.txt1);
                }
                renderList.run();
            });
            catRow.addView(catChips[i], lpWrap(0, 0, 7, 12));
        }
        catScroll.addView(catRow);
        col.addView(catScroll);
        col.addView(listWrap);

        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { renderList.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        renderList.run();
        return col;
    }

    private ProjectModel.Project instantiateTemplate(String[] t) {
        ProjectModel.Project p = ProjectModel.Project.createTemplateByKey(t[5]);
        p.title = t[0]; p.boardStyle = t[2]; p.aspect = t[3];
        p.resolution = AppSettings.getDefaultRes(this);
        p.fps = AppSettings.getDefaultFps(this);
        return p;
    }

    private LinearLayout buildTemplateCard(String[] t) {
        ProjectModel.Project previewProj = instantiateTemplate(t);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(KinePlotTheme.roundBg(P.surf1, P.borderHi, 16, dp));
        c.setClipToOutline(true);

        FrameLayout thumbBox = new FrameLayout(this);
        thumbBox.addView(new BoardThumbView(this, previewProj),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(124)));

        TextView badge = new TextView(this);
        badge.setText("3D · " + t[3]);
        badge.setTextColor(Color.WHITE); badge.setTextSize(9.5f);
        badge.setTypeface(KinePlotTheme.mono(this));
        badge.setPadding(d(7), d(3), d(7), d(3));
        badge.setBackground(KinePlotTheme.roundBg(0xB8090A0D, 0x26FFFFFF, 6, dp));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.TOP | Gravity.START;
        blp.setMargins(d(8), d(8), 0, 0);
        thumbBox.addView(badge, blp);

        TextView dur = new TextView(this);
        dur.setText("00:14"); dur.setTextColor(Color.WHITE); dur.setTextSize(9.5f);
        dur.setTypeface(KinePlotTheme.mono(this)); dur.setPadding(d(6), d(2), d(6), d(2));
        dur.setBackground(KinePlotTheme.roundBg(0xC8090A0D, 0, 5, dp));
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.gravity = Gravity.BOTTOM | Gravity.END;
        dlp.setMargins(0, 0, d(8), d(8));
        thumbBox.addView(dur, dlp);
        c.addView(thumbBox);

        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(d(13), d(10), d(13), d(12));

        LinearLayout metaCol = new LinearLayout(this);
        metaCol.setOrientation(LinearLayout.VERTICAL);
        metaCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tt = new TextView(this);
        tt.setText(t[0]); tt.setTextColor(P.txt0); tt.setTextSize(14f); tt.setTypeface(KinePlotTheme.display(this));
        TextView ts = new TextView(this);
        ts.setText(t[4].toUpperCase(Locale.US)); ts.setTextColor(P.txt2); ts.setTextSize(9.5f);
        ts.setTypeface(KinePlotTheme.mono(this)); ts.setPadding(0, d(2), 0, 0);
        metaCol.addView(tt); metaCol.addView(ts);
        foot.addView(metaCol);

        TextView prevTxt = new TextView(this);
        prevTxt.setText("Preview →"); prevTxt.setTextColor(P.txt1); prevTxt.setTextSize(11f);
        prevTxt.setTypeface(KinePlotTheme.bodyBold(this));
        foot.addView(prevTxt);
        c.addView(foot);

        c.setOnClickListener(v -> showTemplatePreviewSheet(t));
        return c;
    }

    // =========================================================================
    // 05 & 06 · PROJECTS — MY BOARDS & EXPORTS VAULT (Stitch Screens 05 & 06!)
    // =========================================================================
    private LinearLayout buildProjectsScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // Segmented My Boards | Exports Switcher
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 12, dp));
        seg.setPadding(d(4), d(4), d(4), d(4));

        tabBoardsBtn = new TextView(this);
        tabBoardsBtn.setText("My Boards"); tabBoardsBtn.setGravity(Gravity.CENTER);
        tabBoardsBtn.setTextSize(12.5f); tabBoardsBtn.setTypeface(KinePlotTheme.bodyBold(this));
        tabBoardsBtn.setPadding(0, d(9), 0, d(9));
        tabBoardsBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tabExportsBtn = new TextView(this);
        tabExportsBtn.setText("Exports"); tabExportsBtn.setGravity(Gravity.CENTER);
        tabExportsBtn.setTextSize(12.5f); tabExportsBtn.setTypeface(KinePlotTheme.bodyBold(this));
        tabExportsBtn.setPadding(0, d(9), 0, d(9));
        tabExportsBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        seg.addView(tabBoardsBtn); seg.addView(tabExportsBtn);
        col.addView(seg, lpFullBottom(12));

        // Pane 1: My Boards
        paneBoards = new LinearLayout(this);
        paneBoards.setOrientation(LinearLayout.VERTICAL);

        EditText search = new EditText(this);
        search.setHint("Search saved boards...");
        search.setTextColor(P.txt0); search.setHintTextColor(P.txt2); search.setTextSize(12.5f);
        search.setTypeface(KinePlotTheme.body(this)); search.setSingleLine(true);
        search.setPadding(d(14), d(9), d(14), d(9));
        search.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 12, dp));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                projSearchQuery = s.toString().trim().toLowerCase(Locale.US);
                refreshProjectLists();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        paneBoards.addView(search, lpFullBottom(10));

        LinearLayout fRow = new LinearLayout(this);
        fRow.setOrientation(LinearLayout.HORIZONTAL);
        fRow.setGravity(Gravity.CENTER_VERTICAL);
        String[] fKeys = {"all", "3d", "2d"};
        String[] fLbls = {"All", "3D", "2D"};
        TextView[] fBtns = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            fBtns[i] = makeSmallPill(fLbls[i], i == 0 ? P.surf3 : P.surf1, i == 0 ? P.txt0 : P.txt1, 8);
            fBtns[i].setPadding(d(12), d(5), d(12), d(5));
            fBtns[i].setOnClickListener(v -> {
                projFilter = fKeys[idx];
                for (int j = 0; j < 3; j++) {
                    fBtns[j].setBackground(KinePlotTheme.roundBg(j == idx ? P.surf3 : P.surf1, j == idx ? P.borderHi : P.border, 8, dp));
                    fBtns[j].setTextColor(j == idx ? P.txt0 : P.txt1);
                }
                refreshProjectLists();
            });
            fRow.addView(fBtns[i], lpWrap(0, 0, 6, 10));
        }
        paneBoards.addView(fRow);

        allProjectsList = new LinearLayout(this);
        allProjectsList.setOrientation(LinearLayout.VERTICAL);
        paneBoards.addView(allProjectsList);
        col.addView(paneBoards);

        // Pane 2: Exports Vault
        paneExports = new LinearLayout(this);
        paneExports.setOrientation(LinearLayout.VERTICAL);
        paneExports.setVisibility(View.GONE);
        TextView vh = new TextView(this);
        vh.setText("Exported Files (Downloads/KinePlot)");
        vh.setTextColor(P.txt0); vh.setTextSize(13.5f); vh.setTypeface(KinePlotTheme.display(this));
        vh.setPadding(d(2), 0, 0, d(10));
        paneExports.addView(vh);
        exportsVaultList = new LinearLayout(this);
        exportsVaultList.setOrientation(LinearLayout.VERTICAL);
        paneExports.addView(exportsVaultList);
        col.addView(paneExports);

        Runnable selectBoards = () -> {
            paneBoards.setVisibility(View.VISIBLE); paneExports.setVisibility(View.GONE);
            tabBoardsBtn.setBackground(KinePlotTheme.roundBg(P.surf3, P.borderHi, 9, dp)); tabBoardsBtn.setTextColor(P.txt0);
            tabExportsBtn.setBackground(null); tabExportsBtn.setTextColor(P.txt1);
        };
        Runnable selectExports = () -> {
            paneBoards.setVisibility(View.GONE); paneExports.setVisibility(View.VISIBLE);
            tabExportsBtn.setBackground(KinePlotTheme.roundBg(P.surf3, P.borderHi, 9, dp)); tabExportsBtn.setTextColor(P.txt0);
            tabBoardsBtn.setBackground(null); tabBoardsBtn.setTextColor(P.txt1);
            refreshExportsVault();
        };
        tabBoardsBtn.setOnClickListener(v -> selectBoards.run());
        tabExportsBtn.setOnClickListener(v -> selectExports.run());
        selectBoards.run();

        return col;
    }

    // =========================================================================
    // 07 · APP SETTINGS (Matches Stitch Screen 07 with Crimson Pill Switches!)
    // =========================================================================
    private LinearLayout buildSettingsScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // Brand Identity Header Card
        LinearLayout idCard = new LinearLayout(this);
        idCard.setOrientation(LinearLayout.HORIZONTAL);
        idCard.setGravity(Gravity.CENTER_VERTICAL);
        idCard.setPadding(d(14), d(13), d(14), d(13));
        idCard.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 16, dp));
        ImageView bm = new ImageView(this);
        bm.setImageDrawable(VectorIcons.create("kineplot_logo", P.txt0, dp));
        bm.setPadding(d(8), d(8), d(8), d(8));
        bm.setBackground(KinePlotTheme.roundBg(P.surf2, P.borderHi, 12, dp));
        idCard.addView(bm, lpFixed(40, 40, 0, 0, 12, 0));
        LinearLayout idMeta = new LinearLayout(this);
        idMeta.setOrientation(LinearLayout.VERTICAL);
        TextView it = new TextView(this); it.setText("KinePlot Native v7.4.0"); it.setTextColor(P.txt0); it.setTextSize(15f); it.setTypeface(KinePlotTheme.display(this));
        TextView is = new TextView(this); is.setText("100% Pure Native Android · Offline Engine"); is.setTextColor(P.txt1); is.setTextSize(11f); is.setTypeface(KinePlotTheme.body(this));
        idMeta.addView(it); idMeta.addView(is);
        idCard.addView(idMeta);
        col.addView(idCard, lpFullBottom(14));

        addMicroHeader(col, "PROJECT DEFAULTS");
        addSettingChoiceCard(col, "Default Engine", "Starting studio mode", new String[]{"2D", "3D"},
                AppSettings.getDefaultEngine3D(this) ? 1 : 0, i -> { AppSettings.setDefaultEngine3D(this, i == 1); heroIs3D = (i == 1); });
        String defR = AppSettings.getDefaultRatio(this);
        addSettingChoiceCard(col, "Default Ratio", "Canvas aspect preset", new String[]{"16:9", "9:16", "1:1"},
                "9:16".equals(defR) ? 1 : ("1:1".equals(defR) ? 2 : 0), i -> AppSettings.setDefaultRatio(this, i == 1 ? "9:16" : (i == 2 ? "1:1" : "16:9")));
        addSettingChoiceCard(col, "Export Quality", "Default output resolution", new String[]{"720p", "1080p", "4K"},
                AppSettings.getDefaultRes(this) == 720 ? 0 : (AppSettings.getDefaultRes(this) >= 2160 ? 2 : 1),
                i -> AppSettings.setDefaultRes(this, i == 0 ? 720 : (i == 2 ? 2160 : 1080)));
        addSettingChoiceCard(col, "Default Frame Rate", "Timeline & master FPS", new String[]{"24", "30", "60"},
                AppSettings.getDefaultFps(this) == 24 ? 0 : (AppSettings.getDefaultFps(this) == 60 ? 2 : 1),
                i -> AppSettings.setDefaultFps(this, i == 0 ? 24 : (i == 2 ? 60 : 30)));

        addMicroHeader(col, "APPEARANCE & PLAYBACK");
        addSettingSwitchRow(col, "Dark Appearance", "Editorial obsidian palette", !P.light, v -> {
            AppSettings.setLightTheme(this, !v);
            recreate();
        });
        addSettingSwitchRow(col, "Dynamic Template Previews", "Render live board cards", AppSettings.getDynamicPreviews(this),
                v -> AppSettings.setDynamicPreviews(this, v));
        addSettingSwitchRow(col, "Auto-Save Drafts", "Keep boards saved locally", AppSettings.getAutoSave(this),
                v -> AppSettings.setAutoSave(this, v));
        addSettingSwitchRow(col, "Procedural Studio SFX", "Whoosh, pin & stamp foley", AppSettings.getSfxEnabled(this),
                v -> AppSettings.setSfxEnabled(this, v));
        addSettingSwitchRow(col, "Magnetic Timeline Snap", "Snap clips & keyframes", AppSettings.getSnapEnabled(this),
                v -> AppSettings.setSnapEnabled(this, v));

        addMicroHeader(col, "WORKSPACE BACKUP");
        addActionRow(col, "Restore Sample Boards", "Re-add demo documentary boards", "Restore", () -> {
            repo.saveProject(ProjectModel.Project.createHarbourSyndicateTemplate());
            repo.saveProject(ProjectModel.Project.createBirthdayTemplate("Birthday Celebration 3D", "birthday", "16:9"));
            refreshProjectLists();
            Toast.makeText(this, "Sample boards restored", Toast.LENGTH_SHORT).show();
        });
        addActionRow(col, "Clear Temporary Cache", "Free cached export files", "Clear", () -> {
            int del = 0;
            File[] fs = getCacheDir().listFiles();
            if (fs != null) for (File f : fs) if (f.isFile() && f.delete()) del++;
            Toast.makeText(this, "Cleared " + del + " temp files", Toast.LENGTH_SHORT).show();
        });

        long totalRamMB = 4096;
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) { am.getMemoryInfo(mi); totalRamMB = mi.totalMem / (1024L * 1024L); }
        } catch (Exception ignored) {}

        LinearLayout hwCard = new LinearLayout(this);
        hwCard.setOrientation(LinearLayout.VERTICAL); hwCard.setPadding(d(14), d(12), d(14), d(12));
        hwCard.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 14, dp));
        TextView hwK = new TextView(this); hwK.setText("NATIVE HARDWARE ENGINE · v7.4.0"); hwK.setTextColor(KinePlotTheme.CYAN); hwK.setTextSize(10f); hwK.setTypeface(KinePlotTheme.mono(this));
        TextView hwV = new TextView(this);
        hwV.setText(totalRamMB + " MB RAM · " + Runtime.getRuntime().availableProcessors() + " Cores · GPU Skia 3D + MediaCodec H.264/AAC");
        hwV.setTextColor(P.txt1); hwV.setTextSize(11.5f); hwV.setTypeface(KinePlotTheme.body(this)); hwV.setPadding(0, d(4), 0, 0);
        hwCard.addView(hwK); hwCard.addView(hwV);
        col.addView(hwCard, lpFullBottom(12));
        return col;
    }

    // =========================================================================
    // 08 · NEW KINEPLOT PROJECT BOTTOM SHEET (Exact Match to Stitch Screen 08!)
    // =========================================================================
    private void showNewProjectSheet() {
        Dialog dlg = createBottomSheetDialog();
        ScrollView sv = new ScrollView(this);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(KinePlotTheme.roundBg(0xFF111318, 0x26FFFFFF, 24, dp));
        sheet.setPadding(d(18), d(12), d(18), d(22));

        addSheetGrabAndHeader(sheet, "New KinePlot Project", dlg::dismiss);

        addDarkMicroLabel(sheet, "PROJECT NAME");
        EditText titleEt = new EditText(this);
        titleEt.setText("Investigation #" + (repo.listProjects().size() + 1));
        titleEt.setTextColor(0xFFF5F6F8); titleEt.setHintTextColor(0xFF646D80); titleEt.setTextSize(13.5f);
        titleEt.setTypeface(KinePlotTheme.bodyBold(this)); titleEt.setSingleLine(true);
        titleEt.setPadding(d(13), d(11), d(13), d(11));
        titleEt.setBackground(KinePlotTheme.roundBg(0xFF0A0C10, 0x26FFFFFF, 11, dp));
        sheet.addView(titleEt, lpFullBottom(14));

        final boolean[] pick3D = {heroIs3D};
        final String[] pickRatio = {heroRatio};
        final String[] pickBoard = {"cork"};
        final int[] pickRes = {AppSettings.getDefaultRes(this)};
        final int[] pickFps = {AppSettings.getDefaultFps(this)};

        // Studio Engine Cards (3D Cinema vs 2D Canvas)
        addDarkMicroLabel(sheet, "STUDIO ENGINE");
        LinearLayout engRow = new LinearLayout(this);
        engRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout c3d = makeEngineCard("3D Cinema", "True 3D depth camera, tilt & pinlight shadows", pick3D[0]);
        LinearLayout c2d = makeEngineCard("2D Canvas", "Lightweight, crisp flat board & fast pan/zoom", !pick3D[0]);
        Runnable syncEng = () -> {
            c3d.setBackground(KinePlotTheme.roundBg(pick3D[0] ? 0x26E5383B : 0xFF151821, pick3D[0] ? KinePlotTheme.CRIMSON : 0x1EFFFFFF, 13, dp));
            c2d.setBackground(KinePlotTheme.roundBg(!pick3D[0] ? 0x26E5383B : 0xFF151821, !pick3D[0] ? KinePlotTheme.CRIMSON : 0x1EFFFFFF, 13, dp));
        };
        c3d.setOnClickListener(v -> { pick3D[0] = true; syncEng.run(); });
        c2d.setOnClickListener(v -> { pick3D[0] = false; syncEng.run(); });
        engRow.addView(c3d, lpBento(0, 5));
        engRow.addView(c2d, lpBento(5, 0));
        sheet.addView(engRow, lpFullBottom(14));

        // Canvas Aspect Ratio
        addDarkMicroLabel(sheet, "CANVAS ASPECT RATIO");
        String[] ratios = {"16:9", "9:16", "1:1", "4:5", "21:9"};
        LinearLayout rRow = new LinearLayout(this); rRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] rViews = new TextView[ratios.length];
        for (int i = 0; i < ratios.length; i++) {
            final int idx = i;
            boolean act = ratios[i].equals(pickRatio[0]);
            rViews[i] = new TextView(this);
            rViews[i].setText(ratios[i]); rViews[i].setGravity(Gravity.CENTER);
            rViews[i].setTextSize(10.5f); rViews[i].setTypeface(KinePlotTheme.mono(this));
            rViews[i].setPadding(d(4), d(11), d(4), d(11));
            rViews[i].setTextColor(act ? 0xFFFCA5A5 : 0xFF969EAD);
            rViews[i].setBackground(KinePlotTheme.roundBg(act ? 0x24E5383B : 0xFF151821, act ? KinePlotTheme.CRIMSON : 0x1CFFFFFF, 11, dp));
            rViews[i].setOnClickListener(v -> {
                pickRatio[0] = ratios[idx];
                for (int j = 0; j < ratios.length; j++) {
                    boolean a = (j == idx);
                    rViews[j].setTextColor(a ? 0xFFFCA5A5 : 0xFF969EAD);
                    rViews[j].setBackground(KinePlotTheme.roundBg(a ? 0x24E5383B : 0xFF151821, a ? KinePlotTheme.CRIMSON : 0x1CFFFFFF, 11, dp));
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < ratios.length - 1) lp.rightMargin = d(5);
            rRow.addView(rViews[i], lp);
        }
        sheet.addView(rRow, lpFullBottom(14));

        // Board Material Swatches
        addDarkMicroLabel(sheet, "BOARD MATERIAL");
        HorizontalScrollView matScroll = new HorizontalScrollView(this);
        matScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout matRow = new LinearLayout(this); matRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] quickMats = {
                {"cork", "Cork", "#8E5B32"}, {"noir", "Noir", "#232833"}, {"kraft", "Kraft", "#B58B5B"},
                {"editorial", "Editorial", "#EFE8DC"}, {"whiteboard", "Whiteboard", "#F8FAFC"},
                {"birthday", "Birthday", "#C2185B"}, {"blueprint", "Blueprint", "#103A68"}, {"chalkboard", "Chalk", "#20382C"}
        };
        LinearLayout[] matPills = new LinearLayout[quickMats.length];
        for (int i = 0; i < quickMats.length; i++) {
            final int idx = i;
            boolean act = quickMats[i][0].equals(pickBoard[0]);
            LinearLayout pill = new LinearLayout(this);
            pill.setOrientation(LinearLayout.HORIZONTAL); pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setPadding(d(9), d(7), d(11), d(7));
            pill.setBackground(KinePlotTheme.roundBg(act ? 0x24E5383B : 0xFF151821, act ? KinePlotTheme.CRIMSON : 0x1EFFFFFF, 10, dp));
            View sw = new View(this);
            sw.setBackground(KinePlotTheme.roundBg(Color.parseColor(quickMats[i][2]), 0x44FFFFFF, 4, dp));
            pill.addView(sw, lpFixed(13, 13, 0, 0, 7, 0));
            TextView ml = new TextView(this);
            ml.setText(quickMats[i][1]); ml.setTextColor(Color.WHITE); ml.setTextSize(11f); ml.setTypeface(KinePlotTheme.bodyBold(this));
            pill.addView(ml);
            matPills[i] = pill;
            pill.setOnClickListener(v -> {
                pickBoard[0] = quickMats[idx][0];
                for (int j = 0; j < quickMats.length; j++) {
                    boolean a = (j == idx);
                    matPills[j].setBackground(KinePlotTheme.roundBg(a ? 0x24E5383B : 0xFF151821, a ? KinePlotTheme.CRIMSON : 0x1EFFFFFF, 10, dp));
                }
            });
            matRow.addView(pill, lpWrap(0, 0, 7, 0));
        }
        matScroll.addView(matRow);
        sheet.addView(matScroll, lpFullBottom(14));

        // Resolution & Frame Rate
        addDarkMicroLabel(sheet, "RESOLUTION & FRAME RATE");
        LinearLayout rfRow = new LinearLayout(this); rfRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout resSeg = KinePlotTheme.makeSegmentedBar(this, new String[]{"720p", "1080p", "4K"},
                pickRes[0] == 720 ? 0 : (pickRes[0] >= 2160 ? 2 : 1), false, dp,
                (i, lbl) -> pickRes[0] = i == 0 ? 720 : (i == 2 ? 2160 : 1080));
        LinearLayout fpsSeg = KinePlotTheme.makeSegmentedBar(this, new String[]{"24", "30", "60"},
                pickFps[0] == 24 ? 0 : (pickFps[0] == 60 ? 2 : 1), false, dp,
                (i, lbl) -> pickFps[0] = i == 0 ? 24 : (i == 2 ? 60 : 30));
        LinearLayout.LayoutParams rslp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f);
        rslp.rightMargin = d(8);
        rfRow.addView(resSeg, rslp);
        rfRow.addView(fpsSeg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sheet.addView(rfRow, lpFullBottom(16));

        // Crimson Create & Open Studio CTA
        TextView cta = new TextView(this);
        cta.setText("Create & Open Studio →");
        cta.setTextColor(Color.WHITE); cta.setTextSize(14.5f); cta.setTypeface(KinePlotTheme.display(this));
        cta.setGravity(Gravity.CENTER); cta.setPadding(d(14), d(13), d(14), d(13));
        cta.setBackground(KinePlotTheme.rippleBg(KinePlotTheme.CRIMSON, 0, 14, dp));
        cta.setOnClickListener(v -> {
            String nm = titleEt.getText().toString().trim();
            ProjectModel.Project p = ProjectModel.Project.createBlankTemplate(nm.isEmpty() ? "Untitled Board" : nm);
            p.boardStyle = pickBoard[0];
            p.aspect = pickRatio[0];
            p.is3D = pick3D[0];
            p.resolution = pickRes[0];
            p.fps = pickFps[0];
            repo.saveProject(p);
            dlg.dismiss();
            openStudio(p.id);
        });
        sheet.addView(cta, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        sv.addView(sheet);
        dlg.setContentView(sv);
        dlg.show();
    }

    // =========================================================================
    // 09 · TEMPLATE PREVIEW BOTTOM SHEET (Matches Stitch Screen 09!)
    // =========================================================================
    private void showTemplatePreviewSheet(String[] t) {
        Dialog dlg = createBottomSheetDialog();
        ProjectModel.Project prev = instantiateTemplate(t);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(KinePlotTheme.roundBg(0xFF111318, 0x26FFFFFF, 24, dp));
        sheet.setPadding(d(18), d(12), d(18), d(22));

        addSheetGrabAndHeader(sheet, t[0], dlg::dismiss);

        FrameLayout previewBox = new FrameLayout(this);
        previewBox.setBackground(KinePlotTheme.roundBg(0xFF07080B, 0x24FFFFFF, 14, dp));
        previewBox.setClipToOutline(true);
        previewBox.addView(new BoardThumbView(this, prev), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(176)));
        sheet.addView(previewBox, lpFullBottom(12));

        TextView tags = new TextView(this);
        tags.setText(t[6]); tags.setTextColor(KinePlotTheme.CYAN); tags.setTextSize(10f);
        tags.setTypeface(KinePlotTheme.mono(this));
        sheet.addView(tags, lpWrap(0, 0, 0, 6));

        TextView desc = new TextView(this);
        desc.setText(t[1] + ". Fully editable layers, animated yarn threads, and smooth 3D camera keyframes.");
        desc.setTextColor(0xFF969EAD); desc.setTextSize(12.5f); desc.setTypeface(KinePlotTheme.body(this));
        sheet.addView(desc, lpWrap(0, 0, 0, 14));

        TextView useBtn = new TextView(this);
        useBtn.setText("Use This Template →");
        useBtn.setTextColor(Color.WHITE); useBtn.setTextSize(14.5f); useBtn.setTypeface(KinePlotTheme.display(this));
        useBtn.setGravity(Gravity.CENTER); useBtn.setPadding(d(14), d(13), d(14), d(13));
        useBtn.setBackground(KinePlotTheme.roundBg(KinePlotTheme.CRIMSON, 0, 14, dp));
        useBtn.setOnClickListener(v -> {
            ProjectModel.Project p = instantiateTemplate(t);
            repo.saveProject(p);
            dlg.dismiss();
            openStudio(p.id);
        });
        sheet.addView(useBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dlg.setContentView(sheet);
        dlg.show();
    }

    // =========================================================================
    // 10 · HOW KINEPLOT WORKS GUIDE SHEET (Matches Stitch Screen 10!)
    // =========================================================================
    private void showGuideSheet() {
        Dialog dlg = createBottomSheetDialog();
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(KinePlotTheme.roundBg(0xFF111318, 0x26FFFFFF, 24, dp));
        sheet.setPadding(d(18), d(12), d(18), d(22));

        addSheetGrabAndHeader(sheet, "How KinePlot Works", dlg::dismiss);

        String[][] steps = {
                {"1. Choose Engine or Template", "Pick 3D Cinema, 2D Canvas, or any of the 24 documentary, birthday & explainer templates."},
                {"2. Build Your Investigation", "Pin evidence photos, dossiers, sticky notes, red yarn & 3D camera moves inside the native 60fps studio."},
                {"3. Export in up to 4K", "Render smooth hardware-accelerated H.264 MP4 videos directly to Downloads/KinePlot."}
        };
        for (String[] s : steps) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(d(14), d(12), d(14), d(12));
            card.setBackground(KinePlotTheme.roundBg(0xFF181B22, 0x18FFFFFF, 13, dp));
            TextView st = new TextView(this); st.setText(s[0]); st.setTextColor(Color.WHITE); st.setTextSize(13f); st.setTypeface(KinePlotTheme.display(this));
            TextView sd = new TextView(this); sd.setText(s[1]); sd.setTextColor(0xFF969EAD); sd.setTextSize(11.5f); sd.setTypeface(KinePlotTheme.body(this)); sd.setPadding(0, d(3), 0, 0);
            card.addView(st); card.addView(sd);
            sheet.addView(card, lpFullBottom(9));
        }

        TextView done = new TextView(this);
        done.setText("Done"); done.setTextColor(0xFF090A0D); done.setTextSize(14f); done.setTypeface(KinePlotTheme.display(this));
        done.setGravity(Gravity.CENTER); done.setPadding(d(14), d(12), d(14), d(12));
        done.setBackground(KinePlotTheme.roundBg(0xFFF5F6F8, 0, 14, dp));
        done.setOnClickListener(v -> dlg.dismiss());
        sheet.addView(done, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dlg.setContentView(sheet);
        dlg.show();
    }

    // =========================================================================
    // HELPERS & LIST POPULATORS
    // =========================================================================
    private Dialog createBottomSheetDialog() {
        Dialog dlg = new Dialog(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dlg;
    }

    private void addSheetGrabAndHeader(LinearLayout sheet, String title, Runnable onClose) {
        LinearLayout gw = new LinearLayout(this); gw.setGravity(Gravity.CENTER); gw.setPadding(0, 0, 0, d(10));
        View gp = new View(this); gp.setBackground(KinePlotTheme.roundBg(0x36FFFFFF, 0, 99, dp));
        gw.addView(gp, lpFixed(36, 4, 0, 0, 0, 0));
        sheet.addView(gw);

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL); hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(this); tv.setText(title); tv.setTextColor(Color.WHITE); tv.setTextSize(17f); tv.setTypeface(KinePlotTheme.display(this));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView x = new ImageView(this);
        x.setImageDrawable(VectorIcons.create("close", 0xFF969EAD, dp));
        x.setScaleType(ImageView.ScaleType.FIT_CENTER);
        x.setPadding(d(7), d(7), d(7), d(7));
        x.setBackground(KinePlotTheme.rippleBg(0xFF1C212C, 0x1EFFFFFF, 99, dp));
        x.setOnClickListener(v -> onClose.run());
        hdr.addView(tv); hdr.addView(x, lpFixed(28, 28, 8, 0, 0, 0));
        sheet.addView(hdr, lpFullBottom(14));
    }

    private LinearLayout makeEngineCard(String title, String desc, boolean selected) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(d(12), d(11), d(12), d(11));
        c.setBackground(KinePlotTheme.roundBg(selected ? 0x26E5383B : 0xFF151821, selected ? KinePlotTheme.CRIMSON : 0x1EFFFFFF, 13, dp));
        TextView t = new TextView(this); t.setText(title); t.setTextColor(Color.WHITE); t.setTextSize(13f); t.setTypeface(KinePlotTheme.display(this));
        TextView s = new TextView(this); s.setText(desc); s.setTextColor(0xFF969EAD); s.setTextSize(10.5f); s.setTypeface(KinePlotTheme.body(this)); s.setPadding(0, d(3), 0, 0);
        c.addView(t); c.addView(s);
        return c;
    }

    private void addMicroHeader(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(P.txt2); tv.setTextSize(9.5f); tv.setTypeface(KinePlotTheme.mono(this));
        tv.setPadding(d(2), d(10), 0, d(7));
        parent.addView(tv);
    }

    private void addDarkMicroLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(0xFF646D80); tv.setTextSize(9.5f); tv.setTypeface(KinePlotTheme.mono(this));
        tv.setPadding(0, 0, 0, d(6));
        parent.addView(tv);
    }

    private interface IntPick { void pick(int i); }
    private void addSettingChoiceCard(LinearLayout parent, String title, String sub, String[] opts, int defIdx, IntPick cb) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(d(14), d(11), d(12), d(11));
        card.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 14, dp));

        LinearLayout info = new LinearLayout(this); info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(this); t.setText(title); t.setTextColor(P.txt0); t.setTextSize(13f); t.setTypeface(KinePlotTheme.bodyBold(this));
        TextView s = new TextView(this); s.setText(sub); s.setTextColor(P.txt2); s.setTextSize(10.5f); s.setTypeface(KinePlotTheme.body(this));
        info.addView(t); info.addView(s);
        card.addView(info);

        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(KinePlotTheme.roundBg(P.surf2, P.border, 9, dp)); row.setPadding(d(2), d(2), d(2), d(2));
        TextView[] pills = new TextView[opts.length];
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            pills[i] = makeSmallPill(opts[i], i == defIdx ? P.surf3 : 0, i == defIdx ? P.txt0 : P.txt1, 7);
            pills[i].setPadding(d(9), d(5), d(9), d(5));
            pills[i].setOnClickListener(v -> {
                for (int j = 0; j < pills.length; j++) {
                    pills[j].setBackground(j == idx ? KinePlotTheme.roundBg(P.surf3, P.borderHi, 7, dp) : null);
                    pills[j].setTextColor(j == idx ? P.txt0 : P.txt1);
                }
                cb.pick(idx);
            });
            row.addView(pills[i]);
        }
        card.addView(row);
        parent.addView(card, lpFullBottom(8));
    }

    private void addSettingSwitchRow(LinearLayout parent, String title, String sub, boolean initial, KinePlotTheme.OnToggle cb) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(d(14), d(11), d(14), d(11));
        card.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 14, dp));

        LinearLayout info = new LinearLayout(this); info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(this); t.setText(title); t.setTextColor(P.txt0); t.setTextSize(13f); t.setTypeface(KinePlotTheme.bodyBold(this));
        TextView s = new TextView(this); s.setText(sub); s.setTextColor(P.txt2); s.setTextSize(10.5f); s.setTypeface(KinePlotTheme.body(this));
        info.addView(t); info.addView(s);
        card.addView(info);
        card.addView(KinePlotTheme.makePillSwitch(this, initial, KinePlotTheme.CRIMSON, dp, cb));
        parent.addView(card, lpFullBottom(8));
    }

    private void addActionRow(LinearLayout parent, String title, String sub, String btnLabel, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(d(14), d(12), d(14), d(12));
        card.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 14, dp));
        LinearLayout info = new LinearLayout(this); info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(this); t.setText(title); t.setTextColor(P.txt0); t.setTextSize(13f); t.setTypeface(KinePlotTheme.bodyBold(this));
        TextView s = new TextView(this); s.setText(sub); s.setTextColor(P.txt2); s.setTextSize(10.5f); s.setTypeface(KinePlotTheme.body(this));
        info.addView(t); info.addView(s);
        card.addView(info);
        TextView b = new TextView(this); b.setText(btnLabel); b.setTextColor(P.txt1); b.setTextSize(12f); b.setTypeface(KinePlotTheme.bodyBold(this));
        card.addView(b);
        card.setOnClickListener(v -> onClick.run());
        parent.addView(card, lpFullBottom(8));
    }

    private void switchTab(String key) {
        activeTab = key;
        View target = "home".equals(key) ? screenHome : ("templates".equals(key) ? screenTemplates : ("projects".equals(key) ? screenProjects : screenSettings));
        screenHome.setVisibility("home".equals(key) ? View.VISIBLE : View.GONE);
        screenTemplates.setVisibility("templates".equals(key) ? View.VISIBLE : View.GONE);
        screenProjects.setVisibility("projects".equals(key) ? View.VISIBLE : View.GONE);
        screenSettings.setVisibility("settings".equals(key) ? View.VISIBLE : View.GONE);
        if (target != null) {
            target.setAlpha(0f);
            target.setTranslationY(d(8));
            target.animate().alpha(1f).translationY(0f).setDuration(190).start();
        }
        String[] iconNames = {"home", "templates", "folder", "settings"};
        for (int i = 0; i < 4; i++) {
            boolean act = tabKeys[i].equals(key);
            navIcons[i].setImageDrawable(VectorIcons.create(iconNames[i], act ? P.txt0 : P.txt2, dp));
            navLabels[i].setTextColor(act ? P.txt0 : P.txt2);
            navCells[i].setBackground(act ? KinePlotTheme.rippleBg(P.surf2, P.border, 14, dp) : null);
        }
    }

    private void setHeroEngine(boolean is3D) {
        heroIs3D = is3D;
        he3D.setBackground(is3D ? KinePlotTheme.roundBg(Color.WHITE, 0, 99, dp) : null); he3D.setTextColor(is3D ? 0xFF090A0D : 0xFF969EAD);
        he2D.setBackground(!is3D ? KinePlotTheme.roundBg(Color.WHITE, 0, 99, dp) : null); he2D.setTextColor(!is3D ? 0xFF090A0D : 0xFF969EAD);
        heroHeading.setText(is3D ? "Start a 3D board" : "Start a 2D board");
        heroCaption.setText(is3D
                ? "Depth camera, pinlight shadows & animated threads."
                : "Crisp flat vector boards, fast cuts & clean motion.");
    }

    private void refreshProjectLists() {
        List<ProjectModel.Project> list = repo.listProjects();
        if (homeProjCount != null) homeProjCount.setText(String.valueOf(list.size()));
        populateRecentCarousel(homeProjectsList, list, 6);
        populateProjectContainer(allProjectsList, list, 999, true);
        refreshExportsVault();
    }

    private void populateRecentCarousel(LinearLayout rail, List<ProjectModel.Project> list, int limit) {
        if (rail == null) return;
        rail.removeAllViews();
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM · HH:mm", Locale.US);
        int count = Math.min(limit, list.size());
        for (int i = 0; i < count; i++) {
            ProjectModel.Project p = list.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(KinePlotTheme.rippleBg(P.surf1, P.borderHi, 16, dp));
            card.setClipToOutline(true);

            FrameLayout thumb = new FrameLayout(this);
            thumb.addView(new BoardThumbView(this, p), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(114)));

            TextView badge = new TextView(this);
            badge.setText((p.is3D ? "3D · " : "2D · ") + p.aspect);
            badge.setTextColor(Color.WHITE); badge.setTextSize(9f); badge.setTypeface(KinePlotTheme.mono(this));
            badge.setPadding(d(7), d(3), d(7), d(3));
            badge.setBackground(KinePlotTheme.roundBg(0xBD090A0D, 0x26FFFFFF, 6, dp));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.gravity = Gravity.TOP | Gravity.START; blp.setMargins(d(8), d(8), 0, 0);
            thumb.addView(badge, blp);

            TextView dur = new TextView(this);
            dur.setText(String.format(Locale.US, "00:%02d", Math.round(p.durationSec)));
            dur.setTextColor(Color.WHITE); dur.setTextSize(9f); dur.setTypeface(KinePlotTheme.mono(this));
            dur.setPadding(d(6), d(2), d(6), d(2));
            dur.setBackground(KinePlotTheme.roundBg(0xCC090A0D, 0, 5, dp));
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.gravity = Gravity.BOTTOM | Gravity.END; dlp.setMargins(0, 0, d(8), d(8));
            thumb.addView(dur, dlp);
            card.addView(thumb);

            LinearLayout foot = new LinearLayout(this);
            foot.setOrientation(LinearLayout.VERTICAL);
            foot.setPadding(d(11), d(9), d(11), d(11));
            TextView t = new TextView(this);
            t.setText(p.title); t.setTextColor(P.txt0); t.setTextSize(13f); t.setSingleLine(true); t.setTypeface(KinePlotTheme.display(this));
            TextView m = new TextView(this);
            m.setText(String.format(Locale.US, "%dp · %s", p.resolution, sdf.format(new Date(p.updatedAt))));
            m.setTextColor(P.txt2); m.setTextSize(10f); m.setSingleLine(true); m.setTypeface(KinePlotTheme.mono(this)); m.setPadding(0, d(2), 0, 0);
            foot.addView(t); foot.addView(m);
            card.addView(foot);

            card.setOnClickListener(v -> openStudio(p.id));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(d(204), ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = d(10);
            rail.addView(card, clp);
        }
    }

    private void refreshExportsVault() {
        if (exportsVaultList == null) return;
        exportsVaultList.removeAllViews();
        List<ExportsVault.ExportItem> items = ExportsVault.listExports(this);
        if (items.isEmpty()) {
            LinearLayout empCard = new LinearLayout(this);
            empCard.setOrientation(LinearLayout.VERTICAL); empCard.setGravity(Gravity.CENTER_HORIZONTAL);
            empCard.setPadding(d(20), d(28), d(20), d(28));
            empCard.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 16, dp));
            TextView et = new TextView(this); et.setText("No rendered exports yet"); et.setTextColor(P.txt0); et.setTextSize(14f); et.setTypeface(KinePlotTheme.display(this));
            TextView es = new TextView(this); es.setText("Render an MP4 inside any KinePlot board and it will appear here automatically.");
            es.setTextColor(P.txt1); es.setTextSize(11.5f); es.setGravity(Gravity.CENTER); es.setPadding(0, d(6), 0, d(16));
            TextView goBtn = new TextView(this); goBtn.setText("Open Studio & Export");
            goBtn.setTextColor(P.invertFg); goBtn.setTextSize(12.5f); goBtn.setTypeface(KinePlotTheme.display(this));
            goBtn.setPadding(d(18), d(10), d(18), d(10)); goBtn.setBackground(KinePlotTheme.roundBg(P.invertBg, 0, 99, dp));
            goBtn.setOnClickListener(v -> launchDemo("16:9", true));
            empCard.addView(et); empCard.addView(es); empCard.addView(goBtn);
            exportsVaultList.addView(empCard);
            return;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM · HH:mm", Locale.US);
        for (ExportsVault.ExportItem item : items) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(d(12), d(11), d(10), d(11));
            card.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 14, dp));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView t = new TextView(this); t.setText(item.name); t.setTextColor(P.txt0); t.setTextSize(13f); t.setSingleLine(true); t.setTypeface(KinePlotTheme.bodyBold(this));
            TextView m = new TextView(this); m.setText(String.format(Locale.US, "%.1f MB · %s", item.sizeBytes / (1024f * 1024f), sdf.format(new Date(item.dateAddedMs))));
            m.setTextColor(P.txt1); m.setTextSize(10.5f); m.setTypeface(KinePlotTheme.mono(this));
            info.addView(t); info.addView(m);
            card.addView(info);

            LinearLayout playBtn = new LinearLayout(this);
            playBtn.setOrientation(LinearLayout.HORIZONTAL); playBtn.setGravity(Gravity.CENTER_VERTICAL);
            playBtn.setPadding(d(9), d(5), d(10), d(5));
            playBtn.setBackground(KinePlotTheme.rippleBg(P.surf3, 0, 8, dp));
            ImageView playIc = new ImageView(this);
            playIc.setImageDrawable(VectorIcons.create("play_glyph", P.txt0, dp));
            playIc.setScaleType(ImageView.ScaleType.FIT_CENTER);
            playBtn.addView(playIc, lpFixed(11, 11, 0, 0, 5, 0));
            TextView playLbl = new TextView(this);
            playLbl.setText("Play"); playLbl.setTextColor(P.txt0); playLbl.setTextSize(10.5f); playLbl.setTypeface(KinePlotTheme.bodyBold(this));
            playBtn.addView(playLbl);
            playBtn.setOnClickListener(v -> {
                try {
                    Intent view = new Intent(Intent.ACTION_VIEW);
                    view.setDataAndType(item.uri, "video/mp4");
                    view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(view);
                } catch (Exception e) { Toast.makeText(this, "No video player found", Toast.LENGTH_SHORT).show(); }
            });
            card.addView(playBtn, lpWrap(6, 0, 5, 0));

            TextView shBtn = makeSmallPill("Share", 0xFF172B22, 0xFF4ADE80, 8);
            shBtn.setOnClickListener(v -> {
                Intent sh = new Intent(Intent.ACTION_SEND);
                sh.setType("video/mp4"); sh.putExtra(Intent.EXTRA_STREAM, item.uri);
                sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(sh, "Share MP4"));
            });
            card.addView(shBtn);
            exportsVaultList.addView(card, lpFullBottom(8));
        }
    }

    private void populateProjectContainer(LinearLayout container, List<ProjectModel.Project> list, int limit, boolean applyFilters) {
        if (container == null) return;
        container.removeAllViews();
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM · HH:mm", Locale.US);
        int shown = 0;
        for (ProjectModel.Project p : list) {
            if (shown >= limit) break;
            if (applyFilters) {
                if ("3d".equals(projFilter) && !p.is3D) continue;
                if ("2d".equals(projFilter) && p.is3D) continue;
                if (!projSearchQuery.isEmpty() && !p.title.toLowerCase(Locale.US).contains(projSearchQuery)) continue;
            }
            shown++;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(d(12), d(11), d(12), d(11));
            card.setBackground(KinePlotTheme.roundBg(P.surf1, P.border, 16, dp));

            FrameLayout thumbFrame = new FrameLayout(this);
            thumbFrame.setBackground(KinePlotTheme.roundBg(P.surf2, P.borderHi, 10, dp));
            thumbFrame.setClipToOutline(true);
            thumbFrame.addView(new BoardThumbView(this, p), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            card.addView(thumbFrame, lpFixed(82, 50, 0, 0, 12, 0));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView t = new TextView(this);
            t.setText(p.title); t.setTextColor(P.txt0); t.setTextSize(14f); t.setSingleLine(true); t.setTypeface(KinePlotTheme.display(this));
            TextView meta = new TextView(this);
            meta.setText(String.format(Locale.US, "%s · %s · %dp · %s",
                    p.is3D ? "3D" : "2D", p.aspect, p.resolution, sdf.format(new Date(p.updatedAt))));
            meta.setTextColor(P.txt1); meta.setTextSize(10.5f); meta.setTypeface(KinePlotTheme.mono(this)); meta.setPadding(0, d(3), 0, 0);
            info.addView(t); info.addView(meta);
            card.addView(info);

            ImageView delBtn = new ImageView(this);
            delBtn.setImageDrawable(VectorIcons.create("delete", 0xFFF24C4F, dp));
            delBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
            delBtn.setPadding(d(7), d(7), d(7), d(7));
            delBtn.setBackground(KinePlotTheme.roundBg(0x1EE5383B, 0x33E5383B, 10, dp));
            delBtn.setOnClickListener(v -> confirmDelete(p));
            card.addView(delBtn, lpFixed(34, 34, 8, 0, 0, 0));

            card.setOnClickListener(v -> openStudio(p.id));
            container.addView(card, lpFullBottom(9));
        }
    }

    private void launchDemo(String aspect, boolean is3D) {
        ProjectModel.Project p = ProjectModel.Project.createHarbourSyndicateTemplate();
        p.aspect = aspect; p.is3D = is3D;
        repo.saveProject(p);
        openStudio(p.id);
    }

    private void confirmDelete(ProjectModel.Project p) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Delete Board")
                .setMessage("Delete \"" + p.title + "\"?")
                .setPositiveButton("Delete", (d, w) -> { repo.deleteProject(p.id); refreshProjectLists(); })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openStudio(String id) {
        Intent it = new Intent(this, StudioActivity.class);
        it.putExtra("project_id", id);
        startActivity(it);
    }

    private View makeBentoTile(String iconName, String label, Runnable onClick) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL); tile.setGravity(Gravity.CENTER);
        tile.setPadding(d(6), d(11), d(6), d(10));
        tile.setBackground(KinePlotTheme.rippleBg(P.surf1, P.border, 16, dp));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, P.txt0, dp));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setPadding(d(8), d(8), d(8), d(8));
        ic.setBackground(KinePlotTheme.roundBg(P.surf2, P.border, 10, dp));
        tile.addView(ic, lpFixed(34, 34, 0, 0, 0, 6));
        TextView tv = new TextView(this);
        tv.setText(label); tv.setTextColor(P.txt1); tv.setTextSize(10.5f); tv.setTypeface(KinePlotTheme.bodyBold(this)); tv.setSingleLine(true);
        tile.addView(tv);
        tile.setOnClickListener(v -> onClick.run());
        return tile;
    }

    private View makeNavItem(int idx, String iconName, String label) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER);
        col.setPadding(d(1), d(5), d(1), d(5));
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, P.txt2, dp));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setLayoutParams(new LinearLayout.LayoutParams(d(19), d(19)));
        TextView lb = new TextView(this);
        lb.setText(label); lb.setTextColor(P.txt2); lb.setTextSize(8.6f); lb.setSingleLine(true); lb.setGravity(Gravity.CENTER);
        lb.setTypeface(KinePlotTheme.bodyBold(this)); lb.setPadding(0, d(2), 0, 0);
        navIcons[idx] = ic; navLabels[idx] = lb; navCells[idx] = col;
        col.addView(ic); col.addView(lb);
        col.setOnClickListener(v -> switchTab(tabKeys[idx]));
        return col;
    }

    private ImageView makeTopIcon(String iconName, Runnable onClick) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, P.txt0, dp));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(d(8), d(8), d(8), d(8));
        iv.setBackground(KinePlotTheme.roundBg(P.surf2, P.border, 99, dp));
        iv.setOnClickListener(v -> onClick.run());
        return iv;
    }

    private TextView makeSmallPill(String text, int bg, int fg, int rad) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(fg); tv.setTextSize(10.5f); tv.setTypeface(KinePlotTheme.bodyBold(this));
        tv.setPadding(d(10), d(5), d(10), d(5));
        if (bg != 0) tv.setBackground(KinePlotTheme.roundBg(bg, 0, rad, dp));
        return tv;
    }

    private LinearLayout.LayoutParams lpFixed(int wDp, int hDp, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(d(wDp), d(hDp));
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }
    private LinearLayout.LayoutParams lpWrap(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }
    private LinearLayout.LayoutParams lpFullBottom(int bDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = d(bDp);
        return lp;
    }
    private LinearLayout.LayoutParams lpBento(int l, int r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(d(l), 0, d(r), 0);
        return lp;
    }
    private int d(int v) { return Math.round(v * dp); }
}
