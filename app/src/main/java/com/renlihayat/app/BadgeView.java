package com.renlihayat.app;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** Uygulama içinde tek bir rozeti gösteren küçük görünüm (renk anahtarı için). */
public class BadgeView extends View {
    private final BadgeDrawer drawer = new BadgeDrawer();
    private int color;
    private String style = Prefs.STYLE_SHAPE_NUMBER;

    public BadgeView(Context c, int color) {
        super(c);
        this.color = color;
    }

    public void setStyle(String s) { style = s; invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        float r = getHeight() / 2f - 2;
        drawer.draw(c, getWidth() / 2f, getHeight() / 2f, r, color, style);
    }
}
