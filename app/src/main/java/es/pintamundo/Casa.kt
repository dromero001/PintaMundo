package es.pintamundo

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import es.pintamundo.datos.escribirEntero
import es.pintamundo.datos.Importado
import es.pintamundo.datos.Obra
import es.pintamundo.datos.Perfil
import es.pintamundo.logica.ALineas
import es.pintamundo.logica.Biblioteca
import es.pintamundo.logica.Dibujo
import es.pintamundo.logica.TamanoZona
import es.pintamundo.pintar.Lienzo
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

/** Las pantallas de la app. */
sealed interface Pantalla {
    data object Perfiles : Pantalla
    data class Dibujos(val perfilId: Long) : Pantalla
    /** Pintar una obra; si [obraId] es null, se crea al conocer el tamaño del lienzo en pantalla. */
    data class Pintar(
        val perfilId: Long, val dibujoId: String, val tamano: TamanoZona, val obraId: Long?, val porNumeros: Boolean = false,
    ) : Pantalla
    data object Padres : Pantalla
    /** Importar un dibujo; [perfilId] null = desde la zona de padres (se puede usar una URL). */
    data class Importar(val perfilId: Long?) : Pantalla
}

/** Un dibujo abierto en la pantalla de pintar. */
class Abierto(val obra: Obra, val lienzo: Lienzo)

/** Una imagen que se está convirtiendo en dibujo: [cuadro] ya encajado en el cuadrado de trabajo. */
class Importacion(val cuadro: IntArray, val sugerido: ALineas.Tipo)

/** Estado y acciones de toda la app. */
class Casa(app: Application) : AndroidViewModel(app) {
    private val pm = app as PintaMundoApp
    private val bd = pm.bd

    val biblioteca: Biblioteca get() = pm.biblioteca
    val areas = pm.areas
    val sonidos get() = pm.sonidos
    val voz get() = pm.voz

    fun prepararSonidos() = viewModelScope.launch(Dispatchers.IO) { pm.sonidos }
    fun prepararVoz() = viewModelScope.launch(Dispatchers.Main) { pm.voz }

    val perfiles: StateFlow<List<Perfil>> =
        bd.perfiles().todos().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Se sube al terminar de escribir la imagen de un importado: la fila de la base de datos se crea antes (hace falta
     * su número para el nombre del fichero) y, sin este aviso, la lista se leía antes de que existiera la imagen.
     */
    private val recargarImportados = MutableStateFlow(0)

