package de.marcel.trainingswaechter;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Build;

/**
 * Pausen-Timer und Benachrichtigungen.
 *
 * - Während das Training läuft, zeigt eine stille Benachrichtigung die Trainingszeit
 *   bzw. den Countdown der Pause (ein Tipp darauf öffnet die App).
 * - Ist die Pause vorbei, klingelt ein Wecker (AlarmManager) – auch bei gesperrtem Handy –
 *   und PauseReceiver zeigt eine Benachrichtigung mit Vibration.
 */
final class Pause {

    private Pause() {}

    static final String KANAL_LAEUFT = "training_laeuft";
    static final String KANAL_ENDE = "pause_ende_v1";
    static final int ID_LAEUFT = 1;
    static final int ID_ENDE = 2;
    private static final int REQ_ALARM = 10;
    private static final int REQ_OEFFNEN = 11;

    static void kanaeleAnlegen(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel laeuft = new NotificationChannel(KANAL_LAEUFT, "Training läuft",
                NotificationManager.IMPORTANCE_LOW);
        laeuft.setDescription("Zeigt Trainingszeit und Pausen-Countdown");
        laeuft.setShowBadge(false);
        nm.createNotificationChannel(laeuft);

        NotificationChannel ende = new NotificationChannel(KANAL_ENDE, "Pause vorbei",
                NotificationManager.IMPORTANCE_HIGH);
        ende.setDescription("Meldet sich mit Vibration, wenn die Satzpause vorbei ist");
        ende.enableVibration(true);
        ende.setVibrationPattern(new long[]{0, 400, 200, 400, 200, 600});
        ende.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build());
        nm.createNotificationChannel(ende);
    }

    private static PendingIntent oeffnen(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        i.putExtra(MainActivity.EXTRA_TRAINING, true);
        return PendingIntent.getActivity(c, REQ_OEFFNEN, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent alarmIntent(Context c, String text) {
        Intent i = new Intent(c, PauseReceiver.class);
        if (text != null) i.putExtra(PauseReceiver.EXTRA_TEXT, text);
        return PendingIntent.getBroadcast(c, REQ_ALARM, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Startet die Pause: Wecker stellen und Countdown in der Benachrichtigung zeigen. */
    static void starten(Context c, Daten.Training t, int sekunden, String naechstes) {
        long ende = System.currentTimeMillis() + sekunden * 1000L;
        t.pauseEnde = ende;
        t.pauseLaenge = sekunden;
        weckerStellen(c, ende, naechstes);
        laeuftAnzeigen(c, t);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(ID_ENDE);
    }

    /** Pause verlängern/verkürzen (z. B. ±15 s). */
    static void aendern(Context c, Daten.Training t, int deltaSek, String naechstes) {
        if (t.pauseEnde <= 0) return;
        t.pauseEnde += deltaSek * 1000L;
        t.pauseLaenge = Math.max(5, t.pauseLaenge + deltaSek);
        if (t.pauseEnde <= System.currentTimeMillis() + 1000) {
            stoppen(c, t);
            return;
        }
        weckerStellen(c, t.pauseEnde, naechstes);
        laeuftAnzeigen(c, t);
    }

    static void stoppen(Context c, Daten.Training t) {
        if (t != null) {
            t.pauseEnde = 0;
            t.pauseLaenge = 0;
        }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(alarmIntent(c, null));
        if (t != null) laeuftAnzeigen(c, t);
    }

    private static void weckerStellen(Context c, long wann, String naechstes) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = alarmIntent(c, naechstes);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wann, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wann, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wann, pi);
        }
    }

    /** Stille Benachrichtigung „Training läuft“ bzw. „Pause – noch 1:12“. */
    static void laeuftAnzeigen(Context c, Daten.Training t) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null || t == null) return;
        boolean pause = t.pauseEnde > System.currentTimeMillis();
        Notification.Builder b = new Notification.Builder(c, KANAL_LAEUFT)
                .setSmallIcon(R.drawable.ic_stat_hantel)
                .setContentIntent(oeffnen(c))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setCategory(Notification.CATEGORY_STOPWATCH)
                .setColor(c.getColor(R.color.primary));
        if (pause) {
            b.setContentTitle("Pause")
                    .setContentText(t.name.isEmpty() ? "Training läuft" : t.name)
                    .setWhen(t.pauseEnde)
                    .setChronometerCountDown(true);
        } else {
            b.setContentTitle(t.name.isEmpty() ? "Training läuft" : t.name)
                    .setContentText(Fmt.anzahl(t.fertigeSaetze(), "Satz", "Sätze") + " erledigt")
                    .setWhen(t.start)
                    .setChronometerCountDown(false);
        }
        try {
            nm.notify(ID_LAEUFT, b.build());
        } catch (SecurityException ignored) {
            // Benachrichtigungen nicht erlaubt – der Timer in der App funktioniert trotzdem
        }
    }

    /** Training beendet: alles wegräumen. */
    static void allesAus(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(alarmIntent(c, null));
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.cancel(ID_LAEUFT);
            nm.cancel(ID_ENDE);
        }
    }

    /** Wird vom Wecker aufgerufen: Pause vorbei. */
    static void endeMelden(Context c, String naechstes) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        Notification.Builder b = new Notification.Builder(c, KANAL_ENDE)
                .setSmallIcon(R.drawable.ic_stat_hantel)
                .setContentTitle("Pause vorbei – weiter geht's!")
                .setContentText(naechstes == null || naechstes.isEmpty() ? "Zeit für den nächsten Satz" : "Als Nächstes: " + naechstes)
                .setContentIntent(oeffnen(c))
                .setAutoCancel(true)
                .setTimeoutAfter(60_000)
                .setCategory(Notification.CATEGORY_ALARM)
                .setColor(c.getColor(R.color.primary));
        try {
            nm.notify(ID_ENDE, b.build());
        } catch (SecurityException ignored) {
        }
        // Countdown-Benachrichtigung wieder auf „Training läuft“ umstellen
        Daten d = Daten.get(c);
        if (d.aktiv != null) {
            d.aktiv.pauseEnde = 0;
            d.speichern();
            laeuftAnzeigen(c, d.aktiv);
        }
    }
}
