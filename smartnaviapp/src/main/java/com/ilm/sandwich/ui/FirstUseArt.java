package com.ilm.sandwich.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 3.0.0 first-use pictures, drawn in code so they stay sharp on every screen.
 * kind 0 = a row of green footprints walking up ("steps"),
 * kind 1 = a car with a red line through it ("not in a car"),
 * kind 2 = a location pin (location screen).
 * Set it in XML with android:tag="steps" / "car" / "pin".
 */
public class FirstUseArt extends View {

    private static final int GREEN = 0xFF86B530;
    private static final int GREEN_D = 0xFF5E8C1A;
    private static final int RED = 0xFFD0453A;
    private static final int CAR = 0xFF8A5A12;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF oval = new RectF();

    public FirstUseArt(Context context) {
        super(context);
    }

    public FirstUseArt(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    private int kind() {
        Object t = getTag();
        if ("car".equals(t)) return 1;
        if ("pin".equals(t)) return 2;
        return 0;
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        float d = getResources().getDisplayMetrics().density;
        switch (kind()) {
            case 1:
                drawCar(cv, Math.min(getWidth(), getHeight()) * 0.82f);
                break;
            case 2:
                drawPin(cv, Math.min(getWidth(), getHeight()) * 0.9f);
                break;
            default:
                drawSteps(cv, d);
        }
    }

    private void drawSteps(Canvas cv, float d) {
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 6; i++) {
            float x = getWidth() / 2f + (i % 2 == 0 ? -16 : 16) * d;
            float y = getHeight() - (14 + i * 26) * d;
            if (y < 14 * d) break;
            p.setColor(i == 5 ? GREEN_D : GREEN);
            oval.set(x - 8 * d, y - 13 * d, x + 8 * d, y + 9 * d);
            cv.drawOval(oval, p);
            cv.drawCircle(x, y + 15 * d, 6 * d, p);
        }
    }

    private float ox, oy, s;

    private float X(float v) {
        return ox + v * s;
    }

    private float Y(float v) {
        return oy + v * s;
    }

    private void drawCar(Canvas cv, float size) {
        s = size;
        ox = (getWidth() - s) / 2f;
        oy = (getHeight() - s) / 2f;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.FILL);
        p.setColor(CAR);
        path.reset();
        path.moveTo(X(0.06f), Y(0.70f));
        path.lineTo(X(0.06f), Y(0.54f));
        path.lineTo(X(0.22f), Y(0.50f));
        path.lineTo(X(0.34f), Y(0.32f));
        path.lineTo(X(0.70f), Y(0.32f));
        path.lineTo(X(0.82f), Y(0.50f));
        path.lineTo(X(0.94f), Y(0.54f));
        path.lineTo(X(0.94f), Y(0.70f));
        path.close();
        cv.drawPath(path, p);
        p.setColor(0xFFFFFFFF);
        path.reset();
        path.moveTo(X(0.30f), Y(0.50f));
        path.lineTo(X(0.38f), Y(0.38f));
        path.lineTo(X(0.66f), Y(0.38f));
        path.lineTo(X(0.74f), Y(0.50f));
        path.close();
        cv.drawPath(path, p);
        p.setColor(CAR);
        cv.drawCircle(X(0.26f), Y(0.72f), s * 0.10f, p);
        cv.drawCircle(X(0.74f), Y(0.72f), s * 0.10f, p);
        p.setColor(0xFFFFFFFF);
        cv.drawCircle(X(0.26f), Y(0.72f), s * 0.04f, p);
        cv.drawCircle(X(0.74f), Y(0.72f), s * 0.04f, p);
        p.setColor(RED);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.08f);
        cv.drawLine(X(0.08f), Y(0.08f), X(0.92f), Y(0.92f), p);
    }

    private void drawPin(Canvas cv, float size) {
        s = size;
        ox = (getWidth() - s) / 2f;
        oy = (getHeight() - s) / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(GREEN);
        float cx = X(0.5f), cy = Y(0.38f), r = s * 0.30f;
        cv.drawCircle(cx, cy, r, p);
        path.reset();
        path.moveTo(cx - r * 0.86f, cy + r * 0.52f);
        path.lineTo(cx, Y(0.96f));
        path.lineTo(cx + r * 0.86f, cy + r * 0.52f);
        path.close();
        cv.drawPath(path, p);
        p.setColor(0xFFFFFFFF);
        cv.drawCircle(cx, cy, r * 0.42f, p);
        p.setColor(GREEN_D);
        oval.set(X(0.30f), Y(0.92f), X(0.70f), Y(1.0f));
        p.setAlpha(90);
        cv.drawOval(oval, p);
        p.setAlpha(255);
    }
}
