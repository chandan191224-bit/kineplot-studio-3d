package com.kineplot.studio.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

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
    public interface OnFloatChange { void onChanged(float value); }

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

    /**
     * Precision Slider with Manual Exact Numeric Entry on Tap (allows ANY exact value, even beyond slider bounds!)
     * and Long-Press to Reset to Default!
     */
    public static LinearLayout makeProSliderRow(Context ctx, String label, int min, int max, int cur, int defVal,
                                                String unit, float dp, OnIntChange onChange, Runnable onStopSave) {
        final int[] liveVal = {cur};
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
        val.setTypeface(KinePlotTheme.mono(ctx)); val.setPadding(d(8, dp), d(3, dp), d(8, dp), d(3, dp));
        val.setBackground(KinePlotTheme.rippleBg(0x1C4CC2FF, 0x444CC2FF, 6, dp));
        top.addView(val);
        wrap.addView(top);

        SeekBar sb = KinePlotTheme.makeCyanSeekBar(ctx, Math.max(1, max - min), Math.max(0, Math.min(Math.max(1, max - min), cur - min)), dp);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                if (!fromUser) return;
                int v = min + p;
                liveVal[0] = v;
                val.setText(v + unit);
                if (onChange != null) onChange.onChanged(v);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { if (onStopSave != null) onStopSave.run(); }
        });
        // Tap readout pill -> Open Manual Numeric Input Modal (type ANY exact number with live preview!)
        val.setOnClickListener(v -> showNumberInputDialog(ctx, label, liveVal[0], defVal, unit, false, dp,
                liveTyped -> {
                    int iv = Math.round(liveTyped);
                    liveVal[0] = iv;
                    int p = Math.max(0, Math.min(Math.max(1, max - min), iv - min));
                    sb.setProgress(p);
                    val.setText(iv + unit);
                    if (onChange != null) onChange.onChanged(iv);
                },
                typed -> {
                    int iv = Math.round(typed);
                    liveVal[0] = iv;
                    int p = Math.max(0, Math.min(Math.max(1, max - min), iv - min));
                    sb.setProgress(p);
                    val.setText(iv + unit);
                    if (onChange != null) onChange.onChanged(iv);
                    if (onStopSave != null) onStopSave.run();
                }));
        // Long-press pill -> Instant Reset to Default
        val.setOnLongClickListener(v -> {
            liveVal[0] = defVal;
            int p = Math.max(0, Math.min(Math.max(1, max - min), defVal - min));
            sb.setProgress(p);
            val.setText(defVal + unit);
            if (onChange != null) onChange.onChanged(defVal);
            if (onStopSave != null) onStopSave.run();
            Toast.makeText(ctx, label + " reset to " + defVal + unit, Toast.LENGTH_SHORT).show();
            return true;
        });
        wrap.addView(sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    /** Decimal-Precision Slider with Manual Exact Float Input Modal on Tap & Long-Press Reset */
    public static LinearLayout makeProFloatSliderRow(Context ctx, String label, float min, float max, float cur, float defVal,
                                                     float step, String unit, float dp, OnFloatChange onChange, Runnable onStopSave) {
        final float[] liveVal = {cur};
        int steps = Math.max(1, Math.round((max - min) / Math.max(0.001f, step)));
        int curPos = Math.max(0, Math.min(steps, Math.round((cur - min) / Math.max(0.001f, step))));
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
        val.setText(formatFloat(cur, unit)); val.setTextColor(KinePlotTheme.CYAN); val.setTextSize(10.5f);
        val.setTypeface(KinePlotTheme.mono(ctx)); val.setPadding(d(8, dp), d(3, dp), d(8, dp), d(3, dp));
        val.setBackground(KinePlotTheme.rippleBg(0x1C4CC2FF, 0x444CC2FF, 6, dp));
        top.addView(val);
        wrap.addView(top);

        SeekBar sb = KinePlotTheme.makeCyanSeekBar(ctx, steps, curPos, dp);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                if (!fromUser) return;
                float fv = min + p * step;
                liveVal[0] = fv;
                val.setText(formatFloat(fv, unit));
                if (onChange != null) onChange.onChanged(fv);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { if (onStopSave != null) onStopSave.run(); }
        });
        val.setOnClickListener(v -> showNumberInputDialog(ctx, label, liveVal[0], defVal, unit, true, dp,
                liveTyped -> {
                    liveVal[0] = liveTyped;
                    int p = Math.max(0, Math.min(steps, Math.round((liveTyped - min) / Math.max(0.001f, step))));
                    sb.setProgress(p);
                    val.setText(formatFloat(liveTyped, unit));
                    if (onChange != null) onChange.onChanged(liveTyped);
                },
                typed -> {
                    liveVal[0] = typed;
                    int p = Math.max(0, Math.min(steps, Math.round((typed - min) / Math.max(0.001f, step))));
                    sb.setProgress(p);
                    val.setText(formatFloat(typed, unit));
                    if (onChange != null) onChange.onChanged(typed);
                    if (onStopSave != null) onStopSave.run();
                }));
        val.setOnLongClickListener(v -> {
            liveVal[0] = defVal;
            int p = Math.max(0, Math.min(steps, Math.round((defVal - min) / Math.max(0.001f, step))));
            sb.setProgress(p);
            val.setText(formatFloat(defVal, unit));
            if (onChange != null) onChange.onChanged(defVal);
            if (onStopSave != null) onStopSave.run();
            return true;
        });
        wrap.addView(sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    /** True Logarithmic Infinite-Zoom Slider (smooth across orders of magnitude, e.g. 0.001x to 10,000x!) + Manual Input */
    public static LinearLayout makeLogZoomSliderRow(Context ctx, String label, float minZ, float maxZ, float curZ,
                                                    float dp, OnFloatChange onChange, Runnable onStopSave) {
        final float[] liveZ = {Math.max(0.0005f, curZ)};
        final double logMin = Math.log(Math.max(0.0005f, minZ));
        final double logMax = Math.log(Math.max(minZ * 2f, maxZ));
        final int steps = 1000;
        int initPos = (int) Math.round(Math.max(0.0, Math.min(1.0, (Math.log(liveZ[0]) - logMin) / Math.max(0.001, logMax - logMin))) * steps);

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
        val.setText(formatZoom(liveZ[0])); val.setTextColor(KinePlotTheme.CYAN); val.setTextSize(10.5f);
        val.setTypeface(KinePlotTheme.mono(ctx)); val.setPadding(d(8, dp), d(3, dp), d(8, dp), d(3, dp));
        val.setBackground(KinePlotTheme.rippleBg(0x1C4CC2FF, 0x444CC2FF, 6, dp));
        top.addView(val);
        wrap.addView(top);

        SeekBar sb = KinePlotTheme.makeCyanSeekBar(ctx, steps, initPos, dp);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                if (!fromUser) return;
                float z = (float) Math.exp(logMin + (logMax - logMin) * (p / (double) steps));
                liveZ[0] = z;
                val.setText(formatZoom(z));
                if (onChange != null) onChange.onChanged(z);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { if (onStopSave != null) onStopSave.run(); }
        });
        val.setOnClickListener(v -> showNumberInputDialog(ctx, "Exact Zoom Multiplier (0.001 to 50000)", liveZ[0], 1.0f, "×", true, dp,
                liveTyped -> {
                    float z = Math.max(0.0005f, Math.min(100000f, liveTyped));
                    liveZ[0] = z;
                    int p = (int) Math.round(Math.max(0.0, Math.min(1.0, (Math.log(z) - logMin) / Math.max(0.001, logMax - logMin))) * steps);
                    sb.setProgress(p);
                    val.setText(formatZoom(z));
                    if (onChange != null) onChange.onChanged(z);
                },
                typed -> {
                    float z = Math.max(0.0005f, Math.min(100000f, typed));
                    liveZ[0] = z;
                    int p = (int) Math.round(Math.max(0.0, Math.min(1.0, (Math.log(z) - logMin) / Math.max(0.001, logMax - logMin))) * steps);
                    sb.setProgress(p);
                    val.setText(formatZoom(z));
                    if (onChange != null) onChange.onChanged(z);
                    if (onStopSave != null) onStopSave.run();
                }));
        val.setOnLongClickListener(v -> {
            liveZ[0] = 1.0f;
            int p = (int) Math.round(Math.max(0.0, Math.min(1.0, (Math.log(1.0) - logMin) / Math.max(0.001, logMax - logMin))) * steps);
            sb.setProgress(p);
            val.setText(formatZoom(1.0f));
            if (onChange != null) onChange.onChanged(1.0f);
            if (onStopSave != null) onStopSave.run();
            return true;
        });
        wrap.addView(sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    /** Compact Tappable Manual Numeric Field Box (for X | Y | Z, In | Out | Dur, Start | End | Digits rows!) */
    public static LinearLayout makeNumberBox(Context ctx, String label, int accentColor, float curVal, float defVal,
                                             String unit, boolean allowDecimal, float dp, OnFloatChange onChange, Runnable onStopSave) {
        final float[] live = {curVal};
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(d(8, dp), d(6, dp), d(8, dp), d(6, dp));
        box.setBackground(KinePlotTheme.rippleBg(0xFF171B26, 0x24FFFFFF, 9, dp));

        TextView lbl = new TextView(ctx);
        lbl.setText(label); lbl.setTextColor(accentColor); lbl.setTextSize(9.2f);
        lbl.setTypeface(KinePlotTheme.mono(ctx)); lbl.setSingleLine(true);
        box.addView(lbl);

        TextView val = new TextView(ctx);
        val.setText(allowDecimal ? formatFloat(curVal, unit) : (Math.round(curVal) + unit));
        val.setTextColor(Color.WHITE); val.setTextSize(12.5f);
        val.setTypeface(KinePlotTheme.mono(ctx)); val.setSingleLine(true);
        val.setPadding(0, d(2, dp), 0, 0);
        box.addView(val);

        box.setOnClickListener(v -> showNumberInputDialog(ctx, label, live[0], defVal, unit, allowDecimal, dp,
                liveTyped -> {
                    live[0] = liveTyped;
                    val.setText(allowDecimal ? formatFloat(liveTyped, unit) : (Math.round(liveTyped) + unit));
                    if (onChange != null) onChange.onChanged(liveTyped);
                },
                typed -> {
                    live[0] = typed;
                    val.setText(allowDecimal ? formatFloat(typed, unit) : (Math.round(typed) + unit));
                    if (onChange != null) onChange.onChanged(typed);
                    if (onStopSave != null) onStopSave.run();
                }));
        box.setOnLongClickListener(v -> {
            live[0] = defVal;
            val.setText(allowDecimal ? formatFloat(defVal, unit) : (Math.round(defVal) + unit));
            if (onChange != null) onChange.onChanged(defVal);
            if (onStopSave != null) onStopSave.run();
            return true;
        });
        return box;
    }

    /** Sleek Pro Numeric Input Dialog — Manual exact number typing + Quick Nudge Steppers + Live Preview + Reset! */
    public static void showNumberInputDialog(Context ctx, String title, float curVal, float defVal,
                                             String unit, boolean allowDecimal, float dp, OnFloatChange onApply) {
        showNumberInputDialog(ctx, title, curVal, defVal, unit, allowDecimal, dp, null, onApply);
    }

    public static void showNumberInputDialog(Context ctx, String title, float curVal, float defVal,
                                             String unit, boolean allowDecimal, float dp,
                                             OnFloatChange onLive, OnFloatChange onCommit) {
        Dialog dlg = new Dialog(ctx, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setGravity(Gravity.CENTER);
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }

        final boolean[] committed = {false};
        final float origVal = curVal;
        final String uStr = unit == null ? "" : unit;
        final String defStr = (allowDecimal ? trimZeros(defVal) : String.valueOf(Math.round(defVal))) + uStr;

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setMinimumWidth(d(296, dp));
        card.setPadding(d(16, dp), d(14, dp), d(16, dp), d(14, dp));
        card.setBackground(KinePlotTheme.roundBg(0xFF10131C, 0x334CC2FF, 18, dp));

        TextView ttl = new TextView(ctx);
        ttl.setText(title + (!uStr.isEmpty() ? (" (" + uStr + ")") : ""));
        ttl.setTextColor(Color.WHITE); ttl.setTextSize(13.5f); ttl.setTypeface(KinePlotTheme.display(ctx));
        ttl.setPadding(0, 0, 0, d(2, dp));
        card.addView(ttl);

        TextView hintSub = new TextView(ctx);
        hintSub.setText("Default: " + defStr + " · Any exact value supported");
        hintSub.setTextColor(0xFF7B859A); hintSub.setTextSize(10f); hintSub.setTypeface(KinePlotTheme.mono(ctx));
        hintSub.setPadding(0, 0, 0, d(8, dp));
        card.addView(hintSub);

        EditText et = new EditText(ctx);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED
                | (allowDecimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        et.setImeOptions(EditorInfo.IME_ACTION_DONE);
        String initStr = allowDecimal ? trimZeros(curVal) : String.valueOf(Math.round(curVal));
        et.setText(initStr);
        et.setHint("Default " + defStr);
        et.setHintTextColor(0xFF556075);
        et.setTextColor(KinePlotTheme.CYAN); et.setTextSize(18f);
        et.setTypeface(KinePlotTheme.mono(ctx)); et.setGravity(Gravity.CENTER);
        et.setSingleLine(true); et.setSelectAllOnFocus(true);
        et.setPadding(d(12, dp), d(10, dp), d(12, dp), d(10, dp));
        et.setBackground(KinePlotTheme.roundBg(0xFF080A0F, 0x444CC2FF, 11, dp));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.bottomMargin = d(10, dp);
        card.addView(et, etLp);

        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (onLive == null) return;
                Float parsed = tryParseFloat(s.toString());
                if (parsed != null) onLive.onChanged(parsed);
            }
        });

        Runnable commitAction = () -> {
            committed[0] = true;
            float parsed = parseSafeFloat(et.getText().toString(), origVal);
            dlg.dismiss();
            if (onCommit != null) onCommit.onChanged(parsed);
        };
        et.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                commitAction.run();
                return true;
            }
            return false;
        });

        // Quick Nudge Stepper Row (-10, -1, +1, +10 or -1, -0.1, +0.1, +1)
        float[] deltas = allowDecimal ? new float[]{-1f, -0.1f, 0.1f, 1f} : new float[]{-10f, -1f, 1f, 10f};
        String[] dLbls = allowDecimal ? new String[]{"-1", "-0.1", "+0.1", "+1"} : new String[]{"-10", "-1", "+1", "+10"};
        LinearLayout nudgeRow = new LinearLayout(ctx); nudgeRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 4; i++) {
            final float delta = deltas[i];
            TextView nb = new TextView(ctx);
            nb.setText(dLbls[i]); nb.setTextColor(0xFFCBD5E1); nb.setTextSize(11.5f);
            nb.setTypeface(KinePlotTheme.mono(ctx)); nb.setGravity(Gravity.CENTER);
            nb.setPadding(d(6, dp), d(7, dp), d(6, dp), d(7, dp));
            nb.setBackground(KinePlotTheme.rippleBg(0xFF1A202E, 0x1FFFFFFF, 8, dp));
            nb.setOnClickListener(v -> {
                float cur = parseSafeFloat(et.getText().toString(), origVal) + delta;
                if (Math.abs(cur) < 0.00005f) cur = 0f;
                et.setText(allowDecimal ? trimZeros(cur) : String.valueOf(Math.round(cur)));
                et.setSelection(et.getText().length());
            });
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) nlp.rightMargin = d(5, dp);
            nudgeRow.addView(nb, nlp);
        }
        LinearLayout.LayoutParams nrlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nrlp.bottomMargin = d(12, dp);
        card.addView(nudgeRow, nrlp);

        // Action Buttons (Reset | Cancel | Apply)
        LinearLayout actRow = new LinearLayout(ctx); actRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView rstBtn = new TextView(ctx);
        rstBtn.setText("Reset"); rstBtn.setTextColor(0xFFE9A84C); rstBtn.setTextSize(11.5f);
        rstBtn.setTypeface(KinePlotTheme.bodyBold(ctx)); rstBtn.setGravity(Gravity.CENTER);
        rstBtn.setPadding(d(10, dp), d(9, dp), d(10, dp), d(9, dp));
        rstBtn.setBackground(KinePlotTheme.rippleBg(0xFF282012, 0x38E9A84C, 9, dp));
        rstBtn.setOnClickListener(v -> {
            committed[0] = true;
            dlg.dismiss();
            if (onCommit != null) onCommit.onChanged(defVal);
        });

        TextView cnlBtn = new TextView(ctx);
        cnlBtn.setText("Cancel"); cnlBtn.setTextColor(0xFF9DA6B8); cnlBtn.setTextSize(11.5f);
        cnlBtn.setTypeface(KinePlotTheme.bodyBold(ctx)); cnlBtn.setGravity(Gravity.CENTER);
        cnlBtn.setPadding(d(10, dp), d(9, dp), d(10, dp), d(9, dp));
        cnlBtn.setBackground(KinePlotTheme.rippleBg(0xFF171B26, 0x1AFFFFFF, 9, dp));
        cnlBtn.setOnClickListener(v -> dlg.dismiss());

        TextView okBtn = new TextView(ctx);
        okBtn.setText("Apply"); okBtn.setTextColor(0xFF07090E); okBtn.setTextSize(12f);
        okBtn.setTypeface(KinePlotTheme.display(ctx)); okBtn.setGravity(Gravity.CENTER);
        okBtn.setPadding(d(12, dp), d(9, dp), d(12, dp), d(9, dp));
        okBtn.setBackground(KinePlotTheme.rippleBg(KinePlotTheme.CYAN, 0, 9, dp));
        okBtn.setOnClickListener(v -> commitAction.run());

        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f); lp1.rightMargin = d(6, dp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f); lp2.rightMargin = d(6, dp);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f);
        actRow.addView(rstBtn, lp1); actRow.addView(cnlBtn, lp2); actRow.addView(okBtn, lp3);
        card.addView(actRow);

        dlg.setOnDismissListener(di -> {
            if (!committed[0] && onLive != null) onLive.onChanged(origVal);
        });

        dlg.setContentView(card);
        dlg.show();
        et.post(() -> {
            et.requestFocus();
            et.selectAll();
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(et, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    public static String formatZoom(float z) {
        if (z >= 100f) return String.format(Locale.US, "%.0f×", z);
        if (z >= 10f) return String.format(Locale.US, "%.1f×", z);
        if (z >= 0.1f) return String.format(Locale.US, "%.2f×", z);
        if (z >= 0.01f) return String.format(Locale.US, "%.3f×", z);
        return String.format(Locale.US, "%.4f×", z);
    }

    private static String formatFloat(float v, String unit) {
        if (Math.abs(v) < 0.00001f) v = 0f;
        if (Math.abs(v) >= 100f) {
            if (Math.abs(v - Math.round(v)) < 0.005f) return Math.round(v) + unit;
            return String.format(Locale.US, "%.1f%s", v, unit);
        }
        if (Math.abs(v) > 0f && Math.abs(v) < 0.01f) return String.format(Locale.US, "%.4f%s", v, unit);
        return String.format(Locale.US, "%.2f%s", v, unit);
    }

    private static String trimZeros(float v) {
        if (Math.abs(v) < 0.00001f) return "0";
        String fmt = Math.abs(v) < 0.1f ? "%.4f" : "%.3f";
        String s = String.format(Locale.US, fmt, v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) s = s.substring(0, s.length() - 1);
        return "-0".equals(s) ? "0" : s;
    }

    private static Float tryParseFloat(String s) {
        if (s == null) return null;
        String clean = s.trim().replace(",", "");
        if (clean.isEmpty() || "-".equals(clean) || ".".equals(clean) || "-.".equals(clean) || "+".equals(clean)) return null;
        try {
            float f = Float.parseFloat(clean);
            if (Float.isNaN(f) || Float.isInfinite(f)) return null;
            return f;
        } catch (Exception e) {
            return null;
        }
    }

    private static float parseSafeFloat(String s, float fallback) {
        Float parsed = tryParseFloat(s);
        return parsed != null ? parsed : fallback;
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
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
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
            if (i < cols.length - 1) dlp.rightMargin = d(7, dp);
            row.addView(dot, dlp);
        }
        hsv.addView(row);
        wrap.addView(hsv);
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
