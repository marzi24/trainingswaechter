package de.marcel.trainingswaechter;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Der Bildschirm der App mit der Navigation unten:
 * „Training“, „Pläne“, „Verlauf“, „Fortschritt“ und „Mehr“.
 *
 * Was in den Reitern steht, bauen die Klassen Tab*.java zusammen;
 * das laufende Training baut TrainingAnsicht.java.
 */
public class MainActivity extends Activity {

    static final int TAB_TRAINING = 0;
    static final int TAB_PLAENE = 1;
    static final int TAB_VERLAUF = 2;
    static final int TAB_FORTSCHRITT = 3;
    static final int TAB_MEHR = 4;

    private static final String[] TAB_NAMEN = {"Training", "Pläne", "Verlauf", "Fortschritt", "Mehr"};
    private static final int[] TAB_ICONS = {R.drawable.ic_hantel, R.drawable.ic_list, R.drawable.ic_kalender,
            R.drawable.ic_trend, R.drawable.ic_mehr};

    // Unterseiten (werden über dem Reiter angezeigt, „Zurück“ führt zum Reiter)
    static final int SEITE_KEINE = 0;
    static final int SEITE_TRAINING = 1;     // param = Trainings-ID
    static final int SEITE_UEBUNG = 2;       // param = Übungs-ID
    static final int SEITE_PLAN = 3;         // param = Plan-ID
    static final int SEITE_BEARBEITEN = 4;   // bearbeitung = Kopie eines Trainings

    // Einstellungen
    static final String PREF_PAUSE = "standardPause";
    static final String PREF_WACH = "bildschirmWach";
    static final String PREF_UHR = "uhrVerbunden";
    static final String PREF_UHR_LETZTER = "uhrLetzterAbgleich";

    static final String EXTRA_TRAINING = "zumTraining";

    private static final int REQ_EXPORT = 1;
    private static final int REQ_IMPORT = 2;
    private static final int REQ_HC = 3;
    private static final int REQ_BENACHRICHTIGUNG = 4;
    private static final int REQ_PLAN_EXPORT = 5;
    private static final int REQ_PLAN_IMPORT = 6;
    private static final int REQ_TRAINING_IMPORT = 7;
    /** Welcher Plan exportiert wird ("" = alle) */
    private String planExportId = "";
    private static final String STATE_TAB = "tab";
    private static final long UHR_ABSTAND_MS = 20 * 60 * 1000L;

    /** Die gerade sichtbare Activity (für den Pausen-Wecker) */
    static MainActivity sichtbar;

    Daten daten;
    SharedPreferences prefs;

    private LinearLayout inhalt;
    private ScrollView scroll;
    TextView fab;
    /** Schwebende Leiste unten für den Pausen-Timer (füllt TrainingAnsicht) */
    FrameLayout pauseLeiste;
    private final FrameLayout[] navPills = new FrameLayout[TAB_NAMEN.length];
    private final ImageView[] navIcons = new ImageView[TAB_NAMEN.length];
    private final TextView[] navLabels = new TextView[TAB_NAMEN.length];
    int tab = TAB_TRAINING;

    int seite = SEITE_KEINE;
    String seitenParam = "";
    /** Kopie des Trainings, das gerade nachträglich bearbeitet wird */
    Daten.Training bearbeitung;

    // Zustand einzelner Reiter
    java.time.YearMonth verlaufMonat = java.time.YearMonth.now();
    int fortschrittArt = 0;          // 0 = Übungen, 1 = Körper
    int uebungMessung = -1;          // gewählte Messgröße im Übungsdiagramm
    int koerperMessung = 0;          // gewählter Körperwert im Diagramm
    boolean uhrLaeuft = false;
    String uhrMeldung = null;

    // Wird jede Sekunde aufgefrischt, solange ein Training läuft (von TrainingAnsicht gesetzt)
    TrainingAnsicht ansicht;
    private final Handler takt = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (ansicht != null) ansicht.tick();
            takt.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        daten = Daten.get(this);
        prefs = getSharedPreferences("einstellungen", MODE_PRIVATE);
        Pause.kanaeleAnlegen(this);

        inhalt = findViewById(R.id.inhalt);
        scroll = findViewById(R.id.scroll);
        fab = findViewById(R.id.btnFab);
        pauseLeiste = findViewById(R.id.pauseLeiste);
        // ScrollView setzt das im eigenen Konstruktor zurück – deshalb hier im Code:
        // Die Liste selbst kann den Fokus übernehmen, bevor ein Eingabefeld ihn bekommt.
        scroll.setFocusableInTouchMode(true);
        scroll.setDescendantFocusability(android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS);

