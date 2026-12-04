package com.kineplot.studio.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.kineplot.studio.engine.DetectiveV7Elements;
import com.kineplot.studio.engine.Mesh3DRenderer;
import com.kineplot.studio.engine.MotionEngine;
import com.kineplot.studio.engine.NativeVideoExporter;
import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.AppSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Alight Motion / CapCut Pro-Grade Control Panels for KinePlot Studio 3D (v7.3.0).
 * 100% Detective Board Studio PRO 3D V7 Feature Parity + Zero Raw Emojis + Grouped Property Cards.
 */
final class StudioTraysHelper {

    private static final String[] PIN_KEYS = {
            "pushpin", "tape", "tapeCorners", "tapeFourCorners", "tapeDouble", "tapeCross",
            "tapeClear", "tapeDuct", "tapeCrime", "tapeRed", "tapeBlack", "none"
    };
    private static final String[] PIN_LABELS = {
            "3D Pushpin", "Top Tape", "2 Corner Tapes", "4 Corner Tapes", "Double Tape", "Criss-Cross X",
            "Clear Scotch", "Silver Duct", "Crime Scene", "Red Seal", "Black Gaffer", "No Pin"
    };
    private static final String[] CONN_KEYS = {
            "yarn", "arrow", "doubleArrow", "dashed", "dashedArrow", "dotted",
            "neon", "neonArrow", "doubleLine", "handDrawn", "lightning", "chain"
    };
    private static final String[] CONN_LABELS = {
            "Twisted Yarn", "Editorial Arrow", "Two-Way Arrow", "Dashed Vector", "Dashed Arrow", "Dotted Trail",
            "Tactical Neon", "Neon Arrow", "Double Track", "Marker Arrow", "Lightning Conflict", "Evidence Chain"
    };
    private static final String[] GRADE_KEYS = {
            "none", "noir", "tealOrange", "coldCrime", "vintage70s", "cyber", "highContrastBW", "bleachBypass"
    };
    private static final String[] GRADE_LABELS = {
            "Natural", "Netflix Noir", "Teal & Orange", "Cold Crime Lab", "1970s Archive", "Darknet Cyber", "Hi-Con B&W", "Bleach Bypass"
    };
    private static final String[] PARTICLE_KEYS = {"dust", "rain", "embers", "ash", "matrix"};
    private static final String[] PARTICLE_LABELS = {"Dust Motes", "Noir Rain", "Rising Embers", "Falling Ash", "Cyber Matrix"};
    private static final String[] LUT_KEYS = {"none", "noir", "sepia", "cold", "cctv"};
    private static final String[] LUT_LABELS = {"Original", "Noir B&W", "Crime Sepia", "Cold Doc", "Night CCTV"};
    private static final String[] BLEND_KEYS = {"normal", "screen", "multiply", "overlay", "lighter"};
    private static final String[] BLEND_LABELS = {"Normal", "Screen", "Multiply", "Overlay", "Add Glow"};
    private static final String[] EQ_KEYS = {"flat", "vocalDock", "warmCinema", "muffled", "vintage", "bassBoost"};
    private static final String[] EQ_LABELS = {"Flat Neutral", "Vocal Pocket", "Warm Cinema", "Muffled", "Radio Vintage", "Tension Bass"};

    private static final String[][] REPLACE_TYPES = {
            {"polaroid", "Polaroid Photo"}, {"image", "Raw Image"}, {"video", "Video Clip"}, {"suspect", "Suspect Card"},
            {"dossier", "Dossier File"}, {"newspaper", "Press Clip"}, {"sticky", "Sticky Note"}, {"stamp", "Ink Stamp"},
            {"audio_card", "Wiretap Card"}, {"radar", "Map Intel"}, {"marker_circle", "Marker FX (21)"},
            {"text", "Kinetic Text"}, {"shape3d", "3D Shape (20)"}, {"connector", "Smart Connector"},
            {"odometer", "Odometer Counter"}, {"timelineRail", "Timeline Rail"}, {"doodle", "Doodle Prop (15)"},
            {"exhibitCase", "Exhibit Case"}, {"infoCard", "Info Card (4)"}, {"sketch", "Freehand Sketch"},
            {"dnaHelix", "DNA / Mol Clock"}, {"hudCallout", "HUD Callout (6)"}, {"waveChart", "Wave / Caliper"},
            {"journalCard", "Journal / Tablet"}
    };

    private static final String[][] STUDIO_TEMPLATES = {
            {"truecrime", "True Crime Conspiracy"}, {"heist", "Follow The Money"}, {"coldwar", "Cold War Dossier"},
            {"editorial", "Documentary Essay"}, {"viral916", "9:16 Viral Hook"}, {"fraud", "Tech Fraud & Leak"},
            {"coldcase", "Unsolved Cold Case"}, {"cyber", "Cyber Espionage"}, {"archive", "1924 Archive"},
            {"monopoly", "Corporate Power Web"}, {"voxAnimals", "Vox Whiteboard Explainer"}, {"voxTimeline", "Vox Timeline & Panic"},
            {"voxInvestigation", "Vox Science Investigation"}, {"voxDnaLab", "Sci-Fi DNA Lab HUD"}, {"voxMolClock", "Molecular Clock & Gap"},
            {"showcase3d", "3D Master Showcase"}, {"trailer", "21:9 Cinema Trailer"}, {"birthday", "Birthday Velvet"},
            {"bday_gold", "Royal Gold Gala"}, {"bday_neon", "Neon Party 9:16"}, {"whiteboard", "Whiteboard Lecture"},
            {"blank", "Blank Canvas"}
    };

    private StudioTraysHelper() {}

