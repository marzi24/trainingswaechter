package de.marcel.trainingswaechter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Rechnungen rund um Volumen, Bestleistungen und Fortschritt. */
final class Statistik {

    private Statistik() {}

    /**
     * Geschätztes Maximalgewicht für eine Wiederholung (Formel nach Epley).
     * Bei mehr als 12 Wiederholungen wird die Schätzung ungenau, deshalb gedeckelt.
     */
    static double einerMax(double kg, int wdh) {
        if (wdh <= 0) return 0;
        if (wdh == 1) return kg;
        return kg * (1 + Math.min(wdh, 12) / 30.0);
    }

    /**
     * Bewegtes Gewicht eines Satzes (für das Trainingsvolumen).
     * Kraft: kg × Wdh. Körpergewicht: (Körpergewicht × Anteil + Zusatzgewicht) × Wdh. –
     * bei Klimmzügen und Dips zählt also das eigene Gewicht mit (Hilfe an der Maschine = negatives Zusatzgewicht).
     * Aufwärmsätze zählen nie.
     */
    static double satzVolumen(Daten.Uebung u, Daten.Satz s, Double koerpergewicht) {
        if (s.aufwaermen || !s.fertig || s.wdh == null) return 0;
        if (Daten.KRAFT.equals(u.art)) return s.kg == null ? 0 : Math.max(0, s.kg) * s.wdh;
        if (Daten.KOERPER.equals(u.art)) {
            double basis = koerpergewicht != null && u.kgAnteil > 0 ? koerpergewicht * u.kgAnteil : 0;
            double zusatz = s.kg == null ? 0 : s.kg;
            return Math.max(0, basis + zusatz) * s.wdh;
        }
        return 0;
    }

    static double volumen(Daten d, Daten.Training t) {
        double v = 0;
        Double kw = d.koerpergewichtAm(t.tag());
        for (Daten.Eintrag e : t.eintraege) {
            Daten.Uebung u = d.uebung(e.uebungId);
            for (Daten.Satz s : e.saetze) v += satzVolumen(u, s, kw);
        }
        return v;
    }

    /** Bestleistungen einer Übung. */
    static final class Best {
        double maxKg;          // schwerstes Gewicht (Kraft) bzw. Zusatzgewicht
        int wdhBeiMaxKg;
        double einerMax;       // bestes geschätztes 1RM
        int maxWdh;            // meiste Wiederholungen in einem Satz
        int maxSek;            // längstes Halten
        double maxSatzVolumen; // kg × Wdh in einem Satz
        double maxTrainingsVolumen;
        double maxKm;
        double maxMin;
        int anzahl;            // in wie vielen Trainings gemacht
        LocalDate zuletzt;
    }

    /** Bestleistungen aus allen abgeschlossenen Trainings (optional ohne ein bestimmtes). */
    static Best best(Daten d, String uebungId, Daten.Training ausser) {
        Best b = new Best();
        Daten.Uebung u = d.uebung(uebungId);
        String art = u.art;
        for (Daten.Training t : d.trainings) {
            if (t == ausser || (ausser != null && t.id.equals(ausser.id))) continue;
            boolean drin = false;
            double vol = 0;
            Double kw = null;
            boolean kwGeholt = false;
            for (Daten.Eintrag e : t.eintraege) {
                if (!e.uebungId.equals(uebungId)) continue;
                for (Daten.Satz s : e.saetze) {
                    if (!s.fertig || s.aufwaermen) continue;
                    drin = true;
                    satzEinrechnen(b, s, art);
                    if (!kwGeholt) {
                        kw = d.koerpergewichtAm(t.tag());
                        kwGeholt = true;
                    }
                    vol += satzVolumen(u, s, kw);
                }
            }
            if (drin) {
                b.anzahl++;
                b.maxTrainingsVolumen = Math.max(b.maxTrainingsVolumen, vol);
                LocalDate tag = t.tag();
                if (b.zuletzt == null || tag.isAfter(b.zuletzt)) b.zuletzt = tag;
            }
        }
        return b;
    }

