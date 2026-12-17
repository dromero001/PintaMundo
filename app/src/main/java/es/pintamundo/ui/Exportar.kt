package es.pintamundo.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import java.io.File

/** Guardar en la galería, compartir e imprimir la imagen de un dibujo. */
object Exportar {
    private const val AUTORIDAD = "es.pintamundo.archivos"

    /** Copia la imagen a Imágenes/PintaMundo. Devuelve el texto para avisar. */
    fun guardarEnGaleria(ctx: Context, archivo: File, nombre: String): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "En esta versión de Android, usa «Compartir» para guardarlo"
        val datos = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$nombre.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PintaMundo")
        }
        val cr = ctx.contentResolver
        val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, datos) ?: return "No se pudo guardar"
        cr.openOutputStream(uri)?.use { salida -> archivo.inputStream().use { it.copyTo(salida) } }
        return "Guardado en Imágenes › PintaMundo"
    }

    fun compartir(ctx: Context, archivo: File, nombre: String) {
        val copia = copiaCompartible(ctx, archivo, nombre)
        val uri = FileProvider.getUriForFile(ctx, AUTORIDAD, copia)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, "Compartir el dibujo"))
    }

    fun imprimir(ctx: Context, archivo: File, nombre: String) {
        val bmp = BitmapFactory.decodeFile(archivo.path) ?: return
        PrintHelper(ctx).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap("PintaMundo - $nombre", bmp)
    }

    /** Uri para la cámara (la foto se guarda en la caché de la app). */
    fun uriParaFoto(ctx: Context): android.net.Uri {
        val f = File(File(ctx.cacheDir, "compartir").apply { mkdirs() }, "foto.jpg")
        return FileProvider.getUriForFile(ctx, AUTORIDAD, f)
    }

    private fun copiaCompartible(ctx: Context, archivo: File, nombre: String): File {
        val limpio = nombre.replace(Regex("[^\\p{L}\\p{N} _-]"), "").ifBlank { "dibujo" }
        val f = File(File(ctx.cacheDir, "compartir").apply { mkdirs() }, "$limpio.png")
        archivo.copyTo(f, overwrite = true)
        return f
    }
}
