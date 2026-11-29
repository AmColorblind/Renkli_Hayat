package com.renlihayat.app;

import android.graphics.Color;

/**
 * Renk etiketleri: her ana renge sabit bir simge (şekil) ve numara atanır.
 * Renk körü kullanıcı rengi ayırt edemese bile şekil + numaradan rengi anlar.
 *
 *  1 ▲ Kırmızı      2 ◆ Turuncu     3 ★ Sarı
 *  4 ● Yeşil        5 ⬢ Turkuaz     6 ■ Mavi
 *  7 ✚ Mor          8 ♥ Pembe       9 ▼ Kahverengi
 */
public final class ColorLabels {

    public static final int NONE = -1;
    public static final int COUNT = 9;

    public enum Shape { TRIANGLE, DIAMOND, STAR, CIRCLE, HEXAGON, SQUARE, CROSS, HEART, TRIANGLE_DOWN }

    public static final String[] NAMES = {
        "Kırmızı", "Turuncu", "Sarı", "Yeşil", "Turkuaz", "Mavi", "Mor", "Pembe", "Kahverengi"
    };

    /** Kısa harf kodu (harf modunda gösterilir). */
    public static final String[] CODES = { "KR", "TR", "SR", "YŞ", "TK", "MV", "MR", "PM", "KH" };

    public static final Shape[] SHAPES = {
        Shape.TRIANGLE, Shape.DIAMOND, Shape.STAR, Shape.CIRCLE, Shape.HEXAGON,
        Shape.SQUARE, Shape.CROSS, Shape.HEART, Shape.TRIANGLE_DOWN
    };

    /** Anahtarda gösterilen örnek renkler. */
    public static final int[] SAMPLES = {
        0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00ACC1,
        0xFF1E88E5, 0xFF8E24AA, 0xFFEC407A, 0xFF6D4C41
    };

    private ColorLabels() {}

    /**
     * Rengi 9 ana renkten birine sınıflandırır.
     * Gri/siyah/beyaz gibi renksiz tonlar için NONE döner (etiketlenmez).
     */
    public static int classify(int rgb) {
        int r = Color.red(rgb), g = Color.green(rgb), b = Color.blue(rgb);
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        float v = max / 255f;
        float s = max == 0 ? 0 : (max - min) / (float) max;
        if (v < 0.18f || s < 0.28f) return NONE;

        float d = max - min, h;
        if (max == r)      h = ((g - b) / d) % 6f;
        else if (max == g) h = (b - r) / d + 2f;
        else               h = (r - g) / d + 4f;
        h = (h * 60f + 360f) % 360f;

        if (h >= 10 && h < 45 && v < 0.62f) return 8; // kahverengi
        if (h < 12 || h >= 345) return 0;  // kırmızı
        if (h < 40)  return 1;             // turuncu
        if (h < 68)  return 2;             // sarı
        if (h < 160) return 3;             // yeşil
        if (h < 195) return 4;             // turkuaz
        if (h < 255) return 5;             // mavi
        if (h < 290) return 6;             // mor
        return 7;                          // pembe
    }
}
