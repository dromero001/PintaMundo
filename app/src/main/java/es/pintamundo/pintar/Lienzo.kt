package es.pintamundo.pintar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import es.pintamundo.logica.Accion
import es.pintamundo.logica.ColorConNombre
import es.pintamundo.logica.Colores
import es.pintamundo.logica.Dibujo
import es.pintamundo.logica.Encaje
import es.pintamundo.logica.Herramienta
import es.pintamundo.logica.Historia
import es.pintamundo.logica.MapaZonas
import es.pintamundo.logica.PorNumeros
import es.pintamundo.logica.Rasterizar
import es.pintamundo.logica.Trazo
import es.pintamundo.logica.Zonas

/**
 * Un dibujo abierto para pintar, en capas (de abajo arriba):
 * 1. [relleno] (LADO²): el color de cada zona, las separaciones finas entre zonas y los huecos.
 * 2. [trazos] (LADO_TRAZOS²): lo pintado a mano.
 * 3. [actual]: el trazo que se está haciendo con el dedo.
 * 4. Las líneas del dibujo: trazado vectorial (biblioteca) o [lineasImagen] (importados). Siempre por encima.
 */
class Lienzo private constructor(
    val dibujo: Dibujo,
    val zonas: MapaZonas,
    val historia: Historia,
    val numeros: PorNumeros?,
) {
    private val pixeles = IntArray(LADO * LADO)
    val relleno: Bitmap = Bitmap.createBitmap(LADO, LADO, Bitmap.Config.ARGB_8888)
    val trazos: Bitmap = Bitmap.createBitmap(LADO_TRAZOS, LADO_TRAZOS, Bitmap.Config.ARGB_8888)
    val actual: Bitmap = Bitmap.createBitmap(LADO_TRAZOS, LADO_TRAZOS, Bitmap.Config.ARGB_8888)
    val lineasImagen: Bitmap? = dibujo.mascara?.let { m ->
        val px = m.aLado(LADO)
        Bitmap.createBitmap(IntArray(LADO * LADO) { if (px[it]) Colores.LINEA else 0 }, LADO, LADO, Bitmap.Config.ARGB_8888)
    }
    private val pinceles = Pinceles(LADO)

    /** Cambia con cada repintado (para que la pantalla sepa que tiene que redibujar). */
    var version = 0
        private set

    private var enCurso: Trazo? = null
    private var limiteEnCurso: Bitmap? = null
    private var mascaraArea: Pair<Int, Bitmap>? = null

    init {
        for (i in pixeles.indices) pixeles[i] = colorFijo(i)
        for (z in 0 until zonas.numZonas) pintarPixeles(z)
        relleno.setPixels(pixeles, 0, LADO, 0, 0, LADO, LADO)
        redibujarTrazos()
    }

    private fun colorFijo(i: Int): Int {
        val e = zonas.etiquetas[i]
        return when {
            e < 0 -> Colores.LINEA // línea (queda debajo del trazo) o hueco diminuto
            zonas.separacion[i] -> Colores.SEPARACION
            else -> Colores.PAPEL
        }
    }

    private fun pintarPixeles(z: Int) {
        val c = historia[z].takeIf { it != 0 } ?: Colores.PAPEL
        zonas.paraCadaPixel(z) { i -> if (!zonas.separacion[i]) pixeles[i] = c }
    }

    private fun volcarZona(z: Int) {
        pintarPixeles(z)
        relleno.setPixels(pixeles, 0, LADO, 0, 0, LADO, LADO)
        version++
    }

    // ------------------------------------------------------------------------------------------- rellenar zonas

    enum class Toque { PINTADA, NADA, OTRO_NUMERO }

    /** Rellena la zona en (x, y) del lienzo de trabajo; [radio] para los toques que caen en una línea. */
    fun tocarZona(x: Float, y: Float, argb: Int, radio: Int): Toque {
        val z = zonas.zonaEn(x.toInt(), y.toInt(), radio)
        if (z < 0) return Toque.NADA
        if (numeros != null && !numeros.acierta(z, argb)) return Toque.OTRO_NUMERO
        if (historia.pintar(z, argb) == null) return Toque.NADA
        volcarZona(z)
        return Toque.PINTADA
    }

    /** Rellena una zona sin comprobar nada (para la repetición). */
    fun pintarZona(z: Int, argb: Int) {
        if (historia.pintar(z, argb) != null) volcarZona(z)
    }

    /** Pintar por números: ¿están todas las zonas de su color? */
    val completo: Boolean
        get() = numeros != null && (0 until zonas.numZonas).all { numeros.acierta(it, historia[it]) }

    /** Proporción de zonas pintadas (0..1). */
    val progreso: Float get() = if (zonas.numZonas == 0) 0f else historia.pintadas.toFloat() / zonas.numZonas

    // ------------------------------------------------------------------------------------------- pintar a mano

    /** Área cerrada del dibujo en (x, y) (para «no salirse»), o −1. */
    fun areaEn(x: Float, y: Float, radio: Int): Int {
        val z = zonas.zonaEn(x.toInt(), y.toInt(), radio)
        return if (z < 0) -1 else zonas.natural[z]
    }

    /** Empieza un trazo con el dedo (con su primer punto ya dentro de [t]). */
    fun empezar(t: Trazo) {
        enCurso = t
        limiteEnCurso = if (t.limite >= 0) mascaraDeArea(t.limite) else null
        if (t.herramienta == Herramienta.GOMA) borrarTramo(t, 0) else redibujarActual()
    }

    fun mover(x: Float, y: Float) {
        val t = enCurso?.conPunto(x, y) ?: return
        enCurso = t
        if (t.herramienta == Herramienta.GOMA) borrarTramo(t, t.numPuntos - 2) else redibujarActual()
    }

    /** Termina el trazo y lo guarda en la historia. */
    fun terminar() {
        val t = enCurso ?: return
        enCurso = null
        if (t.herramienta != Herramienta.GOMA) {
            redibujarActual(t)
            pinceles.pegar(trazos, actual, t.herramienta)
            actual.eraseColor(0)
        }
        historia.anadir(t)
        version++
    }

    /** Anula el trazo en curso (cuando un segundo dedo empieza a hacer zoom). */
    fun cancelar() {
        val t = enCurso ?: return
        enCurso = null
        actual.eraseColor(0)
        if (t.herramienta == Herramienta.GOMA) redibujarTrazos()
        version++
    }

    /** Añade un trazo completo (para la repetición). */
    fun anadirTrazo(t: Trazo) {
        historia.anadir(t)
        aplicarTrazo(t)
        version++
    }

    private fun redibujarActual(t: Trazo? = enCurso) {
        actual.eraseColor(0)
        if (t != null) pinceles.dibujar(actual, t, limiteEnCurso)
        version++
    }

    /** La goma borra al momento: cada tramo nuevo se aplica ya a la capa de trazos. */
    private fun borrarTramo(t: Trazo, desde: Int) {
        val i = desde.coerceAtLeast(0)
        val tramo = Trazo(t.herramienta, t.color, t.grosor, t.espejo, t.limite, t.semilla, t.figura,
            t.puntos.copyOfRange(2 * i, t.puntos.size))
        actual.eraseColor(0)
        pinceles.dibujar(actual, tramo, limiteEnCurso)
        pinceles.pegar(trazos, actual, Herramienta.GOMA)
        actual.eraseColor(0)
        version++
    }

    private fun aplicarTrazo(t: Trazo) {
        actual.eraseColor(0)
        pinceles.dibujar(actual, t, if (t.limite >= 0) mascaraDeArea(t.limite) else null)
        pinceles.pegar(trazos, actual, t.herramienta)
        actual.eraseColor(0)
    }

    /** Vuelve a pintar todos los trazos de la historia (tras deshacer o rehacer uno). */
    private fun redibujarTrazos() {
        trazos.eraseColor(0)
        for (t in historia.trazos) aplicarTrazo(t)
        version++
    }

    /** Máscara (opaca dentro) del área cerrada [area] a la resolución de los trazos. */
    private fun mascaraDeArea(area: Int): Bitmap {
        mascaraArea?.let { (a, m) -> if (a == area) return m }
        val px = IntArray(LADO_TRAZOS * LADO_TRAZOS)
        for (y in 0 until LADO_TRAZOS) {
            val fila = (y * LADO / LADO_TRAZOS) * LADO
            for (x in 0 until LADO_TRAZOS) {
                val z = zonas.etiquetas[fila + x * LADO / LADO_TRAZOS]
                // La línea cuenta como dentro: así el trazo llega hasta ella sin dejar hueco blanco.
                if (z < 0 || zonas.natural[z] == area) px[y * LADO_TRAZOS + x] = -0x1000000
            }
        }
        val m = Bitmap.createBitmap(px, LADO_TRAZOS, LADO_TRAZOS, Bitmap.Config.ARGB_8888)
        mascaraArea = area to m
        return m
    }

    // ------------------------------------------------------------------------------------------- otras acciones

    /** Color en (x, y): el pintado a mano si lo hay; si no, el de la zona (0 si está sin pintar o es línea). */
    fun colorEn(x: Float, y: Float): Int {
        val tx = (x * LADO_TRAZOS / LADO).toInt().coerceIn(0, LADO_TRAZOS - 1)
        val ty = (y * LADO_TRAZOS / LADO).toInt().coerceIn(0, LADO_TRAZOS - 1)
        val c = trazos.getPixel(tx, ty)
        if ((c ushr 24) > 128) return c or -0x1000000
        val z = zonas.zonaEn(x.toInt(), y.toInt(), 0)
        return if (z < 0) 0 else historia[z]
    }

    fun deshacer(): Boolean = deshacerORehacer(historia.deshacer())
    fun rehacer(): Boolean = deshacerORehacer(historia.rehacer())

    private fun deshacerORehacer(a: Accion?): Boolean {
        when (a) {
            null -> return false
            is Accion.Relleno -> volcarZona(a.zona)
            is Accion.Pincelada -> redibujarTrazos()
        }
        return true
    }

    /** Imagen terminada (relleno + trazos + líneas) de [lado]×[lado] píxeles. */
    fun imagen(lado: Int): Bitmap {
        val salida = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val c = Canvas(salida)
        val filtro = Paint(Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(relleno, null, android.graphics.Rect(0, 0, lado, lado), filtro)
        c.drawBitmap(trazos, null, android.graphics.Rect(0, 0, lado, lado), filtro)
        if (lineasImagen != null) c.drawBitmap(lineasImagen, null, android.graphics.Rect(0, 0, lado, lado), filtro)
        else {
            val encaje = Encaje(lado, dibujo)
            c.drawPath(trazado(dibujo, encaje), pincel(encaje.grosor))
        }
        return salida
    }

    /** Lienzo vacío con el mismo dibujo y las mismas zonas (para ver cómo se pintó, paso a paso). */
    fun vacio(): Lienzo = Lienzo(dibujo, zonas, Historia(zonas.numZonas), numeros)

    companion object {
        /** Lado del lienzo de trabajo en píxeles (las zonas se calculan a esta resolución). */
        const val LADO = 1024

        /** Lado de la capa de lo pintado a mano (más resolución: los trazos se ven más finos en una tablet). */
        const val LADO_TRAZOS = 1536

        /**
         * Calcula las zonas y recupera lo pintado (tarda un poco: llamar fuera del hilo principal). Si hay
         * [acciones] guardadas y valen, mandan; si no, los [colores] en texto.
         */
        fun abrir(
            dibujo: Dibujo, ladoCelda: Int?, semilla: Long, colores: String, acciones: ByteArray?,
            porNumeros: Boolean, paleta: List<ColorConNombre>, cuantosNumeros: Int,
        ): Lienzo {
            val zonas = Zonas.calcular(Rasterizar.mascara(dibujo, LADO), LADO, ladoCelda, semilla)
            val historia = acciones?.let { Historia.desdeBytes(it, zonas.numZonas) }
                ?: Historia.desdeTexto(colores, zonas.numZonas)
            val numeros = if (porNumeros) PorNumeros.calcular(zonas, paleta, cuantosNumeros, semilla) else null
            return Lienzo(dibujo, zonas, historia, numeros)
        }

        /** Las líneas del dibujo como un trazado de Android colocado según [encaje]. */
        fun trazado(dibujo: Dibujo, encaje: Encaje): Path {
            val p = Path()
            for (l in dibujo.lineas) {
                p.moveTo(encaje.x(l[0]), encaje.y(l[0]))
                for (k in 1 until l.size) p.lineTo(encaje.x(l[k]), encaje.y(l[k]))
            }
            return p
        }

        fun pincel(grosor: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = grosor
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Colores.LINEA
        }
    }
}
