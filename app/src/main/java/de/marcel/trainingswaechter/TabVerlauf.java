package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Reiter „Verlauf“: Kalender, Liste aller Trainings und die Detailseite eines Trainings. */
final class TabVerlauf {

    private TabVerlauf() {}

    static void bauen(MainActivity a, LinearLayout root) {
        Context c = a;
        Daten d = a.daten;
        Ui.kopf(root, "Verlauf", Fmt.anzahl(d.trainings.size(), "Training", "Trainings") + " gespeichert");

        YearMonth monat = a.verlaufMonat;
        // ---- Kalender
        LinearLayout k = Ui.karte(root);
        LinearLayout kopf = Ui.zeile(c);
        ImageView zurueck = Ui.symbolKnopf(c, R.drawable.ic_back, R.color.text, R.drawable.bg_row);
        zurueck.setOnClickListener(v -> {
            a.verlaufMonat = a.verlaufMonat.minusMonths(1);
            a.neuZeichnen();
        });
        kopf.addView(zurueck, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        TextView titel = Ui.text(c, Fmt.monat(monat), 16, R.color.text, true);
        titel.setGravity(Gravity.CENTER);
        kopf.addView(titel, Ui.gewicht(1));
        ImageView vor = Ui.symbolKnopf(c, R.drawable.ic_chevron, R.color.text, R.drawable.bg_row);
        vor.setOnClickListener(v -> {
            a.verlaufMonat = a.verlaufMonat.plusMonths(1);
            a.neuZeichnen();
        });
        kopf.addView(vor, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        k.addView(kopf, Ui.breit());

        LinearLayout wt = Ui.zeile(c);
        wt.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 4));
        for (String s : new String[]{"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"}) {
            TextView t = Ui.text(c, s, 11.5f, R.color.text_secondary, true);
            t.setGravity(Gravity.CENTER);
            wt.addView(t, Ui.gewicht(1));
        }
        k.addView(wt, Ui.breit());

        LocalDate erster = monat.atDay(1);
        int versatz = erster.getDayOfWeek().getValue() - 1;
        int tageImMonat = monat.lengthOfMonth();
        int zellen = (int) Math.ceil((versatz + tageImMonat) / 7.0) * 7;
        LinearLayout zeile = null;
        int imMonatApp = 0, imMonatUhr = 0;
        for (int i = 0; i < zellen; i++) {
            if (i % 7 == 0) {
                zeile = Ui.zeile(c);
                k.addView(zeile, Ui.breit());
            }
            int tagNr = i - versatz + 1;
            LinearLayout zelle = Ui.spalte(c);
            zelle.setGravity(Gravity.CENTER);
            zelle.setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 3));
            if (tagNr >= 1 && tagNr <= tageImMonat) {
                LocalDate tag = monat.atDay(tagNr);
                boolean app = false, uhr = false;
                for (Daten.Training t : d.trainings) {
                    if (!t.tag().equals(tag)) continue;
                    if (t.vonUhr()) uhr = true;
                    else app = true;
                }
                if (app) imMonatApp++;
                if (uhr) imMonatUhr++;
                TextView z = Ui.text(c, String.valueOf(tagNr), 13.5f, app ? R.color.on_primary : R.color.text, app);
                z.setGravity(Gravity.CENTER);
                if (app) z.setBackgroundResource(R.drawable.bg_tag_aktiv);
                else if (uhr) z.setBackgroundResource(R.drawable.bg_tag_uhr);
                else if (tag.equals(LocalDate.now())) z.setBackgroundResource(R.drawable.bg_tag_heute);
                zelle.addView(z, new LinearLayout.LayoutParams(Ui.dp(c, 34), Ui.dp(c, 34)));
            } else {
                zelle.addView(new android.view.View(c), new LinearLayout.LayoutParams(Ui.dp(c, 34), Ui.dp(c, 34)));
            }
            zeile.addView(zelle, Ui.gewicht(1));
        }
        LinearLayout legende = Ui.zeile(c);
        legende.setPadding(Ui.dp(c, 4), Ui.dp(c, 12), 0, 0);
        legende.addView(legendenPunkt(c, R.drawable.bg_tag_aktiv));
        legende.addView(Ui.text(c, "  Gym (" + imMonatApp + ")      ", 12.5f, R.color.text_secondary, false));
        legende.addView(legendenPunkt(c, R.drawable.bg_tag_uhr));
        legende.addView(Ui.text(c, "  von der Uhr (" + imMonatUhr + ")", 12.5f, R.color.text_secondary, false));
        k.addView(legende, Ui.breit());

        // ---- Liste des Monats
        List<Daten.Training> imMonat = new ArrayList<>();
        for (Daten.Training t : d.trainings) if (YearMonth.from(t.tag()).equals(monat)) imMonat.add(t);
        if (imMonat.isEmpty()) {
            LinearLayout leer = Ui.karte(root);
            leer.addView(Ui.hinweis(c, d.trainings.isEmpty()
                    ? "Hier erscheinen deine Trainings, sobald du das erste beendet hast. "
                    + "Läufe und Radtouren deiner Uhr kommen automatisch dazu, wenn du sie unter „Mehr“ verbindest."
                    : "In diesem Monat keine Trainings."));
        } else {
            LinearLayout liste = Ui.karte(root);
            Ui.kartenTitel(liste, Fmt.monat(monat));
            for (Daten.Training t : imMonat) trainingsZeile(a, liste, t);
        }
    }

    private static android.view.View legendenPunkt(Context c, int bg) {
        android.view.View v = new android.view.View(c);
        v.setBackgroundResource(bg);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 12), Ui.dp(c, 12)));
        return v;
    }

    /** Eine Listenzeile für ein Training (wird auch auf der Startseite benutzt). */
    static void trainingsZeile(MainActivity a, LinearLayout karte, Daten.Training t) {
        Context c = a;
        Daten d = a.daten;
        ImageView icon = new ImageView(c);
        icon.setImageResource(t.vonUhr() ? R.drawable.ic_uhr : R.drawable.ic_hantel);
        icon.setImageTintList(ColorStateList.valueOf(c.getColor(R.color.primary)));
        icon.setBackgroundResource(R.drawable.bg_nav_pill);
        int p = Ui.dp(c, 9);
        icon.setPadding(p, p, p, p);
        icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 42), Ui.dp(c, 42)));

        List<String> unter = new ArrayList<>();
        unter.add(Fmt.datumWoche(t.tag()));
        unter.add(Fmt.dauer(t.dauerMs()));
        String wert;
        if (t.vonUhr()) {
            if (t.km > 0) unter.add(Fmt.km(t.km));
            wert = t.kcal > 0 ? t.kcal + " kcal" : "";
        } else {
            unter.add(Fmt.anzahl(t.fertigeSaetze(), "Satz", "Sätze"));
            double vol = Statistik.volumen(d, t);
            wert = vol > 0 ? Fmt.tonnen(vol) : "";
        }
        if (t.pulsAvg > 0) unter.add("♥ " + t.pulsAvg);
        LinearLayout z = Ui.listenZeile(karte, icon, t.name.isEmpty() ? "Training" : t.name,
                String.join(" · ", unter), R.color.text_secondary, wert, R.color.text);
        z.setBackgroundResource(R.drawable.bg_row);
        z.setOnClickListener(v -> a.oeffne(MainActivity.SEITE_TRAINING, t.id));
    }

    // ------------------------------------------------------------------ Detailseite

    static void detail(MainActivity a, LinearLayout root, String id) {
        Context c = a;
        Daten d = a.daten;
        Daten.Training t = d.training(id);
        if (t == null) {
            a.zurueck();
            return;
        }
        zurueckZeile(a, root, "Verlauf");
        Ui.kopf(root, t.name.isEmpty() ? "Training" : t.name,
                Fmt.datumLang(t.tag()) + " · " + Fmt.uhrzeit(t.start) + "–" + Fmt.uhrzeit(t.ende));

        // Kennzahlen
        LinearLayout k = Ui.karte(root);
        LinearLayout reihe1 = Ui.zeile(c);
        reihe1.addView(TabStart.kachel(c, Fmt.dauer(t.dauerMs()), "Dauer"), Ui.gewicht(1));
        if (t.vonUhr()) {
            reihe1.addView(TabStart.kachel(c, t.km > 0 ? Fmt.km(t.km) : "–", "Strecke"), Ui.gewicht(1));
            if (t.km > 0 && t.dauerMs() > 0) {
                double minProKm = t.dauerMs() / 60000.0 / t.km;
                double kmh = t.km / (t.dauerMs() / 3600000.0);
                boolean rad = t.typ.contains("Rad") || t.typ.contains("Ergometer");
                reihe1.addView(TabStart.kachel(c, rad ? Fmt.zahl(Math.round(kmh * 10) / 10.0) + " km/h"
                        : Fmt.uhr(Math.round(minProKm * 60)) + " /km", rad ? "Schnitt" : "Tempo"), Ui.gewicht(1));
            }
        } else {
            reihe1.addView(TabStart.kachel(c, String.valueOf(t.fertigeSaetze()), "Sätze"), Ui.gewicht(1));
            reihe1.addView(TabStart.kachel(c, Fmt.tonnen(Statistik.volumen(d, t)), "bewegt"), Ui.gewicht(1));
        }
        k.addView(reihe1, Ui.breit());
        if (t.pulsAvg > 0 || t.kcal > 0) {
            LinearLayout reihe2 = Ui.zeile(c);
            reihe2.setPadding(0, Ui.dp(c, 14), 0, 0);
            reihe2.addView(TabStart.kachel(c, t.pulsAvg > 0 ? t.pulsAvg + " bpm" : "–", "Ø Puls"), Ui.gewicht(1));
            reihe2.addView(TabStart.kachel(c, t.pulsMax > 0 ? t.pulsMax + " bpm" : "–", "Max. Puls"), Ui.gewicht(1));
            reihe2.addView(TabStart.kachel(c, t.kcal > 0 ? t.kcal + " kcal" : "–", "Kalorien"), Ui.gewicht(1));
            k.addView(reihe2, Ui.breit());
        }
        if (t.vonUhr()) {
            TextView h = Ui.hinweis(c, "Von der Uhr übernommen (Health Connect).");
            h.setPadding(0, Ui.dp(c, 12), 0, 0);
            k.addView(h);
        }

        // Übungen
        List<String> rekordUebungen = new ArrayList<>();
        for (Daten.Eintrag e : t.eintraege) {
            Daten.Uebung u = d.uebung(e.uebungId);
            LinearLayout ek = Ui.karte(root);
            LinearLayout kz = Ui.zeile(c);
            TextView n = Ui.text(c, u.name, 16, R.color.primary, true);
            kz.addView(n, Ui.gewicht(1));
            TextView mehr = Ui.text(c, "Fortschritt ›", 13, R.color.text_secondary, true);
            kz.addView(mehr);
            kz.setOnClickListener(v -> a.oeffne(MainActivity.SEITE_UEBUNG, u.id));
            ek.addView(kz, Ui.breit());
            if (!e.notiz.isEmpty()) ek.addView(Ui.text(c, "📝 " + e.notiz, 13, R.color.text, false));
            int nr = 0;
            for (Daten.Satz s : e.saetze) {
                if (!s.aufwaermen) nr++;
                LinearLayout sz = Ui.zeile(c);
                sz.setPadding(0, Ui.dp(c, 6), 0, 0);
                TextView nt = Ui.text(c, s.aufwaermen ? "A" : String.valueOf(nr), 13.5f,
                        s.aufwaermen ? R.color.warn : R.color.text_secondary, true);
                sz.addView(nt, new LinearLayout.LayoutParams(Ui.dp(c, 28), -2));
                TextView st = Ui.text(c, s.text(u.art) + (s.griff != null ? "  · " + s.griff : ""), 15, R.color.text, false);
                st.setFontFeatureSettings("tnum");
                sz.addView(st, Ui.gewicht(1));
                if (Daten.KRAFT.equals(u.art) && s.kg != null && s.wdh != null && s.wdh > 1 && !s.aufwaermen) {
                    sz.addView(Ui.text(c, "1RM ≈ " + Fmt.kg(Math.round(Statistik.einerMax(s.kg, s.wdh) * 2) / 2.0),
                            12, R.color.text_secondary, false));
                }
                ek.addView(sz, Ui.breit());
            }
        }

        if (!t.notiz.isEmpty()) {
            LinearLayout nk = Ui.karte(root);
            Ui.kartenTitel(nk, "Notiz");
            nk.addView(Ui.text(c, t.notiz, 14.5f, R.color.text, false));
        }

        // Aktionen
        if (!t.vonUhr()) {
            TextView nochmal = Ui.knopf(c, "Dieses Training nochmal machen", true, R.drawable.ic_hantel);
            nochmal.setOnClickListener(v -> a.wiederholen(t));
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.bottomMargin = Ui.dp(c, 10);
            root.addView(nochmal, lp);
            TextView bearbeiten = Ui.knopf(c, "Bearbeiten", false, R.drawable.ic_stift);
            bearbeiten.setOnClickListener(v -> TrainingAnsicht.bearbeitungStarten(a, t));
            LinearLayout.LayoutParams lp2 = Ui.breit();
            lp2.bottomMargin = Ui.dp(c, 10);
            root.addView(bearbeiten, lp2);
        }
        TextView loeschen = Ui.text(c, "Training löschen", 14, R.color.danger, true);
        loeschen.setGravity(Gravity.CENTER);
        loeschen.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 8));
        loeschen.setOnClickListener(v -> new AlertDialog.Builder(c)
                .setTitle("Training löschen?")
                .setMessage(t.vonUhr()
                        ? "Der Eintrag verschwindet aus der App. In Samsung Health bleibt die Aktivität erhalten "
                        + "und wird beim nächsten Abgleich nicht erneut übernommen."
                        : "Das lässt sich nicht rückgängig machen.")
                .setPositiveButton("Löschen", (dlg, w) -> {
                    if (t.vonUhr()) {
                        // Merken, damit der Abgleich die Aktivität nicht wieder anlegt
                        t.eintraege.clear();
                        t.quelle = "geloescht";
                    }
                    d.trainings.remove(t);
                    if (t.quelle.equals("geloescht")) gestrichen(a, t.hcId);
                    d.speichern();
                    a.zurueck();
                })
                .setNegativeButton("Abbrechen", null)
                .show());
        root.addView(loeschen, Ui.breit());
    }

    /** Gelöschte Uhr-Aktivitäten merken (in den Einstellungen), damit sie nicht wiederkommen. */
    static void gestrichen(MainActivity a, String hcId) {
        if (hcId == null || hcId.isEmpty()) return;
        java.util.Set<String> s = new java.util.HashSet<>(a.prefs.getStringSet("uhrGestrichen", new java.util.HashSet<>()));
        s.add(hcId);
        a.prefs.edit().putStringSet("uhrGestrichen", s).apply();
    }

    static void zurueckZeile(MainActivity a, LinearLayout root, String wohin) {
        Context c = a;
        TextView z = Ui.text(c, "‹ " + wohin, 14.5f, R.color.primary, true);
        z.setPadding(Ui.dp(c, 4), Ui.dp(c, 14), Ui.dp(c, 16), 0);
        z.setOnClickListener(v -> a.zurueck());
        root.addView(z, Ui.klein());
    }
}
