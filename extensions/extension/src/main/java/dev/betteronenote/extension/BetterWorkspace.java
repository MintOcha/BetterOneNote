package dev.betteronenote.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceGroup;
import android.preference.SwitchPreference;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.WeakHashMap;

@SuppressWarnings("unused")
public final class BetterWorkspace implements Application.ActivityLifecycleCallbacks {
    private static volatile boolean initialized = false;
    private static volatile WeakReference<Activity> topActivity = new WeakReference<>(null);
    private static final WeakHashMap<Activity, Host> hosts = new WeakHashMap<>();

    private static final class Host implements ViewTreeObserver.OnGlobalLayoutListener {
        final Activity activity;
        BetterRibbon ribbon;
        View observedRoot;

        Host(Activity activity) {
            this.activity = activity;
        }

        void attachObserver() {
            View root = activity.findViewById(android.R.id.content);
            if (root != null && observedRoot != root) {
                if (observedRoot != null) {
                    observedRoot.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                }
                observedRoot = root;
                root.getViewTreeObserver().addOnGlobalLayoutListener(this);
            }
        }

        @Override
        public void onGlobalLayout() {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            if (!isTabletSized(activity)) {
                if (ribbon != null) {
                    ribbon.detach();
                    ribbon = null;
                }
                return;
            }
            if (ribbon == null) {
                ribbon = BetterRibbon.tryCreate(activity);
            }
            if (ribbon != null) {
                ribbon.update();
            } else {
                BetterChrome.applyChrome(activity);
            }
        }

        void destroy() {
            if (observedRoot != null) {
                observedRoot.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                observedRoot = null;
            }
            if (ribbon != null) {
                ribbon.detach();
                ribbon = null;
            }
        }
    }

    private BetterWorkspace() {}

    // Hooked from ONMApplication.attachBaseContext(Context)
    public static void init(Application app) {
        if (initialized || app == null) return;
        initialized = true;
        BetterSettings.init(app);
        app.registerActivityLifecycleCallbacks(new BetterWorkspace());
    }

    public static Activity getTopActivity() {
        Activity a = topActivity.get();
        return (a != null && !a.isFinishing() && !a.isDestroyed()) ? a : null;
    }

    private static boolean isTabletSized(Activity activity) {
        return activity.getResources().getConfiguration().smallestScreenWidthDp >= 560;
    }

