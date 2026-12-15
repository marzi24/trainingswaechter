package de.marcel.trainingswaechter;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Hält alle Daten der App und speichert sie in einer Datei auf dem Handy
 * (im privaten Speicher der App – andere Apps kommen da nicht ran).
 *
 * Inhalt:
 *  - trainings:   alle abgeschlossenen Trainings (eigene und von der Uhr übernommene)
 *  - aktiv:       das Training, das gerade läuft (überlebt auch einen Neustart des Handys)
 *  - plaene:      Trainingspläne mit ihren Tagen
 *  - eigeneUebungen: selbst angelegte Übungen (die fertige Liste steht in Katalog.java)
 *  - koerper:     Körperwerte (Gewicht, Körperfett, Maße)
 */
final class Daten {

    // Arten von Übungen
    static final String KRAFT = "kraft";      // kg × Wiederholungen
    static final String KOERPER = "koerper";  // Wiederholungen, optional Zusatzgewicht
    static final String HALTEN = "halten";    // Sekunden, optional Zusatzgewicht
    static final String CARDIO = "cardio";    // Minuten, Kilometer

    // ------------------------------------------------------------------ Datentypen

    static final class Uebung {
        String id;
        String name;
        String gruppe;
        String art;
        boolean eigen;
        /**
         * Anteil des Körpergewichts, der bei Körpergewichts-Übungen mitbewegt wird
         * (Klimmzüge, Dips = 1, Liegestütz ≈ 0,65, sonst 0 = nur Zusatzgewicht zählt).
         */
        double kgAnteil;

        Uebung(String id, String name, String gruppe, String art, boolean eigen) {
            this.id = id;
            this.name = name;
            this.gruppe = gruppe;
            this.art = art;
            this.eigen = eigen;
        }
    }

    /** Ein Satz. Felder, die nicht ausgefüllt sind, bleiben null. */
    static final class Satz {
        Double kg;
        Integer wdh;
        Integer sek;
        Double km;
        Double min;
        boolean fertig;
        boolean aufwaermen;
        /** Griffvariante, z. B. „Untergriff“ (null = keine Angabe) */
        String griff;

        Satz kopie() {
            Satz s = new Satz();
            s.kg = kg;
            s.wdh = wdh;
            s.sek = sek;
            s.km = km;
            s.min = min;
            s.fertig = fertig;
            s.aufwaermen = aufwaermen;
            s.griff = griff;
            return s;
        }

        /** Satz in Worten, z. B. „80 kg × 8“, „12 Wdh. (+10 kg)“, „60 s“, „30 min · 5,2 km“ */
        String text(String art) {
            switch (art) {
                case KOERPER: {
                    String t = (wdh == null ? "–" : String.valueOf(wdh)) + " Wdh.";
                    if (kg != null && kg != 0) t += " (" + (kg > 0 ? "+" : "") + Fmt.kg(kg) + ")";
                    return t;
                }
                case HALTEN: {
                    String t = (sek == null ? "–" : sek + " s");
                    if (kg != null && kg != 0) t += " (+" + Fmt.kg(kg) + ")";
                    return t;
                }
                case CARDIO: {
                    List<String> teile = new ArrayList<>();
                    if (min != null) teile.add(Fmt.zahl(min) + " min");
                    if (km != null) teile.add(Fmt.km(km));
                    return teile.isEmpty() ? "–" : String.join(" · ", teile);
                }
                default:
                    return (kg == null ? "–" : Fmt.kg(kg)) + " × " + (wdh == null ? "–" : wdh);
            }
        }

        /** true, wenn für diese Art etwas eingetragen ist */
        boolean hatWerte(String art) {
            switch (art) {
                case KOERPER: return wdh != null;
                case HALTEN: return sek != null;
                case CARDIO: return min != null || km != null;
                default: return wdh != null && kg != null;
            }
        }
    }

    /** Eine Übung innerhalb eines Trainings mit ihren Sätzen. */
    static final class Eintrag {
        String uebungId;
        final List<Satz> saetze = new ArrayList<>();
        String notiz = "";
        /** Pause nach jedem Satz in Sekunden (0 = Standard aus den Einstellungen) */
        int pause;
        /** Wiederholungsziel aus dem Plan, z. B. „8–12“ (nur zur Anzeige) */
        String ziel = "";

