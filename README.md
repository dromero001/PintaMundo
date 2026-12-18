# PintaMundo

**A colouring app for kids, tablet-first and phone-friendly: tap a zone to fill it or paint freely with markers,
crayons, watercolour, spray and glitter; 1,000 drawings, profiles by age, colour by numbers, and any picture turned
into a colouring page on the device.**

> 🇪🇸 **Español:** [LEEME.md](LEEME.md) · User guide (Spanish): [docs/MANUAL_USUARIO.md](docs/MANUAL_USUARIO.md) ·
> Design (Spanish): [docs/DISENO.md](docs/DISENO.md)

> **Status:** version 1.0.2 — all four phases of the design are implemented.

## Highlights

| | |
|---|---|
| 👧 **Profiles by age** | Each child has a profile (name, age, avatar). Three age groups (2–4, 5–7, 8+) decide colours, tools, zone sizes and how complex the offered drawings are; parents can override the group and switch sounds, confetti, spoken colour names and left-handed mode per child. |
| 🖍️ **Tap-to-fill zones** | Drawings are split into zones; pick a colour and tap. Five zone sizes measured in real millimetres of the screen (never below ~8 mm, so they work on a 6" phone); big areas are subdivided into Voronoi cells from a stored seed, so a saved drawing always reopens with the same zones. |
| ✏️ **Free painting** | Marker, pencil and crayon (with paper grain), watercolour, spray, glitter, rainbow brush, highlighter, stamps and stickers; erasers in 2–5 sizes; mirror painting (2, 4 or 8-fold); "stay inside the lines"; pinch to zoom and pan. The drawing's outline is always on top. |
| 🌈 **Colours with names** | The 7 rainbow colours (ages 2–4) or a named 36-colour palette, recent colours, a full-spectrum picker and an eyedropper (8+); the chosen colour's name can be read aloud. |
| 🔢 **Colour by numbers** | Every zone gets a number placed at its most interior point; only the right colour fills it. |
| 🖼️ **1,000 drawings** | 735 everyday objects in 17 categories from permissively licensed outline icon sets, redrawn with thick lines, plus 265 original scenes (farm, beach, space, birthday, city…) composed by the repository's generator. Vector, offline, ~330 KB. |
| 📷 **Import anything** | From the gallery, the camera, a file or (parent area only) a URL. Black-and-white drawings are cleaned up with adaptive thresholding; colour photos are simplified into closed colour patches (k-means) whose borders become the lines. Detail slider with live preview. |
| ▶️ **Gallery and replay** | Started and finished drawings per profile; "watch how I painted it" replays every action; save to the gallery, share and print (sharing and printing behind the parent question). |
| 🛡️ **Made for kids** | No ads, no purchases, no data collection; works offline except for importing a picture from a URL (parent area only). Parent area behind an adult question, screen pinning, left-handed layout. Sounds are synthesised by the app. |

## How it works

All the geometry and image processing is plain Kotlin (`logica/`, no Android) and unit-tested on the JVM:

1. **Parse** each drawing's SVG path data (M/L/H/V/C/S/Q/T/A/Z) and flatten curves and arcs into polylines
   (`RutaSvg`); scenes place library icons with a transform on top of their own frame and background (`Biblioteca`).
2. **Rasterise** the outline on a 1024×1024 working canvas as round-capped strokes (`Rasterizar`).
3. **Label** the closed areas with a flood fill; tiny enclosed specks become part of the line (`Zonas`).
4. **Subdivide** large areas into cells of the chosen size: random seeds relaxed with Lloyd iterations, Voronoi
   assignment through a bucket grid, then a repair pass merging stray fragments and too-small cells into the
   neighbour with the longest shared border.
5. **Paint** in layers: zone fills (bitmap), hand-painted strokes (higher-resolution bitmap; each stroke is rendered
   in a scratch layer for grain, translucency and clipping, then composited — or punched out, for the eraser), the
   stroke in progress, and the outline on top as a vector path. Every action is recorded (`Historia`) for unlimited
   undo/redo, saving and replay.
6. **Colour by numbers** (`PorNumeros`): colours per area with a stained-glass variation inside subdivided areas;
   labels at the maximum of a chamfer distance transform.
7. **Import** (`ALineas`): fit into the square, then either adaptive threshold (integral image) or blur → k-means →
   majority filter → absorb small patches → colour borders; remove specks and thicken lines.

## Tech

Kotlin, Jetpack Compose (Material 3, adaptive layouts for tablets and phones), Room (with migrations), Android
graphics (bitmaps, Porter-Duff compositing, shaders), SoundPool with synthesised WAVs, TextToSpeech, FileProvider,
MediaStore and AndroidX Print. No network libraries, no analytics.

## Build and test

```
./gradlew testDebugUnitTest      # logic tests; also writes sample sheets to app/build/vistas/
./gradlew assembleRelease
python tools/importar_dibujos.py # regenerate the 1,000-drawing library from tools/dibujos.txt and the scene themes
```

## Prior art

Studied for ideas (no code copied): [Coloring Book (F-Droid)](https://f-droid.org/en/packages/eu.quelltext.coloring/),
[Little Painter](https://f-droid.org/en/packages/io.github.marietetbc.littlepainter/), [Tux Paint](https://tuxpaint.org/).

## License and trademarks

Code under the [MIT License](LICENSE) © 2026 David Romero. The library drawings are made from
[Tabler Icons](https://tabler.io/icons) (MIT) and [Lucide](https://lucide.dev) (ISC; some icons MIT from Feather),
redrawn with thicker lines; their licences ship in `app/src/main/assets/licencias/` and are shown in the app. The
scenes and sounds are original. Product and company names are trademarks of their respective owners; this personal
project is not affiliated with them.

## Author

**David Romero** — [github.com/dromero001](https://github.com/dromero001)
