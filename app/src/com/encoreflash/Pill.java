package com.encoreflash;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** An on/off switch drawn as a pill with a sliding knob. */
final class Pill extends View {
    interface Listener {
        void onChange(boolean on);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int onColor, offColor;
    private boolean on;
    private float pos;
    private Listener listener;

    Pill(Context c, boolean on, int onColor, int offColor) {
        super(c);
        this.on = on;
        this.pos = on ? 1 : 0;
        this.onColor = onColor;
        this.offColor = offColor;
        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> toggle());
    }

    void setListener(Listener l) {
        listener = l;
    }

    void toggle() {
        on = !on;
        ValueAnimator a = ValueAnimator.ofFloat(pos, on ? 1 : 0);
        a.setDuration(160);
        a.addUpdateListener(x -> {
            pos = (Float) x.getAnimatedValue();
            invalidate();
        });
        a.start();
        if (listener != null) listener.onChange(on);
    }

    @Override
    protected void onMeasure(int w, int h) {
        float d = getResources().getDisplayMetrics().density;
        setMeasuredDimension(Math.round(50 * d), Math.round(30 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = h / 2, d = getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(mix(offColor, onColor, pos));
        rect.set(0, 0, w, h);
        c.drawRoundRect(rect, r, r, paint);
        if (isFocused()) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * d);
            paint.setColor(0xFFF2F3F5);
            c.drawRoundRect(rect, r, r, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(mix(0xFFB7BDC8, 0xFFFFFFFF, pos));
        c.drawCircle(r + pos * (w - 2 * r), r, r - 3 * d, paint);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
