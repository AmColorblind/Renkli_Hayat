package com.renlihayat.app;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int BG = 0xFF0A0A0F, CARD = 0xFF16161F, TEXT = 0xFFE8E8F0,
            MUTED = 0xFF8A8AA0, ACCENT = 0xFF7C6AF7, OK = 0xFF6AF7A2, WARN = 0xFFF7A26A;

    private float dp;
    private TextView stepAccessStatus, stepBatteryStatus, statusText;
    private Button mainButton;
    private final List<BadgeView> legendBadges = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = vertical();
        root.setPadding(px(18), px(18), px(18), px(32));
        scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        setContentView(scroll);

        // Başlık
        TextView title = text("🌈 Renkli Hayat", 30, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);
        TextView sub = text("Ekrandaki renklerin üstüne simge ve numara koyar. Rengi göremesen bile şekilden ve numaradan hangi renk olduğunu anlarsın.", 14, MUTED);
        sub.setPadding(0, px(6), 0, px(14));
        root.addView(sub);

        // Durum + ana düğme
        statusText = text("", 16, TEXT);
        statusText.setTypeface(Typeface.DEFAULT_BOLD);
        mainButton = button("", ACCENT);
        mainButton.setTextSize(18);
        mainButton.setOnClickListener(v -> onMainButton());
        LinearLayout statusCard = card();
        statusCard.addView(statusText);
        statusCard.addView(space(10));
        statusCard.addView(mainButton, new LinearLayout.LayoutParams(-1, px(60)));
        root.addView(statusCard);

        root.addView(buildSetupCard());
        root.addView(buildDemoCard());
        root.addView(buildSettingsCard());
        root.addView(buildLegendCard());
        root.addView(buildExtraCard());

        String ver = "";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        TextView foot = text("Sürüm " + ver + " · Android " + android.os.Build.VERSION.RELEASE
                + "\nGPL v3 — İnsanlığa açık, ücretsiz. 🤲", 12, MUTED);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, px(16), 0, 0);
        root.addView(foot);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    // ── Kartlar ─────────────────────────────────────────

    private View buildSetupCard() {
        LinearLayout c = card();
        c.addView(header("KURULUM (bir kez yapılır)"));

        c.addView(stepTitle("1) Kısıtlı ayarlara izin ver"));
        c.addView(text("Xiaomi/Android, internetten indirilen uygulamaların erişilebilirlik iznini kilitler. "
                + "Açılan sayfada sağ üstteki ⋮ (üç nokta) → \"Kısıtlı ayarlara izin ver\" seçeneğine dokun. "
                + "(Bu seçenek yoksa bu adımı atla.)", 13, MUTED));
        Button b1 = button("Uygulama bilgilerini aç", 0xFF2A2A3A);
        b1.setOnClickListener(v -> openAppDetails());
        c.addView(b1, btnLp());

        c.addView(stepTitle("2) Erişilebilirlik iznini aç"));
        c.addView(text("Açılan listede \"İndirilen uygulamalar\" → \"Renkli Hayat\" → aç. "
                + "Ekranı görebilmesi için bu izin şart; hiçbir veri telefondan dışarı gönderilmez.", 13, MUTED));
        stepAccessStatus = text("", 14, TEXT);
        c.addView(stepAccessStatus);
        Button b2 = button("Erişilebilirlik ayarlarını aç", 0xFF2A2A3A);
        b2.setOnClickListener(v -> openAccessibility());
        c.addView(b2, btnLp());

        c.addView(stepTitle("3) Arka planda kapanmasın"));
        c.addView(text("HyperOS pil tasarrufu uygulamayı kapatabilir. \"Kısıtlama yok\" seç ve "
                + "\"Otomatik başlatma\"yı aç.", 13, MUTED));
        stepBatteryStatus = text("", 14, TEXT);
        c.addView(stepBatteryStatus);
        Button b3 = button("Pil kısıtlamasını kaldır", 0xFF2A2A3A);
        b3.setOnClickListener(v -> requestBattery());
        c.addView(b3, btnLp());
        Button b4 = button("Otomatik başlatma (Xiaomi)", 0xFF2A2A3A);
        b4.setOnClickListener(v -> openAutostart());
        c.addView(b4, btnLp());

        c.addView(stepTitle("İpucu: Hızlı açma düğmesi"));
        c.addView(text("Bildirim panelini aşağı çek → düzenle (kalem) → \"Renk Etiketleri\" düğmesini ekle. "
                + "Böylece etiketleri her yerden tek dokunuşla açıp kapatırsın.", 13, MUTED));
        return c;
    }

    private View buildDemoCard() {
        LinearLayout c = card();
        c.addView(header("DENEME — Etiketler açıkken bu kutuların üstünde simgeler çıkar"));
        int[] colors = new int[ColorLabels.COUNT + 1];
        System.arraycopy(ColorLabels.SAMPLES, 0, colors, 0, ColorLabels.COUNT);
        colors[ColorLabels.COUNT] = 0xFF9E9E9E;
        LinearLayout row = null;
        for (int i = 0; i < colors.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                c.addView(row, new LinearLayout.LayoutParams(-1, px(84)));
            }
            View box = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(colors[i]);
            g.setCornerRadius(px(10));
            box.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            lp.setMargins(px(3), px(3), px(3), px(3));
            row.addView(box, lp);
        }
        return c;
    }

    private View buildSettingsCard() {
        LinearLayout c = card();
        c.addView(header("ETİKET GÖRÜNÜMÜ"));

        RadioGroup rg = new RadioGroup(this);
        String[][] opts = {
            { Prefs.STYLE_SHAPE_NUMBER, "Simge + Numara   (▲ 1)" },
            { Prefs.STYLE_NUMBER, "Sadece Numara   (1)" },
            { Prefs.STYLE_LETTER, "Harf Kodu   (KR, YŞ, MV…)" },
        };
        String cur = Prefs.style(this);
        for (int i = 0; i < opts.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(opts[i][1]);
            rb.setTextColor(TEXT);
            rb.setTextSize(15);
            rb.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            rb.setMinHeight(px(46));
            rg.addView(rb);
            if (opts[i][0].equals(cur)) rb.setChecked(true);
        }
        rg.setOnCheckedChangeListener((g, id) -> {
            Prefs.setStyle(this, opts[id - 1000][0]);
            for (BadgeView bv : legendBadges) bv.setStyle(Prefs.style(this));
            LabelService s = LabelService.get();
            if (s != null) s.applySettings();
        });
        c.addView(rg);

        TextView sizeLbl = text("", 14, MUTED);
        sizeLbl.setPadding(0, px(10), 0, 0);
        c.addView(sizeLbl);
        SeekBar sb = new SeekBar(this);
        sb.setMax(100); // 0..100 → 0.6x .. 1.6x
        sb.setProgress(Math.round((Prefs.size(this) - 0.6f) * 100));
        sb.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        sb.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        sizeLbl.setText("Etiket boyutu: %" + Math.round(Prefs.size(this) * 100));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                float v = 0.6f + p / 100f;
                sizeLbl.setText("Etiket boyutu: %" + Math.round(v * 100));
                Prefs.setSize(MainActivity.this, v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {
                LabelService svc = LabelService.get();
                if (svc != null) svc.applySettings();
            }
        });
        c.addView(sb, new LinearLayout.LayoutParams(-1, px(44)));
        return c;
    }

    private View buildLegendCard() {
        LinearLayout c = card();
        c.addView(header("RENK ANAHTARI"));
        for (int i = 0; i < ColorLabels.COUNT; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, px(4), 0, px(4));

            View sw = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(ColorLabels.SAMPLES[i]);
            g.setCornerRadius(px(6));
            sw.setBackground(g);
            row.addView(sw, new LinearLayout.LayoutParams(px(30), px(30)));

            BadgeView bv = new BadgeView(this, i);
            bv.setStyle(Prefs.style(this));
            legendBadges.add(bv);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(px(64), px(30));
            blp.leftMargin = px(12);
            row.addView(bv, blp);

            TextView name = text(ColorLabels.NAMES[i], 16, TEXT);
            name.setPadding(px(12), 0, 0, 0);
            row.addView(name);
            c.addView(row);
        }
        return c;
    }

    private View buildExtraCard() {
        LinearLayout c = card();
        c.addView(header("EK: EKRAN RENK DÜZELTME"));
        c.addView(text("Android'in kendi \"Renk düzeltme\" filtresi tüm ekranın renklerini kaydırır. "
                + "Etiketlerle birlikte kullanabilirsin.", 13, MUTED));
        Button b = button("Renk düzeltme ayarını aç", 0xFF2A2A3A);
        b.setOnClickListener(v -> openColorCorrection());
        c.addView(b, btnLp());
        return c;
    }

    // ── Durum ───────────────────────────────────────────

    private void refresh() {
        boolean svcOn = isServiceEnabled();
        boolean showing = LabelService.isShowing();
        stepAccessStatus.setText(svcOn ? "✅ İzin verildi" : "❌ Henüz açılmadı");
        stepAccessStatus.setTextColor(svcOn ? OK : WARN);
        boolean batt = isBatteryUnrestricted();
        stepBatteryStatus.setText(batt ? "✅ Pil kısıtlaması yok" : "⚠️ Pil kısıtlaması var");
        stepBatteryStatus.setTextColor(batt ? OK : WARN);

        if (!LabelService.isSupported()) {
            statusText.setText("⚠️ Ekran etiketleri Android 11 ve üstünde çalışır. Bu telefon: Android "
                    + android.os.Build.VERSION.RELEASE);
            statusText.setTextColor(WARN);
            mainButton.setText("Desteklenmiyor");
            mainButton.setEnabled(false);
            return;
        }
        if (!svcOn) {
            statusText.setText("⚠️ Önce aşağıdaki kurulum adımlarını yap");
            statusText.setTextColor(WARN);
            mainButton.setText("Erişilebilirlik iznini aç");
        } else if (showing) {
            statusText.setText("🟢 Etiketler açık — her uygulamada çalışıyor");
            statusText.setTextColor(OK);
            mainButton.setText("Etiketleri kapat");
        } else {
            statusText.setText("⭕ Etiketler kapalı");
            statusText.setTextColor(TEXT);
            mainButton.setText("Etiketleri aç");
        }
    }

    private void onMainButton() {
        LabelService s = LabelService.get();
        if (s == null) { openAccessibility(); return; }
        boolean on = !LabelService.isShowing();
        Prefs.setActive(this, on);
        if (on) s.startLabels(); else s.stopLabels();
        refresh();
    }

    private boolean isServiceEnabled() {
        if (LabelService.get() != null) return true;
        AccessibilityManager am = (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        ComponentName me = new ComponentName(this, LabelService.class);
        for (AccessibilityServiceInfo i : am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            ComponentName cn = ComponentName.unflattenFromString(i.getId());
            if (me.equals(cn)) return true;
        }
        return false;
    }

    private boolean isBatteryUnrestricted() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    // ── Ayar sayfaları ──────────────────────────────────

    private void openAppDetails() {
        tryStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private void openAccessibility() {
        tryStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }

    @android.annotation.SuppressLint("BatteryLife")
    private void requestBattery() {
        if (isBatteryUnrestricted()) { openAppDetails(); return; }
        if (!tryStart(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + getPackageName())))) {
            openAppDetails();
        }
    }

    private void openAutostart() {
        Intent i = new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        if (!tryStart(i)) openAppDetails();
    }

    private void openColorCorrection() {
        if (!tryStart(new Intent("com.android.settings.ACCESSIBILITY_COLOR_SPACE_SETTINGS"))) openAccessibility();
    }

    private boolean tryStart(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    // ── Görünüm yardımcıları ────────────────────────────

    private int px(float v) { return Math.round(v * dp); }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout card() {
        LinearLayout l = vertical();
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(px(18));
        l.setBackground(g);
        l.setPadding(px(16), px(16), px(16), px(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = px(14);
        l.setLayoutParams(lp);
        return l;
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private TextView header(String s) {
        TextView t = text(s, 12, MUTED);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.06f);
        t.setPadding(0, 0, 0, px(10));
        return t;
    }

    private TextView stepTitle(String s) {
        TextView t = text(s, 16, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, px(12), 0, px(4));
        return t;
    }

    private Button button(String s, int color) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(0xFFFFFFFF);
        b.setTextSize(15);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(px(14));
        b.setBackground(g);
        return b;
    }

    private LinearLayout.LayoutParams btnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(50));
        lp.topMargin = px(8);
        return lp;
    }

    private View space(int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, px(h)));
        return v;
    }
}
