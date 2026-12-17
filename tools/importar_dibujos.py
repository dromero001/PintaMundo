"""Genera la biblioteca de dibujos de PintaMundo (1.000 dibujos) a partir de iconos de contorno con licencia libre.

Fuentes (se descargan de npm en la versión fijada, salvo que se indique una carpeta ya descomprimida):
  - Tabler Icons (MIT)  https://tabler.io/icons
  - Lucide (ISC)        https://lucide.dev

1. Iconos: los de tools/dibujos.txt (elegidos a mano, con nombre y categoría). Cada uno se reduce a sus trazados SVG
   («d») en la caja 24×24; la app los dibuja con su propio grosor de línea y calcula las zonas al abrirlos.
2. Escenas propias: composiciones de varios iconos de la biblioteca sobre un fondo sencillo (suelo, mar, mesa…)
   dentro de un marco, en una caja de 100×100. Se generan con una semilla fija: siempre salen las mismas.

Salida:
  app/src/main/assets/dibujos/biblioteca.json
  app/src/main/assets/licencias/{tabler,lucide}.txt

Uso:  python tools/importar_dibujos.py [--tabler CARPETA_PAQUETE] [--lucide CARPETA_PAQUETE]
"""
import argparse
import io
import json
import math
import random
import re
import sys
import tarfile
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
SALIDA = RAIZ / "app" / "src" / "main" / "assets"
LISTA = Path(__file__).resolve().parent / "dibujos.txt"
VERSION_TABLER = "3.59.0"
VERSION_LUCIDE = "1.94.0"
TOTAL = 1000

CATEGORIAS = ["Animales", "Comida", "Vehículos", "Naturaleza", "Cielo", "Casa", "Juguetes", "Música", "Ropa", "Cosas",
              "Herramientas", "Ciudad", "Deporte", "Caras", "Personas", "Formas", "Fiestas", "Escenas"]


# ---------------------------------------------------------------------------------------------------------------------
# Fuentes

def descargar(paquete: str, version: str, destino: Path) -> Path:
    carpeta = destino / f"{paquete.replace('/', '_').replace('@', '')}-{version}"
    if not (carpeta / "package").is_dir():
        nombre = paquete.split("/")[-1]
        url = f"https://registry.npmjs.org/{paquete}/-/{nombre}-{version}.tgz"
        print("descargando", url)
        datos = urllib.request.urlopen(url, timeout=120).read()
        carpeta.mkdir(parents=True, exist_ok=True)
        with tarfile.open(fileobj=io.BytesIO(datos)) as t:
            t.extractall(carpeta, filter="data")
    return carpeta / "package"


def num(a: dict, k: str, defecto: float = 0.0) -> float:
    v = a.get(k)
    return float(v) if v not in (None, "") else defecto


def f(x: float) -> str:
    return ("%.3f" % x).rstrip("0").rstrip(".")


def elemento_a_trazado(etiqueta: str, a: dict) -> str:
    """Convierte un elemento SVG básico en un trazado «d» equivalente."""
    if "transform" in a:
        raise ValueError("transform no soportado")
    if etiqueta == "path":
        return a["d"]
    if etiqueta == "line":
        return f"M{f(num(a, 'x1'))} {f(num(a, 'y1'))}L{f(num(a, 'x2'))} {f(num(a, 'y2'))}"
    if etiqueta in ("polyline", "polygon"):
        p = [float(x) for x in re.split(r"[\s,]+", a["points"].strip()) if x]
        pares = [f"{f(p[i])} {f(p[i + 1])}" for i in range(0, len(p), 2)]
        return "M" + "L".join(pares) + ("Z" if etiqueta == "polygon" else "")
    if etiqueta in ("circle", "ellipse"):
        cx, cy = num(a, "cx"), num(a, "cy")
        rx = num(a, "r") if etiqueta == "circle" else num(a, "rx")
        ry = num(a, "r") if etiqueta == "circle" else num(a, "ry")
        return (f"M{f(cx - rx)} {f(cy)}A{f(rx)} {f(ry)} 0 1 0 {f(cx + rx)} {f(cy)}"
                f"A{f(rx)} {f(ry)} 0 1 0 {f(cx - rx)} {f(cy)}Z")
    if etiqueta == "rect":
        x, y, w, h = num(a, "x"), num(a, "y"), num(a, "width"), num(a, "height")
        rx = num(a, "rx", num(a, "ry"))
        ry = num(a, "ry", rx)
        rx, ry = min(rx, w / 2), min(ry, h / 2)
        if rx <= 0:
            return f"M{f(x)} {f(y)}h{f(w)}v{f(h)}h{f(-w)}Z"
        return (f"M{f(x + rx)} {f(y)}h{f(w - 2 * rx)}a{f(rx)} {f(ry)} 0 0 1 {f(rx)} {f(ry)}v{f(h - 2 * ry)}"
                f"a{f(rx)} {f(ry)} 0 0 1 {f(-rx)} {f(ry)}h{f(-(w - 2 * rx))}a{f(rx)} {f(ry)} 0 0 1 {f(-rx)} {f(-ry)}"
                f"v{f(-(h - 2 * ry))}a{f(rx)} {f(ry)} 0 0 1 {f(rx)} {f(-ry)}Z")
    raise ValueError(f"elemento no soportado: {etiqueta}")


