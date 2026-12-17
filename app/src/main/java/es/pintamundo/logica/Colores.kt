package es.pintamundo.logica

/** Un color con su nombre (los niños aprenden los colores por su nombre). [argb] en formato 0xAARRGGBB. */
data class ColorConNombre(val nombre: String, val argb: Int)

object Colores {
    private fun c(nombre: String, rgb: Long) = ColorConNombre(nombre, (0xFF000000L or rgb).toInt())

    /** Los 7 del arcoíris, para los más pequeños. */
    val ARCOIRIS = listOf(
        c("rojo", 0xE53935),
        c("naranja", 0xFB8C00),
        c("amarillo", 0xFDD835),
        c("verde", 0x43A047),
        c("azul", 0x1E88E5),
        c("añil", 0x3949AB),
        c("violeta", 0x8E24AA),
    )

    /** Paleta de 36 colores con nombre, en 6 filas por familias. */
    val PALETA_36 = listOf(
        // Rojos y rosas
        c("rojo", 0xE53935), c("rojo oscuro", 0xB71C1C), c("rosa", 0xF48FB1),
        c("rosa chicle", 0xFF4FA3), c("frambuesa", 0xC2185B), c("salmón", 0xFF8A65),
        // Naranjas y marrones
        c("naranja", 0xFB8C00), c("mandarina", 0xFF6D00), c("melocotón", 0xFFCC99),
        c("marrón", 0x8D5524), c("chocolate", 0x5D3A1A), c("canela", 0xC68642),
        // Amarillos
        c("amarillo", 0xFDD835), c("limón", 0xF4FF52), c("mostaza", 0xD4A017),
        c("oro", 0xFFC107), c("crema", 0xFFF3C4), c("arena", 0xE6C99A),
        // Verdes
        c("verde", 0x43A047), c("verde lima", 0x9BE33B), c("verde hierba", 0x5DBB3F),
        c("verde oscuro", 0x1B5E20), c("menta", 0x98E8C1), c("oliva", 0x808000),
        // Azules
        c("azul", 0x1E88E5), c("azul cielo", 0x81D4FA), c("azul marino", 0x0D2A6B),
        c("turquesa", 0x1DE9B6), c("celeste", 0xB3E5FC), c("añil", 0x3949AB),
        // Violetas y neutros
        c("violeta", 0x8E24AA), c("lila", 0xC8A2C8), c("morado", 0x5E2A84),
        c("negro", 0x212121), c("gris", 0x9E9E9E), c("blanco", 0xFFFFFF),
    )

    /** Nombre del color de la paleta de 36 más parecido a [argb] (para los colores elegidos en el espectro). */
    fun nombreParecido(argb: Int): String = PALETA_36.minBy { c ->
        val dr = ((c.argb shr 16) and 0xFF) - ((argb shr 16) and 0xFF)
        val dg = ((c.argb shr 8) and 0xFF) - ((argb shr 8) and 0xFF)
        val db = (c.argb and 0xFF) - (argb and 0xFF)
        2 * dr * dr + 4 * dg * dg + 3 * db * db
    }.nombre

    /** Color a partir de tono (0..360), saturación y luminosidad (0..1), en ARGB. */
    fun desdeHsl(tono: Float, saturacion: Float, luz: Float): Int {
        val c = (1 - kotlin.math.abs(2 * luz - 1)) * saturacion
        val h = (tono % 360f) / 60f
        val x = c * (1 - kotlin.math.abs(h % 2 - 1))
        val (r1, g1, b1) = when (h.toInt()) {
            0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        val m = luz - c / 2
        fun canal(v: Float) = ((v + m) * 255).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (canal(r1) shl 16) or (canal(g1) shl 8) or canal(b1)
    }

    /** Color de las líneas del dibujo y de los huecos pequeños. */
    const val LINEA: Int = 0xFF2B2B2B.toInt()

    /** Color de las líneas finas que separan las zonas de una misma área. */
    const val SEPARACION: Int = 0xFFC9C9C9.toInt()

    /** Fondo sin pintar. */
    const val PAPEL: Int = 0xFFFFFFFF.toInt()
}
