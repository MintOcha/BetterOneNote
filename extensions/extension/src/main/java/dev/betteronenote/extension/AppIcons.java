package dev.betteronenote.extension;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Single icon entry point for BetterOneNote. Resolves icons from OneNote's bundled
 * Fluent icon pack whenever an equivalent exists, falling back to a small custom
 * canvas glyph only for stylised drawing-tool and colour-bar icons.
 */
public final class AppIcons {
    public enum Kind {
        FONT_COLOR,
        HIGHLIGHT,
        TABLE,
        ROW_ABOVE,
        ROW_BELOW,
        COL_LEFT,
        COL_RIGHT,
        DEL_ROW,
        DEL_COL,
        SHADING,
        BORDERS,
        TRASH,
        CALENDAR,
        ZOOM_OUT,
        ZOOM_IN,
        STOP_DRAW,
        PEN_TOOL,
        HIGHLIGHTER_TOOL,
        ERASER_TOOL,
        LASSO_TOOL,
        SHAPES_TOOL,
        PLUS,
        NEW_PAGE,
        SHARE,
        CHEVRON_UP,
        CHEVRON_DOWN
    }

    private static final ConcurrentHashMap<String, Integer> RESOURCE_IDS = new ConcurrentHashMap<>();

    private AppIcons() {}

    public static Drawable create(Context ctx, Kind kind, int sizeDp, int fgColor, int accentColor) {
        if (ctx == null) return null;
        String iconName = packName(kind);
        if (iconName != null) {
            Drawable pack = drawable(ctx, iconName, sizeDp, fgColor);
            if (pack != null) return pack;
        }
        return CustomIcon.create(ctx, kind, sizeDp, fgColor, accentColor);
    }

    public static Drawable createSyncIcon(Context ctx, int syncState, int sizeDp, boolean dark) {
        if (ctx == null) return null;
        int tint = BetterTheme.syncColor(syncState, dark);
        String iconName;
        switch (syncState) {
            case BetterPageBridge.SYNC_ACTIVE:
                iconName = "ic_fluent_arrow_sync_24_regular";
                break;
            case BetterPageBridge.SYNC_PENDING:
                iconName = "ic_fluent_cloud_24_regular";
                break;
            case BetterPageBridge.SYNC_ERROR:
                iconName = "ic_fluent_cloud_error_16_regular";
                break;
            case BetterPageBridge.SYNC_CONFLICT:
                iconName = "ic_fluent_warning_24_regular";
                break;
            case BetterPageBridge.SYNC_OFFLINE:
                iconName = "ic_fluent_wifi_warning_32_regular";
                break;
            case BetterPageBridge.SYNC_READ_ONLY:
                iconName = "ic_fluent_lock_closed_20_regular";
                break;
            case BetterPageBridge.SYNC_LOCAL:
                iconName = "ic_fluent_notepad_24_regular";
                break;
            default:
                iconName = "ic_fluent_checkmark_circle_24_regular";
                break;
        }
        Drawable d = drawable(ctx, iconName, sizeDp, tint);
        if (d == null) d = drawable(ctx, "ic_fluent_cloud_24_regular", sizeDp, tint);
        return d;
    }

