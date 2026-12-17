package es.pintamundo

import es.pintamundo.logica.Accion
import es.pintamundo.logica.Colores
import es.pintamundo.logica.Grupo
import es.pintamundo.logica.Herramienta
import es.pintamundo.logica.Historia
import es.pintamundo.logica.Simetria
import es.pintamundo.logica.TamanoZona
import es.pintamundo.logica.Trazo
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PruebaHistoriaYGrupos {

    private val rojo = Colores.ARCOIRIS[0].argb
    private val azul = Colores.ARCOIRIS[4].argb
    private fun trazo(vararg p: Float) = Trazo(Herramienta.ROTULADOR, rojo, 20f, 1, -1, 5, 0, p)

    @Test
    fun deshacerYRehacerRellenosYTrazos() {
        val h = Historia(5)
        assertTrue(h.pintar(1, rojo) != null)
        assertNull("mismo color no es un cambio", h.pintar(1, rojo))
        h.anadir(trazo(1f, 2f, 3f, 4f))
        h.pintar(1, azul)
        assertEquals(1, h.trazos.size)
        assertTrue(h.deshacer() is Accion.Relleno)
        assertEquals(rojo, h[1])
        assertTrue(h.deshacer() is Accion.Pincelada)
        assertEquals(0, h.trazos.size)
        assertTrue(h.rehacer() is Accion.Pincelada)
        assertEquals(1, h.trazos.size)
        // Hacer algo nuevo borra lo que se podía rehacer.
        h.pintar(2, rojo)
        assertFalse(h.puedeRehacer)
        assertEquals(2, h.pintadas)
        assertEquals(3, h.acciones.size)
    }

    @Test
    fun guardarYLeerEnBinario() {
        val h = Historia(10)
        h.pintar(0, rojo)
        h.anadir(Trazo(Herramienta.SPRAY, azul, 33f, 4, 2, 99, 1, floatArrayOf(10f, 20f, 30f, 40f)))
        h.pintar(9, azul)
        val l = Historia.desdeBytes(h.aBytes(), 10)!!
        assertEquals(3, l.acciones.size)
        assertEquals(rojo, l[0])
        assertEquals(azul, l[9])
        val t = l.trazos.single()
        assertEquals(Herramienta.SPRAY, t.herramienta)
        assertEquals(4, t.espejo)
        assertEquals(2, t.limite)
        assertEquals(99, t.semilla)
        assertArrayEquals(floatArrayOf(10f, 20f, 30f, 40f), t.puntos, 0f)
        // Con otro número de zonas (cambió el cálculo) no se aprovecha.
        assertNull(Historia.desdeBytes(h.aBytes(), 11))
        assertNull(Historia.desdeBytes(byteArrayOf(1, 2, 3), 10))
    }

    @Test
    fun coloresComoTexto() {
        val h = Historia(10)
        h.pintar(0, rojo)
        h.pintar(9, Colores.PALETA_36.last().argb)
        assertEquals("0:E53935,9:FFFFFF", h.coloresATexto())
        val l = Historia.desdeTexto("0:E53935,12:000000,basura", 10)
        assertEquals(rojo, l[0])
        assertEquals(1, l.pintadas)
    }

    @Test
    fun espejo() {
        assertEquals(listOf(10f to 20f), Simetria.copias(10f, 20f, 1, 100f))
        assertEquals(listOf(10f to 20f, 90f to 20f), Simetria.copias(10f, 20f, 2, 100f))
        assertEquals(4, Simetria.copias(10f, 20f, 4, 100f).toSet().size)
        assertEquals(8, Simetria.copias(10f, 20f, 8, 100f).toSet().size)
        val t = Simetria.trazos(floatArrayOf(10f, 20f, 30f, 40f), 2, 100f)
        assertArrayEquals(floatArrayOf(90f, 20f, 70f, 40f), t[1], 0f)
    }

    @Test
    fun paletas() {
        assertEquals(7, Colores.ARCOIRIS.size)
        assertEquals(36, Colores.PALETA_36.size)
        assertEquals(36, Colores.PALETA_36.map { it.nombre }.toSet().size)
        assertEquals(36, Colores.PALETA_36.map { it.argb }.toSet().size)
        assertEquals("azul cielo", Colores.nombreParecido(0xFF80D0F8.toInt()))
    }

    @Test
    fun gruposPorEdad() {
        assertEquals(Grupo.A, Grupo.deEdad(2))
        assertEquals(Grupo.A, Grupo.deEdad(4))
        assertEquals(Grupo.B, Grupo.deEdad(5))
        assertEquals(Grupo.B, Grupo.deEdad(7))
        assertEquals(Grupo.C, Grupo.deEdad(8))
        assertEquals(5, Grupo.C.tamanos.size)
        assertFalse(TamanoZona.MUY_PEQUENA in Grupo.A.tamanos)
        for (g in Grupo.entries) {
            assertTrue(g.tamanoInicial in g.tamanos)
            assertTrue("cada grupo rellena zonas", Herramienta.CUBO in g.herramientas)
            assertTrue("cada grupo tiene goma", Herramienta.GOMA in g.herramientas)
        }
        assertEquals(2, Grupo.A.gomas.size)
        assertEquals(3, Grupo.B.gomas.size)
        assertEquals(5, Grupo.C.gomas.size)
        assertFalse(Grupo.A.porNumeros)
        assertTrue(Grupo.C.importar && Grupo.C.espectro)
    }

    @Test
    fun ladoDeCeldaEnMilimetrosReales() {
        assertEquals(80, TamanoZona.MUY_PEQUENA.ladoCelda(1024, 1024f, 10f))
        assertEquals(160, TamanoZona.MUY_PEQUENA.ladoCelda(1024, 512f, 10f))
        assertNull(TamanoZona.MUY_GRANDE.ladoCelda(1024, 1024f, 10f))
    }
}
