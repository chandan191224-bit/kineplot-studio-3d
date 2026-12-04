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
                c.drawText(String.valueOf(full.charAt(i)), cell.centerX(), cell.centerY() + tp.getTextSize() * 0.35f, tp);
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

        // Ticks & Milestone labels (comma-separated in el.body)
        int ticks = Math.max(3, Math.min(16, el.railTicks));
        String[] labels = (el.body != null && !el.body.trim().isEmpty())
                ? el.body.split("[,\\n]+") : new String[]{"1990", "2000", "2010", "2020", "TODAY"};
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
        p.setShader(new LinearGradient(0, glass.top, 0, glass.bottom, 0x55FEF08A, 0x05FEF08A, Shader.TileMode.CLAMP));
        c.drawPath(cone, p); p.setShader(null);

        // Phantom relic
        String ph = el.phantomKind != null ? el.phantomKind : "crown";
        if (!"none".equals(ph)) {
            int alpha = Math.round((0.55f + 0.35f * (float) Math.sin(timeSec * 2.2f)) * 255);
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
        c.drawText(el.title.isEmpty() ? "EXHIBIT #01 // MISSING" : el.title, r.centerX(), r.bottom - 16, tp);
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
            tp.setTextSize(18f); c.drawText(Math.round(el.infoVal) + "%", cx, cy + 8, tp);
        } else {
            lp.setColor(0x33FFFFFF); lp.setStrokeWidth(9f); c.drawCircle(cx, cy, rad, lp);
            lp.setColor(0xFF22C55E);
            c.drawArc(new RectF(cx - rad, cy - rad, cx + rad, cy + rad), -90, 360f * Math.max(0.05f, Math.min(1f, el.infoVal / 100f)), false, lp);
            tp.setTextSize(18f); c.drawText(Math.round(el.infoVal) + "%", cx, cy + 6, tp);
        }
        tp.setTextSize(12.5f); tp.setColor(0xFFE2E8F0);
        c.drawText(el.title, r.centerX(), r.bottom - 16, tp);
    }

    // =========================================================================
    // 6. FREEHAND ANIMATED SKETCH (5 BRUSH STYLES)
    // =========================================================================
    public static void drawSketch(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0.04f, Math.min(1f, (timeSec - el.startSec) / 0.9f));
        int col = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;
        String st = el.sketchStyle != null ? el.sketchStyle : "dryBrush";
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND); lp.setStrokeJoin(Paint.Join.ROUND);
        lp.setColor("highlighter".equals(st) ? ((col & 0x00FFFFFF) | 0x88000000) : col);
        lp.setStrokeWidth("highlighter".equals(st) ? 18f : ("dryBrush".equals(st) ? 7.5f : 5f));
        if ("dashed".equals(st)) lp.setPathEffect(new DashPathEffect(new float[]{12, 9}, 0));

        if (el.sketchPoints != null && el.sketchPoints.size() >= 4) {
            int totalPts = el.sketchPoints.size() / 2;
            int drawPts = Math.max(2, Math.round(totalPts * prog));
            Path path = new Path();
            path.moveTo(el.sketchPoints.get(0), el.sketchPoints.get(1));
            for (int i = 1; i < drawPts; i++) path.lineTo(el.sketchPoints.get(i * 2), el.sketchPoints.get(i * 2 + 1));
            c.drawPath(path, lp);
        } else {
            // Default expressive animated swoosh curve
            Path path = new Path();
            path.moveTo(r.left + 12, r.bottom - 18);
            path.cubicTo(r.left + r.width() * 0.35f, r.top + 8, r.left + r.width() * 0.65f, r.bottom - 8,
                    r.left + 12 + (r.width() - 24) * prog, r.top + 22);
            c.drawPath(path, lp);
        }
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
                tp.setTextAlign(Paint.Align.CENTER); c.drawText(el.title, cx, r.bottom - 10, tp);
                break;
            }
            case "pillLeader":
                p.setColor(0xE60F172A); c.drawRoundRect(new RectF(r.left + 44, r.top + 8, r.right - 8, r.top + 48), 20, 20, p);
                c.drawRoundRect(new RectF(r.left + 44, r.top + 8, r.right - 8, r.top + 48), 20, 20, lp);
                c.drawLine(r.left + 8, r.bottom - 12, r.left + 44, r.top + 28, lp);
                p.setColor(acc); c.drawCircle(r.left + 8, r.bottom - 12, 6, p);
                tp.setTextAlign(Paint.Align.LEFT); c.drawText(el.title, r.left + 58, r.top + 33, tp);
                break;
            case "numberedHeader":
                p.setColor(acc); c.drawRoundRect(new RectF(r.left + 6, r.centerY() - 18, r.left + 52, r.centerY() + 18), 6, 6, p);
                tp.setTextAlign(Paint.Align.CENTER); tp.setColor(0xFF090A0D); c.drawText("01", r.left + 29, r.centerY() + 5, tp);
                tp.setTextAlign(Paint.Align.LEFT); tp.setColor(Color.WHITE); tp.setTextSize(17f);
                c.drawText(el.title, r.left + 64, r.centerY() + 6, tp);
                break;
            case "speechBubble":
                p.setColor(0xFFFDF2F8); c.drawRoundRect(new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 24), 22, 22, p);
                c.drawRoundRect(new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 24), 22, 22, lp);
                p.setColor(0xFFFDF2F8); c.drawCircle(r.left + 38, r.bottom - 12, 8, p);
                tp.setColor(0xFF1E293B); tp.setTextAlign(Paint.Align.CENTER);
                c.drawText(el.title, r.centerX(), r.centerY() - 4, tp);
                break;
            case "markerBanner":
                p.setColor((acc & 0x00FFFFFF) | 0xDD000000);
                c.drawRoundRect(new RectF(r.left + 8, r.centerY() - 22, r.right - 8, r.centerY() + 22), 8, 8, p);
                tp.setColor(Color.WHITE); tp.setTextAlign(Paint.Align.CENTER); tp.setTextSize(17f);
                c.drawText(el.title, r.centerX(), r.centerY() + 6, tp);
                break;
            case "hudReticle":
            default: {
                float arm = 20f;
                c.drawLine(r.left + 8, r.top + 8, r.left + 8 + arm, r.top + 8, lp); c.drawLine(r.left + 8, r.top + 8, r.left + 8, r.top + 8 + arm, lp);
                c.drawLine(r.right - 8, r.top + 8, r.right - 8 - arm, r.top + 8, lp); c.drawLine(r.right - 8, r.top + 8, r.right - 8, r.top + 8 + arm, lp);
                c.drawLine(r.left + 8, r.bottom - 8, r.left + 8 + arm, r.bottom - 8, lp); c.drawLine(r.left + 8, r.bottom - 8, r.left + 8, r.bottom - 8 - arm, lp);
                c.drawLine(r.right - 8, r.bottom - 8, r.right - 8 - arm, r.bottom - 8, lp); c.drawLine(r.right - 8, r.bottom - 8, r.right - 8, r.bottom - 8 - arm, lp);
                tp.setTextAlign(Paint.Align.CENTER); c.drawText(el.title, r.centerX(), r.top + 28, tp);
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
    // ALL 21 EDITORIAL MARKER SHAPES + PEN TIP
    // =========================================================================
    public static void drawEditorialMarker(Canvas c, RectF r, ProjectModel.BoardElement el, float timeSec) {
        float prog = Math.max(0.02f, Math.min(1f, (timeSec - el.startSec) / 0.65f));
        int col = el.accentColor != 0 ? el.accentColor : 0xFFE5383B;
        String sh = el.markerShape != null ? el.markerShape : "circle";

        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        lp.setStyle(Paint.Style.STROKE); lp.setStrokeCap(Paint.Cap.ROUND); lp.setStrokeJoin(Paint.Join.ROUND);
        lp.setStrokeWidth(Math.max(4f, el.markerWidth)); lp.setColor(col);

        switch (sh) {
            case "highlighter": {
                Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
                hp.setColor((col & 0x00FFFFFF) | 0x99000000);
                c.drawRoundRect(new RectF(r.left, r.top, r.left + r.width() * prog, r.bottom), 6, 6, hp);
                break;
            }
            case "checkmark":
            case "checkCircle": {
                if ("checkCircle".equals(sh)) c.drawArc(r, -90, 360 * prog, false, lp);
                Path ck = new Path();
                ck.moveTo(r.left + r.width() * 0.24f, r.centerY());
                ck.lineTo(r.left + r.width() * 0.44f, r.bottom - r.height() * 0.26f);
                if (prog > 0.45f) ck.lineTo(r.right - r.width() * 0.22f, r.top + r.height() * 0.28f);
                c.drawPath(ck, lp);
                break;
            }
            case "underline":
                c.drawLine(r.left + 8, r.centerY(), r.left + 8 + (r.width() - 16) * prog, r.centerY() - 3 * prog, lp);
                break;
            case "doubleUnderline":
                c.drawLine(r.left + 8, r.centerY() - 6, r.left + 8 + (r.width() - 16) * prog, r.centerY() - 8, lp);
                c.drawLine(r.left + 8, r.centerY() + 7, r.left + 8 + (r.width() - 16) * prog, r.centerY() + 5, lp);
                break;
            case "zigzagUnderline": {
                Path z = new Path();
                int steps = Math.max(2, Math.round(14 * prog));
                for (int i = 0; i <= steps; i++) {
                    float x = r.left + 8 + (r.width() - 16) * (i / 14f);
                    float y = r.centerY() + ((i % 2 == 0) ? -9 : 9);
                    if (i == 0) z.moveTo(x, y); else z.lineTo(x, y);
                }
                c.drawPath(z, lp);
                break;
            }
            case "cross": {
                float p1 = Math.min(1f, prog * 2f);
                c.drawLine(r.left + 12, r.top + 12, r.left + 12 + (r.width() - 24) * p1, r.top + 12 + (r.height() - 24) * p1, lp);
                if (prog > 0.5f) {
                    float p2 = (prog - 0.5f) * 2f;
                    c.drawLine(r.right - 12, r.top + 12, r.right - 12 - (r.width() - 24) * p2, r.top + 12 + (r.height() - 24) * p2, lp);
                }
                break;
            }
            case "arrow":
            case "dryBrushArrow":
            case "blockArrow":
            case "doubleHeadArrow": {
                float xEnd = r.left + r.width() * prog;
                c.drawLine(r.left + 8, r.centerY(), xEnd, r.centerY(), lp);
                if (prog > 0.65f) {
                    Path hd = new Path(); hd.moveTo(xEnd - 22, r.centerY() - 16); hd.lineTo(xEnd, r.centerY()); hd.lineTo(xEnd - 22, r.centerY() + 16);
                    c.drawPath(hd, lp);
                }
                if ("doubleHeadArrow".equals(sh)) {
                    Path h0 = new Path(); h0.moveTo(r.left + 30, r.centerY() - 16); h0.lineTo(r.left + 8, r.centerY()); h0.lineTo(r.left + 30, r.centerY() + 16);
                    c.drawPath(h0, lp);
                }
                break;
            }
            case "curvedArrow": {
                Path q = new Path(); q.moveTo(r.left + 10, r.bottom - 14);
                q.quadTo(r.centerX(), r.top - 10, r.left + 10 + (r.width() - 20) * prog, r.centerY());
                c.drawPath(q, lp);
                break;
            }
            case "topBracket":
                c.drawLine(r.left + 10, r.bottom - 12, r.left + 10, r.top + 12, lp);
                c.drawLine(r.left + 10, r.top + 12, r.right - 10, r.top + 12, lp);
                c.drawLine(r.right - 10, r.top + 12, r.right - 10, r.bottom - 12, lp);
                break;
            case "bottomBracket":
                c.drawLine(r.left + 10, r.top + 12, r.left + 10, r.bottom - 12, lp);
                c.drawLine(r.left + 10, r.bottom - 12, r.right - 10, r.bottom - 12, lp);
                c.drawLine(r.right - 10, r.bottom - 12, r.right - 10, r.top + 12, lp);
                break;
            case "sideBrackets":
                c.drawLine(r.left + 22, r.top + 8, r.left + 8, r.top + 8, lp); c.drawLine(r.left + 8, r.top + 8, r.left + 8, r.bottom - 8, lp); c.drawLine(r.left + 8, r.bottom - 8, r.left + 22, r.bottom - 8, lp);
                c.drawLine(r.right - 22, r.top + 8, r.right - 8, r.top + 8, lp); c.drawLine(r.right - 8, r.top + 8, r.right - 8, r.bottom - 8, lp); c.drawLine(r.right - 8, r.bottom - 8, r.right - 22, r.bottom - 8, lp);
                break;
            case "curlyBrace":
            case "sideCurlyBraces": {
                Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(col); tp.setTextSize(r.height() * 0.85f); tp.setTextAlign(Paint.Align.CENTER);
                c.drawText("{", r.left + 18, r.centerY() + r.height() * 0.28f, tp);
                c.drawText("}", r.right - 18, r.centerY() + r.height() * 0.28f, tp);
                break;
            }
            case "lightningSpike": {
                Path lt = new Path(); lt.moveTo(r.left + 8, r.centerY());
                lt.lineTo(r.left + r.width() * 0.35f, r.top + 10);
                lt.lineTo(r.left + r.width() * 0.55f, r.bottom - 10);
                lt.lineTo(r.right - 8, r.centerY());
                c.drawPath(lt, lp);
                break;
            }
            case "splitForkArrow":
                c.drawLine(r.centerX(), r.top + 10, r.centerX(), r.centerY(), lp);
                c.drawLine(r.centerX(), r.centerY(), r.left + 20, r.bottom - 12, lp);
                c.drawLine(r.centerX(), r.centerY(), r.right - 20, r.bottom - 12, lp);
                break;
            case "comboHighlightInk": {
                Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG); hp.setColor(0x99FDE047);
                c.drawRoundRect(new RectF(r.left, r.centerY() - 14, r.left + r.width() * prog, r.centerY() + 14), 5, 5, hp);
                c.drawLine(r.left + 4, r.centerY() + 16, r.left + r.width() * prog, r.centerY() + 14, lp);
                break;
            }
            case "circle":
            default:
                c.drawArc(r, -110f, 380f * prog, false, lp);
                break;
        }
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
        String deco = el.textDeco != null ? el.textDeco : "none";
        if ("none".equals(deco)) return;
        float prog = MotionEngine.ease("easeOutExpo", Math.min(1f, Math.max(0f, (timeSec - el.startSec) / 0.65f)));
        int col = el.textDecoColor != 0 ? el.textDecoColor : 0xFFFDE047;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if ("highlighter".equals(deco) || "comboHighlightInk".equals(deco)) {
            p.setColor((col & 0x00FFFFFF) | 0x88000000);
            c.drawRoundRect(new RectF(r.left + 8, r.centerY() - 18, r.left + 8 + (r.width() - 16) * prog, r.centerY() + 18), 6, 6, p);
        }
        if ("brushUnderline".equals(deco) || "doubleBrush".equals(deco) || "comboHighlightInk".equals(deco)) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(col);
            c.drawLine(r.left + 12, r.bottom - 10, r.left + 12 + (r.width() - 24) * prog, r.bottom - 12, p);
            if ("doubleBrush".equals(deco)) c.drawLine(r.left + 16, r.bottom - 3, r.left + 16 + (r.width() - 32) * prog, r.bottom - 5, p);
        }
        if ("brackets".equals(deco)) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4f); p.setColor(col);
            c.drawLine(r.left + 18, r.top + 6, r.left + 6, r.top + 6, p); c.drawLine(r.left + 6, r.top + 6, r.left + 6, r.bottom - 6, p); c.drawLine(r.left + 6, r.bottom - 6, r.left + 18, r.bottom - 6, p);
            c.drawLine(r.right - 18, r.top + 6, r.right - 6, r.top + 6, p); c.drawLine(r.right - 6, r.top + 6, r.right - 6, r.bottom - 6, p); c.drawLine(r.right - 6, r.bottom - 6, r.right - 18, r.bottom - 6, p);
        }
    }
}