    /** Loads any drawable from the host package's icon pack, sized in dp and optionally tinted. */
    public static Drawable drawable(Context ctx, String name, int sizeDp, int tint) {
        if (ctx == null || name == null || name.isEmpty()) return null;
        Integer cached = RESOURCE_IDS.get(name);
        if (cached == null) {
            int resId = ctx.getResources().getIdentifier(name, "drawable", ctx.getPackageName());
            cached = resId;
            RESOURCE_IDS.put(name, resId);
        }
        int id = cached;
        if (id == 0) return null;
        try {
            Drawable d = ctx.getDrawable(id);
            if (d == null) return null;
            Drawable mut = d.mutate();
            int px = BetterTheme.dp(ctx, sizeDp);
            mut.setBounds(0, 0, px, px);
            if (tint != 0) mut.setTint(tint);
            return mut;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String packName(Kind kind) {
        if (kind == null) return null;
        switch (kind) {
            case TABLE:
                return "ic_fluent_table_24_regular";
            case ROW_ABOVE:
                return "ic_fluent_table_stack_above_24_regular";
            case ROW_BELOW:
                return "ic_fluent_table_stack_below_24_regular";
            case COL_LEFT:
                return "ic_fluent_table_stack_left_24_regular";
            case COL_RIGHT:
                return "ic_fluent_table_stack_right_24_regular";
            case DEL_ROW:
                return "ic_fluent_table_delete_row_24_regular";
            case DEL_COL:
                return "ic_fluent_table_column_delete_24_regular";
            case SHADING:
                return "ic_fluent_paint_brush_24_regular";
            case BORDERS:
                return "ic_fluent_grid_24_regular";
            case TRASH:
                return "ic_fluent_table_dismiss_24_regular";
            case CALENDAR:
                return "ic_fluent_calendar_ltr_24_regular";
            case STOP_DRAW:
                return "ic_fluent_text_edit_style_24_regular";
            case PLUS:
                return "ic_fluent_add_24_regular";
            case NEW_PAGE:
                return "ic_fluent_document_one_page_24_regular";
            case SHARE:
                return "ic_fluent_share_24_regular";
            case CHEVRON_UP:
                return "ic_fluent_chevron_up_16_regular";
            case CHEVRON_DOWN:
                return "ic_fluent_chevron_down_16_regular";
            default:
                return null;
        }
    }

    /** Custom canvas glyphs for icons that need coloured accents or have no pack equivalent. */
    private static final class CustomIcon extends Drawable {
        private final Kind kind;
        private final int size;
        private int fgColor;
        private final int accentColor;

        private CustomIcon(Kind kind, int size, int fgColor, int accentColor) {
            this.kind = kind;
            this.size = size;
            this.fgColor = fgColor;
            this.accentColor = accentColor;
        }

        static Drawable create(Context ctx, Kind kind, int sizeDp, int fgColor, int accentColor) {
            int px = BetterTheme.dp(ctx, sizeDp);
            CustomIcon icon = new CustomIcon(kind, px, fgColor, accentColor);
            icon.setBounds(0, 0, px, px);
            return icon;
        }

        @Override
        public void setTint(int tintColor) {
            this.fgColor = tintColor;
            invalidateSelf();
        }

        @Override
        public int getIntrinsicWidth() { return size; }

        @Override
        public int getIntrinsicHeight() { return size; }

        @Override
        public void draw(Canvas c) {
            float s = getBounds().width() > 0 ? getBounds().width() : size;
            c.save();
            c.translate(getBounds().left, getBounds().top);

            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setStrokeWidth(s * 0.088f);
            stroke.setColor(fgColor);

            Paint accent = new Paint(Paint.ANTI_ALIAS_FLAG);
            accent.setStyle(Paint.Style.FILL);
            accent.setColor(accentColor);

            boolean darkMode = isLightFg(fgColor);

            switch (kind) {
                case FONT_COLOR: {
                    Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
                    txt.setColor(fgColor);
                    txt.setTextAlign(Paint.Align.CENTER);
                    txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    txt.setTextSize(s * 0.68f);
                    c.drawText("A", s * 0.50f, s * 0.66f, txt);
                    c.drawRoundRect(new RectF(s * 0.14f, s * 0.77f, s * 0.86f, s * 0.92f), s * 0.06f, s * 0.06f, accent);
                    break;
                }
                case HIGHLIGHT: {
                    Path nib = new Path();
                    nib.moveTo(s * 0.54f, s * 0.14f);
                    nib.lineTo(s * 0.80f, s * 0.40f);
                    nib.lineTo(s * 0.42f, s * 0.74f);
                    nib.lineTo(s * 0.22f, s * 0.70f);
                    nib.lineTo(s * 0.26f, s * 0.50f);
                    nib.close();
                    c.drawPath(nib, stroke);
                    c.drawRoundRect(new RectF(s * 0.14f, s * 0.80f, s * 0.86f, s * 0.93f), s * 0.06f, s * 0.06f, accent);
                    break;
                }
                case ZOOM_OUT: {
                    c.drawCircle(s * 0.44f, s * 0.44f, s * 0.26f, stroke);
                    c.drawLine(s * 0.64f, s * 0.64f, s * 0.84f, s * 0.84f, stroke);
                    c.drawLine(s * 0.33f, s * 0.44f, s * 0.55f, s * 0.44f, stroke);
                    break;
                }
                case ZOOM_IN: {
                    c.drawCircle(s * 0.44f, s * 0.44f, s * 0.26f, stroke);
                    c.drawLine(s * 0.64f, s * 0.64f, s * 0.84f, s * 0.84f, stroke);
                    c.drawLine(s * 0.33f, s * 0.44f, s * 0.55f, s * 0.44f, stroke);
                    c.drawLine(s * 0.44f, s * 0.33f, s * 0.44f, s * 0.55f, stroke);
                    break;
                }
                case PEN_TOOL: {
                    Paint barrelFill = new Paint(Paint.ANTI_ALIAS_FLAG);
                    barrelFill.setStyle(Paint.Style.FILL);
                    barrelFill.setColor(darkMode ? 0xFFE6E6F0 : 0xFFFFFFFF);

                    Paint barrelOutline = new Paint(stroke);
                    barrelOutline.setStrokeWidth(s * 0.068f);
                    barrelOutline.setColor(darkMode ? 0xFFFFFFFF : 0xFF282832);

                    Paint tipFill = new Paint(Paint.ANTI_ALIAS_FLAG);
                    tipFill.setStyle(Paint.Style.FILL);
                    tipFill.setColor(accentColor | 0xFF000000);

                    Path body = new Path();
                    body.moveTo(s * 0.50f, s * 0.08f);
                    body.lineTo(s * 0.68f, s * 0.36f);
                    body.lineTo(s * 0.68f, s * 0.90f);
                    body.lineTo(s * 0.32f, s * 0.90f);
                    body.lineTo(s * 0.32f, s * 0.36f);
                    body.close();
                    c.drawPath(body, barrelFill);

                    Path tip = new Path();
                    tip.moveTo(s * 0.50f, s * 0.08f);
                    tip.lineTo(s * 0.64f, s * 0.30f);
                    tip.lineTo(s * 0.36f, s * 0.30f);
                    tip.close();
                    c.drawPath(tip, tipFill);
                    c.drawRect(s * 0.32f, s * 0.42f, s * 0.68f, s * 0.60f, tipFill);
                    c.drawPath(body, barrelOutline);
                    break;
                }
                case HIGHLIGHTER_TOOL: {
                    Paint barrelFill = new Paint(Paint.ANTI_ALIAS_FLAG);
                    barrelFill.setStyle(Paint.Style.FILL);
                    barrelFill.setColor(darkMode ? 0xFFE6E6F0 : 0xFFFFFFFF);

                    Paint barrelOutline = new Paint(stroke);
                    barrelOutline.setStrokeWidth(s * 0.068f);
                    barrelOutline.setColor(darkMode ? 0xFFFFFFFF : 0xFF282832);

                    Paint tipFill = new Paint(Paint.ANTI_ALIAS_FLAG);
                    tipFill.setStyle(Paint.Style.FILL);
                    tipFill.setColor(accentColor | 0xFF000000);

                    Path chisel = new Path();
                    chisel.moveTo(s * 0.38f, s * 0.16f);
                    chisel.lineTo(s * 0.64f, s * 0.08f);
                    chisel.lineTo(s * 0.64f, s * 0.32f);
                    chisel.lineTo(s * 0.38f, s * 0.32f);
                    chisel.close();
                    c.drawPath(chisel, tipFill);

                    Path body = new Path();
                    body.moveTo(s * 0.36f, s * 0.32f);
                    body.lineTo(s * 0.64f, s * 0.32f);
                    body.lineTo(s * 0.72f, s * 0.44f);
                    body.lineTo(s * 0.72f, s * 0.90f);
                    body.lineTo(s * 0.28f, s * 0.90f);
                    body.lineTo(s * 0.28f, s * 0.44f);
                    body.close();
                    c.drawPath(body, barrelFill);
                    c.drawRect(s * 0.28f, s * 0.48f, s * 0.72f, s * 0.66f, tipFill);
                    c.drawPath(body, barrelOutline);
                    break;
                }
                case ERASER_TOOL: {
                    Paint pink = new Paint(Paint.ANTI_ALIAS_FLAG);
                    pink.setStyle(Paint.Style.FILL);
                    pink.setColor(0xFFF5A9C7);
                    Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
                    white.setStyle(Paint.Style.FILL);
                    white.setColor(darkMode ? 0xFFE6E6F0 : 0xFFFFFFFF);
                    Path body = new Path();
                    body.moveTo(s * 0.48f, s * 0.16f);
                    body.lineTo(s * 0.82f, s * 0.50f);
                    body.lineTo(s * 0.48f, s * 0.84f);
                    body.lineTo(s * 0.26f, s * 0.84f);
                    body.lineTo(s * 0.14f, s * 0.72f);
                    body.lineTo(s * 0.14f, s * 0.50f);
                    body.close();
                    c.drawPath(body, white);
                    Path top = new Path();
                    top.moveTo(s * 0.48f, s * 0.16f);
                    top.lineTo(s * 0.82f, s * 0.50f);
                    top.lineTo(s * 0.56f, s * 0.76f);
                    top.lineTo(s * 0.22f, s * 0.42f);
                    top.close();
                    c.drawPath(top, pink);
                    c.drawPath(body, stroke);
                    c.drawLine(s * 0.30f, s * 0.34f, s * 0.64f, s * 0.68f, stroke);
                    break;
                }
                case LASSO_TOOL: {
                    Paint dash = new Paint(stroke);
                    dash.setPathEffect(new android.graphics.DashPathEffect(new float[]{s * 0.14f, s * 0.10f}, 0f));
                    c.drawOval(new RectF(s * 0.16f, s * 0.18f, s * 0.84f, s * 0.72f), dash);
                    c.drawCircle(s * 0.66f, s * 0.76f, s * 0.08f, stroke);
                    break;
                }
                case SHAPES_TOOL: {
                    c.drawCircle(s * 0.38f, s * 0.40f, s * 0.22f, stroke);
                    c.drawRoundRect(new RectF(s * 0.46f, s * 0.46f, s * 0.84f, s * 0.84f), s * 0.07f, s * 0.07f, stroke);
                    break;
                }
                default:
                    break;
            }

            c.restore();
        }

        private static boolean isLightFg(int fg) {
            int r = (fg >>> 16) & 0xFF;
            int g = (fg >>> 8) & 0xFF;
            int b = fg & 0xFF;
            return (r * 299 + g * 587 + b * 114) > 128000;
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
