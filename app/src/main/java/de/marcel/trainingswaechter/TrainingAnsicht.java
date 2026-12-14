package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Das laufende Training (oder ein früheres Training im Bearbeiten-Modus):
 * Übungen mit ihren Sätzen, Abhaken, Pausen-Timer, Training beenden.
 *
 * Beim Tippen wird der Bildschirm NICHT neu aufgebaut (sonst ginge die Tastatur zu) –
 * die Werte landen direkt im Training und werden gespeichert.
 */
final class TrainingAnsicht {

    private final MainActivity a;
    private final Daten d;
    private final Daten.Training t;
    private final boolean bearbeiten;

    // Für die Anzeige, die jede Sekunde aufgefrischt wird
    private TextView laufzeit;
    private View pausenKarte;
    private TextView pausenZeit;
    private TextView pausenTitel;
    private LinearLayout pausenBalken;
    private View pausenFuellung;
    private boolean pauseSichtbar = false;

    /** Eingabefelder jedes Satzes (zum Übernehmen von Werten in die folgenden Sätze) */
    private static final class SatzFelder {
        EditText f1, f2;
    }

    private final Map<Daten.Satz, SatzFelder> felder = new IdentityHashMap<>();
    /** true, solange das Programm selbst Felder füllt (dann nichts weitergeben) */
    private boolean intern = false;
    /** true, solange beim Abhaken leere Felder mit dem Vorschlag gefüllt werden */
    private boolean vomProgramm = false;
    /** Sätze, deren Werte von Hand eingetippt wurden – die werden nie automatisch überschrieben */
    private static final Set<Daten.Satz> VON_HAND_1 = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<Daten.Satz> VON_HAND_2 = Collections.newSetFromMap(new WeakHashMap<>());

    TrainingAnsicht(MainActivity a, Daten.Training t, boolean bearbeiten) {
        this.a = a;
        this.d = a.daten;
        this.t = t;
        this.bearbeiten = bearbeiten;
        this.spaeterSpeichern = () -> this.d.speichern();
    }

    private void speichern() {
        if (!bearbeiten) {
            SPEICHER_TAKT.removeCallbacks(spaeterSpeichern);
            d.speichern();
        }
    }

    /** Beim Tippen nicht bei jedem Buchstaben auf den Speicher schreiben, sondern kurz danach. */
    private static final android.os.Handler SPEICHER_TAKT = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable spaeterSpeichern;

    private void speichernGleich() {
        if (bearbeiten) return;
        SPEICHER_TAKT.removeCallbacks(spaeterSpeichern);
        SPEICHER_TAKT.postDelayed(spaeterSpeichern, 600);
    }

    // ------------------------------------------------------------------ Aufbau

    void bauen(LinearLayout root) {
        Context c = a;
        // Kopf: Name (antippen zum Umbenennen) und Laufzeit
        LinearLayout kopf = Ui.zeile(c);
        kopf.setPadding(Ui.dp(c, 4), Ui.dp(c, 14), 0, Ui.dp(c, 10));
        LinearLayout links = Ui.spalte(c);
        if (bearbeiten) {
            TextView zurueck = Ui.text(c, "‹ Abbrechen", 14, R.color.primary, true);
            zurueck.setPadding(0, 0, 0, Ui.dp(c, 6));
            zurueck.setOnClickListener(v -> bearbeitungAbbrechen(a));
            links.addView(zurueck);
        }
        TextView name = Ui.text(c, t.name.isEmpty() ? "Training" : t.name, 26, R.color.text, true);
        name.setOnClickListener(v -> umbenennen());
        links.addView(name);
        laufzeit = Ui.text(c, "", 14, R.color.text_secondary, false);
        laufzeit.setFontFeatureSettings("tnum");
        links.addView(laufzeit);
        kopf.addView(links, Ui.gewicht(1));
        if (!bearbeiten) {
            TextView fertig = Ui.knopf(c, "Beenden", true, R.drawable.ic_check);
            fertig.setOnClickListener(v -> beendenFragen());
            kopf.addView(fertig, Ui.klein());
        }
        root.addView(kopf, Ui.breit());

        if (bearbeiten) zeitKarte(root);
        else pausenLeisteBauen();

        if (t.eintraege.isEmpty()) {
            LinearLayout leer = Ui.karte(root);
            leer.addView(Ui.text(c, "Noch keine Übung", 16, R.color.text, true));
            TextView h = Ui.hinweis(c, "Füge unten die erste Übung hinzu. Die App merkt sich deine Werte "
                    + "und schlägt sie beim nächsten Mal vor.");
            h.setPadding(0, Ui.dp(c, 4), 0, 0);
            leer.addView(h);
        }

        for (int i = 0; i < t.eintraege.size(); i++) eintragKarte(root, i);

        TextView neu = Ui.knopf(c, "Übung hinzufügen", false, R.drawable.ic_plus);
        neu.setOnClickListener(v -> UebungsWahl.zeigen(a, "Übung hinzufügen", u -> {
            Daten.Eintrag e = new Daten.Eintrag();
            e.uebungId = u.id;
            Daten.Eintrag letztes = Statistik.letztes(d, u.id, t);
            int n = letztes == null ? 3 : Math.max(1, letztes.fertigeSaetze());
            int auf = letztes == null ? 0 : letztes.aufwaermSaetze();
            if (Daten.CARDIO.equals(u.art)) {
                n = 1;
                auf = 0;
            }
            saetzeAnlegen(d, e, n, auf, null);
            if (letztes != null) e.pause = letztes.pause;
            t.eintraege.add(e);
            speichern();
            a.neuZeichnen();
            a.nachUntenScrollen();
        }));
        LinearLayout.LayoutParams lp = Ui.breit();
        lp.bottomMargin = Ui.dp(c, 12);
        root.addView(neu, lp);

        // Notiz zum Training
        LinearLayout nk = Ui.karte(root);
        Ui.kartenTitel(nk, "Notiz zum Training");
        EditText notiz = Ui.feld(c, "z. B. „Schulter etwas gezwickt“");
        notiz.setSingleLine(false);
        notiz.setMinLines(2);
        notiz.setText(t.notiz);
        notiz.addTextChangedListener(new Beobachter(s -> {
            t.notiz = s;
            speichernGleich();
        }));
        nk.addView(notiz, Ui.breit());

        if (bearbeiten) {
            TextView sp = Ui.knopf(c, "Änderungen speichern", true, R.drawable.ic_check);
            sp.setOnClickListener(v -> bearbeitungSpeichern());
            root.addView(sp, Ui.breit());
        } else {
            TextView fertig = Ui.knopf(c, "Training beenden", true, R.drawable.ic_check);
            fertig.setOnClickListener(v -> beendenFragen());
            root.addView(fertig, Ui.breit());
            TextView weg = Ui.text(c, "Training verwerfen", 14, R.color.danger, true);
            weg.setGravity(Gravity.CENTER);
            weg.setPadding(0, Ui.dp(c, 18), 0, Ui.dp(c, 8));
            weg.setOnClickListener(v -> verwerfenFragen());
            root.addView(weg, Ui.breit());
        }
        tick();
    }

