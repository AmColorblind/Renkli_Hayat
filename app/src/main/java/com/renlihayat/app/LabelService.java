package com.renlihayat.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ColorSpace;
import android.graphics.PixelFormat;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.service.quicksettings.TileService;
import android.content.ComponentName;
import android.util.Log;
import android.view.Display;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Renkli Hayat erişilebilirlik servisi.
 * Ekran görüntüsü alır, renkleri tanır ve her renk bölgesinin üstüne simge + numara koyar.
 * Ekran görüntüsü API'si Android 11 (API 30) ile geldi.
 */
public class LabelService extends AccessibilityService {

    private static final String TAG = "RenkliHayat";
    private static final long PERIODIC_SCAN_MS = 1500;
    private static final long MIN_SCAN_GAP_MS = 600;
    private static final long EVENT_DEBOUNCE_MS = 300;
    private static final int DOWNSCALE = 4;

    private static LabelService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ExecutorService worker;
    private WindowManager wm;
    private PowerManager pm;
    private LabelOverlayView overlay;
    private boolean scanning = false;
    private long lastScanAt = 0;

    private final Runnable periodic = new Runnable() {
        @Override public void run() {
            if (overlay == null) return;
            requestScan();
            handler.postDelayed(this, PERIODIC_SCAN_MS);
        }
    };
    private final Runnable debounced = this::requestScan;

    public static LabelService get() { return instance; }

    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R;
    }

    /** Servis açık ve etiketler gösteriliyor mu? */
    public static boolean isShowing() {
        return instance != null && instance.overlay != null;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        worker = Executors.newSingleThreadExecutor();
        if (Prefs.isActive(this) && isSupported()) startLabels();
        refreshTile(this);
    }

    // ── Aç / kapat ─────────────────────────────────────────

    @android.annotation.TargetApi(30)
    public void startLabels() {
        if (overlay != null || !isSupported()) return;
        try {
            overlay = new LabelOverlayView(this);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
            lp.layoutInDisplayCutoutMode = 3; // LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS (API 30)
            lp.setFitInsetsTypes(0);
            lp.setTitle("RenkliHayatEtiketler");
            wm.addView(overlay, lp);
            applySettings();
            handler.post(periodic);
        } catch (Exception e) {
            Log.e(TAG, "Etiket katmanı eklenemedi", e);
            overlay = null;
        }
        refreshTile(this);
    }

    public void stopLabels() {
        handler.removeCallbacks(periodic);
        handler.removeCallbacks(debounced);
        if (overlay != null) {
            try { wm.removeView(overlay); } catch (Exception e) { Log.w(TAG, e); }
            overlay = null;
        }
        refreshTile(this);
    }

    public void applySettings() {
        if (overlay == null) return;
        overlay.configure(Prefs.style(this), radiusPx());
        lastScanAt = 0;
        requestScan();
    }

    private float radiusPx() {
        return 11f * getResources().getDisplayMetrics().density * Prefs.size(this);
    }

    /** Hücre boyutu, rozet rahat sığacak şekilde (ekran pikseli). */
    private float cellPx() {
        float d = getResources().getDisplayMetrics().density;
        float badgeW = 2f * radiusPx() * BadgeDrawer.aspect(Prefs.style(this));
        return Math.max(56f * d, badgeW * 1.35f);
    }

    // ── Tarama ─────────────────────────────────────────────

    @android.annotation.TargetApi(30)
    private void requestScan() {
        if (overlay == null || scanning || !isSupported()) return;
        if (pm != null && !pm.isInteractive()) return; // ekran kapalı → pil harcama
        long now = SystemClock.uptimeMillis();
        long wait = MIN_SCAN_GAP_MS - (now - lastScanAt);
        if (wait > 0) {
            handler.removeCallbacks(debounced);
            handler.postDelayed(debounced, wait);
            return;
        }
        scanning = true;
        lastScanAt = now;
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult result) { onShot(result); }
                @Override public void onFailure(int code) {
                    scanning = false;
                    // Güvenli ekranlar (banka vb.) görüntü vermez → etiketleri kaldır
                    if (code != ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT && overlay != null) overlay.clear();
                }
            });
        } catch (Exception e) {
            scanning = false;
            Log.w(TAG, "takeScreenshot", e);
        }
    }

    @android.annotation.TargetApi(30)
    private void onShot(ScreenshotResult result) {
        HardwareBuffer buffer = result.getHardwareBuffer();
        ColorSpace cs = result.getColorSpace();
        final Bitmap hw = Bitmap.wrapHardwareBuffer(buffer, cs);
        final float cell = cellPx() / DOWNSCALE;
        worker.execute(() -> {
            List<LabelOverlayView.Label> labels = null;
            Bitmap small = null, soft = null;
            try {
                if (hw != null) {
                    int sw = Math.max(1, hw.getWidth() / DOWNSCALE);
                    int sh = Math.max(1, hw.getHeight() / DOWNSCALE);
                    try {
                        small = Bitmap.createScaledBitmap(hw, sw, sh, true);
                        soft = small.copy(Bitmap.Config.ARGB_8888, false);
                    } catch (Exception e) {
                        // Bazı cihazlarda donanım bitmap'i doğrudan küçültülemiyor
                        Bitmap full = hw.copy(Bitmap.Config.ARGB_8888, false);
                        soft = Bitmap.createScaledBitmap(full, sw, sh, true);
                        if (soft != full) full.recycle();
                    }
                    float scale = (float) hw.getWidth() / soft.getWidth();
                    labels = ScreenAnalyzer.analyze(soft, scale, cell);
                }
            } catch (Throwable t) {
                Log.w(TAG, "Analiz hatası", t);
            } finally {
                if (soft != null) soft.recycle();
                if (small != null && small != soft) small.recycle();
                if (hw != null) hw.recycle();
                buffer.close();
            }
            final List<LabelOverlayView.Label> res = labels;
            handler.post(() -> {
                scanning = false;
                if (overlay != null && res != null) overlay.setLabels(res);
            });
        });
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (overlay == null || e == null) return;
        int t = e.getEventType();
        if (t == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || t == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            overlay.clear(); // eski etiketler yanlış yerde kalmasın
        }
        handler.removeCallbacks(debounced);
        handler.postDelayed(debounced, EVENT_DEBOUNCE_MS);
    }

    @Override public void onInterrupt() {}

    @Override
    public boolean onUnbind(Intent intent) {
        stopLabels();
        instance = null;
        refreshTile(this);
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        stopLabels();
        instance = null;
        if (worker != null) worker.shutdownNow();
        super.onDestroy();
    }

    static void refreshTile(Context c) {
        try {
            TileService.requestListeningState(c, new ComponentName(c, LabelTileService.class));
        } catch (Exception ignored) {}
    }
}
