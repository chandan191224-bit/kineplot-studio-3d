package com.kineplot.studio.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.kineplot.studio.engine.MotionEngine;

import java.util.Locale;

/**
 * Alight Motion / CapCut Pro-Grade Native Android Control Panel Widgets (v7.3.0):
 * - Elevated grouped Property Section Cards (zero floating clutter)
 * - Clean Property Picker Rows with Bottom-Sheet Visual Grid Modal + Search
 * - Visual Bezier Easing Curve Picker (Alight Motion Graph style!)
 * - Precision Sliders with tap-to-reset monospace value pills
 * - Clean Animated Switch Rows & Circular Color Swatch Strips
 */
public final class ProUiWidgets {

    public interface OnPick { void onPicked(int index); }
    public interface OnIntChange { void onChanged(int value); }

    private ProUiWidgets() {}

    /** Grouped Dark Property Card (#11141C, 14dp radius, crisp hairline border) */
    public static LinearLayout makeSectionCard(Context ctx, String title, float dp) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = d(12, dp);
        card.setPadding(p, d(10, dp), p, d(10, dp));
        card.setBackground(KinePlotTheme.roundBg(0xFF11141C, 0x1AFFFFFF, 14, dp));

        if (title != null && !title.isEmpty()) {
            TextView hdr = new TextView(ctx);
            hdr.setText(title.toUpperCase(Locale.US));
            hdr.setTextColor(0xFF6B768B);
            hdr.setTextSize(9.5f);
            hdr.setTypeface(KinePlotTheme.mono(ctx));
            hdr.setLetterSpacing(0.10f);
            hdr.setPadding(0, 0, 0, d(8, dp));
            card.addView(hdr);
        }
        return card;
    }

    /** Alight Motion / CapCut Property Row -> Opens Clean 2-Column Visual Bottom-Sheet Picker */
    public static LinearLayout makePickerRow(Context ctx, String label, String[] options, int selectedIdx,
                                             float dp, OnPick cb) {
        final int[] cur = {Math.max(0, Math.min(options.length - 1, selectedIdx))};
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(d(10, dp), d(9, dp), d(10, dp), d(9, dp));
        row.setBackground(KinePlotTheme.rippleBg(0xFF171B26, 0x16FFFFFF, 10, dp));

        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextColor(0xFFCBD5E1);
        lbl.setTextSize(11.5f);
        lbl.setTypeface(KinePlotTheme.bodyBold(ctx));
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(lbl);

        TextView val = new TextView(ctx);
        val.setText(options[cur[0]]);
        val.setTextColor(KinePlotTheme.CYAN);
        val.setTextSize(11f);
        val.setTypeface(KinePlotTheme.bodyBold(ctx));
        val.setSingleLine(true);
        val.setEllipsize(TextUtils.TruncateAt.END);
        val.setPadding(d(8, dp), d(3, dp), d(8, dp), d(3, dp));
        val.setBackground(KinePlotTheme.roundBg(0x1C4CC2FF, 0x384CC2FF, 7, dp));
        row.addView(val);

        ImageView chev = new ImageView(ctx);
        chev.setImageDrawable(VectorIcons.create("chevron_down", 0xFF7B859A, dp));
        chev.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(d(16, dp), d(16, dp));
        clp.leftMargin = d(6, dp);
        row.addView(chev, clp);

        row.setOnClickListener(v -> showGridPickerDialog(ctx, label, options, cur[0], false, dp, idx -> {
            cur[0] = idx;
            val.setText(options[idx]);
            if (cb != null) cb.onPicked(idx);
        }));
        return row;
    }

    /** Alight Motion-Style Visual Bezier Curve Easing Picker Row */
    public static LinearLayout makeEasingPickerRow(Context ctx, String label, int selectedIdx, float dp, OnPick cb) {
        final int[] cur = {Math.max(0, Math.min(MotionEngine.EASING_LABELS.length - 1, selectedIdx))};
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(d(10, dp), d(9, dp), d(10, dp), d(9, dp));
        row.setBackground(KinePlotTheme.rippleBg(0xFF171B26, 0x16FFFFFF, 10, dp));

        TextView lbl = new TextView(ctx);
        lbl.setText(label); lbl.setTextColor(0xFFCBD5E1); lbl.setTextSize(11.5f); lbl.setTypeface(KinePlotTheme.bodyBold(ctx));
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(lbl);

        TextView val = new TextView(ctx);
        val.setText(MotionEngine.EASING_LABELS[cur[0]]);
        val.setTextColor(0xFFE9A84C); val.setTextSize(11f); val.setTypeface(KinePlotTheme.bodyBold(ctx));
        val.setPadding(d(8, dp), d(3, dp), d(8, dp), d(3, dp));
        val.setBackground(KinePlotTheme.roundBg(0x22E9A84C, 0x44E9A84C, 7, dp));
        row.addView(val);

        ImageView chev = new ImageView(ctx);
        chev.setImageDrawable(VectorIcons.create("chevron_down", 0xFF7B859A, dp));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(d(16, dp), d(16, dp));
        clp.leftMargin = d(6, dp);
        row.addView(chev, clp);

        row.setOnClickListener(v -> showGridPickerDialog(ctx, label + " Curve", MotionEngine.EASING_LABELS, cur[0], true, dp, idx -> {
            cur[0] = idx;
            val.setText(MotionEngine.EASING_LABELS[idx]);
            if (cb != null) cb.onPicked(idx);
        }));
        return row;
    }

    /** Clean Bottom-Sheet 2-Column Visual Grid Modal Picker (with search for 10+ items & Bezier graphs for easings!) */
    public static void showGridPickerDialog(Context ctx, String title, String[] options, int selectedIdx,
                                            boolean drawEasingGraphs, float dp, OnPick cb) {
        Dialog dlg = new Dialog(ctx, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        LinearLayout sheet = new LinearLayout(ctx);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(KinePlotTheme.roundBg(0xFF0E1017, 0x24FFFFFF, 22, dp));
        sheet.setPadding(d(16, dp), d(10, dp), d(16, dp), d(20, dp));

        // Grab handle
        LinearLayout gw = new LinearLayout(ctx); gw.setGravity(Gravity.CENTER); gw.setPadding(0, 0, 0, d(8, dp));
        View gp = new View(ctx); gp.setBackground(KinePlotTheme.roundBg(0x38FFFFFF, 0, 99, dp));
        gw.addView(gp, new LinearLayout.LayoutParams(d(36, dp), d(4, dp)));
        sheet.addView(gw);

        // Header
        LinearLayout hdr = new LinearLayout(ctx); hdr.setOrientation(LinearLayout.HORIZONTAL); hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(0, 0, 0, d(10, dp));
        TextView ttl = new TextView(ctx);
        ttl.setText(title); ttl.setTextColor(Color.WHITE); ttl.setTextSize(15f); ttl.setTypeface(KinePlotTheme.display(ctx));
        ttl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(ttl);

        ImageView cls = new ImageView(ctx);
        cls.setImageDrawable(VectorIcons.create("close", 0xFF9DA6B8, dp));
        cls.setPadding(d(7, dp), d(7, dp), d(7, dp), d(7, dp));
        cls.setBackground(KinePlotTheme.rippleBg(0xFF181C27, 0x18FFFFFF, 99, dp));
        cls.setOnClickListener(v -> dlg.dismiss());
        hdr.addView(cls, new LinearLayout.LayoutParams(d(30, dp), d(30, dp)));
        sheet.addView(hdr);

        EditText searchEt = null;
        if (options.length >= 10) {
            searchEt = new EditText(ctx);
            searchEt.setHint("Filter " + options.length + " presets...");
            searchEt.setTextColor(Color.WHITE); searchEt.setHintTextColor(0xFF6B768B); searchEt.setTextSize(12.5f);
            searchEt.setSingleLine(true); searchEt.setPadding(d(12, dp), d(8, dp), d(12, dp), d(8, dp));
            searchEt.setBackground(KinePlotTheme.roundBg(0xFF151924, 0x1EFFFFFF, 10, dp));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.bottomMargin = d(10, dp);
            sheet.addView(searchEt, slp);
        }

        ScrollView sv = new ScrollView(ctx);
        LinearLayout grid = new LinearLayout(ctx);
        grid.setOrientation(LinearLayout.VERTICAL);
        sv.addView(grid);
        sheet.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(300, dp)));

        final EditText fSearch = searchEt;
        Runnable populate = () -> {
            grid.removeAllViews();
            String q = fSearch != null ? fSearch.getText().toString().trim().toLowerCase(Locale.US) : "";
            java.util.List<Integer> idxs = new java.util.ArrayList<>();
            for (int i = 0; i < options.length; i++) {
                if (q.isEmpty() || options[i].toLowerCase(Locale.US).contains(q)) idxs.add(i);
            }
            for (int r = 0; r < idxs.size(); r += 2) {
                LinearLayout row = new LinearLayout(ctx); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 2; c++) {
                    if (r + c < idxs.size()) {
                        int idx = idxs.get(r + c);
                        boolean act = (idx == selectedIdx);
                        LinearLayout cell = new LinearLayout(ctx);
                        cell.setOrientation(LinearLayout.VERTICAL);
                        cell.setPadding(d(10, dp), d(9, dp), d(10, dp), d(9, dp));
                        cell.setBackground(KinePlotTheme.rippleBg(act ? 0x244CC2FF : 0xFF151924, act ? KinePlotTheme.CYAN : 0x18FFFFFF, 11, dp));

                        if (drawEasingGraphs && idx < MotionEngine.EASING_KEYS.length) {
                            View graph = makeEasingGraphView(ctx, MotionEngine.EASING_KEYS[idx], act ? KinePlotTheme.CYAN : 0xFFE9A84C, dp);
                            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(34, dp));
                            glp.bottomMargin = d(5, dp);
                            cell.addView(graph, glp);
                        }
                        TextView tv = new TextView(ctx);
                        tv.setText(options[idx]);
                        tv.setTextColor(act ? Color.WHITE : 0xFFCBD5E1);
                        tv.setTextSize(11.5f); tv.setTypeface(KinePlotTheme.bodyBold(ctx));
                        tv.setSingleLine(true); tv.setEllipsize(TextUtils.TruncateAt.END);
                        cell.addView(tv);

                        cell.setOnClickListener(v -> { dlg.dismiss(); if (cb != null) cb.onPicked(idx); });
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                        if (c == 0) lp.rightMargin = d(6, dp);
                        row.addView(cell, lp);
                    } else {
                        row.addView(new View(ctx), new LinearLayout.LayoutParams(0, 1, 1f));
                    }
                }
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = d(7, dp);
                grid.addView(row, rlp);
            }
        };
        if (searchEt != null) {
            searchEt.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { populate.run(); }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        populate.run();
        dlg.setContentView(sheet);
        dlg.show();
    }

    /** Real Mini Bezier Curve Graph View (Alight Motion Graph Editor style!) */
    private static View makeEasingGraphView(Context ctx, String easeKey, int color, float dp) {
        return new View(ctx) {
            private final Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                int w = getWidth(), h = getHeight();
                if (w <= 4 || h <= 4) return;
                gp.setColor(0x14FFFFFF); gp.setStrokeWidth(1f);
                canvas.drawLine(0, h * 0.5f, w, h * 0.5f, gp);
                canvas.drawLine(w * 0.5f, 0, w * 0.5f, h, gp);
                lp.setStyle(Paint.Style.STROKE); lp.setStrokeWidth(2.2f * dp);
                lp.setStrokeCap(Paint.Cap.ROUND); lp.setColor(color);
                Path path = new Path();
                float pad = 4f * dp;
                for (int i = 0; i <= 28; i++) {
                    float u = i / 28f;
                    float e = MotionEngine.ease(easeKey, u);
                    float x = pad + (w - pad * 2) * u;
                    float y = (h - pad) - (h - pad * 2) * Math.max(-0.15f, Math.min(1.15f, e));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                canvas.drawPath(path, lp);
            }
        };
    }

    /** Precision Slider with tap-to-reset monospace badge */
    public static LinearLayout makeProSliderRow(Context ctx, String label, int min, int max, int cur, int defVal,
                                                String unit, float dp, OnIntChange onChange, Runnable onStopSave) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, d(3, dp), 0, d(3, dp));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView lbl = new TextView(ctx);
        lbl.setText(label); lbl.setTextColor(0xFF9DA6B8); lbl.setTextSize(11f); lbl.setTypeface(KinePlotTheme.bodyBold(ctx));
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(lbl);

        TextView val = new TextView(ctx);
        val.setText(cur + unit); val.setTextColor(KinePlotTheme.CYAN); val.setTextSize(10.5f);
        val.setTypeface(KinePlotTheme.mono(ctx)); val.setPadding(d(7, dp), d(2, dp), d(7, dp), d(2, dp));
        val.setBackground(KinePlotTheme.roundBg(0x184CC2FF, 0x2E4CC2FF, 6, dp));
        top.addView(val);
        wrap.addView(top);

        SeekBar sb = KinePlotTheme.makeCyanSeekBar(ctx, max - min, Math.max(0, Math.min(max - min, cur - min)), dp);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                int v = min + p;
                val.setText(v + unit);
                if (fromUser && onChange != null) onChange.onChanged(v);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { if (onStopSave != null) onStopSave.run(); }
        });
        // Tap readout pill to snap cleanly back to default value!
        val.setOnClickListener(v -> {
            int p = Math.max(0, Math.min(max - min, defVal - min));
            sb.setProgress(p);
            val.setText(defVal + unit);
            if (onChange != null) onChange.onChanged(defVal);
            if (onStopSave != null) onStopSave.run();
        });
        wrap.addView(sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    /** Animated Switch Row (Alight Motion / iOS Studio style) */
    public static LinearLayout makeToggleRow(Context ctx, String title, String sub, boolean initial,
                                             int accentColor, float dp, KinePlotTheme.OnToggle cb) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(d(2, dp), d(6, dp), d(2, dp), d(6, dp));

        LinearLayout col = new LinearLayout(ctx); col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(ctx); t.setText(title); t.setTextColor(0xFFF5F6F8); t.setTextSize(12f); t.setTypeface(KinePlotTheme.bodyBold(ctx));
        col.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(ctx); s.setText(sub); s.setTextColor(0xFF6B768B); s.setTextSize(10f); s.setTypeface(KinePlotTheme.body(ctx));
            col.addView(s);
        }
        row.addView(col);
        row.addView(KinePlotTheme.makePillSwitch(ctx, initial, accentColor, dp, cb));
        return row;
    }

    /** Circular Color Swatch Strip with active white ring */
    public static LinearLayout makeColorPaletteRow(Context ctx, String label, int curColor, float dp, OnIntChange onPick) {
        LinearLayout wrap = new LinearLayout(ctx); wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, d(4, dp), 0, d(4, dp));
        if (label != null && !label.isEmpty()) {
            TextView l = new TextView(ctx); l.setText(label); l.setTextColor(0xFF9DA6B8); l.setTextSize(10.5f); l.setTypeface(KinePlotTheme.bodyBold(ctx));
            l.setPadding(0, 0, 0, d(6, dp));
            wrap.addView(l);
        }
        LinearLayout row = new LinearLayout(ctx); row.setOrientation(LinearLayout.HORIZONTAL);
        int[] cols = {0xFFE5383B, 0xFFF59E0B, 0xFFFDE047, 0xFF22C55E, 0xFF4CC2FF, 0xFF818CF8, 0xFFC084FC, 0xFFF472B6, 0xFFFFFFFF, 0xFF18181B};
        View[] dots = new View[cols.length];
        for (int i = 0; i < cols.length; i++) {
            final int col = cols[i];
            View dot = new View(ctx);
            boolean act = (col == curColor);
            dot.setBackground(KinePlotTheme.roundBg(col, act ? Color.WHITE : 0x33FFFFFF, 99, dp));
            dots[i] = dot;
            dot.setOnClickListener(v -> {
                for (int j = 0; j < dots.length; j++) dots[j].setBackground(KinePlotTheme.roundBg(cols[j], cols[j] == col ? Color.WHITE : 0x33FFFFFF, 99, dp));
                if (onPick != null) onPick.onChanged(col);
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(d(24, dp), d(24, dp));
            dlp.rightMargin = d(7, dp);
            row.addView(dot, dlp);
        }
        wrap.addView(row);
        return wrap;
    }

    /** Crisp 1dp hairline divider inside property cards */
    public static View makeDivider(Context ctx, float dp) {
        View v = new View(ctx);
        v.setBackgroundColor(0x14FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(1, dp));
        lp.topMargin = d(6, dp); lp.bottomMargin = d(6, dp);
        v.setLayoutParams(lp);
        return v;
    }

    private static int d(int v, float dp) { return Math.round(v * dp); }
}