    static void satzEinrechnen(Best b, Daten.Satz s, String art) {
        double kg = s.kg == null ? 0 : s.kg;
        int wdh = s.wdh == null ? 0 : s.wdh;
        if (kg > b.maxKg || (kg == b.maxKg && wdh > b.wdhBeiMaxKg)) {
            if (wdh > 0 || Daten.HALTEN.equals(art)) {
                b.maxKg = kg;
                b.wdhBeiMaxKg = wdh;
            }
        }
        if (Daten.KRAFT.equals(art)) b.einerMax = Math.max(b.einerMax, einerMax(kg, wdh));
        b.maxWdh = Math.max(b.maxWdh, wdh);
        if (s.sek != null) b.maxSek = Math.max(b.maxSek, s.sek);
        b.maxSatzVolumen = Math.max(b.maxSatzVolumen, kg * wdh);
        if (s.km != null) b.maxKm = Math.max(b.maxKm, s.km);
        if (s.min != null) b.maxMin = Math.max(b.maxMin, s.min);
    }

    /**
     * Prüft, ob ein Satz eine neue Bestleistung ist (gegenüber „vorher“).
     * Gibt einen kurzen Text zurück oder null.
     */
    static String rekord(Best vorher, Daten.Satz s, String art) {
        if (vorher.anzahl == 0 || !s.fertig || s.aufwaermen) return null;
        double kg = s.kg == null ? 0 : s.kg;
        int wdh = s.wdh == null ? 0 : s.wdh;
        switch (art) {
            case Daten.KRAFT:
                if (kg > vorher.maxKg && wdh > 0) return "Schwerstes Gewicht: " + Fmt.kg(kg);
                if (einerMax(kg, wdh) > vorher.einerMax + 0.01) return "Bestes 1RM: " + Fmt.kg(Math.round(einerMax(kg, wdh) * 10) / 10.0);
                return null;
            case Daten.KOERPER:
                if (wdh > vorher.maxWdh) return "Meiste Wiederholungen: " + wdh;
                if (kg > vorher.maxKg && kg > 0 && wdh > 0) return "Schwerstes Zusatzgewicht: " + Fmt.kg(kg);
                return null;
            case Daten.HALTEN:
                if (s.sek != null && s.sek > vorher.maxSek) return "Längstes Halten: " + s.sek + " s";
                return null;
            case Daten.CARDIO:
                if (s.km != null && s.km > vorher.maxKm) return "Weiteste Strecke: " + Fmt.km(s.km);
                if (s.min != null && s.min > vorher.maxMin) return "Längste Dauer: " + Fmt.zahl(s.min) + " min";
                return null;
        }
        return null;
    }

    /** Alle neuen Rekorde eines gerade beendeten Trainings (ein Text pro Übung). */
    static List<String> rekordeImTraining(Daten d, Daten.Training t) {
        List<String> l = new ArrayList<>();
        for (Daten.Eintrag e : t.eintraege) {
            Daten.Uebung u = d.uebung(e.uebungId);
            Best vorher = best(d, e.uebungId, t);
            String bester = null;
            for (Daten.Satz s : e.saetze) {
                String r = rekord(vorher, s, u.art);
                if (r != null) {
                    bester = r;
                    satzEinrechnen(vorher, s, u.art);  // nur echte Verbesserung im selben Training zählen
                }
            }
            if (bester != null) l.add(u.name + " – " + bester);
        }
        return l;
    }

    /** Der zuletzt gemachte Eintrag dieser Übung (für „Letztes Mal“ und Vorschläge). */
    static Daten.Eintrag letztes(Daten d, String uebungId, Daten.Training ausser) {
        Daten.Training bestes = null;
        Daten.Eintrag gefunden = null;
        for (Daten.Training t : d.trainings) {
            if (ausser != null && t.id.equals(ausser.id)) continue;
            for (Daten.Eintrag e : t.eintraege) {
                if (e.uebungId.equals(uebungId) && e.fertigeSaetze() > 0
                        && (bestes == null || t.start > bestes.start)) {
                    bestes = t;
                    gefunden = e;
                }
            }
        }
        return gefunden;
    }

