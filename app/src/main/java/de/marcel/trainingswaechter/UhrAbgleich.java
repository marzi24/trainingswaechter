package de.marcel.trainingswaechter;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Holt Trainings, Puls und Kalorien von der Uhr (über Health Connect) und trägt sie ein.
 *
 * - Läufe, Radtouren usw. von der Uhr werden als eigene Einträge übernommen („von der Uhr“).
 * - Hat die Uhr ein Krafttraining aufgezeichnet, während in der App ein Training lief,
 *   wird kein zweiter Eintrag angelegt – Puls und Kalorien landen beim App-Training.
 * - Bei App-Trainings ohne Puls wird nachträglich nachgeschaut (die Uhr synchronisiert manchmal später).
 *
 * Ablauf in zwei Schritten, damit die Liste nie gleichzeitig von zwei Threads geändert wird:
 *   1. holen()    – im Hintergrund: liest nur aus Health Connect
 *   2. anwenden() – im Vordergrund: trägt das Gelesene in die Daten ein
 */
final class UhrAbgleich {

    private UhrAbgleich() {}

    /** Wie weit zurück (Health Connect erlaubt ohne Extra-Recht 30 Tage). */
    private static final long ZEITRAUM_MS = 29L * 24 * 3600 * 1000;
    private static final long MIN_DAUER_MS = 3 * 60 * 1000;
    private static final long TAG_MS = 24L * 3600 * 1000;

    /** Ein App-Training, für das Puls/Kalorien gesucht werden */
    static final class Anfrage {
        final String id;
        final long start, ende;

        Anfrage(String id, long start, long ende) {
            this.id = id;
            this.start = start;
            this.ende = ende;
        }
    }

    static final class Rohdaten {
        JSONArray sitzungen = new JSONArray();
        final Map<String, JSONObject> werte = new HashMap<>();
        String fehler;
    }

    static final class Ergebnis {
        int neu;
        int ergaenzt;
        String fehler;
    }

    /** Im Vordergrund: welche App-Trainings brauchen noch Puls/Kalorien? */
    static List<Anfrage> anfragen(Daten d) {
        List<Anfrage> l = new ArrayList<>();
        long jetzt = System.currentTimeMillis();
        for (Daten.Training t : d.trainings) {
            if (t.vonUhr() || t.pulsAvg > 0 || t.ende <= 0) continue;
            if (jetzt - t.ende > 7 * TAG_MS) continue;
            l.add(new Anfrage(t.id, t.start, t.ende));
        }
        return l;
    }

    /** Im Hintergrund: liest aus Health Connect. Blockiert! */
    static Rohdaten holen(Context c, List<Anfrage> anfragen) {
        Rohdaten r = new Rohdaten();
        long jetzt = System.currentTimeMillis();
        try {
            r.sitzungen = new JSONArray(Gesundheit.sitzungen(c, jetzt - ZEITRAUM_MS, jetzt));
        } catch (Throwable e) {
            r.fehler = "Health Connect hat nicht geantwortet.";
            return r;
        }
        for (Anfrage a : anfragen) {
            try {
                r.werte.put(a.id, new JSONObject(Gesundheit.werte(c, a.start, a.ende)));
            } catch (Throwable ignored) {
            }
        }
        return r;
    }

    /** Im Hintergrund: Puls/Kalorien für genau ein Training. Blockiert! */
    static JSONObject werteHolen(Context c, long start, long ende) {
        try {
            return new JSONObject(Gesundheit.werte(c, start, ende));
        } catch (Throwable e) {
            return null;
        }
    }

    /** Im Vordergrund: trägt die gelesenen Daten ein (speichert nicht selbst). */
    static Ergebnis anwenden(Daten d, Rohdaten r, java.util.Set<String> gestrichen) {
        Ergebnis erg = new Ergebnis();
        erg.fehler = r.fehler;
        for (int i = 0; i < r.sitzungen.length(); i++) {
            JSONObject s = r.sitzungen.optJSONObject(i);
            if (s == null) continue;
            String id = s.optString("id");
            long start = s.optLong("start"), ende = s.optLong("ende");
            boolean ausdauer = s.optBoolean("ausdauer");
            if (id.isEmpty() || ende - start < MIN_DAUER_MS) continue;
            if (gestrichen.contains(id)) continue;   // in der App gelöscht

            // Schon übernommen? Dann nur Werte auffrischen.
            Daten.Training vorhanden = null;
            for (Daten.Training t : d.trainings) if (id.equals(t.hcId)) vorhanden = t;
            if (vorhanden != null) {
                if (vorhanden.vonUhr()) werteEintragen(vorhanden, s);
                continue;
            }

            // Krafttraining der Uhr, das sich mit einem App-Training überschneidet → dort eintragen
            if (!ausdauer) {
                Daten.Training app = null;
                for (Daten.Training t : d.trainings) {
                    if (t.vonUhr() || t.ende <= 0) continue;
                    long ueberlappung = Math.min(t.ende, ende) - Math.max(t.start, start);
                    if (ueberlappung > 0 && (ueberlappung > (ende - start) / 2 || ueberlappung > (t.ende - t.start) / 2)) {
                        app = t;
                    }
                }
                if (app != null) {
                    if (app.pulsAvg == 0 || app.kcal == 0) {
                        werteEintragen(app, s);
                        erg.ergaenzt++;
                    }
                    app.hcId = id;
                    continue;
                }
                // Läuft gerade ein App-Training? Dann nicht doppelt anlegen.
                if (d.aktiv != null && ende > d.aktiv.start) continue;
            }

            Daten.Training t = new Daten.Training();
            t.quelle = "uhr";
            t.hcId = id;
            t.start = start;
            t.ende = ende;
            t.typ = s.optString("typ");
            t.name = t.typ;
            t.ausdauer = ausdauer;
            werteEintragen(t, s);
            d.trainings.add(t);
            erg.neu++;
        }
        for (Map.Entry<String, JSONObject> e : r.werte.entrySet()) {
            Daten.Training t = d.training(e.getKey());
            if (t != null && t.pulsAvg == 0 && werteEintragen(t, e.getValue())) erg.ergaenzt++;
        }
        d.sortieren();
        return erg;
    }

    /** Trägt Strecke (nur Uhr-Trainings), Puls und Kalorien ein. true, wenn etwas dabei war. */
    static boolean werteEintragen(Daten.Training t, JSONObject s) {
        if (s == null) return false;
        boolean etwas = false;
        double km = s.optDouble("km", 0);
        if (km > 0.01 && t.vonUhr()) {
            t.km = km;
            etwas = true;
        }
        int puls = (int) Math.round(s.optDouble("pulsAvg", 0));
        if (puls > 0) {
            t.pulsAvg = puls;
            t.pulsMax = (int) Math.round(s.optDouble("pulsMax", 0));
            etwas = true;
        }
        int kcal = (int) Math.round(s.optDouble("kcal", 0));
        if (kcal > 0) {
            t.kcal = kcal;
            etwas = true;
        }
        return etwas;
    }
}
