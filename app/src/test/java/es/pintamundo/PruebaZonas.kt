package es.pintamundo

import es.pintamundo.logica.MapaZonas
import es.pintamundo.logica.Rasterizar
import es.pintamundo.logica.Zonas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PruebaZonas {

    /** Lienzo de 200×200 con un marco y una línea vertical en medio: 3 áreas (fuera, izquierda, derecha). */
    private fun marcoPartido(lado: Int = 200): BooleanArray {
        val m = BooleanArray(lado * lado)
        val r = 3f
        Rasterizar.capsula(m, lado, 40f, 40f, 160f, 40f, r)
        Rasterizar.capsula(m, lado, 160f, 40f, 160f, 160f, r)
        Rasterizar.capsula(m, lado, 160f, 160f, 40f, 160f, r)
        Rasterizar.capsula(m, lado, 40f, 160f, 40f, 40f, r)
        Rasterizar.capsula(m, lado, 100f, 40f, 100f, 160f, r)
        return m
    }

    @Test
    fun areasCerradas() {
        val z = Zonas.calcular(marcoPartido(), 200, null, 1)
        assertEquals(3, z.numNaturales)
        assertEquals(3, z.numZonas)
        val izquierda = z.etiquetas[100 * 200 + 70]
        val derecha = z.etiquetas[100 * 200 + 130]
        val fuera = z.etiquetas[5 * 200 + 5]
        assertEquals(3, setOf(izquierda, derecha, fuera).size)
        assertEquals(MapaZonas.LINEA, z.etiquetas[100 * 200 + 100])
    }

    @Test
    fun trocitosDiminutosSonHuecos() {
        val lado = 200
        val m = BooleanArray(lado * lado)
        // Un anillo con un agujero interior de 2 px de radio (~12 px, menos del mínimo de 200²/2500 = 16).
        for (y in 0 until lado) for (x in 0 until lado) {
            val d = kotlin.math.hypot(x - 100.0 + 0.5, y - 100.0 + 0.5)
            if (d in 2.0..12.0) m[y * lado + x] = true
        }
        val z = Zonas.calcular(m, lado, null, 1)
        assertEquals(1, z.numNaturales)
        assertEquals(MapaZonas.HUECO, z.etiquetas[100 * lado + 100])
    }

    @Test
    fun dividirEsReproducibleYCubreTodo() {
        val linea = marcoPartido()
        val a = Zonas.calcular(linea, 200, 20, 42)
        val b = Zonas.calcular(linea, 200, 20, 42)
        assertTrue(a.etiquetas.contentEquals(b.etiquetas))
        assertTrue("debe dividir las áreas grandes: ${a.numZonas}", a.numZonas > 20)
        // Ningún píxel que no sea línea se queda sin zona.
        for (i in linea.indices) if (!linea[i]) assertTrue(a.etiquetas[i] >= 0 || a.etiquetas[i] == MapaZonas.HUECO)
        // Otra semilla da otra división.
        val c = Zonas.calcular(linea, 200, 20, 7)
        assertTrue(!a.etiquetas.contentEquals(c.etiquetas))
    }

    @Test
    fun cadaZonaEsUnaSolaPiezaYNoDiminuta() {
        val linea = marcoPartido()
        val z = Zonas.calcular(linea, 200, 20, 3)
        for (zona in 0 until z.numZonas) {
            assertEquals("zona $zona partida", 1, piezas(z, zona))
            assertTrue("zona $zona demasiado pequeña: ${z.area(zona)}", z.area(zona) >= 0.3 * 20 * 20)
        }
        // Las zonas de un área no se salen de ella.
        val izquierda = z.natural[z.etiquetas[100 * 200 + 70]]
        z.paraCadaPixel(z.etiquetas[100 * 200 + 70]) { assertTrue(it % 200 < 100) }
        assertTrue(izquierda >= 0)
    }

    @Test
    fun separacionSoloEntreZonasDeLaMismaArea() {
        val z = Zonas.calcular(marcoPartido(), 200, null, 1)
        assertTrue("sin dividir no hay separaciones", z.separacion.none { it })
        val d = Zonas.calcular(marcoPartido(), 200, 20, 1)
        assertTrue(d.separacion.any { it })
    }

    @Test
    fun tocarUnaLineaEligeLaZonaMasCercana() {
        val z = Zonas.calcular(marcoPartido(), 200, null, 1)
        val izquierda = z.etiquetas[100 * 200 + 70]
        // (97, 100) está sobre la línea central (x 97..103), más cerca de la izquierda.
        assertEquals(MapaZonas.LINEA, z.etiquetas[100 * 200 + 98])
        assertEquals(izquierda, z.zonaEn(96, 100, 10))
        assertEquals(-1, z.zonaEn(100, 100, 1))
    }

    private fun piezas(z: MapaZonas, zona: Int): Int {
        val lado = z.lado
        val visto = BooleanArray(lado * lado)
        var n = 0
        z.paraCadaPixel(zona) { inicio ->
            if (visto[inicio]) return@paraCadaPixel
            n++
            val pila = ArrayDeque<Int>()
            pila += inicio
            visto[inicio] = true
            while (pila.isNotEmpty()) {
                val p = pila.removeLast()
                val x = p % lado
                for (v in listOf(if (x > 0) p - 1 else -1, if (x < lado - 1) p + 1 else -1, p - lado, p + lado)) {
                    if (v in 0 until lado * lado && !visto[v] && z.etiquetas[v] == zona) { visto[v] = true; pila += v }
                }
            }
        }
        return n
    }
}