    /** Kurztext eines Eintrags: „80 kg × 8, 8, 7“ bzw. einzelne Sätze */
    static String kurz(Daten.Eintrag e, String art) {
        List<Daten.Satz> s = new ArrayList<>();
        for (Daten.Satz x : e.saetze) if (x.fertig && !x.aufwaermen) s.add(x);
        if (s.isEmpty()) return "";
        if (Daten.KRAFT.equals(art)) {
            boolean gleichesGewicht = true;
            for (Daten.Satz x : s) if (x.kg == null || !x.kg.equals(s.get(0).kg)) gleichesGewicht = false;
            if (gleichesGewicht && s.get(0).kg != null) {
                StringBuilder b = new StringBuilder(Fmt.kg(s.get(0).kg)).append(" × ");
                for (int i = 0; i < s.size(); i++) {
                    if (i > 0) b.append(", ");
                    b.append(s.get(i).wdh == null ? "–" : s.get(i).wdh);
                }
                return b.toString();
            }
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.size(); i++) {
            if (i > 0) b.append(" · ");
            b.append(s.get(i).text(art));
        }
        return b.toString();
    }

    /** Ein Punkt im Fortschrittsdiagramm einer Übung. */
    static final class Punkt {
        final LocalDate tag;
        final double wert;

        Punkt(LocalDate tag, double wert) {
            this.tag = tag;
            this.wert = wert;
        }
    }

    // Messgrößen für das Diagramm
    static final int M_MAX_KG = 0, M_EINER_MAX = 1, M_VOLUMEN = 2, M_MAX_WDH = 3, M_MAX_SEK = 4, M_KM = 5, M_MIN = 6;

    static String messName(int m) {
        switch (m) {
            case M_MAX_KG: return "Max. Gewicht";
            case M_EINER_MAX: return "Geschätztes 1RM";
            case M_VOLUMEN: return "Volumen";
            case M_MAX_WDH: return "Max. Wdh.";
            case M_MAX_SEK: return "Max. Sekunden";
            case M_KM: return "Kilometer";
            default: return "Minuten";
        }
    }

    static int[] messungen(String art) {
        switch (art) {
            case Daten.KOERPER: return new int[]{M_MAX_WDH, M_VOLUMEN, M_MAX_KG};
            case Daten.HALTEN: return new int[]{M_MAX_SEK, M_MAX_KG};
            case Daten.CARDIO: return new int[]{M_KM, M_MIN};
            default: return new int[]{M_EINER_MAX, M_MAX_KG, M_VOLUMEN};
        }
    }

    /** Verlauf einer Messgröße, ältester Punkt zuerst (ein Punkt pro Training). */
    static List<Punkt> verlauf(Daten d, String uebungId, int mess) {
        List<Punkt> l = new ArrayList<>();
        Daten.Uebung u = d.uebung(uebungId);
        for (int i = d.trainings.size() - 1; i >= 0; i--) {
            Daten.Training t = d.trainings.get(i);
            double wert = 0;
            boolean drin = false;
            Double kw = mess == M_VOLUMEN ? d.koerpergewichtAm(t.tag()) : null;
            for (Daten.Eintrag e : t.eintraege) {
                if (!e.uebungId.equals(uebungId)) continue;
                for (Daten.Satz s : e.saetze) {
                    if (!s.fertig || s.aufwaermen) continue;
                    drin = true;
                    double kg = s.kg == null ? 0 : s.kg;
                    int wdh = s.wdh == null ? 0 : s.wdh;
                    switch (mess) {
                        case M_MAX_KG: if (wdh > 0 || s.sek != null) wert = Math.max(wert, kg); break;
                        case M_EINER_MAX: wert = Math.max(wert, einerMax(kg, wdh)); break;
                        case M_VOLUMEN: wert += satzVolumen(u, s, kw); break;
                        case M_MAX_WDH: wert = Math.max(wert, wdh); break;
                        case M_MAX_SEK: wert = Math.max(wert, s.sek == null ? 0 : s.sek); break;
                        case M_KM: wert += s.km == null ? 0 : s.km; break;
                        default: wert += s.min == null ? 0 : s.min;
                    }
                }
            }
            if (drin) l.add(new Punkt(t.tag(), wert));
        }
        return l;
    }

    /** Montag der Woche */
    static LocalDate wochenStart(LocalDate d) {
        return d.minusDays(d.getDayOfWeek().getValue() - 1);
    }
}
