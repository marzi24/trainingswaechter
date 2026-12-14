"""
Erzeugt die Übungsbilder der App aus den Everkinetic-Zeichnungen.

Quelle: https://github.com/everkinetic/data (dist/png und src/images-png-unknown),
Lizenz CC BY-SA 4.0, Zeichnungen: Everkinetic (Greg Priday). Die hier erzeugten,
umgewandelten Bilder stehen ebenfalls unter CC BY-SA 4.0 (siehe CREDITS.md).

Umwandlung: verkleinert auf höchstens 480 px, weißer Hintergrund wird durchsichtig,
die Linien bleiben als Graustufen-Deckkraft erhalten – so kann die App sie im hellen
und dunklen Modus passend einfärben.

Aufruf:  python3 tools/bilder_erzeugen.py <pfad-zu-everkinetic-data>
Zuordnung App-Übung → Bilder: tools/bilder-zuordnung.txt
"""
import glob
import os
import sys

from PIL import Image, ImageOps

quelle = sys.argv[1]
ziel = "app/src/main/res/drawable-nodpi"
os.makedirs(ziel, exist_ok=True)
for alt in glob.glob(os.path.join(ziel, "uebung_*.png")):
    os.remove(alt)


def pfad(name):
    if name.startswith("u:"):
        return os.path.join(quelle, "src/images-png-unknown", name[2:] + ".svg.png")
    return os.path.join(quelle, "dist/png", name + ".png")


def umwandeln(datei, ausgabe):
    bild = Image.open(datei).convert("RGBA")
    weiss = Image.new("RGBA", bild.size, "white")
    weiss.alpha_composite(bild)
    grau = weiss.convert("L")
    grau = grau.crop(ImageOps.invert(grau).getbbox() or (0, 0, *grau.size))
    grau = ImageOps.expand(grau, border=max(4, grau.width // 30), fill=255)
    grau = ImageOps.contain(grau, (480, 480), Image.LANCZOS)
    deckkraft = ImageOps.invert(grau).point(lambda v: 0 if v < 18 else min(255, int(v * 1.25)))
    la = Image.new("LA", grau.size, 0)
    la.putalpha(deckkraft)
    la.save(ausgabe, optimize=True)


for zeile in open("tools/bilder-zuordnung.txt", encoding="utf-8"):
    teile = zeile.split()
    if not teile or zeile.startswith("#"):
        continue
    uid, bilder = teile[0], teile[1:]
    if len(bilder) == 1 and not bilder[0].startswith("u:") and "-" not in bilder[0]:
        bilder = [bilder[0] + "-relaxation", bilder[0] + "-tension"]
    umwandeln(pfad(bilder[0]), os.path.join(ziel, f"uebung_{uid}_a.png"))
    if len(bilder) > 1:
        umwandeln(pfad(bilder[1]), os.path.join(ziel, f"uebung_{uid}_b.png"))
print("fertig")
