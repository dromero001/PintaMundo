# PintaMundo — Diseño

App Android para que los niños coloreen dibujos, pensada primero para **tablets** y usable en **móviles de 6" o más**.
Diseño de diciembre de 2026. **Hecho entero en la versión 1.0** (biblioteca: 735 iconos + 265 escenas).

## 1. Perfiles y edades

Al abrir la app se elige (o se crea) un **perfil**: solo **nombre** y **edad** (y un avatar para reconocerlo sin leer).
La edad decide el grupo y, con él, qué opciones se ven. Los padres pueden cambiar las opciones de cada perfil.

| Grupo | Edad | Pintar por zonas | Colores | Pintar a mano | Extras |
|---|---|---|---|---|---|
| **A** | 2–4 | Zonas grandes y muy grandes | Los 7 del arcoíris (con nombre y dibujo) | Rotulador gordo, 2 gomas | Sellos, confeti. Sin importar ni pintar por números |
| **B** | 5–7 | De mediana a muy grande | Paleta de 36 con nombre | Rotulador, ceras, lápiz, spray; 3 gomas | Pintar por números, pegatinas, espejo |
| **C** | 8+ | Los 5 tamaños | 36 + barra del espectro completo | Todos los pinceles, 5 gomas, grosor libre | Importar fotos/URL, convertir a líneas, cuentagotas |

Cada perfil guarda sus dibujos empezados y terminados, su color favorito y sus ajustes.

## 2. Biblioteca de 1.000 dibujos

**Requisito:** formas cotidianas, fáciles de pintar, sin problemas de derechos.

- **Base (~700):** iconos de contorno con licencia libre (p. ej. Tabler Icons, MIT; también Lucide, ISC), elegidos para
  niños (animales, comida, juguetes, vehículos, casa, ropa, naturaleza, oficios, fiestas…) y **redibujados** con línea
  gruesa, esquinas suaves y formas cerradas. El aviso de licencia va en los créditos.
- **Escenas propias (~300):** composiciones de varios objetos sobre un fondo sencillo (picnic, cocina, playa, granja,
  espacio, parque, cumpleaños…), generadas con una herramienta del repositorio. Son 100 % nuestras.
- **Categorías y dificultad:** cada dibujo lleva categoría, etiquetas y una dificultad (número de zonas naturales) para
  ofrecer a cada grupo de edad los adecuados.
- **Formato:** vectorial (SVG convertido a *path* de Android) → pesa poco (1.000 dibujos caben en pocos MB) y se ve nítido
  a cualquier tamaño. Sin internet.
- **Imágenes del usuario:** sección aparte, **«Mis dibujos importados»** (ver 6).

## 3. Pintar por zonas

1. Se dibuja el contorno sobre un lienzo blanco y se calculan las **zonas naturales** (cada área cerrada).
2. Según el **tamaño de zona** elegido (5 opciones: muy pequeña, pequeña, mediana, grande, muy grande), las zonas
   grandes se **subdividen al azar** (teselación de Voronoi recortada a la forma, con líneas finas de separación).
   - El tamaño se calcula en **milímetros reales de pantalla** (densidad del dispositivo): la zona «muy pequeña» nunca
     baja de ~8×8 mm, para que un dedo la acierte en un móvil de 6".
   - La subdivisión es aleatoria pero reproducible (se guarda la semilla): al volver a un dibujo, las zonas son las mismas.
3. Se elige un color y **al tocar una zona se rellena entera** (con un pequeño efecto y sonido).
4. Tocar una zona ya pintada con otro color la cambia. Deshacer/rehacer ilimitado.
5. **Pintar por números** (grupos B y C): cada zona lleva un número y cada número un color; al acabar, confeti.

## 4. Colores

