package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Auswahl einer Übung (mit Suche, nach Muskelgruppen sortiert) und „Eigene Übung anlegen“. */
final class UebungsWahl {

    private UebungsWahl() {}

    interface Gewaehlt {
        void gewaehlt(Daten.Uebung u);
    }

    static void zeigen(MainActivity a, String titel, Gewaehlt fertig) {
        Context c = a;
        LinearLayout box = Ui.spalte(c);
        int p = Ui.dp(c, 16);
        box.setPadding(p, Ui.dp(c, 4), p, 0);
        EditText suche = Ui.feld(c, "Suchen, z. B. „Bank“ oder „Rücken“");
        box.addView(suche, Ui.breit());

        TextView eigene = Ui.text(c, "+ Eigene Übung anlegen", 14.5f, R.color.primary, true);
        eigene.setBackgroundResource(R.drawable.bg_row);
        eigene.setPadding(Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 8));
        box.addView(eigene, Ui.breit());

        ScrollView scroll = new ScrollView(c);
        LinearLayout liste = Ui.spalte(c);
        scroll.addView(liste);
        int hoehe = (int) (c.getResources().getDisplayMetrics().heightPixels * 0.55);
        box.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, hoehe));

        final AlertDialog dlg = new AlertDialog.Builder(c)
                .setTitle(titel)
                .setView(box)
                .setNegativeButton("Abbrechen", null)
                .create();

        final Runnable fuellen = () -> listeFuellen(a, liste, suche.getText().toString(), u -> {
            dlg.dismiss();
            fertig.gewaehlt(u);
        });
        suche.addTextChangedListener(new TrainingAnsicht.Beobachter(s -> fuellen.run()));
        eigene.setOnClickListener(v -> {
            dlg.dismiss();
            eigeneBearbeiten(a, null, suche.getText().toString().trim(), fertig);
        });
        fuellen.run();
        dlg.show();
    }

    private static void listeFuellen(MainActivity a, LinearLayout liste, String suche, Gewaehlt fertig) {
        Context c = a;
        liste.removeAllViews();
        String s = suche.trim().toLowerCase(Locale.GERMANY);
        List<Daten.Uebung> alle = a.daten.alleUebungen();

        // Zuletzt benutzte Übungen zuerst (nur ohne Suche)
        if (s.isEmpty()) {
            List<String> zuletzt = new ArrayList<>();
            for (Daten.Training t : a.daten.trainings) {
                for (Daten.Eintrag e : t.eintraege) {
                    if (!zuletzt.contains(e.uebungId)) zuletzt.add(e.uebungId);
                }
                if (zuletzt.size() >= 8) break;
            }
            if (!zuletzt.isEmpty()) {
                gruppenTitel(liste, "Zuletzt gemacht");
                for (int i = 0; i < Math.min(8, zuletzt.size()); i++) zeile(a, liste, a.daten.uebung(zuletzt.get(i)), fertig);
            }
        }

        int treffer = 0;
        for (String g : Katalog.GRUPPEN) {
            boolean titel = false;
            for (Daten.Uebung u : alle) {
                if (!g.equals(u.gruppe)) continue;
                if (!s.isEmpty() && !u.name.toLowerCase(Locale.GERMANY).contains(s)
                        && !u.gruppe.toLowerCase(Locale.GERMANY).contains(s)) continue;
                if (!titel) {
                    gruppenTitel(liste, g);
                    titel = true;
                }
                zeile(a, liste, u, fertig);
                treffer++;
            }
        }
        // Eigene Übungen mit unbekannter Gruppe
        for (Daten.Uebung u : alle) {
            boolean bekannt = false;
            for (String g : Katalog.GRUPPEN) if (g.equals(u.gruppe)) bekannt = true;
            if (bekannt) continue;
            if (!s.isEmpty() && !u.name.toLowerCase(Locale.GERMANY).contains(s)) continue;
            zeile(a, liste, u, fertig);
            treffer++;
        }
        if (treffer == 0) {
            TextView h = Ui.hinweis(c, "Nichts gefunden. Leg die Übung oben als eigene Übung an.");
            h.setPadding(0, Ui.dp(c, 16), 0, 0);
            liste.addView(h);
        }
    }

    private static void gruppenTitel(LinearLayout liste, String s) {
        Context c = liste.getContext();
        TextView t = Ui.text(c, s.toUpperCase(Locale.GERMANY), 11.5f, R.color.text_secondary, true);
        t.setLetterSpacing(0.06f);
        t.setPadding(Ui.dp(c, 4), Ui.dp(c, 14), 0, Ui.dp(c, 4));
        liste.addView(t);
    }

    private static void zeile(MainActivity a, LinearLayout liste, Daten.Uebung u, Gewaehlt fertig) {
        Context c = a;
        LinearLayout z = Ui.zeile(c);
        z.setBackgroundResource(R.drawable.bg_row);
        z.setPadding(Ui.dp(c, 2), Ui.dp(c, 6), 0, Ui.dp(c, 6));
        android.widget.ImageView bild = Ausfuehrung.vorschau(c, u.id, 40);
        if (bild != null) {
            LinearLayout.LayoutParams blp = (LinearLayout.LayoutParams) bild.getLayoutParams();
            blp.rightMargin = Ui.dp(c, 10);
            z.addView(bild, blp);
        } else {
            z.addView(new android.view.View(c), new LinearLayout.LayoutParams(Ui.dp(c, 50), Ui.dp(c, 40)));
        }
        LinearLayout text = Ui.spalte(c);
        text.addView(Ui.text(c, u.name, 15, R.color.text, true));
        String art = Daten.KRAFT.equals(u.art) ? "" : " · " + Katalog.artName(u.art).replaceAll(" \\(.*\\)", "");
        text.addView(Ui.text(c, u.gruppe + art + (u.eigen ? " · eigene" : ""), 12.5f, R.color.text_secondary, false));
        z.addView(text, Ui.gewicht(1));
        TextView info = Ui.text(c, "ⓘ", 19, R.color.text_secondary, false);
        info.setGravity(android.view.Gravity.CENTER);
        info.setBackgroundResource(R.drawable.bg_row);
        info.setOnClickListener(v -> Ausfuehrung.zeigen(a, u.id));
        z.addView(info, new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));
        z.setOnClickListener(v -> fertig.gewaehlt(u));
        z.setOnLongClickListener(v -> {
            Ausfuehrung.zeigen(a, u.id);
            return true;
        });
        liste.addView(z, Ui.breit());
    }

    /** Eigene Übung anlegen (u == null) oder ändern. */
    static void eigeneBearbeiten(MainActivity a, Daten.Uebung u, String vorschlag, Gewaehlt fertig) {
        Context c = a;
        final String[] gruppe = {u != null ? u.gruppe : "Sonstiges"};
        final String[] art = {u != null ? u.art : Daten.KRAFT};
        final String[] arten = {Daten.KRAFT, Daten.KOERPER, Daten.HALTEN, Daten.CARDIO};

        LinearLayout box = Ui.spalte(c);
        int p = Ui.dp(c, 20);
        box.setPadding(p, Ui.dp(c, 8), p, 0);
        box.addView(Ui.label(c, "Name"));
        EditText name = Ui.feld(c, "z. B. Bankdrücken an der Multipresse");
        name.setText(u != null ? u.name : vorschlag);
        box.addView(name, Ui.breit());
        box.addView(Ui.label(c, "Muskelgruppe"));
        TextView gruppeKnopf = Ui.knopf(c, gruppe[0], false, 0);
        box.addView(gruppeKnopf, Ui.breit());
        box.addView(Ui.label(c, "Was wird eingetragen?"));
        TextView artKnopf = Ui.knopf(c, Katalog.artName(art[0]), false, 0);
        box.addView(artKnopf, Ui.breit());
        // Bei Körpergewichts-Übungen: zählt das eigene Gewicht zum bewegten Gewicht?
        LinearLayout kgBox = Ui.spalte(c);
        kgBox.setPadding(0, Ui.dp(c, 12), 0, 0);
        android.widget.Switch kgSchalter = Ui.schalterZeile(kgBox, "Körpergewicht mitzählen",
                "Wie bei Klimmzügen und Dips: Dein Körpergewicht (+ Zusatzgewicht) zählt zum bewegten Gewicht.",
                u != null && u.kgAnteil > 0);
        kgBox.setVisibility(Daten.KOERPER.equals(art[0]) ? android.view.View.VISIBLE : android.view.View.GONE);
        box.addView(kgBox, Ui.breit());
        if (u != null && a.daten.wirdBenutzt(u.id)) {
            TextView h = Ui.hinweis(c, "Hinweis: Die Übung wird schon benutzt. Eine andere Art passt evtl. nicht zu den alten Sätzen.");
            h.setPadding(0, Ui.dp(c, 8), 0, 0);
            box.addView(h);
        }

        gruppeKnopf.setOnClickListener(v -> new AlertDialog.Builder(c)
                .setTitle("Muskelgruppe")
                .setItems(Katalog.GRUPPEN, (d, w) -> {
                    gruppe[0] = Katalog.GRUPPEN[w];
                    gruppeKnopf.setText(gruppe[0]);
                })
                .show());
        artKnopf.setOnClickListener(v -> {
            String[] namen = new String[arten.length];
            for (int i = 0; i < arten.length; i++) namen[i] = Katalog.artName(arten[i]);
            new AlertDialog.Builder(c)
                    .setTitle("Was wird eingetragen?")
                    .setItems(namen, (d, w) -> {
                        art[0] = arten[w];
                        artKnopf.setText(namen[w]);
                        kgBox.setVisibility(Daten.KOERPER.equals(art[0]) ? android.view.View.VISIBLE : android.view.View.GONE);
                    })
                    .show();
        });

        new AlertDialog.Builder(c)
                .setTitle(u == null ? "Eigene Übung" : "Übung ändern")
                .setView(box)
                .setPositiveButton("Speichern", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) {
                        a.toast("Bitte einen Namen eingeben.");
                        return;
                    }
                    Daten.Uebung ziel = u;
                    if (ziel == null) {
                        ziel = new Daten.Uebung("eigen_" + Daten.neueId(), n, gruppe[0], art[0], true);
                        a.daten.eigeneUebungen.add(ziel);
                    } else {
                        ziel.name = n;
                        ziel.gruppe = gruppe[0];
                        ziel.art = art[0];
                    }
                    ziel.kgAnteil = Daten.KOERPER.equals(art[0]) && kgSchalter.isChecked() ? 1 : 0;
                    a.daten.speichern();
                    if (fertig != null) fertig.gewaehlt(ziel);
                    else a.neuZeichnen();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }
}
