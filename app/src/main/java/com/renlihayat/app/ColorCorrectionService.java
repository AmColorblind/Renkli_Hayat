package com.renlihayat.app;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Build;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.graphics.Bitmap;
import android.graphics.ColorSpace;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ColorCorrectionService extends AccessibilityService {

    private static ColorCorrectionService instance;
    private WindowManager windowManager;
    private FrameLayout overlayLayout;
    private boolean isOverlayAdded = false;

    // ── Renk etiketleri (simge + numara) ──
    private ColorLabelOverlayView labelView;
    private boolean isLabelOverlayAdded = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ExecutorService analysisExecutor;
    private boolean scanInProgress = false;
    private long lastScanAt = 0;
    private static final long PERIODIC_SCAN_MS = 2000;   // ekran değişmese de yenile
    private static final long MIN_SCAN_GAP_MS = 700;     // sistem ekran görüntüsü sınırı
    private static final long EVENT_DEBOUNCE_MS = 350;
    private static final float CELL_DP = 56f;            // her bir analiz hücresi

    private final Runnable periodicScan = new Runnable() {
        @Override public void run() {
            if (!isLabelOverlayAdded) return;
            requestScan();
            handler.postDelayed(this, PERIODIC_SCAN_MS);
        }
    };
    private final Runnable debouncedScan = this::requestScan;

    public static ColorCorrectionService getInstance() { return instance; }

    private static final float[] MATRIX_DEUTERANOPIA = {
        1.0f, 0.0f, 0.0f, 0, 0,
        0.4f, 0.0f, 0.6f, 0, 0,
        0.0f, 0.0f, 1.0f, 0, 0,
        0,    0,    0,    1, 0
    };
    private static final float[] MATRIX_PROTANOPIA = {
        0.0f, 1.05f, -0.05f, 0, 0,
        0.0f, 1.0f,   0.0f,  0, 0,
        0.0f, 0.0f,   1.0f,  0, 0,
        0,    0,      0,     1, 0
    };
    private static final float[] MATRIX_TRITANOPIA = {
        1.0f,  0.0f, 0.0f, 0, 0,
        0.0f,  1.0f, 0.0f, 0, 0,
        -0.4f, 0.5f, 0.9f, 0, 0,
        0,     0,    0,    1, 0
    };
    private static final float[] MATRIX_MONOCHROMACY = {
        0.5f, 0.5f, 0.0f, 0, 30,
        0.0f, 0.5f, 0.5f, 0, 30,
        0.5f, 0.0f, 0.5f, 0, 30,
        0,    0,    0,    1, 0
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        SharedPreferences prefs = getSharedPreferences("renkli_hayat", MODE_PRIVATE);
        if (prefs.getBoolean("filter_active", false)) addOverlay();
        if (prefs.getBoolean("labels_active", false)) startLabels();
    }

    // ══════════════════════════════════════════
    //  RENK ETİKETLERİ
    // ══════════════════════════════════════════

    /** Ekran görüntüsü tabanlı etiketleme Android 11 (API 30) ve üstünde çalışır. */
    public static boolean isLabelingSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R;
    }

    public void startLabels() {
        if (isLabelOverlayAdded || !isLabelingSupported()) return;
        try {
            labelView = new ColorLabelOverlayView(this);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            );
            windowManager.addView(labelView, params);
            isLabelOverlayAdded = true;
            if (analysisExecutor == null) analysisExecutor = Executors.newSingleThreadExecutor();
            applyLabelSettings();
            handler.post(periodicScan);
        } catch (Exception e) { e.printStackTrace(); }
    }

    public void stopLabels() {
        handler.removeCallbacks(periodicScan);
        handler.removeCallbacks(debouncedScan);
        if (!isLabelOverlayAdded || labelView == null) return;
        try {
            windowManager.removeView(labelView);
        } catch (Exception e) { e.printStackTrace(); }
        isLabelOverlayAdded = false;
        labelView = null;
    }

    public void applyLabelSettings() {
        if (labelView == null) return;
        SharedPreferences prefs = getSharedPreferences("renkli_hayat", MODE_PRIVATE);
        labelView.setStyle(prefs.getString("label_style", ColorLabelOverlayView.STYLE_SHAPE_NUMBER));
        labelView.setSizeScale(prefs.getFloat("label_size", 1f));
    }

    private void requestScan() {
        if (!isLabelOverlayAdded || scanInProgress || !isLabelingSupported()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastScanAt < MIN_SCAN_GAP_MS) {
            handler.removeCallbacks(debouncedScan);
            handler.postDelayed(debouncedScan, MIN_SCAN_GAP_MS - (now - lastScanAt));
            return;
        }
        scanInProgress = true;
        lastScanAt = now;
        takeScreenshotApi30();
    }

    @android.annotation.TargetApi(Build.VERSION_CODES.R)
    private void takeScreenshotApi30() {
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult result) {
                    HardwareBuffer buffer = result.getHardwareBuffer();
                    ColorSpace cs = result.getColorSpace();
                    Bitmap hw = Bitmap.wrapHardwareBuffer(buffer, cs);
                    buffer.close();
                    if (hw == null) { scanInProgress = false; return; }
                    final float density = getResources().getDisplayMetrics().density;
                    analysisExecutor.execute(() -> {
                        List<ColorLabelOverlayView.Label> labels = analyze(hw, density);
                        hw.recycle();
                        handler.post(() -> {
                            scanInProgress = false;
                            if (labelView != null) labelView.setLabels(labels);
                        });
                    });
                }
                @Override public void onFailure(int errorCode) {
                    // Güvenli pencere (bankacılık vb.) veya hız sınırı — etiketleri temizle
                    scanInProgress = false;
                    if (labelView != null && errorCode != ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                        labelView.clear();
                    }
                }
            });
        } catch (Exception e) {
            scanInProgress = false;
            e.printStackTrace();
        }
    }

    /**
     * Ekranı hücrelere böler; her hücrede renk tek tip ve belirgin ise
     * o rengin simgesini/numarasını hücre merkezine koyar.
     */
    private static List<ColorLabelOverlayView.Label> analyze(Bitmap hw, float density) {
        List<ColorLabelOverlayView.Label> out = new ArrayList<>();
        final int down = 4; // hız için 1/4 çözünürlükte çalış
        Bitmap soft = null, small = null;
        try {
            soft = hw.copy(Bitmap.Config.ARGB_8888, false);
            if (soft == null) return out;
            int sw = Math.max(1, soft.getWidth() / down);
            int sh = Math.max(1, soft.getHeight() / down);
            small = Bitmap.createScaledBitmap(soft, sw, sh, true);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);

            float cell = CELL_DP * density / down;
            int cols = Math.max(1, (int) (sw / cell));
            int rows = Math.max(1, (int) (sh / cell));
            float cw = (float) sw / cols, ch = (float) sh / rows;

            // Rozet hücrenin ortasına çizildiği için orta bandı örneklemiyoruz,
            // böylece kendi etiketlerimiz bir sonraki taramayı etkilemez.
            final float[] fy = { 0.08f, 0.2f, 0.8f, 0.92f };
            final float[] fx = { 0.1f, 0.3f, 0.5f, 0.7f, 0.9f };
            final int samples = fy.length * fx.length;
            int[] counts = new int[ColorLabels.NAMES.length];
            int[][] grid = new int[rows][cols];

            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    java.util.Arrays.fill(counts, 0);
                    for (float yy : fy) {
                        int y = Math.min(sh - 1, (int) ((r + yy) * ch));
                        for (float xx : fx) {
                            int x = Math.min(sw - 1, (int) ((c + xx) * cw));
                            int lbl = ColorLabels.classify(px[y * sw + x]);
                            if (lbl != ColorLabels.NONE) counts[lbl]++;
                        }
                    }
                    int best = ColorLabels.NONE, bestCount = 0;
                    for (int i = 0; i < counts.length; i++) {
                        if (counts[i] > bestCount) { bestCount = counts[i]; best = i; }
                    }
                    // Hücrenin en az %75'i aynı renk olmalı
                    grid[r][c] = (bestCount >= samples * 0.75f) ? best : ColorLabels.NONE;
                }
            }

            // Büyük tek renkli alanlarda kalabalığı önlemek için seyrelt
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    int lbl = grid[r][c];
                    if (lbl == ColorLabels.NONE) continue;
                    boolean sameLeft = c > 0 && grid[r][c - 1] == lbl;
                    boolean sameUp = r > 0 && grid[r - 1][c] == lbl;
                    if ((sameLeft || sameUp) && !(r % 3 == 0 && c % 3 == 0)) continue;
                    float x = (c + 0.5f) * cw * down;
                    float y = (r + 0.5f) * ch * down;
                    out.add(new ColorLabelOverlayView.Label(x, y, lbl));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (small != null && small != soft) small.recycle();
            if (soft != null) soft.recycle();
        }
        return out;
    }

    public void addOverlay() {
        if (isOverlayAdded) return;
        try {
            overlayLayout = new FrameLayout(this);

            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSPARENT
            );

            windowManager.addView(overlayLayout, params);
            isOverlayAdded = true;
            applyCurrentSettings();
        } catch (Exception e) { e.printStackTrace(); }
    }

    public void removeOverlay() {
        if (!isOverlayAdded || overlayLayout == null) return;
        try {
            overlayLayout.setLayerType(android.view.View.LAYER_TYPE_NONE, null);
            windowManager.removeView(overlayLayout);
            isOverlayAdded = false;
            overlayLayout = null;
        } catch (Exception e) { e.printStackTrace(); }
    }

    public void applyCurrentSettings() {
        if (overlayLayout == null) return;
        SharedPreferences prefs = getSharedPreferences("renkli_hayat", MODE_PRIVATE);
        String type = prefs.getString("color_type", "deuteranopia");
        float strength = prefs.getFloat("strength", 0.7f);

        float[] blended = blendWithIdentity(getMatrix(type), strength);
        ColorMatrix cm = new ColorMatrix(blended);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(cm));

        overlayLayout.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, paint);
        overlayLayout.invalidate();
    }

    private float[] getMatrix(String type) {
        switch (type) {
            case "protanopia":   return MATRIX_PROTANOPIA;
            case "tritanopia":   return MATRIX_TRITANOPIA;
            case "monochromacy": return MATRIX_MONOCHROMACY;
            default:             return MATRIX_DEUTERANOPIA;
        }
    }

    private float[] blendWithIdentity(float[] matrix, float strength) {
        float[] id = {1,0,0,0,0, 0,1,0,0,0, 0,0,1,0,0, 0,0,0,1,0};
        float[] r = new float[20];
        for (int i = 0; i < 20; i++) r[i] = id[i] + (matrix[i] - id[i]) * strength;
        return r;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!isLabelOverlayAdded || e == null) return;
        int t = e.getEventType();
        if (t == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || t == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            // İçerik kaydı / ekran değişti → eski etiketler yanlış yerde kalmasın
            if (labelView != null) labelView.clear();
        }
        if (t == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || t == AccessibilityEvent.TYPE_VIEW_SCROLLED
                || t == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            handler.removeCallbacks(debouncedScan);
            handler.postDelayed(debouncedScan, EVENT_DEBOUNCE_MS);
        }
    }
    @Override public void onInterrupt() { removeOverlay(); stopLabels(); }
    @Override public void onDestroy() {
        instance = null;
        removeOverlay();
        stopLabels();
        if (analysisExecutor != null) analysisExecutor.shutdownNow();
        super.onDestroy();
    }
}
