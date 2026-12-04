package com.kineplot.studio.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * KinePlot Quiet Luxury Editorial Design System (v7.0 — 1:1 match to Stitch DESIGN.md).
 * Provides bundled Plus Jakarta Sans / Inter / JetBrains Mono typefaces, Dark & Light palettes,
 * Cyan filled-track NLE SeekBars, animated Pill Toggle Switches, and Segmented Controls.
 */
public final class KinePlotTheme {

    // Semantic accents (shared across Dark & Light)
    public static final int CRIMSON      = 0xFFE5383B;
    public static final int CRIMSON_HI   = 0xFFF24C4F;
    public static final int CRIMSON_SOFT = 0x26E5383B;
    public static final int CYAN         = 0xFF4CC2FF;
    public static final int CYAN_SOFT    = 0x264CC2FF;
    public static final int AMBER        = 0xFFE9A84C;
    public static final int AMBER_SOFT   = 0x26E9A84C;
    public static final int EMERALD      = 0xFF22C55E;
    public static final int EMERALD_SOFT = 0x2422C55E;
    public static final int VIOLET       = 0xFFA855F7;

    // Palette instance for Dark or Light Hub mode
    public static final class Palette {
        public final boolean light;
        public final int bg0, surf1, surf2, surf3, dockBg;
        public final int border, borderHi;
        public final int txt0, txt1, txt2;
        public final int accent, invertBg, invertFg;

        public Palette(boolean light) {
            this.light = light;
            if (light) {
                bg0      = 0xFFF4F4F6;
                surf1    = 0xFFFFFFFF;
                surf2    = 0xFFECEEF2;
                surf3    = 0xFFE2E5EC;
                dockBg   = 0xF0FFFFFF;
                border   = 0x180F1219;
                borderHi = 0x300F1219;
                txt0     = 0xFF0E1015;
                txt1     = 0xFF525B6B;
                txt2     = 0xFF858E9E;
                accent   = 0xFFD62828;
                invertBg = 0xFF0E1015;
                invertFg = 0xFFFFFFFF;
            } else {
                bg0      = 0xFF090A0D;
                surf1    = 0xFF111318;
                surf2    = 0xFF181B22;
                surf3    = 0xFF222630;
                dockBg   = 0xEB111318;
                border   = 0x16FFFFFF;
                borderHi = 0x2BFFFFFF;
                txt0     = 0xFFF5F6F8;
                txt1     = 0xFF969EAD;
                txt2     = 0xFF5D6575;
                accent   = 0xFFE5383B;
                invertBg = 0xFFF5F6F8;
                invertFg = 0xFF090A0D;
            }
        }
    }

    private static Typeface tfDisplayBold, tfBody, tfBodyBold, tfMono;

