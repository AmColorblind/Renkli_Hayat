package com.renlihayat.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.app.Activity;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.view.Gravity;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.accessibility.AccessibilityManager;
import java.util.List;

public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private TextView tvStatus;
    private Button btnToggle;
    private RadioGroup rgType;
    private SeekBar sbStrength;
    private TextView tvStrength;
    private Button btnLabels;
    private TextView tvLabelStatus;

    /** Anahtarda gösterilecek örnek renkler (ColorLabels sırasıyla). */
    private static final int[] LEGEND_COLORS = {
        0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00ACC1,
        0xFF1E88E5, 0xFF8E24AA, 0xFFEC407A, 0xFF6D4C41
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences("renkli_hayat", MODE_PRIVATE);
        tvStatus   = findViewById(R.id.tv_status);
        btnToggle  = findViewById(R.id.btn_toggle);
        rgType     = findViewById(R.id.rg_type);
        sbStrength = findViewById(R.id.sb_strength);
        tvStrength = findViewById(R.id.tv_strength);

        loadSavedSettings();

        findViewById(R.id.btn_accessibility).setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        );

        rgType.setOnCheckedChangeListener((group, checkedId) -> {
            prefs.edit().putString("color_type", getTypeFromCheckedId(checkedId)).apply();
            applyIfActive();
        });

        sbStrength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvStrength.setText(progress + "%");
                prefs.edit().putFloat("strength", progress / 100f).apply();
                applyIfActive();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        btnToggle.setOnClickListener(v -> toggleFilter());
        setupLabels();
        updateUI();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUI();
    }

    private void toggleFilter() {
        if (!isAccessibilityServiceEnabled()) {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        boolean newState = !prefs.getBoolean("filter_active", false);
        prefs.edit().putBoolean("filter_active", newState).apply();
        ColorCorrectionService service = ColorCorrectionService.getInstance();
        if (service != null) {
            if (newState) service.addOverlay();
            else service.removeOverlay();
        }
        updateUI();
    }

    // ══════════════════════════════════════════
    //  RENK ETİKETLERİ
    // ══════════════════════════════════════════
    private void setupLabels() {
        btnLabels     = findViewById(R.id.btn_labels);
        tvLabelStatus = findViewById(R.id.tv_label_status);
        RadioGroup rgStyle = findViewById(R.id.rg_label_style);
        SeekBar sbSize     = findViewById(R.id.sb_label_size);
        TextView tvSize    = findViewById(R.id.tv_label_size);

        String style = prefs.getString("label_style", ColorLabelOverlayView.STYLE_SHAPE_NUMBER);
        if (ColorLabelOverlayView.STYLE_NUMBER.equals(style)) rgStyle.check(R.id.rb_style_number);
        else if (ColorLabelOverlayView.STYLE_LETTER.equals(style)) rgStyle.check(R.id.rb_style_letter);
        else rgStyle.check(R.id.rb_style_shape);

        rgStyle.setOnCheckedChangeListener((g, id) -> {
            String st = ColorLabelOverlayView.STYLE_SHAPE_NUMBER;
            if (id == R.id.rb_style_number) st = ColorLabelOverlayView.STYLE_NUMBER;
            else if (id == R.id.rb_style_letter) st = ColorLabelOverlayView.STYLE_LETTER;
            prefs.edit().putString("label_style", st).apply();
            ColorCorrectionService s = ColorCorrectionService.getInstance();
            if (s != null) s.applyLabelSettings();
        });

        // 0..100 → %50..%150
        float size = prefs.getFloat("label_size", 1f);
        sbSize.setProgress(Math.round((size - 0.5f) * 100));
        tvSize.setText("Etiket boyutu: " + Math.round(size * 100) + "%");
        sbSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                float v = 0.5f + p / 100f;
                tvSize.setText("Etiket boyutu: " + Math.round(v * 100) + "%");
                prefs.edit().putFloat("label_size", v).apply();
                ColorCorrectionService s = ColorCorrectionService.getInstance();
                if (s != null) s.applyLabelSettings();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        buildLegend();
        btnLabels.setOnClickListener(v -> toggleLabels());
    }

    private void buildLegend() {
        LinearLayout legend = findViewById(R.id.ll_legend);
        legend.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < ColorLabels.NAMES.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, (int) (4 * d), 0, (int) (4 * d));

            TextView swatch = new TextView(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(LEGEND_COLORS[i]);
            bg.setCornerRadius(6 * d);
            swatch.setBackground(bg);
            row.addView(swatch, new LinearLayout.LayoutParams((int) (28 * d), (int) (28 * d)));

            TextView badge = new TextView(this);
            badge.setText(ColorLabels.SYMBOLS[i] + " " + ColorLabels.number(i));
            badge.setTextColor(0xFF000000);
            badge.setTextSize(15);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bb = new GradientDrawable();
            bb.setColor(0xFFFFFFFF);
            bb.setStroke((int) (1.5f * d), 0xFF000000);
            bb.setCornerRadius(8 * d);
            badge.setBackground(bb);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (56 * d), (int) (28 * d));
            lp.leftMargin = (int) (10 * d);
            row.addView(badge, lp);

            TextView name = new TextView(this);
            name.setText(ColorLabels.NAMES[i] + "  (" + ColorLabels.CODES[i] + ")");
            name.setTextColor(0xFFE8E8F0);
            name.setTextSize(14);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            np.leftMargin = (int) (12 * d);
            row.addView(name, np);

            legend.addView(row);
        }
    }

    private void toggleLabels() {
        if (!ColorCorrectionService.isLabelingSupported()) return;
        if (!isAccessibilityServiceEnabled()) {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        boolean newState = !prefs.getBoolean("labels_active", false);
        prefs.edit().putBoolean("labels_active", newState).apply();
        ColorCorrectionService service = ColorCorrectionService.getInstance();
        if (service != null) {
            if (newState) service.startLabels();
            else service.stopLabels();
        }
        updateUI();
    }

    private void updateLabelUI(boolean serviceEnabled) {
        if (btnLabels == null) return;
        if (!ColorCorrectionService.isLabelingSupported()) {
            btnLabels.setEnabled(false);
            btnLabels.setText("Android 11+ gerekli");
            tvLabelStatus.setText("Ekran geneli renk etiketleri Android 11 ve üstünde çalışır. Cihazın Android " + Build.VERSION.RELEASE + ".");
            return;
        }
        boolean active = serviceEnabled && prefs.getBoolean("labels_active", false);
        btnLabels.setText(!serviceEnabled ? "İzin Ver ve Etiketleri Aç"
                : active ? "Renk Etiketlerini Kapat" : "Renk Etiketlerini Aç");
    }

    private void applyIfActive() {
        ColorCorrectionService service = ColorCorrectionService.getInstance();
        if (service != null && prefs.getBoolean("filter_active", false)) {
            service.applyCurrentSettings();
        }
    }

    private void updateUI() {
        boolean enabled = isAccessibilityServiceEnabled();
        boolean active  = prefs.getBoolean("filter_active", false) && enabled;
        if (!enabled) {
            tvStatus.setText("⚠️ Erişilebilirlik izni gerekli");
            tvStatus.setTextColor(0xFFF7A26A);
            btnToggle.setText("İzin Ver ve Başlat");
        } else if (active) {
            tvStatus.setText("🟢 Filtre Aktif — Her uygulamada çalışıyor");
            tvStatus.setTextColor(0xFF6AF7A2);
            btnToggle.setText("Filtreyi Kapat");
        } else {
            tvStatus.setText("⭕ Filtre Kapalı");
            tvStatus.setTextColor(0xFFE8E8F0);
            btnToggle.setText("Filtreyi Aç");
        }
        updateLabelUI(enabled);
    }

    private boolean isAccessibilityServiceEnabled() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        List<AccessibilityServiceInfo> services =
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        for (AccessibilityServiceInfo s : services) {
            if (s.getId().contains(getPackageName())) return true;
        }
        return false;
    }

    private String getTypeFromCheckedId(int id) {
        if (id == R.id.rb_protanopia)   return "protanopia";
        if (id == R.id.rb_tritanopia)   return "tritanopia";
        if (id == R.id.rb_monochromacy) return "monochromacy";
        return "deuteranopia";
    }

    private void loadSavedSettings() {
        String type = prefs.getString("color_type", "deuteranopia");
        switch (type) {
            case "protanopia":   rgType.check(R.id.rb_protanopia); break;
            case "tritanopia":   rgType.check(R.id.rb_tritanopia); break;
            case "monochromacy": rgType.check(R.id.rb_monochromacy); break;
            default:             rgType.check(R.id.rb_deuteranopia);
        }
        int strength = Math.round(prefs.getFloat("strength", 0.7f) * 100);
        sbStrength.setProgress(strength);
        tvStrength.setText(strength + "%");
    }
}
