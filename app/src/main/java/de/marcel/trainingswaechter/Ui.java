package de.marcel.trainingswaechter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Kleine Bausteine für die Oberfläche, damit alle Reiter gleich aussehen:
 * Karten, Überschriften, Knöpfe, Eingabefelder, Listenzeilen …
 */
final class Ui {

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static int farbe(Context c, int res) {
        return c.getColor(res);
    }

    // ------------------------------------------------------------------ Layout-Hilfen

    static LinearLayout.LayoutParams breit() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams gewicht(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    static LinearLayout.LayoutParams klein() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout zeile(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout spalte(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static View abstand(Context c, int hoeheDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, hoeheDp)));
        return v;
    }

    static View trennlinie(Context c) {
        View v = new View(c);
        v.setBackgroundColor(farbe(c, R.color.line));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        v.setLayoutParams(lp);
        return v;
    }

    // ------------------------------------------------------------------ Texte

    static TextView text(Context c, CharSequence s, float sp, int farbRes, boolean fett) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(farbe(c, farbRes));
        if (fett) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    /** Große Überschrift oben im Reiter mit kleiner Unterzeile. */
    static void kopf(LinearLayout root, String titel, String unterzeile) {
        Context c = root.getContext();
        LinearLayout k = spalte(c);
        k.setPadding(dp(c, 4), dp(c, 14), dp(c, 4), dp(c, 14));
        TextView t = text(c, titel, 28, R.color.text, true);
        t.setLetterSpacing(-0.015f);
        k.addView(t);
        if (unterzeile != null && !unterzeile.isEmpty()) {
            TextView u = text(c, unterzeile, 14, R.color.text_secondary, false);
            u.setPadding(0, dp(c, 2), 0, 0);
            k.addView(u);
        }
        root.addView(k, breit());
    }

    /** Weiße Karte mit runden Ecken. */
    static LinearLayout karte(LinearLayout root) {
        Context c = root.getContext();
        LinearLayout k = spalte(c);
        k.setBackgroundResource(R.drawable.section_bg);
        int p = dp(c, 18);
        k.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = breit();
        lp.bottomMargin = dp(c, 12);
        root.addView(k, lp);
        return k;
    }

    /** Kleine Überschrift in Großbuchstaben innerhalb einer Karte. */
    static TextView kartenTitel(LinearLayout karte, String s) {
        Context c = karte.getContext();
        TextView t = text(c, s.toUpperCase(java.util.Locale.GERMANY), 12, R.color.text_secondary, true);
        t.setLetterSpacing(0.06f);
        t.setPadding(0, 0, 0, dp(c, 8));
        karte.addView(t, breit());
        return t;
    }

