package de.marcel.trainingswaechter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Einfaches Balkendiagramm (z. B. Trainings pro Woche). Der letzte Balken ist hervorgehoben. */
public class BalkenView extends View {

    private final Paint balken = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint aktuell = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint schrift = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wertSchrift = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    private double[] werte = new double[0];
    private String[] beschriftung = new String[0];
    private boolean werteZeigen = true;

    public BalkenView(Context c) {
        super(c);
        balken.setColor(c.getColor(R.color.primary_soft));
        aktuell.setColor(c.getColor(R.color.primary));
        schrift.setColor(c.getColor(R.color.text_secondary));
        schrift.setTextSize(Ui.dp(c, 10));
        schrift.setTextAlign(Paint.Align.CENTER);
        wertSchrift.setColor(c.getColor(R.color.text));
        wertSchrift.setTextSize(Ui.dp(c, 10));
        wertSchrift.setTextAlign(Paint.Align.CENTER);
        wertSchrift.setFakeBoldText(true);
    }

    void setDaten(double[] werte, String[] beschriftung, boolean werteZeigen) {
        this.werte = werte;
        this.beschriftung = beschriftung;
        this.werteZeigen = werteZeigen;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (werte.length == 0) return;
        Context c = getContext();
        double max = 0;
        for (double w : werte) max = Math.max(max, w);
        if (max <= 0) max = 1;
        float oben = Ui.dp(c, 16), unten = getHeight() - Ui.dp(c, 18);
        float breite = getWidth() / (float) werte.length;
        float b = Math.min(breite * 0.62f, Ui.dp(c, 28));
        for (int i = 0; i < werte.length; i++) {
            float mitte = breite * i + breite / 2;
            float h = (float) ((unten - oben) * (werte[i] / max));
            if (werte[i] > 0) h = Math.max(h, Ui.dp(c, 3));
            r.set(mitte - b / 2, unten - h, mitte + b / 2, unten);
            canvas.drawRoundRect(r, Ui.dp(c, 5), Ui.dp(c, 5), i == werte.length - 1 ? aktuell : balken);
            if (werteZeigen && werte[i] > 0) {
                canvas.drawText(Fmt.kompakt(werte[i]), mitte, unten - h - Ui.dp(c, 4), wertSchrift);
            }
            if (i < beschriftung.length && beschriftung[i] != null) {
                canvas.drawText(beschriftung[i], mitte, getHeight() - Ui.dp(c, 4), schrift);
            }
        }
    }
}