    /** Dibujos importados (de todos los perfiles). */
    val importados: StateFlow<List<Pair<Importado, Dibujo>>> = combine(bd.importados().todos(), recargarImportados) { l, _ -> l }
        .map { lista -> withContext(Dispatchers.IO) { lista.mapNotNull { i -> pm.dibujoImportado(i)?.let { i to it } } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pantalla = MutableStateFlow<Pantalla>(Pantalla.Perfiles)

    /** Aviso corto para mostrar abajo (errores al importar, al guardar en la galería…). */
    val aviso = MutableStateFlow<String?>(null)

    private val perfilActual = MutableStateFlow<Long?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val obras: StateFlow<List<Obra>> = perfilActual
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else bd.obras().dePerfil(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** El dibujo que se está pintando (null mientras se calculan las zonas). */
    val abierto = MutableStateFlow<Abierto?>(null)

    fun dibujo(id: String): Dibujo? = biblioteca[id] ?: importados.value.firstOrNull { it.second.id == id }?.second

    fun ir(p: Pantalla) {
        if (p is Pantalla.Dibujos) perfilActual.value = p.perfilId
        pantalla.value = p
    }

    /** Volver atrás; devuelve false si ya se está en la primera pantalla. */
    fun atras(): Boolean {
        when (val p = pantalla.value) {
            Pantalla.Perfiles -> return false
            is Pantalla.Dibujos, Pantalla.Padres -> ir(Pantalla.Perfiles)
            is Pantalla.Pintar -> cerrarDibujo { ir(Pantalla.Dibujos(p.perfilId)) }
            is Pantalla.Importar -> {
                importacion.value = null
                ir(p.perfilId?.let { Pantalla.Dibujos(it) } ?: Pantalla.Padres)
            }
        }
        return true
    }

    fun perfil(id: Long) = perfiles.value.firstOrNull { it.id == id }

    fun guardarPerfil(p: Perfil) = viewModelScope.launch {
        if (p.id == 0L) bd.perfiles().insertar(p) else bd.perfiles().actualizar(p)
    }

    /** Recuerda el color entre los recientes del perfil. */
    fun usarColor(perfilId: Long, argb: Int) {
        val p = perfil(perfilId) ?: return
        if (p.coloresRecientes.firstOrNull() == argb) return
        guardarPerfil(p.conReciente(argb))
    }

    fun borrarPerfil(p: Perfil) = viewModelScope.launch(Dispatchers.IO) {
        for (id in bd.obras().idsDePerfil(p.id)) pm.borrarFicheros(id)
        bd.obras().borrarDePerfil(p.id)
        bd.perfiles().borrar(p)
    }

    fun borrarObra(o: Obra) = viewModelScope.launch(Dispatchers.IO) {
        pm.borrarFicheros(o.id)
        bd.obras().borrar(o.id)
    }

    // ------------------------------------------------------------------------------------------- pintar

    /**
     * Abre el dibujo de la pantalla [p]. Si es nuevo, crea la obra con el lado de celda que corresponde al tamaño
     * elegido en esta pantalla ([ladoEnPantalla] píxeles de lienzo visible, [pixelesPorMm] de la pantalla).
     */
    fun abrir(p: Pantalla.Pintar, ladoEnPantalla: Float, pixelesPorMm: Float) {
        if (abierto.value != null || abriendo) return
        abriendo = true
        viewModelScope.launch {
            try { abrirYa(p, ladoEnPantalla, pixelesPorMm) } finally { abriendo = false }
        }
    }

    private var abriendo = false

    private suspend fun abrirYa(p: Pantalla.Pintar, ladoEnPantalla: Float, pixelesPorMm: Float) {
        val obra = withContext(Dispatchers.IO) {
            p.obraId?.let { bd.obras().obra(it) } ?: run {
                val lado = p.tamano.ladoCelda(Lienzo.LADO, ladoEnPantalla, pixelesPorMm) ?: 0
                val nueva = Obra(
                    perfilId = p.perfilId, dibujoId = p.dibujoId, tamano = p.tamano.name,
                    ladoCelda = lado, semilla = Random.nextLong(), porNumeros = p.porNumeros,
                )
                nueva.copy(id = bd.obras().insertar(nueva))
            }
        } ?: return
        // Si mientras tanto se ha salido de la pantalla, no se vuelve a ella.
        if (pantalla.value != p) return
        val conObra = p.copy(obraId = obra.id, porNumeros = obra.porNumeros)
        pantalla.value = conObra
        val lienzo = abrirLienzo(obra) ?: return
        if (pantalla.value == conObra) abierto.value = Abierto(obra, lienzo)
    }

    private suspend fun abrirLienzo(obra: Obra): Lienzo? {
        val dibujo = dibujo(obra.dibujoId) ?: return null
        val grupo = perfil(obra.perfilId)?.grupo ?: es.pintamundo.logica.Grupo.C
        return withContext(Dispatchers.Default) {
            val acciones = pm.historia(obra.id).takeIf { it.exists() }?.readBytes()
            Lienzo.abrir(
                dibujo, obra.ladoCelda.takeIf { it > 0 }, obra.semilla, obra.colores, acciones,
                obra.porNumeros, grupo.paleta, grupo.coloresPorNumeros,
            )
        }
    }

    private var guardado: Job? = null

    /** Guarda lo pintado (un momento después del último cambio, para no escribir en cada trazo). */
    fun guardar(terminada: Boolean = false) {
        val a = abierto.value ?: return
        guardado?.cancel()
        guardado = viewModelScope.launch {
            delay(600)
            val texto = a.lienzo.historia.coloresATexto()
            val bytes = a.lienzo.historia.aBytes()
            withContext(Dispatchers.IO) {
                pm.historia(a.obra.id).writeBytes(bytes)
                bd.obras().guardar(a.obra.id, texto, terminada || a.obra.terminada)
            }
        }
    }

    /** Guarda la obra, su imagen y su miniatura, y cierra el lienzo. */
    fun cerrarDibujo(terminada: Boolean = false, despues: () -> Unit = {}) {
        val a = abierto.value
        abierto.value = null
        guardado?.cancel()
        // Se sale ya de la pantalla (si no, al ver el lienzo vacío lo volvería a abrir); se guarda por detrás.
        despues()
        if (a == null) return
        val texto = a.lienzo.historia.coloresATexto()
        val bytes = a.lienzo.historia.aBytes()
        val grande = a.lienzo.imagen(IMAGEN)
        viewModelScope.launch(Dispatchers.IO) {
            pm.historia(a.obra.id).writeBytes(bytes)
            pm.imagenGrande(a.obra.id).outputStream().use { grande.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val mini = Bitmap.createScaledBitmap(grande, MINIATURA, MINIATURA, true)
            // Primero la miniatura: al guardar en la base de datos la lista se refresca y ya la encuentra.
            pm.miniatura(a.obra.id).outputStream().use { mini.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bd.obras().guardar(a.obra.id, texto, terminada || a.obra.terminada)
        }
    }

    /** El lienzo de una obra ya pintada, para verla repetirse paso a paso. */
    suspend fun lienzoParaRepetir(o: Obra): Lienzo? = abrirLienzo(o)

    /** Imagen grande guardada de una obra (las de la versión 0.1 solo tienen miniatura). */
    fun imagenDe(o: Obra) = pm.imagenGrande(o.id).takeIf { it.exists() } ?: pm.miniatura(o.id).takeIf { it.exists() }

    // ------------------------------------------------------------------------------------------- importar

    val importacion = MutableStateFlow<Importacion?>(null)
    val vistaImportacion = MutableStateFlow<BooleanArray?>(null)
    val importando = MutableStateFlow(false)
    private var conversion: Job? = null

    /** Lee una imagen de la galería, la cámara o un archivo. */
    fun importarDe(uri: Uri) = cargarImagen {
        val cr = getApplication<Application>().contentResolver
        val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: error("No se pudo abrir la imagen")
        bytes
    }

    /** Descarga una imagen de internet (solo desde la zona de padres). */
    fun importarDeUrl(texto: String) = cargarImagen {
        val url = URL(texto.trim().let { if ("://" in it) it else "https://$it" })
        require(url.protocol == "https" || url.protocol == "http") { "La dirección debe empezar por https://" }
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "PintaMundo (app de colorear)")
        try {
            if (c.responseCode !in 200..299) error("La web respondió ${c.responseCode}")
            val tipo = c.contentType.orEmpty()
            if (tipo.isNotEmpty() && !tipo.startsWith("image/")) error("Esa dirección no es una imagen (es $tipo)")
            c.inputStream.use { entrada ->
                val salida = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = entrada.read(buf)
                    if (n < 0) break
                    salida.write(buf, 0, n)
                    if (salida.size() > MAX_DESCARGA) error("La imagen es demasiado grande")
                }
                salida.toByteArray()
            }
        } finally {
            c.disconnect()
        }
    }

    private fun cargarImagen(leer: () -> ByteArray) {
        importando.value = true
        viewModelScope.launch {
            try {
                val imp = withContext(Dispatchers.IO) {
                    val bytes = leer()
                    val bmp = decodificar(bytes) ?: error("No es una imagen que se pueda abrir")
                    val px = IntArray(bmp.width * bmp.height)
                    bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                    val cuadro = ALineas.encajar(px, bmp.width, bmp.height)
                    Importacion(cuadro, if (ALineas.pareceDibujo(cuadro)) ALineas.Tipo.DIBUJO else ALineas.Tipo.FOTO)
                }
                vistaImportacion.value = null
                importacion.value = imp
            } catch (e: Exception) {
                aviso.value = e.message ?: "No se pudo leer la imagen"
            } finally {
                importando.value = false
            }
        }
    }

    /** Decodifica reduciendo (como mucho ~2000 px) y girando según la foto (EXIF). */
    private fun decodificar(bytes: ByteArray): Bitmap? {
        val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, op)
        if (op.outWidth <= 0) return null
        var muestra = 1
        while (op.outWidth / (muestra * 2) >= 1000 && op.outHeight / (muestra * 2) >= 1000) muestra *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = muestra })
            ?: return null
        val giro = runCatching {
            when (ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (giro == 0f) return bmp
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(giro) }, true)
    }

