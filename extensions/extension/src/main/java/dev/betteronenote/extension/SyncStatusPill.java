package dev.betteronenote.extension;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

/**
 * Android-style floating Liquid Glass sync pill anchored near the bottom-center of the page canvas.
 * Shows the official Fluent UI sync icon alongside concise status text, supports one-tap sync
 * (when uncommitted changes exist) or error/status inspection on click or hover.
 */
public final class SyncStatusPill {
    private static final long AUTO_HIDE_SYNCED_MS = 2200L;
    private static final long HOVER_OPEN_DELAY_MS = 180L;

    private final Activity activity;
    private final FrameLayout rootContent;
    private final ViewGroup canvasLayout;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final LinearLayout container;
    private final ImageView iconView;
    private final TextView labelView;
    private final TextView dismissBtn;

    private ObjectAnimator spinAnimator;
    private PopupWindow hoverPopup;
    private PopupWindow clickPopup;

    private boolean attached = false;
    private boolean ribbonVisible = false;
    private boolean userDismissed = false;
    private int lastState = -1;
    private boolean lastDark = false;
    private boolean darkInitialized = false;

    private int cachedCanvasLeft = Integer.MIN_VALUE;
    private int cachedCanvasBottom = Integer.MIN_VALUE;
    private int cachedCanvasW = -1;
    private boolean cachedProgressVisible = false;
    private boolean positionDirty = true;
    private float targetY = 0f;

    private final Runnable autoHideTask = this::fadeOutAndHide;
    private final Runnable openHoverTask = this::openHoverPreview;

    private void openHoverPreview() {
        if (!attached || container.getVisibility() != View.VISIBLE) return;
        if (clickPopup != null && clickPopup.isShowing()) return;
        dismissHoverPopup();
        hoverPopup = SyncStatusPopup.show(activity, container, true, true);
    }

    public SyncStatusPill(Activity activity, FrameLayout rootContent, ViewGroup canvasLayout) {
        this.activity = activity;
        this.rootContent = rootContent;
        this.canvasLayout = canvasLayout;

        this.container = new LinearLayout(activity);
        this.container.setOrientation(LinearLayout.HORIZONTAL);
        this.container.setGravity(Gravity.CENTER_VERTICAL);
        this.container.setClipToOutline(true);
        this.container.setElevation(dp(10));
        this.container.setPadding(dp(13), dp(7), dp(13), dp(7));
        this.container.setVisibility(View.GONE);
        this.container.setAlpha(0f);

        this.iconView = new ImageView(activity);
        int iconPx = dp(18);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconPx, iconPx);
        iconLp.setMarginEnd(dp(8));
        this.container.addView(this.iconView, iconLp);