def trazados_tabler(nodos: dict, icono: str) -> list[str] | None:
    if icono not in nodos:
        return None
    return [elemento_a_trazado(e, a) for e, a in nodos[icono] if a.get("stroke") != "none"]


def trazados_lucide(carpeta: Path, icono: str) -> list[str] | None:
    archivo = carpeta / "icons" / f"{icono}.svg"
    if not archivo.exists():
        return None
    salida = []
    for e in ET.parse(archivo).getroot().iter():
        etiqueta = e.tag.split("}")[-1]
        if etiqueta not in ("svg", "g", "title", "desc"):
            salida.append(elemento_a_trazado(etiqueta, e.attrib))
    return salida


# ---------------------------------------------------------------------------------------------------------------------
# Caja que ocupa un icono (para colocarlo en las escenas): se recorren los trazados de forma aproximada.

def puntos(d: str) -> list[tuple[float, float]]:
    fichas = re.findall(r"[A-Za-z]|-?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?", d)
    i, x, y, x0, y0, orden, salida = 0, 0.0, 0.0, 0.0, 0.0, "", []
    cuantos = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "Q": 4, "T": 2, "A": 7, "Z": 0}

    def n():
        nonlocal i
        v = float(fichas[i])
        i += 1
        return v

    while i < len(fichas):
        if re.match(r"[A-Za-z]", fichas[i]):
            orden = fichas[i]
            i += 1
            if orden in "Zz":
                x, y = x0, y0
                continue
        elif orden in "Mm":
            orden = "L" if orden == "M" else "l"
        rel = orden.islower()
        O = orden.upper()
        if O == "A":
            # Banderas pegadas («011»): la expresión regular las lee como un número; se separan.
            rx, ry = n(), n()
            n()
            resto = fichas[i]
            if re.fullmatch(r"[01]{2,}.*", resto) and "." not in resto[:2]:
                fichas[i:i + 1] = [resto[0], resto[1]] + ([resto[2:]] if len(resto) > 2 else [])
            n(); n()
            nx, ny = n(), n()
            if rel:
                nx += x; ny += y
            # Muestra del arco: los extremos y el punto medio desplazado lo suficiente.
            salida += [(x, y), (nx, ny), ((x + nx) / 2 - ry, (y + ny) / 2 - rx), ((x + nx) / 2 + ry, (y + ny) / 2 + rx)]
            x, y = nx, ny
            continue
        vals = [n() for _ in range(cuantos[O])]
        if O == "H":
            x = vals[0] + (x if rel else 0)
        elif O == "V":
            y = vals[0] + (y if rel else 0)
        else:
            for k in range(0, len(vals), 2):
                px, py = vals[k] + (x if rel else 0), vals[k + 1] + (y if rel else 0)
                salida.append((px, py))
            x, y = salida[-1]
        if O == "M":
            x0, y0 = x, y
        salida.append((x, y))
    return salida


