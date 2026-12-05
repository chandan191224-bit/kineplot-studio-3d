package com.kineplot.studio.engine;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.kineplot.studio.model.ProjectModel;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * 100% Pure Native GPU Skia Renderer for ALL Detective Board Studio PRO 3D V5/V6/V7 Elements & FX:
 * - 10 New Element Types: odometer (7), timelineRail (4), doodle (15), exhibitCase (4),
 *   infoCard (4), sketch (5 brushes), dnaHelix (4), hudCallout (6), waveChart (4), journalCard (3)
 * - All 21 Editorial Marker Shapes + Pen Tip
 * - All 7 Media Frame Masks + Top Label Sticker + 6 Text Decorations
 * - Sun Window Shadows, Radial Speed Lines, World Whiteboard Aluminum Frame & Line Boil!
 */
public final class DetectiveV7Elements {

    public static final String[] ODO_STYLES = {"mechanical", "splitFlap", "editorial", "neon", "ledRed", "pinBadge", "whiteboardRoll"};
    public static final String[] ODO_LABELS = {"Mech Drum", "Split-Flap", "Bold Ink", "Neon HUD", "7-Seg LED", "Pin Badge", "WB Roller"};

    public static final String[] RAIL_STYLES = {"arrow", "ticked", "dashed", "doubleTrack"};
    public static final String[] RAIL_LABELS = {"Arrow Rail", "Ticked Doc", "Dashed", "Double Track"};

    public static final String[] DOODLE_KINDS = {
            "eye", "eyeCluster", "exclMarks", "sparkBurst", "pauseBadge", "questionGlow",
            "magnifier", "sketchGlobe", "humanSilhouette", "shiverFigure", "thermometer",
            "humanOutline", "dnaMagnifier", "dashedBox", "crackBurst"
    };
    public static final String[] DOODLE_LABELS = {
            "Watching Eye", "Ring of Eyes", "Exclamation !!", "Spark Burst", "Pause Badge", "Question ?",
            "Magnifier", "Sketch Globe", "Walking Human", "Shiver Figure", "Thermometer",
            "Body Outline", "DNA Magnifier", "Mystery Box", "Shatter Crack"
    };

    public static final String[] PHANTOM_KINDS = {"cloak", "crown", "orb", "none"};
    public static final String[] PHANTOM_LABELS = {"Cloak / Relic", "Missing Crown", "Mystery Orb", "Empty Case"};

    public static final String[] INFO_KINDS = {"clockDial", "targetQuestion", "thermoGauge", "statMeter"};
    public static final String[] INFO_LABELS = {"Clock Dial", "Target (WHY?)", "Thermo Gauge", "Confidence Ring"};

    public static final String[] SKETCH_STYLES = {"dryBrush", "marker", "highlighter", "dashed", "chalk"};
    public static final String[] SKETCH_LABELS = {"Dry Brush", "WB Marker", "Highlighter", "Dashed Ink", "Chalk"};

    public static final String[] DNA_MODES = {"splitBranch", "molecularClock", "timeMachine", "singleHelix"};
    public static final String[] DNA_LABELS = {"Split Branch", "Molecular Clock", "Time Machine", "Single Helix"};

    public static final String[] HUD_KINDS = {"hudReticle", "radarPulse", "pillLeader", "numberedHeader", "speechBubble", "markerBanner"};
    public static final String[] HUD_LABELS = {"Tracking [ ]", "Radar Pulse", "Pill Leader", "Section [01]", "Thought Bubble", "Marker Banner"};

    public static final String[] WAVE_KINDS = {"geneticWave", "marginBand", "caliperBar", "gapHighlight"};
    public static final String[] WAVE_LABELS = {"Genetic Wave", "Margin Band", "Caliper Bar", "Time Gap { }"};

    public static final String[] JOURNAL_KINDS = {"hologramPaper", "openJournal", "tabletFrame"};
    public static final String[] JOURNAL_LABELS = {"Hologram Paper", "Open Journal", "Studio Tablet"};

    public static final String[] FRAME_STYLES = {"default", "tornPaper", "tornTaped", "roundedCard", "thoughtCloud", "browserWindow", "circleCutout"};
    public static final String[] FRAME_LABELS = {"Classic Card", "Torn Paper", "Torn + Tape", "Rounded Matte", "Thought Cloud", "Browser Window", "Circle Cutout"};

    public static final String[] MARKER_SHAPES = {
            "circle", "highlighter", "checkmark", "checkCircle", "underline", "doubleUnderline",
            "zigzagUnderline", "cross", "arrow", "curvedArrow", "blockArrow", "topBracket",
            "bottomBracket", "curlyBrace", "sideBrackets", "lightningSpike", "splitForkArrow",
            "dryBrushArrow", "comboHighlightInk", "doubleHeadArrow", "sideCurlyBraces"
    };
    public static final String[] MARKER_LABELS = {
            "Circle", "Highlighter", "Checkmark", "Circled Check", "Underline", "Double Line",
            "Zig-Zag", "Brush Cross", "Straight Arrow", "Curved Arrow", "Block Arrow", "Top Bracket",
            "Bot Bracket", "Curly Brace", "Side [ ]", "Seismic Spike", "Split Fork",
            "Dry-Brush →", "Highlight+Ink", "Double Arrow", "Side { }"
    };

    public static final String[] TEXT_DECOS = {"none", "highlighter", "brushUnderline", "doubleBrush", "comboHighlightInk", "brackets"};
    public static final String[] TEXT_DECO_LABELS = {"None", "Highlight Bar", "Brush Line", "Double Slash", "Highlight+Ink", "[ ] Brackets"};

    private DetectiveV7Elements() {}

    // =========================================================================
    // 1. ODOMETER (7 STYLES)
    // =========================================================================
    public static void drawOdometer(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float localT = Math.max(0f, timeSec - el.startSec);
        float dur = Math.max(0.25f, el.odoDur);
        float u = MotionEngine.ease("easeOutExpo", Math.min(1f, localT / dur));
        double val = el.odoStart + (el.odoEnd - el.odoStart) * u;
        long rounded = Math.round(val);
        String numStr;
        if (el.odoComma) {
            numStr = NumberFormat.getIntegerInstance(Locale.US).format(rounded);
        } else {
            numStr = String.format(Locale.US, "%0" + Math.max(1, el.odoDigits) + "d", Math.abs(rounded));
            if (rounded < 0) numStr = "-" + numStr;
        }
        String full = (el.odoPrefix != null ? el.odoPrefix : "") + numStr + (el.odoSuffix != null ? el.odoSuffix : "");
        String st = el.odoStyle != null ? el.odoStyle : "mechanical";
        int acc = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);

        if ("ledRed".equals(st)) {
            p.setColor(0xFF0A0608); c.drawRoundRect(r, 8, 8, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f); p.setColor(0xFF7F1D1D);
            c.drawRoundRect(r, 8, 8, p);
            tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            tp.setTextSize(Math.min(r.height() * 0.52f, r.width() * 0.9f / Math.max(3, full.length())));
            tp.setColor(0x44EF4444); c.drawText(full, r.centerX() + 2, r.centerY() + tp.getTextSize() * 0.36f, tp);
            tp.setColor(0xFFFF3B30); c.drawText(full, r.centerX(), r.centerY() + tp.getTextSize() * 0.36f, tp);
        } else if ("neon".equals(st)) {
            p.setColor(0xE807101C); c.drawRoundRect(r, 12, 12, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f); p.setColor(0xFF38BDF8);
            c.drawRoundRect(r, 12, 12, p);
            tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            tp.setTextSize(Math.min(r.height() * 0.50f, r.width() * 0.88f / Math.max(3, full.length())));
            tp.setColor(0xFF38BDF8); c.drawText(full, r.centerX(), r.centerY() + tp.getTextSize() * 0.35f, tp);
        } else if ("editorial".equals(st) || "whiteboardRoll".equals(st)) {
            if ("whiteboardRoll".equals(st)) {
                p.setColor(0xFFFDFBF7); c.drawRoundRect(r, 12, 12, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f); p.setColor(0xFF1E293B);
                c.drawRoundRect(r, 12, 12, p);
            }
            tp.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            tp.setTextSize(Math.min(r.height() * 0.58f, r.width() * 0.92f / Math.max(3, full.length())));
            tp.setColor("whiteboardRoll".equals(st) ? 0xFF0F172A : acc);
            c.drawText(full, r.centerX(), r.centerY() + tp.getTextSize() * 0.34f, tp);
        } else if ("pinBadge".equals(st)) {
            p.setColor(0xFF0F131C); c.drawRoundRect(r, 99, 99, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f); p.setColor(acc);
            c.drawRoundRect(r, 99, 99, p);
            tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            tp.setTextSize(Math.min(r.height() * 0.44f, r.width() * 0.82f / Math.max(3, full.length())));
            tp.setColor(Color.WHITE); c.drawText(full, r.centerX(), r.centerY() + tp.getTextSize() * 0.35f, tp);
        } else {
            // Mechanical Drum / Split-Flap
            p.setShader(new LinearGradient(r.left, r.top, r.left, r.bottom, 0xFF1C212E, 0xFF0B0D14, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, 10, 10, p); p.setShader(null);
            int slots = Math.max(3, full.length());
            float sw = (r.width() - 16) / slots;
            tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            tp.setTextSize(Math.min(r.height() * 0.52f, sw * 1.15f));
            for (int i = 0; i < slots; i++) {
                float sx = r.left + 8 + i * sw;
                RectF cell = new RectF(sx + 2, r.top + 8, sx + sw - 2, r.bottom - 8);
                p.setColor(0xFF111520); c.drawRoundRect(cell, 5, 5, p);
                p.setColor(0x33FFFFFF); c.drawLine(cell.left, cell.centerY(), cell.right, cell.centerY(), p);
                tp.setColor(Color.WHITE);
                int chIdx = i - (slots - full.length());
                String ch = (chIdx >= 0 && chIdx < full.length()) ? String.valueOf(full.charAt(chIdx)) : "0";
                c.drawText(ch, cell.centerX(), cell.centerY() + tp.getTextSize() * 0.35f, tp);
            }
        }
    }

