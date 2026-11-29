package com.renlihayat.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Ekranın üstünde, tespit edilen renk bölgelerine simge + numara çizen şeffaf katman.
 * Dokunmaları engellemez; sadece çizim yapar.
 */
public class ColorLabelOverlayView extends View {

    /** Etiket gösterim biçimi. */
    public static final String STYLE_SHAPE_NUMBER = "shape_number";
    public static final String STYLE_NUMBER = "number";
    public static final String STYLE_LETTER = "letter";

    public static class Label {
        public final float x, y;   // ekran koordinatı (piksel)
        public final int color;    // ColorLabels sabiti
        public Label(float x, float y, int color) { this.x = x; this.y = y; this.color = color; }
    }

    private final List<Label> labels = new ArrayList<>();
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shapePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final int[] loc = new int[2];
    private final float density;
    private String style = STYLE_SHAPE_NUMBER;
    private float sizeScale = 1f;

    public ColorLabelOverlayView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        bgPaint.setColor(0xF2FFFFFF);
        borderPaint.setColor(0xFF000000);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.5f * density);
        shapePaint.setColor(0xFF000000);
        shapePaint.setStyle(Paint.Style.FILL);
        textPaint.setColor(0xFF000000);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
    }

    public void setStyle(String style) { this.style = style; invalidate(); }

    public void setSizeScale(float s) { this.sizeScale = s; invalidate(); }

    public void setLabels(List<Label> newLabels) {
        labels.clear();
        labels.addAll(newLabels);
        invalidate();
    }

    public void clear() { labels.clear(); invalidate(); }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (labels.isEmpty()) return;
        // Ekran koordinatlarını bu pencerenin koordinatına çevir
        getLocationOnScreen(loc);
        float r = 11f * density * sizeScale; // rozet yarıçapı
        for (Label l : labels) {
            drawBadge(canvas, l.x - loc[0], l.y - loc[1], r, l.color);
        }
    }

    private void drawBadge(Canvas c, float cx, float cy, float r, int color) {
        String number = String.valueOf(ColorLabels.number(color));

        if (STYLE_LETTER.equals(style)) {
            String code = ColorLabels.CODES[color];
            textPaint.setTextSize(r * 0.95f);
            float w = Math.max(textPaint.measureText(code) + r * 0.8f, r * 2f);
            rect.set(cx - w / 2, cy - r * 0.8f, cx + w / 2, cy + r * 0.8f);
            c.drawRoundRect(rect, r * 0.4f, r * 0.4f, bgPaint);
            c.drawRoundRect(rect, r * 0.4f, r * 0.4f, borderPaint);
            drawCenteredText(c, code, cx, cy);
            return;
        }

        if (STYLE_NUMBER.equals(style)) {
            c.drawCircle(cx, cy, r, bgPaint);
            c.drawCircle(cx, cy, r, borderPaint);
            textPaint.setTextSize(r * 1.2f);
            drawCenteredText(c, number, cx, cy);
            return;
        }

        // Varsayılan: simge + küçük numara
        rect.set(cx - r * 1.9f, cy - r, cx + r * 1.9f, cy + r);
        c.drawRoundRect(rect, r * 0.45f, r * 0.45f, bgPaint);
        c.drawRoundRect(rect, r * 0.45f, r * 0.45f, borderPaint);
        drawShape(c, ColorLabels.SHAPES[color], cx - r * 0.85f, cy, r * 0.68f);
        textPaint.setTextSize(r * 1.15f);
        drawCenteredText(c, number, cx + r * 0.9f, cy);
    }

    private void drawCenteredText(Canvas c, String t, float cx, float cy) {
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        c.drawText(t, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
    }

    private void drawShape(Canvas c, ColorLabels.Shape shape, float cx, float cy, float s) {
        path.reset();
        switch (shape) {
            case TRIANGLE:
                path.moveTo(cx, cy - s);
                path.lineTo(cx + s, cy + s * 0.8f);
                path.lineTo(cx - s, cy + s * 0.8f);
                path.close();
                break;
            case TRIANGLE_DOWN:
                path.moveTo(cx, cy + s);
                path.lineTo(cx + s, cy - s * 0.8f);
                path.lineTo(cx - s, cy - s * 0.8f);
                path.close();
                break;
            case DIAMOND:
                path.moveTo(cx, cy - s);
                path.lineTo(cx + s * 0.8f, cy);
                path.lineTo(cx, cy + s);
                path.lineTo(cx - s * 0.8f, cy);
                path.close();
                break;
            case SQUARE:
                path.addRect(cx - s * 0.8f, cy - s * 0.8f, cx + s * 0.8f, cy + s * 0.8f, Path.Direction.CW);
                break;
            case CIRCLE:
                path.addCircle(cx, cy, s * 0.85f, Path.Direction.CW);
                break;
            case HEXAGON:
                polygon(cx, cy, s, 6, 0);
                break;
            case STAR:
                star(cx, cy, s);
                break;
            case CROSS: {
                float t = s * 0.33f;
                path.addRect(cx - t, cy - s, cx + t, cy + s, Path.Direction.CW);
                path.addRect(cx - s, cy - t, cx + s, cy + t, Path.Direction.CW);
                path.setFillType(Path.FillType.WINDING);
                break;
            }
            case HEART:
                path.moveTo(cx, cy + s * 0.9f);
                path.cubicTo(cx - s * 1.5f, cy - s * 0.1f, cx - s * 0.6f, cy - s * 1.2f, cx, cy - s * 0.4f);
                path.cubicTo(cx + s * 0.6f, cy - s * 1.2f, cx + s * 1.5f, cy - s * 0.1f, cx, cy + s * 0.9f);
                path.close();
                break;
        }
        c.drawPath(path, shapePaint);
    }

    private void polygon(float cx, float cy, float r, int n, double startDeg) {
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(startDeg + i * 360.0 / n);
            float x = cx + (float) (r * Math.cos(a));
            float y = cy + (float) (r * Math.sin(a));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }

    private void star(float cx, float cy, float r) {
        float inner = r * 0.45f;
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(-90 + i * 36);
            float rr = (i % 2 == 0) ? r : inner;
            float x = cx + (float) (rr * Math.cos(a));
            float y = cy + (float) (rr * Math.sin(a));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }
}
