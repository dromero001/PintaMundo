package es.pintamundo

import es.pintamundo.logica.Biblioteca
import es.pintamundo.logica.Colores
import es.pintamundo.logica.Dibujo
import es.pintamundo.logica.MapaZonas
import es.pintamundo.logica.Rasterizar
import es.pintamundo.logica.Zonas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random

/** Comprueba los dibujos incluidos y genera hojas de muestra en build/vistas para revisarlos a ojo. */
class PruebaBiblioteca {

    private val biblioteca: Biblioteca by lazy {
        Biblioteca.leer(File(System.getProperty("assets"), "dibujos/biblioteca.json").readText())
    }

    @Test
    fun todosLosDibujosSeLeenYTienenAreas() {
        assertEquals(1000, biblioteca.dibujos.size)
        assertEquals(biblioteca.dibujos.size, biblioteca.dibujos.map { it.id }.toSet().size)
        for (d in biblioteca.dibujos) {
            assertTrue("${d.id} sin líneas", d.lineas.isNotEmpty())
            assertTrue("${d.id} sin categoría válida", d.categoria in biblioteca.categorias)
            for (l in d.lineas) for (p in l) {
                assertTrue("${d.id} se sale de la caja: $p", p.x in -0.5f..d.caja + 0.5f && p.y in -0.5f..d.caja + 0.5f)
            }
        }
        for (c in biblioteca.categorias) assertTrue("categoría vacía: $c", biblioteca.deCategoria(c).isNotEmpty())
    }

    @Test
    fun hayDibujosParaLosMasPequenos() {
        val areas = biblioteca.dibujos.associate { it.id to Biblioteca.areas(it) }
        val faciles = areas.values.count { it <= es.pintamundo.logica.Grupo.A.maximoAreas!! }
        val vistas = File(System.getProperty("vistas")).apply { mkdirs() }
        File(vistas, "areas.txt").writeText(
            areas.entries.sortedBy { it.value }.joinToString("\n") { "${it.value}\t${it.key}" },
        )
        assertTrue("pocos dibujos sencillos: $faciles", faciles >= 40)
    }

    @Test
    fun zonasATamanoRealEnPocoTiempo() {
        // El lienzo de la app es de 1024; la celda más pequeña ronda los 50 px en una tablet de 10".
        val d = biblioteca["l-rabbit"]!!
        val linea = Rasterizar.mascara(d, 1024)
        Zonas.calcular(linea, 1024, 50, 1) // calentar la JVM
        val inicio = System.nanoTime()
        val z = Zonas.calcular(linea, 1024, 50, 2)
        val ms = (System.nanoTime() - inicio) / 1_000_000
        File(System.getProperty("vistas")).apply { mkdirs() }.resolve("tiempo.txt").writeText("$ms ms, ${z.numZonas} zonas\n")
        assertTrue("demasiado lento: $ms ms", ms < 2000)
    }

    @Test
    fun hojasDeMuestra() {
        val vistas = File(System.getProperty("vistas")).apply { mkdirs() }
        val lado = 256
        val dibujos = biblioteca.dibujos
        // Iconos y escenas por separado, solo líneas; y una muestra pintada con zonas pequeñas.
        val (escenas, iconos) = dibujos.partition { it.categoria == "Escenas" }
        hoja(iconos.take(380), lado, 20, File(vistas, "iconos1.png")) { d -> pintar(d, lado, null, false) }
        hoja(iconos.drop(380), lado, 20, File(vistas, "iconos2.png")) { d -> pintar(d, lado, null, false) }
        hoja(escenas.filterIndexed { i, _ -> i % 4 == 0 }, 384, 8, File(vistas, "escenas.png")) { d -> pintar(d, 384, null, false) }
        hoja(dibujos.filterIndexed { i, _ -> i % 40 == 0 }, 512, 6, File(vistas, "zonas.png")) { d ->
            pintar(d, 512, 40, true)
        }
    }

    private fun hoja(dibujos: List<Dibujo>, lado: Int, porFila: Int, salida: File, dibujar: (Dibujo) -> IntArray) {
        val filas = (dibujos.size + porFila - 1) / porFila
        val img = BufferedImage(porFila * lado, filas * lado, BufferedImage.TYPE_INT_RGB)
        dibujos.forEachIndexed { i, d ->
            img.setRGB((i % porFila) * lado, (i / porFila) * lado, lado, lado, dibujar(d), 0, lado)
        }
        ImageIO.write(img, "png", salida)
    }

    /** Reproduce lo que hace la app: zonas, colores al azar, separaciones, huecos y líneas. */
    private fun pintar(d: Dibujo, lado: Int, ladoCelda: Int?, colorear: Boolean): IntArray {
        val linea = Rasterizar.mascara(d, lado)
        val z = Zonas.calcular(linea, lado, ladoCelda, 1)
        val rnd = Random(d.id.hashCode())
        val color = IntArray(z.numZonas) { if (colorear && rnd.nextInt(3) > 0) Colores.PALETA_36[rnd.nextInt(36)].argb else Colores.PAPEL }
        return IntArray(lado * lado) { i ->
            val e = z.etiquetas[i]
            when {
                e == MapaZonas.LINEA || e == MapaZonas.HUECO -> Colores.LINEA
                z.separacion[i] -> Colores.SEPARACION
                else -> color[e]
            }
        }
    }
}
