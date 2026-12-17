package es.pintamundo.logica

import kotlin.random.Random

/**
 * Las zonas pintables de un dibujo en un lienzo cuadrado de [lado]×[lado] píxeles.
 *
 * - [etiquetas]: por píxel, el número de zona (0..[numZonas]-1), [LINEA] o [HUECO] (trocito encerrado entre líneas,
 *   demasiado pequeño para pintarlo con el dedo: se pinta del color de la línea).
 * - [natural]: para cada zona, el área cerrada del dibujo de la que sale (las grandes se dividen en varias zonas).
 * - [separacion]: píxeles del borde entre zonas de la misma área (líneas finas que se dibujan en gris).
 */
class MapaZonas(
    val lado: Int,
    val etiquetas: IntArray,
    val numZonas: Int,
    val natural: IntArray,
    val numNaturales: Int,
    val separacion: BooleanArray,
    private val inicio: IntArray,
    private val pixeles: IntArray,
) {
    /** Número de píxeles de la zona [z]. */
    fun area(z: Int) = inicio[z + 1] - inicio[z]

    /** Llama a [f] con el índice (y·lado + x) de cada píxel de la zona [z]. */
    inline fun paraCadaPixel(z: Int, f: (Int) -> Unit) {
        for (k in desde(z) until hasta(z)) f(pixel(k))
    }

    fun desde(z: Int) = inicio[z]
    fun hasta(z: Int) = inicio[z + 1]
    fun pixel(k: Int) = pixeles[k]

    /**
     * La zona que hay en (x, y); si se ha tocado una línea, la zona más cercana a menos de [radio] píxeles
     * (los dedos de los niños no son precisos). −1 si no hay ninguna.
     */
    fun zonaEn(x: Int, y: Int, radio: Int): Int {
        if (x in 0 until lado && y in 0 until lado) {
            val e = etiquetas[y * lado + x]
            if (e >= 0) return e
        }
        var mejor = -1
        var mejorD = Int.MAX_VALUE
        for (py in maxOf(0, y - radio)..minOf(lado - 1, y + radio)) {
            for (px in maxOf(0, x - radio)..minOf(lado - 1, x + radio)) {
                val e = etiquetas[py * lado + px]
                if (e < 0) continue
                val d = (px - x) * (px - x) + (py - y) * (py - y)
                if (d < mejorD && d <= radio * radio) {
                    mejorD = d; mejor = e
                }
            }
        }
        return mejor
    }

    companion object {
        const val LINEA = -1
        const val HUECO = -2
    }
}

object Zonas {

