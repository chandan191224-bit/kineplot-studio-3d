package com.kineplot.studio.ui;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Dialog;
import android.text.Editable;
import android.text.TextWatcher;
import com.kineplot.studio.storage.AppSettings;
import java.io.File;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.ExportsVault;
import com.kineplot.studio.storage.ProjectRepository;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * KinePlot Studio 3D Native Hub (v5.5) — 1-to-1 Quiet Luxury Editorial Dark match to index.html:
 * - Exact Obsidian palette (#090A0D / #111318 / #181B22 / #E5383B / #F5F6F8 / hairline borders)
 * - Exact Topbar: KinePlot Red-Thread Pin Brand Mark + "KinePlot" italic crimson lockup + Search & Theme pills
 * - Exact Studio Hero Card: "BOARD STUDIO" + [3D Cinema | 2D Canvas], "Start a 3D board",
 *   "Depth camera, pinlight shadows & animated threads.", [16:9 | 9:16 | 1:1 | 21:9], "+ New Project" + "Import"
 * - Exact 4-Tile Bento Strip: 3D Cine | 9:16 Reel | Templates | Guide
 * - Exact 5-Slot Bottom Navigation Bar: Home | Templates | [ + ] Crimson FAB | Projects | Settings
 */
public class HubActivity extends Activity {

    private static final int BG_0 = 0xFF090A0D;
    private static final int SURF_1 = 0xFF111318;
    private static final int SURF_2 = 0xFF181B22;
    private static final int SURF_3 = 0xFF222630;
    private static final int BORDER = 0x16FFFFFF;
    private static final int BORDER_HI = 0x2BFFFFFF;
    private static final int TXT_0 = 0xFFF5F6F8;
    private static final int TXT_1 = 0xFF969EAD;
    private static final int TXT_2 = 0xFF5D6575;
    private static final int ACCENT = 0xFFE5383B;

    private ProjectRepository repo;
    private float dp;

    private boolean heroIs3D = true;
    private String heroRatio = "16:9";
    private String activeTab = "home";

    private TextView heroHeading, heroCaption, he3D, he2D;
    private LinearLayout screenHome, screenTemplates, screenProjects, screenSettings;
    private LinearLayout homeProjectsList, allProjectsList, exportsVaultList;
    private TextView homeProjCount;
    private final ImageView[] navIcons = new ImageView[4];
    private final TextView[] navLabels = new TextView[4];
    private final String[] tabKeys = {"home", "templates", "projects", "settings"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(BG_0);
        getWindow().setNavigationBarColor(BG_0);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        dp = getResources().getDisplayMetrics().density;
        repo = new ProjectRepository(this);
        setContentView(buildRoot());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshProjectLists();
    }

    private View buildRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_0);

        // 1. CLEAN TOP BAR (matching index.html .topbar)
        LinearLayout topbar = new LinearLayout(this);
        topbar.setOrientation(LinearLayout.HORIZONTAL);
        topbar.setGravity(Gravity.CENTER_VERTICAL);
        topbar.setPadding(d(16), d(14), d(16), d(12));
        topbar.setBackgroundColor(BG_0);

        ImageView brandMark = new ImageView(this);
        brandMark.setImageDrawable(VectorIcons.create("kineplot_logo", TXT_0, dp));
        brandMark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        brandMark.setPadding(d(6), d(6), d(6), d(6));
        brandMark.setBackground(makeBg(SURF_2, BORDER_HI, 10));
        topbar.addView(brandMark, lpFixed(32, 32, 0, 0, 10, 0));

        TextView brandTitle = new TextView(this);
        SpannableString kpSpan = new SpannableString("KinePlot");
        kpSpan.setSpan(new ForegroundColorSpan(TXT_0), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        kpSpan.setSpan(new ForegroundColorSpan(ACCENT), 4, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        kpSpan.setSpan(new StyleSpan(Typeface.BOLD_ITALIC), 4, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        brandTitle.setText(kpSpan);
        brandTitle.setTextSize(19);
        brandTitle.setTypeface(Typeface.DEFAULT_BOLD);
        brandTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topbar.addView(brandTitle);

        ImageView searchBtn = makeTopIcon("search", () -> switchTab("templates"));
        topbar.addView(searchBtn, lpFixed(34, 34, 0, 0, 8, 0));
        ImageView guideBtn = makeTopIcon("sun", () -> switchTab("settings"));
        topbar.addView(guideBtn, lpFixed(34, 34, 0, 0, 0, 0));
        root.addView(topbar);

        // 2. MAIN SCROLL AREA (4 switchable screens)
        FrameLayout bodyHost = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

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
        bodyHost.addView(scroll);
        FrameLayout overlayHost = new FrameLayout(this);
        scroll.setPadding(0, 0, 0, d(86));
        scroll.setClipToPadding(false);
        overlayHost.addView(bodyHost, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 3. EXACT FLOATING PILL NAVIGATION DOCK (matching index.html .nav-bar: 22dp radius, 60dp height, hairline border!)
        LinearLayout navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setGravity(Gravity.CENTER_VERTICAL);
        navBar.setBackground(makeBg(0xEB111318, BORDER_HI, 22));
        navBar.setElevation(12f * dp);
        navBar.setPadding(d(8), d(6), d(8), d(6));

        navBar.addView(makeNavItem(0, "home", "Home"));
        navBar.addView(makeNavItem(1, "templates", "Templates"));

        // Center Crimson Floating Plus Button (.nav-plus)
        FrameLayout plusWrap = new FrameLayout(this);
        plusWrap.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView navPlus = new ImageView(this);
        navPlus.setImageDrawable(VectorIcons.create("plus", Color.WHITE, dp));
        navPlus.setScaleType(ImageView.ScaleType.FIT_CENTER);
        navPlus.setPadding(d(11), d(11), d(11), d(11));
        navPlus.setBackground(makeBg(ACCENT, 0x44FF8A80, 14));
        navPlus.setOnClickListener(v -> promptNewProject());
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(d(46), d(40));
        plp.gravity = Gravity.CENTER;
        plusWrap.addView(navPlus, plp);
        navBar.addView(plusWrap);

        navBar.addView(makeNavItem(2, "folder", "Projects"));
        navBar.addView(makeNavItem(3, "settings", "Settings"));
        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(60));
        navLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        navLp.setMargins(d(16), 0, d(16), d(14));
        overlayHost.addView(navBar, navLp);
        root.addView(overlayHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        switchTab("home");
        return root;
    }

    private LinearLayout buildHomeScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // STUDIO HERO CARD (.studio-hero + live animated HeroAmbientView!)
        FrameLayout heroFrame = new FrameLayout(this);
        heroFrame.setBackground(makeBg(0xFF101218, BORDER_HI, 20));
        heroFrame.setClipToOutline(true);
        HeroAmbientView ambient = new HeroAmbientView(this);
        heroFrame.addView(ambient, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(d(16), d(16), d(16), d(16));

        // Hero Top: BOARD STUDIO + [3D Cinema | 2D Canvas]
        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        TextView tag = new TextView(this);
        tag.setText("BOARD STUDIO");
        tag.setTextColor(TXT_1);
        tag.setTextSize(10f);
        tag.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tag.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroTop.addView(tag);

        LinearLayout engPill = new LinearLayout(this);
        engPill.setOrientation(LinearLayout.HORIZONTAL);
        engPill.setPadding(d(3), d(3), d(3), d(3));
        engPill.setBackground(makeBg(0xFF090A0D, BORDER, 10));
        he3D = makeSmallPill("3D Cinema", SURF_3, TXT_0);
        he2D = makeSmallPill("2D Canvas", 0, TXT_1);
        he3D.setOnClickListener(v -> setHeroEngine(true));
        he2D.setOnClickListener(v -> setHeroEngine(false));
        engPill.addView(he3D);
        engPill.addView(he2D);
        heroTop.addView(engPill);
        hero.addView(heroTop);

        heroHeading = new TextView(this);
        heroHeading.setText("Start a 3D board");
        heroHeading.setTextColor(TXT_0);
        heroHeading.setTextSize(22);
        heroHeading.setTypeface(Typeface.DEFAULT_BOLD);
        heroHeading.setPadding(0, d(12), 0, d(3));
        hero.addView(heroHeading);

        heroCaption = new TextView(this);
        heroCaption.setText("Depth camera, pinlight shadows & animated threads.");
        heroCaption.setTextColor(TXT_1);
        heroCaption.setTextSize(12.5f);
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
            rBtns[i].setTextSize(11f);
            rBtns[i].setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            rBtns[i].setPadding(d(12), d(6), d(12), d(6));
            rBtns[i].setTextColor(act ? Color.WHITE : TXT_1);
            rBtns[i].setBackground(makeBg(act ? 0x22FFFFFF : 0x0AFFFFFF, act ? 0x4DFFFFFF : BORDER, 9));
            rBtns[i].setOnClickListener(v -> {
                heroRatio = ratios[idx];
                for (int j = 0; j < 4; j++) {
                    boolean a = (j == idx);
                    rBtns[j].setTextColor(a ? Color.WHITE : TXT_1);
                    rBtns[j].setBackground(makeBg(a ? 0x22FFFFFF : 0x0AFFFFFF, a ? 0x4DFFFFFF : BORDER, 9));
                }
            });
            ratioRow.addView(rBtns[i], lpWrap(0, 0, 7, 14));
        }
        hero.addView(ratioRow);

        // Hero Actions: Crisp White "+ New Project" + Ghost "Demo"
        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout mainBtn = new LinearLayout(this);
        mainBtn.setOrientation(LinearLayout.HORIZONTAL);
        mainBtn.setGravity(Gravity.CENTER);
        mainBtn.setBackground(makeBg(TXT_0, 0, 13));

        TextView pBadge = new TextView(this);
        pBadge.setText("+"); pBadge.setTextColor(Color.WHITE); pBadge.setTextSize(14);
        pBadge.setTypeface(Typeface.DEFAULT_BOLD); pBadge.setGravity(Gravity.CENTER);
        pBadge.setBackground(makeBg(ACCENT, 0, 6));
        mainBtn.addView(pBadge, lpFixed(20, 20, 0, 0, 8, 0));

        TextView mainTxt = new TextView(this);
        mainTxt.setText("New Project"); mainTxt.setTextColor(BG_0); mainTxt.setTextSize(14); mainTxt.setTypeface(Typeface.DEFAULT_BOLD);
        mainBtn.addView(mainTxt);
        mainBtn.setOnClickListener(v -> promptNewProject());

        LinearLayout.LayoutParams mainLp = new LinearLayout.LayoutParams(0, d(46), 1f);
        mainLp.rightMargin = d(8);
        acts.addView(mainBtn, mainLp);

        TextView demoBtn = new TextView(this);
        demoBtn.setText("3D Demo");
        demoBtn.setTextColor(TXT_0); demoBtn.setTextSize(13); demoBtn.setTypeface(Typeface.DEFAULT_BOLD);
        demoBtn.setGravity(Gravity.CENTER); demoBtn.setPadding(d(16), 0, d(16), 0);
        demoBtn.setBackground(makeBg(0x0DFFFFFF, BORDER_HI, 13));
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
        bento.addView(makeBentoTile("folder", "Vault", () -> switchTab("projects")), lpBento(4, 0));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.bottomMargin = d(20);
        col.addView(bento, blp);

        // Recent Projects Header
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        secRow.setGravity(Gravity.CENTER_VERTICAL);
        secRow.setPadding(d(2), 0, d(2), d(10));

        TextView secH = new TextView(this);
        secH.setText("Recent Boards"); secH.setTextColor(TXT_0); secH.setTextSize(15.5f); secH.setTypeface(Typeface.DEFAULT_BOLD);
        secRow.addView(secH, lpWrap(0, 0, 8, 0));

        homeProjCount = new TextView(this);
        homeProjCount.setText("0"); homeProjCount.setTextColor(TXT_1); homeProjCount.setTextSize(11);
        homeProjCount.setTypeface(Typeface.MONOSPACE); homeProjCount.setPadding(d(8), d(2), d(8), d(2));
        homeProjCount.setBackground(makeBg(SURF_2, BORDER, 99));
        secRow.addView(homeProjCount);
        col.addView(secRow);

        homeProjectsList = new LinearLayout(this);
        homeProjectsList.setOrientation(LinearLayout.VERTICAL);
        col.addView(homeProjectsList);
        return col;
    }

    private LinearLayout buildTemplatesScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView h = new TextView(this);
        h.setText("Studio Templates"); h.setTextColor(TXT_0); h.setTextSize(18); h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, d(4), 0, d(10));
        col.addView(h);

        EditText searchEt = new EditText(this);
        searchEt.setHint("Search templates (True Crime, Blueprint, 9:16...)");
        searchEt.setTextColor(TXT_0); searchEt.setHintTextColor(TXT_2); searchEt.setTextSize(13f);
        searchEt.setSingleLine(true);
        searchEt.setPadding(d(14), d(10), d(14), d(10));
        searchEt.setBackground(makeBg(SURF_1, BORDER_HI, 12));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = d(10);
        col.addView(searchEt, slp);

        android.widget.HorizontalScrollView catScroll = new android.widget.HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] cats = {"All", "True Crime", "Finance", "Shorts 9:16", "Minimal"};
        final String[] activeCat = {"All"};
        TextView[] catChips = new TextView[cats.length];

        LinearLayout listWrap = new LinearLayout(this);
        listWrap.setOrientation(LinearLayout.VERTICAL);

        String[][] tpls = {
                {"Harbour Syndicate", "True Crime Corkboard • 7 Layers • 4 Camera KFs", "cork", "16:9", "True Crime"},
                {"Offshore Blueprint", "Financial Investigation • Dark Blueprint Grid", "blueprint", "16:9", "Finance"},
                {"Cold Case Chalkboard", "Documentary Timeline • Chalkboard Surface", "chalkboard", "16:9", "True Crime"},
                {"Corporate Conspiracy", "Shell Company Network • Dark Detective Grid", "dark_grid", "16:9", "Finance"},
                {"9:16 Viral Case Short", "Vertical Reels / YouTube Shorts 3D Board", "cork", "9:16", "Shorts 9:16"},
                {"9:16 Finance Breakdown", "Vertical Blueprint Explainer • 1080×1920", "blueprint", "9:16", "Shorts 9:16"},
                {"Studio Black Documentary", "High-Contrast Minimalist 3D Board", "studio_black", "16:9", "Minimal"},
                {"Blank 3D Studio", "Clean Dark Detective Grid • Start Fresh", "dark_grid", "16:9", "Minimal"}
        };

        Runnable renderList = () -> {
            listWrap.removeAllViews();
            String q = searchEt.getText().toString().trim().toLowerCase(Locale.US);
            for (String[] t : tpls) {
                if (!"All".equals(activeCat[0]) && !activeCat[0].equals(t[4])) continue;
                if (!q.isEmpty() && !t[0].toLowerCase(Locale.US).contains(q) && !t[1].toLowerCase(Locale.US).contains(q)) continue;

                ProjectModel.Project previewProj = "Blank 3D Studio".equals(t[0])
                        ? ProjectModel.Project.createBlankTemplate(t[0])
                        : ProjectModel.Project.createHarbourSyndicateTemplate();
                previewProj.boardStyle = t[2]; previewProj.aspect = t[3];

                LinearLayout c = new LinearLayout(this);
                c.setOrientation(LinearLayout.VERTICAL);
                c.setBackground(makeBg(SURF_1, BORDER_HI, 16));
                c.setClipToOutline(true);
                c.addView(new BoardThumbView(this, previewProj), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(112)));

                LinearLayout foot = new LinearLayout(this);
                foot.setOrientation(LinearLayout.VERTICAL);
                foot.setPadding(d(13), d(10), d(13), d(12));
                TextView tt = new TextView(this);
                tt.setText(t[0]); tt.setTextColor(TXT_0); tt.setTextSize(14.5f); tt.setTypeface(Typeface.DEFAULT_BOLD);
                TextView ts = new TextView(this);
                ts.setText(t[1]); ts.setTextColor(TXT_1); ts.setTextSize(11f); ts.setPadding(0, d(2), 0, 0);
                foot.addView(tt); foot.addView(ts);
                c.addView(foot);
                c.setOnClickListener(v -> {
                    ProjectModel.Project p = "Blank 3D Studio".equals(t[0])
                            ? ProjectModel.Project.createBlankTemplate("New 3D Board")
                            : ProjectModel.Project.createHarbourSyndicateTemplate();
                    p.title = t[0]; p.boardStyle = t[2]; p.aspect = t[3];
                    p.resolution = AppSettings.getDefaultRes(this);
                    p.fps = AppSettings.getDefaultFps(this);
                    repo.saveProject(p);
                    openStudio(p.id);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = d(10);
                listWrap.addView(c, lp);
            }
        };

        for (int i = 0; i < cats.length; i++) {
            final int idx = i;
            catChips[i] = makeSmallPill(cats[i], i == 0 ? SURF_3 : SURF_1, i == 0 ? TXT_0 : TXT_1);
            catChips[i].setPadding(d(12), d(6), d(12), d(6));
            catChips[i].setOnClickListener(v -> {
                activeCat[0] = cats[idx];
                for (int j = 0; j < cats.length; j++) {
                    catChips[j].setBackground(makeBg(j == idx ? SURF_3 : SURF_1, j == idx ? BORDER_HI : BORDER, 9));
                    catChips[j].setTextColor(j == idx ? TXT_0 : TXT_1);
                }
                renderList.run();
            });
            catRow.addView(catChips[i], lpWrap(0, 0, 6, 12));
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

    private LinearLayout buildProjectsScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView h = new TextView(this);
        h.setText("Projects & Exports Vault"); h.setTextColor(TXT_0); h.setTextSize(18); h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, d(4), 0, d(10));
        col.addView(h);

        allProjectsList = new LinearLayout(this);
        allProjectsList.setOrientation(LinearLayout.VERTICAL);
        col.addView(allProjectsList);

        TextView vh = new TextView(this);
        vh.setText("Rendered MP4 Vault (Downloads/KinePlot)"); vh.setTextColor(0xFF4CC2FF); vh.setTextSize(13.5f); vh.setTypeface(Typeface.DEFAULT_BOLD);
        vh.setPadding(0, d(14), 0, d(8));
        col.addView(vh);

        exportsVaultList = new LinearLayout(this);
        exportsVaultList.setOrientation(LinearLayout.VERTICAL);
        col.addView(exportsVaultList);
        return col;
    }

    private LinearLayout buildSettingsScreen() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView h = new TextView(this);
        h.setText("Studio Settings & Engine"); h.setTextColor(TXT_0); h.setTextSize(18); h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, d(4), 0, d(12));
        col.addView(h);

        // Interactive Default Export Settings
        addSettingChoiceCard(col, "Default Export Resolution", new String[]{"720p", "1080p", "1440p"},
                AppSettings.getDefaultRes(this) == 720 ? 0 : (AppSettings.getDefaultRes(this) == 1440 ? 2 : 1),
                idx -> AppSettings.setDefaultRes(this, idx == 0 ? 720 : (idx == 2 ? 1440 : 1080)));

        addSettingChoiceCard(col, "Default Frame Rate", new String[]{"24 fps", "30 fps", "60 fps"},
                AppSettings.getDefaultFps(this) == 24 ? 0 : (AppSettings.getDefaultFps(this) == 60 ? 2 : 1),
                idx -> AppSettings.setDefaultFps(this, idx == 0 ? 24 : (idx == 2 ? 60 : 30)));

        String th = AppSettings.getDefaultThermal(this);
        addSettingChoiceCard(col, "Thermal Export Pacing", new String[]{"Cool", "Balanced", "Fast"},
                "cool".equals(th) ? 0 : ("fast".equals(th) ? 2 : 1),
                idx -> AppSettings.setDefaultThermal(this, idx == 0 ? "cool" : (idx == 2 ? "fast" : "balanced")));

        addSettingChoiceCard(col, "Auto-Keyframe Camera", new String[]{"ON", "OFF"},
                AppSettings.getAutoKf(this) ? 0 : 1, idx -> AppSettings.setAutoKf(this, idx == 0));

        addSettingChoiceCard(col, "Procedural Documentary SFX", new String[]{"ON", "OFF"},
                AppSettings.getSfxEnabled(this) ? 0 : 1, idx -> AppSettings.setSfxEnabled(this, idx == 0));

        addSettingChoiceCard(col, "Timeline Snap-to-Grid", new String[]{"ON", "OFF"},
                AppSettings.getSnapEnabled(this) ? 0 : 1, idx -> AppSettings.setSnapEnabled(this, idx == 0));

        // Clear Cache Button
        TextView clrCache = new TextView(this);
        clrCache.setText("Clear Temporary Export Cache");
        clrCache.setTextColor(0xFFFF8A80); clrCache.setTextSize(13f); clrCache.setTypeface(Typeface.DEFAULT_BOLD);
        clrCache.setGravity(Gravity.CENTER); clrCache.setPadding(d(14), d(12), d(14), d(12));
        clrCache.setBackground(makeBg(0x1EE5383B, 0x44E5383B, 14));
        clrCache.setOnClickListener(v -> {
            int del = 0;
            File[] fs = getCacheDir().listFiles();
            if (fs != null) for (File f : fs) if (f.isFile() && f.delete()) del++;
            Toast.makeText(this, "Cleared " + del + " temporary cache files", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = d(12);
        col.addView(clrCache, clp);

        long totalRamMB = 4096;
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) { am.getMemoryInfo(mi); totalRamMB = mi.totalMem / (1024L * 1024L); }
        } catch (Exception ignored) {}

        LinearLayout hwCard = new LinearLayout(this);
        hwCard.setOrientation(LinearLayout.VERTICAL); hwCard.setPadding(d(14), d(12), d(14), d(12));
        hwCard.setBackground(makeBg(SURF_1, BORDER, 14));
        TextView hwK = new TextView(this); hwK.setText("NATIVE HARDWARE ENGINE • v6.0.0"); hwK.setTextColor(0xFF4CC2FF); hwK.setTextSize(10.5f); hwK.setTypeface(Typeface.MONOSPACE);
        TextView hwV = new TextView(this);
        hwV.setText(totalRamMB + " MB RAM • " + Runtime.getRuntime().availableProcessors() + " Cores • Zero-Copy MediaCodec Surface + MediaMuxer (2GB+ Ready)");
        hwV.setTextColor(TXT_1); hwV.setTextSize(12f); hwV.setPadding(0, d(4), 0, 0);
        hwCard.addView(hwK); hwCard.addView(hwV);
        col.addView(hwCard);
        return col;
    }

    private interface IntPick { void pick(int i); }
    private void addSettingChoiceCard(LinearLayout parent, String title, String[] opts, int defIdx, IntPick cb) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL); card.setPadding(d(14), d(11), d(14), d(11));
        card.setBackground(makeBg(SURF_1, BORDER, 14));
        TextView t = new TextView(this); t.setText(title); t.setTextColor(TXT_0); t.setTextSize(13f); t.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(t, lpWrap(0, 0, 0, 8));
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] pills = new TextView[opts.length];
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            pills[i] = makeSmallPill(opts[i], i == defIdx ? SURF_3 : BG_0, i == defIdx ? TXT_0 : TXT_1);
            pills[i].setPadding(d(12), d(6), d(12), d(6));
            if (i == defIdx) pills[i].setBackground(makeBg(SURF_3, BORDER_HI, 9));
            pills[i].setOnClickListener(v -> {
                for (int j = 0; j < pills.length; j++) {
                    pills[j].setBackground(makeBg(j == idx ? SURF_3 : BG_0, j == idx ? BORDER_HI : BORDER, 9));
                    pills[j].setTextColor(j == idx ? TXT_0 : TXT_1);
                }
                cb.pick(idx);
            });
            row.addView(pills[i], lpWrap(0, 0, 6, 0));
        }
        card.addView(row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = d(8);
        parent.addView(card, lp);
    }

    private void switchTab(String key) {
        activeTab = key;
        screenHome.setVisibility("home".equals(key) ? View.VISIBLE : View.GONE);
        screenTemplates.setVisibility("templates".equals(key) ? View.VISIBLE : View.GONE);
        screenProjects.setVisibility("projects".equals(key) ? View.VISIBLE : View.GONE);
        screenSettings.setVisibility("settings".equals(key) ? View.VISIBLE : View.GONE);
        String[] iconNames = {"home", "templates", "folder", "settings"};
        for (int i = 0; i < 4; i++) {
            boolean act = tabKeys[i].equals(key);
            navIcons[i].setImageDrawable(VectorIcons.create(iconNames[i], act ? TXT_0 : TXT_2, dp));
            navLabels[i].setTextColor(act ? TXT_0 : TXT_2);
        }
    }

    private void setHeroEngine(boolean is3D) {
        heroIs3D = is3D;
        he3D.setBackground(makeBg(is3D ? SURF_3 : 0, 0, 7)); he3D.setTextColor(is3D ? TXT_0 : TXT_1);
        he2D.setBackground(makeBg(!is3D ? SURF_3 : 0, 0, 7)); he2D.setTextColor(!is3D ? TXT_0 : TXT_1);
        heroHeading.setText(is3D ? "Start a 3D board" : "Start a 2D board");
        heroCaption.setText(is3D
                ? "Depth camera, pinlight shadows & animated threads."
                : "Crisp flat vector boards, fast cuts & clean motion.");
    }

    private void refreshProjectLists() {
        List<ProjectModel.Project> list = repo.listProjects();
        if (homeProjCount != null) homeProjCount.setText(String.valueOf(list.size()));
        populateProjectContainer(homeProjectsList, list, 6);
        populateProjectContainer(allProjectsList, list, 999);
        refreshExportsVault();
    }

    private void refreshExportsVault() {
        if (exportsVaultList == null) return;
        exportsVaultList.removeAllViews();
        List<ExportsVault.ExportItem> items = ExportsVault.listExports(this);
        if (items.isEmpty()) {
            TextView emp = new TextView(this);
            emp.setText("No rendered MP4 exports yet. Export a board to see it here!");
            emp.setTextColor(TXT_2); emp.setTextSize(12); emp.setPadding(d(4), d(6), d(4), d(12));
            exportsVaultList.addView(emp);
            return;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM • HH:mm", Locale.US);
        for (ExportsVault.ExportItem item : items) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(d(12), d(11), d(10), d(11));
            card.setBackground(makeBg(SURF_1, BORDER, 14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = d(8);
            card.setLayoutParams(lp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView t = new TextView(this);
            t.setText(item.name); t.setTextColor(TXT_0); t.setTextSize(13f); t.setSingleLine(true); t.setTypeface(Typeface.DEFAULT_BOLD);
            TextView m = new TextView(this);
            m.setText(String.format(Locale.US, "%.1f MB • %s", item.sizeBytes / (1024f * 1024f), sdf.format(new Date(item.dateAddedMs))));
            m.setTextColor(TXT_1); m.setTextSize(10.5f);
            info.addView(t); info.addView(m);
            card.addView(info);

            TextView playBtn = makeSmallPill("▶ Play", SURF_3, TXT_0);
            playBtn.setOnClickListener(v -> {
                try {
                    Intent view = new Intent(Intent.ACTION_VIEW);
                    view.setDataAndType(item.uri, "video/mp4");
                    view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(view);
                } catch (Exception e) { Toast.makeText(this, "No video player found", Toast.LENGTH_SHORT).show(); }
            });
            card.addView(playBtn, lpWrap(6, 0, 5, 0));

            TextView shBtn = makeSmallPill("Share", 0xFF172B22, 0xFF4ADE80);
            shBtn.setOnClickListener(v -> {
                Intent sh = new Intent(Intent.ACTION_SEND);
                sh.setType("video/mp4"); sh.putExtra(Intent.EXTRA_STREAM, item.uri);
                sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(sh, "Share MP4"));
            });
            card.addView(shBtn, lpWrap(0, 0, 0, 0));
            exportsVaultList.addView(card);
        }
    }

    private void populateProjectContainer(LinearLayout container, List<ProjectModel.Project> list, int limit) {
        if (container == null) return;
        container.removeAllViews();
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM • HH:mm", Locale.US);
        int count = Math.min(limit, list.size());
        for (int i = 0; i < count; i++) {
            ProjectModel.Project p = list.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(d(12), d(12), d(12), d(12));
            card.setBackground(makeBg(SURF_1, BORDER, 16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = d(9);
            card.setLayoutParams(lp);

            FrameLayout thumbFrame = new FrameLayout(this);
            thumbFrame.setBackground(makeBg(SURF_2, BORDER_HI, 10));
            thumbFrame.setClipToOutline(true);
            thumbFrame.addView(new BoardThumbView(this, p), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            card.addView(thumbFrame, lpFixed(78, 48, 0, 0, 12, 0));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView t = new TextView(this);
            t.setText(p.title); t.setTextColor(TXT_0); t.setTextSize(14.5f); t.setSingleLine(true); t.setTypeface(Typeface.DEFAULT_BOLD);
            TextView meta = new TextView(this);
            meta.setText(String.format(Locale.US, "%dp • %s • %.0fs • %d layers • %s",
                    p.resolution, p.is3D ? "3D" : "2D", p.durationSec, p.elements.size(), sdf.format(new Date(p.updatedAt))));
            meta.setTextColor(TXT_1); meta.setTextSize(11f); meta.setPadding(0, d(2), 0, 0);
            info.addView(t); info.addView(meta);
            card.addView(info);

            ImageView delBtn = new ImageView(this);
            delBtn.setImageDrawable(VectorIcons.create("delete", 0xFFF24C4F, dp));
            delBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
            delBtn.setPadding(d(7), d(7), d(7), d(7));
            delBtn.setBackground(makeBg(0x20E5383B, 0x33E5383B, 10));
            delBtn.setOnClickListener(v -> confirmDelete(p));
            card.addView(delBtn, lpFixed(34, 34, 8, 0, 0, 0));

            card.setOnClickListener(v -> openStudio(p.id));
            container.addView(card);
        }
    }

    private void launchDemo(String aspect, boolean is3D) {
        ProjectModel.Project p = ProjectModel.Project.createHarbourSyndicateTemplate();
        p.aspect = aspect; p.is3D = is3D;
        repo.saveProject(p);
        openStudio(p.id);
    }

    private void promptNewProject() {
        Dialog dlg = new Dialog(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawable(makeBg(SURF_1, BORDER_HI, 22));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(SURF_1);
        sheet.setPadding(d(18), d(14), d(18), d(22));

        // Grab pill
        LinearLayout gWrap = new LinearLayout(this); gWrap.setGravity(Gravity.CENTER); gWrap.setPadding(0, 0, 0, d(12));
        View gp = new View(this); gp.setBackground(makeBg(0x33FFFFFF, 0, 99));
        gWrap.addView(gp, lpFixed(36, 4, 0, 0, 0, 0));
        sheet.addView(gWrap);

        TextView hdr = new TextView(this);
        hdr.setText("Create New Board"); hdr.setTextColor(TXT_0); hdr.setTextSize(17); hdr.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(hdr, lpWrap(0, 0, 0, 12));

        EditText titleEt = new EditText(this);
        titleEt.setHint("Board title (e.g. Case File #12)");
        titleEt.setTextColor(TXT_0); titleEt.setHintTextColor(TXT_2); titleEt.setTextSize(14f);
        titleEt.setSingleLine(true); titleEt.setPadding(d(14), d(11), d(14), d(11));
        titleEt.setBackground(makeBg(BG_0, BORDER_HI, 12));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = d(12);
        sheet.addView(titleEt, tlp);

        final boolean[] pick3D = {heroIs3D};
        final String[] pickRatio = {heroRatio};
        final int[] pickTpl = {0}; // 0=Blank, 1=Harbour, 2=Blueprint

        addSettingChoiceCard(sheet, "Engine Mode", new String[]{"3D Cinema", "2D Canvas"}, pick3D[0] ? 0 : 1, i -> pick3D[0] = (i == 0));
        String[] rOpts = {"16:9", "9:16", "1:1", "21:9"};
        int rIdx = 0; for (int i = 0; i < rOpts.length; i++) if (rOpts[i].equals(heroRatio)) rIdx = i;
        addSettingChoiceCard(sheet, "Aspect Ratio", rOpts, rIdx, i -> pickRatio[0] = rOpts[i]);
        addSettingChoiceCard(sheet, "Starting Board", new String[]{"Blank Grid", "True Crime 3D", "Blueprint"}, 0, i -> pickTpl[0] = i);

        TextView createBtn = new TextView(this);
        createBtn.setText("Create & Open Studio →");
        createBtn.setTextColor(BG_0); createBtn.setTextSize(14.5f); createBtn.setTypeface(Typeface.DEFAULT_BOLD);
        createBtn.setGravity(Gravity.CENTER); createBtn.setPadding(d(14), d(13), d(14), d(13));
        createBtn.setBackground(makeBg(TXT_0, 0, 13));
        createBtn.setOnClickListener(v -> {
            String nm = titleEt.getText().toString().trim();
            ProjectModel.Project p = (pickTpl[0] == 0)
                    ? ProjectModel.Project.createBlankTemplate(nm.isEmpty() ? "New 3D Board" : nm)
                    : ProjectModel.Project.createHarbourSyndicateTemplate();
            if (!nm.isEmpty()) p.title = nm;
            if (pickTpl[0] == 2) p.boardStyle = "blueprint";
            p.aspect = pickRatio[0];
            p.is3D = pick3D[0];
            p.resolution = AppSettings.getDefaultRes(this);
            p.fps = AppSettings.getDefaultFps(this);
            repo.saveProject(p);
            dlg.dismiss();
            openStudio(p.id);
        });
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = d(6);
        sheet.addView(createBtn, btnLp);

        dlg.setContentView(sheet);
        dlg.show();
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
        tile.setBackground(makeBg(SURF_1, BORDER, 16));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, TXT_0, dp));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setPadding(d(8), d(8), d(8), d(8));
        ic.setBackground(makeBg(SURF_2, BORDER, 10));
        tile.addView(ic, lpFixed(34, 34, 0, 0, 0, 6));
        TextView tv = new TextView(this);
        tv.setText(label); tv.setTextColor(TXT_1); tv.setTextSize(10.5f); tv.setTypeface(Typeface.DEFAULT_BOLD); tv.setSingleLine(true);
        tile.addView(tv);
        tile.setOnClickListener(v -> onClick.run());
        return tile;
    }

    private View makeNavItem(int idx, String iconName, String label) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, TXT_2, dp));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setLayoutParams(new LinearLayout.LayoutParams(d(20), d(20)));
        TextView lb = new TextView(this);
        lb.setText(label); lb.setTextColor(TXT_2); lb.setTextSize(10f); lb.setPadding(0, d(2), 0, 0);
        navIcons[idx] = ic; navLabels[idx] = lb;
        col.addView(ic); col.addView(lb);
        col.setOnClickListener(v -> switchTab(tabKeys[idx]));
        return col;
    }

    private ImageView makeTopIcon(String iconName, Runnable onClick) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(VectorIcons.create(iconName, TXT_0, dp));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(d(8), d(8), d(8), d(8));
        iv.setBackground(makeBg(SURF_2, BORDER, 99));
        iv.setOnClickListener(v -> onClick.run());
        return iv;
    }

    private TextView makeSmallPill(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextColor(fg); tv.setTextSize(10.5f); tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(d(9), d(4), d(9), d(4));
        tv.setBackground(makeBg(bg, 0, 7));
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

    private LinearLayout.LayoutParams lpWrap(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(l), d(t), d(r), d(b));
        return lp;
    }

    private LinearLayout.LayoutParams lpBento(int l, int r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(d(l), 0, d(r), 0);
        return lp;
    }

    private int d(int v) { return Math.round(v * dp); }
}
