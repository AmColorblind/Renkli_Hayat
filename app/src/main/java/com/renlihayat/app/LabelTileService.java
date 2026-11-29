package com.renlihayat.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Bildirim panelindeki "Renk Etiketleri" hızlı ayar düğmesi. */
public class LabelTileService extends TileService {

    @Override
    public void onStartListening() {
        update();
    }

    @Override
    public void onClick() {
        LabelService svc = LabelService.get();
        if (svc == null || !LabelService.isSupported()) {
            // Servis kapalı → uygulamayı aç, kurulum adımlarını göstersin
            Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE));
            } else {
                startActivityAndCollapseCompat(i);
            }
            return;
        }
        boolean on = !LabelService.isShowing();
        Prefs.setActive(this, on);
        if (on) svc.startLabels(); else svc.stopLabels();
        update();
    }

    @SuppressWarnings("deprecation")
    private void startActivityAndCollapseCompat(Intent i) {
        startActivityAndCollapse(i);
    }

    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(LabelService.isShowing() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel(getString(R.string.tile_label));
        t.updateTile();
    }
}
