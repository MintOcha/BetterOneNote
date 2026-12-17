package dev.betteronenote.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.app.Fragment;
import android.app.FragmentManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("unused")
public final class BetterWorkspace implements Application.ActivityLifecycleCallbacks {
    private static volatile boolean initialized = false;
    private static volatile WeakReference<Activity> topActivity = new WeakReference<>(null);
    private static final WeakHashMap<Activity, Host> hosts = new WeakHashMap<>();
    private static final ExecutorService IO_EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final String PICKER_TAG = "betteronenote_banner_picker";
    private static final int REQ_PICK_BANNER = 0x424E;
    private static volatile Runnable pendingBannerRefresh;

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

            if (group.findPreference("setting_appearance_theme") == null) {
                ThemedPreference appearancePref = new ThemedPreference(act);
                appearancePref.setKey("setting_appearance_theme");
                appearancePref.setPersistent(false);
                appearancePref.setTitle("Appearance, accent & top bar");
                appearancePref.setSummary(buildAppearanceSummary());
                appearancePref.setOnPreferenceClickListener(pref -> {
                    showAppearanceDialog(act, appearancePref);
                    return true;
                });
                group.addPreference(appearancePref);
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

    private static String buildAppearanceSummary() {
        return "Accent: " + BetterTheme.describeAccent(BetterTheme.baseAccent())
            + " · Top bar: " + BetterTheme.headerStyleLabel();
    }

    @SuppressWarnings("deprecation")
    private static void launchBannerImagePicker(Activity act, Runnable onSaved) {
        pendingBannerRefresh = onSaved;
        try {
            FragmentManager fm = act.getFragmentManager();
            Fragment existing = fm.findFragmentByTag(PICKER_TAG);
            BannerPickerFragment frag;
            if (existing instanceof BannerPickerFragment) {
                frag = (BannerPickerFragment) existing;
            } else {
                frag = new BannerPickerFragment();
                fm.beginTransaction().add(frag, PICKER_TAG).commitAllowingStateLoss();
                fm.executePendingTransactions();
            }
            frag.openPicker();
        } catch (Throwable t) {
            Toast.makeText(act, "Couldn't open image picker", Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    public static final class BannerPickerFragment extends Fragment {
        void openPicker() {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_PICK_BANNER);
        }

        @Override
        public void onActivityResult(int requestCode, int resultCode, Intent data) {
            super.onActivityResult(requestCode, resultCode, data);
            if (requestCode != REQ_PICK_BANNER || resultCode != Activity.RESULT_OK || data == null) return;
            final Uri uri = data.getData();
            final Activity act = getActivity();
            if (uri == null || act == null) return;
            final Context appCtx = act.getApplicationContext();
            IO_EXEC.execute(() -> {
                boolean ok = BetterTheme.saveBannerFromUri(appCtx, uri);
                MAIN.post(() -> {
                    if (ok) {
                        Runnable cb = pendingBannerRefresh;
                        if (cb != null) cb.run();
                    } else if (!act.isFinishing()) {
                        Toast.makeText(act, "Failed to load selected image", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }
    }

    @SuppressWarnings("deprecation")
    private static void showAppearanceDialog(Activity act, Preference pref) {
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

        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(act);
        title.setText("Appearance & Top Bar");
        title.setTextColor(fg);
        title.setTextSize(17.5f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        body.addView(title, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 10)));

        // --- Live Top Bar Preview Strip ---
        FrameLayout previewStrip = new FrameLayout(act);
        previewStrip.setClipToOutline(true);
        GradientDrawable clipOutline = new GradientDrawable();
        clipOutline.setCornerRadius(TablePopups.dp(act, 12));
        previewStrip.setBackground(clipOutline);
        LinearLayout previewInner = new LinearLayout(act);
        previewInner.setOrientation(LinearLayout.HORIZONTAL);
        previewInner.setGravity(Gravity.CENTER_VERTICAL);
        previewInner.setPadding(TablePopups.dp(act, 12), 0, TablePopups.dp(act, 12), 0);

        TextView previewTitle = new TextView(act);
        previewTitle.setText("≡   Recent Pages");
        previewTitle.setTextSize(13f);
        previewTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        previewInner.addView(previewTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView previewPill = new TextView(act);
        previewPill.setText("Home");
        previewPill.setTextSize(11.5f);
        previewPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        previewPill.setPadding(TablePopups.dp(act, 12), TablePopups.dp(act, 4), TablePopups.dp(act, 12), TablePopups.dp(act, 4));
        previewInner.addView(previewPill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        previewStrip.addView(previewInner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, TablePopups.dp(act, 48)));
        body.addView(previewStrip, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, TablePopups.dp(act, 48), 0, 0, 0, TablePopups.dp(act, 14)));

        final int[] selectedAccent = {BetterTheme.baseAccent()};
        final int[] selectedHeaderMode = {BetterTheme.headerStyle()};
        final int[] selectedHeaderColor = {BetterTheme.headerSolidColor()};
        final int[] selectedPosY = {BetterSettings.bannerPosY()};
        final int[] selectedScrim = {BetterSettings.bannerScrim()};

        // --- Section 1: Top Bar Background Mode ---
        TextView barLabel = makeSectionLabel(act, "Top Bar Background", muted);
        body.addView(barLabel, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 6)));

        LinearLayout modeRow = new LinearLayout(act);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        final Button[] modeBtns = new Button[3];
        for (int i = 0; i < 3; i++) {
            final int modeIdx = i;
            Button mb = TablePopups.chipButton(act, BetterTheme.HEADER_STYLE_LABELS[i], fg, chipBg, chipBorder);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, TablePopups.dp(act, 34), 1f);
            if (i > 0) mlp.setMarginStart(TablePopups.dp(act, 6));
            modeRow.addView(mb, mlp);
            modeBtns[i] = mb;
        }
        body.addView(modeRow, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 10)));

        // --- Mode Sub-panel A: Solid Top Bar Color ---
        LinearLayout solidPanel = new LinearLayout(act);
        solidPanel.setOrientation(LinearLayout.VERTICAL);
        final View[] solidSwatches = new View[BetterTheme.PRESET_COLORS.length];
        EditText solidHexInput = makeHexEdit(act, fg, muted, chipBg, chipBorder, selectedHeaderColor[0]);
        View solidPreviewDot = new View(act);
        body.addView(solidPanel, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 10)));

        // --- Mode Sub-panel B: Custom Banner Image ---
        LinearLayout imagePanel = new LinearLayout(act);
        imagePanel.setOrientation(LinearLayout.VERTICAL);

        LinearLayout imgBtnRow = new LinearLayout(act);
        imgBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        Button pickImgBtn = TablePopups.chipButton(act, "Choose Image", Color.WHITE, BetterTheme.accent(dark), BetterTheme.accent(dark));
        Button matchAccentBtn = TablePopups.chipButton(act, "Match Accent", fg, chipBg, chipBorder);
        Button clearImgBtn = TablePopups.chipButton(act, "Remove", fg, chipBg, chipBorder);

        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, TablePopups.dp(act, 34));
        pickLp.setMarginEnd(TablePopups.dp(act, 6));
        imgBtnRow.addView(pickImgBtn, pickLp);

        LinearLayout.LayoutParams matchLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, TablePopups.dp(act, 34));
        matchLp.setMarginEnd(TablePopups.dp(act, 6));
        imgBtnRow.addView(matchAccentBtn, matchLp);
        imgBtnRow.addView(clearImgBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, TablePopups.dp(act, 34)));
        imagePanel.addView(imgBtnRow, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 10)));

        TextView posLbl = makeSectionLabel(act, "Vertical Position (" + selectedPosY[0] + "%)", muted);
        imagePanel.addView(posLbl);
        SeekBar posSeek = new SeekBar(act);
        posSeek.setMax(100);
        posSeek.setProgress(selectedPosY[0]);
        imagePanel.addView(posSeek, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 6)));

        TextView scrimLbl = makeSectionLabel(act, "Dim Overlay (" + selectedScrim[0] + "%)", muted);
        imagePanel.addView(scrimLbl);
        SeekBar scrimSeek = new SeekBar(act);
        scrimSeek.setMax(65);
        scrimSeek.setProgress(selectedScrim[0]);
        imagePanel.addView(scrimSeek, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 6)));

        body.addView(imagePanel, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 10)));

        // --- Section 2: Accent & Tint Color ---
        TextView accentLabel = makeSectionLabel(act, "Accent & Tint Color", muted);
        body.addView(accentLabel, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, TablePopups.dp(act, 2), 0, TablePopups.dp(act, 6)));

        LinearLayout accentPanel = new LinearLayout(act);
        accentPanel.setOrientation(LinearLayout.VERTICAL);
        final View[] accentSwatches = new View[BetterTheme.PRESET_COLORS.length];
        EditText accentHexInput = makeHexEdit(act, fg, muted, chipBg, chipBorder, selectedAccent[0]);
        View accentPreviewDot = new View(act);
        body.addView(accentPanel, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 14)));

        // --- Footer actions ---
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
        body.addView(actions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Runnable[] refreshHolder = {null};
        final Runnable refreshAll = () -> {
            int acc = selectedAccent[0];
            int onAcc = BetterTheme.isColorLight(acc) ? 0xFF141418 : Color.WHITE;

            // Update mode tabs
            for (int i = 0; i < modeBtns.length; i++) {
                boolean active = (i == selectedHeaderMode[0]);
                modeBtns[i].setTextColor(active ? onAcc : fg);
                modeBtns[i].setBackground(TablePopups.roundedBox(
                    active ? acc : chipBg,
                    active ? acc : chipBorder,
                    TablePopups.dp(act, 10),
                    TablePopups.dp(act, 1)
                ));
            }
            solidPanel.setVisibility(selectedHeaderMode[0] == BetterTheme.HEADER_SOLID ? View.VISIBLE : View.GONE);
            imagePanel.setVisibility(selectedHeaderMode[0] == BetterTheme.HEADER_IMAGE ? View.VISIBLE : View.GONE);

            boolean hasImg = BetterTheme.getBannerBitmap(act) != null;
            matchAccentBtn.setVisibility(hasImg ? View.VISIBLE : View.GONE);
            clearImgBtn.setVisibility(hasImg ? View.VISIBLE : View.GONE);

            // Update preview strip
            if (selectedHeaderMode[0] == BetterTheme.HEADER_IMAGE && hasImg) {
                BetterTheme.BannerDrawable bd = new BetterTheme.BannerDrawable(
                    BetterTheme.getBannerBitmap(act), selectedPosY[0], selectedScrim[0], 0
                );
                previewStrip.setBackground(bd);
                previewTitle.setTextColor(Color.WHITE);
            } else {
                int barBg = (selectedHeaderMode[0] == BetterTheme.HEADER_SOLID)
                    ? selectedHeaderColor[0]
                    : (dark ? BetterTheme.DARK_HEADER : BetterTheme.LIGHT_HEADER);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(barBg);
                bg.setCornerRadius(TablePopups.dp(act, 12));
                bg.setStroke(TablePopups.dp(act, 1), chipBorder);
                previewStrip.setBackground(bg);
                previewTitle.setTextColor(BetterTheme.isColorLight(barBg) ? 0xFF1C1C22 : Color.WHITE);
            }
            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setColor(acc);
            pillBg.setCornerRadius(TablePopups.dp(act, 12));
            previewPill.setBackground(pillBg);
            previewPill.setTextColor(onAcc);

            // Update primary buttons
            applyBtn.setBackground(TablePopups.roundedBox(acc, acc, TablePopups.dp(act, 10), TablePopups.dp(act, 1)));
            applyBtn.setTextColor(onAcc);
            pickImgBtn.setBackground(TablePopups.roundedBox(acc, acc, TablePopups.dp(act, 10), TablePopups.dp(act, 1)));
            pickImgBtn.setTextColor(onAcc);

            refreshSwatches(act, dark, solidSwatches, solidPreviewDot, selectedHeaderColor[0]);
            refreshSwatches(act, dark, accentSwatches, accentPreviewDot, selectedAccent[0]);
        };
        refreshHolder[0] = refreshAll;

        // Wire swatch grids + hex listeners with live refresh
        buildSwatchSection(act, solidPanel, solidSwatches, solidPreviewDot, solidHexInput, selectedHeaderColor, refreshAll);
        buildSwatchSection(act, accentPanel, accentSwatches, accentPreviewDot, accentHexInput, selectedAccent, refreshAll);

        for (int i = 0; i < modeBtns.length; i++) {
            final int modeIdx = i;
            modeBtns[i].setOnClickListener(v -> {
                selectedHeaderMode[0] = modeIdx;
                refreshAll.run();
            });
        }

        posSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                selectedPosY[0] = progress;
                posLbl.setText("Vertical Position (" + progress + "%)");
                refreshAll.run();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        scrimSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                selectedScrim[0] = progress;
                scrimLbl.setText("Dim Overlay (" + progress + "%)");
                refreshAll.run();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        pickImgBtn.setOnClickListener(v -> launchBannerImagePicker(act, () -> {
            selectedHeaderMode[0] = BetterTheme.HEADER_IMAGE;
            refreshAll.run();
            pref.setSummary(buildAppearanceSummary());
        }));

        matchAccentBtn.setOnClickListener(v -> {
            int vib = BetterTheme.bannerVibrantAccent();
            selectedAccent[0] = vib;
            accentHexInput.setText(String.format(Locale.US, "#%06X", vib & 0x00FFFFFF));
            refreshAll.run();
        });

        clearImgBtn.setOnClickListener(v -> {
            BetterTheme.clearBanner(act);
            selectedHeaderMode[0] = BetterTheme.HEADER_ADAPTIVE;
            refreshAll.run();
            pref.setSummary(buildAppearanceSummary());
        });

        refreshAll.run();

        AlertDialog dialog = new AlertDialog.Builder(act)
            .setView(root)
            .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        resetBtn.setOnClickListener(v -> {
            BetterTheme.clearBanner(act);
            BetterTheme.setHeaderStyle(BetterTheme.HEADER_ADAPTIVE);
            BetterTheme.setHeaderSolidColor(BetterTheme.DEFAULT_ACCENT);
            BetterTheme.setBaseAccent(BetterTheme.DEFAULT_ACCENT);
            BetterTheme.updateBannerTuning(50, 22);
            pref.setSummary(buildAppearanceSummary());
            dialog.dismiss();
        });

        applyBtn.setOnClickListener(v -> {
            BetterTheme.setBaseAccent(selectedAccent[0]);
            BetterTheme.setHeaderSolidColor(selectedHeaderColor[0]);
            int finalMode = selectedHeaderMode[0];
            if (finalMode == BetterTheme.HEADER_IMAGE && BetterTheme.getBannerBitmap(act) == null) {
                finalMode = BetterTheme.HEADER_ADAPTIVE;
            }
            BetterTheme.setHeaderStyle(finalMode);
            BetterTheme.updateBannerTuning(selectedPosY[0], selectedScrim[0]);
            pref.setSummary(buildAppearanceSummary());
            dialog.dismiss();
        });

        dialog.show();
    }

    private static TextView makeSectionLabel(Context ctx, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return tv;
    }

    private static EditText makeHexEdit(Context ctx, int fg, int muted, int chipBg, int chipBorder, int initialColor) {
        EditText et = new EditText(ctx);
        et.setSingleLine(true);
        et.setTextColor(fg);
        et.setHintTextColor(muted);
        et.setHint("#7719AA");
        et.setTextSize(13.5f);
        et.setTypeface(Typeface.MONOSPACE);
        et.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        et.setText(String.format(Locale.US, "#%06X", initialColor & 0x00FFFFFF));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(chipBg);
        bg.setCornerRadius(TablePopups.dp(ctx, 10));
        bg.setStroke(TablePopups.dp(ctx, 1), chipBorder);
        et.setBackground(bg);
        et.setPadding(TablePopups.dp(ctx, 10), TablePopups.dp(ctx, 7), TablePopups.dp(ctx, 10), TablePopups.dp(ctx, 7));
        return et;
    }

    private static void buildSwatchSection(
        Activity act,
        LinearLayout parent,
        View[] swatchViews,
        View previewDot,
        EditText hexInput,
        int[] holder,
        Runnable onChanged
    ) {
        final boolean[] syncingHex = {false};
        int cols = 6;
        int swPx = TablePopups.dp(act, 34);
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
                    holder[0] = colorVal;
                    syncingHex[0] = true;
                    hexInput.setText(String.format(Locale.US, "#%06X", colorVal & 0x00FFFFFF));
                    hexInput.setSelection(hexInput.getText().length());
                    syncingHex[0] = false;
                    if (onChanged != null) onChanged.run();
                });
                swatchViews[idx] = sv;
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(swPx, swPx);
                if (c > 0) slp.setMarginStart(swGap);
                row.addView(sv, slp);
            }
            parent.addView(row, TablePopups.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, TablePopups.dp(act, 10)));
        }

        LinearLayout hexRow = new LinearLayout(act);
        hexRow.setOrientation(LinearLayout.HORIZONTAL);
        hexRow.setGravity(Gravity.CENTER_VERTICAL);
        int dotPx = TablePopups.dp(act, 28);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dotPx, dotPx);
        dotLp.setMarginEnd(TablePopups.dp(act, 10));
        if (previewDot.getParent() instanceof ViewGroup) {
            ((ViewGroup) previewDot.getParent()).removeView(previewDot);
        }
        if (hexInput.getParent() instanceof ViewGroup) {
            ((ViewGroup) hexInput.getParent()).removeView(hexInput);
        }
        hexRow.addView(previewDot, dotLp);
        hexRow.addView(hexInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(hexRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (onChanged != null) {
            hexInput.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override
                public void afterTextChanged(Editable s) {
                    if (syncingHex[0] || s == null) return;
                    String raw = s.toString().trim();
                    if (!raw.startsWith("#")) raw = "#" + raw;
                    if (raw.length() == 7) {
                        try {
                            holder[0] = Color.parseColor(raw) | 0xFF000000;
                            onChanged.run();
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
            });
        }
    }

    private static void refreshSwatches(Context ctx, boolean dark, View[] swatches, View previewDot, int selected) {
        GradientDrawable pBg = new GradientDrawable();
        pBg.setShape(GradientDrawable.OVAL);
        pBg.setColor(selected);
        pBg.setStroke(TablePopups.dp(ctx, 2), dark ? 0x66FFFFFF : 0x33000000);
        previewDot.setBackground(pBg);

        for (int i = 0; i < BetterTheme.PRESET_COLORS.length; i++) {
            View sv = swatches[i];
            if (sv == null) continue;
            int c = BetterTheme.PRESET_COLORS[i];
            boolean isSel = (c == selected);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(c);
            bg.setStroke(
                TablePopups.dp(ctx, isSel ? 3 : 1),
                isSel ? (dark ? Color.WHITE : 0xFF141418) : (dark ? 0x44FFFFFF : 0x26000000)
            );
            sv.setBackground(bg);
            sv.setScaleX(isSel ? 1.12f : 1f);
            sv.setScaleY(isSel ? 1.12f : 1f);
        }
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
