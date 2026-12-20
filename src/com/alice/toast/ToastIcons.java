package com.alice.toast;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Crisp 24x24 viewport vector icons drawn with Canvas so no res/drawable XML drift is introduced. */
final class ToastIcons {
    private static final int GRID = 0;
    private static final int APPS = 1;
    private static final int EXPORT = 2;
    private static final int FEEDBACK = 3;
    private static final int SEARCH = 4;
    private static final int CLOSE = 5;
    private static final int TUNE = 6;
    private static final int HEART = 7;
    private static final int HEART_FILLED = 8;
    private static final int REDRAW = 9;
    private static final int REFRESH = 10;
    private static final int CHEVRON = 11;
    private static final int TRASH = 12;
    private static final int RESTORE = 13;
    private static final int CHECK = 14;

    private ToastIcons() {}

    static Drawable grid(Context c, int sizeDp) { return make(c, GRID, sizeDp); }
    static Drawable apps(Context c, int sizeDp) { return make(c, APPS, sizeDp); }
    static Drawable export(Context c, int sizeDp) { return make(c, EXPORT, sizeDp); }
    static Drawable feedback(Context c, int sizeDp) { return make(c, FEEDBACK, sizeDp); }
    static Drawable search(Context c, int sizeDp) { return make(c, SEARCH, sizeDp); }
    static Drawable close(Context c, int sizeDp) { return make(c, CLOSE, sizeDp); }
    static Drawable tune(Context c, int sizeDp) { return make(c, TUNE, sizeDp); }
    static Drawable heart(Context c, int sizeDp, boolean filled) { return make(c, filled ? HEART_FILLED : HEART, sizeDp); }
    static Drawable redraw(Context c, int sizeDp) { return make(c, REDRAW, sizeDp); }
    static Drawable refresh(Context c, int sizeDp) { return make(c, REFRESH, sizeDp); }
    static Drawable chevron(Context c, int sizeDp) { return make(c, CHEVRON, sizeDp); }
    static Drawable trash(Context c, int sizeDp) { return make(c, TRASH, sizeDp); }
    static Drawable restore(Context c, int sizeDp) { return make(c, RESTORE, sizeDp); }
    static Drawable check(Context c, int sizeDp) { return make(c, CHECK, sizeDp); }

    private static Drawable make(Context c, int kind, int sizeDp) {
        return new IconDrawable(kind, ToastUi.dp(c, sizeDp));
    }

    private static final class IconDrawable extends Drawable {
        private final int kind;
        private final int sizePx;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private ColorStateList tint;
        private int color = ToastUi.INK;
        private int alpha = 255;

        IconDrawable(int kind, int sizePx) {
            this.kind = kind;
            this.sizePx = sizePx;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(1.9f);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            fill.setStyle(Paint.Style.FILL);
        }

        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

        @Override public void setAlpha(int alpha) {
            this.alpha = alpha;
            invalidateSelf();
        }

        @Override public void setColorFilter(ColorFilter filter) {
            stroke.setColorFilter(filter);
            fill.setColorFilter(filter);
            invalidateSelf();
        }

        @Override public void setTint(int tintColor) {
            tint = ColorStateList.valueOf(tintColor);
            color = tintColor;
            invalidateSelf();
        }

        @Override public void setTintList(ColorStateList list) {
            tint = list;
            if (list != null) {
                color = list.getColorForState(getState(), list.getDefaultColor());
            }
            invalidateSelf();
        }

        @Override public void setTintMode(PorterDuff.Mode mode) {
            invalidateSelf();
        }

        @Override public boolean isStateful() {
            return tint != null && tint.isStateful();
        }