    /** Wird jede Sekunde aufgerufen: Laufzeit und Pausen-Countdown auffrischen. */
    void tick() {
        if (laufzeit == null) return;
        if (bearbeiten) {
            laufzeit.setText(Fmt.datumLang(t.tag()) + " · " + Fmt.uhrzeit(t.start) + " · " + Fmt.dauer(t.dauerMs()));
            return;
        }
        laufzeit.setText("Läuft seit " + Fmt.uhr(t.dauerMs() / 1000) + " · "
                + Fmt.anzahl(t.fertigeSaetze(), "Satz", "Sätze") + " erledigt");
        if (pausenKarte == null) return;
        long rest = t.pauseEnde - System.currentTimeMillis();
        boolean zeigen = t.pauseEnde > 0 && rest > -1500;
        if (zeigen != pauseSichtbar) {
            pausenKarte.setVisibility(zeigen ? View.VISIBLE : View.GONE);
            pauseSichtbar = zeigen;
        }
        if (!zeigen) {
            if (t.pauseEnde > 0) {   // abgelaufen
                t.pauseEnde = 0;
                speichern();
            }
            return;
        }
        long sek = (long) Math.ceil(Math.max(0, rest) / 1000.0);
        pausenZeit.setText(Fmt.uhr(sek));
        pausenTitel.setText(rest <= 0 ? "Pause vorbei – weiter!" : "Pause");
        float anteil = t.pauseLaenge <= 0 ? 0 : Math.max(0, Math.min(1, rest / (t.pauseLaenge * 1000f)));
        LinearLayout.LayoutParams fl = (LinearLayout.LayoutParams) pausenFuellung.getLayoutParams();
        fl.weight = anteil;
        pausenFuellung.setLayoutParams(fl);
        View leer = pausenBalken.getChildAt(1);
        LinearLayout.LayoutParams ll = (LinearLayout.LayoutParams) leer.getLayoutParams();
        ll.weight = 1 - anteil;
        leer.setLayoutParams(ll);
    }

    /** Kompakte Pausenleiste, schwebt unten über der Liste (verschiebt beim Ein-/Ausblenden nichts). */
    private void pausenLeisteBauen() {
        Context c = a;
        LinearLayout k = Ui.spalte(c);
        k.setBackgroundResource(R.drawable.bg_pause);
        k.setElevation(Ui.dp(c, 8));
        int p = Ui.dp(c, 12);
        k.setPadding(Ui.dp(c, 16), p, p, p);

        LinearLayout z = Ui.zeile(c);
        LinearLayout links = Ui.spalte(c);
        pausenTitel = Ui.text(c, "Pause", 12.5f, R.color.text_secondary, true);
        links.addView(pausenTitel);
        pausenZeit = Ui.text(c, "0:00", 28, R.color.primary, true);
        pausenZeit.setFontFeatureSettings("tnum");
        pausenZeit.setIncludeFontPadding(false);
        links.addView(pausenZeit);
        z.addView(links, Ui.gewicht(1));

        TextView minus = kleinerKnopf("−15");
        minus.setOnClickListener(v -> {
            Pause.aendern(a, t, -15, naechsterText());
            speichern();
            tick();
        });
        TextView plus = kleinerKnopf("+15");
        plus.setOnClickListener(v -> {
            Pause.aendern(a, t, 15, naechsterText());
            speichern();
            tick();
        });
        TextView weiter = kleinerKnopf("Weiter ›");
        weiter.setOnClickListener(v -> {
            Pause.stoppen(a, t);
            speichern();
            tick();
        });
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(Ui.dp(c, 58), Ui.dp(c, 42));
        l1.rightMargin = Ui.dp(c, 6);
        z.addView(minus, l1);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(Ui.dp(c, 58), Ui.dp(c, 42));
        l2.rightMargin = Ui.dp(c, 6);
        z.addView(plus, l2);
        z.addView(weiter, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(c, 42)));
        k.addView(z, Ui.breit());

        pausenBalken = Ui.zeile(c);
        android.graphics.drawable.GradientDrawable hg = new android.graphics.drawable.GradientDrawable();
        hg.setCornerRadius(Ui.dp(c, 3));
        hg.setColor(c.getColor(R.color.card));
        pausenBalken.setBackground(hg);
        pausenBalken.setClipToOutline(true);
        pausenFuellung = new View(c);
        pausenFuellung.setBackgroundColor(c.getColor(R.color.primary));
        pausenBalken.addView(pausenFuellung, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        pausenBalken.addView(new View(c), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 6));
        blp.topMargin = Ui.dp(c, 10);
        k.addView(pausenBalken, blp);

        a.pauseLeiste.removeAllViews();
        a.pauseLeiste.addView(k, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        a.pauseLeiste.setVisibility(View.GONE);
        pauseSichtbar = false;
        pausenKarte = a.pauseLeiste;
    }

