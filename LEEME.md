# PintaMundo

**App para que los niños coloreen, pensada primero para tablets y también para móviles: tocar una zona para
rellenarla o pintar a mano con rotulador, ceras, acuarela, spray y purpurina; 1.000 dibujos, perfiles por edad,
pintar por números y cualquier imagen convertida en un dibujo para colorear en el propio dispositivo.**

> 🇬🇧 **English:** [README.md](README.md) · Manual: [docs/MANUAL_USUARIO.md](docs/MANUAL_USUARIO.md) ·
> Diseño: [docs/DISENO.md](docs/DISENO.md)

> **Estado:** versión 1.0.2, con las cuatro fases del diseño hechas.

## Lo principal

| | |
|---|---|
| 👧 **Perfiles por edad** | Cada niño tiene su perfil (nombre, edad y avatar). Tres grupos (2–4, 5–7 y 8 o más) deciden colores, herramientas, tamaños de zona y lo complicados que son los dibujos; los padres pueden cambiar el grupo y, por niño, los sonidos, el confeti, la voz y el modo zurdo. |
| 🖍️ **Rellenar tocando** | Los dibujos se dividen en zonas: se elige un color y se toca. Cinco tamaños de zona medidos en milímetros reales de la pantalla (nunca menos de ~8 mm, para poder usarse en un móvil de 6"); las áreas grandes se dividen en celdas de Voronoi con una semilla guardada, así un dibujo guardado vuelve siempre con las mismas zonas. |
| ✏️ **Pintar a mano** | Rotulador, lápiz y ceras (con grano de papel), acuarela, spray, purpurina, pincel arcoíris, fosforito, sellos y pegatinas; gomas de 2 a 5 tamaños; dibujo en espejo (2, 4 u 8); «no salirse»; zoom y desplazamiento con dos dedos. Las líneas del dibujo siempre por encima. |
| 🌈 **Colores con nombre** | Los 7 del arcoíris (2–4 años) o 36 con nombre, colores recientes, cualquier color del espectro y cuentagotas (8 o más); el nombre del color se puede decir en voz alta. |
| 🔢 **Pintar por números** | Cada zona lleva un número en su punto más interior; solo se rellena con el color que toca. |
| 🖼️ **1.000 dibujos** | 735 objetos cotidianos en 17 categorías, de colecciones de iconos con licencia libre redibujados con línea gruesa, y 265 escenas propias (granja, playa, espacio, cumpleaños, ciudad…) compuestas por el generador del repositorio. Vectoriales, sin internet, ~330 KB. |
| 📷 **Importar lo que quieras** | De la galería, la cámara, un archivo o (solo en la zona de padres) una URL. Los dibujos en blanco y negro se limpian con un umbral adaptativo; las fotos en color se simplifican en manchas de color cerradas (k-medias) cuyos bordes son las líneas. Deslizador de detalle con vista previa. |
| ▶️ **Galería y repetición** | Dibujos empezados y terminados por perfil; «ver cómo lo he pintado» repite cada paso; guardar en la galería, compartir e imprimir (compartir e imprimir, tras la pregunta para adultos). |
| 🛡️ **Hecha para niños** | Sin anuncios, sin compras y sin recoger datos; funciona sin internet salvo para importar una imagen desde una URL (solo en la zona de padres). Zona de padres con pregunta para adultos, fijar la app en pantalla, modo zurdos. Los sonidos los genera la propia app. |

## Cómo funciona

Toda la geometría y el tratamiento de imagen es Kotlin sin Android (`logica/`) y está probado en el PC:

1. **Leer** los trazados SVG de cada dibujo (M/L/H/V/C/S/Q/T/A/Z) y aproximar curvas y arcos con líneas quebradas
   (`RutaSvg`); las escenas colocan iconos de la biblioteca, escalados y movidos, sobre su marco y su fondo (`Biblioteca`).
2. **Rasterizar** el contorno en un lienzo de trabajo de 1024×1024 con trazos de punta redonda (`Rasterizar`).
3. **Etiquetar** las áreas cerradas con un relleno por inundación; los trocitos diminutos pasan a ser línea (`Zonas`).
4. **Dividir** las áreas grandes en celdas del tamaño elegido: semillas al azar relajadas con Lloyd, reparto de
   Voronoi con una rejilla de cubos y una pasada que une los trozos sueltos y las celdas pequeñas a la vecina con más
   borde compartido.
5. **Pintar** en capas: el relleno de las zonas (imagen), lo pintado a mano (imagen de más resolución; cada trazo se
   pinta aparte para el grano, la transparencia y el recorte, y luego se pega, o se resta si es la goma), el trazo en
   curso y el contorno encima como trazado vectorial. Cada acción queda en la historia (`Historia`): deshacer y
   rehacer sin límite, guardar y repetir.
6. **Por números** (`PorNumeros`): un color por área, con variación tipo vidriera en las áreas divididas; los números
   en el máximo de una transformada de distancia por chaflán.
7. **Importar** (`ALineas`): encajar en el cuadrado y después umbral adaptativo (imagen integral) o suavizado →
   k-medias → filtro de mayoría → absorber manchas pequeñas → bordes entre colores; quitar motas y engordar líneas.

## Tecnologías

Kotlin, Jetpack Compose (Material 3, diseño adaptado a tablet y móvil), Room (con migraciones), gráficos de Android
(imágenes, composición Porter-Duff, sombreadores), SoundPool con WAV sintetizados, TextToSpeech, FileProvider,
MediaStore y AndroidX Print. Sin librerías de red ni de analítica.

## Compilar y probar

```
./gradlew testDebugUnitTest      # pruebas de la lógica; deja hojas de muestra en app/build/vistas/
./gradlew assembleRelease
python tools/importar_dibujos.py # regenera los 1.000 dibujos desde tools/dibujos.txt y los temas de escenas
```

## Referencias

Estudiadas para sacar ideas (sin copiar código): [Coloring Book (F-Droid)](https://f-droid.org/en/packages/eu.quelltext.coloring/),
[Little Painter](https://f-droid.org/en/packages/io.github.marietetbc.littlepainter/) y [Tux Paint](https://tuxpaint.org/).

## Licencia y marcas

Código con [licencia MIT](LICENSE) © 2026 David Romero. Los iconos de la biblioteca salen de
[Tabler Icons](https://tabler.io/icons) (MIT) y [Lucide](https://lucide.dev) (ISC; algunos MIT de Feather), redibujados
con líneas más gruesas; sus licencias van en `app/src/main/assets/licencias/` y se muestran en la app. Las escenas y
los sonidos son propios. Los nombres de productos y empresas son marcas de sus propietarios; este proyecto personal
no tiene relación con ellos.

## Autor

**David Romero** — [github.com/dromero001](https://github.com/dromero001)
