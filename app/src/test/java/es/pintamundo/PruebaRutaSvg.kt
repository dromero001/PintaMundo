package es.pintamundo

import es.pintamundo.logica.Punto
import es.pintamundo.logica.RutaSvg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class PruebaRutaSvg {

    private fun cerca(esperado: Punto, real: Punto, tol: Float = 0.01f) {
        assertTrue("$real no está cerca de $esperado", hypot(esperado.x - real.x, esperado.y - real.y) <= tol)
    }

    @Test
    fun lineasAbsolutasYRelativas() {
        val l = RutaSvg.aLineas("M1 2L3 4l1 1H10v2h-1V0")
        assertEquals(1, l.size)
        assertEquals(
            listOf(Punto(1f, 2f), Punto(3f, 4f), Punto(4f, 5f), Punto(10f, 5f), Punto(10f, 7f), Punto(9f, 7f), Punto(9f, 0f)),
            l[0],
        )
    }

    @Test
    fun coordenadasTrasMSonLineas() {
        val l = RutaSvg.aLineas("M0 0 5 0 5 5m1 1 2 0")
        assertEquals(2, l.size)
        assertEquals(Punto(5f, 5f), l[0].last())
        assertEquals(listOf(Punto(6f, 6f), Punto(8f, 6f)), l[1])
    }

    @Test
    fun numerosPegadosYBanderasDeArco() {
        // «.5.5» son dos números; «-1-2» también; las banderas del arco pueden ir juntas («01»).
        val l = RutaSvg.aLineas("M.5.5l-1-2a1 1 0 01 2 0")
        cerca(Punto(0.5f, 0.5f), l[0][0])
        cerca(Punto(-0.5f, -1.5f), l[0][1])
        cerca(Punto(1.5f, -1.5f), l[0].last())
    }

    @Test
    fun cerrarVuelveAlInicio() {
        val l = RutaSvg.aLineas("M0 0h4v4z")
        assertEquals(Punto(0f, 0f), l[0].last())
    }

    @Test
    fun circuloConDosArcos() {
        // Así convierte la herramienta los <circle>: dos medias vueltas.
        val l = RutaSvg.aLineas("M2 5A3 3 0 1 0 8 5A3 3 0 1 0 2 5Z")
        assertEquals(1, l.size)
        for (p in l[0]) assertEquals(3f, hypot(p.x - 5f, p.y - 5f), 0.01f)
        assertTrue("debe tener bastantes puntos", l[0].size > 20)
    }

    @Test
    fun curvasPasanPorSusExtremos() {
        val c = RutaSvg.aLineas("M0 0C0 5 10 5 10 0S20 -5 20 0")[0]
        cerca(Punto(10f, 0f), c.first { it.x == 10f })
        cerca(Punto(20f, 0f), c.last())
        val q = RutaSvg.aLineas("M0 0Q5 10 10 0T20 0")[0]
        cerca(Punto(20f, 0f), q.last())
        // El punto medio de la primera cuadrática está a media altura del control.
        assertTrue(q.any { kotlin.math.abs(it.x - 5f) < 0.3f && kotlin.math.abs(it.y - 5f) < 0.3f })
    }

    @Test
    fun puntoSueltoEsUnTrazoMinimo() {
        // Los ojos de los iconos: «M9 11v.01».
        val l = RutaSvg.aLineas("M9 11v.01")
        assertEquals(1, l.size)
        assertEquals(2, l[0].size)
    }
}
