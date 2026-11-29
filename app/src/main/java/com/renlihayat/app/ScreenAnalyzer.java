package com.renlihayat.app;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Ekran görüntüsünü hücrelere böler; tek renkli ve belirgin hücrelere etiket koyar.
 * Rozetler hücre ortasına çizildiği için hücrenin orta bandı örneklenmez;
 * böylece kendi etiketlerimiz bir sonraki taramayı bozmaz.
 */
public final class ScreenAnalyzer {

    private static final float[] FY = { 0.06f, 0.16f, 0.84f, 0.94f };
    private static final float[] FX = { 0.1f, 0.3f, 0.5f, 0.7f, 0.9f };

    private ScreenAnalyzer() {}

    /**
     * @param bmp      yazılım (ARGB_8888) bitmap, ekranın küçültülmüş hali
     * @param scale    bmp pikselinden ekran pikseline çarpan
     * @param cellPx   hücre boyutu (bmp pikseli)
     */
    public static List<LabelOverlayView.Label> analyze(Bitmap bmp, float scale, float cellPx) {
        List<LabelOverlayView.Label> out = new ArrayList<>();
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);

        int cols = Math.max(1, (int) (w / cellPx));
        int rows = Math.max(1, (int) (h / cellPx));
        float cw = (float) w / cols, ch = (float) h / rows;
        int samples = FX.length * FY.length;
        int[] counts = new int[ColorLabels.COUNT];
        int[][] grid = new int[rows][cols];

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Arrays.fill(counts, 0);
                for (float yy : FY) {
                    int y = Math.min(h - 1, (int) ((r + yy) * ch));
                    for (float xx : FX) {
                        int x = Math.min(w - 1, (int) ((c + xx) * cw));
                        int l = ColorLabels.classify(px[y * w + x]);
                        if (l != ColorLabels.NONE) counts[l]++;
                    }
                }
                int best = ColorLabels.NONE, bc = 0;
                for (int i = 0; i < counts.length; i++) {
                    if (counts[i] > bc) { bc = counts[i]; best = i; }
                }
                grid[r][c] = bc >= samples * 0.75f ? best : ColorLabels.NONE;
            }
        }

        // Büyük tek renkli alanlarda kalabalığı önlemek için seyrelt
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int l = grid[r][c];
                if (l == ColorLabels.NONE) continue;
                boolean same = (c > 0 && grid[r][c - 1] == l) || (r > 0 && grid[r - 1][c] == l);
                if (same && !(r % 3 == 0 && c % 3 == 0)) continue;
                out.add(new LabelOverlayView.Label((c + 0.5f) * cw * scale, (r + 0.5f) * ch * scale, l));
            }
        }
        return out;
    }
}
