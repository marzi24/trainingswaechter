package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * „So geht's“: Bilder (Start- und Endposition im Wechsel, wie ein kurzes Video),
 * Ausführungstipps und ein Knopf, der Videos auf YouTube sucht.
 *
 * Bilder: Everkinetic (https://github.com/everkinetic/data), Lizenz CC BY-SA 4.0.
 * Sie liegen als uebung_<kennung>_a.png (Start) und _b.png (Ende) in res/drawable-nodpi.
 */
final class Ausfuehrung {

    private Ausfuehrung() {}

    static final String BILDNACHWEIS = "Zeichnungen: Everkinetic, CC BY-SA 4.0";
    private static final long WECHSEL_MS = 1100;

    // ------------------------------------------------------------------ Bilder

    /** Bild-Ressource (Teil „a“ = Start, „b“ = Ende) oder 0, wenn es kein Bild gibt. */
    static int bild(Context c, String uebungId, char teil) {
        if (uebungId == null || !uebungId.matches("[a-z0-9_]+")) return 0;
        return c.getResources().getIdentifier("uebung_" + uebungId + "_" + teil, "drawable", c.getPackageName());
    }

    static boolean hatBild(Context c, String uebungId) {
        return bild(c, uebungId, 'a') != 0;
    }

    /** Hinweis, wenn das Bild eine ähnliche Variante zeigt (oder null). */
    static String bildHinweis(String uebungId) {
        switch (uebungId) {
            case "latzug": return "Bild zeigt den Latzug im Untergriff – mit breitem Obergriff ist die Bewegung gleich.";
            case "butterfly": return "Bild zeigt Fliegende mit Kurzhanteln – an der Butterfly-Maschine ist der Bogen derselbe.";
            case "rudern_maschine": return "Bild zeigt Rudern am Kabel – an der Rudermaschine ist die Bewegung gleich.";
            case "crunch_maschine": return "Bild zeigt den Crunch am Kabel im Sitzen – an der Bauchmaschine ist die Bewegung gleich.";
            case "hip_thrust": return "Bild zeigt die Glute Bridge am Boden – beim Hip Thrust liegt der obere Rücken auf einer Bank.";
            case "glute_ham_raise": return "Bild zeigt eine ähnliche Übung an der Glute-Ham-Bank.";
            case "thruster": return "Start: Frontkniebeuge unten · Ende: Stange über dem Kopf.";
            case "rudern_lh": return "Bild zeigt den Untergriff – mit Obergriff ist die Bewegung gleich.";
            case "schulterdruecken_kh": return "Bild zeigt die einarmige Variante im Stehen.";
            case "reverse_fly": return "Bild zeigt die Variante mit Kurzhanteln.";
            default: return null;
        }
    }

    /** Kleines Vorschaubild (Endposition), eingefärbt in der Textfarbe. Null, wenn es keins gibt. */
    static ImageView vorschau(Context c, String uebungId, int groesseDp) {
        int id = bild(c, uebungId, 'b');
        if (id == 0) id = bild(c, uebungId, 'a');
        if (id == 0) return null;
        ImageView v = new ImageView(c);
        v.setImageResource(id);
        v.setImageTintList(ColorStateList.valueOf(c.getColor(R.color.text)));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setBackgroundResource(R.drawable.bg_feld_klein);
        int p = Ui.dp(c, 3);
        v.setPadding(p, p, p, p);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, groesseDp), Ui.dp(c, groesseDp)));
        return v;
    }

    /**
     * Großes Bild, das zwischen Start- und Endposition wechselt (ein Tipp hält es an).
     * Gibt null zurück, wenn es kein Bild gibt.
     */
    static FrameLayout animation(Context c, String uebungId, int hoeheDp) {
        final int a = bild(c, uebungId, 'a'), b = bild(c, uebungId, 'b');
        if (a == 0) return null;
        FrameLayout rahmen = new FrameLayout(c);
        rahmen.setBackgroundResource(R.drawable.bg_feld_klein);
        final ImageView v = new ImageView(c);
        v.setImageResource(a);
        v.setImageTintList(ColorStateList.valueOf(c.getColor(R.color.text)));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int p = Ui.dp(c, 10);
        v.setPadding(p, p, p, p);
        rahmen.addView(v, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, hoeheDp)));
        if (b == 0) return rahmen;   // nur ein Bild (z. B. Plank): Standbild
        final TextView phase = Ui.text(c, "Start", 11.5f, R.color.text_secondary, true);
        phase.setPadding(Ui.dp(c, 10), Ui.dp(c, 6), Ui.dp(c, 10), 0);
        rahmen.addView(phase, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));

        final Handler h = new Handler(Looper.getMainLooper());
        final boolean[] zustand = {false, true};   // [0] = Endposition sichtbar, [1] = läuft
        final Runnable schritt = new Runnable() {
            @Override
            public void run() {
                if (!v.isAttachedToWindow()) return;   // Dialog geschlossen
                zustand[0] = !zustand[0];
                v.setImageResource(zustand[0] ? b : a);
                phase.setText(zustand[0] ? "Ende" : "Start");
                h.postDelayed(this, WECHSEL_MS);
            }
        };
        v.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(android.view.View view) {
                if (zustand[1]) h.postDelayed(schritt, WECHSEL_MS);
            }

            @Override
            public void onViewDetachedFromWindow(android.view.View view) {
                h.removeCallbacks(schritt);
            }
        });
        rahmen.setOnClickListener(x -> {
            zustand[1] = !zustand[1];
            h.removeCallbacks(schritt);
            if (zustand[1]) h.postDelayed(schritt, 300);
            else phase.setText((zustand[0] ? "Ende" : "Start") + " · angehalten");
        });
        return rahmen;
    }

    // ------------------------------------------------------------------ Dialog „So geht's“

    static void zeigen(MainActivity a, String uebungId) {
        Context c = a;
        Daten.Uebung u = a.daten.uebung(uebungId);
        ScrollView sv = new ScrollView(c);
        LinearLayout box = Ui.spalte(c);
        int p = Ui.dp(c, 20);
        box.setPadding(p, Ui.dp(c, 4), p, Ui.dp(c, 8));
        sv.addView(box);

        box.addView(Ui.text(c, u.gruppe + " · " + Katalog.artName(u.art), 13, R.color.text_secondary, false));
        FrameLayout anim = animation(c, uebungId, 230);
        if (anim != null) {
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.topMargin = Ui.dp(c, 12);
            box.addView(anim, lp);
            boolean wechsel = bild(c, uebungId, 'b') != 0;
            String variante = bildHinweis(uebungId);
            if (variante != null) {
                TextView vt = Ui.text(c, variante, 12.5f, R.color.text, false);
                vt.setPadding(0, Ui.dp(c, 8), 0, 0);
                box.addView(vt);
            }
            TextView hinweis = Ui.text(c, (wechsel ? "Start- und Endposition im Wechsel · antippen zum Anhalten · " : "")
                    + BILDNACHWEIS, 11, R.color.text_secondary, false);
            hinweis.setPadding(0, Ui.dp(c, 6), 0, 0);
            box.addView(hinweis);
        }

        String tipps = tipps(uebungId);
        if (tipps != null) {
            TextView titel = Ui.label(c, "So geht's");
            box.addView(titel);
            for (String t : tipps.split("\\|")) {
                LinearLayout z = Ui.zeile(c);
                z.setGravity(Gravity.TOP);
                z.setPadding(0, Ui.dp(c, 5), 0, 0);
                z.addView(Ui.text(c, "•  ", 14.5f, R.color.primary, true));
                TextView tt = Ui.text(c, t.trim(), 14.5f, R.color.text, false);
                tt.setLineSpacing(Ui.dp(c, 2), 1f);
                z.addView(tt, Ui.gewicht(1));
                box.addView(z, Ui.breit());
            }
        } else if (anim == null) {
            TextView h = Ui.hinweis(c, "Für diese Übung gibt es keine Beschreibung in der App – das Video zeigt dir die Ausführung.");
            h.setPadding(0, Ui.dp(c, 12), 0, 0);
            box.addView(h);
        }

        TextView video = Ui.knopf(c, "Video auf YouTube ansehen", true, 0);
        video.setOnClickListener(v -> videoSuchen(a, u.name));
        LinearLayout.LayoutParams vlp = Ui.breit();
        vlp.topMargin = Ui.dp(c, 16);
        box.addView(video, vlp);
        TextView vh = Ui.text(c, "Öffnet die YouTube-Suche nach „" + suchbegriff(u.name) + "“.", 11.5f, R.color.text_secondary, false);
        vh.setPadding(0, Ui.dp(c, 6), 0, 0);
        box.addView(vh);

        new AlertDialog.Builder(c)
                .setTitle(u.name)
                .setView(sv)
                .setPositiveButton("Schließen", null)
                .setNeutralButton("Fortschritt", (d, w) -> a.oeffne(MainActivity.SEITE_UEBUNG, uebungId))
                .show();
    }

    private static String suchbegriff(String name) {
        return name.replace("(", "").replace(")", "") + " richtige Ausführung";
    }

    static void videoSuchen(MainActivity a, String name) {
        try {
            String q = URLEncoder.encode(suchbegriff(name), StandardCharsets.UTF_8.name());
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + q));
            a.startActivity(i);
        } catch (Exception e) {
            a.toast("YouTube konnte nicht geöffnet werden.");
        }
    }

    // ------------------------------------------------------------------ Tipps

    private static Map<String, String> tippListe;

    /** Ausführungstipps (durch „|“ getrennt) oder null. */
    static String tipps(String id) {
        if (tippListe == null) tippListe = laden();
        return tippListe.get(id);
    }

    private static Map<String, String> laden() {
        Map<String, String> m = new HashMap<>();
        // Brust
        m.put("bankdruecken", "Schulterblätter zusammen und nach unten ziehen, Füße fest am Boden|Griff etwas breiter als schulterbreit, Handgelenke gerade|Stange kontrolliert zur unteren Brust senken, Ellbogen ca. 45° vom Körper|Kraftvoll nach oben drücken, Po bleibt auf der Bank");
        m.put("bankdruecken_kh", "Hanteln auf den Oberschenkeln aufsetzen und beim Hinlegen mitnehmen|Schulterblätter zusammen, Hanteln auf Brusthöhe, Ellbogen leicht angewinkelt zum Körper|Nach oben drücken, oben nicht ganz zusammenschlagen|Langsam ablassen, bis die Oberarme etwa waagrecht sind");
        m.put("schraegbank", "Bank auf ca. 30° stellen – steiler belastet mehr die Schultern|Schulterblätter zurück und unten, Füße fest|Stange zur oberen Brust (unter dem Schlüsselbein) senken|Senkrecht nach oben drücken");
        m.put("schraegbank_kh", "Bank auf ca. 30°, Rücken und Kopf liegen an|Hanteln seitlich der oberen Brust, Unterarme senkrecht|Nach oben drücken und leicht zueinander führen|Langsam und tief ablassen, Dehnung in der Brust spüren");
        m.put("negativbank", "Beine sicher einhaken, Bank leicht abwärts geneigt|Stange zur unteren Brust senken|Ellbogen nicht zu weit abspreizen|Möglichst mit Partner sichern");
        m.put("brustpresse", "Sitz so einstellen, dass die Griffe auf Brusthöhe sind|Rücken bleibt an der Lehne, Schulterblätter zurück|Nach vorne drücken, Arme nicht ganz durchstrecken|Langsam zurück, bis die Brust gedehnt ist");
        m.put("butterfly", "Sitz so einstellen, dass die Griffe auf Schulter-/Brusthöhe sind|Arme leicht gebeugt, Winkel bleibt während der ganzen Bewegung gleich|Griffe vor der Brust zusammenführen, kurz die Brust anspannen|Langsam zurück, ohne dass das Gewicht abgelegt wird");
        m.put("fliegende_kh", "Auf der Flachbank, Hanteln über der Brust, Handflächen zueinander|Arme leicht gebeugt in einem weiten Bogen seitlich absenken|Nur so tief, bis ein Dehnen in der Brust zu spüren ist|Im gleichen Bogen wieder nach oben, als würdest du einen Baum umarmen");
        m.put("kabelzug_cross", "Rollen oben, Schritt nach vorne, Oberkörper leicht vorgeneigt|Arme leicht gebeugt, in einem Bogen nach unten-vorne zusammenführen|Unten kurz die Brust anspannen|Kontrolliert zurück, Schultern bleiben unten");
        m.put("dips_brust", "Oberkörper deutlich nach vorne neigen, Ellbogen etwas nach außen|Absenken, bis die Oberarme etwa waagrecht sind|Schultern nicht zu den Ohren ziehen|Kraftvoll hochdrücken; zu schwer? Mit Gummiband oder Maschine");
        m.put("liegestuetz", "Hände etwas breiter als schulterbreit, Körper bildet eine gerade Linie|Bauch und Po anspannen – kein Hohlkreuz, kein Hängebauch|Brust bis knapp über den Boden senken, Ellbogen ca. 45° vom Körper|Zu schwer? Auf den Knien oder mit Händen auf einer Bank");
        // Rücken
        m.put("kreuzheben", "Stange über der Fußmitte, hüftbreiter Stand, Schienbeine nah an der Stange|Rücken gerade, Brust raus, Schultern über der Stange|Aus den Beinen hochdrücken, Stange am Körper entlang führen|Oben Hüfte strecken, nicht nach hinten lehnen; beim Ablassen Hüfte zuerst nach hinten");
        m.put("klimmzug", "Obergriff etwas breiter als schulterbreit, aus dem vollen Hang starten|Schulterblätter zuerst nach unten ziehen, dann mit den Armen ziehen|Kinn über die Stange, Brust Richtung Stange|Kontrolliert ganz ablassen; zu schwer? Gummiband oder Klimmzugmaschine");
        m.put("klimmzug_eng", "Untergriff (Handflächen zu dir), etwa schulterbreit|Aus dem Hang Schulterblätter nach unten ziehen|Kinn über die Stange ziehen, Ellbogen nah am Körper|Langsam ablassen bis die Arme fast gestreckt sind");
        m.put("latzug", "Oberschenkel fest unter die Polster, Griff breit|Oberkörper leicht zurückgelehnt, Brust raus|Stange zur oberen Brust ziehen, Ellbogen nach unten führen|Langsam nach oben lassen, bis die Arme gestreckt sind – nicht schwungholen");
        m.put("latzug_eng", "Enger Parallelgriff (V-Griff), Oberkörper leicht zurück|Griff zur Brust ziehen, Ellbogen eng am Körper nach unten|Schulterblätter am Ende zusammenziehen|Kontrolliert zurück nach oben");
        m.put("rudern_lh", "Knie leicht gebeugt, Oberkörper ca. 45° vorgeneigt, Rücken gerade|Stange hängt unter den Schultern|Zum Bauchnabel ziehen, Ellbogen eng am Körper nach hinten|Schulterblätter zusammen, dann langsam ablassen – kein Schwung aus dem Rücken");
        m.put("rudern_kh", "Ein Knie und eine Hand auf der Bank, Rücken waagrecht und gerade|Hantel hängt senkrecht unter der Schulter|Ellbogen nah am Körper zur Hüfte ziehen|Oben kurz halten, langsam ablassen; Oberkörper nicht aufdrehen");
        m.put("rudern_kabel", "Aufrecht sitzen, Knie leicht gebeugt, Rücken gerade|Griff zum Bauch ziehen, Ellbogen nah am Körper|Schulterblätter am Ende zusammendrücken, Brust raus|Arme langsam strecken, ohne mit dem Oberkörper nach vorne zu kippen");
        m.put("rudern_maschine", "Brust ans Polster, Sitz so, dass die Griffe auf Brusthöhe sind|Griffe nach hinten ziehen, Ellbogen nah am Körper|Schulterblätter zusammendrücken|Langsam zurück, Schultern bleiben unten");
        m.put("t_bar", "Über der Stange stehen, Knie gebeugt, Rücken gerade, ca. 45° vorgeneigt|Griff zur Brust/zum Bauch ziehen|Schulterblätter zusammen, kurz halten|Kontrolliert ablassen, Rücken bleibt gerade");
        m.put("ueberzuege", "Vor dem Kabelzug stehen, Rolle oben, leicht vorgebeugt|Arme fast gestreckt, Stange in einem Bogen zu den Oberschenkeln ziehen|Bewegung kommt aus den Schultern, nicht aus den Ellbogen|Langsam zurück bis auf Kopfhöhe");
        m.put("hyperextension", "Hüfte liegt knapp vor dem Polster, Fersen fest eingehakt|Mit geradem Rücken nach unten beugen|Aus Po und unterem Rücken hochkommen bis zur geraden Linie|Oben nicht ins Hohlkreuz überstrecken");
        // Schultern
        m.put("schulterdruecken", "Stange auf Schulterhöhe, Griff etwas breiter als schulterbreit|Bauch und Po anspannen, kein Hohlkreuz|Stange senkrecht über den Kopf drücken, Kopf leicht zurück und wieder vor|Langsam bis Kinn-/Brusthöhe ablassen");
        m.put("schulterdruecken_kh", "Aufrecht sitzen, Rücken an der Lehne|Hanteln auf Ohrhöhe, Handflächen nach vorne|Über den Kopf drücken, oben nicht zusammenschlagen|Langsam bis auf Ohrhöhe ablassen");
        m.put("schulterpresse", "Sitz so einstellen, dass die Griffe auf Schulterhöhe sind|Rücken an der Lehne, Bauch fest|Nach oben drücken, Arme nicht ganz durchstrecken|Kontrolliert zurück bis Schulterhöhe");
        m.put("arnold", "Start: Hanteln vor dem Gesicht, Handflächen zu dir|Beim Hochdrücken die Hände nach außen drehen|Oben zeigen die Handflächen nach vorne|Auf dem Rückweg wieder eindrehen");
        m.put("seitheben", "Leicht vorgebeugt stehen, Arme leicht angewinkelt|Hanteln seitlich bis auf Schulterhöhe heben, Ellbogen führen|Schultern nicht hochziehen, kein Schwung|Langsam absenken – lieber leichter und sauber");
        m.put("seitheben_kabel", "Seitlich zum Kabel, Rolle unten, Griff in der entfernten Hand|Arm leicht gebeugt seitlich bis Schulterhöhe heben|Oberkörper bleibt ruhig|Langsam zurück, Spannung halten");
        m.put("frontheben", "Hanteln vor den Oberschenkeln, Arme leicht gebeugt|Abwechselnd oder gleichzeitig nach vorne bis Schulterhöhe heben|Nicht mit dem Oberkörper schwingen|Langsam absenken");
        m.put("reverse_fly", "An der Maschine: Brust ans Polster, Griffe auf Schulterhöhe|Arme leicht gebeugt in einem Bogen nach hinten führen|Schulterblätter zusammendrücken, Schultern unten lassen|Langsam zurück; mit Kurzhanteln: vorgebeugt, Rücken gerade");
        m.put("face_pull", "Seilgriff am Kabel auf Kopfhöhe|Seil zum Gesicht ziehen, Hände dabei auseinanderziehen|Ellbogen hoch und nach außen, Schulterblätter zusammen|Langsam zurück, Oberkörper bleibt ruhig");
        m.put("aufrechtes_rudern", "Griff etwa schulterbreit (nicht zu eng – schont die Schultern)|Stange nah am Körper bis knapp unter die Brust ziehen|Ellbogen führen und sind oben höher als die Hände|Langsam ablassen");
        m.put("shrugs", "Aufrecht stehen, Arme gestreckt, Gewicht seitlich oder vor dem Körper|Schultern gerade nach oben Richtung Ohren ziehen|Oben kurz halten – nicht kreisen|Langsam absenken");
        // Bizeps
        m.put("curl_lh", "Schulterbreiter Untergriff, aufrecht stehen|Ellbogen bleiben seitlich am Körper|Stange bis Schulterhöhe beugen, Bizeps anspannen|Langsam ganz ablassen – kein Schwung aus dem Rücken");
        m.put("curl_kh", "Aufrecht, Hanteln seitlich, Handflächen nach vorne|Ellbogen fest am Körper, Hanteln hochbeugen|Oben kurz anspannen|Langsam bis zur Streckung ablassen");
        m.put("hammer", "Hanteln seitlich, Handflächen zeigen zueinander (Hammergriff)|Ellbogen am Körper, Hanteln bis Schulterhöhe beugen|Handgelenke bleiben gerade|Langsam ablassen");
        m.put("scott", "Oberarme flach auf das Polster, Achseln am Polsterrand|Stange hochbeugen bis kurz vor senkrecht|Langsam ablassen, unten nicht ganz durchstrecken|Kein Schwung – der Oberkörper bleibt ruhig");
        m.put("curl_kabel", "Vor dem Kabel stehen, Rolle unten, Untergriff|Ellbogen am Körper, Griff zur Schulter beugen|Oben anspannen|Langsam zurück – das Kabel hält die Spannung");
        m.put("konzentration", "Sitzen, Ellbogen innen am Oberschenkel abstützen|Hantel zur Schulter beugen, Oberarm bewegt sich nicht|Oben kurz anspannen|Langsam ganz ablassen");
        // Trizeps
        m.put("trizeps_kabel", "Vor dem Kabel, Rolle oben, Oberkörper leicht vorgeneigt|Ellbogen fest seitlich am Körper|Stange nach unten drücken bis die Arme gestreckt sind|Langsam zurück bis Brusthöhe – Ellbogen bleiben stehen");
        m.put("trizeps_seil", "Seil am oberen Kabel, Ellbogen am Körper|Nach unten drücken und unten die Seilenden auseinanderziehen|Kurz anspannen|Langsam zurück, Oberarme bleiben ruhig");
        m.put("french_press", "Auf der Flachbank liegen, Stange mit gestreckten Armen über der Brust|Nur die Ellbogen beugen und die Stange zur Stirn senken|Oberarme bleiben senkrecht|Kontrolliert wieder strecken");
        m.put("trizeps_ueberkopf", "Hantel mit beiden Händen hinter dem Kopf halten|Ellbogen zeigen nach oben und bleiben nah am Kopf|Arme nach oben strecken|Langsam hinter den Kopf ablassen – kein Hohlkreuz");
        m.put("enges_bankdruecken", "Griff etwa schulterbreit (nicht enger – schont die Handgelenke)|Ellbogen nah am Körper führen|Stange zur unteren Brust senken|Nach oben drücken, Trizeps arbeitet");
        m.put("dips", "Oberkörper möglichst aufrecht, Ellbogen nach hinten|Absenken bis die Oberarme etwa waagrecht sind|Schultern unten lassen|Kraftvoll hochdrücken; zu schwer? Mit Band oder an der Bank");
        m.put("kickbacks", "Vorgebeugt, eine Hand und ein Knie auf der Bank|Oberarm parallel zum Oberkörper und bleibt dort|Unterarm nach hinten strecken bis der Arm gerade ist|Langsam zurück bis 90°");
        // Beine
        m.put("kniebeuge", "Stange auf dem oberen Rücken, Füße schulterbreit, Zehen leicht nach außen|Brust raus, Bauch fest, Blick nach vorne|Hüfte nach hinten und unten, Knie zeigen in Richtung Zehen|Mindestens bis Oberschenkel waagrecht, dann aus den Fersen hochdrücken");
        m.put("frontkniebeuge", "Stange vorne auf den Schultern, Ellbogen hoch|Oberkörper bleibt aufrecht|Tief in die Hocke, Knie nach außen|Aus den Fersen hochdrücken, Ellbogen nicht fallen lassen");
        m.put("beinpresse", "Füße schulterbreit mittig auf der Platte, Rücken flach an der Lehne|Langsam ablassen, bis die Knie etwa 90° gebeugt sind|Po bleibt auf dem Sitz – nicht einrollen|Hochdrücken, Knie oben nicht ganz durchstrecken");
        m.put("hackenschmidt", "Schultern unter die Polster, Rücken an der Lehne|Füße schulterbreit auf der Platte|Langsam tief absenken, Knie zeigen zu den Zehen|Aus den Fersen hochdrücken, Knie nicht ganz durchstrecken");
        m.put("beinstrecker", "Lehne so einstellen, dass das Knie an der Drehachse liegt|Polster knapp über den Füßen|Beine strecken und oben kurz anspannen|Langsam zurück, Gewicht nicht absetzen");
        m.put("beinbeuger", "Bauchlage, Knie knapp hinter dem Polsterende|Polster liegt über den Fersen|Fersen zum Po ziehen, Hüfte bleibt auf dem Polster|Langsam strecken");
        m.put("beinbeuger_sitz", "Knie an der Drehachse, Oberschenkel unter dem Polster fixiert|Unterschenkel nach unten-hinten beugen|Kurz anspannen|Langsam zurück");
        m.put("rumaenisch", "Stange vor den Oberschenkeln, Knie leicht gebeugt|Hüfte nach hinten schieben, Stange am Bein entlang absenken|Rücken bleibt gerade – runter bis Dehnung in den Oberschenkelrückseiten|Hüfte nach vorne strecken, Po anspannen");
        m.put("glute_ham_raise", "Knie hinter dem Polster, Fersen fest unter den Fußrollen eingehakt|Aus der aufrechten Position langsam mit geradem Körper nach vorne absenken|Mit den Oberschenkelrückseiten (und dem Po) wieder hochziehen|Zu schwer? Mit den Händen am Boden abstoßen oder nur den unteren Teil machen");
        m.put("ausfallschritte", "Großer Schritt nach vorne, Oberkörper aufrecht|Hinteres Knie Richtung Boden senken|Vorderes Knie bleibt über dem Fuß, nicht nach innen|Über die vordere Ferse zurückdrücken");
        m.put("bulgarisch", "Hinterer Fuß auf der Bank, vorderer Fuß ca. einen großen Schritt davor|Senkrecht nach unten absenken, Oberkörper leicht vorgeneigt|Vorderes Knie über dem Fuß|Über die vordere Ferse hochdrücken");
        m.put("goblet", "Kurzhantel oder Kettlebell vor der Brust halten|Füße etwas breiter als schulterbreit|Tief in die Hocke, Ellbogen zwischen die Knie|Oberkörper aufrecht, aus den Fersen hochdrücken");
        m.put("adduktoren", "Aufrecht sitzen, Polster an den Innenseiten der Knie|Beine kontrolliert zusammendrücken|Kurz halten|Langsam öffnen, nicht zurückfedern lassen");
        m.put("abduktoren", "Aufrecht sitzen, Polster an den Außenseiten der Knie|Beine nach außen drücken|Kurz halten|Langsam zurück");
        m.put("kniebeuge_kg", "Füße schulterbreit, Arme nach vorne für das Gleichgewicht|Hüfte nach hinten und unten, Rücken gerade|So tief wie möglich, Fersen bleiben am Boden|Hochdrücken und oben Po anspannen");
        // Po
        m.put("hip_thrust", "Oberer Rücken an einer Bank, Stange (gepolstert) auf der Hüfte|Füße hüftbreit, Schienbeine oben etwa senkrecht|Hüfte nach oben drücken bis Körper und Oberschenkel eine Linie bilden|Oben Po fest anspannen, Kinn leicht zur Brust, langsam ablassen");
        m.put("glute_bridge", "Rückenlage, Knie gebeugt, Füße hüftbreit nah am Po|Hüfte nach oben drücken bis Schultern, Hüfte und Knie eine Linie bilden|Oben Po anspannen, kein Hohlkreuz|Langsam absenken");
        m.put("kickback_kabel", "Fußschlaufe am unteren Kabel, an der Maschine festhalten|Gestrecktes Bein nach hinten führen|Bewegung aus dem Po, Oberkörper bleibt ruhig|Langsam zurück");
        // Waden
        m.put("wadenheben_stehend", "Fußballen auf einer Erhöhung, Fersen frei|Fersen tief absenken – Dehnung spüren|So hoch wie möglich auf die Zehenspitzen drücken|Oben kurz halten, Knie bleiben gestreckt");
        m.put("wadenheben_sitzend", "Fußballen auf der Stufe, Polster auf den Oberschenkeln|Fersen tief absenken|Hoch auf die Zehenspitzen drücken, kurz halten|Langsam ablassen");
        m.put("wadenheben_presse", "Nur die Fußballen unten auf der Platte, Beine fast gestreckt|Platte mit den Zehen wegdrücken|Langsam zurück bis zur Dehnung|Knie nicht beugen");
        // Bauch
        m.put("crunch", "Rückenlage, Knie gebeugt, Hände an den Schläfen (nicht am Kopf ziehen)|Schulterblätter mit dem Bauch vom Boden einrollen|Unterer Rücken bleibt am Boden|Ausatmen beim Hochkommen, langsam zurück");
        m.put("crunch_kabel", "Vor dem Kabel knien, Seil neben dem Kopf halten|Oberkörper einrollen, Ellbogen Richtung Knie|Hüfte bleibt stehen – die Bewegung kommt aus dem Bauch|Langsam zurück");
        m.put("crunch_maschine", "Sitz so einstellen, dass die Polster auf der Brust bzw. die Griffe auf Schulterhöhe sind|Oberkörper einrollen, nicht mit den Armen ziehen|Unten kurz anspannen|Langsam zurück");
        m.put("beinheben", "An der Stange hängen, Schultern aktiv nach unten|Beine (gestreckt oder angewinkelt) nach vorne-oben heben|Becken dabei leicht einrollen, nicht schwingen|Langsam absenken");
        m.put("russian_twist", "Sitzen, Oberkörper leicht nach hinten, Füße angehoben oder am Boden|Rücken gerade, Bauch fest|Oberkörper von Seite zu Seite drehen, Hände/Gewicht neben die Hüfte|Kontrolliert, nicht reißen");
        m.put("ab_roller", "Auf den Knien, Rad unter den Schultern|Bauch und Po fest, langsam nach vorne rollen|Nur so weit, wie der Rücken gerade bleibt – kein Hohlkreuz|Mit dem Bauch zurückziehen");
        m.put("plank", "Unterarme unter den Schultern, Körper bildet eine gerade Linie|Bauch und Po anspannen, Becken leicht einrollen|Kopf in Verlängerung der Wirbelsäule|Ruhig weiteratmen – lieber kürzer und sauber");
        m.put("seitstuetz", "Seitlich auf einem Unterarm, Ellbogen unter der Schulter|Hüfte anheben, Körper bildet eine gerade Linie|Hüfte nicht absinken lassen|Halten, dann Seite wechseln");
        m.put("mountain_climber", "Liegestützposition, Hände unter den Schultern|Abwechselnd die Knie zügig zur Brust ziehen|Hüfte bleibt tief, Rücken gerade|Gleichmäßig weiteratmen");
        // Ganzkörper
        m.put("burpees", "Aus dem Stand in die Hocke, Hände auf den Boden|Beine nach hinten in den Liegestütz springen (optional Liegestütz)|Füße wieder nach vorne springen|Explosiv hochspringen, Arme über den Kopf");
        m.put("kettlebell_swing", "Füße etwas breiter als schulterbreit, Kettlebell vor dir|Hüfte nach hinten schieben, Kettlebell zwischen den Beinen durchschwingen|Hüfte kraftvoll nach vorne strecken – die Kraft kommt aus der Hüfte, nicht aus den Armen|Kettlebell schwingt bis etwa Brusthöhe, Rücken bleibt gerade");
        m.put("farmers_walk", "Schwere Hanteln seitlich, aufrecht stehen|Schultern zurück und unten, Bauch fest|Mit kurzen, kontrollierten Schritten gehen|Zeit oder Strecke festlegen");
        m.put("thruster", "Stange vorne auf den Schultern (wie Frontkniebeuge)|Tief in die Hocke|Kraftvoll hochdrücken und den Schwung nutzen, um die Stange über den Kopf zu drücken|Stange zurück auf die Schultern und direkt in die nächste Hocke");
        m.put("umsetzen", "Stange über der Fußmitte, Rücken gerade wie beim Kreuzheben|Explosiv aus Beinen und Hüfte strecken|Stange nah am Körper hochziehen und unter die Stange tauchen|In der vorderen Kniebeugeposition fangen – erst mit wenig Gewicht üben");
        m.put("hampelmann", "Aufrecht stehen, Arme seitlich|Springen: Beine grätschen und Arme über den Kopf|Zurückspringen in die Ausgangsposition|Locker und gleichmäßig, auf den Fußballen landen");
        // Cardio
        m.put("laufband", "Aufrecht laufen, nicht an den Griffen festhalten|1 % Steigung entspricht etwa dem Laufen draußen|Locker starten, die ersten 5 Minuten zum Aufwärmen|Eintragen: Minuten und Kilometer (zeigt das Laufband an)");
        m.put("ergometer", "Sattel so hoch, dass das Bein unten fast gestreckt ist|Gleichmäßig treten, Oberkörper ruhig|Widerstand so wählen, dass du dich noch unterhalten könntest (Grundlage)|Eintragen: Minuten und Kilometer");
        m.put("crosstrainer", "Aufrecht stehen, ganze Fußsohle auf den Pedalen|Arme aktiv mitarbeiten lassen|Gleichmäßiges Tempo halten|Eintragen: Minuten und Kilometer");
        m.put("rudergeraet", "Reihenfolge beim Zug: Beine – Oberkörper – Arme|Rücken bleibt gerade, Griff zum unteren Brustbein|Zurück in umgekehrter Reihenfolge: Arme – Oberkörper – Beine|Ruhiger Rhythmus, Zug kraftvoll, Rückweg langsam");
        m.put("stepper", "Aufrecht bleiben, nicht auf die Griffe stützen|Ganze Fußsohle aufsetzen|Gleichmäßiges Tempo|Eintragen: Minuten (und ggf. Strecke/Höhe)");
        m.put("seilspringen", "Seillänge: Griffe reichen bis unter die Achseln|Aus den Handgelenken drehen, Ellbogen nah am Körper|Auf den Fußballen kleine Sprünge|Am Anfang in Intervallen, z. B. 30 s springen, 30 s Pause");
        return m;
    }
}
