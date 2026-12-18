package es.pintamundo

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import es.pintamundo.datos.BaseDatos
import es.pintamundo.datos.Importado
import es.pintamundo.logica.Biblioteca
import es.pintamundo.logica.Colores
import es.pintamundo.logica.Dibujo
import es.pintamundo.logica.Mascara
import es.pintamundo.pintar.Sonidos
import es.pintamundo.pintar.Voz
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.io.File

class PintaMundoApp : Application() {
    val bd: BaseDatos by lazy { BaseDatos.abrir(this) }

    /** Los dibujos incluidos (se leen una vez de los assets). */
    val biblioteca: Biblioteca by lazy {
        Biblioteca.leer(assets.open("dibujos/biblioteca.json").bufferedReader().use { it.readText() })
    }

    private val _areas = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Áreas cerradas de cada dibujo (su dificultad), calculadas en segundo plano y guardadas para la próxima vez. */
    val areas: StateFlow<Map<String, Int>> = _areas

    val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sonidos: Sonidos by lazy { Sonidos(this) }
    val voz: Voz by lazy { Voz(this) }

    private fun carpeta(nombre: String) = File(filesDir, nombre).apply { mkdirs() }

    fun miniatura(obraId: Long) = File(carpeta("miniaturas"), "$obraId.png")
    fun imagenGrande(obraId: Long) = File(carpeta("obras"), "$obraId.png")
    fun historia(obraId: Long) = File(carpeta("obras"), "$obraId.hist")
    fun lineasImportado(id: Long) = File(carpeta("importados"), "$id.png")

    /** Borra los ficheros de una obra. */
    fun borrarFicheros(obraId: Long) {
        miniatura(obraId).delete(); imagenGrande(obraId).delete(); historia(obraId).delete()
    }

    // 1.0.2: la usan a la vez la lista de importados y el guardado, en hilos distintos
    private val cacheImportados = ConcurrentHashMap<Long, Dibujo>()

    /** El dibujo de un importado (sus líneas, leídas del PNG). */
    fun dibujoImportado(i: Importado): Dibujo? {
        cacheImportados[i.id]?.let { return it }
        val bmp = BitmapFactory.decodeFile(lineasImportado(i.id).path) ?: return null
        val d = Dibujo.importado(i.dibujoId, i.nombre, mascaraDe(bmp))
        return cacheImportados.putIfAbsent(i.id, d) ?: d
    }

    fun olvidarImportado(id: Long) {
        cacheImportados.remove(id)
    }

    override fun onCreate() {
        super.onCreate()
        ambito.launch { calcularAreas() }
    }

    fun anotarAreas(id: String, n: Int) {
        _areas.value = _areas.value + (id to n)
    }

    private fun calcularAreas() {
        val cache = File(filesDir, "areas_${VERSION_AREAS}.txt")
        val guardadas = runCatching {
            cache.readLines().associate { l -> l.substringBefore('\t') to l.substringAfter('\t').toInt() }
        }.getOrDefault(emptyMap())
        val todas = HashMap(guardadas)
        // Por tandas, para que la biblioteca se vaya filtrando pronto.
        for ((n, d) in biblioteca.dibujos.withIndex()) {
            if (d.id !in todas) todas[d.id] = Biblioteca.areas(d)
            if (n % 100 == 99) _areas.value = _areas.value + todas
        }
        _areas.value = _areas.value + todas
        if (todas.size != guardadas.size) runCatching { cache.writeText(todas.entries.joinToString("\n") { "${it.key}\t${it.value}" }) }
    }

    companion object {
        /** Cambiar si cambia la biblioteca o el cálculo de áreas (se recalculan). */
        const val VERSION_AREAS = 2

        /** Máscara de líneas a partir de una imagen (línea = píxel oscuro y opaco). */
        fun mascaraDe(bmp: Bitmap): Mascara {
            val lado = bmp.width
            val px = IntArray(lado * lado)
            bmp.getPixels(px, 0, lado, 0, 0, lado, lado)
            return Mascara(lado, BooleanArray(px.size) { (px[it] ushr 24) > 128 && (px[it] and 0xFF) < 128 })
        }

        /** Imagen de una máscara de líneas (línea opaca del color de las líneas, resto transparente). */
        fun imagenDe(lado: Int, m: BooleanArray): Bitmap =
            Bitmap.createBitmap(IntArray(lado * lado) { if (m[it]) Colores.LINEA else 0 }, lado, lado, Bitmap.Config.ARGB_8888)
    }
}