    private TextView kleinerKnopf(String s) {
        TextView b = Ui.knopf(a, s, false, 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), 0);
        b.setTextSize(13.5f);
        b.setBackgroundResource(R.drawable.bg_pause_knopf);
        b.setTextColor(a.getColor(R.color.text));
        return b;
    }

    /** Bearbeiten-Modus: Datum, Uhrzeit und Dauer ändern. */
    private void zeitKarte(LinearLayout root) {
        Context c = a;
        LinearLayout k = Ui.karte(root);
        Ui.kartenTitel(k, "Wann");
        LinearLayout z = Ui.zeile(c);
        TextView datum = Ui.knopf(c, Fmt.datum(t.tag()), false, R.drawable.ic_kalender);
        datum.setOnClickListener(v -> {
            LocalDateTime s = LocalDateTime.ofInstant(Instant.ofEpochMilli(t.start), ZoneId.systemDefault());
            new DatePickerDialog(a, (dp, j, m, tag) -> {
                long dauer = t.dauerMs();
                LocalDateTime neu = s.withYear(j).withMonth(m + 1).withDayOfMonth(tag);
                t.start = neu.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                t.ende = t.start + dauer;
                a.neuZeichnen();
            }, s.getYear(), s.getMonthValue() - 1, s.getDayOfMonth()).show();
        });
        LinearLayout.LayoutParams g = Ui.gewicht(1);
        g.rightMargin = Ui.dp(c, 8);
        z.addView(datum, g);
        TextView uhr = Ui.knopf(c, Fmt.uhrzeit(t.start), false, R.drawable.ic_timer);
        uhr.setOnClickListener(v -> {
            LocalDateTime s = LocalDateTime.ofInstant(Instant.ofEpochMilli(t.start), ZoneId.systemDefault());
            new TimePickerDialog(a, (tp, h, m) -> {
                long dauer = t.dauerMs();
                t.start = s.withHour(h).withMinute(m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                t.ende = t.start + dauer;
                a.neuZeichnen();
            }, s.getHour(), s.getMinute(), true).show();
        });
        z.addView(uhr, Ui.gewicht(1));
        k.addView(z, Ui.breit());
        k.addView(Ui.label(c, "Dauer in Minuten"));
        EditText dauer = Ui.zahlenFeld(c, "z. B. 60");
        dauer.setText(String.valueOf(Math.round(t.dauerMs() / 60000.0)));
        dauer.addTextChangedListener(new Beobachter(s -> {
            Integer m = Fmt.ganz(s);
            if (m != null && m > 0 && m < 24 * 60) t.ende = t.start + m * 60000L;
        }));
        k.addView(dauer, Ui.breit());
    }

    // ------------------------------------------------------------------ Übungs-Karte

    private void eintragKarte(LinearLayout root, final int index) {
        Context c = a;
        final Daten.Eintrag e = t.eintraege.get(index);
        final Daten.Uebung u = d.uebung(e.uebungId);
        LinearLayout k = Ui.karte(root);
        k.setPadding(Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 12));

        // Kopfzeile (Bild und Name antippen → „So geht's“)
        LinearLayout z = Ui.zeile(c);
        ImageView bild = Ausfuehrung.vorschau(c, u.id, 46);
        if (bild != null) {
            LinearLayout.LayoutParams blp = (LinearLayout.LayoutParams) bild.getLayoutParams();
            blp.rightMargin = Ui.dp(c, 10);
            bild.setOnClickListener(v -> Ausfuehrung.zeigen(a, u.id));
            z.addView(bild, blp);
        }
        LinearLayout titel = Ui.spalte(c);
        titel.setOnClickListener(v -> Ausfuehrung.zeigen(a, u.id));
        TextView n = Ui.text(c, u.name, 16.5f, R.color.primary, true);
        titel.addView(n);
        List<String> info = new ArrayList<>();
        info.add(u.gruppe);
        if (!e.ziel.isEmpty()) info.add("Ziel " + (e.saetze.size() - e.aufwaermSaetze()) + " × " + e.ziel);
        info.add("Pause " + Fmt.pause(e.pause > 0 ? e.pause : a.standardPause()));
        titel.addView(Ui.text(c, String.join(" · ", info), 12.5f, R.color.text_secondary, false));
        final List<Katalog.Variante> familie = Katalog.familie(u.id);
        if (familie != null) {
            String vn = Katalog.varianteName(u.id);
            TextView chip = Ui.chip(c, "Variante: " + vn + "  ▾", R.drawable.bg_chip_neutral, R.color.text);
            chip.setTextSize(12.5f);
            chip.setOnClickListener(v -> varianteWaehlen(v, e, familie));
            LinearLayout.LayoutParams clp = Ui.klein();
            clp.topMargin = Ui.dp(c, 6);
            titel.addView(chip, clp);
        }
        z.addView(titel, Ui.gewicht(1));
        ImageView menue = Ui.symbolKnopf(c, R.drawable.ic_mehr, R.color.text_secondary, 0);
        menue.setOnClickListener(v -> eintragMenue(index));
        z.addView(menue, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        k.addView(z, Ui.breit());

        final Daten.Eintrag letztes = Statistik.letztes(d, e.uebungId, t);
        if (letztes != null) {
            Daten.Training lt = null;
            for (Daten.Training x : d.trainings) if (x.eintraege.contains(letztes)) lt = x;
            String wann = lt == null ? "Letztes Mal" : "Letztes Mal (" + Fmt.wannTag(lt.tag()) + ")";
            TextView l = Ui.text(c, wann + ": " + Statistik.kurz(letztes, u.art), 12.5f, R.color.text_secondary, false);
            l.setPadding(0, Ui.dp(c, 4), 0, 0);
            k.addView(l);
        }
        if (!e.notiz.isEmpty()) {
            TextView no = Ui.text(c, "📝 " + e.notiz, 13, R.color.text, false);
            no.setPadding(0, Ui.dp(c, 6), 0, 0);
            k.addView(no);
        }

        // Aufwärmsatz oben einfügen (zählt nicht in Rekorde und Volumen, startet aber die Pause)
        if (!Daten.CARDIO.equals(u.art)) {
            TextView auf = Ui.text(c, "+ Aufwärmsatz", 14, R.color.warn, true);
            auf.setGravity(Gravity.CENTER);
            auf.setBackgroundResource(R.drawable.bg_row);
            auf.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 2));
            auf.setOnClickListener(v -> {
                int pos = 0;
                while (pos < e.saetze.size() && e.saetze.get(pos).aufwaermen) pos++;
                Daten.Satz neu = new Daten.Satz();
                neu.aufwaermen = true;
                if (pos < e.saetze.size()) neu.griff = e.saetze.get(pos).griff;
                else if (pos > 0) neu.griff = e.saetze.get(pos - 1).griff;
                e.saetze.add(pos, neu);
                speichern();
                a.neuZeichnen();
            });
            k.addView(auf, Ui.breit());
        }
        boolean griffZeigen = Katalog.griffUebung(u.id);
        for (Daten.Satz x : e.saetze) if (x.griff != null) griffZeigen = true;
        if (letztes != null) for (Daten.Satz x : letztes.saetze) if (x.griff != null) griffZeigen = true;

        // Spaltenköpfe
        String[] spalten = spalten(u.art);
        LinearLayout kopf = Ui.zeile(c);
        kopf.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 4));
        kopf.addView(spaltenText("Satz", Gravity.CENTER), new LinearLayout.LayoutParams(Ui.dp(c, 40), -2));
        kopf.addView(spaltenText("Vorher", Gravity.START), Ui.gewicht(1.25f));
        kopf.addView(spaltenText(spalten[0], Gravity.CENTER), feldParams());
        kopf.addView(spaltenText(spalten[1], Gravity.CENTER), feldParams());
        kopf.addView(new View(c), new LinearLayout.LayoutParams(Ui.dp(c, 44), 1));
        k.addView(kopf, Ui.breit());

        int nummer = 0;
        for (int i = 0; i < e.saetze.size(); i++) {
            Daten.Satz s = e.saetze.get(i);
            if (!s.aufwaermen) nummer++;
            satzZeile(k, e, u, i, s.aufwaermen ? "A" : String.valueOf(nummer), letztes, griffZeigen);
        }

        TextView plus = Ui.text(c, "+ Satz", 14, R.color.primary, true);
        plus.setGravity(Gravity.CENTER);
        plus.setBackgroundResource(R.drawable.bg_row);
        plus.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 4));
        plus.setOnClickListener(v -> {
            Daten.Satz neu = new Daten.Satz();
            if (!e.saetze.isEmpty()) {
                // Werte vom vorigen Satz übernehmen – meistens bleibt das Gewicht gleich
                Daten.Satz vor = e.saetze.get(e.saetze.size() - 1);
                neu.kg = vor.kg;
                neu.wdh = vor.wdh;
                neu.sek = vor.sek;
                neu.km = vor.km;
                neu.min = vor.min;
                neu.griff = vor.griff;
            }
            e.saetze.add(neu);
            speichern();
            a.neuZeichnen();
        });
        k.addView(plus, Ui.breit());
    }

    private static String[] spalten(String art) {
        switch (art) {
            case Daten.KOERPER: return new String[]{"+kg", "Wdh."};
            case Daten.HALTEN: return new String[]{"+kg", "Sek."};
            case Daten.CARDIO: return new String[]{"Min.", "km"};
            default: return new String[]{"kg", "Wdh."};
        }
    }

    private LinearLayout.LayoutParams feldParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 64), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(a, 6);
        return lp;
    }

    private TextView spaltenText(String s, int gravity) {
        TextView v = Ui.text(a, s, 11.5f, R.color.text_secondary, true);
        v.setGravity(gravity);
        return v;
    }

    /** Eine Zeile pro Satz: Nummer · Vorher · Feld 1 · Feld 2 · Haken */
    private void satzZeile(LinearLayout karte, final Daten.Eintrag e, final Daten.Uebung u, final int i,
                           String nummer, Daten.Eintrag letztes, boolean griffZeigen) {
        Context c = a;
        final Daten.Satz s = e.saetze.get(i);
        // Rahmen um die Zeile (und die Griff-Auswahl darunter) – wird beim Abhaken grün
        final LinearLayout z = Ui.spalte(c);
        z.setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 3));
        final LinearLayout zeile = Ui.zeile(c);
        z.addView(zeile, Ui.breit());

        TextView nr = Ui.text(c, nummer, 14, s.aufwaermen ? R.color.warn : R.color.text, true);
        nr.setGravity(Gravity.CENTER);
        nr.setBackgroundResource(R.drawable.bg_row);
        nr.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        nr.setOnClickListener(v -> satzMenue(v, e, i));
        zeile.addView(nr, new LinearLayout.LayoutParams(Ui.dp(c, 40), LinearLayout.LayoutParams.WRAP_CONTENT));

        final Daten.Satz vorschlag = vorschlag(e, u, i, letztes);
        Daten.Satz vorher = vorherSatz(e, letztes, i);
        TextView vt = Ui.text(c, vorher == null ? "–" : vorher.text(u.art), 12.5f, R.color.text_secondary, false);
        vt.setSingleLine(true);
        vt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        zeile.addView(vt, Ui.gewicht(1.25f));

        final EditText f1 = satzFeld(true);
        final EditText f2 = satzFeld(false);
        werteInFelder(s, u.art, f1, f2, vorschlag);
        SatzFelder sf = new SatzFelder();
        sf.f1 = f1;
        sf.f2 = f2;
        felder.put(s, sf);
        f1.addTextChangedListener(new Beobachter(txt -> {
            Double alt = wert(s, u.art, true);
            feldUebernehmen(s, u.art, true, txt);
            speichernGleich();
            if (intern) return;
            if (!vomProgramm) VON_HAND_1.add(s);
            weitergeben(e, u, s, true, alt);
        }));
        f2.addTextChangedListener(new Beobachter(txt -> {
            Double alt = wert(s, u.art, false);
            feldUebernehmen(s, u.art, false, txt);
            speichernGleich();
            if (intern) return;
            if (!vomProgramm) VON_HAND_2.add(s);
            weitergeben(e, u, s, false, alt);
        }));
        zeile.addView(f1, feldParams());
        zeile.addView(f2, feldParams());

        final TextView haken = new TextView(c);
        haken.setGravity(Gravity.CENTER);
        haken.setText("✓");
        haken.setTextSize(18);
        haken.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(c, 38), Ui.dp(c, 38));
        hlp.leftMargin = Ui.dp(c, 6);
        zeile.addView(haken, hlp);
        if (griffZeigen) {
            TextView g = Ui.text(c, s.griff == null ? "Griff wählen ▾" : s.griff + "  ▾", 12.5f,
                    s.griff == null ? R.color.text_secondary : R.color.primary, true);
            g.setBackgroundResource(R.drawable.bg_row);
            g.setPadding(Ui.dp(c, 6), Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 4));
            g.setOnClickListener(v -> griffWaehlen(v, e, i));
            LinearLayout.LayoutParams glp = Ui.klein();
            glp.leftMargin = Ui.dp(c, 40);
            z.addView(g, glp);
        }
        hakenStil(z, haken, s.fertig);
        haken.setOnClickListener(v -> abhaken(e, u, s, f1, f2, vorschlag, z, haken));
        // „Fertig“ auf der Tastatur im zweiten Feld = abhaken
        f2.setOnEditorActionListener((tv, aktion, ev) -> {
            if (aktion == EditorInfo.IME_ACTION_DONE && !s.fertig) {
                abhaken(e, u, s, f1, f2, vorschlag, z, haken);
            }
            return false;
        });
        karte.addView(z, Ui.breit());
    }

    private EditText satzFeld(boolean erstes) {
        EditText f = new EditText(a);
        f.setBackgroundResource(R.drawable.bg_feld_klein);
        f.setGravity(Gravity.CENTER);
        f.setTextSize(16);
        f.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        f.setTextColor(a.getColor(R.color.text));
        f.setHintTextColor(a.getColor(R.color.text_secondary));
        f.setPadding(Ui.dp(a, 4), Ui.dp(a, 9), Ui.dp(a, 4), Ui.dp(a, 9));
        f.setSingleLine(true);
        f.setSelectAllOnFocus(true);
        f.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        f.setKeyListener(DigitsKeyListener.getInstance("0123456789,.-"));
        f.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        f.setImeOptions(erstes ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE);
        f.setFontFeatureSettings("tnum");
        return f;
    }

    /** Eingetragene Werte als Text, Vorschläge als graue Platzhalter. */
    private static void werteInFelder(Daten.Satz s, String art, EditText f1, EditText f2, Daten.Satz v) {
        switch (art) {
            case Daten.KOERPER:
            case Daten.HALTEN:
                f1.setText(s.kg == null ? "" : Fmt.feld(s.kg));
                f1.setHint(v != null && v.kg != null ? Fmt.feld(v.kg) : "–");
                if (Daten.KOERPER.equals(art)) {
                    f2.setText(s.wdh == null ? "" : String.valueOf(s.wdh));
                    f2.setHint(v != null && v.wdh != null ? String.valueOf(v.wdh) : "");
                } else {
                    f2.setText(s.sek == null ? "" : String.valueOf(s.sek));
                    f2.setHint(v != null && v.sek != null ? String.valueOf(v.sek) : "");
                }
                break;
            case Daten.CARDIO:
                f1.setText(s.min == null ? "" : Fmt.feld(s.min));
                f1.setHint(v != null && v.min != null ? Fmt.feld(v.min) : "");
                f2.setText(s.km == null ? "" : Fmt.feld(s.km));
                f2.setHint(v != null && v.km != null ? Fmt.feld(v.km) : "");
                break;
            default:
                f1.setText(s.kg == null ? "" : Fmt.feld(s.kg));
                f1.setHint(v != null && v.kg != null ? Fmt.feld(v.kg) : "");
                f2.setText(s.wdh == null ? "" : String.valueOf(s.wdh));
                f2.setHint(v != null && v.wdh != null ? String.valueOf(v.wdh) : "");
        }
    }

    private static void feldUebernehmen(Daten.Satz s, String art, boolean erstes, String txt) {
        Double z = Fmt.zahl(txt);
        Integer g = z == null ? null : (int) Math.round(z);
        switch (art) {
            case Daten.KOERPER:
                if (erstes) s.kg = z;
                else s.wdh = g;
                break;
            case Daten.HALTEN:
                if (erstes) s.kg = z;
                else s.sek = g;
                break;
            case Daten.CARDIO:
                if (erstes) s.min = z;
                else s.km = z;
                break;
            default:
                if (erstes) s.kg = z;
                else s.wdh = g;
        }
    }

    private void hakenStil(LinearLayout zeile, TextView haken, boolean fertig) {
        haken.setBackgroundResource(fertig ? R.drawable.bg_check_an : R.drawable.bg_check_aus);
        haken.setTextColor(a.getColor(fertig ? R.color.on_primary : R.color.text_secondary));
        zeile.setBackgroundResource(fertig ? R.drawable.bg_satz_fertig : 0);
    }

    private void abhaken(Daten.Eintrag e, Daten.Uebung u, Daten.Satz s, EditText f1, EditText f2,
                         Daten.Satz vorschlag, LinearLayout zeile, TextView haken) {
        if (s.fertig) {
            s.fertig = false;
            hakenStil(zeile, haken, false);
            speichern();
            tick();
            return;
        }
        // Leere Felder mit dem Vorschlag füllen
        vomProgramm = true;
        try {
            if (f1.getText().length() == 0 && f1.getHint() != null && Fmt.zahl(f1.getHint().toString()) != null) {
                f1.setText(f1.getHint());
            }
            if (f2.getText().length() == 0 && f2.getHint() != null && Fmt.zahl(f2.getHint().toString()) != null) {
                f2.setText(f2.getHint());
            }
        } finally {
            vomProgramm = false;
        }
        if (!s.hatWerte(u.art)) {
            a.toast(Daten.KRAFT.equals(u.art) ? "Bitte Gewicht und Wiederholungen eintragen."
                    : "Bitte erst einen Wert eintragen.");
            return;
        }
        Statistik.Best vorher = Statistik.best(d, e.uebungId, t);
        // Auch frühere Sätze dieses Trainings zählen, damit nicht jeder Satz ein „Rekord“ ist
        for (Daten.Eintrag x : t.eintraege) {
            if (!x.uebungId.equals(e.uebungId)) continue;
            for (Daten.Satz y : x.saetze) {
                if (y != s && y.fertig && !y.aufwaermen) Statistik.satzEinrechnen(vorher, y, u.art);
            }
        }
        s.fertig = true;
        hakenStil(zeile, haken, true);
        wiederholungenAnpassen(e, u, s);
        a.eingabeBeenden();
        String rekord = Statistik.rekord(vorher, s, u.art);
        if (rekord != null) a.toastLang("🏆 Neuer Rekord! " + rekord);
        if (!bearbeiten) {
            int pause = e.pause > 0 ? e.pause : a.standardPause();
            if (!s.aufwaermen || pause > 0) Pause.starten(a, t, s.aufwaermen ? Math.min(pause, 60) : pause, naechsterText());
        }
        speichern();
        tick();
    }

    /** Text für die Benachrichtigung „Als Nächstes: …“ */
    private String naechsterText() {
        for (Daten.Eintrag e : t.eintraege) {
            for (int i = 0; i < e.saetze.size(); i++) {
                if (!e.saetze.get(i).fertig) {
                    return d.uebung(e.uebungId).name + (e.saetze.get(i).aufwaermen ? ", Aufwärmsatz"
                            : ", Satz " + (nummerGleicherArt(e, i) + 1));
                }
            }
        }
        return "";
    }

    /** Fertige Sätze vom letzten Mal, nur Aufwärm- oder nur Arbeitssätze */
    private static List<Daten.Satz> gleicheArt(Daten.Eintrag letztes, boolean aufwaermen) {
        List<Daten.Satz> l = new ArrayList<>();
        if (letztes != null) for (Daten.Satz x : letztes.saetze) if (x.fertig && x.aufwaermen == aufwaermen) l.add(x);
        return l;
    }

    /** Nummer des Satzes unter den Sätzen gleicher Art (Aufwärm- bzw. Arbeitssätze), ab 0 */
    private static int nummerGleicherArt(Daten.Eintrag e, int i) {
        boolean auf = e.saetze.get(i).aufwaermen;
        int nr = 0;
        for (int k = 0; k < i; k++) if (e.saetze.get(k).aufwaermen == auf) nr++;
        return nr;
    }

    /** Vergleichssatz vom letzten Mal (gleiche Nummer, Aufwärmsätze mit Aufwärmsätzen) */
    private static Daten.Satz vorherSatz(Daten.Eintrag e, Daten.Eintrag letztes, int i) {
        List<Daten.Satz> l = gleicheArt(letztes, e.saetze.get(i).aufwaermen);
        int nr = nummerGleicherArt(e, i);
        return nr < l.size() ? l.get(nr) : null;
    }

    /** Vorschlag für einen Satz: vom letzten Mal, sonst vom vorigen Satz, sonst aus dem Ziel. */
    private Daten.Satz vorschlag(Daten.Eintrag e, Daten.Uebung u, int i, Daten.Eintrag letztes) {
        Daten.Satz s = e.saetze.get(i);
        List<Daten.Satz> l = gleicheArt(letztes, s.aufwaermen);
        if (!l.isEmpty()) return l.get(Math.min(nummerGleicherArt(e, i), l.size() - 1));
        // Vorheriger Satz derselben Art
        for (int k = i - 1; k >= 0; k--) {
            Daten.Satz vor = e.saetze.get(k);
            if (vor.aufwaermen != s.aufwaermen) continue;
            if (vor.hatWerte(u.art)) return vor;
            break;
        }
        if (s.aufwaermen) {
            // Aufwärmen ohne Vorlage: etwa das halbe Arbeitsgewicht (auf 2,5 kg gerundet)
            for (int k = 0; k < e.saetze.size(); k++) {
                if (e.saetze.get(k).aufwaermen) continue;
                Daten.Satz arbeit = e.saetze.get(k).hatWerte(u.art) ? e.saetze.get(k) : vorschlag(e, u, k, letztes);
                if (arbeit == null) return null;
                Daten.Satz v = new Daten.Satz();
                if (Daten.KRAFT.equals(u.art) && arbeit.kg != null) v.kg = Math.round(arbeit.kg * 0.5 / 2.5) * 2.5;
                v.wdh = arbeit.wdh;
                v.sek = arbeit.sek;
                return v;
            }
            return null;
        }
        // Aus dem Ziel des Plans, z. B. „8–12“ → 8 Wdh., „45 s“ → 45 Sek.
        if (!e.ziel.isEmpty()) {
            String zahl = e.ziel.replaceAll("^[^0-9]*([0-9]+).*$", "$1");
            Integer z = zahl.matches("[0-9]+") ? Integer.valueOf(zahl) : null;
            if (z != null) {
                Daten.Satz v = new Daten.Satz();
                if (Daten.HALTEN.equals(u.art)) v.sek = z;
                else v.wdh = z;
                return v;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ Werte weitergeben

    /** Wert eines Feldes als Zahl (erstes = kg bzw. Minuten, zweites = Wdh., Sek. bzw. km) */
    private static Double wert(Daten.Satz s, String art, boolean erstes) {
        switch (art) {
            case Daten.CARDIO:
                return erstes ? s.min : s.km;
            case Daten.HALTEN:
                return erstes ? s.kg : (s.sek == null ? null : s.sek.doubleValue());
            default:
                return erstes ? s.kg : (s.wdh == null ? null : s.wdh.doubleValue());
        }
    }

    private static boolean gleich(Double x, Double y) {
        return x != null && y != null && Math.abs(x - y) < 0.001;
    }

    /** Setzt einen Wert in einen anderen Satz (und sein Eingabefeld), ohne ihn weiterzugeben. */
    private void feldSetzen(Daten.Satz x, String art, boolean erstes, Double v) {
        String txt = v == null ? "" : (erstes || Daten.CARDIO.equals(art) ? Fmt.feld(v) : String.valueOf(Math.round(v)));
        SatzFelder f = felder.get(x);
        if (f == null) {
            feldUebernehmen(x, art, erstes, txt);
            return;
        }
        intern = true;
        try {
            (erstes ? f.f1 : f.f2).setText(txt);
        } finally {
            intern = false;
        }
    }

    /**
     * Beim Tippen: Der neue Wert wandert in die folgenden, noch offenen Sätze derselben Art –
     * Gewicht in leere Sätze und in Sätze, die den alten Wert hatten; Wiederholungen nur in Sätze,
     * die vorher automatisch denselben Wert bekommen hatten. Von Hand eingetippte Werte bleiben immer.
     */
    private void weitergeben(Daten.Eintrag e, Daten.Uebung u, Daten.Satz s, boolean erstes, Double alt) {
        Double neu = wert(s, u.art, erstes);
        if (neu == null || gleich(neu, alt)) return;
        Set<Daten.Satz> vonHand = erstes ? VON_HAND_1 : VON_HAND_2;
        int start = e.saetze.indexOf(s);
        if (start < 0) return;
        for (int k = start + 1; k < e.saetze.size(); k++) {
            Daten.Satz x = e.saetze.get(k);
            if (x.fertig || x.aufwaermen != s.aufwaermen || vonHand.contains(x)) continue;
            Double xv = wert(x, u.art, erstes);
            boolean ersetzen = erstes ? (xv == null || gleich(xv, alt)) : (alt != null && gleich(xv, alt));
            if (ersetzen) feldSetzen(x, u.art, erstes, neu);
        }
    }

    /**
     * Nach dem Abhaken: Wurden weniger Wiederholungen (bzw. Sekunden) geschafft als für die
     * nächsten Sätze vorgesehen, werden diese gleich auf den geschafften Wert gesenkt.
     */
    private void wiederholungenAnpassen(Daten.Eintrag e, Daten.Uebung u, Daten.Satz s) {
        if (Daten.CARDIO.equals(u.art)) return;
        Double geschafft = wert(s, u.art, false);
        if (geschafft == null) return;
        int start = e.saetze.indexOf(s);
        if (start < 0) return;
        for (int k = start + 1; k < e.saetze.size(); k++) {
            Daten.Satz x = e.saetze.get(k);
            if (x.fertig || x.aufwaermen != s.aufwaermen || VON_HAND_2.contains(x)) continue;
            Double geplant = wert(x, u.art, false);
            if (geplant == null) {
                SatzFelder f = felder.get(x);
                if (f != null && f.f2.getHint() != null) geplant = Fmt.zahl(f.f2.getHint().toString());
            }
            if (geplant == null || geschafft < geplant - 0.001) feldSetzen(x, u.art, false, geschafft);
        }
    }

    /**
     * Sätze für eine Übung anlegen: erst die Aufwärmsätze, dann die Arbeitssätze.
     * Der Griff kommt aus dem Plan, sonst vom letzten Mal.
     */
    static void saetzeAnlegen(Daten d, Daten.Eintrag e, int arbeit, int aufwaermen, String griff) {
        Daten.Eintrag letztes = Statistik.letztes(d, e.uebungId, null);
        List<Daten.Satz> la = gleicheArt(letztes, true), lw = gleicheArt(letztes, false);
        boolean ausPlan = griff != null && !griff.isEmpty();
        for (int i = 0; i < Math.max(0, aufwaermen); i++) {
            Daten.Satz s = new Daten.Satz();
            s.aufwaermen = true;
            if (ausPlan) s.griff = griff;
            else if (!la.isEmpty()) s.griff = la.get(Math.min(i, la.size() - 1)).griff;
            else if (!lw.isEmpty()) s.griff = lw.get(0).griff;
            e.saetze.add(s);
        }
        for (int i = 0; i < Math.max(1, arbeit); i++) {
            Daten.Satz s = new Daten.Satz();
            if (ausPlan) s.griff = griff;
            else if (!lw.isEmpty()) s.griff = lw.get(Math.min(i, lw.size() - 1)).griff;
            e.saetze.add(s);
        }
    }

    /** Griffe zur Auswahl: die festen plus alle selbst eingegebenen */
    private List<String> griffListe() {
        List<String> l = new ArrayList<>();
        Collections.addAll(l, Katalog.GRIFFE);
        List<Daten.Training> alle = new ArrayList<>(d.trainings);
        if (d.aktiv != null) alle.add(d.aktiv);
        for (Daten.Training x : alle) for (Daten.Eintrag e : x.eintraege) for (Daten.Satz s : e.saetze) {
            if (s.griff != null && !l.contains(s.griff)) l.add(s.griff);
        }
        for (Daten.Plan p : d.plaene) for (Daten.PlanTag tg : p.tage) for (Daten.PlanUebung pu : tg.uebungen) {
            if (pu.griff != null && !pu.griff.isEmpty() && !l.contains(pu.griff)) l.add(pu.griff);
        }
        return l;
    }

    /** Auswahlmenü für den Griff eines Satzes. Der Griff wird in die folgenden offenen Sätze übernommen. */
    private void griffWaehlen(View anker, Daten.Eintrag e, int i) {
        final Daten.Satz s = e.saetze.get(i);
        final List<String> griffe = griffListe();
        android.widget.PopupMenu m = new android.widget.PopupMenu(a, anker);
        for (int k = 0; k < griffe.size(); k++) {
            android.view.MenuItem it = m.getMenu().add(0, k, k, griffe.get(k));
            it.setCheckable(true);
            it.setChecked(griffe.get(k).equals(s.griff));
        }
        m.getMenu().add(0, 1000, 1000, "Eigener Griff …");
        if (s.griff != null) m.getMenu().add(0, 1001, 1001, "Kein Griff");
        m.setOnMenuItemClickListener(it -> {
            int id = it.getItemId();
            if (id == 1000) {
                TabPlaene.textFragen(a, "Eigener Griff", s.griff == null ? "" : s.griff, n -> griffSetzen(e, s, n));
            } else {
                griffSetzen(e, s, id == 1001 ? null : griffe.get(id));
            }
            return true;
        });
        m.show();
    }

    private void griffSetzen(Daten.Eintrag e, Daten.Satz s, String neu) {
        String alt = s.griff;
        s.griff = neu;
        int start = e.saetze.indexOf(s);
        for (int k = start + 1; k < e.saetze.size(); k++) {
            Daten.Satz x = e.saetze.get(k);
            if (x.fertig) continue;
            if (x.griff == null || x.griff.equals(alt)) x.griff = neu;
        }
        speichern();
        a.neuZeichnen();
    }

    /** Auswahlmenü: dieselbe Übung mit anderem Gerät/anderer Variante (Sätze bleiben). */
    private void varianteWaehlen(View anker, Daten.Eintrag e, List<Katalog.Variante> familie) {
        android.widget.PopupMenu m = new android.widget.PopupMenu(a, anker);
        for (int k = 0; k < familie.size(); k++) {
            android.view.MenuItem it = m.getMenu().add(0, k, k, familie.get(k).name);
            it.setCheckable(true);
            it.setChecked(familie.get(k).id.equals(e.uebungId));
        }
        m.setOnMenuItemClickListener(it -> {
            Katalog.Variante v = familie.get(it.getItemId());
            if (v.id.equals(e.uebungId)) return true;
            Runnable wechseln = () -> {
                e.uebungId = v.id;
                speichern();
                a.neuZeichnen();
            };
            if (e.fertigeSaetze() > 0) {
                new AlertDialog.Builder(a)
                        .setTitle("Zu „" + d.uebung(v.id).name + "“ wechseln?")
                        .setMessage("Die schon erledigten Sätze zählen dann auch für diese Variante.")
                        .setPositiveButton("Wechseln", (dlg, w) -> wechseln.run())
                        .setNegativeButton("Abbrechen", null)
                        .show();
            } else {
                wechseln.run();
            }
            return true;
        });
        m.show();
    }

    // ------------------------------------------------------------------ Menüs

    private void satzMenue(View anker, Daten.Eintrag e, int i) {
        Daten.Satz s = e.saetze.get(i);
        String[] punkte = {s.aufwaermen ? "Als normalen Satz zählen" : "Als Aufwärmsatz markieren",
                s.griff == null ? "Griff wählen" : "Griff ändern (" + s.griff + ")", "Satz löschen"};
        new AlertDialog.Builder(a)
                .setTitle(s.aufwaermen ? "Aufwärmsatz" : "Satz " + (nummerGleicherArt(e, i) + 1))
                .setItems(punkte, (dlg, w) -> {
                    if (w == 1) {
                        griffWaehlen(anker, e, i);
                        return;
                    }
                    if (w == 0) s.aufwaermen = !s.aufwaermen;
                    else e.saetze.remove(i);
                    speichern();
                    a.neuZeichnen();
                })
                .show();
    }

    private void eintragMenue(int index) {
        Daten.Eintrag e = t.eintraege.get(index);
        Daten.Uebung u = d.uebung(e.uebungId);
        String[] punkte = {"So geht's (Bilder & Video)", "Pause ändern", e.notiz.isEmpty() ? "Notiz hinzufügen" : "Notiz ändern",
                "Nach oben", "Nach unten", "Übung tauschen", "Fortschritt ansehen", "Übung entfernen"};
        new AlertDialog.Builder(a)
                .setTitle(u.name)
                .setItems(punkte, (dlg, auswahl) -> {
                    if (auswahl == 0) {
                        Ausfuehrung.zeigen(a, e.uebungId);
                        return;
                    }
                    switch (auswahl - 1) {
                        case 0:
                            pauseWaehlen(e);
                            break;
                        case 1:
                            notizAendern(e);
                            break;
                        case 2:
                            if (index > 0) {
                                t.eintraege.remove(index);
                                t.eintraege.add(index - 1, e);
                            }
                            break;
                        case 3:
                            if (index < t.eintraege.size() - 1) {
                                t.eintraege.remove(index);
                                t.eintraege.add(index + 1, e);
                            }
                            break;
                        case 4:
                            UebungsWahl.zeigen(a, "Übung tauschen", neu -> {
                                e.uebungId = neu.id;
                                for (Daten.Satz s : e.saetze) {
                                    s.fertig = false;
                                }
                                speichern();
                                a.neuZeichnen();
                            });
                            return;
                        case 5:
                            a.oeffne(MainActivity.SEITE_UEBUNG, e.uebungId);
                            return;
                        default:
                            new AlertDialog.Builder(a)
                                    .setTitle(u.name + " entfernen?")
                                    .setMessage(e.fertigeSaetze() > 0
                                            ? "Die " + Fmt.anzahl(e.fertigeSaetze(), "erledigte Satz", "erledigten Sätze") + " gehen verloren."
                                            : null)
                                    .setPositiveButton("Entfernen", (d2, w2) -> {
                                        t.eintraege.remove(e);
                                        speichern();
                                        a.neuZeichnen();
                                    })
                                    .setNegativeButton("Abbrechen", null)
                                    .show();
                            return;
                    }
                    speichern();
                    a.neuZeichnen();
                })
                .show();
    }

    private void pauseWaehlen(Daten.Eintrag e) {
        final int[] werte = {0, 30, 45, 60, 90, 120, 150, 180, 240, 300};
        String[] namen = new String[werte.length];
        int gewaehlt = 0;
        for (int i = 0; i < werte.length; i++) {
            namen[i] = werte[i] == 0 ? "Standard (" + Fmt.pause(a.standardPause()) + ")" : Fmt.pause(werte[i]);
            if (werte[i] == e.pause) gewaehlt = i;
        }
        new AlertDialog.Builder(a)
                .setTitle("Pause nach jedem Satz")
                .setSingleChoiceItems(namen, gewaehlt, (dlg, w) -> {
                    e.pause = werte[w];
                    speichern();
                    dlg.dismiss();
                    a.neuZeichnen();
                })
                .show();
    }

    private void notizAendern(Daten.Eintrag e) {
        EditText f = Ui.feld(a, "z. B. Sitz auf Stufe 4");
        f.setText(e.notiz);
        LinearLayout box = Ui.spalte(a);
        int p = Ui.dp(a, 20);
        box.setPadding(p, Ui.dp(a, 8), p, 0);
        box.addView(f, Ui.breit());
        new AlertDialog.Builder(a)
                .setTitle("Notiz")
                .setView(box)
                .setPositiveButton("Speichern", (dlg, w) -> {
                    e.notiz = f.getText().toString().trim();
                    speichern();
                    a.neuZeichnen();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void umbenennen() {
        EditText f = Ui.feld(a, "Name des Trainings");
        f.setText(t.name);
        LinearLayout box = Ui.spalte(a);
        int p = Ui.dp(a, 20);
        box.setPadding(p, Ui.dp(a, 8), p, 0);
        box.addView(f, Ui.breit());
        new AlertDialog.Builder(a)
                .setTitle("Training umbenennen")
                .setView(box)
                .setPositiveButton("OK", (dlg, w) -> {
                    String n = f.getText().toString().trim();
                    if (!n.isEmpty()) t.name = n;
                    speichern();
                    if (!bearbeiten) Pause.laeuftAnzeigen(a, t);
                    a.neuZeichnen();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    // ------------------------------------------------------------------ Beenden

    private void beendenFragen() {
        int fertig = 0, offenMitWerten = 0;
        for (Daten.Eintrag e : t.eintraege) {
            String art = d.uebung(e.uebungId).art;
            for (Daten.Satz s : e.saetze) {
                if (s.fertig) fertig++;
                else if (s.hatWerte(art)) offenMitWerten++;
            }
        }
        if (fertig == 0 && offenMitWerten == 0) {
            new AlertDialog.Builder(a)
                    .setTitle("Noch kein Satz abgehakt")
                    .setMessage("Ohne erledigte Sätze wird nichts gespeichert. Training verwerfen?")
                    .setPositiveButton("Verwerfen", (dlg, w) -> verwerfen())
                    .setNegativeButton("Weiter trainieren", null)
                    .show();
            return;
        }
        if (offenMitWerten > 0) {
            final int offen = offenMitWerten;
            new AlertDialog.Builder(a)
                    .setTitle(Fmt.anzahl(offen, "Satz ist", "Sätze sind") + " nicht abgehakt")
                    .setMessage("Sollen sie trotzdem gezählt werden?")
                    .setPositiveButton("Mitzählen", (dlg, w) -> {
                        for (Daten.Eintrag e : t.eintraege) {
                            String art = d.uebung(e.uebungId).art;
                            for (Daten.Satz s : e.saetze) if (!s.fertig && s.hatWerte(art)) s.fertig = true;
                        }
                        beenden();
                    })
                    .setNeutralButton("Weglassen", (dlg, w) -> beenden())
                    .setNegativeButton("Zurück", null)
                    .show();
            return;
        }
        new AlertDialog.Builder(a)
                .setTitle("Training beenden?")
                .setPositiveButton("Beenden", (dlg, w) -> beenden())
                .setNegativeButton("Weiter trainieren", null)
                .show();
    }

    private void beenden() {
        t.ende = System.currentTimeMillis();
        t.pauseEnde = 0;
        t.pauseLaenge = 0;
        // Nicht erledigte Sätze und leere Übungen entfernen
        for (int i = t.eintraege.size() - 1; i >= 0; i--) {
            Daten.Eintrag e = t.eintraege.get(i);
            for (int k = e.saetze.size() - 1; k >= 0; k--) if (!e.saetze.get(k).fertig) e.saetze.remove(k);
            if (e.saetze.isEmpty()) t.eintraege.remove(i);
        }
        if (t.eintraege.isEmpty()) {
            verwerfen();
            return;
        }
        List<String> rekorde = Statistik.rekordeImTraining(d, t);
        d.trainings.add(t);
        d.aktiv = null;
        // Im Plan zum nächsten Tag weiterschalten
        Daten.Plan p = d.plan(t.planId);
        if (p != null && t.planTag >= 0 && !p.tage.isEmpty()) {
            p.naechster = (t.planTag + 1) % p.tage.size();
        }
        d.sortieren();
        d.speichern();
        Pause.allesAus(a);
        a.neuZeichnen();
        zusammenfassung(rekorde);
        a.werteVonUhr(t);
    }

    private void zusammenfassung(List<String> rekorde) {
        StringBuilder b = new StringBuilder();
        b.append("Dauer: ").append(Fmt.dauer(t.dauerMs())).append('\n');
        b.append("Übungen: ").append(t.eintraege.size()).append('\n');
        b.append("Sätze: ").append(t.fertigeSaetze()).append('\n');
        double vol = Statistik.volumen(d, t);
        if (vol > 0) b.append("Bewegtes Gewicht: ").append(Fmt.tonnen(vol)).append('\n');
        if (!rekorde.isEmpty()) {
            b.append("\n🏆 Neue Rekorde:\n");
            for (String r : rekorde) b.append("• ").append(r).append('\n');
        }
        new AlertDialog.Builder(a)
                .setTitle("Stark! Training gespeichert 💪")
                .setMessage(b.toString().trim())
                .setPositiveButton("Fertig", null)
                .setNeutralButton("Ansehen", (dlg, w) -> a.oeffne(MainActivity.SEITE_TRAINING, t.id))
                .show();
    }

    private void verwerfenFragen() {
        new AlertDialog.Builder(a)
                .setTitle("Training verwerfen?")
                .setMessage("Alles, was du in diesem Training eingetragen hast, wird gelöscht.")
                .setPositiveButton("Verwerfen", (dlg, w) -> verwerfen())
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void verwerfen() {
        d.aktiv = null;
        d.speichern();
        Pause.allesAus(a);
        a.neuZeichnen();
    }

    // ------------------------------------------------------------------ Bearbeiten

    /** Früheres Training bearbeiten: es wird eine Kopie bearbeitet, erst „Speichern“ übernimmt sie. */
    static void bearbeitungStarten(MainActivity a, Daten.Training original) {
        try {
            a.bearbeitung = Daten.trainingAus(Daten.trainingJson(original));
        } catch (Exception e) {
            a.toast("Training kann nicht bearbeitet werden.");
            return;
        }
        a.oeffne(MainActivity.SEITE_BEARBEITEN, original.id);
    }

    static void bearbeitungAbbrechen(MainActivity a) {
        String id = a.bearbeitung != null ? a.bearbeitung.id : a.seitenParam;
        a.bearbeitung = null;
        a.oeffne(MainActivity.SEITE_TRAINING, id);
    }

    private void bearbeitungSpeichern() {
        // Leere Sätze entfernen; was eingetragen ist, zählt als erledigt
        for (int i = t.eintraege.size() - 1; i >= 0; i--) {
            Daten.Eintrag e = t.eintraege.get(i);
            String art = d.uebung(e.uebungId).art;
            for (int k = e.saetze.size() - 1; k >= 0; k--) {
                Daten.Satz s = e.saetze.get(k);
                if (!s.hatWerte(art)) e.saetze.remove(k);
                else s.fertig = true;
            }
            if (e.saetze.isEmpty()) t.eintraege.remove(i);
        }
        Daten.Training alt = d.training(t.id);
        if (alt != null) d.trainings.remove(alt);
        d.trainings.add(t);
        d.sortieren();
        d.speichern();
        a.bearbeitung = null;
        a.toast("Gespeichert.");
        a.oeffne(MainActivity.SEITE_TRAINING, t.id);
    }

    // ------------------------------------------------------------------ Hilfen

    interface TextGeaendert {
        void geaendert(String s);
    }

    /** Kleiner TextWatcher, der nur „Text hat sich geändert“ meldet. */
    static final class Beobachter implements TextWatcher {
        private final TextGeaendert ziel;

        Beobachter(TextGeaendert ziel) {
            this.ziel = ziel;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            ziel.geaendert(s.toString());
        }
    }
}