    private static boolean isNavigationActivity(Activity activity) {
        String name = activity.getClass().getName();
        return name.contains("ONMNavigationActivity");
    }

    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        if (!isNavigationActivity(activity)) return;
        BetterSettings.init(activity);
        Host h = new Host(activity);
        hosts.put(activity, h);
    }

    @Override
    public void onActivityStarted(Activity activity) {
        Host h = hosts.get(activity);
        if (h != null) h.attachObserver();
    }

    @Override
    public void onActivityResumed(Activity activity) {
        topActivity = new WeakReference<>(activity);
        if (activity instanceof PreferenceActivity && activity.getClass().getName().endsWith("ONMSettingActivity")) {
            injectNativeSettings((PreferenceActivity) activity);
        }
        Host h = hosts.get(activity);
        if (h != null) {
            h.attachObserver();
            h.onGlobalLayout();
        }
    }

    @SuppressWarnings("deprecation")
    private static void injectNativeSettings(PreferenceActivity act) {
        try {
            BetterSettings.init(act);
            Preference target = act.findPreference("general_settings");
            if (!(target instanceof PreferenceGroup)) {
                target = act.findPreference("category_general");
            }
            if (!(target instanceof PreferenceGroup)) {
                target = act.getPreferenceScreen();
            }
            if (!(target instanceof PreferenceGroup)) return;
            PreferenceGroup group = (PreferenceGroup) target;

            if (group.findPreference("setting_accent_color") == null) {
                ThemedPreference accentPref = new ThemedPreference(act);
                accentPref.setKey("setting_accent_color");
                accentPref.setPersistent(false);
                accentPref.setTitle("Accent & tint color");
                accentPref.setSummary(BetterTheme.describeAccent(BetterTheme.baseAccent()));
                accentPref.setOnPreferenceClickListener(pref -> {
                    showAccentColorDialog(act, accentPref);
                    return true;
                });
                group.addPreference(accentPref);
            }

            if (group.findPreference("setting_liquid_glass") == null) {
                SwitchPreference glass = new ThemedSwitchPreference(act);
                glass.setKey("setting_liquid_glass");
                glass.setPersistent(false);
                glass.setTitle("Liquid Glass surfaces");
                glass.setSummary("Frosted translucent pills and popovers (off for flat matte)");
                glass.setChecked(BetterTheme.isLiquidGlass());
                glass.setOnPreferenceChangeListener((pref, newVal) -> {
                    BetterTheme.setLiquidGlass(Boolean.TRUE.equals(newVal));
                    return true;
                });
                group.addPreference(glass);
            }

            if (group.findPreference("setting_header_style") == null) {
                ThemedPreference headerPref = new ThemedPreference(act);
                headerPref.setKey("setting_header_style");
                headerPref.setPersistent(false);
                headerPref.setTitle("Top bar style");
                headerPref.setSummary(BetterTheme.headerStyleLabel());
                headerPref.setOnPreferenceClickListener(pref -> {
                    showHeaderStyleDialog(act, headerPref);
                    return true;
                });
                group.addPreference(headerPref);
            }

            if (group.findPreference("setting_stylus_only_drawing") == null) {
                SwitchPreference stylus = new ThemedSwitchPreference(act);
                stylus.setKey("setting_stylus_only_drawing");
                stylus.setPersistent(false);
                stylus.setTitle("Draw with stylus only");
                stylus.setSummary("Use finger to pan and scroll while drawing");
                stylus.setChecked(BetterSettings.stylusOnly());
                stylus.setOnPreferenceChangeListener((pref, newVal) -> {
                    boolean enabled = Boolean.TRUE.equals(newVal);
                    BetterSettings.setStylusOnly(enabled);
                    return true;
                });
                group.addPreference(stylus);
            }

            if (group.findPreference("setting_sharper_pdf_printouts") == null) {
                SwitchPreference pdf = new ThemedSwitchPreference(act);
                pdf.setKey("setting_sharper_pdf_printouts");
                pdf.setPersistent(false);
                pdf.setTitle("High-resolution PDF printouts");
                pdf.setSummary("Render inserted PDF pages at sharper resolution");
                pdf.setChecked(BetterSettings.sharperPrintouts());
                pdf.setOnPreferenceChangeListener((pref, newVal) -> {
                    boolean enabled = Boolean.TRUE.equals(newVal);
                    BetterSettings.setSharperPrintouts(enabled);
                    return true;
                });
                group.addPreference(pdf);
            }
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("deprecation")
    private static void showHeaderStyleDialog(Activity act, Preference pref) {
        boolean dark = BetterTheme.isDark(act);
        int cur = BetterTheme.headerStyle();
        AlertDialog dialog = new AlertDialog.Builder(act)
            .setTitle("Top bar style")
            .setSingleChoiceItems(BetterTheme.HEADER_STYLE_LABELS, cur, (d, which) -> {
                BetterTheme.setHeaderStyle(which);
                pref.setSummary(BetterTheme.headerStyleLabel());
                d.dismiss();
            })
            .setNegativeButton("Cancel", null)
            .create();
        BetterChrome.styleDialogBeforeShow(dialog);
        dialog.show();
    }

    @SuppressWarnings("deprecation")
    private static void showAccentColorDialog(Activity act, Preference pref) {
        boolean dark = BetterTheme.isDark(act);
        int fg = BetterTheme.textPrimary(dark);
        int muted = BetterTheme.textSecondary(dark);
        int chipBg = dark ? 0x26FFFFFF : 0x12000000;
        int chipBorder = dark ? 0x33FFFFFF : 0x22000000;

        int pad = TablePopups.dp(act, 18);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(new LiquidGlassDrawable(act, dark, LiquidGlassDrawable.Variant.POPUP, 20f));

        TextView title = new TextView(act);
        title.setText("Accent & tint color");
        title.setTextColor(fg);
        title.setTextSize(17f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        root.addView(title, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 4)));

        TextView subtitle = new TextView(act);
        subtitle.setText("Applies to tabs, active tools, popovers, and tinted banners");
        subtitle.setTextColor(muted);
        subtitle.setTextSize(12.5f);
        root.addView(subtitle, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 14)));

        final int[] selectedColor = {BetterTheme.baseAccent()};
        final View[] swatchViews = new View[BetterTheme.PRESET_COLORS.length];

        // Live preview + custom HEX row
        LinearLayout hexRow = new LinearLayout(act);
        hexRow.setOrientation(LinearLayout.HORIZONTAL);
        hexRow.setGravity(Gravity.CENTER_VERTICAL);

        View previewDot = new View(act);
        int previewPx = TablePopups.dp(act, 30);
        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(previewPx, previewPx);
        prevLp.setMarginEnd(TablePopups.dp(act, 10));
        hexRow.addView(previewDot, prevLp);

        EditText hexInput = new EditText(act);
        hexInput.setSingleLine(true);
        hexInput.setTextColor(fg);
        hexInput.setHintTextColor(muted);
        hexInput.setHint("#7719AA");
        hexInput.setTextSize(14f);
        hexInput.setTypeface(Typeface.MONOSPACE);
        hexInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        hexInput.setText(String.format(Locale.US, "#%06X", selectedColor[0] & 0x00FFFFFF));
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(chipBg);
        inputBg.setCornerRadius(TablePopups.dp(act, 10));
        inputBg.setStroke(TablePopups.dp(act, 1), chipBorder);
        hexInput.setBackground(inputBg);
        hexInput.setPadding(TablePopups.dp(act, 12), TablePopups.dp(act, 8), TablePopups.dp(act, 12), TablePopups.dp(act, 8));
        hexRow.addView(hexInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final boolean[] updatingHex = {false};
        final Runnable refreshSelection = () -> {
            GradientDrawable pBg = new GradientDrawable();
            pBg.setShape(GradientDrawable.OVAL);
            pBg.setColor(selectedColor[0]);
            pBg.setStroke(TablePopups.dp(act, 2), dark ? 0x66FFFFFF : 0x33000000);
            previewDot.setBackground(pBg);

            for (int i = 0; i < BetterTheme.PRESET_COLORS.length; i++) {
                View sv = swatchViews[i];
                if (sv == null) continue;
                int c = BetterTheme.PRESET_COLORS[i];
                boolean isSel = (c == selectedColor[0]);
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.OVAL);
                bg.setColor(c);
                bg.setStroke(
                    TablePopups.dp(act, isSel ? 3 : 1),
                    isSel ? (dark ? Color.WHITE : 0xFF141418) : (dark ? 0x44FFFFFF : 0x26000000)
                );
                sv.setBackground(bg);
                sv.setScaleX(isSel ? 1.12f : 1f);
                sv.setScaleY(isSel ? 1.12f : 1f);
            }
        };

        // 2 rows x 6 circular swatches
        int cols = 6;
        int swPx = TablePopups.dp(act, 36);
        int swGap = TablePopups.dp(act, 10);
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= BetterTheme.PRESET_COLORS.length) break;
                final int colorVal = BetterTheme.PRESET_COLORS[idx];
                View sv = new View(act);
                sv.setContentDescription(BetterTheme.PRESET_NAMES[idx]);
                sv.setOnClickListener(v -> {
                    selectedColor[0] = colorVal;
                    updatingHex[0] = true;
                    hexInput.setText(String.format(Locale.US, "#%06X", colorVal & 0x00FFFFFF));
                    hexInput.setSelection(hexInput.getText().length());
                    updatingHex[0] = false;
                    refreshSelection.run();
                });
                swatchViews[idx] = sv;
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(swPx, swPx);
                if (c > 0) slp.setMarginStart(swGap);
                row.addView(sv, slp);
            }
            root.addView(row, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 12)));
        }

        root.addView(hexRow, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, TablePopups.dp(act, 2), 0, TablePopups.dp(act, 16)));

        hexInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (updatingHex[0] || s == null) return;
                String raw = s.toString().trim();
                if (!raw.startsWith("#")) raw = "#" + raw;
                if (raw.length() == 7) {
                    try {
                        selectedColor[0] = Color.parseColor(raw) | 0xFF000000;
                        refreshSelection.run();
                    } catch (IllegalArgumentException ignored) {}
                }
            }
        });

        LinearLayout actions = new LinearLayout(act);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);

        Button resetBtn = TablePopups.chipButton(act, "Reset", fg, chipBg, chipBorder);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, TablePopups.dp(act, 36));
        resetLp.setMarginEnd(TablePopups.dp(act, 8));
        actions.addView(resetBtn, resetLp);

        Button applyBtn = TablePopups.chipButton(act, "Apply", BetterTheme.onAccent(dark), BetterTheme.accent(dark), BetterTheme.accent(dark));
        applyBtn.setTypeface(Typeface.DEFAULT_BOLD);
        actions.addView(applyBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, TablePopups.dp(act, 36)));

        root.addView(actions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        refreshSelection.run();

        AlertDialog dialog = new AlertDialog.Builder(act)
            .setView(root)
            .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        resetBtn.setOnClickListener(v -> {
            BetterTheme.setBaseAccent(BetterTheme.DEFAULT_ACCENT);
            pref.setSummary(BetterTheme.describeAccent(BetterTheme.DEFAULT_ACCENT));
            dialog.dismiss();
        });
        applyBtn.setOnClickListener(v -> {
            BetterTheme.setBaseAccent(selectedColor[0]);
            pref.setSummary(BetterTheme.describeAccent(selectedColor[0]));
            dialog.dismiss();
        });

        dialog.show();
    }

    @SuppressWarnings("deprecation")
    private static void applyPreferenceTextTheme(Context ctx, View view) {
        boolean dark = BetterTheme.isDark(ctx);
        int titleColor = BetterTheme.textPrimary(dark);
        int summaryColor = BetterTheme.textSecondary(dark);
        View title = view.findViewById(android.R.id.title);
        if (title instanceof TextView) {
            ((TextView) title).setTextColor(titleColor);
        }
        View summary = view.findViewById(android.R.id.summary);
        if (summary instanceof TextView) {
            ((TextView) summary).setTextColor(summaryColor);
        }
    }

    @SuppressWarnings("deprecation")
    private static final class ThemedPreference extends Preference {
        ThemedPreference(Context context) {
            super(context);
        }

        @Override
        protected void onBindView(View view) {
            super.onBindView(view);
            applyPreferenceTextTheme(getContext(), view);
        }
    }

    @SuppressWarnings("deprecation")
    private static final class ThemedSwitchPreference extends SwitchPreference {
        ThemedSwitchPreference(Context context) {
            super(context);
        }

        @Override
        protected void onBindView(View view) {
            super.onBindView(view);
            applyPreferenceTextTheme(getContext(), view);
        }
    }

    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

    @Override
    public void onActivityDestroyed(Activity activity) {
        if (topActivity.get() == activity) {
            topActivity = new WeakReference<>(null);
        }
        BetterChrome.onActivityDestroyed(activity);
        Host h = hosts.remove(activity);
        if (h != null) h.destroy();
    }
}
