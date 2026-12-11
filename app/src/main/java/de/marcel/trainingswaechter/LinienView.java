package de.marcel.trainingswaechter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

import java.time.LocalDate;
import java.util.List;

/** Liniendiagramm über die Zeit (Fortschritt einer Übung, Körpergewicht …). */
public class LinienView extends View {

    private final Paint linie = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flaeche = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint raster = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint schrift = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint punkt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint punktInnen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path pfad = new Path();
    private final Path fuellung = new Path();

    private LocalDate[] tage = new LocalDate[0];
    private double[] werte = new double[0];
    private String einheit = "";

    public LinienView(Context c) {
        super(c);
        int farbe = c.getColor(R.color.primary);
        linie.setStyle(Paint.Style.STROKE);
        linie.setStrokeWidth(Ui.dp(c, 2.5f));
        linie.setStrokeJoin(Paint.Join.ROUND);
        linie.setStrokeCap(Paint.Cap.ROUND);
        linie.setColor(farbe);
        flaeche.setStyle(Paint.Style.FILL);
        raster.setColor(c.getColor(R.color.line));
        raster.setStrokeWidth(1);
        schrift.setColor(c.getColor(R.color.text_secondary));
        schrift.setTextSize(Ui.dp(c, 11));
        punkt.setColor(farbe);
        punktInnen.setColor(c.getColor(R.color.card));
    }

    void setDaten(List<Statistik.Punkt> punkte, String einheit) {
        tage = new LocalDate[punkte.size()];
        werte = new double[punkte.size()];
        for (int i = 0; i < punkte.size(); i++) {
            tage[i] = punkte.get(i).tag;
            werte[i] = punkte.get(i).wert;
        }
        this.einheit = einheit == null ? "" : einheit;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Context c = getContext();
        if (werte.length == 0) return;
        float links = Ui.dp(c, 6), rechts = getWidth() - Ui.dp(c, 8);
        float oben = Ui.dp(c, 22), unten = getHeight() - Ui.dp(c, 22);

        double min = werte[0], max = werte[0];
        for (double w : werte) {
            min = Math.min(min, w);
            max = Math.max(max, w);
        }
        if (max - min < 1e-6) {
            max += Math.max(1, Math.abs(max) * 0.05);
            min -= Math.max(1, Math.abs(min) * 0.05);
        }
        double rand = (max - min) * 0.1;
        double maxA = max + rand, minA = min - rand;

        long erster = tage[0].toEpochDay();
        long letzter = tage[tage.length - 1].toEpochDay();
        double spanne = Math.max(1, letzter - erster);

        for (int i = 0; i <= 2; i++) {
            float y = oben + (unten - oben) * i / 2f;
            canvas.drawLine(links, y, rechts, y, raster);
        }

        pfad.reset();
        fuellung.reset();
        float[] xs = new float[werte.length], ys = new float[werte.length];
        for (int i = 0; i < werte.length; i++) {
            float x = werte.length == 1 ? (links + rechts) / 2
                    : (float) (links + (rechts - links) * ((tage[i].toEpochDay() - erster) / spanne));
            float y = (float) (unten - (unten - oben) * ((werte[i] - minA) / (maxA - minA)));
            xs[i] = x;
            ys[i] = y;
            if (i == 0) {
                pfad.moveTo(x, y);
                fuellung.moveTo(x, unten);
                fuellung.lineTo(x, y);
            } else {
                pfad.lineTo(x, y);
                fuellung.lineTo(x, y);
            }
        }
        fuellung.lineTo(xs[xs.length - 1], unten);
        fuellung.close();

        int farbe = c.getColor(R.color.primary);
        flaeche.setShader(new LinearGradient(0, oben, 0, unten,
                (farbe & 0x00FFFFFF) | 0x40000000, farbe & 0x00FFFFFF, Shader.TileMode.CLAMP));
        if (werte.length > 1) {
            canvas.drawPath(fuellung, flaeche);
            canvas.drawPath(pfad, linie);
        }
        // Punkte nur zeigen, wenn es nicht zu viele sind
        if (werte.length <= 40) {
            for (int i = 0; i < xs.length; i++) {
                canvas.drawCircle(xs[i], ys[i], Ui.dp(c, 3.5f), punkt);
                canvas.drawCircle(xs[i], ys[i], Ui.dp(c, 1.6f), punktInnen);
            }
        } else {
            canvas.drawCircle(xs[xs.length - 1], ys[ys.length - 1], Ui.dp(c, 4.5f), punkt);
        }

        String e = einheit.isEmpty() ? "" : " " + einheit;
        canvas.drawText(Fmt.kompakt(max) + e, links, oben - Ui.dp(c, 7), schrift);
        canvas.drawText(Fmt.kompakt(min) + e, links, unten - Ui.dp(c, 5), schrift);
        float yText = getHeight() - Ui.dp(c, 4);
        canvas.drawText(Fmt.datumKurz(tage[0]), links, yText, schrift);
        if (tage.length > 1) {
            String ende = Fmt.datumKurz(tage[tage.length - 1]);
            canvas.drawText(ende, rechts - schrift.measureText(ende), yText, schrift);
        }
    }
}
