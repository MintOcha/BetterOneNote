package dev.betteronenote.extension;

import android.content.Context;
import android.content.SharedPreferences;

public final class BetterSettings {
    private static final String PREFS_NAME = "better_onenote_prefs";
    private static final String KEY_STYLUS_ONLY = "stylus_only_drawing";
    private static final String KEY_SHARPER_PRINTOUTS = "sharper_pdf_printouts";
    private static final String KEY_COMPACT_RIBBON = "ribbon_collapsed";
    private static final String KEY_CACHED_FONTS = "cached_font_names";
    private static final String KEY_ACCENT_COLOR = "accent_color";
    private static final String KEY_LIQUID_GLASS = "liquid_glass_enabled";
    private static final String KEY_HEADER_STYLE = "header_style";

    private static volatile SharedPreferences prefs;
    private static volatile Context appContext;

    private BetterSettings() {}

    public static void init(Context context) {
        if (context != null) {
            Context target = context.getApplicationContext();
            if (target == null) target = context;
            if (appContext == null) appContext = target;
            if (prefs == null) {
                prefs = target.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            }
        }
    }

    public static Context appContext() {
        return appContext;
    }

    public static boolean stylusOnly() {
        return prefs != null && prefs.getBoolean(KEY_STYLUS_ONLY, false);
    }

    public static void setStylusOnly(boolean enabled) {
        if (prefs != null) prefs.edit().putBoolean(KEY_STYLUS_ONLY, enabled).apply();
    }

    public static boolean sharperPrintouts() {
        return prefs == null || prefs.getBoolean(KEY_SHARPER_PRINTOUTS, true);
    }

    public static void setSharperPrintouts(boolean enabled) {
        if (prefs != null) prefs.edit().putBoolean(KEY_SHARPER_PRINTOUTS, enabled).apply();
    }

    public static boolean ribbonCollapsed() {
        return prefs != null && prefs.getBoolean(KEY_COMPACT_RIBBON, false);
    }

    public static void setRibbonCollapsed(boolean collapsed) {
        if (prefs != null) prefs.edit().putBoolean(KEY_COMPACT_RIBBON, collapsed).apply();
    }

    public static String cachedFontsRaw() {
        return prefs != null ? prefs.getString(KEY_CACHED_FONTS, null) : null;
    }

    public static void setCachedFontsRaw(String raw) {
        if (prefs != null && raw != null && !raw.isEmpty()) {
            prefs.edit().putString(KEY_CACHED_FONTS, raw).apply();
        }
    }

    public static int accentColor() {
        return prefs != null ? prefs.getInt(KEY_ACCENT_COLOR, BetterTheme.DEFAULT_ACCENT) : BetterTheme.DEFAULT_ACCENT;
    }

    public static void setAccentColor(int argb) {
        if (prefs != null) prefs.edit().putInt(KEY_ACCENT_COLOR, argb | 0xFF000000).apply();
    }

    public static boolean liquidGlass() {
        return prefs == null || prefs.getBoolean(KEY_LIQUID_GLASS, true);
    }

    public static void setLiquidGlass(boolean enabled) {
        if (prefs != null) prefs.edit().putBoolean(KEY_LIQUID_GLASS, enabled).apply();
    }

    public static int headerStyle() {
        return prefs != null ? prefs.getInt(KEY_HEADER_STYLE, BetterTheme.HEADER_ADAPTIVE) : BetterTheme.HEADER_ADAPTIVE;
    }

    public static void setHeaderStyle(int style) {
        if (prefs != null) prefs.edit().putInt(KEY_HEADER_STYLE, style).apply();
    }
}
