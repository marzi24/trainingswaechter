package de.marcel.trainingswaechter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die fertige Übungsliste. Jede Übung hat eine feste Kennung (z. B. „bankdruecken“),
 * damit Trainings und Pläne sie auch nach einem Update wiederfinden.
 *
 * Format pro Zeile: Kennung | Name | Muskelgruppe | Art
 * Art: k = Kraft (kg × Wdh.), kg = Körpergewicht (Wdh.), h = Halten (Sekunden), c = Cardio
 */
final class Katalog {

    private Katalog() {}

    /** Reihenfolge der Muskelgruppen in der Auswahl */
    static final String[] GRUPPEN = {"Brust", "Rücken", "Schultern", "Bizeps", "Trizeps", "Beine", "Po",
            "Waden", "Bauch", "Ganzkörper", "Cardio", "Sonstiges"};

    private static final String[] LISTE = {
            // Brust
            "bankdruecken|Bankdrücken (Langhantel)|Brust|k",
            "bankdruecken_kh|Bankdrücken (Kurzhantel)|Brust|k",
            "schraegbank|Schrägbankdrücken (Langhantel)|Brust|k",
            "schraegbank_kh|Schrägbankdrücken (Kurzhantel)|Brust|k",
            "negativbank|Negativ-Bankdrücken|Brust|k",
            "brustpresse|Brustpresse (Maschine)|Brust|k",
            "butterfly|Butterfly (Maschine)|Brust|k",
            "fliegende_kh|Fliegende (Kurzhantel)|Brust|k",
            "kabelzug_cross|Kabelzug-Crossover|Brust|k",
            "dips_brust|Dips (Brust)|Brust|kg",
            "liegestuetz|Liegestütz|Brust|kg",
            // Rücken
            "kreuzheben|Kreuzheben|Rücken|k",
            "klimmzug|Klimmzüge|Rücken|kg",
            "klimmzug_eng|Klimmzüge (Untergriff)|Rücken|kg",
            "latzug|Latzug (breit)|Rücken|k",
            "latzug_eng|Latzug (eng)|Rücken|k",
            "rudern_lh|Rudern vorgebeugt (Langhantel)|Rücken|k",
            "rudern_kh|Einarmiges Rudern (Kurzhantel)|Rücken|k",
            "rudern_kabel|Rudern am Kabel (sitzend)|Rücken|k",
            "rudern_maschine|Rudermaschine (Kraft)|Rücken|k",
            "t_bar|T-Bar-Rudern|Rücken|k",
            "ueberzuege|Überzüge am Kabel|Rücken|k",
            "hyperextension|Hyperextensions|Rücken|kg",
            // Schultern
            "schulterdruecken|Schulterdrücken (Langhantel)|Schultern|k",
            "schulterdruecken_kh|Schulterdrücken (Kurzhantel)|Schultern|k",
            "schulterpresse|Schulterpresse (Maschine)|Schultern|k",
            "arnold|Arnold Press|Schultern|k",
            "seitheben|Seitheben (Kurzhantel)|Schultern|k",
            "seitheben_kabel|Seitheben am Kabel|Schultern|k",
            "frontheben|Frontheben|Schultern|k",
            "reverse_fly|Reverse Butterfly|Schultern|k",
            "face_pull|Face Pulls|Schultern|k",
            "aufrechtes_rudern|Aufrechtes Rudern|Schultern|k",
            "shrugs|Shrugs (Nackenheben)|Schultern|k",
            // Bizeps
            "curl_lh|Bizeps-Curls (Langhantel)|Bizeps|k",
            "curl_kh|Bizeps-Curls (Kurzhantel)|Bizeps|k",
            "hammer|Hammer-Curls|Bizeps|k",
            "scott|Scott-Curls|Bizeps|k",
            "curl_kabel|Bizeps-Curls am Kabel|Bizeps|k",
            "konzentration|Konzentrations-Curls|Bizeps|k",
            // Trizeps
            "trizeps_kabel|Trizepsdrücken am Kabel|Trizeps|k",
            "trizeps_seil|Trizepsdrücken mit Seil|Trizeps|k",
            "french_press|French Press (SZ-Stange)|Trizeps|k",
            "trizeps_ueberkopf|Überkopf-Trizepsstrecken|Trizeps|k",
            "enges_bankdruecken|Enges Bankdrücken|Trizeps|k",
            "dips|Dips (Trizeps)|Trizeps|kg",
            "kickbacks|Trizeps-Kickbacks|Trizeps|k",
            // Beine
            "kniebeuge|Kniebeuge (Langhantel)|Beine|k",
            "frontkniebeuge|Frontkniebeuge|Beine|k",
            "beinpresse|Beinpresse|Beine|k",
            "hackenschmidt|Hackenschmidt-Kniebeuge|Beine|k",
            "beinstrecker|Beinstrecker|Beine|k",
            "beinbeuger|Beinbeuger (liegend)|Beine|k",
            "beinbeuger_sitz|Beinbeuger (sitzend)|Beine|k",
            "rumaenisch|Rumänisches Kreuzheben|Beine|k",
            "glute_ham_raise|Glute Ham Raise|Beine|kg",
            "ausfallschritte|Ausfallschritte|Beine|k",
            "bulgarisch|Bulgarische Kniebeuge|Beine|k",
            "goblet|Goblet Squat|Beine|k",
            "adduktoren|Adduktoren (Maschine)|Beine|k",
            "abduktoren|Abduktoren (Maschine)|Beine|k",
            "kniebeuge_kg|Kniebeuge (ohne Gewicht)|Beine|kg",
            // Po
            "hip_thrust|Hip Thrust|Po|k",
            "glute_bridge|Glute Bridge|Po|kg",
            "kickback_kabel|Glute-Kickback am Kabel|Po|k",
            // Waden
            "wadenheben_stehend|Wadenheben (stehend)|Waden|k",
            "wadenheben_sitzend|Wadenheben (sitzend)|Waden|k",
            "wadenheben_presse|Wadenheben an der Beinpresse|Waden|k",
            // Bauch
            "crunch|Crunches|Bauch|kg",
            "crunch_kabel|Kabel-Crunches|Bauch|k",
            "crunch_maschine|Bauchmaschine|Bauch|k",
            "beinheben|Beinheben hängend|Bauch|kg",
            "russian_twist|Russian Twist|Bauch|kg",
            "ab_roller|Ab Roller|Bauch|kg",
            "plank|Unterarmstütz (Plank)|Bauch|h",
            "seitstuetz|Seitstütz|Bauch|h",
            "mountain_climber|Mountain Climbers|Bauch|kg",
            // Ganzkörper
            "burpees|Burpees|Ganzkörper|kg",
            "kettlebell_swing|Kettlebell Swings|Ganzkörper|k",
            "farmers_walk|Farmer's Walk|Ganzkörper|h",
            "thruster|Thruster|Ganzkörper|k",
            "umsetzen|Umsetzen (Power Clean)|Ganzkörper|k",
            "hampelmann|Hampelmann|Ganzkörper|kg",
            // Cardio
            "laufband|Laufband|Cardio|c",
            "ergometer|Fahrrad-Ergometer|Cardio|c",
            "crosstrainer|Crosstrainer|Cardio|c",
            "rudergeraet|Rudergerät|Cardio|c",
            "stepper|Stepper / Treppensteiger|Cardio|c",
            "seilspringen|Seilspringen|Cardio|c",
    };

