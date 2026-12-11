package de.marcel.trainingswaechter;

import android.content.Context;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Reiter „Training“, wenn gerade kein Training läuft: nächster Plan-Tag, Woche, zuletzt. */
final class TabStart {

    private TabStart() {}

    static void bauen(MainActivity a, LinearLayout root) {
        Context c = a;
        Daten d = a.daten;
        Ui.kopf(root, "Training", Fmt.datumLang(LocalDate.now()));

        // ---- Hauptkarte: nächster Tag aus dem aktiven Plan
        Daten.Plan plan = d.aktiverPlan();
        LinearLayout hero = Ui.spalte(c);
        hero.setBackgroundResource(R.drawable.bg_hero);
        int p = Ui.dp(c, 20);
        hero.setPadding(p, p, p, p);
        if (plan != null && plan.naechsterTag() != null) {
            final Daten.Plan pl = plan;
            final int nr = plan.naechster;
            Daten.PlanTag tag = plan.naechsterTag();
            hero.addView(heroText(c, "ALS NÄCHSTES · " + plan.name.toUpperCase(java.util.Locale.GERMANY), 12, true, 0.06f));
            TextView titel = heroText(c, tag.name.isEmpty() ? "Tag " + (nr + 1) : tag.name, 28, true, -0.01f);
            titel.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 6));
            hero.addView(titel);
            List<String> namen = new ArrayList<>();
            for (Daten.PlanUebung u : tag.uebungen) namen.add(d.uebung(u.uebungId).name);
            TextView liste = heroText(c, namen.isEmpty() ? "Noch keine Übungen in diesem Tag" : String.join(" · ", namen), 14, false, 0);
            liste.setAlpha(0.92f);
            liste.setLineSpacing(Ui.dp(c, 2), 1f);
            hero.addView(liste);
            TextView start = startKnopf(c, "Training starten");
            start.setOnClickListener(v -> a.planTagStarten(pl, nr));
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.topMargin = Ui.dp(c, 16);
            hero.addView(start, lp);
        } else {
            hero.addView(heroText(c, "Bereit fürs Gym?", 26, true, -0.01f));
            TextView h = heroText(c, "Leg im Reiter „Pläne“ einen Trainingsplan an – oder starte einfach frei "
                    + "und füge die Übungen unterwegs hinzu.", 14, false, 0);
            h.setPadding(0, Ui.dp(c, 6), 0, 0);
            hero.addView(h);
            TextView start = startKnopf(c, "Freies Training starten");
            start.setOnClickListener(v -> a.freiesTraining());
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.topMargin = Ui.dp(c, 16);
            hero.addView(start, lp);
        }
        LinearLayout.LayoutParams hlp = Ui.breit();
        hlp.bottomMargin = Ui.dp(c, 12);
        root.addView(hero, hlp);

        // ---- Andere Tage des Plans + freies Training
        if (plan != null && !plan.tage.isEmpty()) {
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout reihe = Ui.zeile(c);
            for (int i = 0; i < plan.tage.size(); i++) {
                if (i == plan.naechster) continue;
                final int nr = i;
                final Daten.Plan pl = plan;
                String n = plan.tage.get(i).name.isEmpty() ? "Tag " + (i + 1) : plan.tage.get(i).name;
                TextView chip = Ui.chip(c, n + " starten", R.drawable.bg_chip_neutral, R.color.text);
                chip.setPadding(Ui.dp(c, 14), Ui.dp(c, 9), Ui.dp(c, 14), Ui.dp(c, 9));
                chip.setOnClickListener(v -> a.planTagStarten(pl, nr));
                LinearLayout.LayoutParams lp = Ui.klein();
                lp.rightMargin = Ui.dp(c, 8);
                reihe.addView(chip, lp);
            }
            TextView frei = Ui.chip(c, "+ Freies Training", R.drawable.bg_chip_neutral, R.color.primary);
            frei.setPadding(Ui.dp(c, 14), Ui.dp(c, 9), Ui.dp(c, 14), Ui.dp(c, 9));
            frei.setOnClickListener(v -> a.freiesTraining());
            reihe.addView(frei, Ui.klein());
            hs.addView(reihe);
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.bottomMargin = Ui.dp(c, 12);
            root.addView(hs, lp);
        }

        // ---- Diese Woche
        LocalDate montag = Statistik.wochenStart(LocalDate.now());
        int anzahl = 0;
        long dauer = 0;
        double vol = 0, km = 0;
        for (Daten.Training t : d.trainings) {
            if (t.tag().isBefore(montag)) continue;
            anzahl++;
            dauer += t.dauerMs();
            vol += Statistik.volumen(d, t);
            km += t.km;
        }
        LinearLayout woche = Ui.karte(root);
        Ui.kartenTitel(woche, "Diese Woche");
        LinearLayout kacheln = Ui.zeile(c);
        kacheln.addView(kachel(c, String.valueOf(anzahl), anzahl == 1 ? "Training" : "Trainings"), Ui.gewicht(1));
        kacheln.addView(kachel(c, Fmt.dauer(dauer), "Zeit"), Ui.gewicht(1));
        if (km > 0) kacheln.addView(kachel(c, Fmt.km(km), "Strecke"), Ui.gewicht(1));
        else kacheln.addView(kachel(c, Fmt.tonnen(vol), "bewegt"), Ui.gewicht(1));
        woche.addView(kacheln, Ui.breit());
        // Punkte für Mo–So
        LinearLayout tage = Ui.zeile(c);
        tage.setPadding(0, Ui.dp(c, 14), 0, 0);
        String[] kurz = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
        for (int i = 0; i < 7; i++) {
            LocalDate tag = montag.plusDays(i);
            boolean app = false, uhr = false;
            for (Daten.Training t : d.trainings) {
                if (!t.tag().equals(tag)) continue;
                if (t.vonUhr()) uhr = true;
                else app = true;
            }
            LinearLayout sp = Ui.spalte(c);
            sp.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView kreis = Ui.text(c, kurz[i], 12, app ? R.color.on_primary : R.color.text_secondary, true);
            kreis.setGravity(Gravity.CENTER);
            if (app) kreis.setBackgroundResource(R.drawable.bg_tag_aktiv);
            else if (uhr) kreis.setBackgroundResource(R.drawable.bg_tag_uhr);
            else if (tag.equals(LocalDate.now())) kreis.setBackgroundResource(R.drawable.bg_tag_heute);
            sp.addView(kreis, new LinearLayout.LayoutParams(Ui.dp(c, 34), Ui.dp(c, 34)));
            tage.addView(sp, Ui.gewicht(1));
        }
        woche.addView(tage, Ui.breit());

        // ---- Zuletzt
        if (!d.trainings.isEmpty()) {
            LinearLayout zk = Ui.karte(root);
            Ui.kartenTitel(zk, "Zuletzt");
            for (int i = 0; i < Math.min(4, d.trainings.size()); i++) {
                TabVerlauf.trainingsZeile(a, zk, d.trainings.get(i));
            }
            TextView alle = Ui.text(c, "Ganzer Verlauf ›", 14, R.color.primary, true);
            alle.setPadding(Ui.dp(c, 4), Ui.dp(c, 8), 0, 0);
            alle.setOnClickListener(v -> a.zeigeTab(MainActivity.TAB_VERLAUF));
            zk.addView(alle);
        }
    }

    private static TextView heroText(Context c, String s, float sp, boolean fett, float abstand) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(0xFFFFFFFF);
        if (fett) t.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        if (abstand != 0) t.setLetterSpacing(abstand);
        return t;
    }

    private static TextView startKnopf(Context c, String s) {
        TextView b = Ui.knopf(c, s, false, R.drawable.ic_hantel);
        b.setBackgroundResource(R.drawable.bg_hero_btn);
        b.setTextColor(c.getColor(R.color.hero_end));
        b.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(c.getColor(R.color.hero_end)));
        return b;
    }

    static LinearLayout kachel(Context c, String wert, String label) {
        LinearLayout k = Ui.spalte(c);
        TextView w = Ui.text(c, wert, 19, R.color.text, true);
        w.setFontFeatureSettings("tnum");
        w.setSingleLine(true);
        k.addView(w);
        k.addView(Ui.text(c, label, 12.5f, R.color.text_secondary, false));
        return k;
    }
}
