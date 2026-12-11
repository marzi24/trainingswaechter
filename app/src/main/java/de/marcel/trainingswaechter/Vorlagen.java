package de.marcel.trainingswaechter;

/**
 * Fertige Trainingspläne als Startpunkt. Nach dem Anlegen kann man alles ändern.
 * Format pro Übung: „kennung:sätze:wdh:pause“
 */
final class Vorlagen {

    private Vorlagen() {}

    static final String[] NAMEN = {"Push / Pull / Beine", "Oberkörper / Unterkörper", "Ganzkörper (3× pro Woche)"};
    static final String[] BESCHREIBUNG = {
            "3 Tage im Wechsel: Drücken (Brust, Schultern, Trizeps), Ziehen (Rücken, Bizeps), Beine",
            "2 Tage im Wechsel – gut für 4 Trainings pro Woche",
            "2 Ganzkörper-Tage im Wechsel – gut für Einsteiger und wenig Zeit"};

    private static final String[][][] TAGE = {
            {
                    {"Push", "bankdruecken:4:6–8:150", "schraegbank_kh:3:8–10:120", "schulterdruecken_kh:3:8–10:120",
                            "seitheben:3:12–15:60", "trizeps_seil:3:10–12:60", "dips:2:max:90"},
                    {"Pull", "klimmzug:4:6–10:150", "rudern_lh:3:8–10:120", "latzug_eng:3:10–12:90",
                            "face_pull:3:15:60", "curl_lh:3:8–12:60", "hammer:2:10–12:60"},
                    {"Beine", "kniebeuge:4:6–8:180", "rumaenisch:3:8–10:120", "beinpresse:3:10–12:120",
                            "beinbeuger:3:10–12:90", "wadenheben_stehend:4:12–15:60", "plank:3:45 s:60"},
            },
            {
                    {"Oberkörper", "bankdruecken:4:6–8:150", "rudern_lh:4:8–10:120", "schulterdruecken_kh:3:8–10:90",
                            "latzug:3:10–12:90", "curl_kh:3:10–12:60", "trizeps_kabel:3:10–12:60"},
                    {"Unterkörper", "kniebeuge:4:6–8:180", "rumaenisch:3:8–10:120", "ausfallschritte:3:10–12:90",
                            "beinstrecker:3:12–15:60", "wadenheben_sitzend:4:12–15:60", "beinheben:3:10–15:60"},
            },
            {
                    {"Ganzkörper A", "kniebeuge:3:8–10:150", "bankdruecken:3:8–10:120", "rudern_kabel:3:10–12:90",
                            "schulterdruecken_kh:2:10–12:90", "plank:3:40 s:60"},
                    {"Ganzkörper B", "kreuzheben:3:5–6:180", "schraegbank_kh:3:8–10:120", "latzug:3:10–12:90",
                            "ausfallschritte:2:10–12:90", "crunch_kabel:3:12–15:60"},
            },
    };

    static Daten.Plan erstellen(int nr) {
        Daten.Plan p = new Daten.Plan();
        p.name = NAMEN[nr];
        for (String[] tag : TAGE[nr]) {
            Daten.PlanTag d = new Daten.PlanTag();
            d.name = tag[0];
            for (int i = 1; i < tag.length; i++) {
                String[] t = tag[i].split(":");
                Daten.PlanUebung u = new Daten.PlanUebung();
                u.uebungId = t[0];
                u.saetze = Integer.parseInt(t[1]);
                u.wdh = t[2];
                u.pause = Integer.parseInt(t[3]);
                d.uebungen.add(u);
            }
            p.tage.add(d);
        }
        return p;
    }
}
