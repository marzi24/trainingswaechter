"""
Macht Screenshots der App im Android-Emulator (läuft auf GitHub, siehe .github/workflows/screenshots.yml).
Legt Beispieldaten an (keine echten Trainings), öffnet die Bildschirme, tippt ein paar Knöpfe
und speichert PNGs in ./screens.
"""
import html
import json
import os
import re
import subprocess
import time
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo

PKG = "de.marcel.trainingswaechter"
TZ = ZoneInfo("Europe/Berlin")
OUT = "screens"
os.makedirs(OUT, exist_ok=True)


def sh(*cmd, check=True):
    print("$", " ".join(cmd), flush=True)
    return subprocess.run(cmd, check=check, capture_output=True, text=True).stdout


def adb(*a, check=True):
    return sh("adb", *a, check=check)


def ms(dt):
    return int(dt.timestamp() * 1000)


def now():
    return datetime.fromtimestamp(int(adb("shell", "date", "+%s").strip()), TZ)


def satz(kg=None, wdh=None, sek=None, km=None, mn=None, fertig=True):
    s = {"fertig": fertig}
    if kg is not None: s["kg"] = kg
    if wdh is not None: s["wdh"] = wdh
    if sek is not None: s["sek"] = sek
    if km is not None: s["km"] = km
    if mn is not None: s["min"] = mn
    return s


PUSH = [("bankdruecken", 70, 4, 6), ("schraegbank_kh", 26, 3, 9), ("seitheben", 10, 3, 13), ("trizeps_seil", 25, 3, 11)]
PULL = [("klimmzug", 0, 4, 7), ("rudern_lh", 60, 3, 9), ("face_pull", 20, 3, 15), ("curl_lh", 30, 3, 10)]
BEINE = [("kniebeuge", 90, 4, 6), ("rumaenisch", 80, 3, 9), ("beinpresse", 160, 3, 11), ("plank", 0, 3, 50)]
ARTEN = {"klimmzug": "koerper", "plank": "halten"}