- **Arcoíris (7):** rojo, naranja, amarillo, verde, azul, añil, violeta, con su **nombre** y una muestra grande.
- **Paleta de 36** con nombre (organizada en 6 filas por familias):
  - Rojos/rosas: rojo, rojo oscuro, rosa, rosa chicle, frambuesa, salmón
  - Naranjas/marrones: naranja, mandarina, melocotón, marrón, chocolate, canela
  - Amarillos: amarillo, limón, mostaza, oro, crema, arena
  - Verdes: verde, verde lima, verde hierba, verde oscuro, menta, oliva
  - Azules: azul, azul cielo, azul marino, turquesa, celeste, añil
  - Violetas y neutros: violeta, lila, morado, negro, gris, blanco
- **Barra del espectro completo** (grupo C): un deslizador con todos los tonos y otro de claro/oscuro, con muestra del
  color elegido; los colores usados se guardan como **recientes**.
- **Cuentagotas:** coger un color tocando el dibujo.

## 5. Pintar a mano (modo libre)

- El dibujo puede pintarse **sin zonas**: por donde pasa el dedo se pinta con la herramienta y el color actuales.
- **Las líneas del dibujo siempre quedan por encima** (capa aparte): pintar nunca tapa los bordes.
- Opción **«no salirse»**: el trazo se recorta a la zona donde empezó.
- **Herramientas:** rotulador, lápiz (textura), ceras, pincel/acuarela, spray, purpurina, arcoíris (cambia de color al
  pintar), rotulador fosforito, cubo de pintura, **sellos y pegatinas**, **espejo** (simetría 2, 4 u 8).
- **Grosores** por herramienta y **gomas de borrar** de varios tamaños (2 a 5 según la edad).
- **Zoom y desplazamiento** con dos dedos; deshacer/rehacer.

## 6. Importar dibujos

- Desde la **galería**, la **cámara**, un **archivo** o una **URL** (la URL, solo en la zona de padres).
- Recomendación en pantalla: **mejor dibujos en blanco y negro**.
- **Si la imagen es en color, la app la convierte en líneas para colorear**, en el propio móvil:
  1. escala de grises y suavizado (quita ruido conservando los bordes);
  2. detección de bordes;
  3. limpieza de trocitos sueltos, unión de huecos pequeños y engordado de líneas.
  
  Deslizador de **«nivel de detalle»** con vista previa antes de guardar. El resultado: líneas negras sobre blanco,
  sin relleno.
- Los importados van a **«Mis dibujos importados»** y se pintan por zonas o a mano como los demás.

## 7. Galería y compartir

- **Mis dibujos:** empezados (con miniatura y progreso) y terminados, por perfil.
- Guardar en la galería del dispositivo, compartir e imprimir.
- **«Ver cómo lo he pintado»:** repetición acelerada del dibujo coloreándose.
- Premios suaves: confeti y sonido al terminar (desactivables).

## 8. Para niños (y padres)

- Botones grandes, iconos antes que texto, colores con nombre leído en voz alta (opcional).
- **Zona de padres** protegida con una pregunta para adultos (p. ej. una multiplicación): perfiles, opciones por
  perfil, importar desde URL, borrar, sonidos.
- **Sin anuncios, sin compras dentro de la app, sin recogida de datos**; funciona sin internet (salvo importar URL).
- Fijar la app en pantalla (Android *screen pinning*) para que el niño no salga.
- **Modo zurdos:** barras de herramientas al otro lado.
- Tablet: herramientas en un lateral y paleta abajo; móvil: barra compacta abajo y paleta desplegable.

## 9. Fases

1. **Base:** perfiles A/B/C, biblioteca inicial (~150 dibujos), pintar por zonas con 5 tamaños, arcoíris y 36 colores,
   deshacer, guardar.
2. **Pintar a mano:** herramientas, gomas, espejo, zoom, líneas por encima, barra del espectro, cuentagotas.
3. **Importar:** galería, cámara, URL, conversión a líneas con nivel de detalle.
4. **Biblioteca completa (1.000)** y escenas; pintar por números; galería, compartir, repetición; sonidos y confeti.