def caja(trazos: list[str]) -> tuple[float, float, float, float]:
    ps = [p for d in trazos for p in puntos(d)]
    xs = [max(0.0, min(24.0, p[0])) for p in ps]
    ys = [max(0.0, min(24.0, p[1])) for p in ps]
    return min(xs) - 1, min(ys) - 1, max(xs) + 1, max(ys) + 1  # +1: medio grosor de línea original


# ---------------------------------------------------------------------------------------------------------------------
# Escenas

MARCO = "M6 3h88a3 3 0 0 1 3 3v88a3 3 0 0 1-3 3h-88a3 3 0 0 1-3-3v-88a3 3 0 0 1 3-3z"
AUMENTO = 1.45


def suelo(y: float) -> str:
    return f"M3 {f(y)}C25 {f(y - 3)} 45 {f(y + 3)} 70 {f(y - 1)}S92 {f(y - 2)} 97 {f(y)}"


def altura_suelo(y: float, x: float) -> float:
    """Altura de la línea de [suelo](y) en x (se recorren sus dos curvas)."""
    tramos = [((3, y), (25, y - 3), (45, y + 3), (70, y - 1)),
              ((70, y - 1), (95, y - 5), (92, y - 2), (97, y))]  # el control reflejado de «S»
    mejor, mejor_d = y, 1e9
    for p0, p1, p2, p3 in tramos:
        for i in range(101):
            t = i / 100
            u = 1 - t
            px = u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0]
            py = u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1]
            if abs(px - x) < mejor_d:
                mejor, mejor_d = py, abs(px - x)
    return mejor


def olas(y: float) -> str:
    # 8 ondas de 11,75 de ancho: de x = 3 a x = 97.
    return f"M3 {f(y)}" + "q3 -3 5.875 0t5.875 0" * 8


def mesa(y: float) -> list[str]:
    return [f"M10 {f(y)}h80v5h-80z", f"M16 {f(y + 5)}v{f(94 - y - 5)}", f"M84 {f(y + 5)}v{f(94 - y - 5)}"]