def training(idx, tag, name, plan_tag, uebungen, fortschritt):
    start = tag.replace(hour=18, minute=5, second=0, microsecond=0)
    eintraege = []
    for uid, kg, saetze, wdh in uebungen:
        art = ARTEN.get(uid, "kraft")
        ss = []
        for i in range(saetze):
            if art == "halten":
                ss.append(satz(sek=wdh + fortschritt * 2))
            elif art == "koerper":
                ss.append(satz(wdh=wdh + fortschritt // 2 - (1 if i == saetze - 1 else 0)))
            else:
                ss.append(satz(kg=kg + fortschritt * 2.5, wdh=wdh - (1 if i >= 2 else 0)))
        eintraege.append({"uebung": uid, "notiz": "", "pause": 0, "ziel": "", "saetze": ss})
    return {"id": f"t{idx}", "start": ms(start), "ende": ms(start + timedelta(minutes=62 + idx % 9)),
            "name": name, "planId": "p1", "planTag": plan_tag, "notiz": "", "quelle": "app", "hcId": "",
            "typ": "", "ausdauer": False, "km": 0, "pulsAvg": 118 + idx % 9, "pulsMax": 162, "kcal": 410 + idx * 3,
            "pauseEnde": 0, "pauseLaenge": 0, "eintraege": eintraege}


def daten(jetzt, aktiv=False, alles_fertig=False):
    trainings = []
    tage = [("Push", 0, PUSH), ("Pull", 1, PULL), ("Beine", 2, BEINE)]
    idx = 0
    for w in range(8, 0, -1):
        for k, wd in enumerate([0, 2, 4]):
            tag = jetzt - timedelta(weeks=w) + timedelta(days=wd - jetzt.weekday())
            if tag.date() >= jetzt.date():
                continue
            name, pt, ue = tage[idx % 3]
            trainings.append(training(idx, tag, name, pt, ue, idx // 3))
            idx += 1
    # Läufe von der Uhr
    for w in range(6, -1, -1):
        tag = (jetzt - timedelta(weeks=w)).replace(hour=7, minute=30) - timedelta(days=(jetzt.weekday() + 1) % 7)
        if tag >= jetzt:
            continue
        km = 5.2 + w * 0.3
        trainings.append({"id": f"u{w}", "start": ms(tag), "ende": ms(tag + timedelta(minutes=int(km * 5.6))),
                          "name": "Laufen", "quelle": "uhr", "hcId": f"hc{w}", "typ": "Laufen", "ausdauer": True,
                          "km": km, "pulsAvg": 152, "pulsMax": 178, "kcal": 380, "eintraege": []})
    trainings.sort(key=lambda t: -t["start"])
    plan = {"id": "p1", "name": "Push / Pull / Beine", "naechster": idx % 3, "tage": [
        {"name": n, "uebungen": [{"uebung": u, "saetze": s, "wdh": f"{w}–{w + 2}" if ARTEN.get(u) != "halten" else f"{w} s",
                                  "pause": 120} for u, kg, s, w in ue]} for n, pt, ue in tage]}
    koerper = [{"id": f"k{i}", "datum": (jetzt - timedelta(weeks=i)).date().isoformat(), "gewicht": 82.4 - (8 - i) * 0.3,
                "kfa": 18.5 - (8 - i) * 0.2, "taille": 86 - (8 - i) * 0.25} for i in range(8, -1, -1)]
    d = {"version": 1, "app": "trainingswaechter", "aktiverPlan": "p1", "eigeneUebungen": [
        {"id": "eigen_1", "name": "Bankdrücken an der Multipresse", "gruppe": "Brust", "art": "kraft"}],
         "trainings": trainings, "plaene": [plan], "koerper": koerper}
    if aktiv:
        start = jetzt - timedelta(minutes=23)
        a = training(99, start, "Push", 0, PUSH, idx // 3 + 1)
        a["start"] = ms(start)
        a["ende"] = 0
        a["id"] = "aktiv"
        for i, e in enumerate(a["eintraege"]):
            for k, s in enumerate(e["saetze"]):
                if not alles_fertig and (i > 1 or (i == 1 and k > 0)):
                    s["fertig"] = False
                    for f in ("kg", "wdh", "sek"):
                        s.pop(f, None)
        a["eintraege"][0]["notiz"] = "Griff etwas enger"
        if not alles_fertig:
            a["pauseEnde"] = ms(jetzt + timedelta(seconds=300))
            a["pauseLaenge"] = 120
        d["aktiv"] = a
    return d


def daten_schreiben(d):
    adb("shell", "am", "force-stop", PKG)
    with open("d.json", "w", encoding="utf-8") as f:
        json.dump(d, f, ensure_ascii=False)
    adb("push", "d.json", "/data/local/tmp/d.json")
    adb("shell", "chmod", "644", "/data/local/tmp/d.json")
    adb("shell", f"run-as {PKG} sh -c 'mkdir -p files && cat /data/local/tmp/d.json > files/trainingswaechter.json'")


def oeffnen(tab, seite=0, param="", art=0):
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity", "--ei", "tab", str(tab),
        "--ei", "seite", str(seite), "--es", "param", param or "-", "--ei", "art", str(art))
    time.sleep(3)


def shot(name):
    anr_weg()
    data = subprocess.run(["adb", "exec-out", "screencap", "-p"], check=True, capture_output=True).stdout
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(data)


def dump():
    adb("shell", "rm", "-f", "/sdcard/ui.xml", check=False)
    for _ in range(3):
        out = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
        xml = adb("exec-out", "cat", "/sdcard/ui.xml", check=False)
        if "<node" in xml:
            return xml
        print("dump fehlgeschlagen:", out[:200])
        time.sleep(2)
    return ""


def anr_weg():
    """Schließt „… isn't responding“-Dialoge des Emulators (z. B. vom Launcher) mit „Wait“."""
    xml = dump()
    for _ in range(3):
        if "responding" not in xml:
            return xml
        m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
        else:
            adb("shell", "input", "keyevent", "4")
        time.sleep(2)
        xml = dump()
    return xml


def knoten(text):
    xml = anr_weg()
    for m in re.finditer(r'<node [^>]*text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        if html.unescape(m.group(1)).lower() == text.lower():   # Dialog-Knöpfe stehen in GROSSBUCHSTABEN
            x1, y1, x2, y2 = map(int, m.groups()[1:])
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def tippen(text):
    p = knoten(text)
    if p:
        adb("shell", "input", "tap", str(p[0]), str(p[1]))
        time.sleep(2)
    else:
        print("nicht gefunden:", text)
    return p is not None


def wischen():
    adb("shell", "input", "swipe", "540", "1800", "540", "700", "400")
    time.sleep(1.5)


def main():
    jetzt = now()
    # Leere App (erster Start)
    adb("shell", "pm", "clear", PKG)
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)
    oeffnen(0)
    shot("00-erster-start")
    oeffnen(1)
    shot("00b-plaene-leer")

    daten_schreiben(daten(jetzt))
    oeffnen(0)
    shot("01-start")
    wischen()
    shot("01b-start-unten")
    oeffnen(1)
    shot("02-plaene")
    oeffnen(1, 3, "p1")
    shot("03-plan")
    # Plan-Import über die Dateiauswahl
    adb("push", "tools/test-plan.json", "/sdcard/Download/2er Split.json")
    adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
        "-d", "file:///sdcard/Download/2er%20Split.json", check=False)
    oeffnen(1)
    for _ in range(4):
        if knoten("Importieren"):
            break
        wischen()
    if tippen("Importieren"):
        time.sleep(3)
        shot("03b-dateiauswahl")
        if not tippen("2er Split.json"):
            tippen("Downloads") or tippen("Download")
            time.sleep(2)
            tippen("2er Split.json")
        time.sleep(2)
        shot("03c-import-frage")
        if tippen("Importieren & aktiv setzen"):
            time.sleep(2)
            shot("03d-importierter-plan")
    oeffnen(2)
    shot("04-verlauf")
    oeffnen(2, 1, "t0")
    shot("05-training-detail")
    oeffnen(3)
    shot("06-fortschritt")
    wischen()
    shot("06b-fortschritt-unten")
    oeffnen(3, 2, "bankdruecken")
    shot("07-uebung")
    if tippen("So geht's – Tipps & Video"):
        shot("07b-so-gehts")
        time.sleep(1.2)
        shot("07c-so-gehts-ende")
        adb("shell", "input", "keyevent", "4")
        time.sleep(1)
    for uid in ("plank", "latzug", "kettlebell_swing"):
        oeffnen(3, 2, uid)
        shot("07d-uebung-" + uid)
    oeffnen(3, 0, "", 1)
    shot("08-koerper")
    oeffnen(4)
    shot("09-mehr")
    # Health Connect verbinden (Rechte-Dialog von Android)
    if tippen("Mit Health Connect verbinden"):
        time.sleep(4)
        shot("09b-hc-dialog")
        if tippen("Get started"):
            time.sleep(3)
            shot("09b2-hc-rechte")
        for text in ("Allow all", "Alle zulassen", "Allow", "Zulassen"):
            if tippen(text):
                break
        time.sleep(3)
        shot("09c-hc-nach-dialog")
        for text in ("Allow", "Zulassen", "Done", "Fertig"):
            if knoten(text):
                tippen(text)
                time.sleep(3)
                shot("09d-hc-weiter")
                break
        oeffnen(4)
        shot("09e-mehr-verbunden")

    # Laufendes Training
    daten_schreiben(daten(jetzt, aktiv=True))
    oeffnen(0)
    shot("10-training-laeuft")
    # Dunkler Modus
    adb("shell", "cmd", "uimode", "night", "yes")
    time.sleep(2)
    oeffnen(0)
    shot("10n-training-dunkel")
    oeffnen(0)
    adb("shell", "cmd", "uimode", "night", "no")
    time.sleep(2)
    oeffnen(0)
    wischen()
    shot("10b-training-unten")
    # Ersten offenen Satz abhaken (Feld leer → Vorschlag wird übernommen)
    adb("shell", "input", "swipe", "540", "700", "540", "1800", "300")
    time.sleep(1)
    tippen("Weiter ›")
    xml = anr_weg()
    haken = [m for m in re.finditer(r'<node [^>]*text="✓"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)]
    print("Haken gefunden:", len(haken))
    shot("11a-vor-dem-abhaken")
    if len(haken) >= 6:
        x1, y1, x2, y2 = map(int, haken[5].groups())
        adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
        time.sleep(2)
    shot("11-satz-abgehakt")
    wischen()
    shot("11b-pause-beim-scrollen")

    # Übung hinzufügen: runterscrollen, bis der Knopf sichtbar ist
    for _ in range(8):
        if knoten("Übung hinzufügen"):
            break
        wischen()
    if tippen("Übung hinzufügen"):
        shot("12-uebung-waehlen")
        adb("shell", "input", "text", "Hip")
        time.sleep(2)
        shot("12b-suche")
        if not tippen("Hip Thrust") and knoten("Abbrechen"):
            tippen("Abbrechen")
        time.sleep(1)
        shot("12c-uebung-hinzugefuegt")

    # Training beenden (alle Sätze erledigt, keine Pause läuft)
    daten_schreiben(daten(jetzt, aktiv=True, alles_fertig=True))
    oeffnen(0)
    if tippen("Beenden"):
        shot("13-beenden-frage")
        tippen("Beenden")
        time.sleep(3)
        shot("14-zusammenfassung")
        if tippen("Ansehen"):
            shot("15-gespeichertes-training")
    oeffnen(0)
    shot("16-start-danach")
    oeffnen(3, 2, "bankdruecken")
    shot("16b-uebung-danach")
    oeffnen(1, 3, "p1")
    if tippen("Bankdrücken (Langhantel)"):
        shot("17-plan-uebung-dialog")


main()