    /**
     * Calcula las zonas: primero las áreas cerradas del dibujo; después, si [ladoCelda] no es nulo, divide al azar las
     * áreas grandes en celdas de unos [ladoCelda] píxeles de lado (Voronoi recortado a la forma, con [semilla] para que
     * salgan siempre las mismas).
     */
    fun calcular(linea: BooleanArray, lado: Int, ladoCelda: Int?, semilla: Long): MapaZonas {
        val n = lado * lado
        require(linea.size == n)
        val etiqueta = IntArray(n) { if (linea[it]) MapaZonas.LINEA else SIN }

        // 1. Áreas cerradas del dibujo (vecinos en cruz).
        val areas = piezas(n, lado, { etiqueta[it] == SIN }, { a, b -> true }) { i, id -> etiqueta[i] = id }

        // Los trocitos diminutos entre líneas son «huecos».
        val minimoNatural = maxOf(4, n / 2500)
        val renumero = IntArray(areas.size)
        var numNaturales = 0
        for (a in areas.indices) renumero[a] = if (areas[a] < minimoNatural) MapaZonas.HUECO else numNaturales++
        for (i in 0 until n) if (etiqueta[i] >= 0) etiqueta[i] = renumero[etiqueta[i]]
        val naturalPorPixel = etiqueta.copyOf()

        // 2. Dividir las áreas grandes en celdas (cada celda, una etiqueta nueva).
        var numEtiquetas = numNaturales
        if (ladoCelda != null && ladoCelda > 0) {
            val (inicioN, pixN) = indice(etiqueta, numNaturales)
            val celda2 = ladoCelda.toDouble() * ladoCelda
            for (z in 0 until numNaturales) {
                val area = inicioN[z + 1] - inicioN[z]
                val partes = Math.round(area / celda2).toInt()
                if (area < 1.5 * celda2 || partes < 2) continue
                val pix = pixN.copyOfRange(inicioN[z], inicioN[z + 1])
                val celdas = voronoi(pix, lado, partes, ladoCelda, Random(semilla * 31 + z))
                val ids = IntArray(partes) { if (it == 0) z else numEtiquetas++ }
                for (k in pix.indices) etiqueta[pix[k]] = ids[celdas[k]]
            }
        }

        // 3. Cada zona, una sola pieza y no demasiado pequeña.
        val minimoCelda = if (ladoCelda != null) (0.3 * ladoCelda * ladoCelda).toInt() else 0
        val numZonas = reparar(etiqueta, lado, numEtiquetas, minimoCelda)
        val natural = IntArray(numZonas)
        for (i in 0 until n) if (etiqueta[i] >= 0) natural[etiqueta[i]] = naturalPorPixel[i]

        // 4. Bordes finos entre zonas de la misma área (2 píxeles: uno a cada lado).
        val separacion = BooleanArray(n)
        for (i in 0 until n) {
            val e = etiqueta[i]
            if (e < 0) continue
            if (i % lado < lado - 1) {
                val d = etiqueta[i + 1]
                if (d >= 0 && d != e) { separacion[i] = true; separacion[i + 1] = true }
            }
            if (i < n - lado) {
                val d = etiqueta[i + lado]
                if (d >= 0 && d != e) { separacion[i] = true; separacion[i + lado] = true }
            }
        }

        val (inicio, pixeles) = indice(etiqueta, numZonas)
        return MapaZonas(lado, etiqueta, numZonas, natural, numNaturales, separacion, inicio, pixeles)
    }

    private const val SIN = Int.MIN_VALUE
    private const val LLOYD = 4

    /**
     * Piezas conexas (vecinos en cruz) de los píxeles que cumplen [incluir]; dos vecinos van en la misma pieza si
     * [juntos] lo permite. Llama a [marcar] con cada píxel y su pieza y devuelve el tamaño de cada pieza.
     */
    private inline fun piezas(
        n: Int, lado: Int, incluir: (Int) -> Boolean, juntos: (Int, Int) -> Boolean, marcar: (Int, Int) -> Unit,
    ): List<Int> {
        val pieza = IntArray(n) { -1 }
        val cola = IntArray(n)
        val tamanos = ArrayList<Int>()
        for (i in 0 until n) {
            if (pieza[i] >= 0 || !incluir(i)) continue
            val id = tamanos.size
            var cab = 0
            var fin = 0
            cola[fin++] = i
            pieza[i] = id
            while (cab < fin) {
                val p = cola[cab++]
                val x = p % lado
                for (k in 0..3) {
                    val v = when (k) {
                        0 -> if (x > 0) p - 1 else -1
                        1 -> if (x < lado - 1) p + 1 else -1
                        2 -> if (p >= lado) p - lado else -1
                        else -> if (p < n - lado) p + lado else -1
                    }
                    if (v >= 0 && pieza[v] < 0 && incluir(v) && juntos(p, v)) { pieza[v] = id; cola[fin++] = v }
                }
            }
            for (k in 0 until fin) marcar(cola[k], id)
            tamanos += fin
        }
        return tamanos
    }

    /** Ordena los píxeles por zona (ordenación por recuento): los de la zona z van de inicio[z] a inicio[z+1]. */
    private fun indice(etiqueta: IntArray, numZonas: Int): Pair<IntArray, IntArray> {
        val inicio = IntArray(numZonas + 1)
        for (e in etiqueta) if (e >= 0) inicio[e + 1]++
        for (z in 0 until numZonas) inicio[z + 1] += inicio[z]
        val pos = inicio.copyOf()
        val pixeles = IntArray(inicio[numZonas])
        for (i in etiqueta.indices) {
            val e = etiqueta[i]
            if (e >= 0) pixeles[pos[e]++] = i
        }
        return inicio to pixeles
    }

