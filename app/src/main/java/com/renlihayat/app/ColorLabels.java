package com.renlihayat.app;

import android.graphics.Color;

/**
 * Renk etiketleri: Her ana renge sabit bir simge (şekil) ve numara atanır.
 * Renk körü kullanıcı rengi göremese bile şekil + numaradan rengi anlayabilir.
 *
 *  1 ▲ Kırmızı      2 ◆ Turuncu     3 ★ Sarı
 *  4 ● Yeşil        5 ⬢ Turkuaz     6 ■ Mavi
 *  7 ✚ Mor          8 ♥ Pembe       9 ▼ Kahverengi
 */
public final class ColorLabels {

    public static final int NONE = -1;

    public static final int RED = 0, ORANGE = 1, YELLOW = 2, GREEN = 3, CYAN = 4,
            BLUE = 5, PURPLE = 6, PINK = 7, BROWN = 8;

    public enum Shape { TRIANGLE, DIAMOND, STAR, CIRCLE, HEXAGON, SQUARE, CROSS, HEART, TRIANGLE_DOWN }

    public static final String[] NAMES = {
        "Kırmızı", "Turuncu", "Sarı", "Yeşil", "Turkuaz", "Mavi", "Mor", "Pembe", "Kahverengi"
    };

    /** Kısa harf kodu (harf modunda gösterilir). */
    public static final String[] CODES = {
        "KR", "TR", "SR", "YŞ", "TK", "MV", "MR", "PM", "KH"
    };

    public static final Shape[] SHAPES = {
        Shape.TRIANGLE, Shape.DIAMOND, Shape.STAR, Shape.CIRCLE, Shape.HEXAGON,
        Shape.SQUARE, Shape.CROSS, Shape.HEART, Shape.TRIANGLE_DOWN
    };

    public static final String[] SYMBOLS = { "▲", "◆", "★", "●", "⬢", "■", "✚", "♥", "▼" };

    private ColorLabels() {}

    public static int number(int label) { return label + 1; }

    /**
     * RGB rengini 9 ana renkten birine sınıflandırır.
     * Gri/siyah/beyaz gibi renksiz tonlar için NONE döner (etiketlenmez).
     */
    public static int classify(int rgb) {
        float[] hsv = new float[3];
        Color.RGBToHSV(Color.red(rgb), Color.green(rgb), Color.blue(rgb), hsv);
        float h = hsv[0], s = hsv[1], v = hsv[2];

        if (v < 0.18f) return NONE;          // çok koyu → siyah
        if (s < 0.28f) return NONE;          // renksiz → gri/beyaz

        // Kahverengi: koyu turuncu/kırmızımsı tonlar
        if (h >= 10 && h < 45 && v < 0.62f) return BROWN;

        if (h < 12 || h >= 345) return RED;
        if (h < 40)  return ORANGE;
        if (h < 68)  return YELLOW;
        if (h < 160) return GREEN;
        if (h < 195) return CYAN;
        if (h < 255) return BLUE;
        if (h < 290) return PURPLE;
        return PINK; // 290–345
    }
}
