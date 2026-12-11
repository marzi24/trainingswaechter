package de.marcel.trainingswaechter;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * Erklärt, welche Gesundheitsdaten der Trainingswächter liest.
 * Health Connect verlangt so eine Seite, bevor es den Zugriff erlaubt.
 */
public class DatenschutzActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        LinearLayout root = Ui.spalte(this);
        int p = Ui.dp(this, 16);
        root.setPadding(p, 0, p, p);
        scroll.addView(root);
        setContentView(scroll);

        Ui.kopf(root, "Datenschutz", getString(R.string.app_name));
        LinearLayout k = Ui.karte(root);
        Ui.kartenTitel(k, "Was die App liest");
        k.addView(Ui.hinweis(this,
                "• Trainings-Sitzungen deiner Uhr (Art, Beginn, Ende)\n"
                        + "• Zurückgelegte Strecke\n"
                        + "• Puls (Durchschnitt und Maximum während eines Trainings)\n"
                        + "• Verbrannte Kalorien"));
        LinearLayout k2 = Ui.karte(root);
        Ui.kartenTitel(k2, "Was damit passiert");
        k2.addView(Ui.hinweis(this,
                "Die Werte werden nur auf diesem Handy gespeichert und nur in der App angezeigt. "
                        + "Die App hat keinen Internetzugriff, schickt also nichts irgendwohin, "
                        + "und schreibt nichts in Health Connect.\n\n"
                        + "Den Zugriff kannst du jederzeit in Health Connect wieder entziehen."));
        android.widget.TextView zurueck = Ui.knopf(this, "Schließen", false, 0);
        zurueck.setOnClickListener(v -> finish());
        root.addView(zurueck, Ui.breit());
    }
}
