package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Übernimmt frühere Trainings aus einer CSV-Datei.
 *
 * Erkannt werden die Exporte von Hevy (title, start_time, exercise_title, set_type, weight_kg, reps …)
 * und Strong (Date, Workout Name, Exercise Name, Set Order, Weight, Reps …) – und jede eigene Tabelle
 * mit ähnlichen Spaltennamen (auch deutsch: Datum, Übung, Gewicht, Wdh.).
 *
 * Ablauf: Datei lesen → Übungen zuordnen (bekannte automatisch, unbekannte fragt die App) →
 * Zusammenfassung → importieren. Trainings, die es zur selben Zeit schon gibt, werden übersprungen.
 */
final class Import {

    private Import() {}

    private static final String PREF_ZUORDNUNG = "importZuordnung";

    /** Englische Übungsnamen aus Hevy/Strong → Kennung in der App (optional „|Griff“) */
    private static final String[] NAMEN = {
            // Brust
            "Bench Press (Barbell)|bankdruecken", "Bench Press|bankdruecken", "Bench Press (Smith Machine)|bankdruecken",
            "Bench Press (Dumbbell)|bankdruecken_kh", "Dumbbell Bench Press|bankdruecken_kh",
            "Incline Bench Press (Barbell)|schraegbank", "Incline Bench Press (Smith Machine)|schraegbank",
            "Incline Bench Press (Dumbbell)|schraegbank_kh", "Incline Dumbbell Press|schraegbank_kh",
            "Decline Bench Press (Barbell)|negativbank", "Decline Bench Press (Dumbbell)|negativbank",
            "Chest Press (Machine)|brustpresse", "Iso-Lateral Chest Press (Machine)|brustpresse", "Chest Press|brustpresse",
            "Chest Fly (Machine)|butterfly", "Butterfly (Pec Deck)|butterfly", "Pec Deck (Machine)|butterfly", "Chest Fly|butterfly",
            "Chest Fly (Dumbbell)|fliegende_kh", "Dumbbell Fly|fliegende_kh", "Incline Chest Fly (Dumbbell)|fliegende_kh",
            "Cable Fly Crossovers|kabelzug_cross", "Cable Crossover|kabelzug_cross", "Cable Fly|kabelzug_cross",
            "Chest Fly (Cable)|kabelzug_cross", "Low Cable Fly Crossovers|kabelzug_cross",
            "Chest Dip|dips_brust", "Chest Dip (Weighted)|dips_brust", "Chest Dip (Assisted)|dips_brust",
            "Push Up|liegestuetz", "Push Up (Weighted)|liegestuetz", "Push-Up|liegestuetz", "Pushups|liegestuetz",
            // Rücken
            "Deadlift (Barbell)|kreuzheben", "Deadlift|kreuzheben", "Deadlift (Trap Bar)|kreuzheben",
            "Pull Up|klimmzug|Obergriff", "Pull Up (Weighted)|klimmzug|Obergriff", "Pull Up (Assisted)|klimmzug|Obergriff",
            "Pull-Up|klimmzug|Obergriff", "Wide Pull Up|klimmzug|Obergriff breit", "Neutral Grip Pull Up|klimmzug|Neutralgriff",
            "Chin Up|klimmzug_eng|Untergriff", "Chin Up (Weighted)|klimmzug_eng|Untergriff",
            "Chin Up (Assisted)|klimmzug_eng|Untergriff", "Chin-Up|klimmzug_eng|Untergriff",
            "Lat Pulldown (Cable)|latzug", "Lat Pulldown (Machine)|latzug", "Lat Pulldown|latzug",
            "Lat Pulldown - Wide Grip (Cable)|latzug|Obergriff breit",
            "Lat Pulldown - Close Grip (Cable)|latzug_eng", "Close Grip Lat Pulldown|latzug_eng",
            "Reverse Grip Lat Pulldown (Cable)|latzug|Untergriff", "Lat Pulldown - Underhand (Cable)|latzug|Untergriff",
            "Single Arm Lat Pulldown|latzug",
            "Bent Over Row (Barbell)|rudern_lh", "Bent Over Row|rudern_lh", "Barbell Row|rudern_lh",
            "Pendlay Row (Barbell)|rudern_lh", "Bent Over Row - Underhand (Barbell)|rudern_lh|Untergriff",
            "Dumbbell Row|rudern_kh", "Bent Over Row (Dumbbell)|rudern_kh", "Single Arm Dumbbell Row|rudern_kh",
            "Seated Cable Row - V Grip (Cable)|rudern_kabel|V-Griff", "Seated Cable Row - Bar Grip|rudern_kabel",
            "Seated Cable Row - Bar Wide Grip|rudern_kabel|Obergriff breit", "Seated Row (Cable)|rudern_kabel",
            "Seated Cable Row|rudern_kabel", "Cable Row|rudern_kabel",
            "Seated Row (Machine)|rudern_maschine", "Iso-Lateral Row (Machine)|rudern_maschine",
            "Iso-Lateral High Row (Machine)|rudern_maschine", "Iso-Lateral Low Row|rudern_maschine",
            "Chest Supported Row (Machine)|rudern_maschine", "Row (Machine)|rudern_maschine",
            "T Bar Row|t_bar", "T-Bar Row|t_bar",
            "Straight Arm Lat Pulldown (Cable)|ueberzuege", "Straight Arm Pulldown|ueberzuege", "Pullover (Cable)|ueberzuege",
            "Back Extension (Hyperextension)|hyperextension", "Back Extension|hyperextension",
            "Back Extension (Weighted Hyperextension)|hyperextension", "Hyperextension|hyperextension",
            // Schultern
            "Overhead Press (Barbell)|schulterdruecken", "Overhead Press|schulterdruecken",
            "Seated Overhead Press (Barbell)|schulterdruecken", "Military Press|schulterdruecken",
            "Shoulder Press (Dumbbell)|schulterdruecken_kh", "Seated Overhead Press (Dumbbell)|schulterdruecken_kh",
            "Overhead Press (Dumbbell)|schulterdruecken_kh", "Seated Shoulder Press (Dumbbell)|schulterdruecken_kh",
            "Shoulder Press (Machine)|schulterpresse", "Seated Shoulder Press (Machine)|schulterpresse",
            "Shoulder Press (Plate Loaded)|schulterpresse",
            "Arnold Press (Dumbbell)|arnold", "Arnold Press|arnold",
            "Lateral Raise (Dumbbell)|seitheben", "Lateral Raise|seitheben", "Seated Lateral Raise (Dumbbell)|seitheben",
            "Lateral Raise (Machine)|seitheben",
            "Lateral Raise (Cable)|seitheben_kabel", "Single Arm Lateral Raise (Cable)|seitheben_kabel",
            "Front Raise (Dumbbell)|frontheben", "Front Raise (Barbell)|frontheben", "Front Raise (Cable)|frontheben",
            "Front Raise (Plate)|frontheben",
            "Rear Delt Reverse Fly (Machine)|reverse_fly", "Rear Delt Reverse Fly (Dumbbell)|reverse_fly",
            "Rear Delt Reverse Fly (Cable)|reverse_fly", "Reverse Fly (Dumbbell)|reverse_fly", "Reverse Fly|reverse_fly",
            "Face Pull|face_pull", "Face Pull (Cable)|face_pull",
            "Upright Row (Barbell)|aufrechtes_rudern", "Upright Row (Cable)|aufrechtes_rudern",
            "Upright Row (Dumbbell)|aufrechtes_rudern",
            "Shrug (Barbell)|shrugs", "Shrug (Dumbbell)|shrugs", "Shrug (Machine)|shrugs", "Shrug (Smith Machine)|shrugs",
            // Bizeps
            "Bicep Curl (Barbell)|curl_lh", "Biceps Curl (Barbell)|curl_lh", "EZ Bar Biceps Curl|curl_lh",
            "Bicep Curl (EZ Bar)|curl_lh", "Barbell Curl|curl_lh",
            "Bicep Curl (Dumbbell)|curl_kh", "Biceps Curl (Dumbbell)|curl_kh", "Dumbbell Curl|curl_kh",
            "Incline Curl (Dumbbell)|curl_kh", "Seated Incline Curl (Dumbbell)|curl_kh",
            "Hammer Curl (Dumbbell)|hammer", "Hammer Curl|hammer", "Hammer Curl (Cable)|hammer",
            "Preacher Curl (Barbell)|scott", "Preacher Curl (Dumbbell)|scott", "Preacher Curl (Machine)|scott",
            "Preacher Curl|scott", "Bicep Curl (Machine)|scott",
            "Bicep Curl (Cable)|curl_kabel", "Biceps Curl (Cable)|curl_kabel", "Cable Curl|curl_kabel",
            "Concentration Curl|konzentration", "Concentration Curl (Dumbbell)|konzentration",
            "Reverse Curl (Barbell)|curl_lh|Obergriff",
            // Trizeps
            "Triceps Pushdown|trizeps_kabel", "Triceps Pushdown (Cable - Straight Bar)|trizeps_kabel",
            "Tricep Pushdown|trizeps_kabel", "Triceps Pushdown (Cable)|trizeps_kabel",
            "Triceps Rope Pushdown|trizeps_seil", "Tricep Rope Pushdown|trizeps_seil", "Rope Pushdown|trizeps_seil",
            "Skullcrusher (Barbell)|french_press", "Skullcrusher (Dumbbell)|french_press", "Skull Crusher|french_press",
            "Lying Triceps Extension (Barbell)|french_press",
            "Overhead Triceps Extension (Cable)|trizeps_ueberkopf", "Triceps Extension (Dumbbell)|trizeps_ueberkopf",
            "Overhead Triceps Extension (Dumbbell)|trizeps_ueberkopf", "Triceps Extension (Cable)|trizeps_ueberkopf",
            "Bench Press - Close Grip (Barbell)|enges_bankdruecken", "Close Grip Bench Press|enges_bankdruecken",
            "Triceps Dip|dips", "Triceps Dip (Weighted)|dips", "Triceps Dip (Assisted)|dips", "Dips|dips", "Dip|dips",
            "Bench Dip|dips",
            "Triceps Kickback (Dumbbell)|kickbacks", "Triceps Kickback (Cable)|kickbacks", "Tricep Kickback|kickbacks",
            // Beine
            "Squat (Barbell)|kniebeuge", "Squat|kniebeuge", "Back Squat|kniebeuge", "Squat (Smith Machine)|kniebeuge",
            "Front Squat (Barbell)|frontkniebeuge", "Front Squat|frontkniebeuge",
            "Leg Press (Machine)|beinpresse", "Leg Press|beinpresse", "Leg Press Horizontal (Machine)|beinpresse",
            "Single Leg Press (Machine)|beinpresse",
            "Hack Squat (Machine)|hackenschmidt", "Hack Squat|hackenschmidt",
            "Leg Extension (Machine)|beinstrecker", "Leg Extension|beinstrecker", "Single Leg Extension|beinstrecker",
            "Lying Leg Curl (Machine)|beinbeuger", "Lying Leg Curl|beinbeuger", "Leg Curl|beinbeuger",
            "Seated Leg Curl (Machine)|beinbeuger_sitz", "Seated Leg Curl|beinbeuger_sitz",
            "Romanian Deadlift (Barbell)|rumaenisch", "Romanian Deadlift (Dumbbell)|rumaenisch",
            "Romanian Deadlift|rumaenisch", "Stiff Leg Deadlift|rumaenisch",
            "Glute Ham Raise|glute_ham_raise",
            "Lunge (Dumbbell)|ausfallschritte", "Lunge (Barbell)|ausfallschritte", "Lunge|ausfallschritte",
            "Walking Lunge (Dumbbell)|ausfallschritte", "Walking Lunge|ausfallschritte", "Reverse Lunge|ausfallschritte",
            "Bulgarian Split Squat|bulgarisch", "Bulgarian Split Squat (Dumbbell)|bulgarisch", "Split Squat|bulgarisch",
            "Goblet Squat|goblet", "Goblet Squat (Kettlebell)|goblet", "Goblet Squat (Dumbbell)|goblet",
            "Hip Adduction (Machine)|adduktoren", "Hip Adduction|adduktoren",
            "Hip Abduction (Machine)|abduktoren", "Hip Abduction|abduktoren",
            "Squat (Bodyweight)|kniebeuge_kg", "Bodyweight Squat|kniebeuge_kg", "Air Squats|kniebeuge_kg",
            // Po
            "Hip Thrust (Barbell)|hip_thrust", "Hip Thrust|hip_thrust", "Hip Thrust (Machine)|hip_thrust",
            "Hip Thrust (Smith Machine)|hip_thrust",
            "Glute Bridge|glute_bridge", "Glute Kickback (Cable)|kickback_kabel", "Glute Kickback (Machine)|kickback_kabel",
            "Cable Kickback|kickback_kabel",
            // Waden
            "Standing Calf Raise (Machine)|wadenheben_stehend", "Standing Calf Raise|wadenheben_stehend",
            "Standing Calf Raise (Dumbbell)|wadenheben_stehend", "Standing Calf Raise (Smith Machine)|wadenheben_stehend",
            "Calf Raise|wadenheben_stehend",
            "Seated Calf Raise (Machine)|wadenheben_sitzend", "Seated Calf Raise|wadenheben_sitzend",
            "Calf Press (Machine)|wadenheben_presse", "Calf Press on Leg Press|wadenheben_presse",
            "Calf Extension (Machine)|wadenheben_presse",
            // Bauch
            "Crunch|crunch", "Crunch (Weighted)|crunch", "Crunches|crunch",
            "Cable Crunch|crunch_kabel", "Kneeling Cable Crunch|crunch_kabel",
            "Crunch (Machine)|crunch_maschine", "Ab Crunch Machine|crunch_maschine",
            "Hanging Leg Raise|beinheben", "Hanging Knee Raise|beinheben", "Leg Raise Parallel Bars|beinheben",
            "Russian Twist (Weighted)|russian_twist", "Russian Twist (Bodyweight)|russian_twist", "Russian Twist|russian_twist",
            "Ab Wheel|ab_roller", "Ab Wheel Rollout|ab_roller",
            "Plank|plank", "Side Plank|seitstuetz", "Mountain Climber|mountain_climber", "Mountain Climbers|mountain_climber",
            // Ganzkörper
            "Burpee|burpees", "Burpees|burpees", "Kettlebell Swing|kettlebell_swing", "Farmers Walk|farmers_walk",
            "Farmer's Walk|farmers_walk", "Thruster (Barbell)|thruster", "Thruster (Dumbbell)|thruster",
            "Power Clean|umsetzen", "Clean|umsetzen", "Jumping Jack|hampelmann", "Jumping Jacks|hampelmann",
            // Cardio
            "Treadmill|laufband", "Running|laufband", "Treadmill Running|laufband",
            "Cycling|ergometer", "Stationary Bike|ergometer", "Spinning|ergometer", "Bike|ergometer",
            "Elliptical Trainer|crosstrainer", "Elliptical|crosstrainer",
            "Rowing Machine|rudergeraet", "Rowing|rudergeraet", "Rowing (Machine)|rudergeraet",
            "Stair Machine|stepper", "Stair Climber|stepper", "Stairmaster|stepper", "Jump Rope|seilspringen",
    };