        this.labelView = new TextView(activity);
        this.labelView.setTextSize(12.5f);
        this.labelView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        this.labelView.setSingleLine(true);
        this.labelView.setEllipsize(TextUtils.TruncateAt.END);
        this.labelView.setMaxWidth(dp(260));
        this.container.addView(this.labelView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        this.dismissBtn = new TextView(activity);
        this.dismissBtn.setText("×");
        this.dismissBtn.setTextSize(16f);
        this.dismissBtn.setGravity(Gravity.CENTER);
        this.dismissBtn.setPadding(dp(10), 0, dp(2), 0);
        this.dismissBtn.setOnClickListener(v -> {
            userDismissed = true;
            dismissHoverPopup();
            fadeOutAndHide();
        });
        this.container.addView(this.dismissBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        this.container.setOnClickListener(v -> {
            dismissHoverPopup();
            int cur = BetterPageBridge.getSyncState();
            if (cur == BetterPageBridge.SYNC_PENDING) {
                BetterPageBridge.triggerManualSync(activity);
                return;
            }
            dismissClickPopup();
            clickPopup = SyncStatusPopup.show(activity, v, true, false);
        });

        this.container.setOnHoverListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_ENTER) {
                main.removeCallbacks(openHoverTask);
                main.postDelayed(openHoverTask, HOVER_OPEN_DELAY_MS);
            } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                main.removeCallbacks(openHoverTask);
                dismissHoverPopup();
            }
            return false;
        });

        applyThemeIfNeeded();
    }

    public void attach() {
        if (attached) return;
        rootContent.addView(container, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        attached = true;
        positionDirty = true;
    }

    public void detach() {
        main.removeCallbacks(autoHideTask);
        main.removeCallbacks(openHoverTask);
        stopSpin();
        dismissHoverPopup();
        dismissClickPopup();
        if (attached && container.getParent() instanceof ViewGroup) {
            ((ViewGroup) container.getParent()).removeView(container);
        }
        attached = false;
    }

    public void setRibbonVisible(boolean visible) {
        if (ribbonVisible == visible) return;
        ribbonVisible = visible;
        if (!visible) {
            main.removeCallbacks(autoHideTask);
            main.removeCallbacks(openHoverTask);
            dismissHoverPopup();
            dismissClickPopup();
            stopSpin();
            container.animate().cancel();
            container.setVisibility(View.GONE);
            container.setAlpha(0f);
        } else {
            onSyncStateChanged(BetterPageBridge.getSyncState(), false);
        }
    }

    public void onSyncStateChanged(int state, boolean isLiveEvent) {
        if (!attached) return;
        applyThemeIfNeeded();
        int prev = lastState;
        boolean stateChanged = (prev != state);
        lastState = state;
        if (stateChanged) {
            userDismissed = false;
        }

        main.removeCallbacks(autoHideTask);
        BetterPageBridge.SyncSnapshot snap = BetterPageBridge.getSyncSnapshot(activity);
        boolean dark = TablePopups.isDark(activity);

        stopSpin();
        iconView.setImageDrawable(FluentIcons.createSyncIcon(activity, state, 18, dark));
        labelView.setText(snap.pillText);
        container.setTooltipText(snap.detail);
        container.setContentDescription(snap.pillText);

        boolean allowDismiss = (state != BetterPageBridge.SYNC_ACTIVE && state != BetterPageBridge.SYNC_OK);
        dismissBtn.setVisibility(allowDismiss ? View.VISIBLE : View.GONE);

        if (state == BetterPageBridge.SYNC_ACTIVE) {
            spinAnimator = ObjectAnimator.ofFloat(iconView, View.ROTATION, 0f, 360f);
            spinAnimator.setDuration(950L);
            spinAnimator.setRepeatCount(ValueAnimator.INFINITE);
            spinAnimator.setInterpolator(new LinearInterpolator());
            spinAnimator.start();
        }

        if (!ribbonVisible) return;

        if (state == BetterPageBridge.SYNC_OK) {
            // Only show the brief "Synced" confirmation pill right after a real sync finishes.
            boolean showConfirmation = isLiveEvent && (prev == BetterPageBridge.SYNC_ACTIVE || prev == BetterPageBridge.SYNC_PENDING);
            if (showConfirmation) {
                showPill();
                main.postDelayed(autoHideTask, AUTO_HIDE_SYNCED_MS);
            } else {
                fadeOutAndHide();
            }
            return;
        }

        if (!userDismissed) {
            showPill();
        }
    }

    public void reposition() {
        if (!attached || !ribbonVisible || container.getVisibility() != View.VISIBLE) return;
        applyThemeIfNeeded();

        int[] canvasLoc = new int[2];
        int[] rootLoc = new int[2];
        canvasLayout.getLocationInWindow(canvasLoc);
        rootContent.getLocationInWindow(rootLoc);

        int relLeft = canvasLoc[0] - rootLoc[0];
        int relBottom = (canvasLoc[1] - rootLoc[1]) + canvasLayout.getHeight();
        int canvasW = canvasLayout.getWidth();
        boolean progressVis = BetterChrome.isProgressPillVisible();
        if (canvasW <= 0) return;

        if (!positionDirty
            && relLeft == cachedCanvasLeft
            && relBottom == cachedCanvasBottom
            && canvasW == cachedCanvasW
            && progressVis == cachedProgressVisible) {
            return;
        }
        cachedCanvasLeft = relLeft;
        cachedCanvasBottom = relBottom;
        cachedCanvasW = canvasW;
        cachedProgressVisible = progressVis;
        positionDirty = false;

        int maxW = Math.max(dp(180), canvasW - dp(32));
        container.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(dp(44), View.MeasureSpec.AT_MOST)
        );
        int pw = Math.min(container.getMeasuredWidth(), maxW);
        int ph = container.getMeasuredHeight();
        int bottomOffset = dp(progressVis ? 74 : 20);
        targetY = Math.max(dp(64), relBottom - ph - bottomOffset);
        container.setX(relLeft + (canvasW - pw) / 2f);
        container.setY(targetY);
    }

    private void showPill() {
        positionDirty = true;
        boolean wasHidden = container.getVisibility() != View.VISIBLE;
        if (wasHidden) {
            container.setVisibility(View.VISIBLE);
            container.setAlpha(0f);
        }
        reposition();
        container.animate().cancel();
        if (wasHidden) {
            container.setY(targetY + dp(8));
        }
        container.animate().alpha(1f).y(targetY).setDuration(160L).start();
    }

    private void fadeOutAndHide() {
        if (container.getVisibility() != View.VISIBLE) return;
        container.animate().cancel();
        container.animate()
            .alpha(0f)
            .y(targetY + dp(6))
            .setDuration(180L)
            .withEndAction(() -> {
                stopSpin();
                container.setVisibility(View.GONE);
            })
            .start();
    }

    private void applyThemeIfNeeded() {
        boolean dark = TablePopups.isDark(activity);
        if (darkInitialized && lastDark == dark) return;
        darkInitialized = true;
        lastDark = dark;
        container.setBackground(new LiquidGlassDrawable(activity, dark, LiquidGlassDrawable.Variant.POPUP, 22f));
        labelView.setTextColor(dark ? 0xFFF2F2F8 : 0xFF1A1A20);
        dismissBtn.setTextColor(dark ? 0xFFA2A2B2 : 0xFF606070);
    }

    private void stopSpin() {
        if (spinAnimator != null) {
            spinAnimator.cancel();
            spinAnimator = null;
        }
        iconView.setRotation(0f);
    }

    private void dismissHoverPopup() {
        if (hoverPopup != null) {
            try { hoverPopup.dismiss(); } catch (Throwable ignored) {}
            hoverPopup = null;
        }
    }

    private void dismissClickPopup() {
        if (clickPopup != null) {
            try { clickPopup.dismiss(); } catch (Throwable ignored) {}
            clickPopup = null;
        }
    }

    private int dp(int v) {
        return TablePopups.dp(activity, v);
    }
}
