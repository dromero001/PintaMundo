package es.pintamundo.datos

import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Escribe [destino] entero o nada: primero «<nombre>.tmp» en la misma carpeta y después lo mueve de golpe, para que
 * nadie lo lea a medio escribir (1.0.2: la lista de importados leía la imagen mientras se guardaba). Si [escribir]
 * falla, no queda ni el destino nuevo ni el temporal, y el error sigue hacia arriba.
 */
fun escribirEntero(destino: File, escribir: (OutputStream) -> Unit) {
    val temporal = File(destino.parentFile, destino.name + ".tmp")
    try {
        temporal.outputStream().use(escribir)
        Files.move(temporal.toPath(), destino.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally {
        temporal.delete()
    }
}
