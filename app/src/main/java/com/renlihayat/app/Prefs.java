package com.renlihayat.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Uygulama ayarları. */
public final class Prefs {
    public static final String STYLE_SHAPE_NUMBER = "shape_number";
    public static final String STYLE_NUMBER = "number";
    public static final String STYLE_LETTER = "letter";

    private static final String FILE = "renkli_hayat";
    private static final String KEY_ACTIVE = "labels_active";
    private static final String KEY_STYLE = "label_style";
    private static final String KEY_SIZE = "label_size";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean isActive(Context c) { return sp(c).getBoolean(KEY_ACTIVE, false); }
    public static void setActive(Context c, boolean v) { sp(c).edit().putBoolean(KEY_ACTIVE, v).apply(); }

    public static String style(Context c) { return sp(c).getString(KEY_STYLE, STYLE_SHAPE_NUMBER); }
    public static void setStyle(Context c, String v) { sp(c).edit().putString(KEY_STYLE, v).apply(); }

    /** 0.6 – 1.6 arası boyut çarpanı. */
    public static float size(Context c) { return sp(c).getFloat(KEY_SIZE, 1f); }
    public static void setSize(Context c, float v) { sp(c).edit().putFloat(KEY_SIZE, v).apply(); }
}