        @Override protected boolean onStateChange(int[] state) {
            if (tint == null) return false;
            int next = tint.getColorForState(state, tint.getDefaultColor());
            if (next != color) {
                color = next;
                invalidateSelf();
                return true;
            }
            return false;
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            float scale = Math.min(b.width(), b.height()) / 24f;
            float dx = b.left + (b.width() - 24f * scale) / 2f;
            float dy = b.top + (b.height() - 24f * scale) / 2f;
            int finalAlpha = ((color >>> 24) * alpha) / 255;
            int argb = (finalAlpha << 24) | (color & 0x00ffffff);
            stroke.setColor(argb);
            fill.setColor(argb);

            canvas.save();
            canvas.translate(dx, dy);
            canvas.scale(scale, scale);
            path.reset();

            switch (kind) {
                case GRID:
                    roundBox(canvas, 3.5f, 3.5f, 10.5f, 10.5f, 2.2f);
                    roundBox(canvas, 13.5f, 3.5f, 20.5f, 10.5f, 2.2f);
                    roundBox(canvas, 3.5f, 13.5f, 10.5f, 20.5f, 2.2f);
                    roundBox(canvas, 13.5f, 13.5f, 20.5f, 20.5f, 2.2f);
                    break;
                case APPS:
                    roundBox(canvas, 6.2f, 2.8f, 17.8f, 21.2f, 2.6f);
                    canvas.drawLine(10.2f, 18.2f, 13.8f, 18.2f, stroke);
                    canvas.drawLine(9.5f, 7.5f, 14.5f, 7.5f, stroke);
                    canvas.drawLine(9.5f, 11.2f, 14.5f, 11.2f, stroke);
                    break;
                case EXPORT:
                    path.moveTo(12f, 3.5f);
                    path.lineTo(12f, 15.2f);
                    path.moveTo(7.5f, 11f);
                    path.lineTo(12f, 15.5f);
                    path.lineTo(16.5f, 11f);
                    path.moveTo(4f, 16.2f);
                    path.lineTo(4f, 18.8f);
                    path.quadTo(4f, 20.5f, 5.7f, 20.5f);
                    path.lineTo(18.3f, 20.5f);
                    path.quadTo(20f, 20.5f, 20f, 18.8f);
                    path.lineTo(20f, 16.2f);
                    canvas.drawPath(path, stroke);
                    break;
                case FEEDBACK:
                    path.moveTo(5f, 4.2f);
                    path.lineTo(19f, 4.2f);
                    path.quadTo(20.8f, 4.2f, 20.8f, 6f);
                    path.lineTo(20.8f, 15f);
                    path.quadTo(20.8f, 16.8f, 19f, 16.8f);
                    path.lineTo(9.5f, 16.8f);
                    path.lineTo(4.6f, 20.4f);
                    path.lineTo(4.6f, 16.8f);
                    path.quadTo(3.2f, 16.5f, 3.2f, 15f);
                    path.lineTo(3.2f, 6f);
                    path.quadTo(3.2f, 4.2f, 5f, 4.2f);
                    canvas.drawPath(path, stroke);
                    canvas.drawLine(8f, 9f, 16f, 9f, stroke);
                    canvas.drawLine(8f, 12.6f, 13.5f, 12.6f, stroke);
                    break;
                case SEARCH:
                    canvas.drawCircle(10.8f, 10.8f, 6.4f, stroke);
                    canvas.drawLine(15.6f, 15.6f, 20.4f, 20.4f, stroke);
                    break;
                case CLOSE:
                    canvas.drawLine(6f, 6f, 18f, 18f, stroke);
                    canvas.drawLine(18f, 6f, 6f, 18f, stroke);
                    break;
                case TUNE:
                    canvas.drawLine(4f, 7f, 20f, 7f, stroke);
                    canvas.drawLine(4f, 12f, 20f, 12f, stroke);
                    canvas.drawLine(4f, 17f, 20f, 17f, stroke);
                    drawKnob(canvas, 9f, 7f);
                    drawKnob(canvas, 15.5f, 12f);
                    drawKnob(canvas, 10.5f, 17f);
                    break;
                case HEART:
                case HEART_FILLED:
                    path.moveTo(12f, 20f);
                    path.cubicTo(6.5f, 16.1f, 3.2f, 12.8f, 3.2f, 8.9f);
                    path.cubicTo(3.2f, 6f, 5.4f, 4f, 8.1f, 4f);
                    path.cubicTo(9.9f, 4f, 11.2f, 5f, 12f, 6.4f);
                    path.cubicTo(12.8f, 5f, 14.1f, 4f, 15.9f, 4f);
                    path.cubicTo(18.6f, 4f, 20.8f, 6f, 20.8f, 8.9f);
                    path.cubicTo(20.8f, 12.8f, 17.5f, 16.1f, 12f, 20f);
                    path.close();
                    if (kind == HEART_FILLED) canvas.drawPath(path, fill);
                    else canvas.drawPath(path, stroke);
                    break;
                case REDRAW:
                    path.moveTo(4.2f, 19.8f);
                    path.lineTo(5.2f, 15.4f);
                    path.lineTo(15.6f, 5f);
                    path.quadTo(17.1f, 3.5f, 18.6f, 5f);
                    path.lineTo(19f, 5.4f);
                    path.quadTo(20.5f, 6.9f, 19f, 8.4f);
                    path.lineTo(8.6f, 18.8f);
                    path.close();
                    canvas.drawPath(path, stroke);
                    canvas.drawLine(13.6f, 7f, 17f, 10.4f, stroke);
                    break;
                case REFRESH:
                    rect.set(4.5f, 4.5f, 19.5f, 19.5f);
                    canvas.drawArc(rect, -60f, 285f, false, stroke);
                    path.moveTo(15.5f, 3.8f);
                    path.lineTo(18.8f, 6.6f);
                    path.lineTo(15f, 9.2f);
                    canvas.drawPath(path, stroke);
                    break;
                case CHEVRON:
                    path.moveTo(9.5f, 6f);
                    path.lineTo(15.5f, 12f);
                    path.lineTo(9.5f, 18f);
                    canvas.drawPath(path, stroke);
                    break;
                case TRASH:
                    canvas.drawLine(4.5f, 6.8f, 19.5f, 6.8f, stroke);
                    path.moveTo(9f, 6.8f);
                    path.lineTo(9.6f, 4.2f);
                    path.lineTo(14.4f, 4.2f);
                    path.lineTo(15f, 6.8f);
                    canvas.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(6.5f, 6.8f);
                    path.lineTo(7.4f, 19.4f);
                    path.quadTo(7.5f, 20.5f, 8.7f, 20.5f);
                    path.lineTo(15.3f, 20.5f);
                    path.quadTo(16.5f, 20.5f, 16.6f, 19.4f);
                    path.lineTo(17.5f, 6.8f);
                    canvas.drawPath(path, stroke);
                    canvas.drawLine(10.4f, 11f, 10.4f, 16.5f, stroke);
                    canvas.drawLine(13.6f, 11f, 13.6f, 16.5f, stroke);
                    break;
                case RESTORE:
                    rect.set(5f, 5f, 19f, 19f);
                    canvas.drawArc(rect, 210f, 290f, false, stroke);
                    path.moveTo(4.2f, 6.8f);
                    path.lineTo(5.6f, 11f);
                    path.lineTo(9.6f, 9.6f);
                    canvas.drawPath(path, stroke);
                    break;
                case CHECK:
                    path.moveTo(5f, 12.5f);
                    path.lineTo(9.8f, 17.2f);
                    path.lineTo(19f, 7.2f);
                    canvas.drawPath(path, stroke);
                    break;
                default:
                    break;
            }
            canvas.restore();
        }

        private void roundBox(Canvas canvas, float l, float t, float r, float b, float radius) {
            rect.set(l, t, r, b);
            canvas.drawRoundRect(rect, radius, radius, stroke);
        }

        private void drawKnob(Canvas canvas, float cx, float cy) {
            int saved = fill.getColor();
            fill.setColor((alpha << 24) | (ToastUi.MILK & 0x00ffffff));
            canvas.drawCircle(cx, cy, 2.2f, fill);
            fill.setColor(saved);
            canvas.drawCircle(cx, cy, 2.2f, stroke);
        }
    }
}