    // =========================================================================
    // 1. ADD STUDIO ASSETS — ALL 24 DETECTIVE BOARD V7 ASSET TYPES (CATEGORIZED!)
    // =========================================================================
    static void buildAddTray(StudioActivity a, LinearLayout body) {
        // Quick Phone Media Bar at top (Clean 4-item vector bar)
        LinearLayout mediaRow = new LinearLayout(a); mediaRow.setOrientation(LinearLayout.HORIZONTAL);
        mediaRow.addView(a.makeImportCard("Photo", "photo", KinePlotTheme.CYAN, () -> a.pickMedia("image/*", StudioActivity.REQ_PICK_IMAGE)), a.lpGrid(0, 3));
        mediaRow.addView(a.makeImportCard("Video", "video", 0xFFC084FC, () -> a.pickMedia("video/*", StudioActivity.REQ_PICK_VIDEO)), a.lpGrid(3, 3));
        mediaRow.addView(a.makeImportCard("Voiceover", "mic", 0xFF4ADE80, () -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_AUDIO)), a.lpGrid(3, 3));
        mediaRow.addView(a.makeImportCard("Music", "music", 0xFFF59E0B, () -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_MUSIC)), a.lpGrid(3, 0));
        body.addView(mediaRow, a.lpRowMargin(0, 0, 0, 10));

        String[] cats = {"Evidence", "V7 Props", "3D & Lab", "Draw"};
        LinearLayout pane = new LinearLayout(a); pane.setOrientation(LinearLayout.VERTICAL);
        Runnable[] builders = new Runnable[4];

        builders[0] = () -> {
            pane.removeAllViews();
            addAssetGrid(a, pane, new String[][]{
                    {"polaroid",   "Polaroid",    "Framed photo",  "photo",  "#4CC2FF"},
                    {"suspect",    "Suspect",     "Mugshot file",  "target", "#F87171"},
                    {"dossier",    "Dossier",     "Redacted doc",  "doc",    "#E9A84C"},
                    {"newspaper",  "Press Clip",  "Headline tear", "doc",    "#E9A84C"},
                    {"sticky",     "Sticky Note", "Pinned note",   "doc",    "#FBBF24"},
                    {"stamp",      "Ink Stamp",   "Slam seal",     "target", "#F87171"},
                    {"audio_card", "Wiretap",     "Live waveform", "wave",   "#4ADE80"},
                    {"radar",      "Map Intel",   "Radar sweep",   "target", "#4ADE80"},
                    {"text",       "Kinetic Txt", "16 animations", "text_t", "#E9A84C"},
            });
        };
        builders[1] = () -> {
            pane.removeAllViews();
            addAssetGrid(a, pane, new String[][]{
                    {"odometer",     "Odometer",     "7 roll styles",  "odometer", "#4CC2FF"},
                    {"timelineRail", "Time Rail",    "Axis & ticks",   "chart",    "#E9A84C"},
                    {"doodle",       "Doodle Prop",  "15 Vox props",   "sparkles", "#F472B6"},
                    {"exhibitCase",  "Exhibit Case", "Glass museum",   "cube_3d",  "#F59E0B"},
                    {"infoCard",     "Info Card",    "Clock & gauges", "chart",    "#4ADE80"},
                    {"journalCard",  "Journal Card", "Book & tablet",  "doc",      "#38BDF8"},
            });
        };
        builders[2] = () -> {
            pane.removeAllViews();
            addAssetGrid(a, pane, new String[][]{
                    {"shape3d",    "3D Shape",    "20 3D meshes",  "cube_3d", "#C084FC"},
                    {"dnaHelix",   "DNA Helix",   "4 lab modes",   "dna",     "#38BDF8"},
                    {"hudCallout", "HUD Callout", "6 callouts",    "target",  "#4ADE80"},
                    {"waveChart",  "Wave Chart",  "4 data scopes", "chart",   "#F59E0B"},
            });
        };
        builders[3] = () -> {
            pane.removeAllViews();
            addAssetGrid(a, pane, new String[][]{
                    {"marker_circle", "Marker FX",    "21 ink shapes",  "pen_sketch", "#F87171"},
                    {"highlighter",   "Highlighter",  "Chisel sweep",   "pen_sketch", "#FBBF24"},
                    {"sketch_tool",   "Live Sketch",  "Draw on board",  "pen_sketch", "#4CC2FF"},
                    {"sketch",        "Ink Swoosh",   "5 brush styles", "pen_sketch", "#C084FC"},
                    {"connector",     "Connector",    "12 line styles", "yarn_link",  "#4CC2FF"},
                    {"yarn_tool",     "Tie Yarn",     "Pin-to-pin",     "yarn_link",  "#E5383B"},
            });
        };
        addSubTabHost(a, body, cats, pane, builders, 0);
    }

    private static void addAssetGrid(StudioActivity a, LinearLayout parent, String[][] items) {
        for (int i = 0; i < items.length; i += 3) {
            LinearLayout r = new LinearLayout(a); r.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                if (i + c < items.length) {
                    String[] it = items[i + c];
                    r.addView(a.makeProAssetTile(it[1], it[2], it[3], Color.parseColor(it[4]), () -> {
                        if ("yarn_tool".equals(it[0])) {
                            a.setToolMode("yarn"); a.closeSplitTray();
                            Toast.makeText(a, "Tap Source card, then Target card to link", Toast.LENGTH_SHORT).show();
                        } else if ("sketch_tool".equals(it[0])) {
                            a.setToolMode("sketch"); a.closeSplitTray();
                            Toast.makeText(a, "Draw directly on the 3D stage with your finger", Toast.LENGTH_SHORT).show();
                        } else {
                            a.addElementOfType(it[0], it[1], ""); a.closeSplitTray();
                        }
                    }), a.lpGrid(c == 0 ? 0 : 3, c == 2 ? 0 : 3));
                } else {
                    r.addView(new View(a), a.lpGrid(3, 0));
                }
            }
            parent.addView(r, a.lpRowMargin(0, 0, 0, 7));
        }
    }

    // =========================================================================
    // 2. ELEMENT INSPECTOR — ALIGHT MOTION PROPERTY CARDS (4 CLEAN SUB-TABS)
    // =========================================================================
    static void buildEditTray(StudioActivity a, LinearLayout body) {
        ProjectModel.BoardElement sel = a.findSelected();
        if (sel == null && a.multiSelectedIds.size() < 2) {
            LinearLayout card = ProUiWidgets.makeSectionCard(a, "SELECT AN ELEMENT TO INSPECT", a.dp);
            for (int i = 0; i < a.project.elements.size(); i += 2) {
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 2 && (i + c) < a.project.elements.size(); c++) {
                    ProjectModel.BoardElement el = a.project.elements.get(i + c);
                    TextView chip = a.makeChip(el.title, 0xFF171C28, 0xFFF5F6F8);
                    chip.setSingleLine(true); chip.setEllipsize(TextUtils.TruncateAt.END);
                    chip.setPadding(a.d(10), a.d(9), a.d(10), a.d(9));
                    chip.setOnClickListener(v -> {
                        a.selectedId = el.id; a.stageView.setSelectedId(a.selectedId); a.timelineView.setSelectedId(a.selectedId);
                        a.updateSelectionChrome(); a.populateSplitTray("edit");
                    });
                    row.addView(chip, a.lpGrid(c == 0 ? 0 : 4, c == 1 ? 0 : 4));
                }
                card.addView(row, a.lpRowMargin(0, 0, 0, 6));
            }
            body.addView(card, a.lpRowMargin(0, 0, 0, 8));
            return;
        }

        a.splitTrayTitle.setText(sel != null ? sel.title : ("Multi (" + a.multiSelectedIds.size() + ")"));
        String[] tabs = {"Content", "3D & Look", "Animate", "Align"};
        LinearLayout pane = new LinearLayout(a); pane.setOrientation(LinearLayout.VERTICAL);
        Runnable[] builders = new Runnable[4];
        Runnable save = () -> a.repo.saveProject(a.project);

        builders[0] = () -> {
            pane.removeAllViews();
            if (sel == null) { builders[3].run(); return; }

            // Text & Identity Card
            LinearLayout txtCard = ProUiWidgets.makeSectionCard(a, "TEXT & LABELS", a.dp);
            EditText titleEt = makeProInput(a, sel.title, "Title");
            txtCard.addView(titleEt, a.lpRowMargin(0, 0, 0, 6));
            EditText bodyEt = makeProInput(a, sel.body, "Body / Milestones (comma separated)");
            txtCard.addView(bodyEt, a.lpRowMargin(0, 0, 0, 6));
            EditText topLblEt = makeProInput(a, sel.topLabel, "Optional Top Sticker Label");
            txtCard.addView(topLblEt, a.lpRowMargin(0, 0, 0, 8));

            TextView applyBtn = a.makeChip("Apply Changes", Color.WHITE, 0xFF090A0D);
            applyBtn.setTypeface(KinePlotTheme.display(a)); applyBtn.setGravity(Gravity.CENTER);
            applyBtn.setPadding(a.d(12), a.d(9), a.d(12), a.d(9));
            applyBtn.setOnClickListener(v -> {
                sel.title = titleEt.getText().toString().trim();
                sel.body = bodyEt.getText().toString();
                sel.topLabel = topLblEt.getText().toString().trim();
                a.pushUndoState(); save.run(); a.stageView.invalidate(); a.timelineView.invalidate();
                Toast.makeText(a, "Updated", Toast.LENGTH_SHORT).show();
            });
            txtCard.addView(applyBtn, a.lpRowMargin(0, 0, 0, 0));
            pane.addView(txtCard, a.lpRowMargin(0, 0, 0, 9));

            // Context-Specific Detective Board V7 Property Card!
            LinearLayout spec = ProUiWidgets.makeSectionCard(a, sel.type.toUpperCase(Locale.US) + " PROPERTIES", a.dp);
            boolean hasSpec = false;
            if ("shape3d".equals(sel.type)) {
                hasSpec = true;
                String[] sNames = new String[Mesh3DRenderer.SHAPES_3D.length];
                int curS = 0;
                for (int i = 0; i < Mesh3DRenderer.SHAPES_3D.length; i++) {
                    sNames[i] = Mesh3DRenderer.SHAPES_3D[i][1];
                    if (Mesh3DRenderer.SHAPES_3D[i][0].equals(sel.shape3dType)) curS = i;
                }
                spec.addView(ProUiWidgets.makePickerRow(a, "3D Polyhedron (20)", sNames, curS, a.dp, idx -> {
                    sel.shape3dType = Mesh3DRenderer.SHAPES_3D[idx][0]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makePickerRow(a, "3D Shader", Mesh3DRenderer.STYLE_LABELS, idxOf(Mesh3DRenderer.STYLES, sel.shape3dStyle), a.dp, idx -> {
                    sel.shape3dStyle = Mesh3DRenderer.STYLES[idx]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Spin X", -200, 200, Math.round(sel.spinX * 100), 35, "%", a.dp, v -> { sel.spinX = v / 100f; a.stageView.invalidate(); }, save));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Spin Y", -200, 200, Math.round(sel.spinY * 100), 65, "%", a.dp, v -> { sel.spinY = v / 100f; a.stageView.invalidate(); }, save));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Spin Z", -200, 200, Math.round(sel.spinZ * 100), 0, "%", a.dp, v -> { sel.spinZ = v / 100f; a.stageView.invalidate(); }, save));
            } else if ("odometer".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Odometer Style", DetectiveV7Elements.ODO_LABELS, idxOf(DetectiveV7Elements.ODO_STYLES, sel.odoStyle), a.dp, idx -> {
                    sel.odoStyle = DetectiveV7Elements.ODO_STYLES[idx]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "End Value", 0, 100000, Math.round(Math.min(100000, sel.odoEnd)), 2026, "", a.dp, v -> { sel.odoEnd = v; a.stageView.invalidate(); }, save));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Roll Duration", 300, 5000, Math.round(sel.odoDur * 1000), 2000, "ms", a.dp, v -> { sel.odoDur = v / 1000f; a.stageView.invalidate(); }, save));
                spec.addView(ProUiWidgets.makeToggleRow(a, "Thousands Comma", "Format 1,000,000", sel.odoComma, KinePlotTheme.CYAN, a.dp, on -> { sel.odoComma = on; save.run(); a.stageView.invalidate(); }));
            } else if ("timelineRail".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Rail Style", DetectiveV7Elements.RAIL_LABELS, idxOf(DetectiveV7Elements.RAIL_STYLES, sel.railStyle), a.dp, idx -> {
                    sel.railStyle = DetectiveV7Elements.RAIL_STYLES[idx]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Tick Count", 3, 14, sel.railTicks, 6, "", a.dp, v -> { sel.railTicks = v; a.stageView.invalidate(); }, save));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Rail Width", 2, 12, Math.round(sel.railWidth), 4, "px", a.dp, v -> { sel.railWidth = v; a.stageView.invalidate(); }, save));
            } else if ("doodle".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Doodle Prop (15)", DetectiveV7Elements.DOODLE_LABELS, idxOf(DetectiveV7Elements.DOODLE_KINDS, sel.doodleKind), a.dp, idx -> {
                    sel.doodleKind = DetectiveV7Elements.DOODLE_KINDS[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("exhibitCase".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Phantom Artifact", DetectiveV7Elements.PHANTOM_LABELS, idxOf(DetectiveV7Elements.PHANTOM_KINDS, sel.phantomKind), a.dp, idx -> {
                    sel.phantomKind = DetectiveV7Elements.PHANTOM_KINDS[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("infoCard".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Info Card Kind", DetectiveV7Elements.INFO_LABELS, idxOf(DetectiveV7Elements.INFO_KINDS, sel.infoKind), a.dp, idx -> {
                    sel.infoKind = DetectiveV7Elements.INFO_KINDS[idx]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Meter Value", 0, 100, Math.round(sel.infoVal), 84, "%", a.dp, v -> { sel.infoVal = v; a.stageView.invalidate(); }, save));
            } else if ("sketch".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Brush Style (5)", DetectiveV7Elements.SKETCH_LABELS, idxOf(DetectiveV7Elements.SKETCH_STYLES, sel.sketchStyle), a.dp, idx -> {
                    sel.sketchStyle = DetectiveV7Elements.SKETCH_STYLES[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("dnaHelix".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "DNA Mode (4)", DetectiveV7Elements.DNA_LABELS, idxOf(DetectiveV7Elements.DNA_MODES, sel.dnaMode), a.dp, idx -> {
                    sel.dnaMode = DetectiveV7Elements.DNA_MODES[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("hudCallout".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "HUD Callout (6)", DetectiveV7Elements.HUD_LABELS, idxOf(DetectiveV7Elements.HUD_KINDS, sel.hudKind), a.dp, idx -> {
                    sel.hudKind = DetectiveV7Elements.HUD_KINDS[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("waveChart".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Data Scope (4)", DetectiveV7Elements.WAVE_LABELS, idxOf(DetectiveV7Elements.WAVE_KINDS, sel.waveKind), a.dp, idx -> {
                    sel.waveKind = DetectiveV7Elements.WAVE_KINDS[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("journalCard".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Research Frame", DetectiveV7Elements.JOURNAL_LABELS, idxOf(DetectiveV7Elements.JOURNAL_KINDS, sel.journalKind), a.dp, idx -> {
                    sel.journalKind = DetectiveV7Elements.JOURNAL_KINDS[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("marker_circle".equals(sel.type) || "marker".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Marker Shape (21)", DetectiveV7Elements.MARKER_LABELS, idxOf(DetectiveV7Elements.MARKER_SHAPES, sel.markerShape), a.dp, idx -> {
                    sel.markerShape = DetectiveV7Elements.MARKER_SHAPES[idx]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Stroke Width", 3, 18, Math.round(sel.markerWidth), 7, "px", a.dp, v -> { sel.markerWidth = v; a.stageView.invalidate(); }, save));
            } else if ("text".equals(sel.type)) {
                hasSpec = true;
                String[] pLabels = new String[MotionEngine.TEXT_PRESETS.length];
                int curP = 0;
                for (int i = 0; i < MotionEngine.TEXT_PRESETS.length; i++) {
                    pLabels[i] = MotionEngine.TEXT_PRESETS[i][1];
                    if (MotionEngine.TEXT_PRESETS[i][0].equals(sel.textPreset)) curP = i;
                }
                spec.addView(ProUiWidgets.makePickerRow(a, "Text Preset (11)", pLabels, curP, a.dp, idx -> {
                    String[] pr = MotionEngine.TEXT_PRESETS[idx];
                    sel.textPreset = pr[0]; sel.textFont = pr[2]; sel.textSize = Float.parseFloat(pr[3]);
                    sel.textBgColor = Color.parseColor(pr[5]); sel.textBgEnabled = Color.alpha(sel.textBgColor) > 4;
                    sel.accentColor = Color.parseColor(pr[6]); sel.textAlign = pr[7]; sel.textAnim = pr[8];
                    save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makePickerRow(a, "Kinetic Anim (16)", MotionEngine.TEXT_ANIM_LABELS, idxOf(MotionEngine.TEXT_ANIM_KEYS, sel.textAnim), a.dp, idx -> {
                    sel.textAnim = MotionEngine.TEXT_ANIM_KEYS[idx]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makePickerRow(a, "Text Decoration", DetectiveV7Elements.TEXT_DECO_LABELS, idxOf(DetectiveV7Elements.TEXT_DECOS, sel.textDeco), a.dp, idx -> {
                    sel.textDeco = DetectiveV7Elements.TEXT_DECOS[idx]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Sans", "Serif", "Mono"},
                        "serif".equals(sel.textFont) ? 1 : ("mono".equals(sel.textFont) ? 2 : 0), true, a.dp, (i, l) -> {
                            sel.textFont = i == 1 ? "serif" : (i == 2 ? "mono" : "sans"); save.run(); a.stageView.invalidate();
                        }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Left", "Center", "Right"},
                        "left".equals(sel.textAlign) ? 0 : ("right".equals(sel.textAlign) ? 2 : 1), false, a.dp, (i, l) -> {
                            sel.textAlign = i == 0 ? "left" : (i == 2 ? "right" : "center"); save.run(); a.stageView.invalidate();
                        }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Font Size", 14, 64, Math.round(sel.textSize), 32, "px", a.dp, v -> { sel.textSize = v; a.stageView.invalidate(); }, save));
                spec.addView(ProUiWidgets.makeToggleRow(a, "Background Pill", "Frosted frame behind text", sel.textBgEnabled, KinePlotTheme.CYAN, a.dp, on -> { sel.textBgEnabled = on; save.run(); a.stageView.invalidate(); }));
                spec.addView(ProUiWidgets.makeToggleRow(a, "All Uppercase", "Transform letters to CAPS", sel.textUppercase, KinePlotTheme.CYAN, a.dp, on -> { sel.textUppercase = on; save.run(); a.stageView.invalidate(); }));
            } else if ("dossier".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makeToggleRow(a, "Redacted Black Bars", "Censor sensitive lines", sel.redacted, KinePlotTheme.CRIMSON, a.dp, on -> { sel.redacted = on; save.run(); a.stageView.invalidate(); }));
                spec.addView(ProUiWidgets.makeProSliderRow(a, "Highlight Line", 0, 4, Math.max(0, sel.highlightLine), 1, "", a.dp, v -> { sel.highlightLine = v; a.stageView.invalidate(); }, save));
            } else if ("connector".equals(sel.type) || "arrow".equals(sel.type)) {
                hasSpec = true;
                spec.addView(ProUiWidgets.makePickerRow(a, "Connector Style (12)", CONN_LABELS, idxOf(CONN_KEYS, sel.connectorStyle), a.dp, idx -> {
                    sel.connectorStyle = CONN_KEYS[idx]; save.run(); a.stageView.invalidate();
                }));
            } else if ("image".equals(sel.type) || "polaroid".equals(sel.type) || "video".equals(sel.type) || "suspect".equals(sel.type)) {
                hasSpec = true;
                String[] fits = {"cover", "contain", "fill"};
                spec.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Cover", "Contain (PNG)", "Stretch"}, idxOf(fits, sel.imgFit), true, a.dp, (i, l) -> {
                    sel.imgFit = fits[i]; save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 6));
                spec.addView(ProUiWidgets.makePickerRow(a, "Media Frame (7)", DetectiveV7Elements.FRAME_LABELS, idxOf(DetectiveV7Elements.FRAME_STYLES, sel.frameStyle), a.dp, idx -> {
                    sel.frameStyle = DetectiveV7Elements.FRAME_STYLES[idx]; save.run(); a.stageView.invalidate();
                }));
            }
            if (hasSpec) pane.addView(spec, a.lpRowMargin(0, 0, 0, 9));

            // Style, Pin & Type Card
            LinearLayout styleCard = ProUiWidgets.makeSectionCard(a, "COLOR, PIN & ELEMENT TYPE", a.dp);
            styleCard.addView(ProUiWidgets.makeColorPaletteRow(a, "Accent Color", sel.accentColor, a.dp, col -> {
                sel.accentColor = col; save.run(); a.stageView.invalidate();
            }));
            styleCard.addView(ProUiWidgets.makeDivider(a, a.dp));
            styleCard.addView(ProUiWidgets.makePickerRow(a, "Pin / Tape (12)", PIN_LABELS, idxOf(PIN_KEYS, sel.pinStyle), a.dp, idx -> {
                sel.pinStyle = PIN_KEYS[idx]; save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 6));

            String[] repLabels = new String[REPLACE_TYPES.length]; int curRep = 0;
            for (int i = 0; i < REPLACE_TYPES.length; i++) {
                repLabels[i] = REPLACE_TYPES[i][1]; if (REPLACE_TYPES[i][0].equals(sel.type)) curRep = i;
            }
            styleCard.addView(ProUiWidgets.makePickerRow(a, "Replace Type (24)", repLabels, curRep, a.dp, idx -> {
                sel.type = REPLACE_TYPES[idx][0]; a.pushUndoState(); save.run(); a.stageView.invalidate(); builders[0].run();
            }));
            pane.addView(styleCard);
        };

        builders[1] = () -> {
            pane.removeAllViews();
            if (sel == null) { builders[3].run(); return; }
            LinearLayout tf = ProUiWidgets.makeSectionCard(a, "3D TRANSFORM (TAP VALUE TO RESET)", a.dp);
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Width", 60, 1100, Math.round(sel.width), 280, "px", a.dp, v -> { sel.width = v; a.stageView.invalidate(); }, save));
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Height", 32, 900, Math.round(sel.height), 220, "px", a.dp, v -> { sel.height = v; a.stageView.invalidate(); }, save));
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Scale", 20, 300, Math.round(sel.scale * 100), 100, "%", a.dp, v -> { sel.scale = v / 100f; a.stageView.invalidate(); }, save));
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Depth Z", -400, 500, Math.round(sel.z), 0, "", a.dp, v -> { sel.z = v; a.stageView.invalidate(); }, save));
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Rotation", -180, 180, Math.round(sel.rotation), 0, "°", a.dp, v -> { sel.rotation = v; a.stageView.invalidate(); }, save));
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Tilt X", -65, 65, Math.round(sel.tiltX), 0, "°", a.dp, v -> { sel.tiltX = v; a.stageView.invalidate(); }, save));
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Tilt Y", -65, 65, Math.round(sel.tiltY), 0, "°", a.dp, v -> { sel.tiltY = v; a.stageView.invalidate(); }, save));
            tf.addView(ProUiWidgets.makeProSliderRow(a, "Skew X", -35, 35, Math.round(sel.skewX), 0, "°", a.dp, v -> { sel.skewX = v; a.stageView.invalidate(); }, save));
            pane.addView(tf, a.lpRowMargin(0, 0, 0, 9));

            LinearLayout lk = ProUiWidgets.makeSectionCard(a, "LOOK, LUT & BLENDING", a.dp);
            lk.addView(ProUiWidgets.makePickerRow(a, "Color LUT", LUT_LABELS, idxOf(LUT_KEYS, sel.lut), a.dp, idx -> { sel.lut = LUT_KEYS[idx]; save.run(); a.stageView.invalidate(); }), a.lpRowMargin(0, 0, 0, 6));
            lk.addView(ProUiWidgets.makePickerRow(a, "Blend Mode", BLEND_LABELS, idxOf(BLEND_KEYS, sel.blendMode), a.dp, idx -> { sel.blendMode = BLEND_KEYS[idx]; save.run(); a.stageView.invalidate(); }), a.lpRowMargin(0, 0, 0, 6));
            lk.addView(ProUiWidgets.makeProSliderRow(a, "Opacity", 10, 100, Math.round(sel.opacity * 100), 100, "%", a.dp, v -> { sel.opacity = v / 100f; a.stageView.invalidate(); }, save));
            lk.addView(ProUiWidgets.makeProSliderRow(a, "Brightness", 40, 180, Math.round(sel.brightness * 100), 100, "%", a.dp, v -> { sel.brightness = v / 100f; a.stageView.invalidate(); }, save));
            lk.addView(ProUiWidgets.makeProSliderRow(a, "Contrast", 40, 180, Math.round(sel.contrast * 100), 100, "%", a.dp, v -> { sel.contrast = v / 100f; a.stageView.invalidate(); }, save));
            lk.addView(ProUiWidgets.makeProSliderRow(a, "Saturation", 0, 200, Math.round(sel.saturation * 100), 100, "%", a.dp, v -> { sel.saturation = v / 100f; a.stageView.invalidate(); }, save));
            lk.addView(ProUiWidgets.makeProSliderRow(a, "Outer Glow", 0, 28, Math.round(sel.glowBlur), 0, "px", a.dp, v -> { sel.glowBlur = v; a.stageView.invalidate(); }, save));
            lk.addView(ProUiWidgets.makeToggleRow(a, "Lock Layer", "Prevent accidental touch drag", sel.locked, 0xFFE9A84C, a.dp, on -> { sel.locked = on; save.run(); }));
            pane.addView(lk);
        };

        builders[2] = () -> {
            pane.removeAllViews();
            if (sel == null) { builders[3].run(); return; }
            LinearLayout animCard = ProUiWidgets.makeSectionCard(a, "ENTRANCE (29), EXIT (12) & LOOP (10)", a.dp);
            animCard.addView(ProUiWidgets.makePickerRow(a, "Entrance (29)", MotionEngine.ENTRANCE_LABELS, idxOf(MotionEngine.ENTRANCE_KEYS, sel.inAnim), a.dp, idx -> {
                sel.inAnim = MotionEngine.ENTRANCE_KEYS[idx]; save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 6));
            animCard.addView(ProUiWidgets.makeEasingPickerRow(a, "Entrance Easing", idxOf(MotionEngine.EASING_KEYS, sel.inEase), a.dp, idx -> {
                sel.inEase = MotionEngine.EASING_KEYS[idx]; save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 6));
            animCard.addView(ProUiWidgets.makeProSliderRow(a, "In Duration", 100, 2000, Math.round(sel.animDur * 1000), 450, "ms", a.dp, v -> { sel.animDur = v / 1000f; a.stageView.invalidate(); }, save));
            animCard.addView(ProUiWidgets.makeDivider(a, a.dp));
            animCard.addView(ProUiWidgets.makePickerRow(a, "Exit (12)", MotionEngine.EXIT_LABELS, idxOf(MotionEngine.EXIT_KEYS, sel.outAnim), a.dp, idx -> {
                sel.outAnim = MotionEngine.EXIT_KEYS[idx]; save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 6));
            animCard.addView(ProUiWidgets.makeProSliderRow(a, "Out Duration", 100, 2000, Math.round(sel.exitDur * 1000), 400, "ms", a.dp, v -> { sel.exitDur = v / 1000f; a.stageView.invalidate(); }, save));
            animCard.addView(ProUiWidgets.makeDivider(a, a.dp));
            animCard.addView(ProUiWidgets.makePickerRow(a, "Continuous Loop", MotionEngine.LOOP_LABELS, idxOf(MotionEngine.LOOP_KEYS, sel.loopAnim), a.dp, idx -> {
                sel.loopAnim = MotionEngine.LOOP_KEYS[idx]; save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 6));
            animCard.addView(ProUiWidgets.makeProSliderRow(a, "Loop Speed", 20, 300, Math.round(sel.loopSpeed * 100), 100, "%", a.dp, v -> { sel.loopSpeed = v / 100f; a.stageView.invalidate(); }, save));
            animCard.addView(ProUiWidgets.makeProSliderRow(a, "Loop Intensity", 20, 250, Math.round(sel.loopIntensity * 100), 100, "%", a.dp, v -> { sel.loopIntensity = v / 100f; a.stageView.invalidate(); }, save));
            pane.addView(animCard, a.lpRowMargin(0, 0, 0, 9));

            LinearLayout kfCard = ProUiWidgets.makeSectionCard(a, "KEYFRAMES (" + sel.keyframes.size() + ") & MOTION PATH", a.dp);
            LinearLayout kfBtns = new LinearLayout(a); kfBtns.setOrientation(LinearLayout.HORIZONTAL);
            TextView prevKf = a.makeChip("Prev KF", 0xFF171B26, Color.WHITE); prevKf.setGravity(Gravity.CENTER); prevKf.setOnClickListener(v -> a.jumpElementKeyframe(sel, -1));
            TextView addKf = a.makeChip("Add KF", 0xFF2C2312, 0xFFFFD54F); addKf.setGravity(Gravity.CENTER); addKf.setOnClickListener(v -> { a.addElementKeyframeAtCurrent(); builders[2].run(); });
            TextView nextKf = a.makeChip("Next KF", 0xFF171B26, Color.WHITE); nextKf.setGravity(Gravity.CENTER); nextKf.setOnClickListener(v -> a.jumpElementKeyframe(sel, 1));
            kfBtns.addView(prevKf, a.lpGrid(0, 3)); kfBtns.addView(addKf, a.lpGrid(3, 3)); kfBtns.addView(nextKf, a.lpGrid(3, 0));
            kfCard.addView(kfBtns, a.lpRowMargin(0, 0, 0, 6));
            kfCard.addView(ProUiWidgets.makeToggleRow(a, "Show Motion Path", "Preview keyframe trajectory on stage", sel.showMotionPath, KinePlotTheme.CYAN, a.dp, on -> { sel.showMotionPath = on; a.stageView.invalidate(); }));
            pane.addView(kfCard);
        };

        builders[3] = () -> {
            pane.removeAllViews();
            List<ProjectModel.BoardElement> targets = a.getMultiOrGroupTargets();
            LinearLayout card = ProUiWidgets.makeSectionCard(a, "MULTI-SELECT & GROUP (" + targets.size() + " ITEMS)", a.dp);
            String[][] alRows = {{"Align Left", "Center H", "Align Right"}, {"Align Top", "Center V", "Align Bottom"}};
            for (int r = 0; r < 2; r++) {
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 3; c++) {
                    final int mode = r * 3 + c;
                    TextView b = a.makeChip(alRows[r][c], 0xFF171B26, Color.WHITE);
                    b.setGravity(Gravity.CENTER); b.setPadding(a.d(6), a.d(8), a.d(6), a.d(8));
                    b.setOnClickListener(v -> a.alignTargets(targets, mode));
                    row.addView(b, a.lpGrid(c == 0 ? 0 : 3, c == 2 ? 0 : 3));
                }
                card.addView(row, a.lpRowMargin(0, 0, 0, 6));
            }
            LinearLayout b2 = new LinearLayout(a); b2.setOrientation(LinearLayout.HORIZONTAL);
            TextView dh = a.makeChip("Distribute H", 0xFF142438, KinePlotTheme.CYAN); dh.setGravity(Gravity.CENTER); dh.setOnClickListener(v -> a.distributeTargets(targets, true));
            TextView dv = a.makeChip("Distribute V", 0xFF142438, KinePlotTheme.CYAN); dv.setGravity(Gravity.CENTER); dv.setOnClickListener(v -> a.distributeTargets(targets, false));
            b2.addView(dh, a.lpGrid(0, 3)); b2.addView(dv, a.lpGrid(3, 0));
            card.addView(b2, a.lpRowMargin(0, 2, 0, 6));

            LinearLayout b3 = new LinearLayout(a); b3.setOrientation(LinearLayout.HORIZONTAL);
            TextView stg = a.makeChip("Stagger +0.6s", 0xFF2B2214, 0xFFE9A84C); stg.setGravity(Gravity.CENTER); stg.setOnClickListener(v -> a.staggerTargets(targets, 0.6f));
            TextView syn = a.makeChip("Sync Ends", 0xFF171B26, Color.WHITE); syn.setGravity(Gravity.CENTER); syn.setOnClickListener(v -> a.syncTargetEnds(targets));
            b3.addView(stg, a.lpGrid(0, 3)); b3.addView(syn, a.lpGrid(3, 0));
            card.addView(b3, a.lpRowMargin(0, 0, 0, 8));

            card.addView(ProUiWidgets.makePickerRow(a, "Batch Entrance", MotionEngine.ENTRANCE_LABELS, 1, a.dp, idx -> {
                for (ProjectModel.BoardElement el : targets) el.inAnim = MotionEngine.ENTRANCE_KEYS[idx];
                a.pushUndoState(); save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 6));
            card.addView(ProUiWidgets.makePickerRow(a, "Batch Pin/Tape", PIN_LABELS, 0, a.dp, idx -> {
                for (ProjectModel.BoardElement el : targets) el.pinStyle = PIN_KEYS[idx];
                a.pushUndoState(); save.run(); a.stageView.invalidate();
            }));
            pane.addView(card);
        };

        addSubTabHost(a, body, tabs, pane, builders, sel == null ? 3 : 0);
    }

    // =========================================================================
    // 3. BOARD FX & AUDIO — 37 SURFACES + V7 ATMOSPHERE + GRADE + MIXER
    // =========================================================================
    static void buildBoardFxTray(StudioActivity a, LinearLayout body) {
        String[] tabs = {"Surfaces", "Light & V7", "Grade & FX", "Audio"};
        LinearLayout pane = new LinearLayout(a); pane.setOrientation(LinearLayout.VERTICAL);
        Runnable[] builders = new Runnable[4];
        Runnable save = () -> a.repo.saveProject(a.project);

        builders[0] = () -> {
            pane.removeAllViews();
            String[][] mats = KinePlotTheme.BOARD_SURFACES;
            for (int r = 0; r < mats.length; r += 4) {
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 4 && (r + c) < mats.length; c++) {
                    String[] m = mats[r + c];
                    boolean act = m[0].equals(a.project.boardStyle) || ("dark_grid".equals(a.project.boardStyle) && "noir".equals(m[0]));
                    LinearLayout tile = new LinearLayout(a);
                    tile.setOrientation(LinearLayout.VERTICAL); tile.setGravity(Gravity.CENTER_HORIZONTAL);
                    tile.setPadding(a.d(5), a.d(5), a.d(5), a.d(6));
                    tile.setBackground(KinePlotTheme.roundBg(act ? 0x1E4CC2FF : 0xFF141820, act ? KinePlotTheme.CYAN : 0x1AFFFFFF, 10, a.dp));

                    View swatch = new View(a);
                    swatch.setBackground(KinePlotTheme.gradBg(
                            new int[]{Color.parseColor(m[2]), Color.parseColor(m[3])},
                            GradientDrawable.Orientation.TL_BR, 0x28FFFFFF, 6, a.dp));
                    LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, a.d(26));
                    swLp.bottomMargin = a.d(4);
                    tile.addView(swatch, swLp);

                    TextView lbl = new TextView(a);
                    lbl.setText(m[1]); lbl.setTextColor(act ? Color.WHITE : 0xFFCBD5E1);
                    lbl.setTextSize(8.8f); lbl.setSingleLine(true); lbl.setEllipsize(TextUtils.TruncateAt.END);
                    lbl.setTypeface(KinePlotTheme.bodyBold(a));
                    tile.addView(lbl);

                    tile.setOnClickListener(v -> { a.project.boardStyle = m[0]; save.run(); a.stageView.invalidate(); builders[0].run(); });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (c < 3) tlp.rightMargin = a.d(5);
                    row.addView(tile, tlp);
                }
                pane.addView(row, a.lpRowMargin(0, 0, 0, 6));
            }
        };

        builders[1] = () -> {
            pane.removeAllViews();
            LinearLayout lightCard = ProUiWidgets.makeSectionCard(a, "SPOTLIGHT & SUN WINDOW SHADOWS (V7)", a.dp);
            lightCard.addView(ProUiWidgets.makeProSliderRow(a, "Spotlight X", 0, 100, Math.round(a.project.spotX * 100), 50, "%", a.dp, v -> { a.project.spotX = v / 100f; a.stageView.invalidate(); }, save));
            lightCard.addView(ProUiWidgets.makeProSliderRow(a, "Spotlight Y", 0, 100, Math.round(a.project.spotY * 100), 44, "%", a.dp, v -> { a.project.spotY = v / 100f; a.stageView.invalidate(); }, save));
            lightCard.addView(ProUiWidgets.makeProSliderRow(a, "Spot Intensity", 0, 100, Math.round(a.project.spotIntensity * 100), 35, "%", a.dp, v -> { a.project.spotIntensity = v / 100f; a.stageView.invalidate(); }, save));
            lightCard.addView(ProUiWidgets.makeProSliderRow(a, "Vignette", 0, 100, Math.round(a.project.vignetteStrength * 100), 72, "%", a.dp, v -> { a.project.vignetteStrength = v / 100f; a.stageView.invalidate(); }, save));
            lightCard.addView(ProUiWidgets.makeProSliderRow(a, "Sun Window Shadows", 0, 100, Math.round(a.project.sunShadowStrength * 100), 0, "%", a.dp, v -> { a.project.sunShadowStrength = v / 100f; a.stageView.invalidate(); }, save));
            lightCard.addView(ProUiWidgets.makeProSliderRow(a, "Sun Shadow Angle", -75, 75, Math.round(a.project.sunShadowAngle), -28, "°", a.dp, v -> { a.project.sunShadowAngle = v; a.stageView.invalidate(); }, save));
            lightCard.addView(ProUiWidgets.makeProSliderRow(a, "Radial Speed Lines", 0, 100, Math.round(a.project.speedLinesStrength * 100), 0, "%", a.dp, v -> { a.project.speedLinesStrength = v / 100f; a.stageView.invalidate(); }, save));
            lightCard.addView(ProUiWidgets.makeToggleRow(a, "Whiteboard Aluminum Frame", "Bezel & marker tray around board", a.project.whiteboardFrame, KinePlotTheme.CYAN, a.dp, on -> { a.project.whiteboardFrame = on; save.run(); a.stageView.invalidate(); }));
            pane.addView(lightCard, a.lpRowMargin(0, 0, 0, 9));

            LinearLayout partCard = ProUiWidgets.makeSectionCard(a, "PARTICLES, GRID & LINE BOIL", a.dp);
            partCard.addView(ProUiWidgets.makePickerRow(a, "Particle Engine (5)", PARTICLE_LABELS, idxOf(PARTICLE_KEYS, a.project.particleType), a.dp, idx -> {
                a.project.particleType = PARTICLE_KEYS[idx]; if (a.project.particleDensity < 0.05f) a.project.particleDensity = 0.45f;
                save.run(); a.stageView.invalidate(); builders[1].run();
            }), a.lpRowMargin(0, 0, 0, 6));
            partCard.addView(ProUiWidgets.makeProSliderRow(a, "Particle Density", 0, 100, Math.round(a.project.particleDensity * 100), 0, "%", a.dp, v -> { a.project.particleDensity = v / 100f; a.stageView.invalidate(); }, save));
            partCard.addView(ProUiWidgets.makeProSliderRow(a, "Grid Opacity", 0, 100, Math.round(a.project.gridOpacity * 100), 25, "%", a.dp, v -> { a.project.gridOpacity = v / 100f; a.stageView.invalidate(); }, save));
            partCard.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Boil Off", "12fps Vox", "8fps Craft"},
                    a.project.lineBoilFps == 12 ? 1 : (a.project.lineBoilFps == 8 ? 2 : 0), true, a.dp, (i, l) -> {
                        a.project.lineBoilFps = i == 1 ? 12 : (i == 2 ? 8 : 0); save.run(); a.stageView.invalidate();
                    }));
            pane.addView(partCard);
        };

        builders[2] = () -> {
            pane.removeAllViews();
            LinearLayout grCard = ProUiWidgets.makeSectionCard(a, "CINEMA COLOR GRADE & LETTERBOX", a.dp);
            grCard.addView(ProUiWidgets.makePickerRow(a, "Color Grade (8)", GRADE_LABELS, idxOf(GRADE_KEYS, a.project.colorGrade), a.dp, idx -> {
                a.project.colorGrade = GRADE_KEYS[idx]; save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 7));
            String[] lbKeys = {"0", "2.39", "2", "1.85"};
            grCard.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Off", "2.39:1", "2.0:1", "1.85:1"}, idxOf(lbKeys, a.project.letterbox), true, a.dp, (i, l) -> {
                a.project.letterbox = lbKeys[i]; save.run(); a.stageView.invalidate();
            }), a.lpRowMargin(0, 0, 0, 7));
            String[] shKeys = {"none", "subtle", "handheld"};
            grCard.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Static Cam", "Subtle Shake", "Handheld"}, idxOf(shKeys, a.project.cameraShake), false, a.dp, (i, l) -> {
                a.project.cameraShake = shKeys[i]; save.run(); a.stageView.invalidate();
            }));
            pane.addView(grCard, a.lpRowMargin(0, 0, 0, 9));

            LinearLayout postCard = ProUiWidgets.makeSectionCard(a, "OPTICAL POST-FX & CCTV HUD", a.dp);
            postCard.addView(ProUiWidgets.makeProSliderRow(a, "Film Grain", 0, 60, Math.round(a.project.filmGrainStrength * 100), 14, "%", a.dp, v -> { a.project.filmGrain = v > 0; a.project.filmGrainStrength = v / 100f; a.stageView.invalidate(); }, save));
            postCard.addView(ProUiWidgets.makeProSliderRow(a, "Light Leak", 0, 100, Math.round(a.project.lightLeak * 100), 0, "%", a.dp, v -> { a.project.lightLeak = v / 100f; a.stageView.invalidate(); }, save));
            postCard.addView(ProUiWidgets.makeProSliderRow(a, "Chromatic Ab", 0, 100, Math.round(a.project.chromaticAberration * 100), 0, "%", a.dp, v -> { a.project.chromaticAberration = v / 100f; a.stageView.invalidate(); }, save));
            postCard.addView(ProUiWidgets.makeProSliderRow(a, "Scanlines", 0, 100, Math.round(a.project.scanlines * 100), 0, "%", a.dp, v -> { a.project.scanlines = v / 100f; a.stageView.invalidate(); }, save));
            postCard.addView(ProUiWidgets.makeToggleRow(a, "Live CCTV HUD", "REC indicator, corner brackets & TC", a.project.cctvHud, 0xFF22C55E, a.dp, on -> { a.project.cctvHud = on; save.run(); a.stageView.invalidate(); }));
            postCard.addView(ProUiWidgets.makeToggleRow(a, "3D Reference Grid", "Axis rings & spatial floor guide", a.project.show3DGrid, KinePlotTheme.CYAN, a.dp, on -> { a.project.show3DGrid = on; save.run(); a.stageView.invalidate(); }));
            pane.addView(postCard);
        };

        builders[3] = () -> {
            pane.removeAllViews();
            LinearLayout mixCard = ProUiWidgets.makeSectionCard(a, "VOICEOVER & MUSIC MIXER", a.dp);
            LinearLayout addRow = new LinearLayout(a); addRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView addVo = a.makeChip("Add Voiceover", 0xFF123528, 0xFF4ADE80); addVo.setGravity(Gravity.CENTER); addVo.setOnClickListener(v -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_AUDIO));
            TextView addMus = a.makeChip("Add Music", 0xFF2D1B4E, 0xFFC084FC); addMus.setGravity(Gravity.CENTER); addMus.setOnClickListener(v -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_MUSIC));
            addRow.addView(addVo, a.lpGrid(0, 4)); addRow.addView(addMus, a.lpGrid(4, 0));
            mixCard.addView(addRow, a.lpRowMargin(0, 0, 0, 8));

            for (ProjectModel.AudioClip ac : new ArrayList<>(a.project.audioClips)) {
                boolean isMus = "music".equals(ac.trackType);
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(a.d(9), a.d(7), a.d(9), a.d(7));
                row.setBackground(KinePlotTheme.roundBg(0xFF171B26, isMus ? 0x44C084FC : 0x444ADE80, 10, a.dp));
                LinearLayout h = new LinearLayout(a); h.setOrientation(LinearLayout.HORIZONTAL); h.setGravity(Gravity.CENTER_VERTICAL);
                TextView ttl = new TextView(a); ttl.setText((isMus ? "MUSIC · " : "VO · ") + ac.title);
                ttl.setTextColor(Color.WHITE); ttl.setTextSize(11.5f); ttl.setTypeface(KinePlotTheme.bodyBold(a));
                ttl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                h.addView(ttl);
                ImageView del = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                del.setOnClickListener(v -> { a.project.audioClips.remove(ac); save.run(); a.timelineView.invalidate(); builders[3].run(); });
                h.addView(del, a.lpFixed(28, 26, 0, 0, 0, 0));
                row.addView(h);
                row.addView(ProUiWidgets.makeProSliderRow(a, "Volume", 0, 150, Math.round(ac.volume * 100), 100, "%", a.dp, v -> ac.volume = v / 100f, save));
                if (isMus) {
                    row.addView(ProUiWidgets.makeToggleRow(a, "Auto-Duck under Voiceover", "Smoothly lower BGM during speech", ac.autoDuck, KinePlotTheme.CYAN, a.dp, on -> { ac.autoDuck = on; save.run(); }));
                    row.addView(ProUiWidgets.makePickerRow(a, "EQ Preset", EQ_LABELS, idxOf(EQ_KEYS, ac.eqPreset), a.dp, idx -> { ac.eqPreset = EQ_KEYS[idx]; save.run(); }));
                }
                mixCard.addView(row, a.lpRowMargin(0, 0, 0, 7));
            }
            pane.addView(mixCard, a.lpRowMargin(0, 0, 0, 9));

            LinearLayout sfxCard = ProUiWidgets.makeSectionCard(a, "DOCUMENTARY SFX SOUNDBOARD", a.dp);
            sfxCard.addView(ProUiWidgets.makeToggleRow(a, "Live Procedural SFX", "Play audio hits on card entrances", a.sfxEngine != null && a.sfxEngine.isEnabled(), KinePlotTheme.CYAN, a.dp, on -> { if (a.sfxEngine != null) a.sfxEngine.setEnabled(on); }));
            sfxCard.addView(ProUiWidgets.makeProSliderRow(a, "Master SFX Volume", 0, 100, Math.round(a.project.sfxVolume * 100), 85, "%", a.dp, v -> {
                a.project.sfxVolume = v / 100f; if (a.sfxEngine != null) a.sfxEngine.setVolume(a.project.sfxVolume);
            }, save));
            String[][] sfxs = {{"slam", "Slam"}, {"whoosh", "Whoosh"}, {"stamp", "Stamp"}, {"type", "Typewriter"}, {"riser", "Riser"}, {"glitch", "Glitch"}};
            for (int r = 0; r < sfxs.length; r += 3) {
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 3; c++) {
                    String[] sf = sfxs[r + c];
                    TextView b = a.makeChip(sf[1], 0xFF171C28, 0xFFBAE6FD);
                    b.setGravity(Gravity.CENTER); b.setPadding(a.d(6), a.d(8), a.d(6), a.d(8));
                    b.setOnClickListener(v -> { if (a.sfxEngine != null) a.sfxEngine.playAsync(sf[0]); });
                    row.addView(b, a.lpGrid(c == 0 ? 0 : 3, c == 2 ? 0 : 3));
                }
                sfxCard.addView(row, a.lpRowMargin(0, 4, 0, 3));
            }
            pane.addView(sfxCard);
        };

        addSubTabHost(a, body, tabs, pane, builders, 0);
    }

    // =========================================================================
    // 4. CAMERA STUDIO — 5 PRESETS + AUTO-CHOREOGRAPH + BEZIER EASING
    // =========================================================================
    static void buildCameraTray(StudioActivity a, LinearLayout body) {
        ProjectModel.CameraState cam = a.stageView.getCameraState().copy();
        Runnable save = () -> a.repo.saveProject(a.project);

        LinearLayout preCard = ProUiWidgets.makeSectionCard(a, "CAMERA PRESETS & AUTO-CHOREOGRAPH", a.dp);
        String[] pNames = {"Flat", "Hero 3D", "Isometric", "Side L", "Side R"};
        String[] pVals = {"0,0,0,1.0", "6,-8,-2,1.18", "18,-22,4,0.92", "4,-24,0,1.12", "4,24,0,1.12"};
        preCard.addView(KinePlotTheme.makeSegmentedBar(a, pNames, 1, true, a.dp, (idx, l) -> {
            String[] pts = pVals[idx].split(",");
            ProjectModel.CameraState c = a.stageView.getCameraState().copy();
            c.pitchX = Float.parseFloat(pts[0]); c.yawY = Float.parseFloat(pts[1]);
            c.spinZ = Float.parseFloat(pts[2]); c.zoom = Float.parseFloat(pts[3]);
            a.stageView.setCameraState(c);
            if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase);
            a.timelineView.invalidate();
        }), a.lpRowMargin(0, 0, 0, 8));

        LinearLayout acts = new LinearLayout(a); acts.setOrientation(LinearLayout.HORIZONTAL);
        TextView choreo = a.makeChip("Auto-Choreograph", 0xFF332612, 0xFFE9A84C); choreo.setGravity(Gravity.CENTER);
        choreo.setOnClickListener(v -> {
            int n = MotionEngine.autoChoreograph(a.project);
            a.pushUndoState(); save.run(); a.updateTimeUi(); a.populateSplitTray("camera");
            Toast.makeText(a, "Generated " + n + " cinema camera keyframes", Toast.LENGTH_SHORT).show();
        });
        TextView saveKf = a.makeChip("Save Keyframe", 0xFF142A3E, KinePlotTheme.CYAN); saveKf.setGravity(Gravity.CENTER);
        saveKf.setOnClickListener(v -> {
            a.project.upsertCameraKeyframe(a.currentTimeSec, a.stageView.getCameraState(), a.activeCamEase);
            a.pushUndoState(); save.run(); a.timelineView.invalidate(); a.populateSplitTray("camera");
        });
        TextView rst = a.makeChip("Reset", 0xFF28181A, 0xFFFF8A80); rst.setGravity(Gravity.CENTER);
        rst.setOnClickListener(v -> {
            ProjectModel.CameraState def = new ProjectModel.CameraState();
            a.stageView.setCameraState(def);
            if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, def, a.activeCamEase);
            a.timelineView.invalidate(); a.populateSplitTray("camera");
        });
        acts.addView(choreo, a.lpGrid(0, 3)); acts.addView(saveKf, a.lpGrid(3, 3)); acts.addView(rst, a.lpGrid(3, 0));
        preCard.addView(acts, a.lpRowMargin(0, 0, 0, 8));
        preCard.addView(ProUiWidgets.makeEasingPickerRow(a, "Keyframe Easing", idxOf(MotionEngine.EASING_KEYS, a.activeCamEase), a.dp, idx -> a.activeCamEase = MotionEngine.EASING_KEYS[idx]));
        body.addView(preCard, a.lpRowMargin(0, 0, 0, 9));

        LinearLayout rigCard = ProUiWidgets.makeSectionCard(a, "3D CAMERA RIG (TAP VALUE TO RESET)", a.dp);
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Position X", -800, 800, Math.round(cam.posX), 0, "", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.posX = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Position Y", -500, 500, Math.round(cam.posY), 0, "", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.posY = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Depth Z", 200, 1400, Math.round(cam.depthZ), 650, "", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.depthZ = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Zoom", 25, 450, Math.round(cam.zoom * 100), 100, "%", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.zoom = v / 100f; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Field of View", 28, 100, Math.round(cam.fov), 55, "°", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.fov = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Roll Z", -180, 180, Math.round(cam.spinZ), 0, "°", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.spinZ = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Yaw Y", -45, 45, Math.round(cam.yawY), 0, "°", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.yawY = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        rigCard.addView(ProUiWidgets.makeProSliderRow(a, "Pitch X", -35, 35, Math.round(cam.pitchX), 0, "°", a.dp, v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.pitchX = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); }, save));
        body.addView(rigCard, a.lpRowMargin(0, 0, 0, 9));

        if (!a.project.cameraKeyframes.isEmpty()) {
            LinearLayout kfList = ProUiWidgets.makeSectionCard(a, "CAMERA KEYFRAMES (" + a.project.cameraKeyframes.size() + ")", a.dp);
            for (ProjectModel.CameraKeyframe kf : new ArrayList<>(a.project.cameraKeyframes)) {
                LinearLayout krow = new LinearLayout(a); krow.setOrientation(LinearLayout.HORIZONTAL); krow.setGravity(Gravity.CENTER_VERTICAL);
                krow.setPadding(a.d(8), a.d(6), a.d(6), a.d(6));
                krow.setBackground(KinePlotTheme.roundBg(0xFF171B26, 0x14FFFFFF, 9, a.dp));
                TextView klbl = new TextView(a);
                klbl.setText(String.format(Locale.US, "%.2fs · %.2f× · %s", kf.timeSec, kf.zoom, kf.easing));
                klbl.setTextColor(KinePlotTheme.CYAN); klbl.setTextSize(10.5f); klbl.setTypeface(KinePlotTheme.mono(a));
                klbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                krow.addView(klbl);
                TextView jmp = a.makeChip("Jump", 0xFF1F2636, Color.WHITE);
                jmp.setOnClickListener(v -> { a.currentTimeSec = kf.timeSec; a.updateTimeUi(); });
                krow.addView(jmp, a.lpMargin(0, 0, 5, 0));
                ImageView kdel = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                kdel.setOnClickListener(v -> { a.project.cameraKeyframes.remove(kf); save.run(); a.timelineView.invalidate(); a.populateSplitTray("camera"); });
                krow.addView(kdel, a.lpFixed(28, 26, 0, 0, 0, 0));
                kfList.addView(krow, a.lpRowMargin(0, 0, 0, 5));
            }
            body.addView(kfList);
        }
    }

    // =========================================================================
    // 5. LAYERS & CONNECTORS — CRISP VECTOR ICONS (ZERO EMOJIS!)
    // =========================================================================
    static void buildLayersTray(StudioActivity a, LinearLayout body) {
        Runnable save = () -> a.repo.saveProject(a.project);
        LinearLayout topTools = new LinearLayout(a); topTools.setOrientation(LinearLayout.HORIZONTAL); topTools.setGravity(Gravity.CENTER_VERTICAL);
        EditText searchEt = makeProInput(a, "", "Search layers...");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.rightMargin = a.d(6);
        topTools.addView(searchEt, slp);
        TextView showAll = a.makeChip("Show All", 0xFF142438, KinePlotTheme.CYAN);
        showAll.setOnClickListener(v -> { for (ProjectModel.BoardElement e : a.project.elements) e.visible = true; save.run(); a.stageView.invalidate(); a.populateSplitTray("layers"); });
        TextView unlkAll = a.makeChip("Unlock", 0xFF262014, 0xFFE9A84C);
        unlkAll.setOnClickListener(v -> { for (ProjectModel.BoardElement e : a.project.elements) e.locked = false; save.run(); a.populateSplitTray("layers"); });
        topTools.addView(showAll, a.lpMargin(0, 0, 4, 0)); topTools.addView(unlkAll);
        body.addView(topTools, a.lpRowMargin(0, 0, 0, 8));

        LinearLayout listHost = new LinearLayout(a); listHost.setOrientation(LinearLayout.VERTICAL);
        Runnable renderRows = () -> {
            listHost.removeAllViews();
            String q = searchEt.getText().toString().trim().toLowerCase(Locale.US);
            for (int i = a.project.elements.size() - 1; i >= 0; i--) {
                ProjectModel.BoardElement el = a.project.elements.get(i);
                if (!q.isEmpty() && !el.title.toLowerCase(Locale.US).contains(q) && !el.type.toLowerCase(Locale.US).contains(q)) continue;
                boolean sel = el.id.equals(a.selectedId);
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(a.d(10), a.d(7), a.d(8), a.d(7));
                row.setBackground(KinePlotTheme.roundBg(sel ? 0xFF1A2940 : 0xFF11141C, sel ? KinePlotTheme.CYAN : 0x16FFFFFF, 11, a.dp));

                LinearLayout info = new LinearLayout(a); info.setOrientation(LinearLayout.VERTICAL);
                info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView t = new TextView(a); t.setText(el.title); t.setTextColor(Color.WHITE); t.setTextSize(12f); t.setTypeface(KinePlotTheme.bodyBold(a));
                TextView sub = new TextView(a); sub.setText(String.format(Locale.US, "%s · %.1f–%.1fs", el.type.toUpperCase(Locale.US), el.startSec, el.endSec));
                sub.setTextColor(0xFF7B859A); sub.setTextSize(9.5f); sub.setTypeface(KinePlotTheme.mono(a));
                info.addView(t); info.addView(sub); row.addView(info);

                ImageView lk = a.makeVecIconBtn(el.locked ? "lock" : "unlock", el.locked ? 0xFF332612 : 0xFF181D29, el.locked ? 0xFFE9A84C : 0xFF9DA6B8, 30, 28);
                lk.setOnClickListener(v -> { el.locked = !el.locked; save.run(); a.populateSplitTray("layers"); });
                row.addView(lk, a.lpFixed(30, 28, 0, 0, 4, 0));

                ImageView vis = a.makeVecIconBtn(el.visible ? "eye_on" : "eye_off", 0xFF181D29, el.visible ? KinePlotTheme.CYAN : 0xFF6B768B, 30, 28);
                vis.setOnClickListener(v -> { el.visible = !el.visible; save.run(); a.stageView.invalidate(); a.populateSplitTray("layers"); });
                row.addView(vis, a.lpFixed(30, 28, 0, 0, 4, 0));

                ImageView del = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 30, 28);
                del.setOnClickListener(v -> { a.selectedId = el.id; a.deleteSelected(); a.populateSplitTray("layers"); });
                row.addView(del, a.lpFixed(30, 28, 0, 0, 0, 0));

                row.setOnClickListener(v -> {
                    a.selectedId = el.id; a.stageView.setSelectedId(a.selectedId); a.timelineView.setSelectedId(a.selectedId);
                    a.updateSelectionChrome(); a.populateSplitTray("layers");
                });
                listHost.addView(row, a.lpRowMargin(0, 0, 0, 6));
            }
        };
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { renderRows.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        body.addView(listHost);
        renderRows.run();

        if (!a.project.connections.isEmpty()) {
            LinearLayout cSec = ProUiWidgets.makeSectionCard(a, "YARN & SMART CONNECTORS (" + a.project.connections.size() + ")", a.dp);
            for (ProjectModel.YarnConnection cn : new ArrayList<>(a.project.connections)) {
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(a.d(8), a.d(7), a.d(8), a.d(7));
                row.setBackground(KinePlotTheme.roundBg(0xFF171B26, 0x16FFFFFF, 10, a.dp));
                LinearLayout hdr = new LinearLayout(a); hdr.setOrientation(LinearLayout.HORIZONTAL); hdr.setGravity(Gravity.CENTER_VERTICAL);
                TextView lbl = new TextView(a); lbl.setText((cn.label.isEmpty() ? "LINK" : cn.label));
                lbl.setTextColor(cn.color); lbl.setTextSize(11.5f); lbl.setTypeface(KinePlotTheme.bodyBold(a));
                lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                hdr.addView(lbl);
                ImageView del = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                del.setOnClickListener(v -> { a.project.connections.remove(cn); save.run(); a.stageView.invalidate(); a.populateSplitTray("layers"); });
                hdr.addView(del, a.lpFixed(28, 26, 0, 0, 0, 0));
                row.addView(hdr, a.lpRowMargin(0, 0, 0, 5));
                row.addView(ProUiWidgets.makePickerRow(a, "Line Style (12)", CONN_LABELS, idxOf(CONN_KEYS, cn.style), a.dp, idx -> {
                    cn.style = CONN_KEYS[idx]; cn.dashed = "dashed".equals(cn.style) || "dashedArrow".equals(cn.style);
                    save.run(); a.stageView.invalidate();
                }), a.lpRowMargin(0, 0, 0, 5));
                row.addView(ProUiWidgets.makeToggleRow(a, "Signal Pulse", "Animated data bead along link", cn.pulse, KinePlotTheme.CYAN, a.dp, on -> { cn.pulse = on; save.run(); a.stageView.invalidate(); }));
                row.addView(ProUiWidgets.makeProSliderRow(a, "Curve Sag", 0, 120, Math.round(cn.sag), 42, "px", a.dp, v -> { cn.sag = v; a.stageView.invalidate(); }, save));
                cSec.addView(row, a.lpRowMargin(0, 0, 0, 7));
            }
            body.addView(cSec, a.lpRowMargin(0, 6, 0, 0));
        }
    }

    // =========================================================================
    // 6. PROJECT & TEMPLATES (ALL 22 TEMPLATES + JSON BACKUP/IMPORT)
    // =========================================================================
    static void buildProjectTray(StudioActivity a, LinearLayout body) {
        Runnable save = () -> a.repo.saveProject(a.project);
        LinearLayout metaCard = ProUiWidgets.makeSectionCard(a, "PROJECT SETTINGS", a.dp);
        LinearLayout renRow = new LinearLayout(a); renRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText et = makeProInput(a, a.project.title, "Board Title");
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = a.d(8);
        TextView saveName = a.makeChip("Save", Color.WHITE, 0xFF090A0D);
        saveName.setTypeface(KinePlotTheme.display(a));
        saveName.setOnClickListener(v -> { a.project.title = et.getText().toString().trim(); save.run(); a.bindProjectToViews(); Toast.makeText(a, "Renamed", Toast.LENGTH_SHORT).show(); });
        renRow.addView(et, etLp); renRow.addView(saveName);
        metaCard.addView(renRow, a.lpRowMargin(0, 0, 0, 8));

        String[] ratios = {"16:9", "9:16", "1:1", "21:9", "4:5"};
        metaCard.addView(KinePlotTheme.makeSegmentedBar(a, ratios, idxOf(ratios, a.project.aspect), true, a.dp, (i, l) -> {
            a.project.aspect = ratios[i]; save.run(); a.bindProjectToViews();
        }), a.lpRowMargin(0, 0, 0, 8));

        metaCard.addView(ProUiWidgets.makeProSliderRow(a, "Duration", 4, 120, Math.round(a.project.durationSec), 14, "s", a.dp, v -> {
            a.project.durationSec = v; a.timelineView.invalidate();
        }, save));
        body.addView(metaCard, a.lpRowMargin(0, 0, 0, 9));

        LinearLayout ioCard = ProUiWidgets.makeSectionCard(a, "BACKUP & TEMPLATES (22 TEMPLATES)", a.dp);
        LinearLayout ioRow = new LinearLayout(a); ioRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView expJson = a.makeChip("Save JSON Backup", 0xFF142438, KinePlotTheme.CYAN); expJson.setGravity(Gravity.CENTER); expJson.setPadding(a.d(8), a.d(9), a.d(8), a.d(9));
        expJson.setOnClickListener(v -> a.exportProjectJsonFile());
        TextView impJson = a.makeChip("Import JSON", 0xFF171C28, Color.WHITE); impJson.setGravity(Gravity.CENTER); impJson.setPadding(a.d(8), a.d(9), a.d(8), a.d(9));
        impJson.setOnClickListener(v -> a.importProjectJsonFile());
        ioRow.addView(expJson, a.lpGrid(0, 4)); ioRow.addView(impJson, a.lpGrid(4, 0));
        ioCard.addView(ioRow, a.lpRowMargin(0, 0, 0, 8));

        String[] tplNames = new String[STUDIO_TEMPLATES.length];
        for (int i = 0; i < STUDIO_TEMPLATES.length; i++) tplNames[i] = STUDIO_TEMPLATES[i][1];
        ioCard.addView(ProUiWidgets.makePickerRow(a, "Load Template (22)", tplNames, 0, a.dp, idx -> {
            String keepId = a.project.id;
            a.project = ProjectModel.Project.createTemplateByKey(STUDIO_TEMPLATES[idx][0]);
            a.project.id = keepId;
            save.run(); a.pushUndoState(); a.bindProjectToViews(); a.closeSplitTray();
            Toast.makeText(a, "Loaded: " + STUDIO_TEMPLATES[idx][1], Toast.LENGTH_SHORT).show();
        }));
        body.addView(ioCard);
    }

    // =========================================================================
    // 7. EXPORT SUITE — CLEAN PRO SHEET (MP4 + PNG + RANGE + THERMAL)
    // =========================================================================
    static void buildExportTray(StudioActivity a, LinearLayout body) {
        a.togglePlayback(false);
        final int[] selRes = {AppSettings.getDefaultRes(a)};
        final int[] selFps = {AppSettings.getDefaultFps(a)};
        final int[] selBr = {18_000_000};
        final String[] selThermal = {AppSettings.getDefaultThermal(a)};
        final boolean[] sel3D = {a.project.is3D};
        final boolean[] selAudio = {true};
        final boolean[] selSection = {false};
        final float[] rangeIn = {0f};
        final float[] rangeOut = {a.project.durationSec};

        LinearLayout specCard = ProUiWidgets.makeSectionCard(a, "HARDWARE MEDIACODEC ENGINE", a.dp);
        TextView riskBadge = new TextView(a);
        Runnable updateRisk = () -> {
            int[] dims = a.project.getExportDimensions(selRes[0]);
            float span = selSection[0] ? Math.max(0.5f, rangeOut[0] - rangeIn[0]) : a.project.durationSec;
            float estMB = (span * selBr[0]) / 8f / (1024f * 1024f);
            riskBadge.setText(String.format(Locale.US, "%s H.264 MP4 · %d×%d (%s) · %d FPS · %.1fs · ~%.1f MB",
                    sel3D[0] ? "3D" : "2D", dims[0], dims[1], a.project.aspect, selFps[0], span, estMB));
        };
        riskBadge.setTextColor(0xFF4ADE80); riskBadge.setTextSize(10.5f); riskBadge.setTypeface(KinePlotTheme.mono(a));
        riskBadge.setPadding(a.d(10), a.d(8), a.d(10), a.d(8));
        riskBadge.setBackground(KinePlotTheme.roundBg(0x1A22C55E, 0x4422C55E, 9, a.dp));
        updateRisk.run();
        specCard.addView(riskBadge, a.lpRowMargin(0, 0, 0, 8));

        int resDef = selRes[0] == 720 ? 0 : (selRes[0] == 1440 ? 2 : (selRes[0] >= 2160 ? 3 : 1));
        specCard.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"720p", "1080p", "1440p", "4K UHD"},
                resDef, true, a.dp, (idx, l) -> { selRes[0] = idx == 0 ? 720 : (idx == 1 ? 1080 : (idx == 2 ? 1440 : 2160)); updateRisk.run(); }), a.lpRowMargin(0, 0, 0, 6));

        int fpsDef = selFps[0] == 24 ? 0 : (selFps[0] == 60 ? 2 : 1);
        specCard.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"24 fps", "30 fps", "60 fps"},
                fpsDef, true, a.dp, (idx, l) -> { selFps[0] = idx == 0 ? 24 : (idx == 2 ? 60 : 30); updateRisk.run(); }), a.lpRowMargin(0, 0, 0, 6));

        specCard.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"5M", "10M", "18M", "30M", "50M", "80M"},
                2, false, a.dp, (idx, l) -> { int[] brs = {5_000_000, 10_000_000, 18_000_000, 30_000_000, 50_000_000, 80_000_000}; selBr[0] = brs[idx]; updateRisk.run(); }), a.lpRowMargin(0, 0, 0, 6));

        LinearLayout mRow = new LinearLayout(a); mRow.setOrientation(LinearLayout.HORIZONTAL);
        mRow.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"3D Cam", "2D Flat"}, sel3D[0] ? 0 : 1, true, a.dp, (i, l) -> { sel3D[0] = i == 0; updateRisk.run(); }), a.lpGrid(0, 3));
        mRow.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Audio ON", "Silent"}, 0, false, a.dp, (i, l) -> selAudio[0] = i == 0), a.lpGrid(3, 0));
        specCard.addView(mRow, a.lpRowMargin(0, 0, 0, 6));

        int thDef = "cool".equals(selThermal[0]) ? 0 : ("fast".equals(selThermal[0]) ? 2 : 1);
        specCard.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Cool", "Balanced", "Turbo"},
                thDef, false, a.dp, (idx, l) -> selThermal[0] = idx == 0 ? "cool" : (idx == 2 ? "fast" : "balanced")));
        body.addView(specCard, a.lpRowMargin(0, 0, 0, 9));

        ProgressBar pb = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100); pb.setProgress(0);
        body.addView(pb, a.lpRowMargin(0, 2, 0, 4));
        TextView statusTv = new TextView(a);
        statusTv.setText("Saves directly to Downloads/KinePlot/");
        statusTv.setTextColor(0xFF8C97AC); statusTv.setTextSize(10.5f); statusTv.setTypeface(KinePlotTheme.body(a));
        body.addView(statusTv, a.lpRowMargin(0, 0, 0, 8));

        NativeVideoExporter exporter = new NativeVideoExporter();
        final Uri[] exportedUri = {null};
        LinearLayout btnRow = new LinearLayout(a); btnRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView pngBtn = a.makeChip("PNG Frame", 0xFF171C28, KinePlotTheme.CYAN);
        pngBtn.setPadding(a.d(12), a.d(11), a.d(12), a.d(11));

        TextView startBtn = a.makeChip("Render MP4", KinePlotTheme.CRIMSON, Color.WHITE);
        startBtn.setTypeface(KinePlotTheme.display(a)); startBtn.setGravity(Gravity.CENTER);
        startBtn.setPadding(a.d(12), a.d(11), a.d(12), a.d(11));
        startBtn.setBackground(KinePlotTheme.rippleBg(KinePlotTheme.CRIMSON, 0, 12, a.dp));
        startBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView shareBtn = a.makeChip("Share", 0xFF1B3B2B, 0xFF4ADE80);
        shareBtn.setPadding(a.d(12), a.d(11), a.d(12), a.d(11)); shareBtn.setVisibility(View.GONE);
        shareBtn.setOnClickListener(v -> {
            if (exportedUri[0] != null) {
                Intent sh = new Intent(Intent.ACTION_SEND); sh.setType("*/*"); sh.putExtra(Intent.EXTRA_STREAM, exportedUri[0]);
                sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); a.startActivity(Intent.createChooser(sh, "Share Export"));
            }
        });
        pngBtn.setOnClickListener(v -> {
            pngBtn.setEnabled(false);
            exporter.exportPngAsync(a, a.project, a.currentTimeSec, selRes[0], new NativeVideoExporter.Callback() {
                @Override public void onProgress(int pct, String st) { a.runOnUiThread(() -> { pb.setProgress(pct); statusTv.setText(st); }); }
                @Override public void onComplete(Uri u, String fn, long sz) { a.runOnUiThread(() -> { exportedUri[0] = u; pngBtn.setEnabled(true); shareBtn.setVisibility(View.VISIBLE); Toast.makeText(a, "Saved PNG: " + fn, Toast.LENGTH_LONG).show(); }); }
                @Override public void onError(String msg) { a.runOnUiThread(() -> { statusTv.setText(msg); pngBtn.setEnabled(true); }); }
            });
        });
        startBtn.setOnClickListener(v -> {
            startBtn.setEnabled(false); startBtn.setAlpha(0.55f);
            exporter.exportAsync(a, a.project, selRes[0], selFps[0], selBr[0], selThermal[0], 0f, a.project.durationSec, selAudio[0], sel3D[0], new NativeVideoExporter.Callback() {
                @Override public void onProgress(int pct, String status) { a.runOnUiThread(() -> { pb.setProgress(pct); statusTv.setText(status); }); }
                @Override public void onComplete(Uri u, String fn, long sz) { a.runOnUiThread(() -> { exportedUri[0] = u; pb.setProgress(100); startBtn.setEnabled(true); startBtn.setAlpha(1f); shareBtn.setVisibility(View.VISIBLE); Toast.makeText(a, "Saved: " + fn, Toast.LENGTH_LONG).show(); }); }
                @Override public void onError(String msg) { a.runOnUiThread(() -> { statusTv.setText(msg); startBtn.setEnabled(true); startBtn.setAlpha(1f); }); }
            });
        });
        btnRow.addView(pngBtn, a.lpMargin(0, 0, 6, 0)); btnRow.addView(startBtn); btnRow.addView(shareBtn, a.lpMargin(6, 0, 0, 0));
        body.addView(btnRow);
    }

    private static EditText makeProInput(StudioActivity a, String text, String hint) {
        EditText et = new EditText(a);
        et.setText(text); et.setHint(hint); et.setTextColor(Color.WHITE); et.setHintTextColor(0xFF5D6679);
        et.setTextSize(12.5f); et.setTypeface(KinePlotTheme.body(a));
        et.setBackground(KinePlotTheme.roundBg(0xFF171B26, 0x1EFFFFFF, 9, a.dp));
        et.setPadding(a.d(10), a.d(8), a.d(10), a.d(8));
        return et;
    }

    private static void addSubTabHost(StudioActivity a, LinearLayout body, String[] names, LinearLayout pane, Runnable[] builders, int initIdx) {
        LinearLayout bar = KinePlotTheme.makeSegmentedBar(a, names, initIdx, false, a.dp, (idx, l) -> builders[idx].run());
        body.addView(bar, a.lpRowMargin(0, 0, 0, 10));
        body.addView(pane);
        builders[initIdx].run();
    }

    private static int idxOf(String[] arr, String val) {
        if (val != null) for (int i = 0; i < arr.length; i++) if (arr[i].equals(val)) return i;
        return 0;
    }
}
