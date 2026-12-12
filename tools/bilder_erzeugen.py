"""
Erzeugt die Übungsbilder der App aus den Everkinetic-Zeichnungen.

Quelle: https://github.com/everkinetic/data (dist/png), Lizenz CC BY-SA 4.0,
Zeichnungen: Everkinetic (Greg Priday). Die hier erzeugten, umgewandelten Bilder
stehen ebenfalls unter CC BY-SA 4.0 (siehe CREDITS.md).

Umwandlung: verkleinert auf 480 px Breite, weißer Hintergrund wird durchsichtig,
die Linien bleiben als Graustufen-Deckkraft erhalten – so kann die App sie im hellen
und dunklen Modus passend einfärben.

Aufruf:  python3 tools/bilder_erzeugen.py <pfad-zu-everkinetic-data>
Zuordnung App-Übung → Everkinetic-Nummer: tools/bilder-zuordnung.txt
"""
import os
import sys

from PIL import Image, ImageOps

quelle = sys.argv[1]
ziel = "app/src/main/res/drawable-nodpi"
os.makedirs(ziel, exist_ok=True)
for zeile in open("tools/bilder-zuordnung.txt", encoding="utf-8"):
    if not zeile.strip() or zeile.startswith("#"):
        continue
    uid, nr = zeile.split()
    for teil, endung in (("relaxation", "a"), ("tension", "b")):
        bild = Image.open(os.path.join(quelle, "dist/png", f"{nr}-{teil}.png")).convert("L")
        bild = ImageOps.contain(bild, (480, 480), Image.LANCZOS)
        deckkraft = ImageOps.invert(bild).point(lambda v: 0 if v < 18 else min(255, int(v * 1.25)))
        rgba = Image.new("LA", bild.size, 0)
        rgba.putalpha(deckkraft)
        rgba.save(os.path.join(ziel, f"uebung_{uid}_{endung}.png"), optimize=True)
print("fertig")
