package com.kineplot.studio.storage;

import android.content.Context;
import android.content.SharedPreferences;

public class AppSettings {
    private static final String PREFS = "kineplot_native_prefs_v6";

    public static int getDefaultRes(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("def_res", 1080);
    }
    public static void setDefaultRes(Context ctx, int res) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("def_res", res).apply();
    }

    public static int getDefaultFps(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("def_fps", 30);
    }
    public static void setDefaultFps(Context ctx, int fps) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("def_fps", fps).apply();
    }

    public static String getDefaultThermal(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("def_thermal", "balanced");
    }
    public static void setDefaultThermal(Context ctx, String mode) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("def_thermal", mode).apply();
    }

    public static boolean getAutoKf(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("auto_kf", true);
    }
    public static void setAutoKf(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("auto_kf", v).apply();
    }

    public static boolean getSfxEnabled(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("sfx_on", true);
    }
    public static void setSfxEnabled(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("sfx_on", v).apply();
    }

    public static boolean getSnapEnabled(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("snap_on", true);
    }
    public static void setSnapEnabled(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("snap_on", v).apply();
    }
}