# Cada tema: fondo, línea de apoyo (los objetos «de suelo» se apoyan en ella) y grupos de objetos con su zona
# (x0, y0, x1, y1), tamaño (mínimo, máximo) y cuántos poner (mínimo, máximo).
TEMAS = {
    "Granja": dict(fondo=[suelo(74)], grupos=[
        (["t-pig", "t-horse", "l-tractor", "t-building-cottage", "l-duck", "l-rabbit", "t-windmill", "l-dog", "l-cat",
          "l-tree-deciduous", "t-garden-cart", "l-wheat", "l-egg"], "suelo", (24, 34), (2, 3)),
        (["l-sun", "l-cloud", "t-cloud", "l-bird", "t-sun"], "cielo", (14, 20), (1, 2))]),
    "Playa": dict(fondo=[olas(56), "M3 70C30 66 70 74 97 69"], grupos=[
        (["t-beach", "t-bucket", "t-shovel", "l-beach-ball", "l-shell", "l-parasol", "t-lifebuoy", "l-sandwich",
          "l-popsicle", "l-ice-cream-cone"], (8, 72, 92, 93), (16, 22), (2, 3)),
        (["l-sailboat", "l-ship", "t-speedboat", "t-sailboat", "t-jetski"], (8, 30, 92, 57, 58), (18, 24), (1, 1)),
        (["l-sun", "l-cloud", "l-bird", "t-cloud"], (8, 8, 92, 30), (12, 16), (1, 2))]),
    "Espacio": dict(fondo=[], grupos=[
        (["l-rocket", "t-planet", "l-earth", "t-ufo", "t-alien", "t-comet", "t-stars", "l-satellite", "l-moon",
          "t-meteor", "l-galaxy", "t-rocket", "l-orbit", "l-telescope", "l-sparkles"], (7, 7, 93, 93), (18, 28), (4, 5))]),
    "Fondo del mar": dict(fondo=[olas(20)], grupos=[
        (["l-fish", "t-fish", "l-shrimp", "l-fish-symbol", "l-shell", "l-snail", "l-turtle"], (8, 26, 92, 92), (14, 22), (3, 4)),
        (["t-submarine", "l-anchor", "t-treasure-chest", "t-anchor"], (8, 60, 92, 92), (20, 26), (1, 1)),
        (["l-sun", "l-cloud", "l-bird"], (8, 6, 92, 18), (9, 11), (1, 1))]),
    "Cumpleaños": dict(fondo=mesa(68), grupos=[
        (["l-cake", "l-cupcake", "l-gift", "t-gift", "l-party-popper", "l-cup-soda", "l-popsicle", "l-candy", "t-cake",
          "l-lollipop", "l-donut", "t-gift-open"], "mesa68", (18, 26), (3, 3)),
        (["l-balloon", "t-balloon", "t-confetti", "l-sparkles", "t-sparkles"], (8, 8, 92, 40), (14, 20), (2, 3))]),
    "Desayuno": dict(fondo=mesa(66), grupos=[
        (["t-teapot", "t-mug", "l-milk", "l-croissant", "l-apple", "l-banana", "t-bread", "l-cooking-pot",
          "t-bowl-spoon", "l-citrus", "t-bottle", "l-coffee", "t-eggs", "t-baguette"], "mesa66", (16, 24), (3, 4)),
        (["l-clock", "t-window", "l-lamp", "t-clock"], (10, 8, 90, 40), (16, 22), (1, 2))]),
    "Pícnic": dict(fondo=[suelo(76)], grupos=[
        (["l-tree-deciduous", "t-picnic-table", "l-sandwich", "l-apple", "l-shopping-basket", "t-basket", "l-grape",
          "l-cherry", "l-dog", "t-tree", "l-salad", "l-cup-soda"], "suelo", (18, 30), (3, 4)),
        (["l-sun", "l-cloud", "l-bird", "t-butterfly", "t-cloud"], "cielo", (12, 18), (1, 2))]),
    "Parque": dict(fondo=[suelo(76)], grupos=[
        (["l-tree-deciduous", "t-tree", "l-beach-ball", "t-monkeybar", "l-dog", "l-bike", "t-fountain", "l-shrub",
          "l-person-running", "t-skateboard", "l-scooter", "t-trees"], "suelo", (20, 30), (2, 3)),
        (["l-sun", "l-cloud", "l-kite", "l-balloon", "l-bird", "t-air-balloon"], "cielo", (12, 18), (2, 2))]),
    "Jardín": dict(fondo=[suelo(78)], grupos=[
        (["l-flower", "l-flower-2", "l-rose", "l-sprout", "t-plant", "l-plant-pot", "l-snail", "t-mushroom",
          "l-shrub", "l-birdhouse", "t-flower", "t-seedling", "t-plant-2"], "suelo", (16, 26), (3, 4)),
        (["t-butterfly", "l-bug", "l-sun", "l-bird", "l-cloud", "t-bug"], "cielo", (12, 18), (2, 2))]),
    "Bosque": dict(fondo=[suelo(76)], grupos=[
        (["l-tree-pine", "l-tree-deciduous", "t-trees", "t-deer", "l-squirrel", "t-mushroom", "t-acorn", "l-rabbit",
          "l-tent", "t-campfire", "t-tree", "l-shrub", "t-wood"], "suelo", (20, 32), (3, 3)),
        (["l-moon", "l-sun", "l-bird", "t-bat", "l-cloud"], "cielo", (12, 18), (1, 2))]),
    "Invierno": dict(fondo=[suelo(76)], grupos=[
        (["t-snowman", "l-tree-pine", "t-sleigh", "l-house", "t-christmas-tree", "t-building-cottage", "l-tent"],
         "suelo", (22, 32), (2, 3)),
        (["l-snowflake", "t-snowflake", "t-cloud-snow", "l-moon", "l-cloud-snow"], "cielo", (12, 18), (2, 3))]),
    "Ciudad": dict(fondo=[suelo(80), "M3 88H97"], grupos=[
        (["l-car", "l-bus", "l-truck", "t-traffic-lights", "l-building", "l-store", "l-house", "t-firetruck",
          "t-ambulance", "l-tram-front", "t-fire-hydrant", "l-utility-pole", "l-van", "t-bus-stop", "l-hotel"],
         "suelo", (20, 30), (3, 3)),
        (["l-plane", "t-helicopter", "l-sun", "l-cloud", "t-zeppelin"], "cielo", (14, 20), (1, 2))]),
    "Habitación": dict(fondo=["M3 78H97"], grupos=[
        (["l-bed", "l-lamp-floor", "l-armchair", "l-sofa", "t-rocking-chair", "l-toy-brick", "t-horse-toy", "t-robot",
          "l-dices", "l-beach-ball", "l-guitar", "t-desk", "l-wardrobe", "l-bed-single"], "suelo78", (20, 30), (3, 3)),
        (["l-clock", "t-window", "l-alarm-clock", "l-lamp", "t-clock"], (10, 8, 90, 40), (14, 20), (1, 2))]),
    "Concierto": dict(fondo=["M3 78H97", "M3 84H97"], grupos=[
        (["l-piano", "l-drum", "l-guitar", "t-microphone", "t-drums", "l-guitar-electric", "t-piano", "l-mic"],
         "suelo78", (22, 30), (2, 3)),
        (["l-music", "l-music-2", "l-music-4", "t-music", "l-clef-treble", "t-stars", "l-sparkles"],
         (8, 8, 92, 42), (12, 18), (3, 3))]),
    "Deportes": dict(fondo=[suelo(78)], grupos=[
        (["t-ball-football", "l-goal", "t-trophy", "l-basketball", "t-ball-tennis", "l-person-running", "t-bowling",
          "l-sport-shoe", "t-ball-volleyball", "l-trophy", "t-podium", "l-tennis-ball"], "suelo", (18, 28), (3, 3)),
        (["l-sun", "l-cloud", "t-medal", "l-medal"], "cielo", (12, 18), (1, 2))]),
    "Noche": dict(fondo=[suelo(76)], grupos=[
        (["l-house", "l-tent", "l-tree-pine", "t-campfire", "l-cat", "t-building-cottage", "t-tree", "l-houses"],
         "suelo", (22, 30), (2, 3)),
        (["l-moon", "t-moon-stars", "l-stars", "t-stars", "t-comet", "l-cloud-moon", "t-moon"], "cielo", (12, 18), (2, 3))]),
    "Obras": dict(fondo=[suelo(78)], grupos=[
        (["t-crane", "t-bulldozer", "t-backhoe", "l-truck", "l-traffic-cone", "t-traffic-cone", "l-toolbox",
          "t-ladder", "l-forklift", "t-garden-cart", "t-car-crane", "t-wrecking-ball"], "suelo", (20, 32), (3, 3)),
        (["l-sun", "l-cloud", "t-cloud"], "cielo", (12, 18), (1, 1))]),
    "Por el aire": dict(fondo=[suelo(84)], grupos=[
        (["l-plane", "t-helicopter", "t-air-balloon", "l-hot-air-balloon", "t-zeppelin", "t-parachute", "l-bird",
          "l-cloud", "l-sun", "l-drone", "t-plane", "l-kite"], (8, 8, 92, 80), (16, 26), (4, 4))]),
    "Feria": dict(fondo=[suelo(78)], grupos=[
        (["t-building-circus", "t-building-carousel", "l-ferris-wheel", "t-rollercoaster", "t-horse-toy",
          "l-popcorn", "l-ice-cream-cone", "l-balloon", "l-tent", "l-candy"], "suelo", (22, 32), (2, 3)),
        (["l-balloon", "t-balloon", "t-confetti", "l-stars", "l-party-popper"], "cielo", (12, 18), (2, 2))]),
    "Halloween": dict(fondo=[suelo(78)], grupos=[
        (["t-pumpkin-scary", "t-ghost", "l-ghost", "l-house", "l-candy", "l-tree-deciduous", "l-castle", "l-lollipop"],
         "suelo", (20, 30), (3, 3)),
        (["l-moon", "t-bat", "l-cloud-moon", "t-moon"], "cielo", (12, 18), (2, 2))]),
    "Navidad": dict(fondo=[suelo(78)], grupos=[
        (["t-christmas-tree", "l-gift", "t-gift", "t-gift-open", "t-cookie-man", "l-candy-cane", "t-snowman",
          "t-sleigh", "l-tree-pine"], "suelo", (20, 30), (3, 3)),
        (["l-star", "l-snowflake", "t-christmas-ball", "t-snowflake", "t-star", "l-bell"], "cielo", (12, 18), (2, 3))]),
    "Excursión": dict(fondo=[suelo(78), "M3 52L22 30L36 46L56 24L76 44L97 34"], grupos=[
        (["l-tent", "t-trekking", "l-backpack", "l-compass", "l-binoculars", "l-tree-pine", "t-campfire", "l-map",
          "l-flashlight", "t-tent"], "suelo", (20, 28), (2, 3)),
        (["l-sun", "l-bird", "l-cloud"], (8, 8, 92, 22), (10, 12), (1, 1))]),
    "Mercado": dict(fondo=mesa(66), grupos=[
        (["l-apple", "l-banana", "l-cherry", "l-grape", "l-citrus", "l-carrot", "l-broccoli", "l-mango", "t-lemon",
          "t-melon", "t-pepper", "t-avocado", "l-leafy-green", "t-carambola", "t-mushroom"], "mesa66", (16, 22), (4, 4)),
        (["l-shopping-basket", "l-shopping-cart", "l-store", "t-basket"], (10, 8, 90, 40), (18, 24), (1, 1))]),
    "Mascotas": dict(fondo=[suelo(78)], grupos=[
        (["l-dog", "l-cat", "l-doghouse", "t-dog-bowl", "l-bone", "l-rabbit", "l-turtle", "t-paw", "t-cat", "t-dog",
          "l-rat", "l-birdhouse"], "suelo", (18, 28), (3, 3)),
        (["l-sun", "l-bird", "l-cloud", "t-butterfly"], "cielo", (12, 18), (1, 2))]),
}