    public static void ensureFonts(Context ctx) {
        if (tfDisplayBold != null) return;
        try {
            tfDisplayBold = Typeface.create(Typeface.createFromAsset(ctx.getAssets(), "fonts/PlusJakartaSans-VF.ttf"), Typeface.BOLD);
        } catch (Exception e) { tfDisplayBold = Typeface.DEFAULT_BOLD; }
        try {
            tfBody = Typeface.createFromAsset(ctx.getAssets(), "fonts/Inter-VF.ttf");
            tfBodyBold = Typeface.create(tfBody, Typeface.BOLD);
        } catch (Exception e) { tfBody = Typeface.SANS_SERIF; tfBodyBold = Typeface.DEFAULT_BOLD; }
        try {
            tfMono = Typeface.create(Typeface.createFromAsset(ctx.getAssets(), "fonts/JetBrainsMono-VF.ttf"), Typeface.BOLD);
        } catch (Exception e) { tfMono = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); }
    }

    public static Typeface display(Context ctx) { ensureFonts(ctx); return tfDisplayBold; }
    public static Typeface body(Context ctx) { ensureFonts(ctx); return tfBody; }
    public static Typeface bodyBold(Context ctx) { ensureFonts(ctx); return tfBodyBold; }
    public static Typeface mono(Context ctx) { ensureFonts(ctx); return tfMono; }

    public static GradientDrawable roundBg(int fill, int stroke, float radiusDp, float dp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusDp * dp);
        if (stroke != 0) g.setStroke(Math.max(1, Math.round(dp)), stroke);
        return g;
    }

    public static GradientDrawable gradBg(int[] colors, GradientDrawable.Orientation dir, int stroke, float radiusDp, float dp) {
        GradientDrawable g = new GradientDrawable(dir, colors);
        g.setCornerRadius(radiusDp * dp);
        if (stroke != 0) g.setStroke(Math.max(1, Math.round(dp)), stroke);
        return g;
    }

    /** Native Android Material Ripple over rounded surface (gives instant tactile pro feel on every tap!) */
    public static android.graphics.drawable.Drawable rippleBg(int fill, int stroke, float radiusDp, float dp) {
        GradientDrawable content = roundBg(fill, stroke, radiusDp, dp);
        GradientDrawable mask = roundBg(Color.WHITE, 0, radiusDp, dp);
        int rippleCol = (fill == 0xFFF5F6F8 || fill == Color.WHITE) ? 0x26090A0D : 0x28FFFFFF;
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(rippleCol), content, mask);
    }

    public static android.graphics.drawable.Drawable rippleGradBg(int[] colors, GradientDrawable.Orientation dir, int stroke, float radiusDp, float dp) {
        GradientDrawable content = gradBg(colors, dir, stroke, radiusDp, dp);
        GradientDrawable mask = roundBg(Color.WHITE, 0, radiusDp, dp);
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x2AFFFFFF), content, mask);
    }

    /** Pro NLE Cyan Filled-Track SeekBar matching Stitch DESIGN.md */
    public static SeekBar makeCyanSeekBar(Context ctx, int max, int progress, float dp) {
        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max);
        sb.setProgress(progress);

        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0x22FFFFFF);
        trackBg.setCornerRadius(99 * dp);
        trackBg.setSize(-1, Math.round(5 * dp));

        GradientDrawable fill = new GradientDrawable();
        fill.setColor(CYAN);
        fill.setCornerRadius(99 * dp);
        fill.setSize(-1, Math.round(5 * dp));
        ClipDrawable progressClip = new ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL);

        LayerDrawable layers = new LayerDrawable(new android.graphics.drawable.Drawable[]{trackBg, progressClip});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        layers.setLayerHeight(0, Math.round(5 * dp));
        layers.setLayerHeight(1, Math.round(5 * dp));
        layers.setLayerGravity(0, Gravity.CENTER_VERTICAL);
        layers.setLayerGravity(1, Gravity.CENTER_VERTICAL);
        sb.setProgressDrawable(layers);

        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(Color.WHITE);
        thumb.setStroke(Math.round(2 * dp), 0xFF0B0D12);
        thumb.setSize(Math.round(16 * dp), Math.round(16 * dp));
        sb.setThumb(thumb);
        sb.setSplitTrack(false);
        sb.setPadding(Math.round(8 * dp), Math.round(4 * dp), Math.round(8 * dp), Math.round(4 * dp));
        return sb;
    }

    public interface OnToggle {
        void onChanged(boolean checked);
    }

    /** Animated Capsule Pill Switch (38x21dp, Crimson or Cyan active track + sliding white knob) */
    public static FrameLayout makePillSwitch(Context ctx, boolean initial, int activeColor, float dp, OnToggle cb) {
        final boolean[] state = {initial};
        int w = Math.round(38 * dp);
        int h = Math.round(21 * dp);
        int knobSz = Math.round(15 * dp);
        int pad = Math.round(3 * dp);

        FrameLayout track = new FrameLayout(ctx);
        track.setLayoutParams(new LinearLayout.LayoutParams(w, h));
        track.setBackground(roundBg(initial ? activeColor : 0x26FFFFFF, initial ? activeColor : 0x2EFFFFFF, 99, dp));

        View knob = new View(ctx);
        knob.setBackground(roundBg(Color.WHITE, 0, 99, dp));
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(knobSz, knobSz);
        klp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        klp.leftMargin = pad;
        knob.setLayoutParams(klp);
        knob.setTranslationX(initial ? (w - knobSz - pad * 2) : 0f);
        track.addView(knob);

        track.setOnClickListener(v -> {
            state[0] = !state[0];
            track.setBackground(roundBg(state[0] ? activeColor : 0x26FFFFFF, state[0] ? activeColor : 0x2EFFFFFF, 99, dp));
            knob.animate().translationX(state[0] ? (w - knobSz - pad * 2) : 0f).setDuration(170).start();
            if (cb != null) cb.onChanged(state[0]);
        });
        return track;
    }

    public interface OnSegmentSelected {
        void onSelect(int index, String label);
    }

    /** Segmented Control Pill Bar matching Stitch DESIGN.md */
    public static LinearLayout makeSegmentedBar(Context ctx, String[] options, int selectedIdx,
                                                boolean cyanHighlight, float dp, OnSegmentSelected cb) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(roundBg(0xFF0A0C10, 0x16FFFFFF, 10, dp));
        int p = Math.round(3 * dp);
        bar.setPadding(p, p, p, p);

        TextView[] btns = new TextView[options.length];
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            TextView tv = new TextView(ctx);
            tv.setText(options[i]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(10.5f);
            tv.setSingleLine(true);
            tv.setTypeface(bodyBold(ctx));
            tv.setPadding(Math.round(4 * dp), Math.round(6 * dp), Math.round(4 * dp), Math.round(6 * dp));
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            btns[i] = tv;
            bar.addView(tv);
        }

        Runnable refresh = new Runnable() {
            int cur = selectedIdx;
            @Override public void run() {
                for (int i = 0; i < btns.length; i++) {
                    boolean act = (i == cur);
                    if (act) {
                        btns[i].setTextColor(cyanHighlight ? 0xFFBAE6FD : Color.WHITE);
                        btns[i].setBackground(roundBg(cyanHighlight ? CYAN_SOFT : 0xFF1C212C,
                                cyanHighlight ? 0x734CC2FF : 0x22FFFFFF, 7, dp));
                    } else {
                        btns[i].setTextColor(0xFF9DA6B8);
                        btns[i].setBackground(null);
                    }
                }
            }
        };
        final int[] curHolder = {selectedIdx};
        Runnable applyState = () -> {
            for (int i = 0; i < btns.length; i++) {
                boolean act = (i == curHolder[0]);
                if (act) {
                    btns[i].setTextColor(cyanHighlight ? 0xFFBAE6FD : Color.WHITE);
                    btns[i].setBackground(roundBg(cyanHighlight ? CYAN_SOFT : 0xFF1C212C,
                            cyanHighlight ? 0x734CC2FF : 0x22FFFFFF, 7, dp));
                } else {
                    btns[i].setTextColor(0xFF9DA6B8);
                    btns[i].setBackground(null);
                }
            }
        };
        applyState.run();
        for (int i = 0; i < btns.length; i++) {
            final int idx = i;
            btns[i].setOnClickListener(v -> {
                curHolder[0] = idx;
                applyState.run();
                if (cb != null) cb.onSelect(idx, options[idx]);
            });
        }
        return bar;
    }

    /** Complete 37-surface catalog — 1:1 parity with Detective Board Studio PRO 3D V7 + KinePlot Web App! */
    public static final String[][] BOARD_SURFACES = {
            // Core Investigation & Studio (5)
            {"noir",           "Noir Slate",   "#262B35", "#11141A"},
            {"cork",           "Corkboard",    "#8E5B32", "#472914"},
            {"felt",           "Tac Felt",     "#1F3A2E", "#0E1D17"},
            {"parchment",      "Parchment",    "#D9C7A3", "#A48E67"},
            {"blueprint",      "Blueprint",    "#103A68", "#07162B"},
            // Detective Board V7 Editorial & Forensic Surfaces (6)
            {"whiteboardGrid", "Vox WB Grid",  "#FBF9F4", "#E5DFD2"},
            {"whiteboardMath", "Math Sketch",  "#F8FAFC", "#CBD5E1"},
            {"editorialPaper", "Paper Wall",   "#F4EFE3", "#DCD2BE"},
            {"notebookGrid",   "Notebook",     "#FAF8F2", "#93C5FD"},
            {"cleanWhiteboard","Clean WB",     "#FFFFFF", "#E2E8F0"},
            {"cyberLab",       "Forensic Lab", "#071426", "#030712"},
            // Birthday & Party Live Boards (11)
            {"birthday",       "Birthday",     "#9B1B5A", "#E85D2C"},
            {"bday_gold",      "Gold Gala",    "#4A3714", "#D9A436"},
            {"bday_pastel",    "Pastel",       "#E8C8F5", "#C7E4FF"},
            {"bday_neon",      "Neon Party",   "#D91B74", "#24115C"},
            {"bday_floral",    "Rose Gold",    "#B8425B", "#F2A8A8"},
            {"bday_fiesta",    "Fiesta Live",  "#7E22CE", "#F97316"},
            {"bday_sprinkles", "Sprinkles",    "#F43F5E", "#38BDF8"},
            {"bday_carnival",  "Carnival",     "#DC2626", "#1D4ED8"},
            {"bday_fireworks", "Fireworks",    "#1E293B", "#F59E0B"},
            {"bday_rainbow",   "Rainbow Pop",  "#A855F7", "#22C55E"},
            {"bday_disco",     "Disco Stars",  "#312E81", "#FDE047"},
            // Live Animated Cinema Boards (5)
            {"live_aurora",    "Aurora Live",  "#0E6E6E", "#19265C"},
            {"live_embers",    "Embers Live",  "#B8360D", "#220A07"},
            {"live_matrix",    "Matrix Rain",  "#052E16", "#22C55E"},
            {"live_cosmos",    "Deep Cosmos",  "#1E1B4B", "#020617"},
            {"live_ocean",     "Ocean Live",   "#0E4D64", "#041421"},
            // Explainer Paper & Board Surfaces (8)
            {"exp_whiteboard", "Whiteboard",   "#F8FAFC", "#E2E8F0"},
            {"exp_chalkboard", "Chalkboard",   "#20382C", "#0D1A14"},
            {"exp_paper",      "Cream Paper",  "#FBF7EE", "#E6DBC4"},
            {"exp_notebook",   "Ruled Note",   "#FAF8F2", "#BFDBFE"},
            {"exp_graph",      "Graph Paper",  "#F4F8FB", "#93C5FD"},
            {"exp_dotgrid",    "Dot Grid",     "#F6F5F0", "#CBD5E1"},
            {"exp_kraft",      "Kraft Paper",  "#B58B5B", "#7A5835"},
            {"exp_newsprint",  "Newsprint",    "#EFE8DC", "#CFC4AE"},
            // VFX / Alpha Compositing (2)
            {"chroma",         "Chroma Green", "#00B140", "#00802E"},
            {"transparent",    "Alpha PNG",    "#334155", "#1E293B"},
    };
}