    private static List<Daten.Uebung> alle;
    private static Map<String, Daten.Uebung> nachId;

    private static synchronized void laden() {
        if (alle != null) return;
        alle = new ArrayList<>();
        nachId = new HashMap<>();
        for (String z : LISTE) {
            String[] t = z.split("\\|");
            String art;
            switch (t[3]) {
                case "kg": art = Daten.KOERPER; break;
                case "h": art = Daten.HALTEN; break;
                case "c": art = Daten.CARDIO; break;
                default: art = Daten.KRAFT;
            }
            Daten.Uebung u = new Daten.Uebung(t[0], t[1], t[2], art, false);
            alle.add(u);
            nachId.put(u.id, u);
        }
        alle = Collections.unmodifiableList(alle);
    }

    static List<Daten.Uebung> alle() {
        laden();
        return alle;
    }

    static Daten.Uebung finde(String id) {
        laden();
        return nachId.get(id);
    }

    static String artName(String art) {
        switch (art) {
            case Daten.KOERPER: return "Körpergewicht (Wiederholungen)";
            case Daten.HALTEN: return "Halten (Sekunden)";
            case Daten.CARDIO: return "Cardio (Minuten, Kilometer)";
            default: return "Kraft (kg × Wiederholungen)";
        }
    }
}