def zona_de(clave, fondo_y):
    if isinstance(clave, tuple):
        # (x0, y0, x1, y1) o (x0, y0, x1, y1, línea de apoyo)
        return clave[:4], (clave[4] if len(clave) == 5 else None)
    if clave == "suelo":
        return (7, 20, 93, fondo_y), fondo_y
    if clave == "cielo":
        return (8, 7, 92, 40), None
    if clave.startswith("mesa"):
        y = float(clave[4:])
        return (12, 10, 88, y), y
    if clave.startswith("suelo"):
        y = float(clave[5:])
        return (7, 10, 93, y), y
    raise ValueError(clave)


def escena(tema: str, n: int, iconos: dict) -> dict | None:
    datos = TEMAS[tema]
    rnd = random.Random(f"{tema}-{n}")
    # Altura del suelo del tema (para «suelo»): la del primer trazado de suelo ondulado.
    y_suelo, ondulado = 76.0, False
    for d in datos["fondo"]:
        m = re.match(r"M3 ([\d.]+)C", d)
        if m:
            y_suelo, ondulado = float(m.group(1)), True
    puestas, cajas = [], []
    for pool, clave, (tmin, tmax), (cmin, cmax) in datos["grupos"]:
        # Objetos más grandes que el tamaño de la lista (las escenas se veían vacías), salvo en el cielo pequeño.
        tmin, tmax = tmin * AUMENTO, tmax * AUMENTO
        (x0, y0, x1, y1), apoyo = zona_de(clave, y_suelo)
        sobre_suelo = clave == "suelo" and ondulado
        disponibles = [p for p in pool if p in iconos]
        rnd.shuffle(disponibles)
        quiero = rnd.randint(cmin, cmax)
        for ident in disponibles:
            if quiero == 0:
                break
            bx0, by0, bx1, by1 = iconos[ident]["caja"]
            for _ in range(40):
                t = rnd.uniform(tmin, tmax)  # lado de la caja de 24 una vez escalada
                k = t / 24
                ancho, alto = (bx1 - bx0) * k, (by1 - by0) * k
                if ancho > x1 - x0 or alto > y1 - y0:
                    continue
                cx = rnd.uniform(x0, x1 - ancho)
                if sobre_suelo:
                    # Apoyado en la línea del suelo justo debajo de su centro (un poco hundido, como en la hierba).
                    cy = altura_suelo(y_suelo, cx + ancho / 2) + 1 - alto
                else:
                    cy = (apoyo - alto) if apoyo is not None else rnd.uniform(y0, y1 - alto)
                if cy < y0 - 12:
                    continue
                c = (cx - 1.5, cy - 1.5, cx + ancho + 1.5, cy + alto + 1.5)
                if any(not (c[2] < o[0] or c[0] > o[2] or c[3] < o[1] or c[1] > o[3]) for o in cajas):
                    continue
                volteo = rnd.random() < 0.35
                # Posición del origen de la caja de 24 para que su contenido quede en (cx, cy).
                ox = cx - (24 - bx1) * k if volteo else cx - bx0 * k
                puestas.append({"d": ident, "x": round(ox, 2), "y": round(cy - by0 * k, 2), "t": round(t, 2),
                                **({"f": 1} if volteo else {})})
                cajas.append(c)
                quiero -= 1
                break
    if len(puestas) < 3:
        return None
    return {"trazos": [MARCO] + datos["fondo"], "piezas": puestas}


