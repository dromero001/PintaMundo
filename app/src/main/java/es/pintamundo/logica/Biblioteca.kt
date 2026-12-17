package es.pintamundo.logica

import org.json.JSONObject

/**
 * Los dibujos incluidos en la app (assets/dibujos/biblioteca.json, generado con tools/importar_dibujos.py): iconos y
 * escenas. Una escena tiene trazados propios (marco y fondo) y «piezas»: iconos de la biblioteca colocados en (x, y)
 * con un tamaño t (lado de su caja de 24) y, si f = 1, volteados.
 */
class Biblioteca(val categorias: List<String>, val dibujos: List<Dibujo>) {
    private val porId = dibujos.associateBy { it.id }

    operator fun get(id: String): Dibujo? = porId[id]

    fun deCategoria(categoria: String) = dibujos.filter { it.categoria == categoria }

    companion object {
        /** Lado del lienzo con el que se cuentan las áreas cerradas de cada dibujo (su dificultad). */
        const val LADO_DIFICULTAD = 256

        fun leer(json: String): Biblioteca {
            val raiz = JSONObject(json)
            val cajaIconos = raiz.getDouble("caja").toFloat()
            val cats = raiz.getJSONArray("categorias").let { a -> List(a.length()) { a.getString(it) } }
            val lista = raiz.getJSONArray("dibujos")
            val iconos = HashMap<String, Dibujo>()
            val salida = ArrayList<Dibujo>(lista.length())
            for (i in 0 until lista.length()) {
                val d = lista.getJSONObject(i)
                val trazos = d.getJSONArray("trazos").let { a -> List(a.length()) { a.getString(it) } }
                val caja = d.optDouble("caja", cajaIconos.toDouble()).toFloat()
                val lineas = trazos.flatMap { RutaSvg.aLineas(it) }.toMutableList()
                d.optJSONArray("piezas")?.let { piezas ->
                    for (k in 0 until piezas.length()) {
                        val p = piezas.getJSONObject(k)
                        val icono = iconos[p.getString("d")] ?: continue
                        val x = p.getDouble("x").toFloat()
                        val y = p.getDouble("y").toFloat()
                        val e = p.getDouble("t").toFloat() / icono.caja
                        val volteo = p.optInt("f", 0) == 1
                        for (l in icono.lineas) {
                            lineas += l.map { q -> Punto(x + (if (volteo) icono.caja - q.x else q.x) * e, y + q.y * e) }
                        }
                    }
                }
                val dibujo = Dibujo(
                    d.getString("id"), d.getString("nombre"), d.getString("categoria"), d.getString("fuente"), caja,
                    lineas, d.optDouble("grosor", Dibujo.GROSOR_ICONOS.toDouble()).toFloat(),
                )
                if (!d.has("piezas")) iconos[dibujo.id] = dibujo
                salida += dibujo
            }
            return Biblioteca(cats, salida)
        }

        /** Áreas cerradas que se pueden pintar en el dibujo (sin dividir): cuanto más, más difícil. */
        fun areas(dibujo: Dibujo): Int =
            Zonas.calcular(Rasterizar.mascara(dibujo, LADO_DIFICULTAD), LADO_DIFICULTAD, null, 0).numNaturales
    }
}
