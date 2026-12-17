package dev.betteronenote.extension;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Centralized theme & accent color engine for BetterOneNote.
 * Single source of truth for Dark/Light detection (via OneNote's native ONMCommonUtils),
 * user-selected accent/tint color, and all derived surface/foreground/glow tokens.
 */
public final class BetterTheme {
    public static final int DEFAULT_ACCENT = 0xFF7719AA; // OneNote Purple

    public static final int[] PRESET_COLORS = {
        0xFF7719AA, // OneNote Purple
        0xFF4F46E5, // Indigo
        0xFF007AFF, // Cobalt Blue
        0xFF0D9488, // Teal
        0xFF16A34A, // Emerald
        0xFF4D7C0F, // Sage
        0xFFD97706, // Amber
        0xFFEA580C, // Tangerine
        0xFFE11D48, // Rose
        0xFFC026D3, // Magenta
        0xFF475569, // Slate
        0xFF1C1C22  // Graphite
    };

    public static final String[] PRESET_NAMES = {
        "OneNote Purple",
        "Indigo",
        "Cobalt Blue",
        "Teal",
        "Emerald",
        "Sage",
        "Amber",
        "Tangerine",
        "Rose",
        "Magenta",
        "Slate",
        "Graphite"
    };

    public static final int DARK_HEADER = 0xFF141417;
    public static final int DARK_SIDEBAR = 0xFF141417;
    public static final int LIGHT_HEADER = 0xFFF2F2F7;
    public static final int LIGHT_SIDEBAR = 0xFFF2F2F7;

    public static final int HEADER_ADAPTIVE = 0;   // Light grey (#F2F2F7) + accent icons / Dark (#141417) + light icons
    public static final int HEADER_TINTED = 1;     // Solid accent banner + high-contrast onAccent icons
    public static final int HEADER_PURE_WHITE = 2; // Pure white (#FFFFFF) + accent icons / Dark (#141417) + light icons

    public static final String[] HEADER_STYLE_LABELS = {
        "Adaptive (Light Grey / Dark)",
        "Tinted Banner (Accent Color)",
        "Pure White (Light Mode)"
    };

    private static volatile int themeVersion = 1;
    private static volatile Method cachedOnmDarkModeMethod;
    private static volatile boolean onmDarkModeLookupDone = false;

    private BetterTheme() {}

    public static int version() {
        return themeVersion;
    }

    public static void bumpVersion() {
        themeVersion++;
    }

    /**
     * Reads OneNote's own in-app Dark Mode setting first, falling back to Android UI mode.
     */
    public static boolean isDark(Context ctx) {
        try {
            if (!onmDarkModeLookupDone) {
                onmDarkModeLookupDone = true;
                ClassLoader cl = ctx != null ? ctx.getClassLoader() : BetterTheme.class.getClassLoader();
                Class<?> cls = Class.forName("com.microsoft.office.onenote.ui.utils.ONMCommonUtils", false, cl);
                cachedOnmDarkModeMethod = cls.getMethod("isDarkModeEnabled");
            }
            if (cachedOnmDarkModeMethod != null) {
                Object res = cachedOnmDarkModeMethod.invoke(null);
                if (res instanceof Boolean) {
                    return (Boolean) res;
                }
            }
        } catch (Throwable ignored) {}
        if (ctx == null) return false;
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int baseAccent() {
        int saved = BetterSettings.accentColor();
        return saved != 0 ? (saved | 0xFF000000) : DEFAULT_ACCENT;
    }

    public static void setBaseAccent(int argb) {
        BetterSettings.setAccentColor(argb | 0xFF000000);
        bumpVersion();
    }

    public static String describeAccent(int argb) {
        int opaque = argb | 0xFF000000;
        String hex = String.format(Locale.US, "#%06X", opaque & 0x00FFFFFF);
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            if (PRESET_COLORS[i] == opaque) {
                return PRESET_NAMES[i] + " (" + hex + ")";
            }
        }
        return "Custom (" + hex + ")";
    }

    /**
     * Primary accent color adapted for dark/light surfaces:
     * in Light Mode uses the user's chosen tint directly; in Dark Mode gently lifts
     * luminance so deep tints remain crisp and legible on dark glass.
     */
    public static int accent(boolean dark) {
        int base = baseAccent();
        if (!dark) return base;
        float[] hsv = new float[3];
        Color.colorToHSV(base, hsv);
        if (hsv[2] < 0.78f) hsv[2] = 0.78f;
        if (hsv[1] > 0.72f) hsv[1] = 0.72f;
        return Color.HSVToColor(0xFF, hsv);
    }

    /**
     * Slightly brighter/lighter accent for dark-mode text highlights and subtle glows.
     */
    public static int accentBright(boolean dark) {
        int base = baseAccent();
        if (!dark) return base;
        float[] hsv = new float[3];
        Color.colorToHSV(base, hsv);
        hsv[2] = Math.max(hsv[2], 0.90f);
        hsv[1] = Math.min(hsv[1], 0.56f);
        return Color.HSVToColor(0xFF, hsv);
    }

    public static int withAlpha(int argb, int alpha) {
        return ((alpha & 0xFF) << 24) | (argb & 0x00FFFFFF);
    }

    public static int accentPillFill(boolean dark) {
        return withAlpha(accent(dark), dark ? 0xF0 : 0xF2);
    }

    public static int accentSoftFill(boolean dark) {
        return withAlpha(accent(dark), dark ? 0x3D : 0x22);
    }

    public static int accentSelectionFill(boolean dark) {
        return withAlpha(accentBright(dark), dark ? 0x26 : 0x1A);
    }

    /**
     * High-contrast foreground (white or near-black) for text/icons placed ON TOP of accent(dark).
     */
    public static int onAccent(boolean dark) {
        int bg = accent(dark);
        double r = Color.red(bg) / 255.0;
        double g = Color.green(bg) / 255.0;
        double b = Color.blue(bg) / 255.0;
        double luma = 0.299 * r + 0.587 * g + 0.114 * b;
        return luma > 0.64 ? 0xFF141418 : Color.WHITE;
    }

    public static boolean isLiquidGlass() {
        return BetterSettings.liquidGlass();
    }

    public static void setLiquidGlass(boolean enabled) {
        BetterSettings.setLiquidGlass(enabled);
        bumpVersion();
    }

    public static int headerStyle() {
        int s = BetterSettings.headerStyle();
        return (s >= 0 && s < HEADER_STYLE_LABELS.length) ? s : HEADER_ADAPTIVE;
    }

    public static void setHeaderStyle(int style) {
        int clamped = (style >= 0 && style < HEADER_STYLE_LABELS.length) ? style : HEADER_ADAPTIVE;
        BetterSettings.setHeaderStyle(clamped);
        bumpVersion();
    }

    public static String headerStyleLabel() {
        return HEADER_STYLE_LABELS[headerStyle()];
    }

    public static int headerBg(boolean dark) {
        int style = headerStyle();
        if (style == HEADER_TINTED) {
            return dark ? baseAccent() : accent(false);
        }
        if (style == HEADER_PURE_WHITE && !dark) {
            return 0xFFFFFFFF;
        }
        return dark ? DARK_HEADER : LIGHT_HEADER;
    }

    public static int sidebarBg(boolean dark) {
        return dark ? DARK_SIDEBAR : LIGHT_SIDEBAR;
    }

    /**
     * Top toolbar native icon tint derived from the active header surface.
     */
    public static int toolbarIcon(boolean dark) {
        if (headerStyle() == HEADER_TINTED) {
            return isColorLight(headerBg(dark)) ? 0xFF141418 : Color.WHITE;
        }
        return dark ? 0xFFE8E8F0 : 0xFF1C1C22;
    }

    public static int toolbarText(boolean dark) {
        if (headerStyle() == HEADER_TINTED) {
            return isColorLight(headerBg(dark)) ? 0xFF141418 : Color.WHITE;
        }
        return textPrimary(dark);
    }

    public static boolean lightStatusBarIcons(boolean dark) {
        return isColorLight(headerBg(dark));
    }

    public static boolean isColorLight(int argb) {
        double r = Color.red(argb) / 255.0;
        double g = Color.green(argb) / 255.0;
        double b = Color.blue(argb) / 255.0;
        return (0.299 * r + 0.587 * g + 0.114 * b) > 0.64;
    }

    public static int textPrimary(boolean dark) {
        return dark ? 0xFFF2F2F8 : 0xFF1A1A20;
    }

    public static int textSecondary(boolean dark) {
        return dark ? 0xFFA2A2B2 : 0xFF606070;
    }
}
