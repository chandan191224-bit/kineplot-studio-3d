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

public class HubActivity extends Activity {

    private ProjectRepository repo;
    private LinearLayout projectListContainer;
    private float dp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(0xFF0A0D13);
        getWindow().setNavigationBarColor(0xFF0A0D13);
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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0A0D13);
        root.setPadding(d(16), d(20), d(16), d(16));

        // Top Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout brandCol = new LinearLayout(this);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        brandCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText("KinePlot Studio 3D");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        brandCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText("3D DETECTIVE BOARD STUDIO • v5.3");
        sub.setTextColor(0xFF4FC3F7);
        sub.setTextSize(10.5f);
        sub.setTypeface(Typeface.MONOSPACE);
        brandCol.addView(sub);
        header.addView(brandCol);

        TextView newBtn = makePill("+ New Board", 0xFFFFFFFF, 0xFF0A0D13, 18);
        newBtn.setOnClickListener(v -> promptNewProject());
        header.addView(newBtn);
        root.addView(header);

        // Quick Templates Section
        TextView tplHdr = makeSectionLabel("QUICK START TEMPLATES");
        root.addView(tplHdr);

        LinearLayout tplRow = new LinearLayout(this);
        tplRow.setOrientation(LinearLayout.HORIZONTAL);
        tplRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View card1 = makeTemplateCard("Harbour Syndicate", "3D True Crime • 7 Layers • 4 KFs", 0xFF151C2A, 0xFFE53935);
        card1.setOnClickListener(v -> {
            ProjectModel.Project p = ProjectModel.Project.createHarbourSyndicateTemplate();
            repo.saveProject(p);
            openStudio(p.id);
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = d(8);
        tplRow.addView(card1, lp1);

        View card2 = makeTemplateCard("Blank 3D Board", "Dark Grid • 16:9 • 1080p", 0xFF141C28, 0xFF42A5F5);
        card2.setOnClickListener(v -> {
            ProjectModel.Project p = ProjectModel.Project.createBlankTemplate("New 3D Board");
            repo.saveProject(p);
            openStudio(p.id);
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.leftMargin = d(4);
        tplRow.addView(card2, lp2);
        root.addView(tplRow);

        // Saved Projects Section
        TextView projHdr = makeSectionLabel("YOUR PROJECTS");
        root.addView(projHdr);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        projectListContainer = new LinearLayout(this);
        projectListContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(projectListContainer);
        root.addView(scroll);

        return root;
    }

    private void refreshProjects() {
        if (projectListContainer == null) return;
        projectListContainer.removeAllViews();
        List<ProjectModel.Project> list = repo.listProjects();
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM, HH:mm", Locale.US);

        for (ProjectModel.Project p : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(d(14), d(14), d(12), d(14));
            card.setBackground(makeRoundedBg(0xFF131823, 0xFF232C3F, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = d(10);
            card.setLayoutParams(lp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView t = new TextView(this);
            t.setText(p.title);
            t.setTextColor(Color.WHITE);
            t.setTextSize(16);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            info.addView(t);

            TextView meta = new TextView(this);
            meta.setText(String.format(Locale.US, "%s • %dp • %s • %.0fs • %d layers • %s",
                    p.aspect, p.resolution, p.is3D ? "3D" : "2D", p.durationSec, p.elements.size(), sdf.format(new Date(p.updatedAt))));
            meta.setTextColor(0xFF8C97AC);
            meta.setTextSize(11.5f);
            info.addView(meta);
            card.addView(info);

            android.widget.ImageView delBtn = new android.widget.ImageView(this);
            delBtn.setImageDrawable(VectorIcons.create("delete", 0xFFFF6B6B, dp));
            delBtn.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            delBtn.setPadding(d(7), d(7), d(7), d(7));
            delBtn.setBackground(makeRoundedBg(0xFF2A161C, 0xFF4A222A, 9));
            delBtn.setLayoutParams(new LinearLayout.LayoutParams(d(36), d(36)));
            delBtn.setOnClickListener(v -> confirmDelete(p));
            card.addView(delBtn);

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
                .setTitle("New 3D Board")
                .setView(input)
                .setPositiveButton("Create", (dlg, which) -> {
                    ProjectModel.Project p = ProjectModel.Project.createBlankTemplate(input.getText().toString());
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

    private View makeTemplateCard(String title, String sub, int bg, int accent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(d(12), d(12), d(12), d(12));
        c.setBackground(makeRoundedBg(bg, accent, 12));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        c.addView(t);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(0xFFB0BEC5);
        s.setTextSize(10.5f);
        s.setPadding(0, d(4), 0, 0);
        c.addView(s);
        return c;
    }

    private TextView makeSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF7B879D);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tv.setPadding(0, d(18), 0, d(8));
        return tv;
    }

    private TextView makePill(String txt, int bg, int fg, int radiusDp) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(fg);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(d(12), d(7), d(12), d(7));
        tv.setBackground(makeRoundedBg(bg, 0, radiusDp));
        return tv;
    }

    private GradientDrawable makeRoundedBg(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(radiusDp * dp);
        if (stroke != 0) gd.setStroke(Math.max(1, d(1)), stroke);
        return gd;
    }

    private int d(int v) { return Math.round(v * dp); }
}
