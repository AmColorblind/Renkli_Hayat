package com.renlihayat.app;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Ekranın üstünde, tespit edilen renk bölgelerine rozet çizen şeffaf katman. */
public class LabelOverlayView extends View {

    public static class Label {
        public final float x, y;  // ekran koordinatı (piksel)
        public final int color;   // ColorLabels indeksi
        public Label(float x, float y, int color) { this.x = x; this.y = y; this.color = color; }
    }

    private final List<Label> labels = new ArrayList<>();
    private final BadgeDrawer drawer = new BadgeDrawer();
    private final int[] loc = new int[2];
    private String style = Prefs.STYLE_SHAPE_NUMBER;
    private float radiusPx;

    public LabelOverlayView(Context context) {
        super(context);
    }

    public void configure(String style, float radiusPx) {
        this.style = style;
        this.radiusPx = radiusPx;
        invalidate();
    }

    public void setLabels(List<Label> newLabels) {
        labels.clear();
        labels.addAll(newLabels);
        invalidate();
    }

    public void clear() {
        if (labels.isEmpty()) return;
        labels.clear();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (labels.isEmpty()) return;
        getLocationOnScreen(loc);
        for (Label l : labels) {
            drawer.draw(canvas, l.x - loc[0], l.y - loc[1], radiusPx, l.color, style);
        }
    }
}