# ---------------------------------------------------------------------------------------------------------------------

def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--tabler", type=Path)
    ap.add_argument("--lucide", type=Path)
    ap.add_argument("--cache", type=Path, default=RAIZ / "build" / "fuentes_dibujos")
    args = ap.parse_args()
    tabler = args.tabler or descargar("@tabler/icons", VERSION_TABLER, args.cache)
    lucide = args.lucide or descargar("lucide-static", VERSION_LUCIDE, args.cache)
    nodos_tabler = json.loads((tabler / "tabler-nodes-outline.json").read_text(encoding="utf-8"))

    dibujos, iconos, avisos = [], {}, []
    categoria = None
    for linea in LISTA.read_text(encoding="utf-8").splitlines():
        linea = linea.strip()
        if not linea or linea.startswith("# ") and linea[2:] not in CATEGORIAS:
            continue
        if linea.startswith("# "):
            categoria = linea[2:]
            continue
        fuente, icono, nombre = linea.split()
        ident = f"{fuente}-{icono}"
        if ident in iconos:
            avisos.append(f"repetido: {ident} ({nombre})")
            continue
        trazos = trazados_tabler(nodos_tabler, icono) if fuente == "t" else trazados_lucide(lucide, icono)
        if not trazos:
            avisos.append(f"no existe: {ident}")
            continue
        d = {"id": ident, "nombre": nombre.replace("_", " "), "categoria": categoria,
             "fuente": "Tabler Icons" if fuente == "t" else "Lucide", "trazos": trazos}
        dibujos.append(d)
        iconos[ident] = {"caja": caja(trazos)}

    # Escenas hasta llegar a TOTAL, repartidas entre los temas.
    escenas = []
    faltan = TOTAL - len(dibujos)
    n = 0
    while len(escenas) < faltan and n < 200:
        n += 1
        for tema in TEMAS:
            if len(escenas) >= faltan:
                break
            e = escena(tema, n, iconos)
            if e:
                escenas.append({"id": f"e-{len(escenas) + 1:03d}", "nombre": f"{tema} {n}", "categoria": "Escenas",
                                "fuente": "PintaMundo", "caja": 100, "grosor": 1.5, **e})

    (SALIDA / "dibujos").mkdir(parents=True, exist_ok=True)
    (SALIDA / "licencias").mkdir(parents=True, exist_ok=True)
    biblioteca = {"version": 2, "caja": 24, "categorias": CATEGORIAS, "dibujos": dibujos + escenas}
    (SALIDA / "dibujos" / "biblioteca.json").write_text(
        json.dumps(biblioteca, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    (SALIDA / "licencias" / "tabler.txt").write_text(
        f"Tabler Icons {VERSION_TABLER}\n\n" + (tabler / "LICENSE").read_text(encoding="utf-8"), encoding="utf-8")
    (SALIDA / "licencias" / "lucide.txt").write_text(
        f"Lucide {VERSION_LUCIDE}\n\n" + (lucide / "LICENSE").read_text(encoding="utf-8"), encoding="utf-8")
    for a in avisos:
        print("aviso:", a)
    porcat = {c: sum(1 for d in dibujos if d["categoria"] == c) for c in CATEGORIAS}
    print(porcat)
    print(len(dibujos), "iconos +", len(escenas), "escenas =", len(dibujos) + len(escenas))


if __name__ == "__main__":
    sys.exit(main())