    // =========================================================================
    // 2. TIMELINE RAIL / AXIS (4 STYLES)
    // =========================================================================
    public static void drawTimelineRail(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = MotionEngine.ease("easeOutExpo", Math.min(1f, Math.max(0f, (timeSec - el.startSec) / 0.85f)));
        int col = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;
        String st = el.railStyle != null ? el.railStyle : "ticked";
        float y = r.centerY();
        float x1 = r.left + 14, x2 = r.left + 14 + (r.width() - 28) * prog;

        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND);
        lp.setStrokeWidth(Math.max(3f, el.railWidth)); lp.setColor(col);
        if ("dashed".equals(st)) lp.setPathEffect(new DashPathEffect(new float[]{14, 9}, 0));
        c.drawLine(x1, y, x2, y, lp);
        if ("doubleTrack".equals(st)) c.drawLine(x1, y + 8, x2, y + 8, lp);

        if (prog > 0.7f) {
            Path hd = new Path();
            hd.moveTo(x2 - 14, y - 10); hd.lineTo(x2, y); hd.lineTo(x2 - 14, y + 10);
            lp.setPathEffect(null); c.drawPath(hd, lp);
        }

        // Ticks & Milestone labels (comma-, pipe-, or newline-separated in el.body)
        int ticks = Math.max(3, Math.min(16, el.railTicks));
        String[] labels = (el.body != null && !el.body.trim().isEmpty())
                ? el.body.split("[,|\\n]+") : new String[]{"1990", "2000", "2010", "2020", "TODAY"};
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tp.setTextSize(13f); tp.setTextAlign(Paint.Align.CENTER); tp.setColor(Color.WHITE);
        Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG); dp.setColor(col);

        for (int i = 0; i < ticks; i++) {
            float u = i / (float) (ticks - 1);
            if (u > prog) break;
            float tx = r.left + 14 + (r.width() - 38) * u;
            c.drawLine(tx, y - 10, tx, y + 10, lp);
            c.drawCircle(tx, y, 5.5f, dp);
            if (i < labels.length) {
                c.drawText(labels[i].trim(), tx, y - 18, tp);
            }
        }
    }

    // =========================================================================
    // 3. ALL 15 EDITORIAL DOODLE PROPS
    // =========================================================================
    public static void drawDoodle(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        String kind = el.doodleKind != null ? el.doodleKind : "eye";
        int col = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;
        float cx = r.centerX(), cy = r.centerY(), rad = Math.min(r.width(), r.height()) * 0.42f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND); lp.setStrokeJoin(Paint.Join.ROUND);
        lp.setStrokeWidth(4.5f); lp.setColor(col);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER); tp.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        switch (kind) {
            case "eye": {
                float blink = Math.abs((float) Math.sin(timeSec * 1.4f)) < 0.08f ? 0.12f : 1f;
                p.setColor(Color.WHITE);
                c.drawOval(new RectF(cx - rad, cy - rad * 0.58f * blink, cx + rad, cy + rad * 0.58f * blink), p);
                c.drawOval(new RectF(cx - rad, cy - rad * 0.58f * blink, cx + rad, cy + rad * 0.58f * blink), lp);
                if (blink > 0.3f) {
                    float px = (float) Math.sin(timeSec * 1.9f) * rad * 0.2f;
                    p.setColor(col); c.drawCircle(cx + px, cy, rad * 0.30f, p);
                    p.setColor(0xFF0A0C12); c.drawCircle(cx + px, cy, rad * 0.15f, p);
                    p.setColor(Color.WHITE); c.drawCircle(cx + px - 6, cy - 6, rad * 0.06f, p);
                }
                break;
            }
            case "eyeCluster":
                for (int i = 0; i < 8; i++) {
                    double a = (i / 8.0) * Math.PI * 2.0 + timeSec * 0.35;
                    float ex = cx + (float) Math.cos(a) * rad * 0.72f;
                    float ey = cy + (float) Math.sin(a) * rad * 0.72f;
                    p.setColor(Color.WHITE); c.drawOval(new RectF(ex - 20, ey - 11, ex + 20, ey + 11), p);
                    p.setColor(col); c.drawCircle(ex, ey, 6.5f, p);
                    p.setColor(0xFF0A0C12); c.drawCircle(ex, ey, 3f, p);
                }
                break;
            case "exclMarks":
                tp.setColor(col); tp.setTextSize(rad * 1.55f);
                c.drawText("!!", cx, cy + rad * 0.52f, tp);
                break;
            case "sparkBurst":
                for (int i = 0; i < 10; i++) {
                    double a = (i / 10.0) * Math.PI * 2.0 + timeSec * 0.8;
                    float r1 = rad * 0.42f, r2 = rad * (0.85f + (i % 2) * 0.2f);
                    c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                            cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, lp);
                }
                break;
            case "pauseBadge":
                p.setColor(col); c.drawCircle(cx, cy, rad * 0.86f, p);
                p.setColor(Color.WHITE);
                c.drawRoundRect(new RectF(cx - rad * 0.32f, cy - rad * 0.4f, cx - rad * 0.1f, cy + rad * 0.4f), 6, 6, p);
                c.drawRoundRect(new RectF(cx + rad * 0.1f, cy - rad * 0.4f, cx + rad * 0.32f, cy + rad * 0.4f), 6, 6, p);
                break;
            case "questionGlow":
                p.setShader(new RadialGradient(cx, cy, rad, (col & 0x00FFFFFF) | 0x66000000, 0x00000000, Shader.TileMode.CLAMP));
                c.drawCircle(cx, cy, rad, p); p.setShader(null);
                tp.setColor(Color.WHITE); tp.setTextSize(rad * 1.45f);
                c.drawText("?", cx, cy + rad * 0.48f, tp);
                break;
            case "magnifier":
            case "dnaMagnifier":
                p.setColor(0x334CC2FF); c.drawCircle(cx - rad * 0.15f, cy - rad * 0.15f, rad * 0.62f, p);
                lp.setStrokeWidth(7f); c.drawCircle(cx - rad * 0.15f, cy - rad * 0.15f, rad * 0.62f, lp);
                lp.setStrokeWidth(11f); c.drawLine(cx + rad * 0.3f, cy + rad * 0.3f, cx + rad * 0.85f, cy + rad * 0.85f, lp);
                if ("dnaMagnifier".equals(kind)) {
                    tp.setColor(Color.WHITE); tp.setTextSize(16f);
                    c.drawText(el.title.isEmpty() ? "DNA TEST" : el.title, cx - rad * 0.15f, cy - rad * 0.1f, tp);
                }
                break;
            case "sketchGlobe":
                c.drawCircle(cx, cy, rad * 0.82f, lp);
                float drift = ((timeSec * 0.4f) % 1f) * 2f - 1f;
                c.drawOval(new RectF(cx - rad * 0.42f, cy - rad * 0.82f, cx + rad * 0.42f, cy + rad * 0.82f), lp);
                c.drawLine(cx - rad * 0.82f, cy, cx + rad * 0.82f, cy, lp);
                c.drawLine(cx - rad * 0.72f, cy - rad * 0.38f, cx + rad * 0.72f, cy - rad * 0.38f, lp);
                c.drawLine(cx - rad * 0.72f, cy + rad * 0.38f, cx + rad * 0.72f, cy + rad * 0.38f, lp);
                p.setColor(0xFF4CC2FF); c.drawCircle(cx + drift * rad * 0.4f, cy - rad * 0.2f, 6, p);
                break;
            case "humanSilhouette":
            case "shiverFigure":
            case "humanOutline": {
                float jx = "shiverFigure".equals(kind) ? (float) Math.sin(timeSec * 38f) * 5f : 0f;
                Paint hp = "humanOutline".equals(kind) ? lp : p;
                p.setColor(col);
                c.drawCircle(cx + jx, cy - rad * 0.56f, rad * 0.22f, hp);
                c.drawRoundRect(new RectF(cx + jx - rad * 0.28f, cy - rad * 0.28f, cx + jx + rad * 0.28f, cy + rad * 0.36f), 14, 14, hp);
                lp.setStrokeWidth(7f);
                c.drawLine(cx + jx - rad * 0.14f, cy + rad * 0.34f, cx + jx - rad * 0.22f, cy + rad * 0.9f, lp);
                c.drawLine(cx + jx + rad * 0.14f, cy + rad * 0.34f, cx + jx + rad * 0.22f, cy + rad * 0.9f, lp);
                break;
            }
            case "thermometer": {
                float lv = 0.45f + 0.35f * (float) Math.sin(timeSec * 1.8f);
                lp.setColor(Color.WHITE); lp.setStrokeWidth(4f);
                c.drawRoundRect(new RectF(cx - 14, cy - rad * 0.85f, cx + 14, cy + rad * 0.45f), 14, 14, lp);
                p.setColor(col); c.drawCircle(cx, cy + rad * 0.58f, 24, p);
                c.drawRect(cx - 7, cy + rad * 0.45f - rad * 1.15f * lv, cx + 7, cy + rad * 0.5f, p);
                break;
            }
            case "dashedBox":
                lp.setPathEffect(new DashPathEffect(new float[]{12, 8}, 0));
                c.drawRoundRect(new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 8), 10, 10, lp);
                tp.setColor(col); tp.setTextSize(rad * 0.9f);
                c.drawText(el.title.isEmpty() ? "?" : el.title, cx, cy + rad * 0.3f, tp);
                break;
            case "crackBurst":
                for (int i = 0; i < 8; i++) {
                    double a = (i / 8.0) * Math.PI * 2.0;
                    float mx = cx + (float) Math.cos(a + 0.15) * rad * 0.48f;
                    float my = cy + (float) Math.sin(a + 0.15) * rad * 0.48f;
                    float ex = cx + (float) Math.cos(a) * rad * 0.96f;
                    float ey = cy + (float) Math.sin(a) * rad * 0.96f;
                    Path cr = new Path(); cr.moveTo(cx, cy); cr.lineTo(mx, my); cr.lineTo(ex, ey);
                    c.drawPath(cr, lp);
                }
                break;
        }
    }

    // =========================================================================
    // 4. MUSEUM EXHIBIT CASE (4 PHANTOMS + SPOTLIGHT + LED COUNTER)
    // =========================================================================
    public static void drawExhibitCase(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Pedestal base
        p.setColor(0xFF1A1E28); c.drawRect(r.left + 12, r.bottom - 44, r.right - 12, r.bottom, p);
        // Glass box
        RectF glass = new RectF(r.left + 16, r.top + 16, r.right - 16, r.bottom - 44);
        p.setShader(new LinearGradient(glass.left, glass.top, glass.right, glass.bottom, 0x3360A5FA, 0x14FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(glass, p); p.setShader(null);
        // Overhead spotlight cone
        Path cone = new Path();
        cone.moveTo(glass.centerX() - 20, glass.top); cone.lineTo(glass.centerX() + 20, glass.top);
        cone.lineTo(glass.right - 8, glass.bottom); cone.lineTo(glass.left + 8, glass.bottom); cone.close();
        if (el.caseSpotlight) {
            p.setShader(new LinearGradient(0, glass.top, 0, glass.bottom, 0x55FEF08A, 0x05FEF08A, Shader.TileMode.CLAMP));
            c.drawPath(cone, p); p.setShader(null);
        }

        // Phantom relic
        String ph = el.phantomKind != null ? el.phantomKind : "crown";
        if (!"none".equals(ph)) {
            int alpha = Math.round((0.55f + 0.35f * (float) Math.sin(timeSec * 2.2f)) * 255 * Math.max(0f, 1f - Math.min(1f, el.caseDissolve)));
            p.setColor((alpha << 24) | ((el.accentColor != 0 ? el.accentColor : 0xFFE9A84C) & 0x00FFFFFF));
            float cx = glass.centerX(), cy = glass.centerY() + 8;
            if ("orb".equals(ph)) c.drawCircle(cx, cy, Math.min(glass.width(), glass.height()) * 0.26f, p);
            else if ("cloak".equals(ph)) {
                Path cl = new Path();
                cl.moveTo(cx, cy - 42); cl.lineTo(cx + 42, cy + 44); cl.lineTo(cx - 42, cy + 44); cl.close();
                c.drawPath(cl, p);
            } else {
                Path cr = new Path();
                cr.moveTo(cx - 38, cy + 20); cr.lineTo(cx - 42, cy - 20); cr.lineTo(cx - 18, cy);
                cr.lineTo(cx, cy - 30); cr.lineTo(cx + 18, cy); cr.lineTo(cx + 42, cy - 20); cr.lineTo(cx + 38, cy + 20); cr.close();
                c.drawPath(cr, p);
            }
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f); p.setColor(0x8893C5FD);
        c.drawRect(glass, p);

        // Pedestal LED label
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFF5252); tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tp.setTextSize(12f); tp.setTextAlign(Paint.Align.CENTER);
        float ledU = MotionEngine.ease("easeOutExpo", Math.min(1f, Math.max(0f, (timeSec - el.startSec) / 2f)));
        String ledTxt = (el.caseLedEnd != el.caseLedStart) ? ("  " + Math.round(el.caseLedStart + (el.caseLedEnd - el.caseLedStart) * ledU)) : "";
        c.drawText((el.title.isEmpty() ? "EXHIBIT #01 // MISSING" : el.title) + ledTxt, r.centerX(), r.bottom - 16, tp);
    }

    // =========================================================================
    // 5. EDITORIAL INFO CARD (4 KINDS)
    // =========================================================================
    public static void drawInfoCard(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        String kind = el.infoKind != null ? el.infoKind : "clockDial";
        int acc = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF131722); c.drawRoundRect(r, 12, 12, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0x33FFFFFF);
        c.drawRoundRect(r, 12, 12, p);

        float cx = r.centerX(), cy = r.centerY() - 12, rad = Math.min(r.width(), r.height()) * 0.30f;
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND); lp.setStrokeWidth(3.5f); lp.setColor(acc);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setTextAlign(Paint.Align.CENTER); tp.setColor(Color.WHITE);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));

        if ("clockDial".equals(kind)) {
            lp.setColor(0xFFE2E8F0); c.drawCircle(cx, cy, rad, lp);
            double minA = timeSec * 1.8 - Math.PI * 0.5, hrA = timeSec * 0.25 - Math.PI * 0.5;
            lp.setColor(acc); c.drawLine(cx, cy, cx + (float) Math.cos(minA) * rad * 0.78f, cy + (float) Math.sin(minA) * rad * 0.78f, lp);
            lp.setColor(Color.WHITE); c.drawLine(cx, cy, cx + (float) Math.cos(hrA) * rad * 0.52f, cy + (float) Math.sin(hrA) * rad * 0.52f, lp);
        } else if ("targetQuestion".equals(kind)) {
            c.drawCircle(cx, cy, rad, lp); c.drawCircle(cx, cy, rad * 0.65f, lp);
            tp.setTextSize(rad * 0.9f); c.drawText("?", cx, cy + rad * 0.32f, tp);
        } else if ("thermoGauge".equals(kind)) {
            lp.setColor(0x33FFFFFF); lp.setStrokeWidth(10f);
            c.drawArc(new RectF(cx - rad, cy - rad, cx + rad, cy + rad), 150, 240, false, lp);
            lp.setColor(acc);
            float sweep = 240f * Math.max(0.05f, Math.min(1f, el.infoVal / 100f));
            c.drawArc(new RectF(cx - rad, cy - rad, cx + rad, cy + rad), 150, sweep, false, lp);
            tp.setTextSize(18f); c.drawText(Math.round(el.infoVal) + (el.infoSymbol != null && !el.infoSymbol.isEmpty() ? el.infoSymbol : "%"), cx, cy + 8, tp);
        } else {
            lp.setColor(0x33FFFFFF); lp.setStrokeWidth(9f); c.drawCircle(cx, cy, rad, lp);
            lp.setColor(0xFF22C55E);
            c.drawArc(new RectF(cx - rad, cy - rad, cx + rad, cy + rad), -90, 360f * Math.max(0.05f, Math.min(1f, el.infoVal / 100f)), false, lp);
            tp.setTextSize(18f); c.drawText(Math.round(el.infoVal) + (el.infoSymbol != null && !el.infoSymbol.isEmpty() ? el.infoSymbol : "%"), cx, cy + 6, tp);
        }
        tp.setTextSize(12.5f); tp.setColor(0xFFE2E8F0);
        c.drawText(el.title, r.centerX(), r.bottom - 16, tp);
    }

    // =========================================================================
    // 6. FREEHAND ANIMATED SKETCH (5 BRUSH STYLES + AUTO ARROW + RESIZE SCALE)
    // =========================================================================
    public static void drawSketch(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0.04f, Math.min(1f, (timeSec - el.startSec) / Math.max(0.25f, el.animDur > 0.1f ? el.animDur * 1.8f : 0.9f)));
        int col = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;
        String st = el.sketchStyle != null ? el.sketchStyle : "dryBrush";
        float baseW = el.markerWidth > 0.5f ? el.markerWidth : 6.5f;
        float strokeW = "highlighter".equals(st) ? Math.max(14f, baseW * 2.5f)
                : ("dryBrush".equals(st) ? Math.max(4f, baseW * 1.15f) : Math.max(2.5f, baseW));
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND); lp.setStrokeJoin(Paint.Join.ROUND);
        lp.setColor("highlighter".equals(st) ? ((col & 0x00FFFFFF) | 0x88000000) : col);
        lp.setStrokeWidth(strokeW);
        if ("dashed".equals(st)) lp.setPathEffect(new DashPathEffect(new float[]{12, 9}, 0));

        float lastX = r.right - 12f, lastY = r.top + 22f, prevX = r.centerX(), prevY = r.centerY();
        Path path = new Path();
        if (el.sketchPoints != null && el.sketchPoints.size() >= 4) {
            int totalPts = el.sketchPoints.size() / 2;
            float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (int i = 0; i < totalPts; i++) {
                float px = el.sketchPoints.get(i * 2), py = el.sketchPoints.get(i * 2 + 1);
                if (px < minX) minX = px; if (px > maxX) maxX = px;
                if (py < minY) minY = py; if (py > maxY) maxY = py;
            }
            float pW = maxX - minX, pH = maxY - minY;
            float pCx = (minX + maxX) * 0.5f, pCy = (minY + maxY) * 0.5f;
            float sx = pW > 4f ? Math.max(0.05f, (r.width() - 32f) / pW) : 1f;
            float sy = pH > 4f ? Math.max(0.05f, (r.height() - 32f) / pH) : 1f;

            int drawPts = Math.max(2, Math.min(totalPts, Math.round(totalPts * prog)));
            float[] xs = new float[drawPts], ys = new float[drawPts];
            for (int i = 0; i < drawPts; i++) {
                xs[i] = r.centerX() + (el.sketchPoints.get(i * 2) - pCx) * sx;
                ys[i] = r.centerY() + (el.sketchPoints.get(i * 2 + 1) - pCy) * sy;
                if (i == 0) path.moveTo(xs[i], ys[i]); else path.lineTo(xs[i], ys[i]);
            }
            lastX = xs[drawPts - 1]; lastY = ys[drawPts - 1];
            prevX = xs[0]; prevY = ys[0];
            for (int i = drawPts - 2; i >= 0; i--) {
                if (Math.hypot(lastX - xs[i], lastY - ys[i]) >= 6f || i == 0) {
                    prevX = xs[i]; prevY = ys[i]; break;
                }
            }
        } else {
            // Default expressive animated swoosh curve sampled along cubic bezier
            float x0 = r.left + 12f, y0 = r.bottom - 18f;
            float c1x = r.left + r.width() * 0.35f, c1y = r.top + 8f;
            float c2x = r.left + r.width() * 0.65f, c2y = r.bottom - 8f;
            float x3 = r.right - 12f, y3 = r.top + 22f;
            int steps = 28;
            int maxI = Math.max(1, Math.round(steps * prog));
            for (int i = 0; i <= maxI; i++) {
                float u = i / (float) steps, m = 1f - u;
                float px = m * m * m * x0 + 3 * m * m * u * c1x + 3 * m * u * u * c2x + u * u * u * x3;
                float py = m * m * m * y0 + 3 * m * m * u * c1y + 3 * m * u * u * c2y + u * u * u * y3;
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                if (i == maxI - 1) { prevX = px; prevY = py; }
                lastX = px; lastY = py;
            }
        }
        c.drawPath(path, lp);
        if ("dryBrush".equals(st) || "chalk".equals(st)) {
            Paint bp = new Paint(lp);
            bp.setPathEffect(null);
            bp.setStrokeWidth(Math.max(1.5f, strokeW * 0.42f));
            int ba = "chalk".equals(st) ? 88 : 120;
            bp.setColor((ba << 24) | (col & 0x00FFFFFF));
            c.save(); c.translate(strokeW * 0.32f, -strokeW * 0.25f); c.drawPath(path, bp); c.restore();
            c.save(); c.translate(-strokeW * 0.28f, strokeW * 0.26f); c.drawPath(path, bp); c.restore();
        }
        if (el.sketchAutoArrow && prog > 0.65f) {
            lp.setPathEffect(null);
            lp.setColor(col);
            lp.setStrokeWidth(Math.max(3f, baseW));
            drawInkArrowHead(c, lastX, lastY, prevX, prevY, baseW, lp);
        }
    }

    private static void drawInkArrowHead(Canvas c, float lx, float ly, float px, float py, float lw, Paint lp) {
        double ang = Math.atan2(ly - py, lx - px);
        float hs = Math.max(14f, lw * 2.8f);
        Path hd = new Path();
        hd.moveTo(lx - (float) Math.cos(ang - 0.52) * hs, ly - (float) Math.sin(ang - 0.52) * hs);
        hd.lineTo(lx, ly);
        hd.lineTo(lx - (float) Math.cos(ang + 0.52) * hs, ly - (float) Math.sin(ang + 0.52) * hs);
        c.drawPath(hd, lp);
    }

    // =========================================================================
    // 7. DNA HELIX & MOLECULAR CLOCK (4 MODES)
    // =========================================================================
    public static void drawDnaHelix(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        String mode = el.dnaMode != null ? el.dnaMode : "splitBranch";
        int colA = el.accentColor != 0 ? el.accentColor : 0xFF38BDF8;
        int colB = 0xFFF43F5E;
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND); lp.setStrokeWidth(3.6f);
        Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);

        if ("molecularClock".equals(mode) || "timeMachine".equals(mode)) {
            float rad = Math.min(r.width(), r.height()) * 0.44f;
            lp.setColor("timeMachine".equals(mode) ? 0x8838BDF8 : 0x99E2E8F0);
            c.drawCircle(r.centerX(), r.centerY(), rad, lp);
            lp.setPathEffect(new DashPathEffect(new float[]{8, 6}, timeSec * 25f));
            c.drawCircle(r.centerX(), r.centerY(), rad * 0.82f, lp);
            lp.setPathEffect(null);
        }

        int rungs = 16;
        float topY = r.top + 26, botY = r.bottom - 26;
        float amp = Math.min(r.width() * 0.26f, 54f);
        for (int i = 0; i < rungs; i++) {
            float u = i / (float) (rungs - 1);
            float y = topY + (botY - topY) * u;
            double ph = u * Math.PI * 3.0 + timeSec * 2.2;
            float spread = ("splitBranch".equals(mode) && u > 0.5f) ? (u - 0.5f) * r.width() * 0.36f : 0f;
            float x1 = r.centerX() - spread + (float) Math.sin(ph) * amp;
            float x2 = r.centerX() + spread - (float) Math.sin(ph) * amp;
            lp.setColor(0x88CBD5E1); lp.setStrokeWidth(2.2f);
            c.drawLine(x1, y, x2, y, lp);
            dp.setColor(colA); c.drawCircle(x1, y, 5.5f, dp);
            dp.setColor(colB); c.drawCircle(x2, y, 5.5f, dp);
        }
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); tp.setTextSize(12f); tp.setColor(Color.WHITE);
        tp.setTextAlign(Paint.Align.LEFT); c.drawText(el.dnaLabelA != null ? el.dnaLabelA : "LINEAGE A", r.left + 10, r.bottom - 6, tp);
        tp.setTextAlign(Paint.Align.RIGHT); c.drawText(el.dnaLabelB != null ? el.dnaLabelB : "LINEAGE B", r.right - 10, r.bottom - 6, tp);
    }

    // =========================================================================
    // 8. HUD & EDITORIAL CALLOUTS (6 KINDS)
    // =========================================================================
    public static void drawHudCallout(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        String kind = el.hudKind != null ? el.hudKind : "hudReticle";
        int acc = el.accentColor != 0 ? el.accentColor : 0xFF38BDF8;
        String ttl = el.title != null ? el.title : "";
        String sub = (el.coords != null && !el.coords.trim().isEmpty()) ? el.coords.trim()
                : ((el.subtitle != null && !el.subtitle.trim().isEmpty()) ? el.subtitle.trim() : "");
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeWidth(3f); lp.setColor(acc);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); tp.setTextSize(14f); tp.setColor(Color.WHITE);

        switch (kind) {
            case "radarPulse": {
                float cx = r.centerX(), cy = r.centerY();
                for (int i = 0; i < 3; i++) {
                    float pr = ((timeSec * 0.6f + i * 0.33f) % 1f);
                    lp.setColor((Math.round((1f - pr) * 220) << 24) | (acc & 0x00FFFFFF));
                    c.drawCircle(cx, cy, pr * Math.min(r.width(), r.height()) * 0.48f, lp);
                }
                p.setColor(acc); c.drawCircle(cx, cy, 6, p);
                tp.setTextAlign(Paint.Align.CENTER); c.drawText(ttl, cx, r.bottom - (sub.isEmpty() ? 10 : 20), tp);
                if (!sub.isEmpty()) {
                    tp.setTextSize(10f); tp.setColor(0xBBBAE6FD); c.drawText(sub, cx, r.bottom - 7, tp);
                }
                break;
            }
            case "pillLeader":
                p.setColor(0xE60F172A); c.drawRoundRect(new RectF(r.left + 44, r.top + 8, r.right - 8, r.top + 48), 20, 20, p);
                c.drawRoundRect(new RectF(r.left + 44, r.top + 8, r.right - 8, r.top + 48), 20, 20, lp);
                c.drawLine(r.left + 8, r.bottom - 12, r.left + 44, r.top + 28, lp);
                p.setColor(acc); c.drawCircle(r.left + 8, r.bottom - 12, 6, p);
                tp.setTextAlign(Paint.Align.LEFT); c.drawText(ttl, r.left + 58, r.top + 33, tp);
                if (!sub.isEmpty()) {
                    tp.setTextSize(10.5f); tp.setColor(0xCC94A3B8); c.drawText(sub, r.left + 58, r.top + 64, tp);
                }
                break;
            case "numberedHeader":
                p.setColor(acc); c.drawRoundRect(new RectF(r.left + 6, r.centerY() - 18, r.left + 52, r.centerY() + 18), 6, 6, p);
                tp.setTextAlign(Paint.Align.CENTER); tp.setColor(0xFF090A0D); c.drawText("01", r.left + 29, r.centerY() + 5, tp);
                tp.setTextAlign(Paint.Align.LEFT); tp.setColor(Color.WHITE); tp.setTextSize(17f);
                c.drawText(ttl, r.left + 64, r.centerY() + (sub.isEmpty() ? 6 : 0), tp);
                if (!sub.isEmpty()) {
                    tp.setTextSize(10.5f); tp.setColor(0xCCBAE6FD); c.drawText(sub, r.left + 64, r.centerY() + 16, tp);
                }
                break;
            case "speechBubble":
                p.setColor(0xFFFDF2F8); c.drawRoundRect(new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 24), 22, 22, p);
                c.drawRoundRect(new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 24), 22, 22, lp);
                p.setColor(0xFFFDF2F8); c.drawCircle(r.left + 38, r.bottom - 12, 8, p);
                tp.setColor(0xFF1E293B); tp.setTextAlign(Paint.Align.CENTER);
                c.drawText(ttl, r.centerX(), r.centerY() - (sub.isEmpty() ? 4 : 10), tp);
                if (!sub.isEmpty()) {
                    tp.setTextSize(10.5f); tp.setColor(0xFF475569); c.drawText(sub, r.centerX(), r.centerY() + 10, tp);
                }
                break;
            case "markerBanner":
                p.setColor((acc & 0x00FFFFFF) | 0xDD000000);
                c.drawRoundRect(new RectF(r.left + 8, r.centerY() - 22, r.right - 8, r.centerY() + 22), 8, 8, p);
                tp.setColor(Color.WHITE); tp.setTextAlign(Paint.Align.CENTER); tp.setTextSize(17f);
                c.drawText(ttl, r.centerX(), r.centerY() + 6, tp);
                break;
            case "hudReticle":
            default: {
                float arm = 20f;
                c.drawLine(r.left + 8, r.top + 8, r.left + 8 + arm, r.top + 8, lp); c.drawLine(r.left + 8, r.top + 8, r.left + 8, r.top + 8 + arm, lp);
                c.drawLine(r.right - 8, r.top + 8, r.right - 8 - arm, r.top + 8, lp); c.drawLine(r.right - 8, r.top + 8, r.right - 8, r.top + 8 + arm, lp);
                c.drawLine(r.left + 8, r.bottom - 8, r.left + 8 + arm, r.bottom - 8, lp); c.drawLine(r.left + 8, r.bottom - 8, r.left + 8, r.bottom - 8 - arm, lp);
                c.drawLine(r.right - 8, r.bottom - 8, r.right - 8 - arm, r.bottom - 8, lp); c.drawLine(r.right - 8, r.bottom - 8, r.right - 8, r.bottom - 8 - arm, lp);
                tp.setTextAlign(Paint.Align.CENTER); c.drawText(ttl, r.centerX(), r.top + 28, tp);
                if (!sub.isEmpty()) {
                    tp.setTextSize(10.5f); tp.setColor(0xCCBAE6FD); c.drawText(sub, r.centerX(), r.bottom - 14, tp);
                }
                break;
            }
        }
    }

    // =========================================================================
    // 9. DATA WAVE / MARGIN / CALIPER CHART (4 KINDS)
    // =========================================================================
    public static void drawWaveChart(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        String kind = el.waveKind != null ? el.waveKind : "geneticWave";
        int acc = el.accentColor != 0 ? el.accentColor : 0xFF38BDF8;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeWidth(3f); lp.setColor(acc);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); tp.setTextSize(12f); tp.setColor(Color.WHITE);

        p.setColor(0xD80A111C); c.drawRoundRect(r, 10, 10, p);
        if ("geneticWave".equals(kind)) {
            Path wave = new Path();
            for (int i = 0; i <= 48; i++) {
                float u = i / 48f;
                float x = r.left + 12 + (r.width() - 24) * u;
                float y = r.centerY() + (float) (Math.sin(u * 14f + timeSec * 4.2f) * Math.sin(u * Math.PI) * r.height() * 0.34f);
                if (i == 0) wave.moveTo(x, y); else wave.lineTo(x, y);
            }
            c.drawPath(wave, lp);
        } else if ("marginBand".equals(kind)) {
            p.setColor((acc & 0x00FFFFFF) | 0x44000000);
            c.drawRect(r.left + 16, r.centerY() - 22, r.right - 16, r.centerY() + 22, p);
            lp.setStrokeWidth(2f);
            for (float x = r.left + 20; x < r.right - 16; x += 14) c.drawLine(x, r.centerY() - 22, x - 12, r.centerY() + 22, lp);
            c.drawLine(r.left + 16, r.centerY(), r.right - 16, r.centerY(), lp);
        } else if ("caliperBar".equals(kind)) {
            float slide = 0.25f + 0.5f * (float) (0.5 + 0.5 * Math.sin(timeSec * 1.4f));
            float sx = r.left + 18 + (r.width() - 36) * slide;
            c.drawLine(r.left + 18, r.centerY(), r.right - 18, r.centerY(), lp);
            c.drawLine(r.left + 18, r.centerY() - 22, r.left + 18, r.centerY() + 22, lp);
            c.drawLine(sx, r.centerY() - 26, sx, r.centerY() + 26, lp);
        } else {
            p.setColor((acc & 0x00FFFFFF) | 0x35000000);
            c.drawRoundRect(new RectF(r.left + 26, r.top + 16, r.right - 26, r.bottom - 16), 8, 8, p);
            tp.setTextSize(34f); tp.setColor(acc); tp.setTextAlign(Paint.Align.CENTER);
            c.drawText("{", r.left + 14, r.centerY() + 12, tp);
            c.drawText("}", r.right - 14, r.centerY() + 12, tp);
        }
        tp.setTextSize(12f); tp.setColor(Color.WHITE); tp.setTextAlign(Paint.Align.LEFT);
        c.drawText(el.title, r.left + 14, r.top + 22, tp);
    }

    // =========================================================================
    // 10. JOURNAL / HOLOGRAM / TABLET CARD (3 KINDS)
    // =========================================================================
    public static void drawJournalCard(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        String kind = el.journalKind != null ? el.journalKind : "openJournal";
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        if ("hologramPaper".equals(kind)) {
            p.setColor(0x660EA5E9); c.drawRoundRect(r, 8, 8, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f); p.setColor(0xFF38BDF8); c.drawRoundRect(r, 8, 8, p);
            float scanY = r.top + ((timeSec * 90f) % Math.max(1f, r.height()));
            p.setColor(0xCCEF4444); c.drawLine(r.left + 4, scanY, r.right - 4, scanY, p);
            tp.setColor(0xFFE0F2FE); tp.setTypeface(Typeface.MONOSPACE); tp.setTextSize(13f);
            c.drawText(el.title, r.left + 14, r.top + 28, tp);
        } else if ("tabletFrame".equals(kind)) {
            p.setColor(0xFF11131A); c.drawRoundRect(r, 18, 18, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f); p.setColor(0xFF334155); c.drawRoundRect(r, 18, 18, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF1E293B);
            c.drawRoundRect(new RectF(r.left + 12, r.top + 14, r.right - 12, r.bottom - 14), 10, 10, p);
            tp.setColor(Color.WHITE); tp.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)); tp.setTextSize(15f);
            c.drawText(el.title, r.left + 24, r.top + 42, tp);
        } else {
            // Open Academic Journal
            p.setColor(0xFFF6F1E4); c.drawRoundRect(r, 6, 6, p);
            p.setColor(0x28000000); c.drawRect(r.centerX() - 4, r.top + 4, r.centerX() + 4, r.bottom - 4, p);
            tp.setColor(0xFF1E293B); tp.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); tp.setTextSize(14f);
            c.drawText(el.title, r.left + 14, r.top + 28, tp);
            p.setColor(0x44475569);
            for (float y = r.top + 46; y < r.bottom - 18; y += 16) {
                c.drawRect(r.left + 14, y, r.centerX() - 12, y + 4, p);
                c.drawRect(r.centerX() + 12, y, r.right - 14, y + 4, p);
            }
        }
    }

    // =========================================================================
    // ALL 21 EDITORIAL MARKER SHAPES + MARKER BEND + MOVING FELT-TIP PEN NIB
    // =========================================================================
    public static void drawEditorialMarker(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        drawEditorialMarker(c, r, el, timeSec, false);
    }

    public static void drawEditorialMarker(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        float dur = Math.max(0.2f, el.animDur > 0.05f ? el.animDur * 1.4f : 0.65f);
        float prog = Math.max(0.02f, Math.min(1f, (timeSec - el.startSec) / dur));
        int col = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;
        String sh = el.markerShape != null ? el.markerShape : "circle";
        float lw = Math.max(3f, el.markerWidth > 0.5f ? el.markerWidth : 6.5f);

        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND); lp.setStrokeJoin(Paint.Join.ROUND);
        lp.setStrokeWidth(lw); lp.setColor(col);

        float tipX = r.left + r.width() * prog;
        float tipY = r.centerY();
        boolean hasTip = true;

        switch (sh) {
            case "highlighter": {
                Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
                hp.setColor((col & 0x00FFFFFF) | 0xA8000000);
                float curW = Math.max(4f, r.width() * prog);
                float barH = Math.max(18f, r.height() * 0.78f);
                Path bar = new Path();
                bar.moveTo(r.left + 4f, r.centerY() - barH * 0.46f);
                bar.lineTo(r.left + curW, r.centerY() - barH * 0.52f);
                bar.lineTo(r.left + curW - 5f, r.centerY() + barH * 0.48f);
                bar.lineTo(r.left - 2f, r.centerY() + barH * 0.52f);
                bar.close();
                c.drawPath(bar, hp);
                tipX = r.left + curW; tipY = r.centerY();
                break;
            }
            case "checkmark":
            case "checkCircle": {
                if ("checkCircle".equals(sh)) {
                    float cp = Math.min(1f, prog * 1.4f);
                    c.drawArc(r, -125f, 375f * cp, false, lp);
                }
                float kp = "checkCircle".equals(sh) ? Math.max(0f, (prog - 0.25f) / 0.75f) : prog;
                float x0 = r.left + r.width() * 0.24f, y0 = r.centerY();
                float x1 = r.left + r.width() * 0.44f, y1 = r.bottom - r.height() * 0.26f;
                float x2 = r.right - r.width() * 0.22f, y2 = r.top + r.height() * 0.28f;
                if (kp > 0f) {
                    float p1 = Math.min(1f, kp * 2.3f);
                    float p2 = Math.max(0f, (kp - 0.43f) / 0.57f);
                    Path ck = new Path();
                    ck.moveTo(x0, y0);
                    float mx = x0 + (x1 - x0) * p1, my = y0 + (y1 - y0) * p1;
                    ck.lineTo(mx, my);
                    tipX = mx; tipY = my;
                    if (p2 > 0f) {
                        float ex = x1 + (x2 - x1) * p2, ey = y1 + (y2 - y1) * p2;
                        ck.lineTo(ex, ey);
                        tipX = ex; tipY = ey;
                    }
                    c.drawPath(ck, lp);
                } else {
                    tipX = x0; tipY = y0;
                }
                break;
            }
            case "underline": {
                float sx = r.left + 8f, sy = r.centerY() + 2f;
                float ex = r.right - 8f, ey = r.centerY() - 2f;
                float cy = r.centerY() + r.height() * 0.5f * el.markerBend;
                float[] tip = drawQuadStrokeProgress(c, sx, sy, r.centerX(), cy, ex, ey, prog, lp);
                tipX = tip[0]; tipY = tip[1];
                break;
            }
            case "doubleUnderline": {
                float p1 = Math.min(1f, prog * 1.55f);
                float p2 = Math.max(0f, Math.min(1f, (prog - 0.35f) / 0.65f));
                float x1 = r.left + 8f + (r.width() - 16f) * p1;
                c.drawLine(r.left + 8f, r.centerY() - 6f, x1, r.centerY() - 8f, lp);
                tipX = x1; tipY = r.centerY() - 8f;
                if (p2 > 0f) {
                    float x2 = r.left + 12f + (r.width() - 20f) * p2;
                    c.drawLine(r.left + 12f, r.centerY() + 7f, x2, r.centerY() + 5f, lp);
                    tipX = x2; tipY = r.centerY() + 5f;
                }
                break;
            }
            case "zigzagUnderline": {
                Path z = new Path();
                int steps = Math.max(2, Math.round(14 * prog));
                for (int i = 0; i <= steps; i++) {
                    float x = r.left + 8 + (r.width() - 16) * (i / 14f);
                    float y = r.centerY() + ((i % 2 == 0) ? -9 : 9);
                    if (i == 0) z.moveTo(x, y); else z.lineTo(x, y);
                    tipX = x; tipY = y;
                }
                c.drawPath(z, lp);
                break;
            }
            case "cross": {
                float p1 = Math.min(1f, prog * 2f);
                float ex1 = r.left + 12 + (r.width() - 24) * p1, ey1 = r.top + 12 + (r.height() - 24) * p1;
                c.drawLine(r.left + 12, r.top + 12, ex1, ey1, lp);
                tipX = ex1; tipY = ey1;
                if (prog > 0.5f) {
                    float p2 = (prog - 0.5f) * 2f;
                    float ex2 = r.right - 12 - (r.width() - 24) * p2, ey2 = r.top + 12 + (r.height() - 24) * p2;
                    c.drawLine(r.right - 12, r.top + 12, ex2, ey2, lp);
                    tipX = ex2; tipY = ey2;
                }
                break;
            }
            case "arrow":
            case "doubleHeadArrow": {
                float sx = r.left + 8f, sy = r.centerY();
                float ex = r.right - 8f, ey = r.centerY();
                float cy = r.centerY() + r.height() * 0.5f * el.markerBend * 1.35f;
                float[] tip = drawQuadStrokeProgress(c, sx, sy, r.centerX(), cy, ex, ey, prog, lp);
                tipX = tip[0]; tipY = tip[1];
                if (prog > 0.65f) {
                    drawInkArrowHead(c, tip[0], tip[1], tip[2], tip[3], lw, lp);
                }
                if ("doubleHeadArrow".equals(sh) && prog > 0.3f) {
                    drawInkArrowHead(c, sx, sy, r.centerX(), cy, lw, lp);
                }
                break;
            }
            case "curvedArrow": {
                float bend = -0.85f + el.markerBend;
                float sx = r.left + r.width() * 0.06f, sy = r.centerY() + r.height() * 0.14f;
                float ex = r.right - r.width() * 0.06f, ey = r.centerY() + r.height() * 0.05f;
                float cx = r.centerX(), cy = r.centerY() + r.height() * 0.5f * bend * 1.45f;
                float[] tip = drawQuadStrokeProgress(c, sx, sy, cx, cy, ex, ey, prog, lp);
                tipX = tip[0]; tipY = tip[1];
                if (prog > 0.62f) {
                    drawInkArrowHead(c, tip[0], tip[1], tip[2], tip[3], lw, lp);
                }
                break;
            }
            case "dryBrushArrow": {
                float bend = -0.55f + el.markerBend;
                float sx = r.left + r.width() * 0.05f, sy = r.centerY() + r.height() * 0.14f;
                float ex = r.right - r.width() * 0.06f, ey = r.centerY() + r.height() * 0.03f;
                float cx = r.centerX(), cy = r.centerY() + r.height() * 0.5f * bend * 1.4f;
                lp.setStrokeWidth(Math.max(7f, lw * 1.35f));
                float[] tip = drawQuadStrokeProgress(c, sx, sy, cx, cy, ex, ey, prog, lp);
                tipX = tip[0]; tipY = tip[1];
                Paint br = new Paint(lp);
                br.setStrokeWidth(Math.max(2f, lw * 0.42f));
                br.setColor((120 << 24) | (col & 0x00FFFFFF));
                drawQuadStrokeProgress(c, sx, sy - 2.6f, cx, cy - 2.6f, ex, ey - 2.6f, prog, br);
                drawQuadStrokeProgress(c, sx, sy + 2.6f, cx, cy + 2.6f, ex, ey + 2.6f, prog, br);
                if (prog > 0.62f) {
                    lp.setStrokeWidth(Math.max(5.5f, lw * 1.15f));
                    drawInkArrowHead(c, tip[0], tip[1], tip[2], tip[3], lw * 1.2f, lp);
                }
                break;
            }
            case "blockArrow": {
                float hw = r.width() * 0.5f, hh = r.height() * 0.5f;
                c.save();
                c.translate(r.centerX(), r.centerY());
                c.scale(Math.max(0.05f, prog), 1f);
                Path ba = new Path();
                ba.moveTo(-hw * 0.9f, -hh * 0.32f);
                ba.lineTo(hw * 0.18f, -hh * 0.32f);
                ba.lineTo(hw * 0.18f, -hh * 0.78f);
                ba.lineTo(hw * 0.92f, 0f);
                ba.lineTo(hw * 0.18f, hh * 0.78f);
                ba.lineTo(hw * 0.18f, hh * 0.32f);
                ba.lineTo(-hw * 0.9f, hh * 0.32f);
                ba.close();
                Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                fp.setColor(0xFFFAF8F3);
                c.drawPath(ba, fp);
                lp.setStrokeWidth(Math.max(2.6f, lw * 0.6f));
                c.drawPath(ba, lp);
                Paint hatch = new Paint(lp);
                hatch.setStrokeWidth(1.4f);
                hatch.setColor((115 << 24) | (col & 0x00FFFFFF));
                for (float hx = -hw * 0.72f; hx < hw * 0.12f; hx += 12f) {
                    c.drawLine(hx, hh * 0.3f, hx + 7f, hh * 0.02f, hatch);
                }
                c.restore();
                tipX = r.centerX() + hw * 0.92f * prog; tipY = r.centerY();
                break;
            }
            case "topBracket":
            case "bottomBracket": {
                float flip = "bottomBracket".equals(sh) ? -1f : 1f;
                float hh = r.height() * 0.5f, hw = r.width() * 0.5f;
                float barY = r.centerY() + flip * (-hh * 0.15f);
                float tipBy = r.centerY() + flip * (hh * 0.78f);
                float stemY = r.centerY() + flip * (-hh * 0.85f);
                float halfSpan = (hw - 8f) * prog;
                c.drawLine(r.centerX(), stemY, r.centerX(), barY, lp);
                c.drawLine(r.centerX() - halfSpan, barY, r.centerX() + halfSpan, barY, lp);
                c.drawLine(r.centerX() - halfSpan, barY, r.centerX() - halfSpan, tipBy, lp);
                c.drawLine(r.centerX() + halfSpan, barY, r.centerX() + halfSpan, tipBy, lp);
                tipX = r.centerX() + halfSpan; tipY = tipBy;
                break;
            }
            case "sideBrackets": {
                float lip = Math.min(28f, r.width() * 0.14f);
                float curH = (r.height() * 0.46f) * prog;
                c.drawLine(r.left + lip, r.centerY() - curH, r.left + 6, r.centerY() - curH, lp);
                c.drawLine(r.left + 6, r.centerY() - curH, r.left + 6, r.centerY() + curH, lp);
                c.drawLine(r.left + 6, r.centerY() + curH, r.left + lip, r.centerY() + curH, lp);
                c.drawLine(r.right - lip, r.centerY() - curH, r.right - 6, r.centerY() - curH, lp);
                c.drawLine(r.right - 6, r.centerY() - curH, r.right - 6, r.centerY() + curH, lp);
                c.drawLine(r.right - 6, r.centerY() + curH, r.right - lip, r.centerY() + curH, lp);
                tipX = r.right - lip; tipY = r.centerY() + curH;
                break;
            }
            case "curlyBrace": {
                float hh = r.height() * 0.5f, hw = r.width() * 0.5f;
                float barY = r.centerY() - hh * 0.15f;
                float tipBy = r.centerY() + hh * 0.78f;
                float stemY = r.centerY() - hh * 0.85f;
                float halfSpan = (hw - 8f) * prog;
                float mid = Math.min(24f, halfSpan * 0.18f);
                Path cb = new Path();
                cb.moveTo(r.centerX() - halfSpan, tipBy);
                cb.quadTo(r.centerX() - halfSpan, barY, r.centerX() - halfSpan * 0.82f, barY);
                cb.lineTo(r.centerX() - mid, barY);
                cb.quadTo(r.centerX(), barY, r.centerX(), stemY);
                cb.quadTo(r.centerX(), barY, r.centerX() + mid, barY);
                cb.lineTo(r.centerX() + halfSpan * 0.82f, barY);
                cb.quadTo(r.centerX() + halfSpan, barY, r.centerX() + halfSpan, tipBy);
                c.drawPath(cb, lp);
                tipX = r.centerX() + halfSpan; tipY = tipBy;
                break;
            }
            case "sideCurlyBraces": {
                float bh = (r.height() * 0.46f) * prog;
                float cy = r.centerY();
                for (int side = -1; side <= 1; side += 2) {
                    float x = (side < 0) ? (r.left + 22f) : (r.right - 22f);
                    Path sb = new Path();
                    sb.moveTo(x - side * 14f, cy - bh);
                    sb.quadTo(x, cy - bh, x, cy - bh * 0.78f);
                    sb.lineTo(x, cy - Math.min(18f, bh * 0.35f));
                    sb.quadTo(x, cy, x + side * 18f, cy);
                    sb.quadTo(x, cy, x, cy + Math.min(18f, bh * 0.35f));
                    sb.lineTo(x, cy + bh * 0.78f);
                    sb.quadTo(x, cy + bh, x - side * 14f, cy + bh);
                    c.drawPath(sb, lp);
                }
                tipX = r.right - 8f; tipY = cy + bh;
                break;
            }
            case "lightningSpike": {
                float[][] pts = {
                        {r.left + r.width() * 0.08f, r.centerY() + r.height() * 0.25f},
                        {r.left + r.width() * 0.32f, r.top + r.height() * 0.12f},
                        {r.centerX(), r.centerY() + r.height() * 0.18f},
                        {r.left + r.width() * 0.68f, r.top + r.height() * 0.20f},
                        {r.right - r.width() * 0.08f, r.centerY() + r.height() * 0.24f}
                };
                int segs = pts.length - 1;
                float drawSeg = segs * prog;
                Path lt = new Path();
                lt.moveTo(pts[0][0], pts[0][1]);
                tipX = pts[0][0]; tipY = pts[0][1];
                for (int i = 0; i < segs; i++) {
                    float sp = Math.max(0f, Math.min(1f, drawSeg - i));
                    if (sp <= 0f) break;
                    tipX = pts[i][0] + (pts[i + 1][0] - pts[i][0]) * sp;
                    tipY = pts[i][1] + (pts[i + 1][1] - pts[i][1]) * sp;
                    lt.lineTo(tipX, tipY);
                }
                c.drawPath(lt, lp);
                break;
            }
            case "splitForkArrow": {
                float ax = r.centerX(), ay = r.top + r.height() * 0.08f;
                float[][] targets = {{r.left + r.width() * 0.08f, r.bottom - r.height() * 0.14f},
                        {r.right - r.width() * 0.08f, r.bottom - r.height() * 0.14f}};
                for (float[] tgt : targets) {
                    float cx = r.centerX() + (tgt[0] - r.centerX()) * 0.18f;
                    float cy = r.centerY() + r.height() * 0.18f;
                    float[] tip = drawQuadStrokeProgress(c, ax, ay, cx, cy, tgt[0], tgt[1], prog, lp);
                    if (prog > 0.72f) drawInkArrowHead(c, tip[0], tip[1], tip[2], tip[3], lw * 0.85f, lp);
                    tipX = tip[0]; tipY = tip[1];
                }
                break;
            }
            case "comboHighlightInk": {
                float curW = Math.max(4f, r.width() * prog);
                float bh = Math.max(18f, r.height() * 0.72f);
                Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
                hp.setColor((col & 0x00FFFFFF) | 0xC6000000);
                Path bar = new Path();
                bar.moveTo(r.left + 4f, r.centerY() - bh * 0.44f);
                bar.lineTo(r.left + curW, r.centerY() - bh * 0.52f);
                bar.lineTo(r.left + curW - 5f, r.centerY() + bh * 0.48f);
                bar.lineTo(r.left - 2f, r.centerY() + bh * 0.52f);
                bar.close();
                c.drawPath(bar, hp);
                Paint inkP = new Paint(lp);
                inkP.setColor(0xF0111827);
                inkP.setStrokeWidth(Math.max(3.8f, lw * 0.85f));
                drawQuadStrokeProgress(c, r.left + 8f, r.centerY() + 2f, r.centerX(), r.centerY() - 4f,
                        r.right - 6f, r.centerY() - 1f, prog, inkP);
                tipX = r.left + curW; tipY = r.centerY();
                break;
            }
            case "circle":
            default: {
                float sweep = 380f * prog;
                c.drawArc(r, -110f, sweep, false, lp);
                double endRad = Math.toRadians(-110f + sweep);
                tipX = r.centerX() + (float) Math.cos(endRad) * (r.width() * 0.5f);
                tipY = r.centerY() + (float) Math.sin(endRad) * (r.height() * 0.5f);
                break;
            }
        }

        if (el.markerPenTip && hasTip && (!isExport || (prog > 0.01f && prog < 0.99f))) {
            drawPenTip(c, tipX, tipY, col);
        }
    }

    /** Samples & draws a quadratic bezier up to progress p (0..1); returns {lastX, lastY, prevX, prevY}. */
    private static float[] drawQuadStrokeProgress(Canvas c, float sx, float sy, float cx, float cy,
                                                  float ex, float ey, float prog, Paint lp) {
        int steps = 28;
        int maxI = Math.max(1, Math.round(steps * prog));
        Path p = new Path();
        float lx = sx, ly = sy, px = sx, py = sy;
        for (int i = 0; i <= maxI; i++) {
            float u = i / (float) steps, m = 1f - u;
            float x = m * m * sx + 2f * m * u * cx + u * u * ex;
            float y = m * m * sy + 2f * m * u * cy + u * u * ey;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            if (i == maxI - 1) { px = x; py = y; }
            lx = x; ly = y;
        }
        c.drawPath(p, lp);
        return new float[]{lx, ly, px, py};
    }

    /** Realistic angled felt-tip marker/highlighter nib gliding at drawing tip (V7 HTML parity). */
    public static void drawPenTip(Canvas c, float tipX, float tipY, int color) {
        int nibCol = color != 0 ? color : 0xFFFACC15;
        c.save();
        c.translate(tipX, tipY);
        c.rotate(-24f);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Subtle drop shadow
        p.setColor(0x44000000);
        c.drawRoundRect(new RectF(44f, -12f, 166f, 20f), 6f, 6f, p);

        // Felt chisel nib
        p.setColor(nibCol);
        Path nib = new Path();
        nib.moveTo(0f, 0f); nib.lineTo(14f, -7f); nib.lineTo(18f, 5f); nib.lineTo(2f, 10f); nib.close();
        c.drawPath(nib, p);

        // Dark collar grip
        p.setColor(0xFF1F2937);
        Path collar = new Path();
        collar.moveTo(14f, -9f); collar.lineTo(42f, -14f); collar.lineTo(44f, 14f); collar.lineTo(16f, 11f); collar.close();
        c.drawPath(collar, p);

        // Shaded barrel
        int lighter = Color.rgb(Math.min(255, Color.red(nibCol) + 55), Math.min(255, Color.green(nibCol) + 55), Math.min(255, Color.blue(nibCol) + 55));
        int darker = Color.rgb(Math.max(0, Color.red(nibCol) - 55), Math.max(0, Color.green(nibCol) - 55), Math.max(0, Color.blue(nibCol) - 55));
        p.setShader(new LinearGradient(40f, -17f, 40f, 17f, new int[]{lighter, nibCol, darker}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(40f, -17f, 164f, 17f), 6f, 6f, p);
        p.setShader(null);

        // Specular plastic shine
        p.setColor(0x66FFFFFF);
        c.drawRect(48f, -12f, 154f, -7f, p);

        // Crisp barrel outline
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f);
        p.setColor(0x33000000);
        c.drawRoundRect(new RectF(40f, -17f, 164f, 17f), 6f, 6f, p);
        c.restore();
    }

    // =========================================================================
    // BOARD V5–V7 ATMOSPHERE: SUN WINDOW SHADOWS, SPEED LINES, WHITEBOARD FRAME
    // =========================================================================
    public static void drawSunWindowShadows(Canvas c, int w, int h, float strength, float angleDeg) {
        if (strength <= 0.02f) return;
        c.save();
        c.translate(w * 0.5f, h * 0.5f);
        c.rotate(angleDeg);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int warmA = Math.min(90, Math.round(strength * 75));
        int shadA = Math.min(115, Math.round(strength * 95));
        float span = Math.max(w, h) * 1.4f;
        p.setColor((warmA << 24) | 0xFFF3C4);
        for (int i = -3; i <= 3; i++) {
            float x = i * (span / 6.5f);
            c.drawRect(x, -span, x + span * 0.085f, span, p);
        }
        p.setColor(shadA << 24);
        c.drawRect(-span, -span, -span * 0.36f, span, p);
        c.drawRect(span * 0.36f, -span, span, span, p);
        c.restore();
    }

    public static void drawRadialSpeedLines(Canvas c, int w, int h, float strength, int color, float timeSec) {
        if (strength <= 0.02f) return;
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStrokeCap(Paint.Cap.ROUND);
        int a = Math.min(200, Math.round(strength * 185));
        lp.setColor((a << 24) | (color & 0x00FFFFFF));
        float cx = w * 0.5f, cy = h * 0.5f;
        float maxR = (float) Math.hypot(cx, cy);
        int count = 36;
        for (int i = 0; i < count; i++) {
            double ang = (i / (double) count) * Math.PI * 2.0 + Math.sin(timeSec * 8f + i) * 0.015;
            float rIn = maxR * (0.62f + ((i * 7) % 5) * 0.04f);
            lp.setStrokeWidth(1.5f + (i % 3) * 1.6f);
            c.drawLine(cx + (float) Math.cos(ang) * rIn, cy + (float) Math.sin(ang) * rIn,
                    cx + (float) Math.cos(ang) * maxR, cy + (float) Math.sin(ang) * maxR, lp);
        }
    }

    public static void drawWorldWhiteboardFrame(Canvas c, int w, int h) {
        float bz = Math.max(10f, Math.min(w, h) * 0.018f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(bz);
        p.setShader(new LinearGradient(0, 0, w, h, 0xFFD4D8E0, 0xFF7D8594, Shader.TileMode.CLAMP));
        c.drawRect(bz * 0.5f, bz * 0.5f, w - bz * 0.5f, h - bz * 0.5f, p);
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        // Bottom aluminum marker tray
        p.setColor(0xFF94A3B8);
        c.drawRoundRect(new RectF(w * 0.34f, h - bz * 1.45f, w * 0.66f, h - bz * 0.2f), 4, 4, p);
        p.setColor(0xFFE5383B); c.drawRoundRect(new RectF(w * 0.38f, h - bz * 1.35f, w * 0.45f, h - bz * 0.8f), 3, 3, p);
        p.setColor(0xFF2563EB); c.drawRoundRect(new RectF(w * 0.47f, h - bz * 1.35f, w * 0.54f, h - bz * 0.8f), 3, 3, p);
    }

    public static void drawTextDecoration(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        drawTextDecoration(c, r, el, timeSec, false);
    }

    public static void drawTextDecoration(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec, boolean isExport) {
        String deco = el.textDeco != null ? el.textDeco : "none";
        if ("none".equals(deco)) return;
        float prog = MotionEngine.ease("easeOutExpo", Math.min(1f, Math.max(0f, (timeSec - el.startSec) / 0.65f)));
        int col = el.textDecoColor != 0 ? el.textDecoColor : 0xFFFDE047;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if ("highlighter".equals(deco) || "comboHighlightInk".equals(deco)) {
            float curEnd = r.left + 8 + (r.width() - 16) * prog;
            p.setColor((col & 0x00FFFFFF) | 0x88000000);
            c.drawRoundRect(new RectF(r.left + 8, r.centerY() - 18, curEnd, r.centerY() + 18), 6, 6, p);
            if (el.markerPenTip && (!isExport || (prog > 0.02f && prog < 0.98f))) {
                drawPenTip(c, curEnd, r.centerY(), col);
            }
        }
        if ("brushUnderline".equals(deco) || "doubleBrush".equals(deco) || "comboHighlightInk".equals(deco)) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(col);
            float curEnd = r.left + 12 + (r.width() - 24) * prog;
            c.drawLine(r.left + 12, r.bottom - 10, curEnd, r.bottom - 12, p);
            if ("doubleBrush".equals(deco)) c.drawLine(r.left + 16, r.bottom - 3, r.left + 16 + (r.width() - 32) * prog, r.bottom - 5, p);
        }
        if ("brackets".equals(deco)) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4f); p.setColor(col);
            c.drawLine(r.left + 18, r.top + 6, r.left + 6, r.top + 6, p); c.drawLine(r.left + 6, r.top + 6, r.left + 6, r.bottom - 6, p); c.drawLine(r.left + 6, r.bottom - 6, r.left + 18, r.bottom - 6, p);
            c.drawLine(r.right - 18, r.top + 6, r.right - 6, r.top + 6, p); c.drawLine(r.right - 6, r.top + 6, r.right - 6, r.bottom - 6, p); c.drawLine(r.right - 6, r.bottom - 6, r.right - 18, r.bottom - 6, p);
        }
    }
}
