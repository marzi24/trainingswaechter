package de.marcel.trainingswaechter;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Alles rund ums Anzeigen und Einlesen von Zahlen, Zeiten und Datumswerten
 * im deutschen Format (82,5 kg · 1:30 · Sa., 12.12.).
 */
final class Fmt {

    private Fmt() {}

    private static final Locale DE = Locale.GERMANY;

    /** Trennzeichen fest vorgeben, damit die Anzeige nicht von den Handy-Einstellungen abhängt. */
    private static DecimalFormat format(String muster) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setDecimalSeparator(',');
        sym.setGroupingSeparator('.');
        sym.setMinusSign('-');
        return new DecimalFormat(muster, sym);
    }

    /** 82.5 → „82,5“, 80.0 → „80“ */
    static String zahl(double v) {
        return format("#,##0.##").format(v);
    }

    /** 82.5 → „82,5 kg“ */
    static String kg(double v) {
        return zahl(v) + " kg";
    }

    /** Große Gewichtsmengen kompakt: 12400 → „12,4 t“, 850 → „850 kg“ */
    static String tonnen(double kg) {
        if (Math.abs(kg) >= 10000) return format("0.#").format(kg / 1000) + " t";
        return format("#,##0").format(kg) + " kg";
    }

    /** Kurze Achsenbeschriftung: 1234 → „1.234“, 12400 → „12,4 T“ */
    static String kompakt(double v) {
        double a = Math.abs(v);
        if (a >= 10000) return format("0.#").format(v / 1000) + " T";
        if (a >= 100) return format("#,##0").format(v);
        return format("0.#").format(v);
    }

    static String km(double v) {
        return format("0.0#").format(v) + " km";
    }

    /** Für Eingabefelder: ohne Tausenderpunkte, „82,5“ */
    static String feld(double v) {
        return format("0.##").format(v);
    }

    /** Sekunden als „1:30“ bzw. „1:02:05“ */
    static String uhr(long sekunden) {
        if (sekunden < 0) sekunden = 0;
        long h = sekunden / 3600, m = (sekunden % 3600) / 60, s = sekunden % 60;
        if (h > 0) return String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.ROOT, "%d:%02d", m, s);
    }

    /** Dauer in Worten: „1 h 05 min“ bzw. „48 min“ */
    static String dauer(long millis) {
        long min = Math.max(0, Math.round(millis / 60000.0));
        if (min >= 60) return (min / 60) + " h " + String.format(Locale.ROOT, "%02d", min % 60) + " min";
        return min + " min";
    }

    /** Pause in Worten: 90 → „1:30 min“, 45 → „45 s“ */
    static String pause(int sek) {
        if (sek < 60) return sek + " s";
        return uhr(sek) + " min";
    }

    /**
     * Liest eine eingetippte Zahl. Erlaubt Komma oder Punkt als Dezimalzeichen.
     * Gibt null zurück, wenn nichts Sinnvolles drinsteht.
     */
    static Double zahl(String s) {
        if (s == null) return null;
        String t = s.trim().replace(" ", "").replace("−", "-");
        if (t.isEmpty()) return null;
        boolean komma = t.indexOf(',') >= 0;
        boolean punkt = t.indexOf('.') >= 0;
        if (komma && punkt) {
            if (t.lastIndexOf(',') > t.lastIndexOf('.')) t = t.replace(".", "").replace(',', '.');
            else t = t.replace(",", "");
        } else if (komma) {
            t = t.replace(',', '.');
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer ganz(String s) {
        Double d = zahl(s);
        return d == null ? null : (int) Math.round(d);
    }

    static LocalDate tag(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).toLocalDate();
    }

    static String datum(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy", DE));
    }

    static String datumKurz(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("dd.MM.yy", DE));
    }

    /** „Samstag, 12. Dezember“ */
    static String datumLang(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", DE));
    }

    /** „Sa., 12.12.“ */
    static String datumWoche(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("EE, dd.MM.", DE));
    }

    static String monat(YearMonth m) {
        return m.format(DateTimeFormatter.ofPattern("MMMM yyyy", DE));
    }

    static String uhrzeit(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("HH:mm", DE));
    }

    /** „heute, 18:30“, „gestern, 18:02“ oder „Mo., 07.12., 09:30“ */
    static String zeitpunkt(long millis) {
        if (millis <= 0) return "noch nie";
        LocalDate d = tag(millis);
        LocalDate heute = LocalDate.now();
        if (d.equals(heute)) return "heute, " + uhrzeit(millis);
        if (d.equals(heute.minusDays(1))) return "gestern, " + uhrzeit(millis);
        return datumWoche(d) + ", " + uhrzeit(millis);
    }

    /** „heute“, „gestern“, „vor 3 Tagen“, sonst Datum */
    static String wannTag(LocalDate d) {
        long tage = LocalDate.now().toEpochDay() - d.toEpochDay();
        if (tage == 0) return "heute";
        if (tage == 1) return "gestern";
        if (tage > 1 && tage < 7) return "vor " + tage + " Tagen";
        return datumWoche(d);
    }

    /** „1 Satz“ / „3 Sätze“ */
    static String anzahl(int n, String einzahl, String mehrzahl) {
        return n + " " + (n == 1 ? einzahl : mehrzahl);
    }
}