    /** Convierte la imagen con el tipo y el detalle elegidos (cancela la conversión anterior si aún no ha acabado). */
    fun convertir(tipo: ALineas.Tipo, detalle: Float) {
        val imp = importacion.value ?: return
        conversion?.cancel()
        conversion = viewModelScope.launch {
            delay(150)
            val m = withContext(Dispatchers.Default) { ALineas.convertir(imp.cuadro, tipo, detalle) }
            vistaImportacion.value = m
        }
    }

    /** true mientras se guarda un importado: el botón «Guardar» se desactiva (1.0.2: dos toques lo guardaban dos veces). */
    val guardandoImportacion = MutableStateFlow(false)

    /**
     * Guarda el dibujo convertido en «Importados».
     *
     * 1.0.2: la imagen se escribe entera o nada ([escribirEntero]); antes la lista podía leerla a medias y quedarse con
     * un dibujo sin parte de sus líneas, y lo pintado en él se perdía al reabrir la app. Si algo falla se borra la fila
     * (no queda un importado sin imagen) y se avisa.
     */
    fun guardarImportacion(nombre: String, volver: () -> Unit) {
        val m = vistaImportacion.value ?: return
        if (guardandoImportacion.value) return
        guardandoImportacion.value = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val nuevo = Importado(nombre = nombre.trim().ifBlank { "Mi dibujo" })
                    val id = bd.importados().insertar(nuevo)
                    try {
                        escribirEntero(pm.lineasImportado(id)) {
                            if (!PintaMundoApp.imagenDe(ALineas.LADO, m).compress(Bitmap.CompressFormat.PNG, 100, it)) {
                                throw IOException("no se pudo comprimir el PNG")
                            }
                        }
                    } catch (e: Exception) {
                        bd.importados().borrar(id)
                        throw e
                    }
                    pm.dibujoImportado(nuevo.copy(id = id))?.let { d -> pm.anotarAreas(d.id, Biblioteca.areas(d)) }
                }
                recargarImportados.value++
                importacion.value = null
                vistaImportacion.value = null
                aviso.value = "Guardado: lo tienes en «📷 Importados», en los dibujos de cada niño"
                // Si ya se volvió atrás durante el guardado, no se vuelve otra vez (llevaba a elegir perfil)
                if (pantalla.value is Pantalla.Importar) volver()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aviso.value = "No se pudo guardar el dibujo"
            } finally {
                guardandoImportacion.value = false
            }
        }
    }

    fun borrarImportado(i: Importado) = viewModelScope.launch(Dispatchers.IO) {
        for (id in bd.obras().idsDeDibujo(i.dibujoId)) pm.borrarFicheros(id)
        bd.obras().borrarDeDibujo(i.dibujoId)
        bd.importados().borrar(i.id)
        pm.lineasImportado(i.id).delete()
        pm.olvidarImportado(i.id)
    }

    companion object {
        const val MINIATURA = 320
        const val IMAGEN = 1024
        const val MAX_DESCARGA = 20 * 1024 * 1024
    }
}
