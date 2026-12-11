package de.marcel.trainingswaechter;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Der Wecker für das Pausenende ruft das hier auf. */
public class PauseReceiver extends BroadcastReceiver {

    static final String EXTRA_TEXT = "naechstes";

    @Override
    public void onReceive(Context context, Intent intent) {
        Pause.endeMelden(context, intent.getStringExtra(EXTRA_TEXT));
        MainActivity a = MainActivity.sichtbar;
        if (a != null) a.runOnUiThread(a::pauseVorbei);
    }
}
