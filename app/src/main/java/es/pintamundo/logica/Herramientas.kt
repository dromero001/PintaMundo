package es.pintamundo.logica

/** Lo que hace el dedo sobre el dibujo. */
enum class Herramienta(val nombre: String, val icono: String, val esPincel: Boolean) {
    CUBO("Rellenar zona", "🪣", false),
    ROTULADOR("Rotulador", "🖊️", true),
    LAPIZ("Lápiz", "✏️", true),
    CERAS("Ceras", "🖍️", true),
    ACUARELA("Acuarela", "🖌️", true),
    SPRAY("Spray", "💨", true),
    PURPURINA("Purpurina", "✨", true),
    ARCOIRIS("Arcoíris", "🌈", true),
    FOSFORITO("Fosforito", "🔆", true),
    GOMA("Goma", "🧽", true),
    SELLO("Sellos", "⭐", false),
    PEGATINA("Pegatinas", "🐞", false),
    CUENTAGOTAS("Cuentagotas", "💧", false),
}

/** Formas de los sellos (se rellenan del color elegido). */
enum class FormaSello(val nombre: String) { ESTRELLA("estrella"), CORAZON("corazón"), CIRCULO("círculo"), FLOR("flor"), NUBE("nube"), LUNA("luna"), GOTA("gota"), ROMBO("rombo") }

/** Pegatinas: dibujos de colores ya hechos (emojis del sistema). */
val PEGATINAS = listOf("🐶", "🐱", "🦋", "🌈", "⭐", "🍎", "🚗", "🌸", "🐞", "🦄", "⚽", "🎈", "🍓", "🐠", "🌟", "❤️")

/**
 * Un trazo hecho con el dedo. [puntos] son pares x, y en píxeles del lienzo de trabajo (0..Lienzo.LADO); [grosor]
 * también. [espejo]: 1 (sin espejo), 2, 4 u 8 copias simétricas respecto al centro. [limite]: área cerrada a la que
 * se recorta el trazo («no salirse») o −1. [semilla]: para que el spray y la purpurina salgan igual al repetirlos.
 * [figura]: forma del sello o número de pegatina.
 */
class Trazo(
    val herramienta: Herramienta,
    val color: Int,
    val grosor: Float,
    val espejo: Int,
    val limite: Int,
    val semilla: Int,
    val figura: Int,
    val puntos: FloatArray,
) {
    val numPuntos: Int get() = puntos.size / 2

    fun conPunto(x: Float, y: Float): Trazo = Trazo(herramienta, color, grosor, espejo, limite, semilla, figura, puntos + floatArrayOf(x, y))
}

/** Copias simétricas de un punto respecto al centro de un lienzo de [lado] (espejo de 2, 4 u 8). */
object Simetria {
    fun copias(x: Float, y: Float, n: Int, lado: Float): List<Pair<Float, Float>> {
        val ix = lado - x
        val iy = lado - y
        return when (n) {
            2 -> listOf(x to y, ix to y)
            4 -> listOf(x to y, ix to y, x to iy, ix to iy)
            8 -> listOf(x to y, ix to y, x to iy, ix to iy, y to x, iy to x, y to ix, iy to ix)
            else -> listOf(x to y)
        }
    }

    /** Las [n] versiones simétricas de una lista de puntos (pares x, y). */
    fun trazos(puntos: FloatArray, n: Int, lado: Float): List<FloatArray> {
        if (n <= 1) return listOf(puntos)
        val salida = List(n) { FloatArray(puntos.size) }
        for (k in 0 until puntos.size / 2) {
            val c = copias(puntos[2 * k], puntos[2 * k + 1], n, lado)
            for (j in 0 until n) {
                salida[j][2 * k] = c[j].first
                salida[j][2 * k + 1] = c[j].second
            }
        }
        return salida
    }
}
