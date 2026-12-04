package com.kineplot.studio.storage;

import android.content.Context;

public class AppSettings {
    private static final String PREFS = "kineplot_native_prefs_v7";

    public static boolean isOnboarded(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("onboarded_v7", false);
    }
    public static void setOnboarded(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("onboarded_v7", v).apply();
    }

    public static boolean isLightTheme(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("light_theme", false);
    }
    public static void setLightTheme(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("light_theme", v).apply();
    }

    public static boolean getDefaultEngine3D(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("def_engine_3d", true);
    }
    public static void setDefaultEngine3D(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("def_engine_3d", v).apply();
    }

    public static String getDefaultRatio(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("def_ratio", "16:9");
    }
    public static void setDefaultRatio(Context ctx, String ratio) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("def_ratio", ratio).apply();
    }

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

    public static boolean getDynamicPreviews(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("dyn_prev", true);
    }
    public static void setDynamicPreviews(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("dyn_prev", v).apply();
    }

    public static boolean getAutoSave(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("auto_save", true);
    }
    public static void setAutoSave(Context ctx, boolean v) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("auto_save", v).apply();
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