        navigationBauen();
        if (savedInstanceState != null) tab = savedInstanceState.getInt(STATE_TAB, TAB_TRAINING);
        else extrasAuswerten(getIntent());
        zeigeTab(tab);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && intent.getBooleanExtra(EXTRA_TRAINING, false)) {
            seite = SEITE_KEINE;
            zeigeTab(TAB_TRAINING);
        } else if (intent != null && intent.hasExtra("tab")) {
            extrasAuswerten(intent);
            zeigeTab(tab);
        }
    }

    /** Direkt einen Reiter/eine Seite öffnen (für die automatischen Screenshots). */
    private void extrasAuswerten(Intent i) {
        if (i == null || !i.hasExtra("tab")) return;
        tab = Math.max(0, Math.min(TAB_NAMEN.length - 1, i.getIntExtra("tab", TAB_TRAINING)));
        fortschrittArt = i.getIntExtra("art", 0);
        seite = i.getIntExtra("seite", SEITE_KEINE);
        if (seite == SEITE_BEARBEITEN) seite = SEITE_KEINE;
        String p = i.getStringExtra("param");
        seitenParam = p == null ? "" : p;
    }

    @Override
    protected void onResume() {
        super.onResume();
        sichtbar = this;
        bildschirmWachPruefen();
        if (daten.aktiv != null) {
            // Pause während der App-Abwesenheit abgelaufen?
            if (daten.aktiv.pauseEnde > 0 && daten.aktiv.pauseEnde < System.currentTimeMillis()) {
                daten.aktiv.pauseEnde = 0;
            }
            Pause.laeuftAnzeigen(this, daten.aktiv);
        }
        takt.removeCallbacks(tick);
        takt.post(tick);
        if (prefs.getBoolean(PREF_UHR, false)
                && System.currentTimeMillis() - prefs.getLong(PREF_UHR_LETZTER, 0) > UHR_ABSTAND_MS) {
            uhrAbgleichen(false);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sichtbar == this) sichtbar = null;
        takt.removeCallbacks(tick);
        if (daten.aktiv != null) daten.speichern();   // gerade Getipptes sicher ablegen
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(STATE_TAB, tab);
    }

    @Override
    public void onBackPressed() {
        if (seite != SEITE_KEINE) {
            if (seite == SEITE_BEARBEITEN) {
                TrainingAnsicht.bearbeitungAbbrechen(this);
                return;
            }
            zurueck();
        } else if (tab != TAB_TRAINING) {
            zeigeTab(TAB_TRAINING);
        } else {
            super.onBackPressed();
        }
    }

    // ------------------------------------------------------------------ Navigation

    private void navigationBauen() {
        LinearLayout nav = findViewById(R.id.navBar);
        for (int i = 0; i < TAB_NAMEN.length; i++) {
            final int t = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            item.setBackgroundResource(randlos());
            item.setOnClickListener(v -> {
                seite = SEITE_KEINE;
                zeigeTab(t);
            });

            FrameLayout pill = new FrameLayout(this);
            ImageView icon = new ImageView(this);
            icon.setImageResource(TAB_ICONS[i]);
            pill.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
            item.addView(pill, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 32)));

            TextView label = Ui.text(this, TAB_NAMEN[i], 12, R.color.text_secondary, true);
            label.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2), 0);
            label.setSingleLine(true);
            label.setGravity(Gravity.CENTER);
            label.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            item.addView(label, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    Ui.dp(this, 20)));

            navPills[i] = pill;
            navIcons[i] = icon;
            navLabels[i] = label;
            nav.addView(item, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }
    }

    private int randlos() {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true);
        return tv.resourceId;
    }

    void zeigeTab(int t) {
        tab = t;
        for (int i = 0; i < TAB_NAMEN.length; i++) {
            boolean aktiv = i == t;
            navPills[i].setBackgroundResource(aktiv ? R.drawable.bg_nav_pill : 0);
            int farbe = getColor(aktiv ? R.color.primary : R.color.text_secondary);
            navIcons[i].setImageTintList(ColorStateList.valueOf(farbe));
            navLabels[i].setTextColor(aktiv ? getColor(R.color.text) : farbe);
        }
        neuZeichnen(false);
    }

    /** Unterseite öffnen (z. B. Details eines Trainings). */
    void oeffne(int s, String param) {
        seite = s;
        seitenParam = param == null ? "" : param;
        neuZeichnen(false);
    }

    void zurueck() {
        seite = SEITE_KEINE;
        bearbeitung = null;
        neuZeichnen(false);
    }

    /** Baut den aktuellen Bildschirm neu auf. Die Scroll-Position bleibt erhalten. */
    void neuZeichnen() {
        neuZeichnen(true);
    }

    /** Neu aufbauen; positionBehalten = false springt nach oben (neue Seite). */
    void neuZeichnen(boolean positionBehalten) {
        final int y = positionBehalten ? scroll.getScrollY() : 0;
        inhalt.removeAllViews();
        ansicht = null;
        pauseLeiste.removeAllViews();
        pauseLeiste.setVisibility(View.GONE);
        fab.setVisibility(View.GONE);
        fab.setOnClickListener(null);
        if (seite == SEITE_TRAINING) {
            TabVerlauf.detail(this, inhalt, seitenParam);
        } else if (seite == SEITE_UEBUNG) {
            TabFortschritt.uebungDetail(this, inhalt, seitenParam);
        } else if (seite == SEITE_PLAN) {
            TabPlaene.planSeite(this, inhalt, seitenParam);
        } else if (seite == SEITE_BEARBEITEN && bearbeitung != null) {
            ansicht = new TrainingAnsicht(this, bearbeitung, true);
            ansicht.bauen(inhalt);
        } else {
            seite = SEITE_KEINE;
            switch (tab) {
                case TAB_PLAENE:
                    TabPlaene.bauen(this, inhalt);
                    break;
                case TAB_VERLAUF:
                    TabVerlauf.bauen(this, inhalt);
                    break;
                case TAB_FORTSCHRITT:
                    TabFortschritt.bauen(this, inhalt);
                    break;
                case TAB_MEHR:
                    TabMehr.bauen(this, inhalt);
                    break;
                default:
                    if (daten.aktiv != null) {
                        ansicht = new TrainingAnsicht(this, daten.aktiv, false);
                        ansicht.bauen(inhalt);
                    } else {
                        TabStart.bauen(this, inhalt);
                    }
            }
        }
        bildschirmWachPruefen();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    /** Eingabefeld verlassen und Tastatur schließen – ohne dass die Liste springt. */
    void eingabeBeenden() {
        View fokus = getCurrentFocus();
        if (!(fokus instanceof android.widget.EditText)) return;   // kein Feld aktiv → nichts tun
        scroll.requestFocus();
        {
            android.view.inputmethod.InputMethodManager imm = getSystemService(android.view.inputmethod.InputMethodManager.class);
            if (imm != null) imm.hideSoftInputFromWindow(fokus.getWindowToken(), 0);
        }
    }

    void nachUntenScrollen() {
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    void toastLang(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    int standardPause() {
        return prefs.getInt(PREF_PAUSE, 90);
    }

    /** Während eines Trainings den Bildschirm anlassen (abschaltbar). */
    void bildschirmWachPruefen() {
        boolean wach = daten.aktiv != null && tab == TAB_TRAINING && seite == SEITE_KEINE
                && prefs.getBoolean(PREF_WACH, true);
        if (wach) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** Vom Pausen-Wecker aufgerufen. */
    void pauseVorbei() {
        if (ansicht != null) ansicht.tick();
    }

    // ------------------------------------------------------------------ Training starten

    void trainingStarten(Daten.Training t) {
        if (daten.aktiv != null) {
            toast("Es läuft schon ein Training.");
            seite = SEITE_KEINE;
            zeigeTab(TAB_TRAINING);
            return;
        }
        t.start = System.currentTimeMillis();
        t.ende = 0;
        daten.aktiv = t;
        daten.speichern();
        benachrichtigungenErfragen();
        Pause.laeuftAnzeigen(this, t);
        seite = SEITE_KEINE;
        zeigeTab(TAB_TRAINING);
    }

    /** Training aus einem Plan-Tag zusammenstellen. */
    void planTagStarten(Daten.Plan p, int tagNr) {
        if (p == null || tagNr < 0 || tagNr >= p.tage.size()) return;
        Daten.PlanTag tag = p.tage.get(tagNr);
        Daten.Training t = new Daten.Training();
        t.name = tag.name.isEmpty() ? p.name : tag.name;
        t.planId = p.id;
        t.planTag = tagNr;
        for (Daten.PlanUebung pu : tag.uebungen) {
            Daten.Eintrag e = new Daten.Eintrag();
            e.uebungId = pu.uebungId;
            e.pause = pu.pause;
            e.ziel = pu.wdh;
            TrainingAnsicht.saetzeAnlegen(daten, e, Math.max(1, pu.saetze), pu.aufwaermen, pu.griff);
            t.eintraege.add(e);
        }
        trainingStarten(t);
    }

    void freiesTraining() {
        Daten.Training t = new Daten.Training();
        t.name = "Freies Training";
        trainingStarten(t);
    }

    /** Ein früheres Training mit denselben Übungen noch einmal machen. */
    void wiederholen(Daten.Training vorlage) {
        Daten.Training t = new Daten.Training();
        t.name = vorlage.name;
        for (Daten.Eintrag alt : vorlage.eintraege) {
            Daten.Eintrag e = new Daten.Eintrag();
            e.uebungId = alt.uebungId;
            e.pause = alt.pause;
            e.ziel = alt.ziel;
            int n = Math.max(1, alt.saetze.size() - alt.aufwaermSaetze());
            TrainingAnsicht.saetzeAnlegen(daten, e, n, alt.aufwaermSaetze(), null);
            t.eintraege.add(e);
        }
        trainingStarten(t);
    }

    private void benachrichtigungenErfragen() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_BENACHRICHTIGUNG);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_BENACHRICHTIGUNG && daten.aktiv != null) Pause.laeuftAnzeigen(this, daten.aktiv);
        if (requestCode == REQ_HC) {   // ab Android 14
            boolean ok;
            try {
                ok = Gesundheit.ergebnisBerechtigung(permissions, grantResults);
            } catch (Exception e) {
                ok = false;
            }
            uhrRechteErgebnis(ok);
        }
    }

    /** Nach dem Dialog „Zugriff erlauben“ von Health Connect. */
    private void uhrRechteErgebnis(boolean ok) {
        if (ok) {
            prefs.edit().putBoolean(PREF_UHR, true).putLong(PREF_UHR_LETZTER, 0).apply();
            uhrMeldung = null;
            toast("Verbunden – Daten werden geholt …");
            uhrAbgleichen(true);
            return;
        }
        neuZeichnen();
        // Android zeigt den Dialog nach zweimaligem Ablehnen nicht mehr – dann von Hand erlauben
        new AlertDialog.Builder(this)
                .setTitle("Kein Zugriff erteilt")
                .setMessage("Die App braucht mindestens das Recht, Trainings zu lesen.\n\n"
                        + "Erlaube es in Health Connect von Hand: dort „Trainingswächter“ antippen und "
                        + "„Alle zulassen“ (bzw. Training, Herzfrequenz, Kalorien, Strecke) einschalten. "
                        + "Danach hier nochmal „Mit Health Connect verbinden“ tippen.")
                .setPositiveButton("Health Connect öffnen", (d, w) -> Gesundheit.rechteSeiteOeffnen(this))
                .setNegativeButton("Später", null)
                .show();
    }

    // ------------------------------------------------------------------ Uhr / Health Connect

    void uhrVerbinden() {
        int status = Gesundheit.status(this);
        if (status == 2) {
            new AlertDialog.Builder(this)
                    .setTitle("Health Connect nicht gefunden")
                    .setMessage("Auf diesem Handy ist Health Connect nicht verfügbar. Ab Android 14 ist es fest eingebaut, "
                            + "bei älteren Versionen gibt es die App „Health Connect“ im Play Store.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        if (status == 1) {
            new AlertDialog.Builder(this)
                    .setTitle("Health Connect aktualisieren")
                    .setMessage("Health Connect muss erst aktualisiert werden (Play Store → „Health Connect“).")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            boolean schon = Gesundheit.hatRechte(app);
            runOnUiThread(() -> {
                if (schon) {
                    uhrRechteErgebnis(true);
                    return;
                }
                try {
                    Gesundheit.anfragen(this, REQ_HC);
                } catch (Exception e) {
                    toast("Health Connect konnte nicht geöffnet werden.");
                    uhrRechteErgebnis(false);
                }
            });
        }).start();
    }

    void uhrTrennen() {
        prefs.edit().putBoolean(PREF_UHR, false).apply();
        uhrMeldung = null;
        neuZeichnen();
        new AlertDialog.Builder(this)
                .setTitle("Verbindung getrennt")
                .setMessage("Die App holt keine Daten mehr von der Uhr. Bereits übernommene Trainings bleiben erhalten.\n\n"
                        + "Um den Zugriff ganz zu entziehen, öffne Health Connect und entferne dort den Trainingswächter.")
                .setPositiveButton("Health Connect öffnen", (d, w) -> Gesundheit.einstellungenOeffnen(this))
                .setNegativeButton("Fertig", null)
                .show();
    }

    /** Trainings und Werte von der Uhr holen (im Hintergrund). */
    void uhrAbgleichen(boolean vonHand) {
        if (uhrLaeuft) return;
        uhrLaeuft = true;
        if (vonHand) neuZeichnen();
        final List<UhrAbgleich.Anfrage> anfragen = UhrAbgleich.anfragen(daten);
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            boolean rechte = Gesundheit.hatRechte(app);
            UhrAbgleich.Rohdaten r = rechte ? UhrAbgleich.holen(app, anfragen) : null;
            runOnUiThread(() -> {
                uhrLaeuft = false;
                if (!rechte) {
                    uhrMeldung = "Kein Zugriff – bitte erneut verbinden.";
                    if (vonHand) toast(uhrMeldung);
                    neuZeichnen();
                    return;
                }
                UhrAbgleich.Ergebnis e = UhrAbgleich.anwenden(daten, r,
                        prefs.getStringSet("uhrGestrichen", new java.util.HashSet<>()));
                daten.speichern();
                if (e.fehler == null) prefs.edit().putLong(PREF_UHR_LETZTER, System.currentTimeMillis()).apply();
                if (e.fehler != null) uhrMeldung = e.fehler;
                else if (e.neu + e.ergaenzt == 0) uhrMeldung = "Alles aktuell.";
                else uhrMeldung = (e.neu > 0 ? Fmt.anzahl(e.neu, "Aktivität", "Aktivitäten") + " übernommen" : "")
                            + (e.neu > 0 && e.ergaenzt > 0 ? ", " : "")
                            + (e.ergaenzt > 0 ? Fmt.anzahl(e.ergaenzt, "Training", "Trainings") + " mit Puls ergänzt" : "")
                            + ".";
                if (vonHand || e.neu > 0) toast(uhrMeldung);
                neuZeichnen();
            });
        }).start();
    }

    /** Nach dem Beenden: Puls und Kalorien für dieses Training von der Uhr holen. */
    void werteVonUhr(final Daten.Training t) {
        if (!prefs.getBoolean(PREF_UHR, false)) return;
        final android.content.Context app = getApplicationContext();
        final long start = t.start, ende = t.ende;
        new Thread(() -> {
            org.json.JSONObject o = UhrAbgleich.werteHolen(app, start, ende);
            runOnUiThread(() -> {
                Daten.Training echt = daten.training(t.id);
                if (echt != null && UhrAbgleich.werteEintragen(echt, o)) {
                    daten.speichern();
                    if (seite == SEITE_TRAINING || tab == TAB_VERLAUF || tab == TAB_TRAINING) neuZeichnen();
                }
            });
        }).start();
    }

    // ------------------------------------------------------------------ Sicherung

    void exportieren() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "trainingswaechter-sicherung-" + LocalDate.now() + ".json");
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            toast("Kein Dateimanager gefunden.");
        }
    }

    void importieren() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            toast("Kein Dateimanager gefunden.");
        }
    }

    /** Frühere Trainings aus einer CSV-Datei übernehmen (Hevy, Strong oder eigene Tabelle). */
    void trainingsImportieren() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_TRAINING_IMPORT);
        } catch (Exception e) {
            toast("Kein Dateimanager gefunden.");
        }
    }

    /** Einen Plan (oder mit id = null alle Pläne) als Datei speichern – z. B. in Google Drive oder Downloads. */
    void planExportieren(String id) {
        Daten.Plan p = id == null ? null : daten.plan(id);
        if (id != null && p == null) return;
        if (daten.plaene.isEmpty()) {
            toast("Noch keine Pläne vorhanden.");
            return;
        }
        planExportId = id == null ? "" : id;
        String name = p == null ? "Trainingsplaene" : p.name.replaceAll("[^A-Za-z0-9ÄÖÜäöüß _-]", "").trim();
        if (name.isEmpty()) name = "Trainingsplan";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, name + ".json");
        try {
            startActivityForResult(i, REQ_PLAN_EXPORT);
        } catch (Exception e) {
            toast("Kein Dateimanager gefunden.");
        }
    }

    void planImportieren() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_PLAN_IMPORT);
        } catch (Exception e) {
            toast("Kein Dateimanager gefunden.");
        }
    }

    private void planDateiGelesen(String json) {
        final List<Daten.Plan> gelesen;
        try {
            gelesen = Daten.plaeneLesen(json);
        } catch (Exception e) {
            toast("In der Datei wurde kein Trainingsplan gefunden.");
            return;
        }
        StringBuilder b = new StringBuilder();
        for (Daten.Plan p : gelesen) {
            int uebungen = 0;
            for (Daten.PlanTag t : p.tage) uebungen += t.uebungen.size();
            b.append("• ").append(p.name.isEmpty() ? "Plan" : p.name).append(" (")
                    .append(Fmt.anzahl(p.tage.size(), "Tag", "Tage")).append(", ")
                    .append(Fmt.anzahl(uebungen, "Übung", "Übungen")).append(")\n");
        }
        b.append("\nDeine vorhandenen Pläne bleiben unverändert.");
        new AlertDialog.Builder(this)
                .setTitle(gelesen.size() == 1 ? "Plan importieren?" : gelesen.size() + " Pläne importieren?")
                .setMessage(b.toString())
                .setPositiveButton(gelesen.size() == 1 ? "Importieren & aktiv setzen" : "Importieren", (d, w) -> {
                    try {
                        List<Daten.Plan> neu = daten.plaeneImportieren(json);
                        if (neu.size() == 1) {
                            daten.aktiverPlan = neu.get(0).id;
                            daten.speichern();
                            toast("„" + neu.get(0).name + "“ importiert und als aktiver Plan gewählt.");
                            tab = TAB_PLAENE;
                            zeigeTab(TAB_PLAENE);
                            oeffne(SEITE_PLAN, neu.get(0).id);
                        } else {
                            toast(Fmt.anzahl(neu.size(), "Plan", "Pläne") + " importiert.");
                            seite = SEITE_KEINE;
                            zeigeTab(TAB_PLAENE);
                        }
                    } catch (Exception e) {
                        toast("Import fehlgeschlagen.");
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private String dateiLesen(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_HC) {
            boolean ok;
            try {
                ok = Gesundheit.ergebnis(resultCode, data);
            } catch (Exception e) {
                ok = false;
            }
            uhrRechteErgebnis(ok);
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_PLAN_EXPORT) {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception();
                List<Daten.Plan> liste = new java.util.ArrayList<>();
                Daten.Plan p = daten.plan(planExportId);
                if (p != null) liste.add(p);
                else liste.addAll(daten.plaene);
                out.write(daten.planDatei(liste).getBytes(StandardCharsets.UTF_8));
                toast(liste.size() == 1 ? "Plan gespeichert." : Fmt.anzahl(liste.size(), "Plan", "Pläne") + " gespeichert.");
            } catch (Exception e) {
                toast("Plan konnte nicht gespeichert werden.");
            }
            return;
        }
        if (requestCode == REQ_TRAINING_IMPORT) {
            final String text;
            try {
                text = dateiLesen(uri);
            } catch (Exception e) {
                toast("Datei konnte nicht gelesen werden.");
                return;
            }
            Import.start(this, text);
            return;
        }
        if (requestCode == REQ_PLAN_IMPORT) {
            try {
                planDateiGelesen(dateiLesen(uri));
            } catch (Exception e) {
                toast("Datei konnte nicht gelesen werden.");
            }
            return;
        }
        if (requestCode == REQ_EXPORT) {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception();
                out.write(daten.alsJson().getBytes(StandardCharsets.UTF_8));
                toast("Sicherung gespeichert.");
            } catch (Exception e) {
                toast("Sicherung konnte nicht gespeichert werden.");
            }
        } else if (requestCode == REQ_IMPORT) {
            final String json;
            final int anzahl;
            try {
                json = dateiLesen(uri);
                anzahl = Daten.pruefen(json);
            } catch (Exception e) {
                toast("Das ist keine Sicherung vom Trainingswächter.");
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Sicherung einspielen?")
                    .setMessage("Die Sicherung enthält " + Fmt.anzahl(anzahl, "Training", "Trainings")
                            + ". Alle Daten in der App werden durch die Sicherung ersetzt.")
                    .setPositiveButton("Ersetzen", (d, w) -> {
                        try {
                            Pause.allesAus(this);
                            daten.wiederherstellen(json);
                            toast("Sicherung eingespielt.");
                        } catch (Exception e) {
                            toast("Sicherung konnte nicht eingespielt werden.");
                        }
                        seite = SEITE_KEINE;
                        neuZeichnen();
                    })
                    .setNegativeButton("Abbrechen", null)
                    .show();
        }
    }
}
