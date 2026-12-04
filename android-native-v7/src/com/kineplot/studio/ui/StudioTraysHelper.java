package com.kineplot.studio.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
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

import com.kineplot.studio.engine.Mesh3DRenderer;
import com.kineplot.studio.engine.MotionEngine;
import com.kineplot.studio.engine.NativeVideoExporter;
import com.kineplot.studio.model.ProjectModel;
import com.kineplot.studio.storage.AppSettings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Full Web-App Feature Parity Split-Deck Trays for StudioActivity (v7.2.0).
 * Houses all 8 Pro Trays: Add (14 assets + 4 media), Edit (4 sub-tabs incl. 20 3D shapes,
 * 11 text presets, 14 text anims, 18 in / 12 out / 10 loop anims, 14 easings, 12 pins,
 * 5 LUTs, Multi/Group Align+Distribute+Stagger), Board FX (31 surfaces, Spotlight,
 * 5 particles, 8 grades, Letterbox, CCTV, Audio/Music Mixer & SFX Soundboard),
 * Camera (5 presets + Auto-Choreograph + FOV/DOF/Easing), Layers (Search/ShowAll/UnlockAll + 12 connector styles),
 * Project (5 aspects, 17+ templates, JSON export/import), and Export (MP4 + PNG + Section Range).
 */
final class StudioTraysHelper {

    private static final String[] PIN_KEYS = {
            "pushpin", "tape", "tapeCorners", "tapeFourCorners", "tapeDouble", "tapeCross",
            "tapeClear", "tapeDuct", "tapeCrime", "tapeRed", "tapeBlack", "none"
    };
    private static final String[] PIN_LABELS = {
            "Pushpin", "Top Tape", "2 Corners", "4 Corners", "Double Tape", "X Cross",
            "Clear Tape", "Duct Tape", "Crime Tape", "Red Seal", "Gaffer", "None"
    };
    private static final String[] CONN_KEYS = {
            "yarn", "arrow", "doubleArrow", "dashed", "dashedArrow", "dotted",
            "neon", "neonArrow", "doubleLine", "handDrawn", "lightning", "chain"
    };
    private static final String[] CONN_LABELS = {
            "Yarn", "Arrow", "2-Way", "Dashed", "Dash Arrow", "Dotted",
            "Neon", "Neon Arrow", "Double", "Marker", "Lightning", "Chain"
    };
    private static final String[] GRADE_KEYS = {
            "none", "noir", "tealOrange", "coldCrime", "vintage70s", "cyber", "highContrastBW", "bleachBypass"
    };
    private static final String[] GRADE_LABELS = {
            "Natural", "Netflix Noir", "Teal & Orange", "Cold Crime", "70s Archive", "Cyber", "Hi-Con B&W", "Bleach"
    };
    private static final String[] PARTICLE_KEYS = {"dust", "rain", "embers", "ash", "matrix"};
    private static final String[] PARTICLE_LABELS = {"Dust", "Noir Rain", "Embers", "Ash", "Matrix"};
    private static final String[] LUT_KEYS = {"none", "noir", "sepia", "cold", "cctv"};
    private static final String[] LUT_LABELS = {"Original", "Noir B&W", "Sepia", "Cold Doc", "CCTV"};
    private static final String[] BLEND_KEYS = {"normal", "screen", "multiply", "overlay", "lighter"};
    private static final String[] BLEND_LABELS = {"Normal", "Screen", "Multiply", "Overlay", "Add Glow"};
    private static final String[] EQ_KEYS = {"flat", "vocalDock", "warmCinema", "muffled", "vintage", "bassBoost"};
    private static final String[] EQ_LABELS = {"Flat", "Vocal Pocket", "Warm Cinema", "Muffled", "Vintage", "Tension Bass"};

    private static final String[][] REPLACE_TYPES = {
            {"polaroid", "Polaroid"}, {"image", "Image"}, {"video", "Video"}, {"suspect", "Suspect"},
            {"dossier", "Dossier"}, {"newspaper", "Press"}, {"sticky", "Sticky"}, {"stamp", "Stamp"},
            {"audio_card", "Wiretap"}, {"radar", "Map Intel"}, {"marker_circle", "Marker FX"},
            {"text", "Kinetic Txt"}, {"shape3d", "3D Shape"}, {"connector", "Connector"}
    };

    private static final String[][] STUDIO_TEMPLATES = {
            {"truecrime", "True Crime Conspiracy"}, {"heist", "Follow The Money"}, {"coldwar", "Cold War Dossier"},
            {"editorial", "Documentary Essay"}, {"viral916", "9:16 Viral Hook"}, {"fraud", "Tech Fraud & Leak"},
            {"coldcase", "Unsolved Cold Case"}, {"cyber", "Cyber Espionage"}, {"archive", "1924 Archive"},
            {"monopoly", "Corporate Power Web"}, {"showcase3d", "3D Master Showcase"}, {"trailer", "21:9 Cinema Trailer"},
            {"birthday", "Birthday Velvet"}, {"bday_gold", "Royal Gold Gala"}, {"bday_neon", "Neon Party 9:16"},
            {"whiteboard", "Whiteboard Lecture"}, {"blank", "Blank Canvas"}
    };

    private StudioTraysHelper() {}

    // =========================================================================
    // 1. ADD TRAY — ALL 14 WEB APP ASSET TYPES + 4 MEDIA IMPORTS
    // =========================================================================
    static void buildAddTray(StudioActivity a, LinearLayout body) {
        a.addTraySectionLabel(body, "ALL 14 STUDIO ASSETS & 3D OBJECTS");
        String[][] items = {
                {"polaroid",      "Polaroid",    "Framed photo",  "photo",          "#4CC2FF"},
                {"image",         "Raw Image",   "PNG cutout",    "photo",          "#38BDF8"},
                {"suspect",       "Suspect Card","Mugshot file",  "target",         "#F87171"},
                {"dossier",       "Dossier",     "Redacted doc",  "doc",            "#E9A84C"},
                {"newspaper",     "Press Clip",  "Headline tear", "doc",            "#E9A84C"},
                {"sticky",        "Sticky Note", "Handwritten",   "doc",            "#FBBF24"},
                {"stamp",         "Ink Stamp",   "Slam seal",     "target",         "#F87171"},
                {"audio_card",    "Wiretap",     "Live waveform", "wave",           "#4ADE80"},
                {"radar",         "Map Intel",   "Radar sweep",   "target",         "#4ADE80"},
                {"marker_circle", "Marker FX",   "4 draw shapes", "edit",           "#F87171"},
                {"highlighter",   "Highlight",   "Yellow sweep",  "edit",           "#FBBF24"},
                {"text",          "Kinetic Txt", "14 animations", "text_t",         "#E9A84C"},
                {"shape3d",       "3D Shape",    "20 3D meshes",  "layers",         "#C084FC"},
                {"connector",     "Connector",   "12 line styles","arrow_up_right", "#4CC2FF"},
                {"yarn_tool",     "Tie Yarn",    "Pin-to-pin",    "arrow_up_right", "#E5383B"},
        };
        for (int i = 0; i < items.length; i += 3) {
            LinearLayout r = new LinearLayout(a);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                if (i + c < items.length) {
                    String[] it = items[i + c];
                    r.addView(a.makeProAssetTile(it[1], it[2], it[3], Color.parseColor(it[4]), () -> {
                        if ("yarn_tool".equals(it[0])) {
                            a.setToolMode("yarn");
                            a.closeSplitTray();
                            Toast.makeText(a, "Tap Source card → Tap Target card to connect", Toast.LENGTH_SHORT).show();
                        } else if ("image".equals(it[0])) {
                            a.pickMedia("image/*", StudioActivity.REQ_PICK_IMAGE);
                        } else {
                            a.addElementOfType(it[0], it[1], "");
                            a.closeSplitTray();
                        }
                    }), a.lpGrid(c == 0 ? 0 : 3, c == 2 ? 0 : 3));
                } else {
                    r.addView(new View(a), a.lpGrid(3, 0));
                }
            }
            body.addView(r, a.lpRowMargin(0, 0, 0, 7));
        }

