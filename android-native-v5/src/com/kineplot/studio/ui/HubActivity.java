package com.kineplot.studio.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.ProjectRepository;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * KinePlot Studio 3D Native Hub (v5.4) — Pixel-matched to the Web App Hub UI:
 * - KP Brand Header + STUDIO 3D pill
 * - Hero Create Card with 16:9 / 9:16 / 1:1 aspect ratio chips & crisp white "+ New Investigation" CTA
 * - 4-Tile Quick Studio Bento Row (New 3D, Harbour, Blank, Templates)
 * - Recent Projects list with count badge, aspect tag, and crisp vector delete icon
 */
public class HubActivity extends Activity {

    private ProjectRepository repo;
    private LinearLayout projectListContainer;
    private TextView projectCountBadge;
    private String selectedAspect = "16:9";
    private float dp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(0xFF090A0D);
        getWindow().setNavigationBarColor(0xFF090A0D);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        dp = getResources().getDisplayMetrics().density;
        repo = new ProjectRepository(this);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshProjects();
    }

    private View buildUi() {
        ScrollView outerScroll = new ScrollView(this);
        outerScroll.setBackgroundColor(0xFF090A0D);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(d(16), d(18), d(16), d(24));

        // 1. TOP BRAND HEADER (KP Logo Badge + KinePlot + STUDIO 3D)
        LinearLayout brandBar = new LinearLayout(this);
        brandBar.setOrientation(LinearLayout.HORIZONTAL);
        brandBar.setGravity(Gravity.CENTER_VERTICAL);
        brandBar.setPadding(0, 0, 0, d(16));

        TextView kpLogo = new TextView(this);
        kpLogo.setText("KP");
        kpLogo.setTextColor(Color.WHITE);
        kpLogo.setTextSize(14);
        kpLogo.setTypeface(Typeface.DEFAULT_BOLD);
        kpLogo.setGravity(Gravity.CENTER);
        kpLogo.setBackground(makeBg(0xFFE53935, 0xFFFF6B6B, 10));
        brandBar.addView(kpLogo, lpFixed(34, 34, 0, 0, 10, 0));

        LinearLayout nameCol = new LinearLayout(this);
        nameCol.setOrientation(LinearLayout.VERTICAL);
        nameCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView brandTitle = new TextView(this);
        brandTitle.setText("KinePlot");
        brandTitle.setTextColor(0xFFF5F6F8);
        brandTitle.setTextSize(19);
        brandTitle.setTypeface(Typeface.DEFAULT_BOLD);
        nameCol.addView(brandTitle);
        TextView brandSub = new TextView(this);
        brandSub.setText("3D DETECTIVE BOARD STUDIO");
        brandSub.setTextColor(0xFF8B95A8);
        brandSub.setTextSize(9.5f);
        brandSub.setTypeface(Typeface.MONOSPACE);
        nameCol.addView(brandSub);
        brandBar.addView(nameCol);

        TextView verPill = new TextView(this);
        verPill.setText("v5.4 NATIVE");
        verPill.setTextColor(0xFF64B5F6);
        verPill.setTextSize(10f);
        verPill.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        verPill.setPadding(d(10), d(5), d(10), d(5));
        verPill.setBackground(makeBg(0xFF121B2A, 0xFF233856, 99));
        brandBar.addView(verPill);
        root.addView(brandBar);

        // 2. HERO CREATE CARD (matching index.html .hero-card)
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(d(16), d(16), d(16), d(16));
        hero.setBackground(makeBg(0xFF12151E, 0xFF23293A, 20));

        TextView heroEyebrow = new TextView(this);
        heroEyebrow.setText("PRO 3D WORKSPACE • ZERO-COPY HW ENGINE");
        heroEyebrow.setTextColor(0xFFFF8A80);
        heroEyebrow.setTextSize(9.5f);
        heroEyebrow.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        hero.addView(heroEyebrow);

        TextView heroTitle = new TextView(this);
        heroTitle.setText("Create Your Next 3D Board");
        heroTitle.setTextColor(0xFFF5F6F8);
        heroTitle.setTextSize(20);
        heroTitle.setTypeface(Typeface.DEFAULT_BOLD);
        heroTitle.setPadding(0, d(4), 0, d(10));
        hero.addView(heroTitle);

        // Aspect Ratio Chips inside Hero Card
        LinearLayout ratioRow = new LinearLayout(this);
        ratioRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] ratios = {"16:9", "9:16", "1:1"};
        String[] ratioLabels = {"16:9 YouTube", "9:16 Shorts", "1:1 Square"};
        TextView[] ratioChips = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            ratioChips[i] = new TextView(this);
            ratioChips[i].setText(ratioLabels[i]);
            ratioChips[i].setTextSize(10.5f);
            ratioChips[i].setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            ratioChips[i].setPadding(d(10), d(6), d(10), d(6));
            boolean act = ratios[i].equals(selectedAspect);
            ratioChips[i].setTextColor(act ? Color.WHITE : 0xFF8C96AA);
            ratioChips[i].setBackground(makeBg(act ? 0xFF222A3B : 0xFF0D1017, act ? 0xFF4F5D78 : 0xFF1F2533, 10));
            ratioChips[i].setOnClickListener(v -> {
                selectedAspect = ratios[idx];
                for (int j = 0; j < 3; j++) {
                    boolean a = (j == idx);
                    ratioChips[j].setTextColor(a ? Color.WHITE : 0xFF8C96AA);
                    ratioChips[j].setBackground(makeBg(a ? 0xFF222A3B : 0xFF0D1017, a ? 0xFF4F5D78 : 0xFF1F2533, 10));
                }
            });
            ratioRow.addView(ratioChips[i], lpWrap(0, 0, 6, 14));
        }
        hero.addView(ratioRow);

        // Hero Actions Row: Big white "+ New Investigation" + Ghost "Harbour Demo"
        LinearLayout heroActs = new LinearLayout(this);
        heroActs.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout mainCta = new LinearLayout(this);
        mainCta.setOrientation(LinearLayout.HORIZONTAL);
        mainCta.setGravity(Gravity.CENTER);
        mainCta.setBackground(makeBg(0xFFF5F6F8, 0, 13));
        mainCta.setPadding(d(12), d(11), d(12), d(11));

        TextView plusBadge = new TextView(this);
        plusBadge.setText("+");
        plusBadge.setTextColor(Color.WHITE);
        plusBadge.setTextSize(14);
        plusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        plusBadge.setGravity(Gravity.CENTER);
        plusBadge.setBackground(makeBg(0xFFE53935, 0, 6));
        mainCta.addView(plusBadge, lpFixed(20, 20, 0, 0, 8, 0));

        TextView mainCtaTxt = new TextView(this);
        mainCtaTxt.setText("New Board");
        mainCtaTxt.setTextColor(0xFF090A0D);
        mainCtaTxt.setTextSize(14);
        mainCtaTxt.setTypeface(Typeface.DEFAULT_BOLD);
        mainCta.addView(mainCtaTxt);
        mainCta.setOnClickListener(v -> promptNewProject());

        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(0, d(46), 1f);
        ctaLp.rightMargin = d(8);
        heroActs.addView(mainCta, ctaLp);

        TextView demoBtn = new TextView(this);
        demoBtn.setText("3D Demo");
        demoBtn.setTextColor(0xFFE6EAF2);
        demoBtn.setTextSize(13);
        demoBtn.setTypeface(Typeface.DEFAULT_BOLD);
        demoBtn.setGravity(Gravity.CENTER);
        demoBtn.setPadding(d(16), 0, d(16), 0);
        demoBtn.setBackground(makeBg(0xFF1A1F2B, 0xFF30384B, 13));
        demoBtn.setOnClickListener(v -> {
            ProjectModel.Project p = ProjectModel.Project.createHarbourSyndicateTemplate();
            p.aspect = selectedAspect;
            repo.saveProject(p);
            openStudio(p.id);
        });
        heroActs.addView(demoBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, d(46)));
        hero.addView(heroActs);

        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroLp.bottomMargin = d(16);
        root.addView(hero, heroLp);

        // 3. 4-TILE QUICK STUDIO BENTO ROW (matching index.html .bento-4!)
        LinearLayout bento = new LinearLayout(this);
        bento.setOrientation(LinearLayout.HORIZONTAL);
        bento.addView(makeBentoTile("add", "Blank 3D", () -> {
            ProjectModel.Project p = ProjectModel.Project.createBlankTemplate("New 3D Board");
            p.aspect = selectedAspect;
            repo.saveProject(p);
            openStudio(p.id);
        }), lpBento(0, 4));
        bento.addView(makeBentoTile("layers", "True Crime", () -> {
            ProjectModel.Project p = ProjectModel.Project.createHarbourSyndicateTemplate();
            p.aspect = selectedAspect;
            repo.saveProject(p);
            openStudio(p.id);
        }), lpBento(4, 4));
        bento.addView(makeBentoTile("fx", "Blueprint", () -> {
            ProjectModel.Project p = ProjectModel.Project.createBlankTemplate("Blueprint Board");
            p.boardStyle = "blueprint"; p.aspect = selectedAspect;
            repo.saveProject(p);
            openStudio(p.id);
        }), lpBento(4, 4));
        bento.addView(makeBentoTile("project", "9:16 Reel", () -> {
            ProjectModel.Project p = ProjectModel.Project.createHarbourSyndicateTemplate();
            p.title = "Short Investigation"; p.aspect = "9:16";
            repo.saveProject(p);
            openStudio(p.id);
        }), lpBento(4, 0));

        LinearLayout.LayoutParams bentoLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bentoLp.bottomMargin = d(20);
        root.addView(bento, bentoLp);

        // 4. SECTION HEADER: Recent Projects + Count Pill
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        secRow.setGravity(Gravity.CENTER_VERTICAL);
        secRow.setPadding(d(2), 0, d(2), d(10));

        TextView secTitle = new TextView(this);
        secTitle.setText("Recent Projects");
        secTitle.setTextColor(0xFFF5F6F8);
        secTitle.setTextSize(16);
        secTitle.setTypeface(Typeface.DEFAULT_BOLD);
        secRow.addView(secTitle, lpWrap(0, 0, 8, 0));

        projectCountBadge = new TextView(this);
        projectCountBadge.setText("0");
        projectCountBadge.setTextColor(0xFF9AA5B8);
        projectCountBadge.setTextSize(11);
        projectCountBadge.setTypeface(Typeface.MONOSPACE);
        projectCountBadge.setPadding(d(8), d(2), d(8), d(2));
        projectCountBadge.setBackground(makeBg(0xFF161B26, 0xFF252D3E, 99));
        secRow.addView(projectCountBadge);
        root.addView(secRow);

        // 5. SAVED PROJECTS LIST
        projectListContainer = new LinearLayout(this);
        projectListContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(projectListContainer);

        outerScroll.addView(root);
        return outerScroll;
    }

    private View makeBentoTile(String iconName, String label, Runnable onClick) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(d(6), d(12), d(6), d(11));
        tile.setBackground(makeBg(0xFF12151E, 0xFF222838, 16));

        ImageView ic = new ImageView(this);
        ic.setImageDrawable(VectorIcons.create(iconName, 0xFFF0F3F8, dp));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ic.setPadding(d(8), d(8), d(8), d(8));
        ic.setBackground(makeBg(0xFF1B202E, 0xFF2C3448, 10));
        tile.addView(ic, lpFixed(36, 36, 0, 0, 0, 7));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(0xFFC0C9D9);
        tv.setTextSize(10.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setSingleLine(true);
        tile.addView(tv);
        tile.setOnClickListener(v -> onClick.run());
        return tile;
    }

    private void refreshProjects() {
        if (projectListContainer == null) return;
        projectListContainer.removeAllViews();
        List<ProjectModel.Project> list = repo.listProjects();
        if (projectCountBadge != null) projectCountBadge.setText(String.valueOf(list.size()));
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM • HH:mm", Locale.US);

        for (ProjectModel.Project p : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(d(14), d(13), d(12), d(13));
            card.setBackground(makeBg(0xFF12151E, 0xFF222838, 16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = d(10);
            card.setLayoutParams(lp);

            // Mini Aspect Thumb Badge
            TextView thumb = new TextView(this);
            thumb.setText(p.aspect);
            thumb.setTextColor(0xFF64B5F6);
            thumb.setTextSize(10.5f);
            thumb.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            thumb.setGravity(Gravity.CENTER);
            thumb.setBackground(makeBg(0xFF182235, 0xFF2A3B59, 10));
            card.addView(thumb, lpFixed(46, 42, 0, 0, 12, 0));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView t = new TextView(this);
            t.setText(p.title);
            t.setTextColor(0xFFF5F6F8);
            t.setTextSize(15);
            t.setSingleLine(true);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            info.addView(t);

            TextView meta = new TextView(this);
            meta.setText(String.format(Locale.US, "%dp • %s • %.0fs • %d layers • %s",
                    p.resolution, p.is3D ? "3D" : "2D", p.durationSec, p.elements.size(), sdf.format(new Date(p.updatedAt))));
            meta.setTextColor(0xFF838EA3);
            meta.setTextSize(11f);
            meta.setPadding(0, d(2), 0, 0);
            info.addView(meta);
            card.addView(info);

            ImageView delBtn = new ImageView(this);
            delBtn.setImageDrawable(VectorIcons.create("delete", 0xFFFF6B6B, dp));
            delBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
            delBtn.setPadding(d(7), d(7), d(7), d(7));
            delBtn.setBackground(makeBg(0xFF26151A, 0xFF422029, 10));
            delBtn.setOnClickListener(v -> confirmDelete(p));
            card.addView(delBtn, lpFixed(34, 34, 8, 0, 0, 0));

            card.setOnClickListener(v -> openStudio(p.id));
            projectListContainer.addView(card);
        }
    }

    private void promptNewProject() {
        EditText input = new EditText(this);
        input.setHint("Board title (e.g. Case File #12)");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0xFF7B859A);
        input.setPadding(d(16), d(12), d(16), d(12));

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("New 3D Board (" + selectedAspect + ")")
                .setView(input)
                .setPositiveButton("Create", (dlg, which) -> {
                    ProjectModel.Project p = ProjectModel.Project.createBlankTemplate(input.getText().toString());
                    p.aspect = selectedAspect;
                    repo.saveProject(p);
                    openStudio(p.id);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDelete(ProjectModel.Project p) {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Delete Project")
                .setMessage("Delete \"" + p.title + "\"?")
                .setPositiveButton("Delete", (d, w) -> {
                    repo.deleteProject(p.id);
                    Toast.makeText(this, "Deleted " + p.title, Toast.LENGTH_SHORT).show();
                    refreshProjects();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openStudio(String projectId) {
        Intent it = new Intent(this, StudioActivity.class);
        it.putExtra("project_id", projectId);
        startActivity(it);
    }

    private GradientDrawable makeBg(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(radiusDp * dp);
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
