package es.pintamundo.logica

/**
 * Tamaño de las zonas al pintar, medido en milímetros reales de pantalla (lado aproximado de cada zona). La «muy
 * pequeña» nunca baja de 8 mm para que un dedo la acierte en un móvil de 6". «Muy grande» no divide: solo las áreas
 * que forma el propio dibujo.
 */
enum class TamanoZona(val nombre: String, val milimetros: Float?) {
    MUY_PEQUENA("Muy pequeñas", 8f),
    PEQUENA("Pequeñas", 12f),
    MEDIANA("Medianas", 18f),
    GRANDE("Grandes", 28f),
    MUY_GRANDE("Muy grandes", null);

    /**
     * Lado de la celda en píxeles del lienzo de trabajo, sabiendo cuántos píxeles de pantalla mide el lienzo
     * ([ladoEnPantalla]) y cuántos píxeles hay por milímetro en esta pantalla.
     */
    fun ladoCelda(ladoLienzo: Int, ladoEnPantalla: Float, pixelesPorMm: Float): Int? {
        val mm = milimetros ?: return null
        val pantallaPorLienzo = ladoEnPantalla / ladoLienzo
        return (mm * pixelesPorMm / pantallaPorLienzo).toInt().coerceAtLeast(8)
    }
}

/**
 * Grupo de edad: decide qué tamaños de zona, colores, herramientas y dibujos se ofrecen. Los padres pueden cambiarlo.
 * Los grosores de pincel y de goma van en píxeles del lienzo de trabajo (1024 de lado); [grosorLibre]: deslizador.
 */
enum class Grupo(
    val letra: String,
    val descripcion: String,
    val tamanos: List<TamanoZona>,
    val paleta: List<ColorConNombre>,
    /** Máximo de áreas cerradas de los dibujos que se le ofrecen (null = todos). */
    val maximoAreas: Int?,
    val herramientas: List<Herramienta>,
    val grosores: List<Float>,
    val gomas: List<Float>,
    val grosorLibre: Boolean,
    val espejo: Boolean,
    val porNumeros: Boolean,
    val importar: Boolean,
    val espectro: Boolean,
) {
    A(
        "A", "De 2 a 4 años", listOf(TamanoZona.GRANDE, TamanoZona.MUY_GRANDE), Colores.ARCOIRIS, 4,
        listOf(Herramienta.CUBO, Herramienta.ROTULADOR, Herramienta.GOMA, Herramienta.SELLO),
        grosores = listOf(44f), gomas = listOf(40f, 80f), grosorLibre = false,
        espejo = false, porNumeros = false, importar = false, espectro = false,
    ),
    B(
        "B", "De 5 a 7 años", listOf(TamanoZona.MEDIANA, TamanoZona.GRANDE, TamanoZona.MUY_GRANDE), Colores.PALETA_36, 7,
        listOf(
            Herramienta.CUBO, Herramienta.ROTULADOR, Herramienta.CERAS, Herramienta.LAPIZ, Herramienta.SPRAY,
            Herramienta.GOMA, Herramienta.SELLO, Herramienta.PEGATINA,
        ),
        grosores = listOf(12f, 24f, 40f), gomas = listOf(16f, 32f, 64f), grosorLibre = false,
        espejo = true, porNumeros = true, importar = false, espectro = false,
    ),
    C(
        "C", "8 años o más", TamanoZona.entries.toList(), Colores.PALETA_36, null,
        Herramienta.entries.toList(),
        grosores = listOf(6f, 14f, 28f, 48f), gomas = listOf(8f, 16f, 32f, 56f, 90f), grosorLibre = true,
        espejo = true, porNumeros = true, importar = true, espectro = true,
    );

    /** Tamaño que se propone al empezar un dibujo. */
    val tamanoInicial: TamanoZona get() = if (this == A) TamanoZona.MUY_GRANDE else TamanoZona.GRANDE

    /** Cuántos colores se usan al pintar por números. */
    val coloresPorNumeros: Int get() = if (this == B) 6 else 10

    companion object {
        fun deEdad(edad: Int): Grupo = when {
            edad <= 4 -> A
            edad <= 7 -> B
            else -> C
        }

        fun deLetra(letra: String?): Grupo? = entries.firstOrNull { it.letra == letra }
    }
}