    /**
     * Reparte los píxeles [pix] de un área en [partes] celdas de Voronoi con semillas al azar relajadas (Lloyd), para
     * que las celdas salgan de tamaño parecido. Devuelve, para cada píxel, su celda.
     */
    private fun voronoi(pix: IntArray, lado: Int, partes: Int, ladoCelda: Int, rnd: Random): IntArray {
        val sx = FloatArray(partes)
        val sy = FloatArray(partes)
        for (s in 0 until partes) {
            val p = pix[rnd.nextInt(pix.size)]
            sx[s] = p % lado + rnd.nextFloat()
            sy[s] = (p / lado).toFloat() + rnd.nextFloat()
        }
        val celda = IntArray(pix.size)
        val cubo = maxOf(8, ladoCelda)
        val ancho = (lado + cubo - 1) / cubo
        for (vuelta in 0..LLOYD) {
            asignar(pix, lado, sx, sy, cubo, ancho, celda)
            if (vuelta == LLOYD) break
            val sumX = DoubleArray(partes)
            val sumY = DoubleArray(partes)
            val cuenta = IntArray(partes)
            for (k in pix.indices) {
                val c = celda[k]
                sumX[c] += pix[k] % lado + 0.5; sumY[c] += pix[k] / lado + 0.5; cuenta[c]++
            }
            for (s in 0 until partes) {
                if (cuenta[s] == 0) {
                    val p = pix[rnd.nextInt(pix.size)]
                    sx[s] = p % lado + 0.5f; sy[s] = p / lado + 0.5f
                } else {
                    sx[s] = (sumX[s] / cuenta[s]).toFloat(); sy[s] = (sumY[s] / cuenta[s]).toFloat()
                }
            }
        }
        return celda
    }

    /** Semilla más cercana a cada píxel, buscando en los cubos de una rejilla por anillos crecientes. */
    private fun asignar(pix: IntArray, lado: Int, sx: FloatArray, sy: FloatArray, cubo: Int, ancho: Int, celda: IntArray) {
        fun cuboDe(x: Float, y: Float): Int =
            (y / cubo).toInt().coerceIn(0, ancho - 1) * ancho + (x / cubo).toInt().coerceIn(0, ancho - 1)
        val inicio = IntArray(ancho * ancho + 1)
        for (s in sx.indices) inicio[cuboDe(sx[s], sy[s]) + 1]++
        for (b in 0 until ancho * ancho) inicio[b + 1] += inicio[b]
        val pos = inicio.copyOf()
        val enCubo = IntArray(sx.size)
        for (s in sx.indices) enCubo[pos[cuboDe(sx[s], sy[s])]++] = s
        for (k in pix.indices) {
            val x = pix[k] % lado + 0.5f
            val y = pix[k] / lado + 0.5f
            val bx = (x / cubo).toInt().coerceIn(0, ancho - 1)
            val by = (y / cubo).toInt().coerceIn(0, ancho - 1)
            var mejor = -1
            var mejorD = Float.MAX_VALUE
            var anillo = 0
            while (anillo <= ancho) {
                for (cy in by - anillo..by + anillo) {
                    if (cy !in 0 until ancho) continue
                    val filaCompleta = cy == by - anillo || cy == by + anillo
                    var cx = bx - anillo
                    while (cx <= bx + anillo) {
                        if (cx in 0 until ancho) {
                            val b = cy * ancho + cx
                            for (j in inicio[b] until inicio[b + 1]) {
                                val s = enCubo[j]
                                val dx = sx[s] - x
                                val dy = sy[s] - y
                                val d = dx * dx + dy * dy
                                if (d < mejorD) { mejorD = d; mejor = s }
                            }
                        }
                        cx += if (filaCompleta || anillo == 0) 1 else 2 * anillo
                    }
                }
                // Cualquier semilla de un anillo más lejano está al menos a anillo·cubo de distancia.
                val limite = anillo.toFloat() * cubo
                if (mejor >= 0 && mejorD <= limite * limite) break
                anillo++
            }
            celda[k] = mejor
        }
    }

