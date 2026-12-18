package es.pintamundo

import es.pintamundo.datos.escribirEntero
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

/**
 * 1.0.2: la imagen de un importado se escribía en su sitio mientras la lista ya la leía; a medias se quedaba en caché
 * un dibujo sin parte de sus líneas y lo pintado se perdía al reabrir. Ahora se escribe entera o nada.
 */
class PruebaFicheros {
    private val carpeta: File = Files.createTempDirectory("pintamundo").toFile()
    private val destino = File(carpeta, "7.png")

    @Test
    fun elDestinoNoExisteMientrasSeEscribe() {
        escribirEntero(destino) { salida ->
            salida.write(byteArrayOf(1, 2, 3))
            assertFalse("nadie debe poder leerlo a medias", destino.exists())
        }
        assertArrayEquals(byteArrayOf(1, 2, 3), destino.readBytes())
    }

    @Test
    fun siFallaLaEscrituraNoQuedaNiDestinoNiTemporal() {
        try {
            escribirEntero(destino) { salida ->
                salida.write(byteArrayOf(9))
                throw IOException("disco lleno")
            }
        } catch (e: IOException) {
            assertEquals("disco lleno", e.message)
        }
        assertFalse(destino.exists())
        assertTrue(carpeta.listFiles().isNullOrEmpty())
    }

    @Test
    fun reemplazaElFicheroAnterior() {
        destino.writeBytes(byteArrayOf(1))
        escribirEntero(destino) { it.write(byteArrayOf(2, 2)) }
        assertArrayEquals(byteArrayOf(2, 2), destino.readBytes())
        assertEquals(listOf("7.png"), carpeta.listFiles()!!.map { it.name })
    }
}