        a.addTraySectionLabel(body, "IMPORT MEDIA FROM PHONE");
        LinearLayout mediaRow = new LinearLayout(a);
        mediaRow.setOrientation(LinearLayout.HORIZONTAL);
        mediaRow.addView(a.makeImportCard("Photo", "photo", KinePlotTheme.CYAN, () -> a.pickMedia("image/*", StudioActivity.REQ_PICK_IMAGE)), a.lpGrid(0, 3));
        mediaRow.addView(a.makeImportCard("Video", "video", 0xFFC084FC, () -> a.pickMedia("video/*", StudioActivity.REQ_PICK_VIDEO)), a.lpGrid(3, 3));
        mediaRow.addView(a.makeImportCard("Voiceover", "mic", 0xFF4ADE80, () -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_AUDIO)), a.lpGrid(3, 3));
        mediaRow.addView(a.makeImportCard("Music", "wave", 0xFFF59E0B, () -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_MUSIC)), a.lpGrid(3, 0));
        body.addView(mediaRow, a.lpRowMargin(0, 0, 0, 8));
    }

    // =========================================================================
    // 2. EDIT TRAY — 4 PRO SUB-TABS (CONTENT | 3D & LOOK | MOTION & KF | MULTI/GROUP)
    // =========================================================================
    static void buildEditTray(StudioActivity a, LinearLayout body) {
        ProjectModel.BoardElement sel = a.findSelected();
        if (sel == null && a.multiSelectedIds.size() < 2) {
            TextView hdr = new TextView(a);
            hdr.setText("Select an Item to Inspect");
            hdr.setTextColor(Color.WHITE); hdr.setTextSize(13.5f); hdr.setTypeface(KinePlotTheme.display(a));
            body.addView(hdr, a.lpRowMargin(0, 2, 0, 3));
            TextView sub = new TextView(a);
            sub.setText("Tap any element on the 3D stage, or quick-pick below:");
            sub.setTextColor(0xFF8C97AC); sub.setTextSize(11f); sub.setTypeface(KinePlotTheme.body(a));
            body.addView(sub, a.lpRowMargin(0, 0, 0, 10));

            for (int i = 0; i < a.project.elements.size(); i += 2) {
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 2 && (i + c) < a.project.elements.size(); c++) {
                    ProjectModel.BoardElement el = a.project.elements.get(i + c);
                    TextView chip = a.makeChip(el.type.toUpperCase(Locale.US) + " · " + el.title, 0xFF141820, 0xFFF5F6F8);
                    chip.setTypeface(KinePlotTheme.mono(a)); chip.setSingleLine(true); chip.setEllipsize(TextUtils.TruncateAt.END);
                    chip.setPadding(a.d(10), a.d(8), a.d(10), a.d(8));
                    chip.setOnClickListener(v -> {
                        a.selectedId = el.id; a.stageView.setSelectedId(a.selectedId); a.timelineView.setSelectedId(a.selectedId);
                        a.updateContextBar(); a.populateSplitTray("edit");
                    });
                    row.addView(chip, a.lpGrid(c == 0 ? 0 : 4, c == 1 ? 0 : 4));
                }
                body.addView(row, a.lpRowMargin(0, 0, 0, 7));
            }
            LinearLayout foot = new LinearLayout(a); foot.setOrientation(LinearLayout.HORIZONTAL);
            TextView addB = a.makeChip("+ Add Element", 0xFF142438, KinePlotTheme.CYAN);
            addB.setGravity(Gravity.CENTER); addB.setPadding(a.d(12), a.d(9), a.d(12), a.d(9));
            addB.setOnClickListener(v -> a.openSplitTray("add", "add", "Add Studio Assets"));
            TextView fxB = a.makeChip("Board & FX", 0xFF181B22, Color.WHITE);
            fxB.setGravity(Gravity.CENTER); fxB.setPadding(a.d(12), a.d(9), a.d(12), a.d(9));
            fxB.setOnClickListener(v -> a.openSplitTray("fx", "fx", "Board FX & Audio"));
            foot.addView(addB, a.lpGrid(0, 4)); foot.addView(fxB, a.lpGrid(4, 0));
            body.addView(foot, a.lpRowMargin(0, 8, 0, 0));
            return;
        }

        if (sel != null) a.splitTrayTitle.setText("Edit • " + sel.title);
        else a.splitTrayTitle.setText("Multi-Select (" + a.multiSelectedIds.size() + " items)");

        String[] names = {"Style", "3D & Look", "Motion & KF", "Align/Group"};
        LinearLayout pane = new LinearLayout(a);
        pane.setOrientation(LinearLayout.VERTICAL);
        Runnable[] builders = new Runnable[4];

        builders[0] = () -> {
            pane.removeAllViews();
            if (sel == null) { builders[3].run(); return; }
            a.addTraySectionLabel(pane, "TITLE & CONTENT");
            EditText titleEt = new EditText(a);
            titleEt.setText(sel.title); titleEt.setTextColor(Color.WHITE); titleEt.setTextSize(13f);
            titleEt.setBackground(a.makeBg(0xFF181F2E, 0xFF2B354B, 8)); titleEt.setPadding(a.d(10), a.d(7), a.d(10), a.d(7));
            pane.addView(titleEt, a.lpRowMargin(0, 0, 0, 6));

            EditText bodyEt = new EditText(a);
            bodyEt.setText(sel.body); bodyEt.setTextColor(Color.WHITE); bodyEt.setTextSize(12f);
            bodyEt.setBackground(a.makeBg(0xFF181F2E, 0xFF2B354B, 8)); bodyEt.setPadding(a.d(10), a.d(7), a.d(10), a.d(7));
            pane.addView(bodyEt, a.lpRowMargin(0, 0, 0, 7));

            TextView applyBtn = a.makeChip("✓ Apply Text Changes", Color.WHITE, 0xFF07080B);
            applyBtn.setTypeface(KinePlotTheme.display(a)); applyBtn.setGravity(Gravity.CENTER);
            applyBtn.setOnClickListener(v -> {
                sel.title = titleEt.getText().toString().trim();
                sel.body = bodyEt.getText().toString();
                a.pushUndoState(); a.repo.saveProject(a.project);
                a.stageView.invalidate(); a.timelineView.invalidate(); a.updateContextBar();
                Toast.makeText(a, "Updated!", Toast.LENGTH_SHORT).show();
            });
            pane.addView(applyBtn, a.lpRowMargin(0, 0, 0, 10));

            // Type-specific Pro Controls!
            if ("shape3d".equals(sel.type)) {
                a.addTraySectionLabel(pane, "3D SHAPE ENGINE (20 POLYHEDRA + 5 SHADERS)");
                String[] sNames = new String[Mesh3DRenderer.SHAPES_3D.length];
                int curS = 0;
                for (int i = 0; i < Mesh3DRenderer.SHAPES_3D.length; i++) {
                    sNames[i] = Mesh3DRenderer.SHAPES_3D[i][1];
                    if (Mesh3DRenderer.SHAPES_3D[i][0].equals(sel.shape3dType)) curS = i;
                }
                a.addChoiceRow(pane, "3D Mesh", sNames, curS, idx -> {
                    sel.shape3dType = Mesh3DRenderer.SHAPES_3D[idx][0];
                    a.repo.saveProject(a.project); a.stageView.invalidate();
                });
                a.addChoiceRow(pane, "Shader", Mesh3DRenderer.STYLE_LABELS, idxOf(Mesh3DRenderer.STYLES, sel.shape3dStyle), idx -> {
                    sel.shape3dStyle = Mesh3DRenderer.STYLES[idx];
                    a.repo.saveProject(a.project); a.stageView.invalidate();
                });
                a.addSlider(pane, "Spin X", -200, 200, Math.round(sel.spinX * 100), v -> { sel.spinX = v / 100f; a.stageView.invalidate(); });
                a.addSlider(pane, "Spin Y", -200, 200, Math.round(sel.spinY * 100), v -> { sel.spinY = v / 100f; a.stageView.invalidate(); });
                a.addSlider(pane, "Spin Z", -200, 200, Math.round(sel.spinZ * 100), v -> { sel.spinZ = v / 100f; a.stageView.invalidate(); });
            } else if ("text".equals(sel.type)) {
                a.addTraySectionLabel(pane, "KINETIC TYPOGRAPHY (11 PRESETS + 14 ANIMATIONS)");
                String[] pLabels = new String[MotionEngine.TEXT_PRESETS.length];
                int curP = 0;
                for (int i = 0; i < MotionEngine.TEXT_PRESETS.length; i++) {
                    pLabels[i] = MotionEngine.TEXT_PRESETS[i][1];
                    if (MotionEngine.TEXT_PRESETS[i][0].equals(sel.textPreset)) curP = i;
                }
                a.addChoiceRow(pane, "Preset", pLabels, curP, idx -> {
                    String[] pr = MotionEngine.TEXT_PRESETS[idx];
                    sel.textPreset = pr[0]; sel.textFont = pr[2]; sel.textSize = Float.parseFloat(pr[3]);
                    sel.textBgColor = Color.parseColor(pr[5]); sel.textBgEnabled = Color.alpha(sel.textBgColor) > 4;
                    sel.accentColor = Color.parseColor(pr[6]); sel.textAlign = pr[7]; sel.textAnim = pr[8];
                    a.repo.saveProject(a.project); a.stageView.invalidate();
                });
                a.addChoiceRow(pane, "Txt Anim", MotionEngine.TEXT_ANIM_LABELS, idxOf(MotionEngine.TEXT_ANIM_KEYS, sel.textAnim), idx -> {
                    sel.textAnim = MotionEngine.TEXT_ANIM_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
                });
                a.addChoiceRow(pane, "Font", new String[]{"Modern Sans", "Editorial Serif", "Tech Mono"},
                        "serif".equals(sel.textFont) ? 1 : ("mono".equals(sel.textFont) ? 2 : 0), idx -> {
                            sel.textFont = idx == 1 ? "serif" : (idx == 2 ? "mono" : "sans"); a.repo.saveProject(a.project); a.stageView.invalidate();
                        });
                a.addChoiceRow(pane, "Align", new String[]{"Left", "Center", "Right"},
                        "left".equals(sel.textAlign) ? 0 : ("right".equals(sel.textAlign) ? 2 : 1), idx -> {
                            sel.textAlign = idx == 0 ? "left" : (idx == 2 ? "right" : "center"); a.repo.saveProject(a.project); a.stageView.invalidate();
                        });
                a.addSlider(pane, "Font Sz", 14, 64, Math.round(sel.textSize), v -> { sel.textSize = v; a.stageView.invalidate(); });
                a.addSlider(pane, "Stroke", 0, 8, Math.round(sel.textStrokeWidth), v -> { sel.textStrokeWidth = v; a.stageView.invalidate(); });
                LinearLayout tRow = new LinearLayout(a); tRow.setOrientation(LinearLayout.HORIZONTAL);
                TextView bgT = a.makeChip(sel.textBgEnabled ? "BG Pill: ON" : "BG Pill: OFF", sel.textBgEnabled ? 0xFF142A3E : 0xFF141820, Color.WHITE);
                bgT.setOnClickListener(v -> { sel.textBgEnabled = !sel.textBgEnabled; a.repo.saveProject(a.project); a.stageView.invalidate(); builders[0].run(); });
                TextView upT = a.makeChip(sel.textUppercase ? "UPPERCASE" : "Normal Case", sel.textUppercase ? 0xFF2B2214 : 0xFF141820, Color.WHITE);
                upT.setOnClickListener(v -> { sel.textUppercase = !sel.textUppercase; a.repo.saveProject(a.project); a.stageView.invalidate(); builders[0].run(); });
                tRow.addView(bgT, a.lpMargin(0, 4, 6, 8)); tRow.addView(upT, a.lpMargin(0, 4, 0, 8));
                pane.addView(tRow);
            } else if ("marker_circle".equals(sel.type) || "marker".equals(sel.type)) {
                String[] ms = {"circle", "underline", "arrow", "cross"};
                a.addChoiceRow(pane, "Shape", new String[]{"Circle", "Underline", "Arrow", "X Cross"}, idxOf(ms, sel.markerShape), idx -> {
                    sel.markerShape = ms[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
                });
            } else if ("dossier".equals(sel.type)) {
                LinearLayout dRow = new LinearLayout(a); dRow.setOrientation(LinearLayout.HORIZONTAL);
                TextView redB = a.makeChip(sel.redacted ? "Unredact Bars" : "⬛ Redact Lines", sel.redacted ? 0xFF2E1418 : 0xFF141820, Color.WHITE);
                redB.setOnClickListener(v -> { sel.redacted = !sel.redacted; a.repo.saveProject(a.project); a.stageView.invalidate(); builders[0].run(); });
                TextView hlB = a.makeChip("Cycle Highlight Line", 0xFF2B2214, 0xFFFDE047);
                hlB.setOnClickListener(v -> { sel.highlightLine = (sel.highlightLine + 1) % 4; a.repo.saveProject(a.project); a.stageView.invalidate(); });
                dRow.addView(redB, a.lpMargin(0, 0, 6, 8)); dRow.addView(hlB, a.lpMargin(0, 0, 0, 8));
                pane.addView(dRow);
            } else if ("connector".equals(sel.type) || "arrow".equals(sel.type)) {
                a.addChoiceRow(pane, "Line", CONN_LABELS, idxOf(CONN_KEYS, sel.connectorStyle), idx -> {
                    sel.connectorStyle = CONN_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
                });
            } else if ("image".equals(sel.type) || "polaroid".equals(sel.type) || "video".equals(sel.type) || "suspect".equals(sel.type)) {
                String[] fits = {"cover", "contain", "fill"};
                a.addChoiceRow(pane, "Fit", new String[]{"Cover (Crop)", "Contain (PNG)", "Stretch"}, idxOf(fits, sel.imgFit), idx -> {
                    sel.imgFit = fits[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
                });
            }

            a.addTraySectionLabel(pane, "ACCENT COLOR & PIN / TAPE ATTACHMENT (12 STYLES)");
            LinearLayout swRow = new LinearLayout(a); swRow.setOrientation(LinearLayout.HORIZONTAL);
            int[] cols = {0xFFE53935, 0xFFFFB300, 0xFF4CC2FF, 0xFF22C55E, 0xFFC084FC, 0xFFF472B6, 0xFFFFFFFF, 0xFF18181B};
            for (int col : cols) {
                View sw = new View(a); sw.setBackground(a.makeBg(col, Color.WHITE, 14));
                sw.setOnClickListener(v -> { sel.accentColor = col; a.stageView.invalidate(); a.repo.saveProject(a.project); });
                swRow.addView(sw, a.lpFixed(25, 25, 0, 0, 7, 8));
            }
            pane.addView(swRow);

            a.addChoiceRow(pane, "Pin/Tape", PIN_LABELS, idxOf(PIN_KEYS, sel.pinStyle), idx -> {
                sel.pinStyle = PIN_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });

            // Replace Element Type (all 14 types!)
            String[] repLabels = new String[REPLACE_TYPES.length];
            int curRep = 0;
            for (int i = 0; i < REPLACE_TYPES.length; i++) {
                repLabels[i] = REPLACE_TYPES[i][1];
                if (REPLACE_TYPES[i][0].equals(sel.type)) curRep = i;
            }
            a.addChoiceRow(pane, "Type", repLabels, curRep, idx -> {
                sel.type = REPLACE_TYPES[idx][0];
                a.pushUndoState(); a.repo.saveProject(a.project); a.stageView.invalidate(); builders[0].run();
            });
        };

        builders[1] = () -> {
            pane.removeAllViews();
            if (sel == null) { builders[3].run(); return; }
            a.addTraySectionLabel(pane, "3D TRANSFORM & PROPORTIONS");
            a.addSlider(pane, "Width", 60, 1100, Math.round(sel.width), v -> { sel.width = v; a.stageView.invalidate(); });
            a.addSlider(pane, "Height", 32, 900, Math.round(sel.height), v -> { sel.height = v; a.stageView.invalidate(); });
            a.addSlider(pane, "Scale %", 20, 300, Math.round(sel.scale * 100), v -> { sel.scale = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Depth Z", -400, 500, Math.round(sel.z), v -> { sel.z = v; a.stageView.invalidate(); });
            a.addSlider(pane, "Rotate°", -180, 180, Math.round(sel.rotation), v -> { sel.rotation = v; a.stageView.invalidate(); });
            a.addSlider(pane, "Tilt X°", -65, 65, Math.round(sel.tiltX), v -> { sel.tiltX = v; a.stageView.invalidate(); });
            a.addSlider(pane, "Tilt Y°", -65, 65, Math.round(sel.tiltY), v -> { sel.tiltY = v; a.stageView.invalidate(); });
            a.addSlider(pane, "Skew°", -35, 35, Math.round(sel.skewX), v -> { sel.skewX = v; a.stageView.invalidate(); });

            a.addTraySectionLabel(pane, "ELEMENT COLOR LUT, GRADE & BLEND");
            a.addChoiceRow(pane, "LUT", LUT_LABELS, idxOf(LUT_KEYS, sel.lut), idx -> { sel.lut = LUT_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate(); });
            a.addChoiceRow(pane, "Blend", BLEND_LABELS, idxOf(BLEND_KEYS, sel.blendMode), idx -> { sel.blendMode = BLEND_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate(); });
            a.addSlider(pane, "Opacity", 10, 100, Math.round(sel.opacity * 100), v -> { sel.opacity = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Bright", 40, 180, Math.round(sel.brightness * 100), v -> { sel.brightness = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Contrast", 40, 180, Math.round(sel.contrast * 100), v -> { sel.contrast = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Saturate", 0, 200, Math.round(sel.saturation * 100), v -> { sel.saturation = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Glow", 0, 28, Math.round(sel.glowBlur), v -> { sel.glowBlur = v; a.stageView.invalidate(); });

            LinearLayout alignRow = new LinearLayout(a); alignRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView cx = a.makeChip("Center X", 0xFF141820, Color.WHITE);
            cx.setOnClickListener(v -> { sel.x = 0; a.repo.saveProject(a.project); a.stageView.invalidate(); });
            TextView cy = a.makeChip("Center Y", 0xFF141820, Color.WHITE);
            cy.setOnClickListener(v -> { sel.y = 0; a.repo.saveProject(a.project); a.stageView.invalidate(); });
            TextView r0 = a.makeChip("Reset 3D", 0xFF141820, Color.WHITE);
            r0.setOnClickListener(v -> { sel.rotation = 0; sel.tiltX = 0; sel.tiltY = 0; sel.skewX = 0; sel.z = 0; sel.scale = 1f; a.repo.saveProject(a.project); a.stageView.invalidate(); builders[1].run(); });
            TextView lk = a.makeChip(sel.locked ? "Unlock" : "Lock", 0xFF262014, 0xFFE9A84C);
            lk.setOnClickListener(v -> { sel.locked = !sel.locked; a.repo.saveProject(a.project); lk.setText(sel.locked ? "Unlock" : "Lock"); });
            alignRow.addView(cx, a.lpMargin(0, 6, 5, 0)); alignRow.addView(cy, a.lpMargin(0, 6, 5, 0));
            alignRow.addView(r0, a.lpMargin(0, 6, 5, 0)); alignRow.addView(lk, a.lpMargin(0, 6, 0, 0));
            pane.addView(alignRow);
        };

        builders[2] = () -> {
            pane.removeAllViews();
            if (sel == null) { builders[3].run(); return; }
            a.addTraySectionLabel(pane, "ENTRANCE (18), EXIT (12) & CONTINUOUS LOOP (10)");
            a.addChoiceRow(pane, "In Anim", MotionEngine.ENTRANCE_LABELS, idxOf(MotionEngine.ENTRANCE_KEYS, sel.inAnim), idx -> {
                sel.inAnim = MotionEngine.ENTRANCE_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });
            a.addChoiceRow(pane, "In Ease", MotionEngine.EASING_LABELS, idxOf(MotionEngine.EASING_KEYS, sel.inEase), idx -> {
                sel.inEase = MotionEngine.EASING_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });
            a.addSlider(pane, "In ms", 100, 2000, Math.round(sel.animDur * 1000), v -> { sel.animDur = v / 1000f; a.stageView.invalidate(); });

            a.addChoiceRow(pane, "Out Anim", MotionEngine.EXIT_LABELS, idxOf(MotionEngine.EXIT_KEYS, sel.outAnim), idx -> {
                sel.outAnim = MotionEngine.EXIT_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });
            a.addSlider(pane, "Out ms", 100, 2000, Math.round(sel.exitDur * 1000), v -> { sel.exitDur = v / 1000f; a.stageView.invalidate(); });

            a.addChoiceRow(pane, "Loop FX", MotionEngine.LOOP_LABELS, idxOf(MotionEngine.LOOP_KEYS, sel.loopAnim), idx -> {
                sel.loopAnim = MotionEngine.LOOP_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });
            a.addSlider(pane, "Loop Spd", 20, 300, Math.round(sel.loopSpeed * 100), v -> { sel.loopSpeed = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Loop Amp", 20, 250, Math.round(sel.loopIntensity * 100), v -> { sel.loopIntensity = v / 100f; a.stageView.invalidate(); });

            a.addTraySectionLabel(pane, "ELEMENT KEYFRAMES (" + sel.keyframes.size() + ") & MOTION PATH");
            LinearLayout kfBtns = new LinearLayout(a); kfBtns.setOrientation(LinearLayout.HORIZONTAL);
            TextView prevKf = a.makeChip("◀ Prev", 0xFF141820, Color.WHITE);
            prevKf.setOnClickListener(v -> a.jumpElementKeyframe(sel, -1));
            TextView addKf = a.makeChip("◆ Add KF", 0xFF2C2312, 0xFFFFD54F);
            addKf.setOnClickListener(v -> { a.addElementKeyframeAtCurrent(); builders[2].run(); });
            TextView nextKf = a.makeChip("Next ▶", 0xFF141820, Color.WHITE);
            nextKf.setOnClickListener(v -> a.jumpElementKeyframe(sel, 1));
            TextView mpath = a.makeChip(sel.showMotionPath ? "Path: ON" : "Path: OFF", sel.showMotionPath ? 0xFF142A3E : 0xFF141820, KinePlotTheme.CYAN);
            mpath.setOnClickListener(v -> { sel.showMotionPath = !sel.showMotionPath; a.stageView.invalidate(); builders[2].run(); });
            kfBtns.addView(prevKf, a.lpMargin(0, 4, 5, 6)); kfBtns.addView(addKf, a.lpMargin(0, 4, 5, 6));
            kfBtns.addView(nextKf, a.lpMargin(0, 4, 5, 6)); kfBtns.addView(mpath, a.lpMargin(0, 4, 0, 6));
            pane.addView(kfBtns);

            if (!sel.keyframes.isEmpty()) {
                TextView clrKf = a.makeChip("Clear All KFs (" + sel.keyframes.size() + ")", 0xFF28181A, 0xFFFF8A80);
                clrKf.setOnClickListener(v -> { sel.keyframes.clear(); a.repo.saveProject(a.project); a.timelineView.invalidate(); builders[2].run(); });
                pane.addView(clrKf, a.lpMargin(0, 2, 0, 6));
            }
        };

        builders[3] = () -> {
            pane.removeAllViews();
            List<ProjectModel.BoardElement> targets = a.getMultiOrGroupTargets();
            a.addTraySectionLabel(pane, "MULTI-SELECT & GROUP STUDIO (" + targets.size() + " ELEMENTS)");
            if (targets.size() < 2) {
                TextView hint = new TextView(a);
                hint.setText("Turn on 'Multi' in the top HUD and tap 2+ elements (or select a grouped element) to Align, Distribute, Stagger, or Batch-Style.");
                hint.setTextColor(0xFF9DA6B8); hint.setTextSize(11.5f); hint.setTypeface(KinePlotTheme.body(a));
                pane.addView(hint, a.lpRowMargin(0, 4, 0, 10));
            }
            LinearLayout al1 = new LinearLayout(a); al1.setOrientation(LinearLayout.HORIZONTAL);
            String[] alNames = {"Align L", "Center H", "Align R", "Align T", "Center V", "Align B"};
            for (int i = 0; i < 6; i++) {
                final int mode = i;
                TextView b = a.makeChip(alNames[i], 0xFF141820, Color.WHITE);
                b.setOnClickListener(v -> a.alignTargets(targets, mode));
                al1.addView(b, a.lpMargin(0, 0, 5, 6));
            }
            HorizontalScrollView alSc = new HorizontalScrollView(a); alSc.setHorizontalScrollBarEnabled(false); alSc.addView(al1);
            pane.addView(alSc);

            LinearLayout batchRow = new LinearLayout(a); batchRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView dh = a.makeChip("Dist H", 0xFF142438, KinePlotTheme.CYAN); dh.setOnClickListener(v -> a.distributeTargets(targets, true));
            TextView dv = a.makeChip("Dist V", 0xFF142438, KinePlotTheme.CYAN); dv.setOnClickListener(v -> a.distributeTargets(targets, false));
            TextView stg = a.makeChip("Stagger +0.6s", 0xFF2B2214, 0xFFE9A84C); stg.setOnClickListener(v -> a.staggerTargets(targets, 0.6f));
            TextView syn = a.makeChip("Sync Ends", 0xFF141820, Color.WHITE); syn.setOnClickListener(v -> a.syncTargetEnds(targets));
            batchRow.addView(dh, a.lpMargin(0, 4, 5, 8)); batchRow.addView(dv, a.lpMargin(0, 4, 5, 8));
            batchRow.addView(stg, a.lpMargin(0, 4, 5, 8)); batchRow.addView(syn, a.lpMargin(0, 4, 0, 8));
            pane.addView(batchRow);

            a.addChoiceRow(pane, "Batch In", MotionEngine.ENTRANCE_LABELS, 1, idx -> {
                for (ProjectModel.BoardElement el : targets) el.inAnim = MotionEngine.ENTRANCE_KEYS[idx];
                a.pushUndoState(); a.repo.saveProject(a.project); a.stageView.invalidate();
                Toast.makeText(a, "Applied entrance to " + targets.size() + " items", Toast.LENGTH_SHORT).show();
            });
            a.addChoiceRow(pane, "Batch Pin", PIN_LABELS, 0, idx -> {
                for (ProjectModel.BoardElement el : targets) el.pinStyle = PIN_KEYS[idx];
                a.pushUndoState(); a.repo.saveProject(a.project); a.stageView.invalidate();
                Toast.makeText(a, "Applied pin/tape to " + targets.size() + " items", Toast.LENGTH_SHORT).show();
            });
        };

        addSubTabHost(a, body, names, pane, builders, sel == null ? 3 : 0);
    }

    // =========================================================================
    // 3. BOARD FX TRAY — 4 PRO SUB-TABS (31 SURFACES | LIGHT & FX | GRADE & POST | AUDIO & SFX)
    // =========================================================================
    static void buildBoardFxTray(StudioActivity a, LinearLayout body) {
        String[] names = {"Surfaces (31)", "Light & FX", "Grade & Post", "Audio & SFX"};
        LinearLayout pane = new LinearLayout(a);
        pane.setOrientation(LinearLayout.VERTICAL);
        Runnable[] builders = new Runnable[4];

        builders[0] = () -> {
            pane.removeAllViews();
            a.addTraySectionLabel(pane, "ALL 31 NATIVE GPU SURFACES (STATIC, LIVE & EXPLAINER)");
            String[][] mats = KinePlotTheme.BOARD_SURFACES;
            for (int r = 0; r < mats.length; r += 4) {
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 4 && (r + c) < mats.length; c++) {
                    String[] m = mats[r + c];
                    boolean act = m[0].equals(a.project.boardStyle) || ("dark_grid".equals(a.project.boardStyle) && "noir".equals(m[0]));
                    LinearLayout tile = new LinearLayout(a);
                    tile.setOrientation(LinearLayout.VERTICAL); tile.setGravity(Gravity.CENTER_HORIZONTAL);
                    tile.setPadding(a.d(5), a.d(5), a.d(5), a.d(6));
                    tile.setBackground(KinePlotTheme.roundBg(act ? 0x1E4CC2FF : 0xFF141820, act ? KinePlotTheme.CYAN : 0x1CFFFFFF, 10, a.dp));

                    View swatch = new View(a);
                    swatch.setBackground(KinePlotTheme.gradBg(
                            new int[]{Color.parseColor(m[2]), Color.parseColor(m[3])},
                            GradientDrawable.Orientation.TL_BR, 0x28FFFFFF, 6, a.dp));
                    LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, a.d(26));
                    swLp.bottomMargin = a.d(4);
                    tile.addView(swatch, swLp);

                    TextView lbl = new TextView(a);
                    lbl.setText(m[1]); lbl.setTextColor(act ? Color.WHITE : 0xFFCBD5E1);
                    lbl.setTextSize(9f); lbl.setSingleLine(true); lbl.setEllipsize(TextUtils.TruncateAt.END);
                    lbl.setTypeface(KinePlotTheme.bodyBold(a));
                    tile.addView(lbl);

                    tile.setOnClickListener(v -> {
                        a.project.boardStyle = m[0]; a.repo.saveProject(a.project); a.stageView.invalidate(); builders[0].run();
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (c < 3) tlp.rightMargin = a.d(5);
                    row.addView(tile, tlp);
                }
                pane.addView(row, a.lpRowMargin(0, 0, 0, 6));
            }
        };

        builders[1] = () -> {
            pane.removeAllViews();
            a.addTraySectionLabel(pane, "SPOTLIGHT, SHADOWS & GRID");
            a.addSlider(pane, "Spot X%", 0, 100, Math.round(a.project.spotX * 100), v -> { a.project.spotX = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Spot Y%", 0, 100, Math.round(a.project.spotY * 100), v -> { a.project.spotY = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Spot Rad", 20, 130, Math.round(a.project.spotRadius * 100), v -> { a.project.spotRadius = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Spot Int", 0, 100, Math.round(a.project.spotIntensity * 100), v -> { a.project.spotIntensity = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Vignette", 0, 100, Math.round(a.project.vignetteStrength * 100), v -> { a.project.vignetteStrength = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Shadows", 0, 100, Math.round(a.project.shadowDepth * 100), v -> { a.project.shadowDepth = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Grid %", 0, 100, Math.round(a.project.gridOpacity * 100), v -> { a.project.gridOpacity = v / 100f; a.stageView.invalidate(); });

            a.addTraySectionLabel(pane, "ATMOSPHERIC PARTICLES (5 LIVE ENGINES)");
            a.addChoiceRow(pane, "Particles", PARTICLE_LABELS, idxOf(PARTICLE_KEYS, a.project.particleType), idx -> {
                a.project.particleType = PARTICLE_KEYS[idx];
                if (a.project.particleDensity < 0.05f) a.project.particleDensity = 0.45f;
                a.repo.saveProject(a.project); a.stageView.invalidate(); builders[1].run();
            });
            a.addSlider(pane, "Density", 0, 100, Math.round(a.project.particleDensity * 100), v -> { a.project.particleDensity = v / 100f; a.stageView.invalidate(); });
        };

        builders[2] = () -> {
            pane.removeAllViews();
            a.addTraySectionLabel(pane, "CINEMA COLOR GRADING (8 LUTS) & LETTERBOX");
            a.addChoiceRow(pane, "Grade", GRADE_LABELS, idxOf(GRADE_KEYS, a.project.colorGrade), idx -> {
                a.project.colorGrade = GRADE_KEYS[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });
            String[] lbKeys = {"0", "2.39", "2", "1.85"};
            a.addChoiceRow(pane, "Letterbox", new String[]{"Off", "2.39:1 Scope", "2.0:1 Netflix", "1.85:1 Film"}, idxOf(lbKeys, a.project.letterbox), idx -> {
                a.project.letterbox = lbKeys[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });
            String[] shKeys = {"none", "subtle", "handheld"};
            a.addChoiceRow(pane, "Cam Shake", new String[]{"None", "Subtle", "Handheld"}, idxOf(shKeys, a.project.cameraShake), idx -> {
                a.project.cameraShake = shKeys[idx]; a.repo.saveProject(a.project); a.stageView.invalidate();
            });

            a.addTraySectionLabel(pane, "OPTICAL POST-FX & CCTV HUD");
            a.addSlider(pane, "Grain %", 0, 60, Math.round(a.project.filmGrainStrength * 100), v -> {
                a.project.filmGrain = v > 0; a.project.filmGrainStrength = v / 100f; a.stageView.invalidate();
            });
            a.addSlider(pane, "LightLeak", 0, 100, Math.round(a.project.lightLeak * 100), v -> { a.project.lightLeak = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Chroma Ab", 0, 100, Math.round(a.project.chromaticAberration * 100), v -> { a.project.chromaticAberration = v / 100f; a.stageView.invalidate(); });
            a.addSlider(pane, "Scanlines", 0, 100, Math.round(a.project.scanlines * 100), v -> { a.project.scanlines = v / 100f; a.stageView.invalidate(); });

            LinearLayout tgRow = new LinearLayout(a); tgRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView cctvBtn = a.makeChip(a.project.cctvHud ? "● CCTV HUD: ON" : "CCTV HUD: OFF", a.project.cctvHud ? 0xFF143524 : 0xFF141820, a.project.cctvHud ? 0xFF4ADE80 : Color.WHITE);
            cctvBtn.setOnClickListener(v -> { a.project.cctvHud = !a.project.cctvHud; a.repo.saveProject(a.project); a.stageView.invalidate(); builders[2].run(); });
            TextView g3Btn = a.makeChip(a.project.show3DGrid ? "3D Ref Grid: ON" : "3D Ref Grid: OFF", a.project.show3DGrid ? 0xFF142A3E : 0xFF141820, KinePlotTheme.CYAN);
            g3Btn.setOnClickListener(v -> { a.project.show3DGrid = !a.project.show3DGrid; a.repo.saveProject(a.project); a.stageView.invalidate(); builders[2].run(); });
            tgRow.addView(cctvBtn, a.lpMargin(0, 6, 6, 4)); tgRow.addView(g3Btn, a.lpMargin(0, 6, 0, 4));
            pane.addView(tgRow);
        };

        builders[3] = () -> {
            pane.removeAllViews();
            a.addTraySectionLabel(pane, "VOICEOVER & MUSIC TRACK MIXER");
            LinearLayout addAudRow = new LinearLayout(a); addAudRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView addVo = a.makeChip("+ Add Voiceover", 0xFF123528, 0xFF4ADE80);
            addVo.setOnClickListener(v -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_AUDIO));
            TextView addMus = a.makeChip("+ Add Music Track", 0xFF2D1B4E, 0xFFC084FC);
            addMus.setOnClickListener(v -> a.pickMedia("audio/*", StudioActivity.REQ_PICK_MUSIC));
            addAudRow.addView(addVo, a.lpMargin(0, 0, 6, 8)); addAudRow.addView(addMus, a.lpMargin(0, 0, 0, 8));
            pane.addView(addAudRow);

            for (int i = 0; i < a.project.audioClips.size(); i++) {
                ProjectModel.AudioClip ac = a.project.audioClips.get(i);
                boolean isMus = "music".equals(ac.trackType);
                LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(a.d(10), a.d(8), a.d(10), a.d(8));
                card.setBackground(KinePlotTheme.roundBg(0xFF141820, isMus ? 0x55C084FC : 0x554ADE80, 10, a.dp));

                LinearLayout hdr = new LinearLayout(a); hdr.setOrientation(LinearLayout.HORIZONTAL); hdr.setGravity(Gravity.CENTER_VERTICAL);
                TextView ttl = new TextView(a);
                ttl.setText((isMus ? "♪ MUSIC · " : "VO · ") + ac.title + String.format(Locale.US, " (%.1f–%.1fs)", ac.startSec, ac.endSec));
                ttl.setTextColor(Color.WHITE); ttl.setTextSize(11f); ttl.setTypeface(KinePlotTheme.bodyBold(a));
                ttl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                hdr.addView(ttl);

                TextView mt = a.makeChip(ac.muted ? "Unmute" : "Mute", ac.muted ? 0xFF2E1418 : 0xFF1B2434, Color.WHITE);
                mt.setOnClickListener(v -> { ac.muted = !ac.muted; a.repo.saveProject(a.project); a.timelineView.invalidate(); builders[3].run(); });
                hdr.addView(mt, a.lpMargin(0, 0, 4, 0));

                ImageView del = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                del.setOnClickListener(v -> { a.project.audioClips.remove(ac); a.repo.saveProject(a.project); a.timelineView.invalidate(); builders[3].run(); });
                hdr.addView(del, a.lpFixed(28, 26, 0, 0, 0, 0));
                card.addView(hdr, a.lpRowMargin(0, 0, 0, 6));

                a.addSlider(card, "Vol %", 0, 150, Math.round(ac.volume * 100), v -> ac.volume = v / 100f);
                if (isMus) {
                    LinearLayout mOpt = new LinearLayout(a); mOpt.setOrientation(LinearLayout.HORIZONTAL);
                    TextView dk = a.makeChip(ac.autoDuck ? "Auto-Duck: ON" : "Auto-Duck: OFF", ac.autoDuck ? 0xFF142A3E : 0xFF181E2B, KinePlotTheme.CYAN);
                    dk.setOnClickListener(v -> { ac.autoDuck = !ac.autoDuck; a.repo.saveProject(a.project); builders[3].run(); });
                    TextView lp = a.makeChip(ac.loop ? "Loop: ON" : "Loop: OFF", ac.loop ? 0xFF262014 : 0xFF181E2B, 0xFFE9A84C);
                    lp.setOnClickListener(v -> { ac.loop = !ac.loop; a.repo.saveProject(a.project); builders[3].run(); });
                    mOpt.addView(dk, a.lpMargin(0, 2, 5, 4)); mOpt.addView(lp, a.lpMargin(0, 2, 0, 4));
                    card.addView(mOpt);
                    a.addChoiceRow(card, "EQ", EQ_LABELS, idxOf(EQ_KEYS, ac.eqPreset), idx -> { ac.eqPreset = EQ_KEYS[idx]; a.repo.saveProject(a.project); });
                }
                pane.addView(card, a.lpRowMargin(0, 0, 0, 7));
            }

            a.addTraySectionLabel(pane, "DOCUMENTARY SFX SOUNDBOARD & VOLUME");
            a.addChoiceRow(pane, "Live SFX", new String[]{"SFX On", "Muted"}, (a.sfxEngine != null && a.sfxEngine.isEnabled()) ? 0 : 1, idx -> {
                if (a.sfxEngine != null) a.sfxEngine.setEnabled(idx == 0);
            });
            a.addSlider(pane, "SFX Vol", 0, 100, Math.round(a.project.sfxVolume * 100), v -> {
                a.project.sfxVolume = v / 100f;
                if (a.sfxEngine != null) a.sfxEngine.setVolume(a.project.sfxVolume);
            });
            LinearLayout sfxRow = new LinearLayout(a); sfxRow.setOrientation(LinearLayout.HORIZONTAL);
            String[][] sfxs = {{"slam", "Slam"}, {"whoosh", "Whoosh"}, {"stamp", "Stamp"}, {"type", "Type"}, {"riser", "Riser"}, {"glitch", "Glitch"}};
            for (String[] sf : sfxs) {
                TextView b = a.makeChip("▶ " + sf[1], 0xFF182235, 0xFFBAE6FD);
                b.setOnClickListener(v -> { if (a.sfxEngine != null) a.sfxEngine.playAsync(sf[0]); });
                sfxRow.addView(b, a.lpMargin(0, 4, 5, 4));
            }
            HorizontalScrollView sfxSc = new HorizontalScrollView(a); sfxSc.setHorizontalScrollBarEnabled(false); sfxSc.addView(sfxRow);
            pane.addView(sfxSc);
        };

        addSubTabHost(a, body, names, pane, builders, 0);
    }

    // =========================================================================
    // 4. CAMERA TRAY — 5 INSTANT PRESETS + AUTO-CHOREOGRAPH + FOV/DOF/EASING
    // =========================================================================
    static void buildCameraTray(StudioActivity a, LinearLayout body) {
        ProjectModel.CameraState cam = a.stageView.getCameraState().copy();

        a.addTraySectionLabel(body, "CINEMA CAMERA PRESETS & AUTO-CHOREOGRAPH");
        LinearLayout preRow = new LinearLayout(a); preRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] presets = {
                {"Flat", "0,0,0,1.0"}, {"Hero 3D", "6,-8,-2,1.18"}, {"Isometric", "18,-22,4,0.92"},
                {"Side L", "4,-24,0,1.12"}, {"Side R", "4,24,0,1.12"}
        };
        for (String[] pr : presets) {
            TextView pb = a.makeChip(pr[0], 0xFF141820, Color.WHITE);
            pb.setOnClickListener(v -> {
                String[] pts = pr[1].split(",");
                ProjectModel.CameraState c = a.stageView.getCameraState().copy();
                c.pitchX = Float.parseFloat(pts[0]); c.yawY = Float.parseFloat(pts[1]);
                c.spinZ = Float.parseFloat(pts[2]); c.zoom = Float.parseFloat(pts[3]);
                a.stageView.setCameraState(c);
                if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase);
                a.timelineView.invalidate(); a.populateSplitTray("camera");
            });
            preRow.addView(pb, a.lpMargin(0, 0, 5, 8));
        }
        HorizontalScrollView preSc = new HorizontalScrollView(a); preSc.setHorizontalScrollBarEnabled(false); preSc.addView(preRow);
        body.addView(preSc);

        LinearLayout actRow = new LinearLayout(a); actRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView choreo = a.makeChip("⚡ Auto-Choreograph", 0xFF332612, 0xFFE9A84C);
        choreo.setOnClickListener(v -> {
            int n = MotionEngine.autoChoreograph(a.project);
            a.pushUndoState(); a.repo.saveProject(a.project); a.updateTimeUi(); a.populateSplitTray("camera");
            Toast.makeText(a, "Auto-Choreographed " + n + " camera keyframes!", Toast.LENGTH_SHORT).show();
        });
        TextView saveKf = a.makeChip("◆ Save KF", 0xFF142A3E, KinePlotTheme.CYAN);
        saveKf.setOnClickListener(v -> {
            a.project.upsertCameraKeyframe(a.currentTimeSec, a.stageView.getCameraState(), a.activeCamEase);
            a.pushUndoState(); a.repo.saveProject(a.project); a.timelineView.invalidate(); a.populateSplitTray("camera");
            Toast.makeText(a, "Camera KF saved (" + a.activeCamEase + ")", Toast.LENGTH_SHORT).show();
        });
        TextView reset = a.makeChip("Reset", 0xFF28181A, 0xFFFF8A80);
        reset.setOnClickListener(v -> {
            ProjectModel.CameraState def = new ProjectModel.CameraState();
            a.stageView.setCameraState(def);
            if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, def, a.activeCamEase);
            a.timelineView.invalidate(); a.populateSplitTray("camera");
        });
        actRow.addView(choreo, a.lpMargin(0, 0, 5, 8)); actRow.addView(saveKf, a.lpMargin(0, 0, 5, 8)); actRow.addView(reset, a.lpMargin(0, 0, 0, 8));
        body.addView(actRow);

        a.addChoiceRow(body, "KF Ease", MotionEngine.EASING_LABELS, idxOf(MotionEngine.EASING_KEYS, a.activeCamEase), idx -> {
            a.activeCamEase = MotionEngine.EASING_KEYS[idx];
        });

        a.addSlider(body, "Pos X", -800, 800, Math.round(cam.posX), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.posX = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });
        a.addSlider(body, "Pos Y", -500, 500, Math.round(cam.posY), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.posY = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });
        a.addSlider(body, "Depth Z", 200, 1400, Math.round(cam.depthZ), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.depthZ = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });
        a.addSlider(body, "Zoom %", 25, 450, Math.round(cam.zoom * 100), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.zoom = v / 100f; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });
        a.addSlider(body, "FOV °", 28, 100, Math.round(cam.fov), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.fov = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });
        a.addSlider(body, "Spin Z°", -180, 180, Math.round(cam.spinZ), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.spinZ = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });
        a.addSlider(body, "Yaw Y°", -45, 45, Math.round(cam.yawY), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.yawY = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });
        a.addSlider(body, "Pitch X°", -35, 35, Math.round(cam.pitchX), v -> { ProjectModel.CameraState c = a.stageView.getCameraState().copy(); c.pitchX = v; a.stageView.setCameraState(c); if (a.autoKfEnabled) a.project.upsertCameraKeyframe(a.currentTimeSec, c, a.activeCamEase); });

        if (!a.project.cameraKeyframes.isEmpty()) {
            a.addTraySectionLabel(body, "CAMERA KEYFRAMES (" + a.project.cameraKeyframes.size() + ")");
            for (ProjectModel.CameraKeyframe kf : new ArrayList<>(a.project.cameraKeyframes)) {
                LinearLayout krow = new LinearLayout(a); krow.setOrientation(LinearLayout.HORIZONTAL); krow.setGravity(Gravity.CENTER_VERTICAL);
                krow.setPadding(a.d(10), a.d(6), a.d(8), a.d(6));
                krow.setBackground(a.makeBg(0xFF141820, 0x18FFFFFF, 9));
                TextView klbl = new TextView(a);
                klbl.setText(String.format(Locale.US, "◆ %.2fs · %.2f× · %s", kf.timeSec, kf.zoom, kf.easing));
                klbl.setTextColor(KinePlotTheme.CYAN); klbl.setTextSize(10.5f); klbl.setTypeface(KinePlotTheme.mono(a));
                klbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                krow.addView(klbl);

                TextView jmp = a.makeChip("Jump", 0xFF1D2434, Color.WHITE);
                jmp.setOnClickListener(v -> { a.currentTimeSec = kf.timeSec; a.updateTimeUi(); });
                krow.addView(jmp, a.lpMargin(0, 0, 5, 0));

                ImageView kdel = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                kdel.setOnClickListener(v -> {
                    a.project.cameraKeyframes.remove(kf); a.repo.saveProject(a.project);
                    a.timelineView.invalidate(); a.populateSplitTray("camera");
                });
                krow.addView(kdel, a.lpFixed(28, 26, 0, 0, 0, 0));
                body.addView(krow, a.lpRowMargin(0, 0, 0, 5));
            }
        }
    }

    // =========================================================================
    // 5. LAYERS TRAY — SEARCH + SHOW ALL + UNLOCK ALL + ALL 12 CONNECTOR STYLES
    // =========================================================================
    static void buildLayersTray(StudioActivity a, LinearLayout body) {
        LinearLayout topTools = new LinearLayout(a); topTools.setOrientation(LinearLayout.HORIZONTAL); topTools.setGravity(Gravity.CENTER_VERTICAL);
        EditText searchEt = new EditText(a);
        searchEt.setHint("Search layers..."); searchEt.setTextColor(Color.WHITE); searchEt.setHintTextColor(0xFF6B768B);
        searchEt.setTextSize(12f); searchEt.setSingleLine(true);
        searchEt.setBackground(a.makeBg(0xFF141820, 0x22FFFFFF, 8)); searchEt.setPadding(a.d(10), a.d(6), a.d(10), a.d(6));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.rightMargin = a.d(6);
        topTools.addView(searchEt, slp);

        TextView showAll = a.makeChip("Show All", 0xFF142438, KinePlotTheme.CYAN);
        showAll.setOnClickListener(v -> { for (ProjectModel.BoardElement e : a.project.elements) e.visible = true; a.repo.saveProject(a.project); a.stageView.invalidate(); a.populateSplitTray("layers"); });
        TextView unlkAll = a.makeChip("Unlock All", 0xFF262014, 0xFFE9A84C);
        unlkAll.setOnClickListener(v -> { for (ProjectModel.BoardElement e : a.project.elements) e.locked = false; a.repo.saveProject(a.project); a.populateSplitTray("layers"); });
        topTools.addView(showAll, a.lpMargin(0, 0, 5, 0)); topTools.addView(unlkAll);
        body.addView(topTools, a.lpRowMargin(0, 0, 0, 8));

        LinearLayout listHost = new LinearLayout(a); listHost.setOrientation(LinearLayout.VERTICAL);
        Runnable renderRows = () -> {
            listHost.removeAllViews();
            String q = searchEt.getText().toString().trim().toLowerCase(Locale.US);
            a.addTraySectionLabel(listHost, "BOARD LAYERS (" + a.project.elements.size() + ")");
            for (int i = a.project.elements.size() - 1; i >= 0; i--) {
                ProjectModel.BoardElement el = a.project.elements.get(i);
                if (!q.isEmpty() && !el.title.toLowerCase(Locale.US).contains(q) && !el.type.toLowerCase(Locale.US).contains(q)) continue;
                boolean sel = el.id.equals(a.selectedId);
                LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(a.d(10), a.d(7), a.d(8), a.d(7));
                row.setBackground(a.makeBg(sel ? 0xFF1A2940 : 0xFF141820, sel ? 0xFF42A5F5 : 0x18FFFFFF, 10));

                LinearLayout info = new LinearLayout(a); info.setOrientation(LinearLayout.VERTICAL);
                info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView t = new TextView(a); t.setText(el.title); t.setTextColor(Color.WHITE); t.setTextSize(12.5f); t.setTypeface(KinePlotTheme.bodyBold(a));
                TextView sub = new TextView(a); sub.setText(String.format(Locale.US, "%s · %.1f–%.1fs%s", el.type.toUpperCase(Locale.US), el.startSec, el.endSec, el.locked ? " · LOCKED" : ""));
                sub.setTextColor(0xFF8C97AC); sub.setTextSize(10f); sub.setTypeface(KinePlotTheme.mono(a));
                info.addView(t); info.addView(sub); row.addView(info);

                TextView lk = a.makeChip(el.locked ? "🔒" : "🔓", 0xFF1D2434, Color.WHITE);
                lk.setOnClickListener(v -> { el.locked = !el.locked; a.repo.saveProject(a.project); a.populateSplitTray("layers"); });
                row.addView(lk, a.lpMargin(0, 0, 4, 0));

                TextView visBtn = a.makeChip(el.visible ? "Hide" : "Show", 0xFF1D2434, el.visible ? 0xFF81D4FA : 0xFF7B859A);
                visBtn.setOnClickListener(v -> { el.visible = !el.visible; a.repo.saveProject(a.project); a.stageView.invalidate(); a.populateSplitTray("layers"); });
                row.addView(visBtn, a.lpMargin(0, 0, 4, 0));

                ImageView del = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                del.setOnClickListener(v -> { a.selectedId = el.id; a.deleteSelected(); a.populateSplitTray("layers"); });
                row.addView(del, a.lpFixed(28, 26, 0, 0, 0, 0));

                row.setOnClickListener(v -> {
                    a.selectedId = el.id; a.stageView.setSelectedId(a.selectedId); a.timelineView.setSelectedId(a.selectedId);
                    a.updateContextBar(); a.populateSplitTray("layers");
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
            a.addTraySectionLabel(body, "YARN & SMART CONNECTORS (" + a.project.connections.size() + " · 12 STYLES)");
            int[] yCols = {0xFFE5383B, 0xFFE9A84C, 0xFF4CC2FF, 0xFF22C55E, 0xFFC084FC, 0xFFFFFFFF};
            for (ProjectModel.YarnConnection cn : new ArrayList<>(a.project.connections)) {
                LinearLayout cCard = new LinearLayout(a); cCard.setOrientation(LinearLayout.VERTICAL);
                cCard.setPadding(a.d(10), a.d(7), a.d(8), a.d(7));
                cCard.setBackground(a.makeBg(0xFF141820, 0x18FFFFFF, 10));

                LinearLayout crow = new LinearLayout(a); crow.setOrientation(LinearLayout.HORIZONTAL); crow.setGravity(Gravity.CENTER_VERTICAL);
                TextView clbl = new TextView(a);
                clbl.setText((cn.label.isEmpty() ? "LINK" : cn.label) + " · " + cn.style);
                clbl.setTextColor(cn.color); clbl.setTextSize(11.5f); clbl.setTypeface(KinePlotTheme.bodyBold(a));
                clbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                crow.addView(clbl);

                TextView pulseB = a.makeChip(cn.pulse ? "⚡ Pulse" : "Pulse", cn.pulse ? 0xFF142A3E : 0xFF1D2434, KinePlotTheme.CYAN);
                pulseB.setOnClickListener(v -> { cn.pulse = !cn.pulse; a.repo.saveProject(a.project); a.stageView.invalidate(); a.populateSplitTray("layers"); });
                crow.addView(pulseB, a.lpMargin(0, 0, 4, 0));

                TextView colBtn = a.makeChip("Color", 0xFF1D2434, cn.color);
                colBtn.setOnClickListener(v -> {
                    int idx = 0; for (int k = 0; k < yCols.length; k++) if (yCols[k] == cn.color) idx = (k + 1) % yCols.length;
                    cn.color = yCols[idx]; a.repo.saveProject(a.project); a.stageView.invalidate(); a.populateSplitTray("layers");
                });
                crow.addView(colBtn, a.lpMargin(0, 0, 4, 0));

                ImageView cdel = a.makeVecIconBtn("delete", 0xFF2E1418, 0xFFFF6B6B, 28, 26);
                cdel.setOnClickListener(v -> { a.project.connections.remove(cn); a.repo.saveProject(a.project); a.stageView.invalidate(); a.populateSplitTray("layers"); });
                crow.addView(cdel, a.lpFixed(28, 26, 0, 0, 0, 0));
                cCard.addView(crow);

                a.addChoiceRow(cCard, "Style", CONN_LABELS, idxOf(CONN_KEYS, cn.style), idx -> {
                    cn.style = CONN_KEYS[idx]; cn.dashed = "dashed".equals(cn.style) || "dashedArrow".equals(cn.style);
                    a.repo.saveProject(a.project); a.stageView.invalidate();
                });
                a.addSlider(cCard, "Sag", 0, 120, Math.round(cn.sag), v -> { cn.sag = v; a.stageView.invalidate(); });
                body.addView(cCard, a.lpRowMargin(0, 0, 0, 6));
            }
        }
    }

    // =========================================================================
    // 6. PROJECT TRAY — 5 ASPECTS, 17+ TEMPLATES, JSON BACKUP EXPORT / IMPORT
    // =========================================================================
    static void buildProjectTray(StudioActivity a, LinearLayout body) {
        a.addTraySectionLabel(body, "BOARD TITLE");
        LinearLayout renRow = new LinearLayout(a); renRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText et = new EditText(a);
        et.setText(a.project.title); et.setTextColor(Color.WHITE); et.setTextSize(13f);
        et.setBackground(a.makeBg(0xFF181F2E, 0xFF2B354B, 8)); et.setPadding(a.d(10), a.d(8), a.d(10), a.d(8));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = a.d(8);
        TextView saveName = a.makeChip("Save", Color.WHITE, 0xFF07080B);
        saveName.setTypeface(KinePlotTheme.display(a));
        saveName.setOnClickListener(v -> { a.project.title = et.getText().toString().trim(); a.repo.saveProject(a.project); a.bindProjectToViews(); Toast.makeText(a, "Renamed!", Toast.LENGTH_SHORT).show(); });
        renRow.addView(et, etLp); renRow.addView(saveName);
        body.addView(renRow, a.lpRowMargin(0, 0, 0, 10));

        String[] ratios = {"16:9", "9:16", "1:1", "21:9", "4:5"};
        a.addChoiceRow(body, "Aspect", new String[]{"16:9 Doc", "9:16 Reels", "1:1 Sq", "21:9 Cine", "4:5 Port"}, idxOf(ratios, a.project.aspect), idx -> {
            a.project.aspect = ratios[idx]; a.repo.saveProject(a.project); a.bindProjectToViews();
        });

        a.addTraySectionLabel(body, "TIMELINE DURATION (" + Math.round(a.project.durationSec) + "s)");
        LinearLayout durRow = new LinearLayout(a); durRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int addS : new int[]{-5, 5, 15, 30, 60}) {
            TextView b = a.makeChip((addS > 0 ? "+" : "") + addS + "s", addS < 0 ? 0xFF28181A : 0xFF182235, addS < 0 ? 0xFFFF8A80 : 0xFF81D4FA);
            b.setOnClickListener(v -> { a.project.durationSec = Math.max(4f, a.project.durationSec + addS); a.repo.saveProject(a.project); a.timelineView.invalidate(); a.populateSplitTray("project"); });
            durRow.addView(b, a.lpMargin(0, 0, 5, 8));
        }
        body.addView(durRow);

        a.addTraySectionLabel(body, "PROJECT BACKUP (.KINEPLOT.JSON)");
        LinearLayout ioRow = new LinearLayout(a); ioRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView expJson = a.makeChip("⬇ Save JSON File", 0xFF142438, KinePlotTheme.CYAN);
        expJson.setGravity(Gravity.CENTER); expJson.setPadding(a.d(10), a.d(9), a.d(10), a.d(9));
        expJson.setOnClickListener(v -> a.exportProjectJsonFile());
        TextView impJson = a.makeChip("⬆ Load JSON File", 0xFF1B2434, Color.WHITE);
        impJson.setGravity(Gravity.CENTER); impJson.setPadding(a.d(10), a.d(9), a.d(10), a.d(9));
        impJson.setOnClickListener(v -> a.importProjectJsonFile());
        ioRow.addView(expJson, a.lpGrid(0, 4)); ioRow.addView(impJson, a.lpGrid(4, 0));
        body.addView(ioRow, a.lpRowMargin(0, 0, 0, 10));

        a.addTraySectionLabel(body, "LOAD BUILT-IN TEMPLATE (17 TEMPLATES)");
        for (int i = 0; i < STUDIO_TEMPLATES.length; i += 2) {
            LinearLayout tr = new LinearLayout(a); tr.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2 && (i + c) < STUDIO_TEMPLATES.length; c++) {
                String[] tp = STUDIO_TEMPLATES[i + c];
                TextView tb = a.makeChip(tp[1], 0xFF141820, 0xFFE2E8F0);
                tb.setSingleLine(true); tb.setEllipsize(TextUtils.TruncateAt.END);
                tb.setPadding(a.d(9), a.d(8), a.d(9), a.d(8));
                tb.setOnClickListener(v -> {
                    String keepId = a.project.id;
                    a.project = ProjectModel.Project.createTemplateByKey(tp[0]);
                    a.project.id = keepId;
                    a.repo.saveProject(a.project); a.pushUndoState(); a.bindProjectToViews(); a.closeSplitTray();
                    Toast.makeText(a, "Loaded template: " + tp[1], Toast.LENGTH_SHORT).show();
                });
                tr.addView(tb, a.lpGrid(c == 0 ? 0 : 3, c == 1 ? 0 : 3));
            }
            body.addView(tr, a.lpRowMargin(0, 0, 0, 6));
        }
    }

    // =========================================================================
    // 7. EXPORT TRAY — MP4 + 1-TAP PNG SNAPSHOT + SECTION RANGE + RENDER MODE + AUDIO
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

        TextView engBadge = new TextView(a);
        engBadge.setText("⚡ Engine: Native MediaCodec H.264 MP4 + Lossless PNG");
        engBadge.setTextColor(0xFF4ADE80); engBadge.setTextSize(10.5f); engBadge.setTypeface(KinePlotTheme.mono(a));
        engBadge.setPadding(a.d(10), a.d(8), a.d(10), a.d(8));
        engBadge.setBackground(KinePlotTheme.roundBg(0x1E22C55E, 0x5522C55E, 10, a.dp));
        body.addView(engBadge, a.lpRowMargin(0, 0, 0, 7));

        TextView riskBadge = new TextView(a);
        Runnable updateRisk = () -> {
            int[] dims = a.project.getExportDimensions(selRes[0]);
            float span = selSection[0] ? Math.max(0.5f, rangeOut[0] - rangeIn[0]) : a.project.durationSec;
            float estMB = (span * selBr[0]) / 8f / (1024f * 1024f);
            riskBadge.setText(String.format(Locale.US, "%s MP4 · %d×%d (%s) · %dFPS · %.1fs · ~%.1f MB",
                    sel3D[0] ? "3D" : "2D", dims[0], dims[1], a.project.aspect, selFps[0], span, estMB));
            riskBadge.setTextColor(KinePlotTheme.CYAN);
            riskBadge.setBackground(KinePlotTheme.roundBg(0xFF0A0F18, 0x334CC2FF, 9, a.dp));
        };
        riskBadge.setTextSize(10.5f); riskBadge.setTypeface(KinePlotTheme.mono(a));
        riskBadge.setPadding(a.d(10), a.d(7), a.d(10), a.d(7));
        updateRisk.run();
        body.addView(riskBadge, a.lpRowMargin(0, 0, 0, 9));

        a.addTraySectionLabel(body, "RESOLUTION & RENDER MODE");
        int resDef = selRes[0] == 720 ? 0 : (selRes[0] == 1440 ? 2 : (selRes[0] >= 2160 ? 3 : 1));
        body.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"720p", "1080p", "1440p 2K", "4K UHD"},
                resDef, true, a.dp, (idx, l) -> { selRes[0] = idx == 0 ? 720 : (idx == 1 ? 1080 : (idx == 2 ? 1440 : 2160)); updateRisk.run(); }), a.lpRowMargin(0, 0, 0, 7));

        LinearLayout modeAud = new LinearLayout(a); modeAud.setOrientation(LinearLayout.HORIZONTAL);
        modeAud.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"3D Camera", "2D Flat"}, sel3D[0] ? 0 : 1, true, a.dp, (i, l) -> { sel3D[0] = i == 0; updateRisk.run(); }), a.lpGrid(0, 4));
        modeAud.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Audio ON", "Silent"}, 0, false, a.dp, (i, l) -> selAudio[0] = i == 0), a.lpGrid(4, 0));
        body.addView(modeAud, a.lpRowMargin(0, 0, 0, 7));

        a.addTraySectionLabel(body, "FRAME RATE & BITRATE (UP TO 80M)");
        int fpsDef = selFps[0] == 24 ? 0 : (selFps[0] == 60 ? 2 : 1);
        body.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"24 fps", "30 fps", "60 fps"},
                fpsDef, true, a.dp, (idx, l) -> { selFps[0] = idx == 0 ? 24 : (idx == 2 ? 60 : 30); updateRisk.run(); }), a.lpRowMargin(0, 0, 0, 6));

        body.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"5M", "10M", "18M", "30M", "50M", "80M"},
                2, false, a.dp, (idx, l) -> { int[] brs = {5_000_000, 10_000_000, 18_000_000, 30_000_000, 50_000_000, 80_000_000}; selBr[0] = brs[idx]; updateRisk.run(); }), a.lpRowMargin(0, 0, 0, 7));

        a.addTraySectionLabel(body, "EXPORT RANGE & THERMAL PACING");
        LinearLayout rngBtns = new LinearLayout(a); rngBtns.setOrientation(LinearLayout.HORIZONTAL);
        TextView setIn = a.makeChip("In: 0.0s", 0xFF141820, 0xFF9DA6B8);
        TextView setOut = a.makeChip(String.format(Locale.US, "Out: %.1fs", rangeOut[0]), 0xFF141820, 0xFF9DA6B8);
        setIn.setOnClickListener(v -> { selSection[0] = true; rangeIn[0] = a.currentTimeSec; setIn.setText(String.format(Locale.US, "In: %.1fs", rangeIn[0])); updateRisk.run(); });
        setOut.setOnClickListener(v -> { selSection[0] = true; rangeOut[0] = Math.max(rangeIn[0] + 0.5f, a.currentTimeSec); setOut.setText(String.format(Locale.US, "Out: %.1fs", rangeOut[0])); updateRisk.run(); });
        TextView fullBtn = a.makeChip("Full Span", 0xFF142438, KinePlotTheme.CYAN);
        fullBtn.setOnClickListener(v -> { selSection[0] = false; rangeIn[0] = 0f; rangeOut[0] = a.project.durationSec; setIn.setText("In: 0.0s"); setOut.setText(String.format(Locale.US, "Out: %.1fs", rangeOut[0])); updateRisk.run(); });
        rngBtns.addView(fullBtn, a.lpMargin(0, 0, 5, 7)); rngBtns.addView(setIn, a.lpMargin(0, 0, 5, 7)); rngBtns.addView(setOut, a.lpMargin(0, 0, 0, 7));
        body.addView(rngBtns);

        int thDef = "cool".equals(selThermal[0]) ? 0 : ("fast".equals(selThermal[0]) ? 2 : 1);
        body.addView(KinePlotTheme.makeSegmentedBar(a, new String[]{"Cool (No Heat)", "Balanced", "Turbo"},
                thDef, true, a.dp, (idx, l) -> selThermal[0] = idx == 0 ? "cool" : (idx == 2 ? "fast" : "balanced")), a.lpRowMargin(0, 0, 0, 8));

        ProgressBar pb = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100); pb.setProgress(0);
        body.addView(pb, a.lpRowMargin(0, 4, 0, 4));

        TextView statusTv = new TextView(a);
        statusTv.setText("Ready to export to Downloads/KinePlot/");
        statusTv.setTextColor(0xFF9DA6B8); statusTv.setTextSize(11f); statusTv.setTypeface(KinePlotTheme.body(a));
        body.addView(statusTv, a.lpRowMargin(0, 0, 0, 8));

        NativeVideoExporter exporter = new NativeVideoExporter();
        final Uri[] exportedUri = {null};

        LinearLayout btnRow = new LinearLayout(a); btnRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView pngBtn = a.makeChip("📷 PNG Frame", 0xFF182235, KinePlotTheme.CYAN);
        pngBtn.setPadding(a.d(10), a.d(10), a.d(10), a.d(10));

        TextView startBtn = a.makeChip("● Render MP4", KinePlotTheme.CRIMSON, Color.WHITE);
        startBtn.setTypeface(KinePlotTheme.display(a)); startBtn.setGravity(Gravity.CENTER);
        startBtn.setPadding(a.d(12), a.d(10), a.d(12), a.d(10));
        startBtn.setBackground(KinePlotTheme.rippleBg(KinePlotTheme.CRIMSON, 0, 11, a.dp));
        startBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView shareBtn = a.makeChip("Share", 0xFF1B3B2B, 0xFF4ADE80);
        shareBtn.setPadding(a.d(12), a.d(10), a.d(12), a.d(10));
        shareBtn.setVisibility(View.GONE);
        shareBtn.setOnClickListener(v -> {
            if (exportedUri[0] != null) {
                Intent sh = new Intent(Intent.ACTION_SEND);
                sh.setType("*/*"); sh.putExtra(Intent.EXTRA_STREAM, exportedUri[0]);
                sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                a.startActivity(Intent.createChooser(sh, "Share KinePlot Export"));
            }
        });

        pngBtn.setOnClickListener(v -> {
            pngBtn.setEnabled(false);
            exporter.exportPngAsync(a, a.project, a.currentTimeSec, selRes[0], new NativeVideoExporter.Callback() {
                @Override public void onProgress(int pct, String st) { a.runOnUiThread(() -> { pb.setProgress(pct); statusTv.setText(st); }); }
                @Override public void onComplete(Uri u, String fn, long sz) {
                    a.runOnUiThread(() -> { exportedUri[0] = u; pngBtn.setEnabled(true); shareBtn.setVisibility(View.VISIBLE); Toast.makeText(a, "Saved PNG: " + fn, Toast.LENGTH_LONG).show(); });
                }
                @Override public void onError(String msg) { a.runOnUiThread(() -> { statusTv.setText("⚠️ " + msg); pngBtn.setEnabled(true); }); }
            });
        });

        startBtn.setOnClickListener(v -> {
            startBtn.setEnabled(false); startBtn.setAlpha(0.55f);
            float rs = selSection[0] ? rangeIn[0] : 0f;
            float re = selSection[0] ? rangeOut[0] : a.project.durationSec;
            exporter.exportAsync(a, a.project, selRes[0], selFps[0], selBr[0], selThermal[0], rs, re, selAudio[0], sel3D[0], new NativeVideoExporter.Callback() {
                @Override public void onProgress(int pct, String status) { a.runOnUiThread(() -> { pb.setProgress(pct); statusTv.setText(status); }); }
                @Override public void onComplete(Uri savedUri, String filename, long fileBytes) {
                    a.runOnUiThread(() -> {
                        exportedUri[0] = savedUri; pb.setProgress(100);
                        startBtn.setEnabled(true); startBtn.setAlpha(1f); shareBtn.setVisibility(View.VISIBLE);
                        Toast.makeText(a, "Saved Downloads/KinePlot/" + filename, Toast.LENGTH_LONG).show();
                    });
                }
                @Override public void onError(String message) {
                    a.runOnUiThread(() -> { statusTv.setText("⚠️ " + message); startBtn.setEnabled(true); startBtn.setAlpha(1f); });
                }
            });
        });
        btnRow.addView(pngBtn, a.lpMargin(0, 0, 6, 0));
        btnRow.addView(startBtn);
        btnRow.addView(shareBtn, a.lpMargin(6, 0, 0, 0));
        body.addView(btnRow);
    }

    // --- HELPER: SUB-TAB BAR ---
    private static void addSubTabHost(StudioActivity a, LinearLayout body, String[] names, LinearLayout pane, Runnable[] builders, int initIdx) {
        HorizontalScrollView hsv = new HorizontalScrollView(a); hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout subRow = new LinearLayout(a); subRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] sBtns = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int ti = i;
            sBtns[i] = a.makeChip(names[i], i == initIdx ? Color.WHITE : 0xFF141820, i == initIdx ? 0xFF07080B : 0xFF9DA6B8);
            sBtns[i].setTypeface(KinePlotTheme.bodyBold(a));
            sBtns[i].setPadding(a.d(11), a.d(6), a.d(11), a.d(6));
            sBtns[i].setBackground(KinePlotTheme.roundBg(i == initIdx ? Color.WHITE : 0xFF141820, i == initIdx ? 0 : 0x1CFFFFFF, 99, a.dp));
            sBtns[i].setOnClickListener(v -> {
                for (int j = 0; j < names.length; j++) {
                    sBtns[j].setBackground(KinePlotTheme.roundBg(j == ti ? Color.WHITE : 0xFF141820, j == ti ? 0 : 0x1CFFFFFF, 99, a.dp));
                    sBtns[j].setTextColor(j == ti ? 0xFF07080B : 0xFF9DA6B8);
                }
                builders[ti].run();
            });
            subRow.addView(sBtns[i], a.lpMargin(0, 0, 6, 10));
        }
        hsv.addView(subRow);
        body.addView(hsv);
        body.addView(pane);
        builders[initIdx].run();
    }

    private static int idxOf(String[] arr, String val) {
        if (val != null) for (int i = 0; i < arr.length; i++) if (arr[i].equals(val)) return i;
        return 0;
    }
}