        /** Erledigte Arbeitssätze (Aufwärmsätze zählen nicht mit) */
        int fertigeSaetze() {
            int n = 0;
            for (Satz s : saetze) if (s.fertig && !s.aufwaermen) n++;
            return n;
        }

        int aufwaermSaetze() {
            int n = 0;
            for (Satz s : saetze) if (s.aufwaermen) n++;
            return n;
        }
    }

    /** Ein Training – entweder in der App aufgezeichnet oder von der Uhr übernommen. */
    static final class Training {
        String id = neueId();
        long start;
        long ende;
        String name = "";
        String planId = "";
        int planTag = -1;
        final List<Eintrag> eintraege = new ArrayList<>();
        String notiz = "";

        /** „app“ = in der App aufgezeichnet, „uhr“ = aus Health Connect übernommen */
        String quelle = "app";
        /** Kennung der Health-Connect-Sitzung (damit nichts doppelt übernommen wird) */
        String hcId = "";
        /** Art der Uhr-Aktivität, z. B. „Laufen“ */
        String typ = "";
        /** true, wenn die Uhr-Aktivität draußen/Ausdauer ist (Laufen, Rad …) */
        boolean ausdauer;
        double km;
        int pulsAvg;
        int pulsMax;
        int kcal;

        // Nur für das laufende Training: Pausen-Timer
        long pauseEnde;
        int pauseLaenge;

        boolean vonUhr() {
            return "uhr".equals(quelle);
        }

        long dauerMs() {
            long e = ende > 0 ? ende : System.currentTimeMillis();
            return Math.max(0, e - start);
        }

        LocalDate tag() {
            return Fmt.tag(start);
        }

        int fertigeSaetze() {
            int n = 0;
            for (Eintrag e : eintraege) n += e.fertigeSaetze();
            return n;
        }
    }

    static final class PlanUebung {
        String uebungId;
        int saetze = 3;
        String wdh = "8–12";
        /** Sekunden, 0 = Standard */
        int pause;
        /** Anzahl Aufwärmsätze vor den Arbeitssätzen */
        int aufwaermen;
        /** Standard-Griff für alle Sätze (leer = keiner) */
        String griff = "";

        PlanUebung kopie() {
            PlanUebung p = new PlanUebung();
            p.uebungId = uebungId;
            p.saetze = saetze;
            p.wdh = wdh;
            p.pause = pause;
            p.aufwaermen = aufwaermen;
            p.griff = griff;
            return p;
        }
    }

    static final class PlanTag {
        String name = "";
        final List<PlanUebung> uebungen = new ArrayList<>();
    }

    static final class Plan {
        String id = neueId();
        String name = "";
        final List<PlanTag> tage = new ArrayList<>();
        /** Welcher Tag als Nächstes dran ist */
        int naechster;

        PlanTag naechsterTag() {
            if (tage.isEmpty()) return null;
            if (naechster < 0 || naechster >= tage.size()) naechster = 0;
            return tage.get(naechster);
        }
    }

    /** Körperwerte an einem Tag. Nicht gemessene Werte bleiben null. */
    static final class Koerperwert {
        String id = neueId();
        LocalDate datum = LocalDate.now();
        Double gewicht, kfa, brust, taille, huefte, arm, bein;
    }

    // ------------------------------------------------------------------ Inhalt

    final List<Uebung> eigeneUebungen = new ArrayList<>();
    final List<Training> trainings = new ArrayList<>();
    final List<Plan> plaene = new ArrayList<>();
    final List<Koerperwert> koerper = new ArrayList<>();
    String aktiverPlan = "";
    Training aktiv;

    // ------------------------------------------------------------------ Laden/Speichern

    private static Daten instanz;
    private final File datei;

    static synchronized Daten get(Context c) {
        if (instanz == null) instanz = new Daten(c.getApplicationContext());
        return instanz;
    }

    private Daten(Context c) {
        datei = new File(c.getFilesDir(), "trainingswaechter.json");
        if (datei.exists()) {
            try {
                ausJson(new String(Files.readAllBytes(datei.toPath()), StandardCharsets.UTF_8));
            } catch (Exception e) {
                // Kaputte Datei nicht überschreiben, sondern beiseitelegen
                datei.renameTo(new File(c.getFilesDir(), "trainingswaechter-defekt-" + System.currentTimeMillis() + ".json"));
            }
        }
    }

