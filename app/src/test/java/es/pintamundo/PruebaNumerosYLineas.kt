package es.pintamundo

import es.pintamundo.logica.ALineas
import es.pintamundo.logica.Colores
import es.pintamundo.logica.MapaZonas
import es.pintamundo.logica.PorNumeros
import es.pintamundo.logica.Rasterizar
import es.pintamundo.logica.Zonas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.hypot

class PruebaNumerosYLineas {

    private fun marco(lado: Int = 200): BooleanArray {
        val m = BooleanArray(lado * lado)
        val r = 3f
        Rasterizar.capsula(m, lado, 40f, 40f, 160f, 40f, r)
        Rasterizar.capsula(m, lado, 160f, 40f, 160f, 160f, r)
        Rasterizar.capsula(m, lado, 160f, 160f, 40f, 160f, r)
        Rasterizar.capsula(m, lado, 40f, 160f, 40f, 40f, r)
        return m
    }

    @Test
    fun cadaZonaTieneColorYNumeroDentro() {
        val z = Zonas.calcular(marco(), 200, 25, 4)
        val p = PorNumeros.calcular(z, Colores.PALETA_36, 6, 1)
        assertTrue(p.colores.size in 2..6)
        assertFalse(p.colores.any { it.nombre == "negro" || it.nombre == "blanco" })
        for (zona in 0 until z.numZonas) {
            assertTrue(p.colorDeZona[zona] in p.colores.indices)
            assertEquals("el número de la zona $zona cae dentro", zona, z.etiquetas[p.centro[zona]])
            assertTrue(p.radio[zona] >= 1f)
            assertTrue(p.acierta(zona, p.colores[p.colorDeZona[zona]].argb))
        }
        // El 1 es el color más usado.
        val usos = p.colores.indices.map { c -> p.colorDeZona.count { it == c } }
        assertEquals(usos.max(), usos[0])
        // Siempre igual con la misma semilla.
        assertTrue(p.colorDeZona.contentEquals(PorNumeros.calcular(z, Colores.PALETA_36, 6, 1).colorDeZona))
    }

    @Test
    fun centroDeUnCuadradoEstaEnMedio() {
        val z = Zonas.calcular(marco(), 200, null, 1)
        val (centro, radio) = PorNumeros.centros(z)
        val dentro = z.etiquetas[100 * 200 + 100]
        val c = centro[dentro]
        assertTrue(hypot((c % 200 - 100).toDouble(), (c / 200 - 100).toDouble()) < 12)
        assertTrue("radio ~ 57: ${radio[dentro]}", radio[dentro] in 50f..62f)
    }

    /** Imagen sintética: fondo blanco con un círculo negro de contorno (como una ficha para colorear). */
    private fun fichaCirculo(lado: Int): IntArray = IntArray(lado * lado) { i ->
        val d = hypot((i % lado - lado / 2).toDouble(), (i / lado - lado / 2).toDouble())
        if (d in lado * 0.30..lado * 0.32) 0xFF101010.toInt() else 0xFFF4F1EA.toInt()
    }

    @Test
    fun unDibujoEnBlancoYNegroSeQuedaConSusLineas() {
        val cuadro = ALineas.encajar(fichaCirculo(600), 600, 600)
        assertTrue(ALineas.pareceDibujo(cuadro))
        val m = ALineas.convertir(cuadro, ALineas.Tipo.DIBUJO, 0.5f)
        val z = Zonas.calcular(m, ALineas.LADO, null, 1)
        assertEquals("dentro y fuera del círculo", 2, z.numNaturales)
        guardar(m, "linea_dibujo.png")
    }

    @Test
    fun unaFotoEnColorSeConvierteEnZonasCerradas() {
        // Cuatro cuadrantes de colores con ruido, como una foto: deben salir 4 zonas separadas por líneas.
        val lado = 400
        val rnd = java.util.Random(3)
        val colores = intArrayOf(0xE53935, 0x43A047, 0x1E88E5, 0xFDD835)
        val img = IntArray(lado * lado) { i ->
            val c = colores[(if (i % lado < lado / 2) 0 else 1) + (if (i / lado < lado / 2) 0 else 2)]
            fun canal(v: Int) = (v + rnd.nextInt(31) - 15).coerceIn(0, 255)
            (0xFF shl 24) or (canal((c shr 16) and 0xFF) shl 16) or (canal((c shr 8) and 0xFF) shl 8) or canal(c and 0xFF)
        }
        val cuadro = ALineas.encajar(img, lado, lado)
        assertFalse(ALineas.pareceDibujo(cuadro))
        val m = ALineas.convertir(cuadro, ALineas.Tipo.FOTO, 0.3f)
        val z = Zonas.calcular(m, ALineas.LADO, null, 1)
        assertEquals(4, z.numNaturales)
        guardar(m, "linea_foto.png")
    }

    @Test
    fun encajarRespetaLaProporcionConFondoBlanco() {
        val img = IntArray(200 * 100) { 0xFF000000.toInt() }
        val c = ALineas.encajar(img, 200, 100, 100)
        assertEquals(0xFFFFFFFF.toInt(), c[0]) // franja blanca arriba
        assertEquals(0xFF000000.toInt(), c[50 * 100 + 50])
        assertEquals(MapaZonas.LINEA, -1)
    }

    /** Si hay una foto de verdad en build/foto_prueba.jpg (no se sube), se convierte para mirarla a ojo. */
    @Test
    fun fotoDeVerdadSiLaHay() {
        val f = File(System.getProperty("vistas")).parentFile.resolve("foto_prueba.jpg")
        if (!f.exists()) return
        val img = ImageIO.read(f)
        val px = img.getRGB(0, 0, img.width, img.height, null, 0, img.width)
        val cuadro = ALineas.encajar(px, img.width, img.height)
        for (d in listOf(0.2f, 0.6f)) {
            val m = ALineas.convertir(cuadro, ALineas.Tipo.FOTO, d)
            guardar(m, "foto_${(d * 10).toInt()}.png")
            assertTrue(Zonas.calcular(m, ALineas.LADO, null, 1).numNaturales >= 2)
        }
    }

    private fun guardar(m: BooleanArray, nombre: String) {
        val lado = ALineas.LADO
        val img = BufferedImage(lado, lado, BufferedImage.TYPE_INT_RGB)
        img.setRGB(0, 0, lado, lado, IntArray(lado * lado) { if (m[it]) 0x202020 else 0xFFFFFF }, 0, lado)
        ImageIO.write(img, "png", File(System.getProperty("vistas")).apply { mkdirs() }.resolve(nombre))
    }
}
