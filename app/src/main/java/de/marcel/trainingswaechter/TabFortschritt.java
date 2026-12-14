package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reiter „Fortschritt“: Wochenübersicht, Ausdauer, Übungen mit Rekorden, Körperwerte. */
final class TabFortschritt {

    private TabFortschritt() {}

    static void bauen(MainActivity a, LinearLayout root) {
        Context c = a;
        Ui.kopf(root, "Fortschritt", null);
        LinearLayout umschalter = Ui.zeile(c);
        String[] namen = {"Training", "Körper"};
        for (int i = 0; i < namen.length; i++) {
            final int nr = i;
            boolean aktiv = a.fortschrittArt == i;
            TextView chip = Ui.chip(c, namen[i], aktiv ? R.drawable.bg_chip_selected : R.drawable.bg_chip_neutral,
                    aktiv ? R.color.on_primary : R.color.text);
            chip.setPadding(Ui.dp(c, 18), Ui.dp(c, 9), Ui.dp(c, 18), Ui.dp(c, 9));
            chip.setOnClickListener(v -> {
                a.fortschrittArt = nr;
                a.neuZeichnen();
            });
            LinearLayout.LayoutParams lp = Ui.klein();
            lp.rightMargin = Ui.dp(c, 8);
            umschalter.addView(chip, lp);
        }
        LinearLayout.LayoutParams ulp = Ui.breit();
        ulp.bottomMargin = Ui.dp(c, 12);
        root.addView(umschalter, ulp);

        if (a.fortschrittArt == 1) koerper(a, root);
        else training(a, root);
    }

    // ------------------------------------------------------------------ Training

