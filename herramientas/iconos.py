#!/usr/bin/env python3
"""iconos.py — arma los íconos de la app desde un PNG cuadrado (de 512 px o más).   python3 herramientas/iconos.py icono-512.png"""
import os, sys
from PIL import Image
src = Image.open(sys.argv[1]).convert("RGBA")
raiz = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
for d, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    os.makedirs(os.path.join(raiz, f"mipmap-{d}"), exist_ok=True)
    src.resize((px, px), Image.LANCZOS).save(os.path.join(raiz, f"mipmap-{d}", "ic_launcher.png"))
print("Íconos listos.")
