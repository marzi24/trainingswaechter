package de.marcel.trainingswaechter;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Reiter „Pläne“: Liste der Pläne, Vorlagen und die Bearbeiten-Seite eines Plans. */
final class TabPlaene {

    private TabPlaene() {}

    static void bauen(MainActivity a, LinearLayout root) {
        Context c = a;
        Daten d = a.daten;
        Ui.kopf(root, "Pläne", d.plaene.isEmpty() ? "Noch kein Plan angelegt"
                : Fmt.anzahl(d.plaene.size(), "Plan", "Pläne"));

        Daten.Plan aktiv = d.aktiverPlan();
        for (Daten.Plan p : d.plaene) {
            LinearLayout k = Ui.karte(root);
            k.setBackgroundResource(R.drawable.section_bg);
            LinearLayout z = Ui.zeile(c);
            LinearLayout links = Ui.spalte(c);
            links.addView(Ui.text(c, p.name.isEmpty() ? "Plan" : p.name, 17, R.color.text, true));
            StringBuilder tage = new StringBuilder();
            for (int i = 0; i < p.tage.size(); i++) {
                if (i > 0) tage.append(" · ");
                tage.append(p.tage.get(i).name.isEmpty() ? "Tag " + (i + 1) : p.tage.get(i).name);
            }
            links.addView(Ui.text(c, tage.length() == 0 ? "Noch keine Tage" : tage.toString(), 13, R.color.text_secondary, false));
            z.addView(links, Ui.gewicht(1));
            if (p == aktiv) {
                z.addView(Ui.chip(c, "Aktiv", R.drawable.bg_chip_selected, R.color.on_primary));
            }
            k.addView(z, Ui.breit());
            if (p == aktiv && p.naechsterTag() != null) {
                TextView n = Ui.text(c, "Als Nächstes: " + (p.naechsterTag().name.isEmpty()
                        ? "Tag " + (p.naechster + 1) : p.naechsterTag().name), 13.5f, R.color.primary, true);
                n.setPadding(0, Ui.dp(c, 8), 0, 0);
                k.addView(n);
            }
            final Daten.Plan plan = p;
            k.setOnClickListener(v -> a.oeffne(MainActivity.SEITE_PLAN, plan.id));
        }

        TextView neu = Ui.knopf(c, "Eigenen Plan anlegen", d.plaene.isEmpty(), R.drawable.ic_plus);
        neu.setOnClickListener(v -> {
            Daten.Plan p = new Daten.Plan();
            p.name = "Mein Plan";
            Daten.PlanTag tag = new Daten.PlanTag();
            tag.name = "Tag A";
            p.tage.add(tag);
            d.plaene.add(p);
            if (d.plaene.size() == 1) d.aktiverPlan = p.id;
            d.speichern();
            a.oeffne(MainActivity.SEITE_PLAN, p.id);
        });
        LinearLayout.LayoutParams lp = Ui.breit();
        lp.bottomMargin = Ui.dp(c, 16);
        root.addView(neu, lp);

        // Import / Export
        LinearLayout ik = Ui.karte(root);
        Ui.kartenTitel(ik, "Pläne teilen");
        ik.addView(Ui.hinweis(c, "Pläne als Datei speichern (z. B. in Google Drive) und auf einem anderen Handy "
                + "oder bei Freunden wieder importieren. Trainings werden dabei nicht mitgenommen."));
        LinearLayout ir = Ui.zeile(c);
        ir.setPadding(0, Ui.dp(c, 12), 0, 0);
        TextView imp = Ui.knopf(c, "Importieren", false, 0);
        imp.setOnClickListener(v -> a.planImportieren());
        LinearLayout.LayoutParams ig = Ui.gewicht(1);
        ig.rightMargin = Ui.dp(c, 8);
        ir.addView(imp, ig);
        TextView exp = Ui.knopf(c, "Alle exportieren", false, 0);
        exp.setEnabled(!d.plaene.isEmpty());
        exp.setAlpha(d.plaene.isEmpty() ? 0.5f : 1f);
        exp.setOnClickListener(v -> a.planExportieren(null));
        ir.addView(exp, Ui.gewicht(1));
        ik.addView(ir, Ui.breit());

        // Vorlagen
        LinearLayout vk = Ui.karte(root);
        Ui.kartenTitel(vk, "Vorlagen");
        vk.addView(Ui.hinweis(c, "Fertige Pläne als Startpunkt – danach kannst du alles anpassen."));
        for (int i = 0; i < Vorlagen.NAMEN.length; i++) {
            final int nr = i;
            LinearLayout z = Ui.listenZeile(vk, null, Vorlagen.NAMEN[i], Vorlagen.BESCHREIBUNG[i],
                    R.color.text_secondary, "+", R.color.primary);
            z.setBackgroundResource(R.drawable.bg_row);
            z.setOnClickListener(v -> {
                Daten.Plan p = Vorlagen.erstellen(nr);
                d.plaene.add(p);
                if (d.plaene.size() == 1) d.aktiverPlan = p.id;
                d.speichern();
                a.toast("„" + p.name + "“ angelegt.");
                a.oeffne(MainActivity.SEITE_PLAN, p.id);
            });
        }
    }

