package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Reiter „Mehr“: Uhr/Health Connect, Einstellungen, eigene Übungen, Datensicherung. */
final class TabMehr {

    private TabMehr() {}

    static void bauen(MainActivity a, LinearLayout root) {
        Context c = a;
        Daten d = a.daten;
        Ui.kopf(root, "Mehr", "Uhr, Einstellungen und Sicherung");

        // ---- Galaxy Watch / Health Connect
        LinearLayout uk = Ui.karte(root);
        Ui.kartenTitel(uk, "Galaxy Watch (Health Connect)");
        boolean verbunden = a.prefs.getBoolean(MainActivity.PREF_UHR, false);
        if (verbunden) {
            LinearLayout z = Ui.zeile(c);
            z.addView(Ui.punkt(c, c.getColor(R.color.ok), 10));
            TextView t = Ui.text(c, "  Verbunden", 15, R.color.text, true);
            z.addView(t);
            uk.addView(z);
            long letzter = a.prefs.getLong(MainActivity.PREF_UHR_LETZTER, 0);
            String status = a.uhrLaeuft ? "Daten werden geholt …"
                    : "Letzter Abgleich: " + Fmt.zeitpunkt(letzter) + (a.uhrMeldung != null ? "\n" + a.uhrMeldung : "");
            TextView s = Ui.hinweis(c, status);
            s.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 12));
            uk.addView(s);
            TextView jetzt = Ui.knopf(c, a.uhrLaeuft ? "Läuft …" : "Jetzt abgleichen", true, R.drawable.ic_uhr);
            jetzt.setOnClickListener(v -> a.uhrAbgleichen(true));
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.bottomMargin = Ui.dp(c, 8);
            uk.addView(jetzt, lp);
            TextView trennen = Ui.knopf(c, "Verbindung trennen", false, 0);
            trennen.setOnClickListener(v -> a.uhrTrennen());
            uk.addView(trennen, Ui.breit());
            TextView h = Ui.hinweis(c, "Läufe, Radtouren & Co. von der Uhr erscheinen automatisch im Verlauf. "
                    + "Bei Gym-Trainings in der App werden Puls und Kalorien der Uhr dazugeholt. "
                    + "Die Uhr muss dafür in Samsung Health mit Health Connect synchronisiert sein.");
            h.setPadding(0, Ui.dp(c, 12), 0, 0);
            uk.addView(h);
        } else {
            uk.addView(Ui.hinweis(c, "Verbinde die App mit Health Connect, dann kommen deine Läufe und Radtouren "
                    + "von der Galaxy Watch automatisch in den Verlauf – mit Strecke, Puls und Kalorien. "
                    + "Bei Gym-Trainings holt die App Puls und Kalorien für die Trainingszeit dazu.\n\n"
                    + "Vorher einmal in Samsung Health prüfen: Einstellungen → Health Connect → Synchronisierung an."));
            TextView verbinden = Ui.knopf(c, "Mit Health Connect verbinden", true, R.drawable.ic_herz);
            verbinden.setOnClickListener(v -> a.uhrVerbinden());
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.topMargin = Ui.dp(c, 14);
            uk.addView(verbinden, lp);
            if (a.uhrMeldung != null) {
                TextView m = Ui.text(c, a.uhrMeldung, 13, R.color.danger, true);
                m.setPadding(0, Ui.dp(c, 8), 0, 0);
                uk.addView(m);
            }
        }

        // ---- Einstellungen
        LinearLayout ek = Ui.karte(root);
        Ui.kartenTitel(ek, "Einstellungen");
        ek.addView(Ui.text(c, "Standard-Pause zwischen Sätzen", 15, R.color.text, true));
        TextView ph = Ui.hinweis(c, "Gilt für alle Übungen ohne eigene Pause (im Plan oder per ⋯ im Training änderbar).");
        ph.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 10));
        ek.addView(ph);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.zeile(c);
        int aktuell = a.standardPause();
        for (int sek : new int[]{45, 60, 90, 120, 150, 180, 240}) {
            boolean aktiv = sek == aktuell;
            TextView chip = Ui.chip(c, Fmt.pause(sek), aktiv ? R.drawable.bg_chip_selected : R.drawable.bg_chip_neutral,
                    aktiv ? R.color.on_primary : R.color.text);
            chip.setOnClickListener(v -> {
                a.prefs.edit().putInt(MainActivity.PREF_PAUSE, sek).apply();
                a.neuZeichnen();
            });
            LinearLayout.LayoutParams lp = Ui.klein();
            lp.rightMargin = Ui.dp(c, 6);
            chips.addView(chip, lp);
        }
        hs.addView(chips);
        ek.addView(hs, Ui.breit());
        ek.addView(Ui.abstand(c, 12));
        Switch wach = Ui.schalterZeile(ek, "Bildschirm im Training anlassen",
                "Das Handy geht während eines Trainings nicht in den Standby.",
                a.prefs.getBoolean(MainActivity.PREF_WACH, true));
        wach.setOnCheckedChangeListener((b, an) -> {
            a.prefs.edit().putBoolean(MainActivity.PREF_WACH, an).apply();
            a.bildschirmWachPruefen();
        });
        TextView benachr = Ui.text(c, "Benachrichtigungen & Pausen-Ton einstellen ›", 14, R.color.primary, true);
        benachr.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 4));
        benachr.setOnClickListener(v -> {
            try {
                android.content.Intent i = new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.getPackageName());
                a.startActivity(i);
            } catch (Exception e) {
                a.toast("Einstellungen konnten nicht geöffnet werden.");
            }
        });
        ek.addView(benachr);

        // ---- Eigene Übungen
        LinearLayout ok = Ui.karte(root);
        Ui.kartenTitel(ok, "Eigene Übungen");
        if (d.eigeneUebungen.isEmpty()) {
            ok.addView(Ui.hinweis(c, "Fehlt dir eine Übung in der Liste? Leg sie hier oder direkt im Training an."));
        }
        for (Daten.Uebung u : d.eigeneUebungen) {
            LinearLayout z = Ui.listenZeile(ok, null, u.name, u.gruppe + " · " + Katalog.artName(u.art),
                    R.color.text_secondary, null, 0);
            z.setBackgroundResource(R.drawable.bg_row);
            z.setOnClickListener(v -> {
                boolean benutzt = d.wirdBenutzt(u.id);
                String[] punkte = benutzt ? new String[]{"Ändern"} : new String[]{"Ändern", "Löschen"};
                new AlertDialog.Builder(c)
                        .setTitle(u.name)
                        .setItems(punkte, (dlg, w) -> {
                            if (w == 0) UebungsWahl.eigeneBearbeiten(a, u, "", null);
                            else {
                                d.eigeneUebungen.remove(u);
                                d.speichern();
                                a.neuZeichnen();
                            }
                        })
                        .show();
            });
        }
        TextView neu = Ui.text(c, "+ Eigene Übung anlegen", 14.5f, R.color.primary, true);
        neu.setPadding(Ui.dp(c, 4), Ui.dp(c, 10), 0, 0);
        neu.setOnClickListener(v -> UebungsWahl.eigeneBearbeiten(a, null, "", null));
        ok.addView(neu);

        // ---- Sicherung
        LinearLayout sk = Ui.karte(root);
        Ui.kartenTitel(sk, "Datensicherung");
        sk.addView(Ui.hinweis(c, "Alle Daten liegen nur auf diesem Handy. Speichere ab und zu eine Sicherung "
                + "(z. B. in Google Drive) – damit ist nichts verloren, falls du das Handy wechselst oder die App neu installieren musst."));
        LinearLayout r = Ui.zeile(c);
        r.setPadding(0, Ui.dp(c, 14), 0, 0);
        TextView exp = Ui.knopf(c, "Sichern", true, 0);
        exp.setOnClickListener(v -> a.exportieren());
        LinearLayout.LayoutParams g = Ui.gewicht(1);
        g.rightMargin = Ui.dp(c, 8);
        r.addView(exp, g);
        TextView imp = Ui.knopf(c, "Einspielen", false, 0);
        imp.setOnClickListener(v -> a.importieren());
        r.addView(imp, Ui.gewicht(1));
        sk.addView(r, Ui.breit());

        // ---- Frühere Trainings übernehmen
        LinearLayout tk = Ui.karte(root);
        Ui.kartenTitel(tk, "Frühere Trainings importieren");
        tk.addView(Ui.hinweis(c, "Übernimmt deine alten Trainings aus einer CSV-Datei – z. B. aus Hevy "
                + "(Profil → Einstellungen → Daten exportieren & importieren → Trainings exportieren) oder Strong. "
                + "Die Übungen werden automatisch zugeordnet, unbekannte kannst du selbst zuordnen. "
                + "Schon vorhandene Trainings werden übersprungen."));
        TextView timp = Ui.knopf(c, "CSV-Datei auswählen", false, R.drawable.ic_plus);
        timp.setOnClickListener(v -> a.trainingsImportieren());
        LinearLayout.LayoutParams tlp = Ui.breit();
        tlp.topMargin = Ui.dp(c, 12);
        tk.addView(timp, tlp);

        // ---- Über
        LinearLayout ik = Ui.karte(root);
        Ui.kartenTitel(ik, "Über die App");
        String version = "";
        try {
            version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        ik.addView(Ui.text(c, c.getString(R.string.app_name) + " " + version, 15, R.color.text, true));
        int saetze = 0;
        for (Daten.Training t : d.trainings) saetze += t.fertigeSaetze();
        TextView info = Ui.hinweis(c, Fmt.anzahl(d.trainings.size(), "Training", "Trainings") + " · "
                + Fmt.anzahl(saetze, "Satz", "Sätze") + " · " + Katalog.alle().size() + " Übungen in der Liste\n"
                + "Schwester-App von Zeitwächter und Vermögenswächter. Kein Internet, keine Werbung, kein Abo.\n\n"
                + "Übungszeichnungen: Everkinetic (github.com/everkinetic/data), Lizenz CC BY-SA 4.0 – für die App "
                + "verkleinert und freigestellt.");
        info.setPadding(0, Ui.dp(c, 4), 0, 0);
        ik.addView(info);
        TextView ds = Ui.text(c, "Datenschutz ›", 14, R.color.primary, true);
        ds.setPadding(0, Ui.dp(c, 10), 0, 0);
        ds.setOnClickListener(v -> a.startActivity(new android.content.Intent(c, DatenschutzActivity.class)));
        ik.addView(ds);
    }
}
