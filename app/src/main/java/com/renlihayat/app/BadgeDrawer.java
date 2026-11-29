package com.renlihayat.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Bir renk etiketini (rozet) çizer. Hem ekran katmanında hem uygulama içi anahtarda kullanılır. */
public class BadgeDrawer {

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shape = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public BadgeDrawer() {
        bg.setColor(0xF2FFFFFF);
        border.setColor(0xFF000000);
        border.setStyle(Paint.Style.STROKE);
        shape.setColor(0xFF000000);
        text.setColor(0xFF000000);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
    }

    /** r: rozet yüksekliğinin yarısı (piksel). */
    public void draw(Canvas c, float cx, float cy, float r, int color, String style) {
        border.setStrokeWidth(Math.max(1f, r * 0.13f));
        String number = String.valueOf(color + 1);

        if (Prefs.STYLE_LETTER.equals(style)) {
            String code = ColorLabels.CODES[color];
            text.setTextSize(r * 1.05f);
            float w = Math.max(text.measureText(code) + r * 0.9f, r * 2.2f);
            rect.set(cx - w / 2, cy - r, cx + w / 2, cy + r);
            c.drawRoundRect(rect, r * 0.45f, r * 0.45f, bg);
            c.drawRoundRect(rect, r * 0.45f, r * 0.45f, border);
            centeredText(c, code, cx, cy);
            return;
        }
        if (Prefs.STYLE_NUMBER.equals(style)) {
            c.drawCircle(cx, cy, r, bg);
            c.drawCircle(cx, cy, r, border);
            text.setTextSize(r * 1.25f);
            centeredText(c, number, cx, cy);
            return;
        }
        rect.set(cx - r * 1.9f, cy - r, cx + r * 1.9f, cy + r);
        c.drawRoundRect(rect, r * 0.45f, r * 0.45f, bg);
        c.drawRoundRect(rect, r * 0.45f, r * 0.45f, border);
        drawShape(c, ColorLabels.SHAPES[color], cx - r * 0.85f, cy, r * 0.68f);
        text.setTextSize(r * 1.2f);
        centeredText(c, number, cx + r * 0.9f, cy);
    }

    /** Verilen stile göre rozetin genişliği / yüksekliği oranı. */
    public static float aspect(String style) {
        if (Prefs.STYLE_NUMBER.equals(style)) return 1f;
        if (Prefs.STYLE_LETTER.equals(style)) return 1.4f;
        return 1.9f;
    }

    private void centeredText(Canvas c, String t, float cx, float cy) {
        Paint.FontMetrics fm = text.getFontMetrics();
        c.drawText(t, cx, cy - (fm.ascent + fm.descent) / 2f, text);
    }

    private void drawShape(Canvas c, ColorLabels.Shape s, float cx, float cy, float r) {
        path.reset();
        path.setFillType(Path.FillType.WINDING);
        switch (s) {
            case TRIANGLE:
                poly(new float[]{cx, cy - r, cx + r, cy + r * 0.8f, cx - r, cy + r * 0.8f});
                break;
            case TRIANGLE_DOWN:
                poly(new float[]{cx, cy + r, cx + r, cy - r * 0.8f, cx - r, cy - r * 0.8f});
                break;
            case DIAMOND:
                poly(new float[]{cx, cy - r, cx + r * 0.8f, cy, cx, cy + r, cx - r * 0.8f, cy});
                break;
            case SQUARE:
                path.addRect(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f, Path.Direction.CW);
                break;
            case CIRCLE:
                path.addCircle(cx, cy, r * 0.85f, Path.Direction.CW);
                break;
            case HEXAGON: {
                float[] p = new float[12];
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(i * 60);
                    p[2 * i] = cx + (float) (r * Math.cos(a));
                    p[2 * i + 1] = cy + (float) (r * Math.sin(a));
                }
                poly(p);
                break;
            }
            case STAR: {
                float[] p = new float[20];
                for (int i = 0; i < 10; i++) {
                    double a = Math.toRadians(-90 + i * 36);
                    float rr = (i % 2 == 0) ? r : r * 0.45f;
                    p[2 * i] = cx + (float) (rr * Math.cos(a));
                    p[2 * i + 1] = cy + (float) (rr * Math.sin(a));
                }
                poly(p);
                break;
            }
            case CROSS: {
                float t = r * 0.33f;
                path.addRect(cx - t, cy - r, cx + t, cy + r, Path.Direction.CW);
                path.addRect(cx - r, cy - t, cx + r, cy + t, Path.Direction.CW);
                break;
            }
            case HEART:
                path.moveTo(cx, cy + r * 0.9f);
                path.cubicTo(cx - r * 1.5f, cy - r * 0.1f, cx - r * 0.6f, cy - r * 1.2f, cx, cy - r * 0.4f);
                path.cubicTo(cx + r * 0.6f, cy - r * 1.2f, cx + r * 1.5f, cy - r * 0.1f, cx, cy + r * 0.9f);
                path.close();
                break;
        }
        c.drawPath(path, shape);
    }

    private void poly(float[] p) {
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        path.close();
    }
}