    /**
     * Cada zona debe ser una sola pieza y no demasiado pequeña: las piezas que no son la mayor de su etiqueta (trozos
     * sueltos de una celda de Voronoi en un área cóncava) y, en las áreas divididas, las celdas por debajo de
     * [minimoCelda] se unen a la pieza vecina con la que comparten más borde. Reescribe [etiqueta] con las zonas
     * finales (0..n-1) y devuelve cuántas hay.
     */
    private fun reparar(etiqueta: IntArray, lado: Int, numEtiquetas: Int, minimoCelda: Int): Int {
        val n = etiqueta.size
        val pieza = IntArray(n) { -1 }
        val piezaEtiqueta = ArrayList<Int>()
        val area = piezas(n, lado, { etiqueta[it] >= 0 }, { a, b -> etiqueta[a] == etiqueta[b] }) { i, id ->
            pieza[i] = id
            if (id == piezaEtiqueta.size) piezaEtiqueta += etiqueta[i]
        }
        val numPiezas = area.size

        // Contactos entre piezas vecinas: dos píxeles vecinos que no son línea son siempre de la misma área natural,
        // así que solo se tocan piezas de un área que se ha dividido.
        val vecinas = Array(numPiezas) { HashMap<Int, Int>() }
        for (i in 0 until n) {
            val a = pieza[i]
            if (a < 0) continue
            if (i % lado < lado - 1) {
                val b = pieza[i + 1]
                if (b >= 0 && b != a) { vecinas[a].merge(b, 1, Int::plus); vecinas[b].merge(a, 1, Int::plus) }
            }
            if (i < n - lado) {
                val b = pieza[i + lado]
                if (b >= 0 && b != a) { vecinas[a].merge(b, 1, Int::plus); vecinas[b].merge(a, 1, Int::plus) }
            }
        }

        val padre = IntArray(numPiezas) { it }
        fun raiz(a: Int): Int {
            var r = a
            while (padre[r] != r) r = padre[r]
            var b = a
            while (padre[b] != r) { val s = padre[b]; padre[b] = r; b = s }
            return r
        }
        // Une el grupo de [p] con el grupo vecino con más borde compartido; false si no tiene vecinos.
        val miembros = Array(numPiezas) { mutableListOf(it) }
        val areaGrupo = area.toIntArray()
        fun unirConVecina(p: Int): Boolean {
            val g = raiz(p)
            val suma = HashMap<Int, Int>()
            for (m in miembros[g]) for ((b, v) in vecinas[m]) {
                val rb = raiz(b)
                if (rb != g) suma.merge(rb, v, Int::plus)
            }
            val destino = suma.maxByOrNull { it.value }?.key ?: return false
            padre[g] = destino
            miembros[destino].addAll(miembros[g]); miembros[g].clear()
            areaGrupo[destino] += areaGrupo[g]
            return true
        }

        // Trozos sueltos: todas las piezas menos la mayor de cada etiqueta.
        val mayor = IntArray(numEtiquetas) { -1 }
        for (p in 0 until numPiezas) {
            val e = piezaEtiqueta[p]
            if (mayor[e] < 0 || area[p] > area[mayor[e]]) mayor[e] = p
        }
        for (p in (0 until numPiezas).sortedBy { area[it] }) {
            if (mayor[piezaEtiqueta[p]] != p) unirConVecina(p)
        }

        // Celdas pequeñas en áreas divididas (las que tienen vecinas), de la menor a la mayor.
        if (minimoCelda > 0) {
            var cambiado = true
            while (cambiado) {
                cambiado = false
                val pequenas = (0 until numPiezas)
                    .filter { raiz(it) == it && areaGrupo[it] < minimoCelda && miembros[it].any { m -> vecinas[m].isNotEmpty() } }
                    .sortedBy { areaGrupo[it] }
                for (g in pequenas) {
                    if (raiz(g) == g && areaGrupo[g] < minimoCelda && unirConVecina(g)) cambiado = true
                }
            }
        }

        // Zonas finales, numeradas por orden de aparición.
        val zonaDeGrupo = IntArray(numPiezas) { -1 }
        var numZonas = 0
        for (i in 0 until n) {
            val p = pieza[i]
            if (p < 0) continue
            val g = raiz(p)
            if (zonaDeGrupo[g] < 0) zonaDeGrupo[g] = numZonas++
            etiqueta[i] = zonaDeGrupo[g]
        }
        return numZonas
    }
}