    private static Map<String, String> namen;

    /** Name vereinfachen: klein, nur Buchstaben und Ziffern („Pull Up (Weighted)“ → „pullupweighted“) */
    static String schluessel(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9äöüß]", "");
    }

    private static synchronized Map<String, String> namen() {
        if (namen != null) return namen;
        namen = new HashMap<>();
        for (String z : NAMEN) {
            int p = z.indexOf('|');
            namen.put(schluessel(z.substring(0, p)), z.substring(p + 1));
        }
        for (Daten.Uebung u : Katalog.alle()) {
            String k = schluessel(u.name);
            if (!namen.containsKey(k)) namen.put(k, u.id);
        }
        return namen;
    }

    // ------------------------------------------------------------------ Gelesene Daten

    /** Ein Satz aus der Datei, noch ohne Übungsart */
    private static final class RohSatz {
        String uebung;
        boolean aufwaermen;
        Double kg;
        Integer wdh;
        Double km;
        Integer sek;
        String notiz = "";
    }

    private static final class RohTraining {
        long start, ende;
        String name = "", notiz = "";
        final List<RohSatz> saetze = new ArrayList<>();
    }

    /** Eine Übung aus der Datei und wohin sie gehört */
    private static final class Ziel {
        final String name;
        String id;      // Kennung in der App, null = als neue eigene Übung anlegen
        String griff;
        boolean kg, wdh, km, sek;   // welche Werte in der Datei vorkommen
        boolean kgUndWdh;

        Ziel(String name) {
            this.name = name;
        }
    }

    private static final class Ergebnis {
        final List<RohTraining> trainings = new ArrayList<>();
        final LinkedHashMap<String, Ziel> uebungen = new LinkedHashMap<>();
        int fehlerhaft;
    }

    // ------------------------------------------------------------------ Ablauf

    static void start(MainActivity a, String text) {
        Ergebnis r;
        try {
            r = lesen(text);
        } catch (Exception e) {
            r = null;
        }
        if (r == null || r.trainings.isEmpty()) {
            new AlertDialog.Builder(a)
                    .setTitle("Keine Trainings gefunden")
                    .setMessage("Die Datei sieht nicht wie ein Trainings-Export aus.\n\n"
                            + "Erwartet wird eine CSV-Datei mit Spalten für Datum, Übung, Gewicht und Wiederholungen – "
                            + "so wie der Export von Hevy oder Strong.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        zuordnen(a, r);
        boolean offen = false;
        for (Ziel z : r.uebungen.values()) if (z.id == null) offen = true;
        if (offen) zuordnungZeigen(a, r);
        else zusammenfassung(a, r);
    }

    /** Bekannte Übungen automatisch zuordnen (gespeicherte Zuordnung → Namensliste → eigene Übungen). */
    private static void zuordnen(MainActivity a, Ergebnis r) {
        Daten d = a.daten;
        JSONObject gemerkt;
        try {
            gemerkt = new JSONObject(a.prefs.getString(PREF_ZUORDNUNG, "{}"));
        } catch (Exception e) {
            gemerkt = new JSONObject();
        }
        for (Ziel z : r.uebungen.values()) {
            String k = schluessel(z.name);
            String id = gemerkt.optString(k, "");
            if (!id.isEmpty() && existiert(d, id)) {
                z.id = id;
                continue;
            }
            String treffer = namen().get(k);
            if (treffer == null) {
                // „Pull Up (Weighted)“ / „(Assisted)“ → wie „Pull Up“
                String ohne = schluessel(z.name.replaceAll("(?i)\\s*\\((weighted|assisted|bodyweight)\\)", ""));
                treffer = namen().get(ohne);
            }
            if (treffer != null) {
                String[] t = treffer.split("\\|");
                z.id = t[0];
                z.griff = t.length > 1 ? t[1] : null;
                continue;
            }
            Daten.Uebung eigen = d.eigeneMitNamen(z.name);
            if (eigen != null) z.id = eigen.id;
        }
    }

    private static boolean existiert(Daten d, String id) {
        if (Katalog.finde(id) != null) return true;
        for (Daten.Uebung u : d.eigeneUebungen) if (u.id.equals(id)) return true;
        return false;
    }

    /** Unbekannte Übungen: Liste zum Zuordnen (Standard: als eigene Übung anlegen). */
    private static void zuordnungZeigen(MainActivity a, Ergebnis r) {
        Context c = a;
        LinearLayout box = Ui.spalte(c);
        int p = Ui.dp(c, 20);
        box.setPadding(p, Ui.dp(c, 4), p, 0);
        TextView h = Ui.hinweis(c, "Diese Übungen kennt die App nicht. Tippe eine an, um sie einer Übung aus der Liste "
                + "zuzuordnen – sonst wird sie als eigene Übung angelegt.");
        h.setPadding(0, 0, 0, Ui.dp(c, 8));
        box.addView(h);
        LinearLayout liste = Ui.spalte(c);
        box.addView(liste, Ui.breit());
        final List<Ziel> offen = new ArrayList<>();
        for (Ziel z : r.uebungen.values()) if (z.id == null) offen.add(z);
        final Runnable[] fuellen = new Runnable[1];
        fuellen[0] = () -> {
            liste.removeAllViews();
            for (Ziel z : offen) {
                boolean neu = z.id == null;
                String ziel = neu ? "→ Neue eigene Übung (" + artName(artVon(z)) + ")" : "→ " + a.daten.uebung(z.id).name;
                LinearLayout zeile = Ui.listenZeile(liste, null, z.name, ziel,
                        neu ? R.color.text_secondary : R.color.primary, "›", R.color.text_secondary);
                zeile.setBackgroundResource(R.drawable.bg_row);
                zeile.setOnClickListener(v -> {
                    String[] punkte = {"Übung aus der Liste wählen …", "Als neue eigene Übung anlegen"};
                    new AlertDialog.Builder(c)
                            .setTitle(z.name)
                            .setItems(punkte, (dlg, w) -> {
                                if (w == 0) {
                                    UebungsWahl.zeigen(a, "„" + z.name + "“ ist …", u -> {
                                        z.id = u.id;
                                        z.griff = null;
                                        fuellen[0].run();
                                    });
                                } else {
                                    z.id = null;
                                    fuellen[0].run();
                                }
                            })
                            .show();
                });
            }
        };
        fuellen[0].run();
        ScrollView scroll = new ScrollView(c);
        scroll.addView(box);
        new AlertDialog.Builder(c)
                .setTitle(Fmt.anzahl(offen.size(), "unbekannte Übung", "unbekannte Übungen"))
                .setView(scroll)
                .setPositiveButton("Weiter", (dlg, w) -> zusammenfassung(a, r))
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private static String artVon(Ziel z) {
        if (z.km) return Daten.CARDIO;
        if (z.kgUndWdh) return Daten.KRAFT;
        if (z.wdh) return Daten.KOERPER;
        if (z.sek) return Daten.HALTEN;
        return Daten.KRAFT;
    }

    private static String artName(String art) {
        switch (art) {
            case Daten.KOERPER: return "Körpergewicht";
            case Daten.HALTEN: return "Halten";
            case Daten.CARDIO: return "Cardio";
            default: return "Kraft";
        }
    }

    /** Baut die Trainings, zeigt die Zusammenfassung und importiert nach Bestätigung. */
    private static void zusammenfassung(MainActivity a, Ergebnis r) {
        Daten d = a.daten;
        // Neue eigene Übungen (erst beim Importieren wirklich anlegen)
        final Map<Ziel, Daten.Uebung> neue = new LinkedHashMap<>();
        for (Ziel z : r.uebungen.values()) {
            if (z.id != null) continue;
            Daten.Uebung u = new Daten.Uebung("eigen_" + Daten.neueId(), z.name.trim(), "Sonstiges", artVon(z), true);
            String k = schluessel(z.name);
            if (k.contains("pullup") || k.contains("chinup") || k.contains("dip") || k.contains("klimmz")) u.kgAnteil = 1;
            neue.put(z, u);
        }

        final List<Daten.Training> fertig = new ArrayList<>();
        int doppelt = 0, saetze = 0;
        LocalDate von = null, bis = null;
        for (RohTraining rt : r.trainings) {
            if (schonDa(d, rt.start)) {
                doppelt++;
                continue;
            }
            Daten.Training t = new Daten.Training();
            t.start = rt.start;
            t.ende = rt.ende > rt.start ? rt.ende : rt.start + 60 * 60000L;
            t.name = rt.name.isEmpty() ? "Training" : rt.name;
            t.notiz = rt.notiz;
            Daten.Eintrag e = null;
            String letzteUebung = null;
            for (RohSatz rs : rt.saetze) {
                Ziel z = r.uebungen.get(rs.uebung);
                Daten.Uebung u = z.id != null ? d.uebung(z.id) : neue.get(z);
                Daten.Satz s = satz(rs, u.art, schluessel(rs.uebung).contains("assisted"));
                if (s == null) continue;
                s.griff = z.griff;
                if (e == null || !rs.uebung.equals(letzteUebung)) {
                    e = new Daten.Eintrag();
                    e.uebungId = u.id;
                    t.eintraege.add(e);
                    letzteUebung = rs.uebung;
                }
                if (e.notiz.isEmpty() && !rs.notiz.isEmpty()) e.notiz = rs.notiz;
                e.saetze.add(s);
                saetze++;
            }
            if (t.eintraege.isEmpty()) continue;
            fertig.add(t);
            LocalDate tag = t.tag();
            if (von == null || tag.isBefore(von)) von = tag;
            if (bis == null || tag.isAfter(bis)) bis = tag;
        }

        if (fertig.isEmpty()) {
            new AlertDialog.Builder(a)
                    .setTitle("Nichts Neues")
                    .setMessage(doppelt > 0 ? "Alle " + Fmt.anzahl(doppelt, "Training ist", "Trainings sind")
                            + " schon in der App." : "In der Datei wurden keine verwertbaren Sätze gefunden.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        // Nur die eigenen Übungen anlegen, die wirklich vorkommen
        java.util.Set<String> benutzt = new java.util.HashSet<>();
        for (Daten.Training t : fertig) for (Daten.Eintrag e : t.eintraege) benutzt.add(e.uebungId);
        for (Iterator<Map.Entry<Ziel, Daten.Uebung>> it = neue.entrySet().iterator(); it.hasNext(); ) {
            if (!benutzt.contains(it.next().getValue().id)) it.remove();
        }

        StringBuilder b = new StringBuilder();
        b.append(Fmt.anzahl(fertig.size(), "Training", "Trainings")).append(" mit ")
                .append(Fmt.anzahl(saetze, "Satz", "Sätzen")).append('\n');
        b.append("Zeitraum: ").append(Fmt.datum(von));
        if (!von.equals(bis)) b.append(" – ").append(Fmt.datum(bis));
        b.append('\n');
        if (!neue.isEmpty()) b.append("Neue eigene Übungen: ").append(neue.size()).append('\n');
        if (doppelt > 0) b.append(Fmt.anzahl(doppelt, "Training ist", "Trainings sind")).append(" schon da und werden übersprungen.\n");
        if (r.fehlerhaft > 0) b.append(Fmt.anzahl(r.fehlerhaft, "Zeile", "Zeilen")).append(" ohne lesbares Datum ignoriert.\n");
        b.append("\nDeine vorhandenen Trainings bleiben unverändert.");

        new AlertDialog.Builder(a)
                .setTitle("Trainings importieren?")
                .setMessage(b.toString())
                .setPositiveButton("Importieren", (dlg, w) -> {
                    d.eigeneUebungen.addAll(neue.values());
                    d.trainings.addAll(fertig);
                    d.sortieren();
                    d.speichern();
                    merken(a, r, neue);
                    a.toast(Fmt.anzahl(fertig.size(), "Training", "Trainings") + " importiert.");
                    a.neuZeichnen();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    /** Zuordnungen merken, damit ein späterer Import (z. B. neuere Hevy-Daten) nicht wieder fragt. */
    private static void merken(MainActivity a, Ergebnis r, Map<Ziel, Daten.Uebung> neue) {
        try {
            JSONObject o = new JSONObject(a.prefs.getString(PREF_ZUORDNUNG, "{}"));
            for (Ziel z : r.uebungen.values()) {
                String k = schluessel(z.name);
                if (namen().containsKey(k)) continue;   // findet die App ohnehin
                String id = z.id != null ? z.id : (neue.containsKey(z) ? neue.get(z).id : null);
                if (id != null) o.put(k, id);
            }
            a.prefs.edit().putString(PREF_ZUORDNUNG, o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    /** Gibt es schon ein Training (nicht von der Uhr), das innerhalb von 2 Minuten anfing? */
    private static boolean schonDa(Daten d, long start) {
        for (Daten.Training t : d.trainings) {
            if (!t.vonUhr() && Math.abs(t.start - start) < 2 * 60000L) return true;
        }
        return false;
    }

    /** Satz aus der Datei in einen Satz der App umwandeln (null, wenn nichts Brauchbares drinsteht). */
    private static Daten.Satz satz(RohSatz r, String art, boolean unterstuetzt) {
        Daten.Satz s = new Daten.Satz();
        s.fertig = true;
        s.aufwaermen = r.aufwaermen;
        switch (art) {
            case Daten.KOERPER:
                s.wdh = r.wdh;
                if (r.kg != null && r.kg != 0) s.kg = unterstuetzt ? -Math.abs(r.kg) : r.kg;
                break;
            case Daten.HALTEN:
                s.sek = r.sek;
                if (r.kg != null && r.kg > 0) s.kg = r.kg;
                break;
            case Daten.CARDIO:
                if (r.sek != null && r.sek > 0) s.min = Math.round(r.sek / 6.0) / 10.0;
                if (r.km != null && r.km > 0) s.km = r.km;
                break;
            default:
                s.wdh = r.wdh;
                s.kg = r.kg != null ? r.kg : (r.wdh != null ? 0.0 : null);
        }
        return s.hatWerte(art) ? s : null;
    }

    // ------------------------------------------------------------------ Datei lesen

    private static Ergebnis lesen(String text) {
        if (text.startsWith("﻿")) text = text.substring(1);
        char trenner = trenner(text);
        List<List<String>> zeilen = csv(text, trenner);
        if (zeilen.size() < 2) return null;
        List<String> kopf = zeilen.get(0);
        Map<String, Integer> spalten = new HashMap<>();
        for (int i = 0; i < kopf.size(); i++) {
            String k = kopf.get(i).trim().toLowerCase(Locale.ROOT).replace("\"", "");
            if (!spalten.containsKey(k)) spalten.put(k, i);
        }
        int cTitel = spalte(spalten, "title", "workout name", "workout_name", "training", "name");
        int cStart = spalte(spalten, "start_time", "date", "datum", "start", "start time");
        int cEnde = spalte(spalten, "end_time", "end time", "ende", "end");
        int cDauer = spalte(spalten, "duration", "dauer", "workout duration");
        int cBeschr = spalte(spalten, "description", "workout notes", "trainingsnotiz");
        int cUebung = spalte(spalten, "exercise_title", "exercise name", "exercise", "übung", "uebung");
        int cNotiz = spalte(spalten, "exercise_notes", "notes", "notiz");
        int cTyp = spalte(spalten, "set_type", "set order", "set_order", "satztyp", "typ");
        int cKg = spalte(spalten, "weight_kg", "weight", "kg", "gewicht", "gewicht (kg)");
        int cLbs = spalte(spalten, "weight_lbs", "lbs");
        int cKgEinheit = spalte(spalten, "weight unit", "weight_unit");
        int cWdh = spalte(spalten, "reps", "wdh", "wdh.", "wiederholungen");
        int cKm = spalte(spalten, "distance_km", "distance", "km", "strecke");
        int cMeilen = spalte(spalten, "distance_miles", "miles");
        int cKmEinheit = spalte(spalten, "distance unit", "distance_unit");
        int cSek = spalte(spalten, "duration_seconds", "seconds", "sekunden", "sek", "sek.");
        if (cStart < 0 || cUebung < 0) return null;

        Ergebnis r = new Ergebnis();
        LinkedHashMap<String, RohTraining> trainings = new LinkedHashMap<>();
        for (int i = 1; i < zeilen.size(); i++) {
            List<String> z = zeilen.get(i);
            String uebung = feld(z, cUebung).trim();
            if (uebung.isEmpty()) continue;
            String startText = feld(z, cStart).trim();
            Long start = zeit(startText);
            if (start == null) {
                r.fehlerhaft++;
                continue;
            }
            String titel = feld(z, cTitel).trim();
            String schl = startText + "\u0001" + titel;
            RohTraining t = trainings.get(schl);
            if (t == null) {
                t = new RohTraining();
                t.start = start;
                t.name = titel;
                t.notiz = feld(z, cBeschr).trim();
                Long ende = zeit(feld(z, cEnde).trim());
                if (ende != null) t.ende = ende;
                else {
                    Long dauer = dauerSek(feld(z, cDauer));
                    if (dauer != null && dauer > 0) t.ende = start + dauer * 1000;
                }
                trainings.put(schl, t);
            }
            RohSatz s = new RohSatz();
            s.uebung = uebung;
            String typ = feld(z, cTyp).trim().toLowerCase(Locale.ROOT);
            s.aufwaermen = typ.equals("warmup") || typ.equals("warm up") || typ.equals("w") || typ.startsWith("aufw");
            Double kg = zahl(feld(z, cKg));
            if (kg != null && cKgEinheit >= 0 && feld(z, cKgEinheit).trim().toLowerCase(Locale.ROOT).startsWith("lb")) {
                kg = kg * 0.45359237;
            }
            if (kg == null) {
                Double lbs = zahl(feld(z, cLbs));
                if (lbs != null) kg = lbs * 0.45359237;
            }
            if (kg != null) kg = Math.round(kg * 100) / 100.0;
            s.kg = kg;
            Double wdh = zahl(feld(z, cWdh));
            s.wdh = wdh == null || wdh <= 0 ? null : (int) Math.round(wdh);
            Double km = zahl(feld(z, cKm));
            if (km != null && cKmEinheit >= 0) {
                String eh = feld(z, cKmEinheit).trim().toLowerCase(Locale.ROOT);
                if (eh.startsWith("mi")) km = km * 1.609344;
                else if (eh.equals("m")) km = km / 1000;
            }
            if (km == null) {
                Double mi = zahl(feld(z, cMeilen));
                if (mi != null) km = mi * 1.609344;
            }
            s.km = km == null || km <= 0 ? null : Math.round(km * 100) / 100.0;
            Double sek = zahl(feld(z, cSek));
            s.sek = sek == null || sek <= 0 ? null : (int) Math.round(sek);
            s.notiz = feld(z, cNotiz).trim();
            t.saetze.add(s);

            Ziel ziel = r.uebungen.get(uebung);
            if (ziel == null) {
                ziel = new Ziel(uebung);
                r.uebungen.put(uebung, ziel);
            }
            if (s.kg != null && s.kg != 0) ziel.kg = true;
            if (s.wdh != null) ziel.wdh = true;
            if (s.km != null) ziel.km = true;
            if (s.sek != null) ziel.sek = true;
            if (s.kg != null && s.kg > 0 && s.wdh != null) ziel.kgUndWdh = true;
        }
        r.trainings.addAll(trainings.values());
        return r;
    }

    private static int spalte(Map<String, Integer> spalten, String... namen) {
        for (String n : namen) {
            Integer i = spalten.get(n);
            if (i != null) return i;
        }
        return -1;
    }

    private static String feld(List<String> z, int i) {
        return i >= 0 && i < z.size() ? z.get(i) : "";
    }

    /** Zahl mit Punkt oder Komma („82.5“, „82,5“) */
    private static Double zahl(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty()) return null;
        if (s.contains(",") && !s.contains(".")) s = s.replace(',', '.');
        else s = s.replace(",", "");
        try {
            double v = Double.parseDouble(s);
            return Double.isNaN(v) || Double.isInfinite(v) ? null : v;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Dauer wie „1h 5m“, „45m“, „1:05:00“ oder „3900“ (Sekunden) in Sekunden */
    private static Long dauerSek(String s) {
        if (s == null) return null;
        s = s.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return null;
        Matcher m = Pattern.compile("^(\\d+):(\\d{2})(?::(\\d{2}))?$").matcher(s);
        if (m.matches()) {
            long a = Long.parseLong(m.group(1)), b = Long.parseLong(m.group(2));
            return m.group(3) == null ? a * 60 + b : a * 3600 + b * 60 + Long.parseLong(m.group(3));
        }
        if (s.matches("^\\d+(\\.\\d+)?$")) {
            double v = Double.parseDouble(s);
            return Math.round(v < 600 ? v * 60 : v);   // kleine Zahlen = Minuten
        }
        long sek = 0;
        boolean gefunden = false;
        Matcher t = Pattern.compile("(\\d+)\\s*(h|std|m|min|s|sek)").matcher(s);
        while (t.find()) {
            gefunden = true;
            long v = Long.parseLong(t.group(1));
            String e = t.group(2);
            if (e.startsWith("h") || e.startsWith("std")) sek += v * 3600;
            else if (e.startsWith("m")) sek += v * 60;
            else sek += v;
        }
        return gefunden ? sek : null;
    }

    private static final Pattern ISO = Pattern.compile(
            "^(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[ T](\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?.*$");
    private static final Pattern TAG_MONAT = Pattern.compile(
            "^(\\d{1,2})\\.?\\s+([A-Za-zÄÖÜäöü]+)\\.?\\s+(\\d{4}),?\\s*(?:(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s*([AaPp]\\.?[Mm]\\.?)?)?.*$");
    private static final Pattern MONAT_TAG = Pattern.compile(
            "^([A-Za-z]+)\\.?\\s+(\\d{1,2}),?\\s+(\\d{4}),?\\s*(?:(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s*([AaPp]\\.?[Mm]\\.?)?)?.*$");
    private static final Pattern DEUTSCH = Pattern.compile(
            "^(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2,4}),?\\s*(?:(\\d{1,2}):(\\d{2}))?.*$");

    /** Datum/Uhrzeit aus den üblichen Schreibweisen lesen (Ortszeit), null wenn unlesbar. */
    static Long zeit(String s) {
        if (s == null || s.isEmpty()) return null;
        // ISO mit Zeitzone, z. B. 2024-01-15T10:00:00Z
        if (s.matches(".*T.*(Z|[+-]\\d{2}:?\\d{2})$")) {
            try {
                return OffsetDateTime.parse(s).toInstant().toEpochMilli();
            } catch (Exception ignored) {
            }
            try {
                return Instant.parse(s).toEpochMilli();
            } catch (Exception ignored) {
            }
        }
        try {
            Matcher m = ISO.matcher(s);
            if (m.matches()) return lokal(int1(m, 1), int1(m, 2), int1(m, 3), m.group(4), m.group(5), m.group(6), null);
            m = TAG_MONAT.matcher(s);
            if (m.matches()) {
                int monat = monat(m.group(2));
                if (monat > 0) return lokal(int1(m, 3), monat, int1(m, 1), m.group(4), m.group(5), null, m.group(6));
            }
            m = MONAT_TAG.matcher(s);
            if (m.matches()) {
                int monat = monat(m.group(1));
                if (monat > 0) return lokal(int1(m, 3), monat, int1(m, 2), m.group(4), m.group(5), null, m.group(6));
            }
            m = DEUTSCH.matcher(s);
            if (m.matches()) {
                int jahr = int1(m, 3);
                if (jahr < 100) jahr += 2000;
                return lokal(jahr, int1(m, 2), int1(m, 1), m.group(4), m.group(5), null, null);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static int int1(Matcher m, int g) {
        return Integer.parseInt(m.group(g));
    }

    private static long lokal(int jahr, int monat, int tag, String std, String min, String sek, String ampm) {
        int h = std == null ? 12 : Integer.parseInt(std);
        int mi = min == null ? 0 : Integer.parseInt(min);
        int se = sek == null ? 0 : Integer.parseInt(sek);
        if (ampm != null) {
            boolean pm = ampm.toLowerCase(Locale.ROOT).startsWith("p");
            if (pm && h < 12) h += 12;
            if (!pm && h == 12) h = 0;
        }
        return LocalDateTime.of(jahr, monat, tag, h, mi, se).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** Monatsname englisch oder deutsch („Jan“, „Mär“, „Oct“, „Dez“ …) → 1–12, sonst 0 */
    private static int monat(String s) {
        String m = s.toLowerCase(Locale.ROOT);
        if (m.length() < 3) return 0;
        m = m.substring(0, 3);
        switch (m) {
            case "jan": case "jän": return 1;
            case "feb": return 2;
            case "mar": case "mär": case "mrz": return 3;
            case "apr": return 4;
            case "may": case "mai": return 5;
            case "jun": return 6;
            case "jul": return 7;
            case "aug": return 8;
            case "sep": return 9;
            case "oct": case "okt": return 10;
            case "nov": return 11;
            case "dec": case "dez": return 12;
            default: return 0;
        }
    }

    /** Trennzeichen der ersten Zeile erkennen: Komma, Semikolon oder Tab */
    private static char trenner(String text) {
        int komma = 0, semi = 0, tab = 0;
        boolean inAnf = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '"') inAnf = !inAnf;
            else if (!inAnf) {
                if (ch == '\n') break;
                if (ch == ',') komma++;
                else if (ch == ';') semi++;
                else if (ch == '\t') tab++;
            }
        }
        if (semi > komma && semi >= tab) return ';';
        if (tab > komma) return '\t';
        return ',';
    }

    /** Einfacher CSV-Leser (Anführungszeichen, "" als Zeichen, Zeilenumbrüche in Feldern). */
    static List<List<String>> csv(String text, char trenner) {
        List<List<String>> zeilen = new ArrayList<>();
        List<String> zeile = new ArrayList<>();
        StringBuilder feld = new StringBuilder();
        boolean inAnf = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (inAnf) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        feld.append('"');
                        i++;
                    } else {
                        inAnf = false;
                    }
                } else {
                    feld.append(ch);
                }
            } else if (ch == '"') {
                inAnf = true;
            } else if (ch == trenner) {
                zeile.add(feld.toString());
                feld.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                zeile.add(feld.toString());
                feld.setLength(0);
                if (!(zeile.size() == 1 && zeile.get(0).isEmpty())) zeilen.add(zeile);
                zeile = new ArrayList<>();
            } else {
                feld.append(ch);
            }
        }
        if (feld.length() > 0 || !zeile.isEmpty()) {
            zeile.add(feld.toString());
            zeilen.add(zeile);
        }
        return zeilen;
    }
}
