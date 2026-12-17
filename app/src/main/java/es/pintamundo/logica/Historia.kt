package es.pintamundo.logica

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/** Lo que se ha hecho en un dibujo, en orden: rellenar una zona o un trazo con el dedo. */
sealed interface Accion {
    class Relleno(val zona: Int, val antes: Int, val despues: Int) : Accion
    class Pincelada(val trazo: Trazo) : Accion
}

/**
 * La historia de un dibujo: los colores de cada zona (0 = sin pintar), los trazos a mano y todas las acciones en
 * orden (para deshacer y rehacer sin límite y para «ver cómo lo he pintado»).
 */
class Historia(val numZonas: Int) {
    private val colores = IntArray(numZonas)
    private val hechas = ArrayList<Accion>()
    private val deshechas = ArrayList<Accion>()

    operator fun get(zona: Int) = colores[zona]

    /** Todas las acciones que siguen en el dibujo (sin las deshechas), en orden. */
    val acciones: List<Accion> get() = hechas

    /** Los trazos a mano que siguen en el dibujo, en orden. */
    val trazos: List<Trazo> get() = hechas.mapNotNull { (it as? Accion.Pincelada)?.trazo }

    val puedeDeshacer get() = hechas.isNotEmpty()
    val puedeRehacer get() = deshechas.isNotEmpty()

    /** Zonas pintadas. */
    val pintadas: Int get() = colores.count { it != 0 }

    /** Pinta [zona] de [argb]; null si ya era de ese color (no cuenta como cambio). */
    fun pintar(zona: Int, argb: Int): Accion.Relleno? {
        if (zona !in 0 until numZonas || colores[zona] == argb) return null
        val a = Accion.Relleno(zona, colores[zona], argb)
        hacer(a)
        return a
    }

    fun anadir(trazo: Trazo): Accion.Pincelada = Accion.Pincelada(trazo).also { hacer(it) }

    private fun hacer(a: Accion) {
        aplicar(a)
        hechas += a
        deshechas.clear()
    }

    private fun aplicar(a: Accion) {
        if (a is Accion.Relleno) colores[a.zona] = a.despues
    }

    /** Deshace la última acción y la devuelve (o null). */
    fun deshacer(): Accion? {
        val a = hechas.removeLastOrNull() ?: return null
        if (a is Accion.Relleno) colores[a.zona] = a.antes
        deshechas += a
        return a
    }

    /** Rehace la última acción deshecha y la devuelve (o null). */
    fun rehacer(): Accion? {
        val a = deshechas.removeLastOrNull() ?: return null
        aplicar(a)
        hechas += a
        return a
    }

    /** Colores de las zonas como texto compacto «zona:RRGGBB», solo las pintadas (para la base de datos). */
    fun coloresATexto(): String = buildString {
        for (z in 0 until numZonas) {
            val c = colores[z]
            if (c == 0) continue
            if (isNotEmpty()) append(',')
            append(z).append(':').append("%06X".format(c and 0xFFFFFF))
        }
    }

    /** Las acciones en binario (para guardarlas en un fichero junto a la obra). */
    fun aBytes(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { o ->
            o.writeInt(VERSION)
            o.writeInt(numZonas)
            o.writeInt(hechas.size)
            for (a in hechas) when (a) {
                is Accion.Relleno -> {
                    o.writeByte(0); o.writeInt(a.zona); o.writeInt(a.antes); o.writeInt(a.despues)
                }
                is Accion.Pincelada -> {
                    val t = a.trazo
                    o.writeByte(1); o.writeByte(t.herramienta.ordinal); o.writeInt(t.color); o.writeFloat(t.grosor)
                    o.writeByte(t.espejo); o.writeInt(t.limite); o.writeInt(t.semilla); o.writeInt(t.figura)
                    o.writeInt(t.puntos.size)
                    for (p in t.puntos) o.writeFloat(p)
                }
            }
        }
        return bytes.toByteArray()
    }

    companion object {
        private const val VERSION = 1

        /** Historia nueva con los colores guardados como texto (sin acciones: no se puede deshacer lo anterior). */
        fun desdeTexto(texto: String, numZonas: Int): Historia {
            val h = Historia(numZonas)
            for (parte in texto.split(',')) {
                val (z, rgb) = parte.split(':').takeIf { it.size == 2 } ?: continue
                val zona = z.toIntOrNull() ?: continue
                val color = rgb.toIntOrNull(16) ?: continue
                if (zona in 0 until numZonas) h.colores[zona] = color or 0xFF000000.toInt()
            }
            return h
        }

        /** Lee las acciones guardadas; null si el fichero no vale o es de otro número de zonas. */
        fun desdeBytes(bytes: ByteArray, numZonas: Int): Historia? = runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { i ->
                if (i.readInt() != VERSION || i.readInt() != numZonas) return null
                val h = Historia(numZonas)
                repeat(i.readInt()) {
                    when (i.readByte().toInt()) {
                        0 -> {
                            val a = Accion.Relleno(i.readInt(), i.readInt(), i.readInt())
                            if (a.zona in 0 until numZonas) { h.aplicar(a); h.hechas += a }
                        }
                        else -> {
                            val herramienta = Herramienta.entries[i.readByte().toInt()]
                            val color = i.readInt()
                            val grosor = i.readFloat()
                            val espejo = i.readByte().toInt()
                            val limite = i.readInt()
                            val semilla = i.readInt()
                            val figura = i.readInt()
                            val puntos = FloatArray(i.readInt()) { i.readFloat() }
                            h.hechas += Accion.Pincelada(Trazo(herramienta, color, grosor, espejo, limite, semilla, figura, puntos))
                        }
                    }
                }
                h
            }
        }.getOrNull()
    }
}