    private static void training(MainActivity a, LinearLayout root) {
        Context c = a;
        Daten d = a.daten;

        // Trainings pro Woche (letzte 12 Wochen)
        LocalDate montag = Statistik.wochenStart(LocalDate.now());
        double[] proWoche = new double[12];
        double[] volWoche = new double[12];
        double[] kmWoche = new double[12];
        String[] beschr = new String[12];
        for (int i = 0; i < 12; i++) {
            LocalDate w = montag.minusWeeks(11 - i);
            beschr[i] = i % 2 == 1 ? String.valueOf(w.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)) : null;
        }
        for (Daten.Training t : d.trainings) {
            long wochen = (montag.toEpochDay() - Statistik.wochenStart(t.tag()).toEpochDay()) / 7;
            if (wochen < 0 || wochen > 11) continue;
            int i = 11 - (int) wochen;
            proWoche[i]++;
            volWoche[i] += Statistik.volumen(d, t);
            kmWoche[i] += t.km;
        }
        LinearLayout wk = Ui.karte(root);
        Ui.kartenTitel(wk, "Trainings pro Woche");
        BalkenView bv = new BalkenView(c);
        bv.setDaten(proWoche, beschr, true);
        wk.addView(bv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 130)));
        TextView kw = Ui.hinweis(c, "Zahlen unten = Kalenderwoche. Der dunkle Balken ist diese Woche.");
        kw.setPadding(0, Ui.dp(c, 8), 0, 0);
        wk.addView(kw);

        double volSumme = 0;
        for (double v : volWoche) volSumme += v;
        if (volSumme > 0) {
            LinearLayout vk = Ui.karte(root);
            Ui.kartenTitel(vk, "Bewegtes Gewicht pro Woche");
            BalkenView vv = new BalkenView(c);
            vv.setDaten(volWoche, beschr, false);
            vk.addView(vv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 110)));
            TextView h = Ui.hinweis(c, "Diese Woche: " + Fmt.tonnen(volWoche[11]) + " · Vorwoche: " + Fmt.tonnen(volWoche[10]));
            h.setPadding(0, Ui.dp(c, 8), 0, 0);
            vk.addView(h);
        }

        // Ausdauer (Uhr + Cardio)
        double kmSumme = 0;
        for (double v : kmWoche) kmSumme += v;
        if (kmSumme > 0) {
            LinearLayout ak = Ui.karte(root);
            Ui.kartenTitel(ak, "Ausdauer – Kilometer pro Woche");
            BalkenView kv = new BalkenView(c);
            kv.setDaten(kmWoche, beschr, true);
            ak.addView(kv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 110)));
            // Summen der letzten 30 Tage nach Art
            Map<String, double[]> nachTyp = new LinkedHashMap<>();
            LocalDate grenze = LocalDate.now().minusDays(30);
            for (Daten.Training t : d.trainings) {
                if (!t.vonUhr() || t.tag().isBefore(grenze)) continue;
                double[] s = nachTyp.get(t.typ);
                if (s == null) {
                    s = new double[3];
                    nachTyp.put(t.typ, s);
                }
                s[0]++;
                s[1] += t.km;
                s[2] += t.dauerMs();
            }
            if (!nachTyp.isEmpty()) {
                TextView l = Ui.label(c, "Letzte 30 Tage");
                ak.addView(l);
                for (Map.Entry<String, double[]> e : nachTyp.entrySet()) {
                    double[] s = e.getValue();
                    Ui.listenZeile(ak, null, e.getKey(), Fmt.anzahl((int) s[0], "Mal", "Mal") + " · " + Fmt.dauer((long) s[2]),
                            R.color.text_secondary, s[1] > 0 ? Fmt.km(s[1]) : "", R.color.text);
                }
            }
        }

        // Übungen mit Bestwerten
        List<String> ids = new ArrayList<>();
        for (Daten.Training t : d.trainings) {
            for (Daten.Eintrag e : t.eintraege) if (!ids.contains(e.uebungId) && e.fertigeSaetze() > 0) ids.add(e.uebungId);
        }
        LinearLayout uk = Ui.karte(root);
        Ui.kartenTitel(uk, "Übungen & Rekorde");
        if (ids.isEmpty()) {
            uk.addView(Ui.hinweis(c, "Sobald du Trainings gespeichert hast, siehst du hier jede Übung mit "
                    + "Bestwerten und Fortschrittsdiagramm."));
        }
        for (String id : ids) {
            Daten.Uebung u = d.uebung(id);
            Statistik.Best b = Statistik.best(d, id, null);
            String wert;
            switch (u.art) {
                case Daten.KOERPER: wert = b.maxWdh + " Wdh."; break;
                case Daten.HALTEN: wert = b.maxSek + " s"; break;
                case Daten.CARDIO: wert = b.maxKm > 0 ? Fmt.km(b.maxKm) : Fmt.zahl(b.maxMin) + " min"; break;
                default: wert = Fmt.kg(b.maxKg);
            }
            String unter = Fmt.anzahl(b.anzahl, "Training", "Trainings")
                    + (b.zuletzt != null ? " · zuletzt " + Fmt.wannTag(b.zuletzt) : "");
            if (Daten.KRAFT.equals(u.art) && b.einerMax > 0) unter = "1RM ≈ " + Fmt.kg(Math.round(b.einerMax * 2) / 2.0) + " · " + unter;
            LinearLayout z = Ui.listenZeile(uk, null, u.name, unter, R.color.text_secondary, wert, R.color.text);
            z.setBackgroundResource(R.drawable.bg_row);
            z.setOnClickListener(v -> a.oeffne(MainActivity.SEITE_UEBUNG, u.id));
        }
    }

    // ------------------------------------------------------------------ Übung im Detail

    static void uebungDetail(MainActivity a, LinearLayout root, String id) {
        Context c = a;
        Daten d = a.daten;
        Daten.Uebung u = d.uebung(id);
        TabVerlauf.zurueckZeile(a, root, "Zurück");
        Ui.kopf(root, u.name, u.gruppe + " · " + Katalog.artName(u.art));

        // Ausführung: Bild im Wechsel + Tipps/Video
        LinearLayout ak = Ui.karte(root);
        android.widget.FrameLayout anim = Ausfuehrung.animation(c, id, 190);
        if (anim != null) {
            ak.addView(anim, Ui.breit());
            String variante = Ausfuehrung.bildHinweis(id);
            TextView nachweis = Ui.text(c, (variante != null ? variante + "\n" : "") + Ausfuehrung.BILDNACHWEIS,
                    11, R.color.text_secondary, false);
            nachweis.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 8));
            ak.addView(nachweis);
        }
        TextView sogehts = Ui.knopf(c, "So geht's – Tipps & Video", anim == null, 0);
        sogehts.setOnClickListener(v -> Ausfuehrung.zeigen(a, id));
        ak.addView(sogehts, Ui.breit());

        Statistik.Best b = Statistik.best(d, id, null);
        if (b.anzahl == 0) {
            LinearLayout k = Ui.karte(root);
            k.addView(Ui.hinweis(c, "Diese Übung hast du noch in keinem gespeicherten Training gemacht."));
            return;
        }

        // Rekorde
        LinearLayout rk = Ui.karte(root);
        Ui.kartenTitel(rk, "🏆 Bestwerte");
        LinearLayout r1 = Ui.zeile(c);
        switch (u.art) {
            case Daten.KOERPER:
                r1.addView(TabStart.kachel(c, String.valueOf(b.maxWdh), "meiste Wdh."), Ui.gewicht(1));
                r1.addView(TabStart.kachel(c, b.maxKg > 0 ? "+" + Fmt.kg(b.maxKg) : "–", "Zusatzgewicht"), Ui.gewicht(1));
                break;
            case Daten.HALTEN:
                r1.addView(TabStart.kachel(c, b.maxSek + " s", "längstes Halten"), Ui.gewicht(1));
                r1.addView(TabStart.kachel(c, b.maxKg > 0 ? "+" + Fmt.kg(b.maxKg) : "–", "Zusatzgewicht"), Ui.gewicht(1));
                break;
            case Daten.CARDIO:
                r1.addView(TabStart.kachel(c, b.maxKm > 0 ? Fmt.km(b.maxKm) : "–", "weiteste Strecke"), Ui.gewicht(1));
                r1.addView(TabStart.kachel(c, b.maxMin > 0 ? Fmt.zahl(b.maxMin) + " min" : "–", "längste Dauer"), Ui.gewicht(1));
                break;
            default:
                r1.addView(TabStart.kachel(c, Fmt.kg(b.maxKg), "schwerstes (× " + b.wdhBeiMaxKg + ")"), Ui.gewicht(1));
                r1.addView(TabStart.kachel(c, Fmt.kg(Math.round(b.einerMax * 2) / 2.0), "geschätztes 1RM"), Ui.gewicht(1));
        }
        rk.addView(r1, Ui.breit());
        if (Daten.KRAFT.equals(u.art) || Daten.KOERPER.equals(u.art)) {
            LinearLayout r2 = Ui.zeile(c);
            r2.setPadding(0, Ui.dp(c, 14), 0, 0);
            r2.addView(TabStart.kachel(c, Fmt.tonnen(b.maxSatzVolumen), "bester Satz (kg × Wdh.)"), Ui.gewicht(1));
            r2.addView(TabStart.kachel(c, Fmt.tonnen(b.maxTrainingsVolumen), "bestes Training"), Ui.gewicht(1));
            rk.addView(r2, Ui.breit());
        }

        // Diagramm
        int[] mess = Statistik.messungen(u.art);
        boolean gueltig = false;
        for (int m : mess) if (m == a.uebungMessung) gueltig = true;
        if (!gueltig) a.uebungMessung = mess[0];
        LinearLayout dk = Ui.karte(root);
        Ui.kartenTitel(dk, "Verlauf");
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.zeile(c);
        for (int m : mess) {
            final int mm = m;
            boolean aktiv = m == a.uebungMessung;
            TextView chip = Ui.chip(c, Statistik.messName(m), aktiv ? R.drawable.bg_chip_selected : R.drawable.bg_chip_neutral,
                    aktiv ? R.color.on_primary : R.color.text);
            chip.setOnClickListener(v -> {
                a.uebungMessung = mm;
                a.neuZeichnen();
            });
            LinearLayout.LayoutParams lp = Ui.klein();
            lp.rightMargin = Ui.dp(c, 6);
            chips.addView(chip, lp);
        }
        hs.addView(chips);
        dk.addView(hs, Ui.breit());
        List<Statistik.Punkt> punkte = Statistik.verlauf(d, id, a.uebungMessung);
        String einheit;
        switch (a.uebungMessung) {
            case Statistik.M_MAX_WDH: einheit = "Wdh."; break;
            case Statistik.M_MAX_SEK: einheit = "s"; break;
            case Statistik.M_KM: einheit = "km"; break;
            case Statistik.M_MIN: einheit = "min"; break;
            default: einheit = "kg";
        }
        if (punkte.size() < 2) {
            TextView h = Ui.hinweis(c, "Ab zwei Trainings mit dieser Übung erscheint hier dein Fortschritt als Kurve.");
            h.setPadding(0, Ui.dp(c, 12), 0, 0);
            dk.addView(h);
        } else {
            LinienView lv = new LinienView(c);
            lv.setDaten(punkte, einheit);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 190));
            lp.topMargin = Ui.dp(c, 10);
            dk.addView(lv, lp);
            double erster = punkte.get(0).wert, letzter = punkte.get(punkte.size() - 1).wert;
            if (erster > 0) {
                double proz = (letzter - erster) / erster * 100;
                TextView t = Ui.text(c, (proz >= 0 ? "▲ +" : "▼ ") + Fmt.zahl(Math.round(proz * 10) / 10.0) + " % seit "
                        + Fmt.datum(punkte.get(0).tag), 13.5f, proz >= 0 ? R.color.ok : R.color.danger, true);
                t.setPadding(0, Ui.dp(c, 8), 0, 0);
                dk.addView(t);
            }
        }

        // Letzte Trainings mit dieser Übung
        LinearLayout lk = Ui.karte(root);
        Ui.kartenTitel(lk, "Letzte Trainings");
        int n = 0;
        for (Daten.Training t : d.trainings) {
            for (Daten.Eintrag e : t.eintraege) {
                if (!e.uebungId.equals(id) || e.fertigeSaetze() == 0) continue;
                LinearLayout z = Ui.listenZeile(lk, null, Fmt.datumWoche(t.tag()), Statistik.kurz(e, u.art),
                        R.color.text_secondary, null, 0);
                z.setBackgroundResource(R.drawable.bg_row);
                z.setOnClickListener(v -> a.oeffne(MainActivity.SEITE_TRAINING, t.id));
                n++;
                break;
            }
            if (n >= 15) break;
        }
    }

    // ------------------------------------------------------------------ Körperwerte

    private static final String[] K_NAMEN = {"Gewicht", "Körperfett", "Brust", "Taille", "Hüfte", "Oberarm", "Oberschenkel"};
    private static final String[] K_EINHEIT = {"kg", "%", "cm", "cm", "cm", "cm", "cm"};

    private static Double kWert(Daten.Koerperwert k, int i) {
        switch (i) {
            case 0: return k.gewicht;
            case 1: return k.kfa;
            case 2: return k.brust;
            case 3: return k.taille;
            case 4: return k.huefte;
            case 5: return k.arm;
            default: return k.bein;
        }
    }

    private static void kSetzen(Daten.Koerperwert k, int i, Double v) {
        switch (i) {
            case 0: k.gewicht = v; break;
            case 1: k.kfa = v; break;
            case 2: k.brust = v; break;
            case 3: k.taille = v; break;
            case 4: k.huefte = v; break;
            case 5: k.arm = v; break;
            default: k.bein = v;
        }
    }

    private static void koerper(MainActivity a, LinearLayout root) {
        Context c = a;
        Daten d = a.daten;

        TextView neu = Ui.knopf(c, "Werte eintragen", true, R.drawable.ic_plus);
        neu.setOnClickListener(v -> koerperBearbeiten(a, null));
        LinearLayout.LayoutParams nlp = Ui.breit();
        nlp.bottomMargin = Ui.dp(c, 12);
        root.addView(neu, nlp);

        if (d.koerper.isEmpty()) {
            LinearLayout k = Ui.karte(root);
            k.addView(Ui.text(c, "Noch keine Körperwerte", 16, R.color.text, true));
            TextView h = Ui.hinweis(c, "Trag z. B. einmal pro Woche morgens dein Gewicht ein – optional auch "
                    + "Körperfett und Maße. Hier siehst du dann den Verlauf.");
            h.setPadding(0, Ui.dp(c, 4), 0, 0);
            k.addView(h);
            return;
        }

        // Aktuelle Werte (jeweils der neueste Eintrag mit diesem Wert)
        LinearLayout ak = Ui.karte(root);
        Ui.kartenTitel(ak, "Aktuell");
        LinearLayout reihe = null;
        int inReihe = 0;
        for (int i = 0; i < K_NAMEN.length; i++) {
            Daten.Koerperwert neuester = null, vorher = null;
            for (Daten.Koerperwert k : d.koerper) {
                if (kWert(k, i) == null) continue;
                if (neuester == null) neuester = k;
                else if (vorher == null) vorher = k;
            }
            if (neuester == null) continue;
            if (reihe == null || inReihe == 3) {
                reihe = Ui.zeile(c);
                reihe.setPadding(0, inReihe == 3 ? Ui.dp(c, 12) : 0, 0, 0);
                ak.addView(reihe, Ui.breit());
                inReihe = 0;
            }
            String label = K_NAMEN[i];
            if (vorher != null) {
                double diff = kWert(neuester, i) - kWert(vorher, i);
                if (Math.abs(diff) >= 0.05) label += " (" + (diff > 0 ? "+" : "−") + Fmt.zahl(Math.abs(Math.round(diff * 10) / 10.0)) + ")";
            }
            reihe.addView(TabStart.kachel(c, Fmt.zahl(kWert(neuester, i)) + " " + K_EINHEIT[i], label), Ui.gewicht(1));
            inReihe++;
        }
        if (reihe != null) while (inReihe < 3) {
            reihe.addView(new android.view.View(c), Ui.gewicht(1));
            inReihe++;
        }

        // Diagramm
        LinearLayout dk = Ui.karte(root);
        Ui.kartenTitel(dk, "Verlauf");
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.zeile(c);
        for (int i = 0; i < K_NAMEN.length; i++) {
            boolean vorhanden = false;
            for (Daten.Koerperwert k : d.koerper) if (kWert(k, i) != null) vorhanden = true;
            if (!vorhanden) continue;
            final int nr = i;
            boolean aktiv = a.koerperMessung == i;
            TextView chip = Ui.chip(c, K_NAMEN[i], aktiv ? R.drawable.bg_chip_selected : R.drawable.bg_chip_neutral,
                    aktiv ? R.color.on_primary : R.color.text);
            chip.setOnClickListener(v -> {
                a.koerperMessung = nr;
                a.neuZeichnen();
            });
            LinearLayout.LayoutParams lp = Ui.klein();
            lp.rightMargin = Ui.dp(c, 6);
            chips.addView(chip, lp);
        }
        hs.addView(chips);
        dk.addView(hs, Ui.breit());
        List<Statistik.Punkt> punkte = new ArrayList<>();
        for (int i = d.koerper.size() - 1; i >= 0; i--) {
            Double w = kWert(d.koerper.get(i), a.koerperMessung);
            if (w != null) punkte.add(new Statistik.Punkt(d.koerper.get(i).datum, w));
        }
        if (punkte.size() >= 2) {
            LinienView lv = new LinienView(c);
            lv.setDaten(punkte, K_EINHEIT[a.koerperMessung]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 190));
            lp.topMargin = Ui.dp(c, 10);
            dk.addView(lv, lp);
        } else {
            TextView h = Ui.hinweis(c, "Ab zwei Einträgen erscheint hier die Kurve.");
            h.setPadding(0, Ui.dp(c, 12), 0, 0);
            dk.addView(h);
        }

        // Liste
        LinearLayout lk = Ui.karte(root);
        Ui.kartenTitel(lk, "Einträge");
        for (Daten.Koerperwert k : d.koerper) {
            List<String> teile = new ArrayList<>();
            for (int i = 1; i < K_NAMEN.length; i++) {
                Double w = kWert(k, i);
                if (w != null) teile.add(K_NAMEN[i] + " " + Fmt.zahl(w) + " " + K_EINHEIT[i]);
            }
            LinearLayout z = Ui.listenZeile(lk, null, Fmt.datumWoche(k.datum) + " " + k.datum.getYear(),
                    String.join(" · ", teile), R.color.text_secondary,
                    k.gewicht != null ? Fmt.kg(k.gewicht) : "", R.color.text);
            z.setBackgroundResource(R.drawable.bg_row);
            z.setOnClickListener(v -> koerperBearbeiten(a, k));
        }
    }

    private static void koerperBearbeiten(MainActivity a, Daten.Koerperwert vorhanden) {
        Context c = a;
        Daten d = a.daten;
        final Daten.Koerperwert k = vorhanden != null ? vorhanden : new Daten.Koerperwert();
        final LocalDate[] datum = {k.datum};

        android.widget.ScrollView sv = new android.widget.ScrollView(c);
        LinearLayout box = Ui.spalte(c);
        int p = Ui.dp(c, 20);
        box.setPadding(p, Ui.dp(c, 8), p, Ui.dp(c, 8));
        sv.addView(box);
        TextView datumKnopf = Ui.knopf(c, Fmt.datum(datum[0]), false, R.drawable.ic_kalender);
        datumKnopf.setOnClickListener(v -> new DatePickerDialog(c, (dp, j, m, t) -> {
            datum[0] = LocalDate.of(j, m + 1, t);
            datumKnopf.setText(Fmt.datum(datum[0]));
        }, datum[0].getYear(), datum[0].getMonthValue() - 1, datum[0].getDayOfMonth()).show());
        box.addView(datumKnopf, Ui.breit());

        // Letzte Werte als Platzhalter
        final EditText[] felder = new EditText[K_NAMEN.length];
        for (int i = 0; i < K_NAMEN.length; i++) {
            box.addView(Ui.label(c, K_NAMEN[i] + " (" + K_EINHEIT[i] + ")" + (i == 0 ? "" : " – optional")));
            Double letzter = null;
            for (Daten.Koerperwert x : d.koerper) {
                if (x != k && kWert(x, i) != null) {
                    letzter = kWert(x, i);
                    break;
                }
            }
            EditText f = Ui.zahlenFeld(c, letzter != null ? "zuletzt " + Fmt.zahl(letzter) : "");
            Double w = kWert(k, i);
            if (w != null) f.setText(Fmt.feld(w));
            box.addView(f, Ui.breit());
            felder[i] = f;
        }

        AlertDialog.Builder b = new AlertDialog.Builder(c)
                .setTitle(vorhanden == null ? "Körperwerte eintragen" : "Körperwerte ändern")
                .setView(sv)
                .setPositiveButton("Speichern", (dlg, w) -> {
                    boolean etwas = false;
                    for (int i = 0; i < K_NAMEN.length; i++) {
                        Double v = Fmt.zahl(felder[i].getText().toString());
                        if (v != null && v <= 0) v = null;
                        kSetzen(k, i, v);
                        if (v != null) etwas = true;
                    }
                    if (!etwas) {
                        if (vorhanden != null) d.koerper.remove(k);
                        a.toast("Nichts eingetragen.");
                    } else {
                        k.datum = datum[0];
                        if (vorhanden == null) d.koerper.add(k);
                    }
                    d.sortieren();
                    d.speichern();
                    a.neuZeichnen();
                })
                .setNegativeButton("Abbrechen", null);
        if (vorhanden != null) {
            b.setNeutralButton("Löschen", (dlg, w) -> {
                d.koerper.remove(k);
                d.speichern();
                a.neuZeichnen();
            });
        }
        b.show();
    }
}
