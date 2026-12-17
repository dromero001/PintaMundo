package es.pintamundo.logica

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Líneas de un dibujo importado: máscara cuadrada de [lado]×[lado] píxeles (`true` = línea). */
class Mascara(val lado: Int, val pixeles: BooleanArray) {
    init {
        require(pixeles.size == lado * lado)
    }

    /** La misma máscara a otro tamaño (vecino más próximo). */
    fun aLado(nuevo: Int): BooleanArray {
        if (nuevo == lado) return pixeles.copyOf()
        val salida = BooleanArray(nuevo * nuevo)
        for (y in 0 until nuevo) {
            val sy = (y * lado / nuevo).coerceIn(0, lado - 1)
            for (x in 0 until nuevo) salida[y * nuevo + x] = pixeles[sy * lado + (x * lado / nuevo).coerceIn(0, lado - 1)]
        }
        return salida
    }
}

/**
 * Un dibujo para colorear. Los de la biblioteca son vectoriales: contorno en unidades de una caja cuadrada de [caja]
 * de lado (24 en los iconos, 100 en las escenas), con líneas de [grosor] unidades. Los importados traen sus líneas ya
 * rasterizadas en [mascara].
 */
class Dibujo(
    val id: String,
    val nombre: String,
    val categoria: String,
    val fuente: String,
    val caja: Float,
    val lineas: List<List<Punto>>,
    val grosor: Float = GROSOR_ICONOS,
    val margen: Float = if (caja <= 24f) 1.5f else 1f,
    val mascara: Mascara? = null,
) {
    val importado: Boolean get() = mascara != null

    companion object {
        /** Grosor de línea de los iconos en unidades de su caja de 24 (los originales usan 2: aquí son para colorear). */
        const val GROSOR_ICONOS = 0.9f

        fun desdeTrazados(id: String, nombre: String, categoria: String, fuente: String, caja: Float, trazos: List<String>) =
            Dibujo(id, nombre, categoria, fuente, caja, trazos.flatMap { RutaSvg.aLineas(it) })

        /** Un dibujo importado (sus líneas, una máscara cuadrada). */
        fun importado(id: String, nombre: String, mascara: Mascara) =
            Dibujo(id, nombre, CATEGORIA_IMPORTADOS, "Importado", 1f, emptyList(), 0f, 0f, mascara)

        const val CATEGORIA_IMPORTADOS = "Importados"
    }
}

/**
 * Cómo se coloca un dibujo en un lienzo cuadrado de [lado] píxeles: con su margen alrededor y su grosor de línea.
 */
class Encaje(val lado: Int, dibujo: Dibujo) {
    val escala: Float = lado / (dibujo.caja + 2 * dibujo.margen)
    val desplazamiento: Float = dibujo.margen * escala

    /** Grosor de la línea del dibujo en píxeles del lienzo. */
    val grosor: Float = dibujo.grosor * escala

    fun x(p: Punto) = desplazamiento + p.x * escala
    fun y(p: Punto) = desplazamiento + p.y * escala
}

/** Convierte el contorno en una máscara de píxeles: `true` donde hay línea. */
object Rasterizar {

    fun mascara(dibujo: Dibujo, lado: Int): BooleanArray {
        dibujo.mascara?.let { return it.aLado(lado) }
        val encaje = Encaje(lado, dibujo)
        val m = BooleanArray(lado * lado)
        val r = encaje.grosor / 2
        for (linea in dibujo.lineas) {
            for (i in 0 until linea.size - 1) {
                capsula(m, lado, encaje.x(linea[i]), encaje.y(linea[i]), encaje.x(linea[i + 1]), encaje.y(linea[i + 1]), r)
            }
        }
        return m
    }

    /** Marca los píxeles cuyo centro está a menos de [r] del segmento (x0,y0)-(x1,y1): un trazo de punta redonda. */
    fun capsula(m: BooleanArray, lado: Int, x0: Float, y0: Float, x1: Float, y1: Float, r: Float) {
        val minX = max(0, floor(min(x0, x1) - r).toInt())
        val maxX = min(lado - 1, ceil(max(x0, x1) + r).toInt())
        val minY = max(0, floor(min(y0, y1) - r).toInt())
        val maxY = min(lado - 1, ceil(max(y0, y1) + r).toInt())
        val dx = x1 - x0
        val dy = y1 - y0
        val l2 = dx * dx + dy * dy
        val r2 = r * r
        for (py in minY..maxY) {
            val cy = py + 0.5f
            for (px in minX..maxX) {
                val cx = px + 0.5f
                var t = if (l2 == 0f) 0f else ((cx - x0) * dx + (cy - y0) * dy) / l2
                t = t.coerceIn(0f, 1f)
                val ex = x0 + t * dx - cx
                val ey = y0 + t * dy - cy
                if (ex * ex + ey * ey <= r2) m[py * lado + px] = true
            }
        }
    }
}