    /** Überschrift zwischen Karten (z. B. Kategorie-Name), optional mit Betrag rechts. */
    static void gruppe(LinearLayout root, String s, String rechts, int farbe) {
        Context c = root.getContext();
        LinearLayout z = zeile(c);
        z.setPadding(dp(c, 6), dp(c, 10), dp(c, 6), dp(c, 8));
        View punkt = punkt(c, farbe, 8);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(c, 8), dp(c, 8));
        plp.rightMargin = dp(c, 8);
        z.addView(punkt, plp);
        TextView t = text(c, s.toUpperCase(java.util.Locale.GERMANY), 12, R.color.text_secondary, true);
        t.setLetterSpacing(0.04f);
        z.addView(t, gewicht(1));
        if (rechts != null) z.addView(text(c, rechts, 13, R.color.text_secondary, true));
        root.addView(z, breit());
    }

    static TextView hinweis(Context c, CharSequence s) {
        TextView t = text(c, s, 13, R.color.text_secondary, false);
        t.setLineSpacing(dp(c, 3), 1f);
        return t;
    }

    static TextView label(Context c, String s) {
        TextView t = text(c, s, 13, R.color.text_secondary, false);
        t.setPadding(0, dp(c, 12), 0, dp(c, 6));
        return t;
    }

    static TextView chip(Context c, String s, int hintergrund, int textFarbRes) {
        TextView t = text(c, s, 12.5f, textFarbRes, true);
        t.setBackgroundResource(hintergrund);
        t.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        return t;
    }

    // ------------------------------------------------------------------ Knöpfe

    /** Großer runder Knopf. gefuellt = grün, sonst hellgrau. */
    static TextView knopf(Context c, String s, boolean gefuellt, int iconRes) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setMinHeight(dp(c, 50));
        t.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        t.setClickable(true);
        t.setFocusable(true);
        t.setBackgroundResource(gefuellt ? R.drawable.bg_btn_filled : R.drawable.bg_btn_tonal);
        int farbe = farbe(c, gefuellt ? R.color.on_primary : R.color.text);
        t.setTextColor(farbe);
        if (iconRes != 0) {
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(iconRes, 0, 0, 0);
            t.setCompoundDrawableTintList(ColorStateList.valueOf(farbe));
            t.setCompoundDrawablePadding(dp(c, 8));
        }
        return t;
    }

    /** Runder Symbol-Knopf (z. B. „Aktualisieren“). */
    static ImageView symbolKnopf(Context c, int iconRes, int tintRes, int hintergrund) {
        ImageView v = new ImageView(c);
        v.setImageResource(iconRes);
        v.setImageTintList(ColorStateList.valueOf(farbe(c, tintRes)));
        int p = dp(c, 9);
        v.setPadding(p, p, p, p);
        if (hintergrund != 0) v.setBackgroundResource(hintergrund);
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    // ------------------------------------------------------------------ Eingabe

    static void feldStil(EditText e, String hint) {
        Context c = e.getContext();
        e.setBackgroundResource(R.drawable.bg_field);
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        e.setTextSize(16);
        e.setTextColor(farbe(c, R.color.text));
        e.setHintTextColor(farbe(c, R.color.text_secondary));
        e.setHint(hint);
        e.setSingleLine(true);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
    }

    static EditText feld(Context c, String hint) {
        EditText e = new EditText(c);
        feldStil(e, hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return e;
    }

    /** Eingabefeld für Zahlen – erlaubt Komma und Punkt. */
    static EditText zahlenFeld(Context c, String hint) {
        EditText e = new EditText(c);
        feldStil(e, hint);
        e.setKeyListener(DigitsKeyListener.getInstance("0123456789,.-"));
        // Zahlentastatur anzeigen, ohne den Zeichenfilter oben wieder zu überschreiben
        e.setRawInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        return e;
    }

    // ------------------------------------------------------------------ Balken

    /** Fortschrittsbalken (0 … 1) in der angegebenen Farbe. */
    static LinearLayout fortschritt(Context c, double anteil, int farbe) {
        return stapel(c, new double[]{Math.max(0, Math.min(1, anteil)), 1 - Math.max(0, Math.min(1, anteil))},
                new int[]{farbe, farbe(c, R.color.surface2)}, 8);
    }

    /** Gestapelter Balken aus mehreren Teilen (Werte werden ins Verhältnis gesetzt). */
    static LinearLayout stapel(Context c, double[] werte, int[] farben, int hoeheDp) {
        LinearLayout l = zeile(c);
        GradientDrawable hg = new GradientDrawable();
        hg.setCornerRadius(dp(c, hoeheDp));
        hg.setColor(farbe(c, R.color.surface2));
        l.setBackground(hg);
        l.setClipToOutline(true);
        double summe = 0;
        for (double w : werte) summe += Math.max(0, w);
        if (summe <= 0) summe = 1;
        for (int i = 0; i < werte.length; i++) {
            if (werte[i] <= 0) continue;
            View teil = new View(c);
            teil.setBackgroundColor(farben[i]);
            l.addView(teil, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT,
                    (float) (werte[i] / summe)));
        }
        l.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, hoeheDp)));
        return l;
    }

    // ------------------------------------------------------------------ Listen

    static View punkt(Context c, int farbe, int groesseDp) {
        View v = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(farbe);
        v.setBackground(g);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, groesseDp), dp(c, groesseDp)));
        return v;
    }

    /** Farbiges Quadrat mit Anfangsbuchstaben – das „Symbol“ einer Übung. */
    static TextView buchstabe(Context c, String name, int farbe) {
        String b = name == null || name.trim().isEmpty() ? "?" : name.trim().substring(0, 1).toUpperCase(java.util.Locale.GERMANY);
        TextView t = new TextView(c);
        t.setText(b);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(farbe);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 12));
        g.setColor((farbe & 0x00FFFFFF) | 0x22000000);
        t.setBackground(g);
        return t;
    }

    /**
     * Listenzeile: links Symbol, Mitte Titel + Unterzeile, rechts Wert.
     * Gibt die Zeile zurück, damit man einen Klick darauf legen kann.
     */
    static LinearLayout listenZeile(LinearLayout karte, View links, String titel,
                                    CharSequence unter, int unterFarbe,
                                    String wert, int wertFarbe) {
        return listenZeile(karte, links, titel, unter, unterFarbe, wert, wertFarbe, null, 0);
    }

    /** Wie oben, zusätzlich mit einer kleinen Zeile unter dem Wert (z. B. Gewinn/Verlust). */
    static LinearLayout listenZeile(LinearLayout karte, View links, String titel,
                                    CharSequence unter, int unterFarbe,
                                    String wert, int wertFarbe,
                                    String wertUnter, int wertUnterFarbe) {
        Context c = karte.getContext();
        LinearLayout z = zeile(c);
        z.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 10));
        if (links != null) {
            LinearLayout.LayoutParams lp = links.getLayoutParams() instanceof LinearLayout.LayoutParams
                    ? (LinearLayout.LayoutParams) links.getLayoutParams()
                    : new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40));
            lp.rightMargin = dp(c, 12);
            z.addView(links, lp);
        }
        LinearLayout mitte = spalte(c);
        TextView t = text(c, titel, 15, R.color.text, true);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        mitte.addView(t);
        if (unter != null && unter.length() > 0) {
            TextView u = text(c, unter, 13, unterFarbe, false);
            u.setMaxLines(3);
            u.setEllipsize(TextUtils.TruncateAt.END);
            mitte.addView(u);
        }
        z.addView(mitte, gewicht(1));
        if (wert != null) {
            LinearLayout rechts = spalte(c);
            rechts.setGravity(Gravity.END);
            TextView w = text(c, wert, 15, wertFarbe, true);
            w.setFontFeatureSettings("tnum");
            rechts.addView(w);
            if (wertUnter != null && !wertUnter.isEmpty()) {
                TextView wu = text(c, wertUnter, 12.5f, wertUnterFarbe, true);
                wu.setFontFeatureSettings("tnum");
                rechts.addView(wu);
            }
            rechts.setPadding(dp(c, 10), 0, 0, 0);
            z.addView(rechts);
        }
        karte.addView(z, breit());
        return z;
    }

    /** Zeile mit Text links und einem Schalter rechts. */
    static android.widget.Switch schalterZeile(LinearLayout karte, String titel, String unter,
                                              boolean an) {
        Context c = karte.getContext();
        LinearLayout z = zeile(c);
        z.setPadding(0, dp(c, 6), 0, dp(c, 6));
        LinearLayout links = spalte(c);
        links.addView(text(c, titel, 15, R.color.text, true));
        if (unter != null) {
            TextView u = hinweis(c, unter);
            u.setPadding(0, dp(c, 2), 0, 0);
            links.addView(u);
        }
        z.addView(links, gewicht(1));
        android.widget.Switch s = new android.widget.Switch(c);
        s.setChecked(an);
        s.setPadding(dp(c, 12), 0, 0, 0);
        z.addView(s);
        karte.addView(z, breit());
        return s;
    }
}
