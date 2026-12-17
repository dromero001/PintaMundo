package es.pintamundo.logica

import kotlin.random.Random

/**
 * Pintar por números: cada zona lleva el número de un color ([colorDeZona], índice en [colores]) escrito en su punto
 * más alejado del borde ([centro], índice de píxel) con un tamaño según su hueco ([radio], en píxeles).
 */
class PorNumeros(
    val colores: List<ColorConNombre>,
    val colorDeZona: IntArray,
    val centro: IntArray,
    val radio: FloatArray,
) {
    /** ¿Es [argb] el color que toca en [zona]? */
    fun acierta(zona: Int, argb: Int) = zona in colorDeZona.indices && colores[colorDeZona[zona]].argb == argb

    companion object {
        /**
         * Elige [cuantos] colores de [paleta] y reparte: cada área cerrada del dibujo lleva un color y, si está dividida,
         * sus celdas alternan entre ese color y otro (como una vidriera). Siempre igual para la misma [semilla].
         */
        fun calcular(zonas: MapaZonas, paleta: List<ColorConNombre>, cuantos: Int, semilla: Long): PorNumeros {
            val rnd = Random(semilla)
            // Colores variados: se baraja la paleta sin el blanco ni el negro (el negro taparía las líneas).
            val candidatos = paleta.filter { it.nombre != "blanco" && it.nombre != "negro" }.shuffled(rnd)
            val elegidos = candidatos.take(cuantos.coerceIn(2, candidatos.size))
            val n = elegidos.size
            val base = IntArray(zonas.numNaturales) { rnd.nextInt(n) }
            val segundo = IntArray(zonas.numNaturales) { (base[it] + 1 + rnd.nextInt(n - 1)) % n }
            val colorDeZona = IntArray(zonas.numZonas) { z ->
                val a = zonas.natural[z]
                if (rnd.nextInt(3) == 0) segundo[a] else base[a]
            }
            // Se reordenan los colores por número de uso, para que el 1 sea el más usado.
            val usos = IntArray(n)
            for (c in colorDeZona) usos[c]++
            val orden = (0 until n).filter { usos[it] > 0 }.sortedByDescending { usos[it] }
            val nuevo = IntArray(n) { -1 }
            orden.forEachIndexed { i, c -> nuevo[c] = i }
            for (z in colorDeZona.indices) colorDeZona[z] = nuevo[colorDeZona[z]]
            val (centro, radio) = centros(zonas)
            return PorNumeros(orden.map { elegidos[it] }, colorDeZona, centro, radio)
        }

        /**
         * Para cada zona, el píxel más alejado de su borde y esa distancia (transformada de distancia por chaflán 3-4,
         * dos pasadas sobre todo el lienzo).
         */
        fun centros(zonas: MapaZonas): Pair<IntArray, FloatArray> {
            val lado = zonas.lado
            val e = zonas.etiquetas
            val n = lado * lado
            val inf = Int.MAX_VALUE / 2
            val d = IntArray(n) { i ->
                val z = e[i]
                if (z < 0) 0
                else {
                    val x = i % lado
                    val y = i / lado
                    val borde = x == 0 || y == 0 || x == lado - 1 || y == lado - 1 ||
                        e[i - 1] != z || e[i + 1] != z || e[i - lado] != z || e[i + lado] != z
                    if (borde) 3 else inf
                }
            }
            for (y in 0 until lado) for (x in 0 until lado) {
                val i = y * lado + x
                if (d[i] == 0) continue
                var v = d[i]
                if (x > 0) v = minOf(v, d[i - 1] + 3)
                if (y > 0) {
                    v = minOf(v, d[i - lado] + 3)
                    if (x > 0) v = minOf(v, d[i - lado - 1] + 4)
                    if (x < lado - 1) v = minOf(v, d[i - lado + 1] + 4)
                }
                d[i] = v
            }
            for (y in lado - 1 downTo 0) for (x in lado - 1 downTo 0) {
                val i = y * lado + x
                if (d[i] == 0) continue
                var v = d[i]
                if (x < lado - 1) v = minOf(v, d[i + 1] + 3)
                if (y < lado - 1) {
                    v = minOf(v, d[i + lado] + 3)
                    if (x < lado - 1) v = minOf(v, d[i + lado + 1] + 4)
                    if (x > 0) v = minOf(v, d[i + lado - 1] + 4)
                }
                d[i] = v
            }
            val centro = IntArray(zonas.numZonas)
            val mejor = IntArray(zonas.numZonas) { -1 }
            for (i in 0 until n) {
                val z = e[i]
                if (z >= 0 && d[i] > mejor[z]) { mejor[z] = d[i]; centro[z] = i }
            }
            return centro to FloatArray(zonas.numZonas) { mejor[it] / 3f }
        }
    }
}