    // ------------------------------------------------------------------ Plan-Seite

    static void planSeite(MainActivity a, LinearLayout root, String id) {
        Context c = a;
        Daten d = a.daten;
        Daten.Plan p = d.plan(id);
        if (p == null) {
            a.zurueck();
            return;
        }
        TabVerlauf.zurueckZeile(a, root, "Pläne");

        LinearLayout kopf = Ui.zeile(c);
        kopf.setPadding(Ui.dp(c, 4), Ui.dp(c, 10), 0, Ui.dp(c, 12));
        TextView name = Ui.text(c, p.name.isEmpty() ? "Plan" : p.name, 26, R.color.text, true);
        kopf.addView(name, Ui.gewicht(1));
        ImageView stift = Ui.symbolKnopf(c, R.drawable.ic_stift, R.color.text_secondary, R.drawable.bg_row);
        stift.setOnClickListener(v -> textFragen(a, "Plan umbenennen", p.name, n -> {
            p.name = n;
            d.speichern();
            a.neuZeichnen();
        }));
        kopf.addView(stift, new LinearLayout.LayoutParams(Ui.dp(c, 42), Ui.dp(c, 42)));
        root.addView(kopf, Ui.breit());

        boolean istAktiv = p == d.aktiverPlan();
        if (!istAktiv) {
            TextView aktiv = Ui.knopf(c, "Als aktiven Plan wählen", true, R.drawable.ic_check);
            aktiv.setOnClickListener(v -> {
                d.aktiverPlan = p.id;
                d.speichern();
                a.toast("„" + p.name + "“ ist jetzt dein aktiver Plan.");
                a.neuZeichnen();
            });
            LinearLayout.LayoutParams lp = Ui.breit();
            lp.bottomMargin = Ui.dp(c, 12);
            root.addView(aktiv, lp);
        }

        for (int ti = 0; ti < p.tage.size(); ti++) tagKarte(a, root, p, ti);

        TextView neuerTag = Ui.knopf(c, "Tag hinzufügen", false, R.drawable.ic_plus);
        neuerTag.setOnClickListener(v -> {
            Daten.PlanTag tag = new Daten.PlanTag();
            tag.name = "Tag " + (char) ('A' + Math.min(25, p.tage.size()));
            p.tage.add(tag);
            d.speichern();
            a.neuZeichnen();
            a.nachUntenScrollen();
        });
        LinearLayout.LayoutParams lp = Ui.breit();
        lp.bottomMargin = Ui.dp(c, 8);
        root.addView(neuerTag, lp);

        TextView exportieren = Ui.knopf(c, "Plan als Datei exportieren", false, 0);
        exportieren.setOnClickListener(v -> a.planExportieren(p.id));
        LinearLayout.LayoutParams elp = Ui.breit();
        elp.bottomMargin = Ui.dp(c, 8);
        root.addView(exportieren, elp);

        TextView loeschen = Ui.text(c, "Plan löschen", 14, R.color.danger, true);
        loeschen.setGravity(Gravity.CENTER);
        loeschen.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 8));
        loeschen.setOnClickListener(v -> new AlertDialog.Builder(c)
                .setTitle("„" + p.name + "“ löschen?")
                .setMessage("Deine bisherigen Trainings bleiben erhalten.")
                .setPositiveButton("Löschen", (dlg, w) -> {
                    d.plaene.remove(p);
                    if (d.aktiverPlan.equals(p.id)) d.aktiverPlan = "";
                    d.speichern();
                    a.zurueck();
                })
                .setNegativeButton("Abbrechen", null)
                .show());
        root.addView(loeschen, Ui.breit());
    }

    private static void tagKarte(MainActivity a, LinearLayout root, Daten.Plan p, int ti) {
        Context c = a;
        Daten d = a.daten;
        Daten.PlanTag tag = p.tage.get(ti);
        LinearLayout k = Ui.karte(root);
        LinearLayout z = Ui.zeile(c);
        LinearLayout links = Ui.spalte(c);
        links.addView(Ui.text(c, tag.name.isEmpty() ? "Tag " + (ti + 1) : tag.name, 17, R.color.text, true));
        int saetze = 0;
        for (Daten.PlanUebung u : tag.uebungen) saetze += u.saetze;   // ohne Aufwärmsätze
        String info = Fmt.anzahl(tag.uebungen.size(), "Übung", "Übungen") + " · " + Fmt.anzahl(saetze, "Satz", "Sätze");
        if (ti == p.naechster && p == d.aktiverPlan()) info += " · als Nächstes";
        links.addView(Ui.text(c, info, 12.5f, R.color.text_secondary, false));
        z.addView(links, Ui.gewicht(1));
        ImageView menue = Ui.symbolKnopf(c, R.drawable.ic_mehr, R.color.text_secondary, R.drawable.bg_row);
        menue.setOnClickListener(v -> {
            String[] punkte = {"Jetzt starten", "Als Nächstes festlegen", "Umbenennen", "Nach oben", "Nach unten", "Tag löschen"};
            new AlertDialog.Builder(c)
                    .setTitle(tag.name)
                    .setItems(punkte, (dlg, w) -> {
                        switch (w) {
                            case 0:
                                a.planTagStarten(p, ti);
                                return;
                            case 1:
                                p.naechster = ti;
                                break;
                            case 2:
                                textFragen(a, "Tag umbenennen", tag.name, n -> {
                                    tag.name = n;
                                    d.speichern();
                                    a.neuZeichnen();
                                });
                                return;
                            case 3:
                                if (ti > 0) {
                                    p.tage.remove(ti);
                                    p.tage.add(ti - 1, tag);
                                }
                                break;
                            case 4:
                                if (ti < p.tage.size() - 1) {
                                    p.tage.remove(ti);
                                    p.tage.add(ti + 1, tag);
                                }
                                break;
                            default:
                                p.tage.remove(ti);
                                if (p.naechster >= p.tage.size()) p.naechster = 0;
                        }
                        d.speichern();
                        a.neuZeichnen();
                    })
                    .show();
        });
        z.addView(menue, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        k.addView(z, Ui.breit());

        for (int i = 0; i < tag.uebungen.size(); i++) {
            final int ui = i;
            Daten.PlanUebung pu = tag.uebungen.get(i);
            Daten.Uebung u = d.uebung(pu.uebungId);
            String wert = Daten.CARDIO.equals(u.art) ? pu.wdh : pu.saetze + " × " + pu.wdh;
            String unter = u.gruppe + " · Pause " + Fmt.pause(pu.pause > 0 ? pu.pause : a.standardPause());
            if (pu.aufwaermen > 0) unter += " · " + Fmt.anzahl(pu.aufwaermen, "Aufwärmsatz", "Aufwärmsätze");
            if (pu.griff != null && !pu.griff.isEmpty()) unter += " · " + pu.griff;
            android.view.View bild = Ausfuehrung.vorschau(c, u.id, 40);
            if (bild == null) {   // Platzhalter, damit die Namen untereinander stehen
                bild = new android.view.View(c);
                bild.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
            }
            LinearLayout zeile = Ui.listenZeile(k, bild, u.name, unter, R.color.text_secondary, wert, R.color.text);
            zeile.setBackgroundResource(R.drawable.bg_row);
            zeile.setOnClickListener(v -> planUebungBearbeiten(a, tag, ui));
        }

        TextView plus = Ui.text(c, "+ Übung", 14, R.color.primary, true);
        plus.setBackgroundResource(R.drawable.bg_row);
        plus.setPadding(Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 2));
        plus.setOnClickListener(v -> UebungsWahl.zeigen(a, "Übung zu „" + tag.name + "“", u -> {
            Daten.PlanUebung pu = new Daten.PlanUebung();
            pu.uebungId = u.id;
            if (Daten.CARDIO.equals(u.art)) {
                pu.saetze = 1;
                pu.wdh = "20 min";
            } else if (Daten.HALTEN.equals(u.art)) {
                pu.wdh = "45 s";
            }
            tag.uebungen.add(pu);
            d.speichern();
            a.neuZeichnen();
        }));
        k.addView(plus, Ui.breit());

        TextView start = Ui.text(c, "Diesen Tag starten ›", 14, R.color.text_secondary, true);
        start.setPadding(Ui.dp(c, 4), Ui.dp(c, 8), 0, 0);
        start.setOnClickListener(v -> a.planTagStarten(p, ti));
        if (!tag.uebungen.isEmpty()) k.addView(start);
    }

    /** Sätze, Wiederholungsziel und Pause einer Übung im Plan ändern. */
    private static void planUebungBearbeiten(MainActivity a, Daten.PlanTag tag, int index) {
        Context c = a;
        Daten d = a.daten;
        Daten.PlanUebung pu = tag.uebungen.get(index);
        Daten.Uebung u = d.uebung(pu.uebungId);
        final int[] pausen = {0, 30, 45, 60, 90, 120, 150, 180, 240, 300};
        final int[] pause = {pu.pause};
        final String[] griff = {pu.griff == null ? "" : pu.griff};
        final String[] uebungId = {pu.uebungId};

        LinearLayout box = Ui.spalte(c);
        int p = Ui.dp(c, 20);
        box.setPadding(p, Ui.dp(c, 8), p, 0);
        box.addView(Ui.label(c, "Anzahl Sätze"));
        EditText saetze = Ui.zahlenFeld(c, "3");
        saetze.setText(String.valueOf(pu.saetze));
        box.addView(saetze, Ui.breit());
        EditText aufwaermen = Ui.zahlenFeld(c, "0");
        if (!Daten.CARDIO.equals(u.art)) {
            box.addView(Ui.label(c, "Aufwärmsätze davor (zählen nicht in die Statistik)"));
            aufwaermen.setText(String.valueOf(pu.aufwaermen));
            box.addView(aufwaermen, Ui.breit());
        }
        box.addView(Ui.label(c, Daten.CARDIO.equals(u.art) ? "Ziel (z. B. „20 min“ oder „5 km“)"
                : Daten.HALTEN.equals(u.art) ? "Ziel (z. B. „45 s“)" : "Wiederholungen (z. B. „8–12“ oder „10“)"));
        EditText wdh = Ui.feld(c, "8–12");
        wdh.setText(pu.wdh);
        box.addView(wdh, Ui.breit());
        box.addView(Ui.label(c, "Pause nach jedem Satz"));
        TextView pauseKnopf = Ui.knopf(c, pause[0] == 0 ? "Standard (" + Fmt.pause(a.standardPause()) + ")" : Fmt.pause(pause[0]), false, R.drawable.ic_timer);
        pauseKnopf.setOnClickListener(v -> {
            String[] namen = new String[pausen.length];
            for (int i = 0; i < pausen.length; i++)
                namen[i] = pausen[i] == 0 ? "Standard (" + Fmt.pause(a.standardPause()) + ")" : Fmt.pause(pausen[i]);
            new AlertDialog.Builder(c).setTitle("Pause").setItems(namen, (dlg, w) -> {
                pause[0] = pausen[w];
                pauseKnopf.setText(namen[w]);
            }).show();
        });
        box.addView(pauseKnopf, Ui.breit());

        // Gerät/Variante (z. B. Rudern: Langhantel, Kabel, Maschine …)
        java.util.List<Katalog.Variante> familie = Katalog.familie(pu.uebungId);
        if (familie != null) {
            box.addView(Ui.label(c, "Variante"));
            TextView varKnopf = Ui.knopf(c, Katalog.varianteName(pu.uebungId) + "  ▾", false, 0);
            varKnopf.setOnClickListener(v -> {
                String[] namen = new String[familie.size()];
                int gewaehlt = 0;
                for (int i = 0; i < familie.size(); i++) {
                    namen[i] = familie.get(i).name;
                    if (familie.get(i).id.equals(uebungId[0])) gewaehlt = i;
                }
                new AlertDialog.Builder(c).setTitle(Katalog.familienName(pu.uebungId))
                        .setSingleChoiceItems(namen, gewaehlt, (dlg, w) -> {
                            uebungId[0] = familie.get(w).id;
                            varKnopf.setText(namen[w] + "  ▾");
                            dlg.dismiss();
                        }).show();
            });
            box.addView(varKnopf, Ui.breit());
        }

        // Griff für alle Sätze (im Training pro Satz änderbar)
        if (!Daten.CARDIO.equals(u.art)) {
            box.addView(Ui.label(c, "Griff (im Training pro Satz änderbar)"));
            TextView griffKnopf = Ui.knopf(c, griff[0].isEmpty() ? "Kein fester Griff  ▾" : griff[0] + "  ▾", false, 0);
            griffKnopf.setOnClickListener(v -> {
                java.util.List<String> l = new java.util.ArrayList<>();
                l.add("Kein fester Griff");
                java.util.Collections.addAll(l, Katalog.GRIFFE);
                if (!griff[0].isEmpty() && !l.contains(griff[0])) l.add(griff[0]);
                l.add("Eigener Griff …");
                new AlertDialog.Builder(c).setTitle("Griff").setItems(l.toArray(new String[0]), (dlg, w) -> {
                    String g = l.get(w);
                    if (w == l.size() - 1) {
                        textFragen(a, "Eigener Griff", griff[0], n -> {
                            griff[0] = n;
                            griffKnopf.setText(n + "  ▾");
                        });
                        return;
                    }
                    griff[0] = w == 0 ? "" : g;
                    griffKnopf.setText((w == 0 ? "Kein fester Griff" : g) + "  ▾");
                }).show();
            });
            box.addView(griffKnopf, Ui.breit());
        }

        String[] knoepfe = {"So geht's", "Nach oben", "Nach unten", "Tauschen", "Entfernen"};
        LinearLayout reihe = Ui.zeile(c);
        reihe.setPadding(0, Ui.dp(c, 14), 0, 0);
        final AlertDialog[] dlgRef = new AlertDialog[1];
        for (int i = 0; i < knoepfe.length; i++) {
            final int w = i;
            TextView b = Ui.chip(c, knoepfe[i], R.drawable.bg_chip_neutral, i == 4 ? R.color.danger : R.color.text);
            b.setOnClickListener(v -> {
                if (w == 0) {   // Dialog offen lassen
                    Ausfuehrung.zeigen(a, pu.uebungId);
                    return;
                }
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                switch (w - 1) {
                    case 0:
                        if (index > 0) {
                            tag.uebungen.remove(index);
                            tag.uebungen.add(index - 1, pu);
                        }
                        break;
                    case 1:
                        if (index < tag.uebungen.size() - 1) {
                            tag.uebungen.remove(index);
                            tag.uebungen.add(index + 1, pu);
                        }
                        break;
                    case 2:
                        UebungsWahl.zeigen(a, "Übung tauschen", neu -> {
                            pu.uebungId = neu.id;
                            d.speichern();
                            a.neuZeichnen();
                        });
                        return;
                    default:
                        tag.uebungen.remove(pu);
                }
                d.speichern();
                a.neuZeichnen();
            });
            LinearLayout.LayoutParams lp = Ui.klein();
            lp.rightMargin = Ui.dp(c, 6);
            reihe.addView(b, lp);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(reihe);
        box.addView(hs, Ui.breit());

        android.widget.ScrollView rahmen = new android.widget.ScrollView(c);
        rahmen.addView(box);
        dlgRef[0] = new AlertDialog.Builder(c)
                .setTitle(u.name)
                .setView(rahmen)
                .setPositiveButton("Speichern", (dlg, w) -> {
                    Integer s = Fmt.ganz(saetze.getText().toString());
                    if (s != null && s > 0 && s <= 20) pu.saetze = s;
                    String z = wdh.getText().toString().trim();
                    if (!z.isEmpty()) pu.wdh = z.replace("-", "–");
                    pu.pause = pause[0];
                    Integer au = Fmt.ganz(aufwaermen.getText().toString());
                    if (au != null && au >= 0 && au <= 10) pu.aufwaermen = au;
                    pu.griff = griff[0];
                    pu.uebungId = uebungId[0];
                    d.speichern();
                    a.neuZeichnen();
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    interface TextFertig {
        void fertig(String s);
    }

    static void textFragen(MainActivity a, String titel, String wert, TextFertig fertig) {
        EditText f = Ui.feld(a, "");
        f.setText(wert);
        LinearLayout box = Ui.spalte(a);
        int p = Ui.dp(a, 20);
        box.setPadding(p, Ui.dp(a, 8), p, 0);
        box.addView(f, Ui.breit());
        new AlertDialog.Builder(a)
                .setTitle(titel)
                .setView(box)
                .setPositiveButton("OK", (dlg, w) -> {
                    String n = f.getText().toString().trim();
                    if (!n.isEmpty()) fertig.fertig(n);
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }
}