    /** Speichert alles. Erst in eine Hilfsdatei, dann umbenennen – so geht nie etwas halb verloren. */
    synchronized void speichern() {
        try {
            File tmp = new File(datei.getParentFile(), datei.getName() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(alsJson().getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (!tmp.renameTo(datei)) {
                Files.copy(tmp.toPath(), datei.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                tmp.delete();
            }
        } catch (Exception ignored) {
        }
    }

    static String neueId() {
        return UUID.randomUUID().toString().substring(0, 12);
    }

    // ------------------------------------------------------------------ Abfragen

    /** Übung aus der fertigen Liste oder den eigenen Übungen. */
    Uebung uebung(String id) {
        Uebung k = Katalog.finde(id);
        if (k != null) return k;
        for (Uebung u : eigeneUebungen) if (u.id.equals(id)) return u;
        return new Uebung(id, "Unbekannte Übung", "Sonstiges", KRAFT, true);
    }

    /** Alle Übungen: fertige Liste + eigene, nach Namen sortiert. */
    List<Uebung> alleUebungen() {
        List<Uebung> l = new ArrayList<>(Katalog.alle());
        l.addAll(eigeneUebungen);
        Collections.sort(l, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return l;
    }

    Plan plan(String id) {
        for (Plan p : plaene) if (p.id.equals(id)) return p;
        return null;
    }

    Plan aktiverPlan() {
        Plan p = plan(aktiverPlan);
        if (p == null && !plaene.isEmpty()) {
            p = plaene.get(0);
            aktiverPlan = p.id;
        }
        return p;
    }

    /**
     * Körpergewicht an einem Tag: der letzte Wert an oder vor diesem Tag,
     * sonst der früheste danach. null, wenn nie ein Gewicht eingetragen wurde.
     */
    Double koerpergewichtAm(LocalDate tag) {
        Double danach = null;
        for (Koerperwert k : koerper) {   // neuester zuerst
            if (k.gewicht == null) continue;
            if (!k.datum.isAfter(tag)) return k.gewicht;
            danach = k.gewicht;
        }
        return danach;
    }

    /** Eigene Übung mit diesem Namen (Groß-/Kleinschreibung egal) oder null. */
    Uebung eigeneMitNamen(String name) {
        for (Uebung u : eigeneUebungen) if (u.name.equalsIgnoreCase(name.trim())) return u;
        return null;
    }

    Training training(String id) {
        for (Training t : trainings) if (t.id.equals(id)) return t;
        return null;
    }

    /** Trainings sortieren: neuestes zuerst. */
    void sortieren() {
        Collections.sort(trainings, (a, b) -> Long.compare(b.start, a.start));
        Collections.sort(koerper, (a, b) -> b.datum.compareTo(a.datum));
    }

    /** Ob eine Übung irgendwo benutzt wird (dann darf sie nicht gelöscht werden). */
    boolean wirdBenutzt(String uebungId) {
        for (Training t : trainings) for (Eintrag e : t.eintraege) if (e.uebungId.equals(uebungId)) return true;
        if (aktiv != null) for (Eintrag e : aktiv.eintraege) if (e.uebungId.equals(uebungId)) return true;
        for (Plan p : plaene) for (PlanTag d : p.tage) for (PlanUebung u : d.uebungen)
            if (u.uebungId.equals(uebungId)) return true;
        return false;
    }

    // ------------------------------------------------------------------ JSON

    String alsJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("version", 1);
            o.put("app", "trainingswaechter");
            o.put("aktiverPlan", aktiverPlan);
            JSONArray ue = new JSONArray();
            for (Uebung u : eigeneUebungen) {
                JSONObject j = new JSONObject();
                j.put("id", u.id);
                j.put("name", u.name);
                j.put("gruppe", u.gruppe);
                j.put("art", u.art);
                if (u.kgAnteil > 0) j.put("kgAnteil", u.kgAnteil);
                ue.put(j);
            }
            o.put("eigeneUebungen", ue);
            JSONArray tr = new JSONArray();
            for (Training t : trainings) tr.put(trainingJson(t));
            o.put("trainings", tr);
            if (aktiv != null) o.put("aktiv", trainingJson(aktiv));
            JSONArray pl = new JSONArray();
            for (Plan p : plaene) pl.put(planJson(p));
            o.put("plaene", pl);
            JSONArray kw = new JSONArray();
            for (Koerperwert k : koerper) {
                JSONObject j = new JSONObject();
                j.put("id", k.id);
                j.put("datum", k.datum.toString());
                putD(j, "gewicht", k.gewicht);
                putD(j, "kfa", k.kfa);
                putD(j, "brust", k.brust);
                putD(j, "taille", k.taille);
                putD(j, "huefte", k.huefte);
                putD(j, "arm", k.arm);
                putD(j, "bein", k.bein);
                kw.put(j);
            }
            o.put("koerper", kw);
            return o.toString();
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    private static void putD(JSONObject j, String k, Double v) throws JSONException {
        if (v != null) j.put(k, v.doubleValue());
    }

    private static void putI(JSONObject j, String k, Integer v) throws JSONException {
        if (v != null) j.put(k, v.intValue());
    }

    private static Double getD(JSONObject j, String k) {
        return j.has(k) && !j.isNull(k) ? j.optDouble(k) : null;
    }

    private static Integer getI(JSONObject j, String k) {
        return j.has(k) && !j.isNull(k) ? j.optInt(k) : null;
    }

    static JSONObject trainingJson(Training t) throws JSONException {
        JSONObject j = new JSONObject();
        j.put("id", t.id);
        j.put("start", t.start);
        j.put("ende", t.ende);
        j.put("name", t.name);
        j.put("planId", t.planId);
        j.put("planTag", t.planTag);
        j.put("notiz", t.notiz);
        j.put("quelle", t.quelle);
        j.put("hcId", t.hcId);
        j.put("typ", t.typ);
        j.put("ausdauer", t.ausdauer);
        j.put("km", t.km);
        j.put("pulsAvg", t.pulsAvg);
        j.put("pulsMax", t.pulsMax);
        j.put("kcal", t.kcal);
        j.put("pauseEnde", t.pauseEnde);
        j.put("pauseLaenge", t.pauseLaenge);
        JSONArray ea = new JSONArray();
        for (Eintrag e : t.eintraege) {
            JSONObject ej = new JSONObject();
            ej.put("uebung", e.uebungId);
            ej.put("notiz", e.notiz);
            ej.put("pause", e.pause);
            ej.put("ziel", e.ziel);
            JSONArray sa = new JSONArray();
            for (Satz s : e.saetze) {
                JSONObject sj = new JSONObject();
                putD(sj, "kg", s.kg);
                putI(sj, "wdh", s.wdh);
                putI(sj, "sek", s.sek);
                putD(sj, "km", s.km);
                putD(sj, "min", s.min);
                sj.put("fertig", s.fertig);
                if (s.aufwaermen) sj.put("auf", true);
                if (s.griff != null && !s.griff.isEmpty()) sj.put("griff", s.griff);
                sa.put(sj);
            }
            ej.put("saetze", sa);
            ea.put(ej);
        }
        j.put("eintraege", ea);
        return j;
    }

    static Training trainingAus(JSONObject j) {
        Training t = new Training();
        t.id = j.optString("id", neueId());
        t.start = j.optLong("start");
        t.ende = j.optLong("ende");
        t.name = j.optString("name");
        t.planId = j.optString("planId");
        t.planTag = j.optInt("planTag", -1);
        t.notiz = j.optString("notiz");
        t.quelle = j.optString("quelle", "app");
        t.hcId = j.optString("hcId");
        t.typ = j.optString("typ");
        t.ausdauer = j.optBoolean("ausdauer");
        t.km = j.optDouble("km", 0);
        t.pulsAvg = j.optInt("pulsAvg");
        t.pulsMax = j.optInt("pulsMax");
        t.kcal = j.optInt("kcal");
        t.pauseEnde = j.optLong("pauseEnde");
        t.pauseLaenge = j.optInt("pauseLaenge");
        JSONArray ea = j.optJSONArray("eintraege");
        if (ea != null) for (int i = 0; i < ea.length(); i++) {
            JSONObject ej = ea.optJSONObject(i);
            if (ej == null) continue;
            Eintrag e = new Eintrag();
            e.uebungId = ej.optString("uebung");
            e.notiz = ej.optString("notiz");
            e.pause = ej.optInt("pause");
            e.ziel = ej.optString("ziel");
            JSONArray sa = ej.optJSONArray("saetze");
            if (sa != null) for (int k = 0; k < sa.length(); k++) {
                JSONObject sj = sa.optJSONObject(k);
                if (sj == null) continue;
                Satz s = new Satz();
                s.kg = getD(sj, "kg");
                s.wdh = getI(sj, "wdh");
                s.sek = getI(sj, "sek");
                s.km = getD(sj, "km");
                s.min = getD(sj, "min");
                s.fertig = sj.optBoolean("fertig");
                s.aufwaermen = sj.optBoolean("auf");
                String g = sj.optString("griff", "");
                s.griff = g.isEmpty() ? null : g;
                e.saetze.add(s);
            }
            t.eintraege.add(e);
        }
        return t;
    }

    static JSONObject planJson(Plan p) throws JSONException {
        JSONObject j = new JSONObject();
        j.put("id", p.id);
        j.put("name", p.name);
        j.put("naechster", p.naechster);
        JSONArray ta = new JSONArray();
        for (PlanTag d : p.tage) {
            JSONObject dj = new JSONObject();
            dj.put("name", d.name);
            JSONArray ua = new JSONArray();
            for (PlanUebung u : d.uebungen) {
                JSONObject uj = new JSONObject();
                uj.put("uebung", u.uebungId);
                uj.put("saetze", u.saetze);
                uj.put("wdh", u.wdh);
                uj.put("pause", u.pause);
                if (u.aufwaermen > 0) uj.put("aufwaermen", u.aufwaermen);
                if (u.griff != null && !u.griff.isEmpty()) uj.put("griff", u.griff);
                ua.put(uj);
            }
            dj.put("uebungen", ua);
            ta.put(dj);
        }
        j.put("tage", ta);
        return j;
    }

    static Plan planAus(JSONObject j) {
        Plan p = new Plan();
        p.id = j.optString("id", neueId());
        p.name = j.optString("name");
        p.naechster = j.optInt("naechster");
        JSONArray ta = j.optJSONArray("tage");
        if (ta != null) for (int i = 0; i < ta.length(); i++) {
            JSONObject dj = ta.optJSONObject(i);
            if (dj == null) continue;
            PlanTag d = new PlanTag();
            d.name = dj.optString("name");
            JSONArray ua = dj.optJSONArray("uebungen");
            if (ua != null) for (int k = 0; k < ua.length(); k++) {
                JSONObject uj = ua.optJSONObject(k);
                if (uj == null) continue;
                PlanUebung u = new PlanUebung();
                u.uebungId = uj.optString("uebung");
                u.saetze = uj.optInt("saetze", 3);
                u.wdh = uj.optString("wdh", "8–12");
                u.pause = uj.optInt("pause");
                u.aufwaermen = Math.max(0, uj.optInt("aufwaermen"));
                u.griff = uj.optString("griff", "");
                d.uebungen.add(u);
            }
            p.tage.add(d);
        }
        return p;
    }

    private void ausJson(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        eigeneUebungen.clear();
        trainings.clear();
        plaene.clear();
        koerper.clear();
        aktiv = null;
        aktiverPlan = o.optString("aktiverPlan");
        JSONArray ue = o.optJSONArray("eigeneUebungen");
        if (ue != null) for (int i = 0; i < ue.length(); i++) {
            JSONObject j = ue.getJSONObject(i);
            Uebung u = new Uebung(j.optString("id"), j.optString("name"),
                    j.optString("gruppe", "Sonstiges"), j.optString("art", KRAFT), true);
            u.kgAnteil = j.optDouble("kgAnteil", 0);
            eigeneUebungen.add(u);
        }
        JSONArray tr = o.optJSONArray("trainings");
        if (tr != null) for (int i = 0; i < tr.length(); i++) trainings.add(trainingAus(tr.getJSONObject(i)));
        if (o.has("aktiv")) aktiv = trainingAus(o.getJSONObject("aktiv"));
        JSONArray pl = o.optJSONArray("plaene");
        if (pl != null) for (int i = 0; i < pl.length(); i++) plaene.add(planAus(pl.getJSONObject(i)));
        JSONArray kw = o.optJSONArray("koerper");
        if (kw != null) for (int i = 0; i < kw.length(); i++) {
            JSONObject j = kw.getJSONObject(i);
            Koerperwert k = new Koerperwert();
            k.id = j.optString("id", neueId());
            try {
                k.datum = LocalDate.parse(j.optString("datum"));
            } catch (Exception e) {
                k.datum = LocalDate.now();
            }
            k.gewicht = getD(j, "gewicht");
            k.kfa = getD(j, "kfa");
            k.brust = getD(j, "brust");
            k.taille = getD(j, "taille");
            k.huefte = getD(j, "huefte");
            k.arm = getD(j, "arm");
            k.bein = getD(j, "bein");
            koerper.add(k);
        }
        sortieren();
    }

    // ------------------------------------------------------------------ Pläne als Datei

    /**
     * Pläne als Datei zum Weitergeben (z. B. an Freunde oder aufs neue Handy).
     * Enthält die Pläne und die darin benutzten eigenen Übungen – keine Trainings.
     */
    String planDatei(List<Plan> liste) {
        try {
            JSONObject o = new JSONObject();
            o.put("app", "trainingswaechter");
            o.put("typ", "plaene");
            o.put("version", 1);
            JSONArray pl = new JSONArray();
            JSONArray ue = new JSONArray();
            List<String> drin = new ArrayList<>();
            for (Plan p : liste) {
                pl.put(planJson(p));
                for (PlanTag t : p.tage) for (PlanUebung u : t.uebungen) {
                    if (Katalog.finde(u.uebungId) != null || drin.contains(u.uebungId)) continue;
                    drin.add(u.uebungId);
                    Uebung e = uebung(u.uebungId);
                    JSONObject j = new JSONObject();
                    j.put("id", e.id);
                    j.put("name", e.name);
                    j.put("gruppe", e.gruppe);
                    j.put("art", e.art);
                    if (e.kgAnteil > 0) j.put("kgAnteil", e.kgAnteil);
                    ue.put(j);
                }
            }
            o.put("plaene", pl);
            o.put("eigeneUebungen", ue);
            return o.toString(2);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    /** Liest Pläne aus einer Plan-Datei oder einer kompletten Sicherung (ändert noch nichts). */
    static List<Plan> plaeneLesen(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        if (!"trainingswaechter".equals(o.optString("app"))) throw new JSONException("keine Datei vom Trainingswächter");
        JSONArray pl = o.optJSONArray("plaene");
        List<Plan> l = new ArrayList<>();
        if (pl != null) for (int i = 0; i < pl.length(); i++) l.add(planAus(pl.getJSONObject(i)));
        if (l.isEmpty()) throw new JSONException("keine Pläne");
        return l;
    }

    /**
     * Übernimmt die Pläne aus der Datei. Eigene Übungen aus der Datei werden angelegt,
     * wenn es sie noch nicht gibt (gleicher Name → vorhandene Übung wird benutzt).
     * Gibt die neu angelegten Pläne zurück.
     */
    List<Plan> plaeneImportieren(String json) throws JSONException {
        List<Plan> neu = plaeneLesen(json);
        JSONObject o = new JSONObject(json);
        java.util.Map<String, String> umbenennen = new java.util.HashMap<>();
        JSONArray ue = o.optJSONArray("eigeneUebungen");
        if (ue != null) for (int i = 0; i < ue.length(); i++) {
            JSONObject j = ue.getJSONObject(i);
            String id = j.optString("id"), name = j.optString("name").trim();
            if (id.isEmpty() || name.isEmpty() || Katalog.finde(id) != null) continue;
            Uebung gleich = null;
            for (Uebung u : eigeneUebungen) {
                if (u.id.equals(id) || u.name.equalsIgnoreCase(name)) gleich = u;
            }
            if (gleich != null) {
                umbenennen.put(id, gleich.id);
            } else {
                Uebung angelegt = new Uebung(id, name, j.optString("gruppe", "Sonstiges"), j.optString("art", KRAFT), true);
                angelegt.kgAnteil = j.optDouble("kgAnteil", 0);
                eigeneUebungen.add(angelegt);
            }
        }
        for (Plan p : neu) {
            p.id = neueId();   // nie einen vorhandenen Plan überschreiben
            p.naechster = 0;
            for (PlanTag t : p.tage) for (PlanUebung u : t.uebungen) {
                String ziel = umbenennen.get(u.uebungId);
                if (ziel != null) u.uebungId = ziel;
            }
            plaene.add(p);
        }
        speichern();
        return neu;
    }

    /** Prüft eine Sicherungsdatei und gibt die Zahl der Trainings zurück (Fehler → Exception). */
    static int pruefen(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        if (!"trainingswaechter".equals(o.optString("app"))) throw new JSONException("keine Sicherung");
        JSONArray tr = o.optJSONArray("trainings");
        return tr == null ? 0 : tr.length();
    }

    /** Ersetzt alle Daten durch die Sicherung. */
    void wiederherstellen(String json) throws JSONException {
        pruefen(json);
        ausJson(json);
        speichern();
    }
}
