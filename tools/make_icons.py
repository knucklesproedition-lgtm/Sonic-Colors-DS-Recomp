#!/usr/bin/env python3
"""Genera el icono de la app Android (icono adaptable) a partir de una imagen.

Uso:  python3 tools/make_icons.py icon.png android/app/src/main/res

Crea en la carpeta res:
  drawable-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_foreground.png   (la imagen, centrada y dentro de la zona segura)
  values/ic_launcher_background.xml                                      (color de fondo = color de las esquinas de la imagen)
  mipmap-anydpi-v26/ic_launcher.xml y ic_launcher_round.xml              (icono adaptable)

Dos modos (se elige solo; se puede forzar con ICON_MODE=logo o ICON_MODE=photo):
  logo  - imagen con fondo transparente o liso: se centra con margen sobre un fondo del color de sus bordes (ICON_SCALE, por defecto 0.64).
  photo - ilustracion o foto a pantalla completa: se usa casi a tamano completo (ICON_SCALE, por defecto 0.74) sobre una copia
          desenfocada de si misma, asi no quedan bordes ni colores raros.
Consejos: PNG o JPG cuadrado de 1024x1024 o mas, con lo importante centrado.
"""
import os
import sys

from PIL import Image, ImageEnhance, ImageFilter

DEFAULT_BG = (12, 28, 66)                       # azul noche del menu, si la imagen no tiene esquinas opacas
SIZES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}   # 108 dp de lienzo por densidad


def corner_color(im: Image.Image):
    """Color medio de las esquinas opacas (si todas son transparentes, azul noche)."""
    w, h = im.size
    pts = [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1), (w // 2, 0), (w // 2, h - 1), (0, h // 2), (w - 1, h // 2)]
    px = [im.getpixel(p) for p in pts]
    px = [p for p in px if p[3] > 200]
    if not px:
        return DEFAULT_BG
    return tuple(sum(p[i] for p in px) // len(px) for i in range(3))


def is_photo(im: Image.Image) -> bool:
    """Ilustracion/foto a pantalla completa: las 4 esquinas son opacas y de colores muy distintos entre si."""
    w, h = im.size
    px = [im.getpixel(p) for p in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]]
    if any(p[3] < 200 for p in px):
        return False
    spread = max(max(p[i] for p in px) - min(p[i] for p in px) for i in range(3))
    return spread > 60


def blurred_cover(im: Image.Image, size: int) -> Image.Image:
    """Imagen recortada a cuadrado, ajustada al lienzo, muy desenfocada y algo oscurecida (fondo del icono en modo photo)."""
    side = min(im.width, im.height)
    sq = im.crop(((im.width - side) // 2, (im.height - side) // 2, (im.width + side) // 2, (im.height + side) // 2)).convert("RGB")
    sq = sq.resize((size, size), Image.LANCZOS).filter(ImageFilter.GaussianBlur(radius=size * 0.05))
    return ImageEnhance.Brightness(sq).enhance(0.8)


def main():
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    src, res = sys.argv[1], sys.argv[2]
    im = Image.open(src).convert("RGBA")
    mode = os.environ.get("ICON_MODE", "auto").lower()
    photo = is_photo(im) if mode == "auto" else mode == "photo"
    scale = float(os.environ.get("ICON_SCALE", "0.74" if photo else "0.64"))
    scale = min(0.9, max(0.5, scale))
    bg = corner_color(im)

    for dens, size in SIZES.items():
        d = os.path.join(res, "drawable-" + dens)
        os.makedirs(d, exist_ok=True)
        canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        box = int(round(size * scale))
        k = min(box / im.width, box / im.height)
        logo = im.resize((max(1, int(im.width * k)), max(1, int(im.height * k))), Image.LANCZOS)
        canvas.paste(logo, ((size - logo.width) // 2, (size - logo.height) // 2), logo)
        canvas.save(os.path.join(d, "ic_launcher_foreground.png"), optimize=True)
        bgfile = os.path.join(d, "ic_launcher_background_photo.png")
        if photo:
            blurred_cover(im, size).save(bgfile, optimize=True)
        elif os.path.exists(bgfile):
            os.remove(bgfile)                      # quedaba de una generacion anterior en modo photo

    os.makedirs(os.path.join(res, "values"), exist_ok=True)
    with open(os.path.join(res, "values", "ic_launcher_background.xml"), "w", encoding="utf-8") as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#%02X%02X%02X</color>\n</resources>\n' % bg)

    any_dir = os.path.join(res, "mipmap-anydpi-v26")
    os.makedirs(any_dir, exist_ok=True)
    bgref = "@drawable/ic_launcher_background_photo" if photo else "@color/ic_launcher_background"
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
           '    <background android:drawable="' + bgref + '"/>\n'
           '    <foreground android:drawable="@drawable/ic_launcher_foreground"/>\n'
           '</adaptive-icon>\n')
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(any_dir, name), "w", encoding="utf-8") as f:
            f.write(xml)
    print("Icono generado desde %s (modo %s, imagen al %d%%%s)" % (src, "photo" if photo else "logo", int(scale * 100), "" if photo else ", fondo #%02X%02X%02X" % bg))
    return 0


if __name__ == "__main__":
    sys.exit(main())
