package es.pintamundo.logica

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Convierte una imagen en un dibujo para colorear: líneas negras sobre blanco en un cuadrado de [LADO] píxeles.
 *
 * - **Dibujo** (algo ya en blanco y negro o casi: un dibujo escaneado, una ficha para colorear): umbral adaptativo
 *   (cada píxel se compara con la media de su entorno, así da igual la luz de la foto), limpieza de motas y engorde.
 * - **Foto** (en color): se suaviza, se reduce a unos pocos colores (k-medias), se limpian las manchas pequeñas y las
 *   fronteras entre manchas de distinto color son las líneas. Así todas las zonas quedan cerradas.
 *
 * [detalle] (0..1) controla cuánto se conserva: más detalle = más líneas y zonas más pequeñas.
 */
object ALineas {
    const val LADO = 1024

    enum class Tipo { DIBUJO, FOTO }

    /** Encaja la imagen ([argb], [ancho]×[alto]) en un cuadrado de [lado] con fondo blanco, promediando al reducir. */
    fun encajar(argb: IntArray, ancho: Int, alto: Int, lado: Int = LADO): IntArray {
        val escala = min(lado.toFloat() / ancho, lado.toFloat() / alto)
        val w = max(1, (ancho * escala).roundToInt())
        val h = max(1, (alto * escala).roundToInt())
        val ox = (lado - w) / 2
        val oy = (lado - h) / 2
        val salida = IntArray(lado * lado) { 0xFFFFFFFF.toInt() }
        for (ty in 0 until h) {
            val sy0 = (ty / escala).toInt().coerceIn(0, alto - 1)
            val sy1 = max(sy0 + 1, min(alto, ((ty + 1) / escala).toInt()))
            for (tx in 0 until w) {
                val sx0 = (tx / escala).toInt().coerceIn(0, ancho - 1)
                val sx1 = max(sx0 + 1, min(ancho, ((tx + 1) / escala).toInt()))
                var r = 0L; var g = 0L; var b = 0L; var n = 0
                for (sy in sy0 until sy1) for (sx in sx0 until sx1) {
                    val c = argb[sy * ancho + sx]
                    val a = (c ushr 24) and 0xFF
                    // Lo transparente cuenta como blanco (fondo de papel).
                    r += (((c shr 16) and 0xFF) * a + 255 * (255 - a)) / 255
                    g += (((c shr 8) and 0xFF) * a + 255 * (255 - a)) / 255
                    b += ((c and 0xFF) * a + 255 * (255 - a)) / 255
                    n++
                }
                salida[(oy + ty) * lado + ox + tx] =
                    (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
            }
        }
        return salida
    }

    /** ¿Parece ya un dibujo en blanco y negro? (poco color y casi todo muy claro o muy oscuro). */
    fun pareceDibujo(cuadro: IntArray): Boolean {
        var saturados = 0
        var extremos = 0
        var n = 0
        var i = 0
        while (i < cuadro.size) {
            val c = cuadro[i]
            val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
            if (max(r, max(g, b)) - min(r, min(g, b)) > 60) saturados++
            val l = gris(c)
            if (l > 190 || l < 90) extremos++
            n++
            i += 7
        }
        return saturados < n * 0.08 && extremos > n * 0.85
    }

    fun convertir(cuadro: IntArray, tipo: Tipo, detalle: Float, lado: Int = LADO): BooleanArray {
        val d = detalle.coerceIn(0f, 1f)
        val lineas = when (tipo) {
            Tipo.DIBUJO -> umbralAdaptativo(cuadro, lado, d)
            Tipo.FOTO -> fronterasDeColor(cuadro, lado, d)
        }
        // Limpieza: fuera motas sueltas, luego engordar (también cierra huecos pequeños entre trazos).
        val minimo = (lado * lado * (0.0006f - 0.0005f * d)).toInt().coerceAtLeast(8)
        quitarMotas(lineas, lado, minimo)
        // ~3 px de radio a 1024 en los dibujos; ~4 en las fotos (sus fronteras salen de 1 px).
        val grosor = (lado / if (tipo == Tipo.FOTO) 256f else 340f).roundToInt().coerceAtLeast(1)
        return engordar(lineas, lado, grosor)
    }

    private fun gris(c: Int): Int = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000

    private fun umbralAdaptativo(cuadro: IntArray, lado: Int, d: Float): BooleanArray {
        val g = IntArray(cuadro.size) { gris(cuadro[it]) }
        val integral = LongArray((lado + 1) * (lado + 1))
        for (y in 0 until lado) {
            var fila = 0L
            for (x in 0 until lado) {
                fila += g[y * lado + x]
                integral[(y + 1) * (lado + 1) + x + 1] = integral[y * (lado + 1) + x + 1] + fila
            }
        }
        val r = lado / 40 // ventana de ~51 px a 1024
        val margen = 28 - 20 * d // con más detalle, diferencias más pequeñas ya son línea
        val salida = BooleanArray(cuadro.size)
        for (y in 0 until lado) {
            val y0 = max(0, y - r); val y1 = min(lado, y + r + 1)
            for (x in 0 until lado) {
                val x0 = max(0, x - r); val x1 = min(lado, x + r + 1)
                val suma = integral[y1 * (lado + 1) + x1] - integral[y0 * (lado + 1) + x1] -
                    integral[y1 * (lado + 1) + x0] + integral[y0 * (lado + 1) + x0]
                val media = suma.toFloat() / ((y1 - y0) * (x1 - x0))
                val v = g[y * lado + x]
                salida[y * lado + x] = v < media - margen && v < 200
            }
        }
        return salida
    }

    private fun fronterasDeColor(cuadro: IntArray, lado: Int, d: Float): BooleanArray {
        // Se trabaja a la mitad (512) para ir rápido; las fronteras se pasan luego al tamaño completo.
        val m = lado / 2
        val r = FloatArray(m * m); val gr = FloatArray(m * m); val b = FloatArray(m * m)
        for (y in 0 until m) for (x in 0 until m) {
            var sr = 0; var sg = 0; var sb = 0
            for (dy in 0..1) for (dx in 0..1) {
                val c = cuadro[(2 * y + dy) * lado + 2 * x + dx]
                sr += (c shr 16) and 0xFF; sg += (c shr 8) and 0xFF; sb += c and 0xFF
            }
            r[y * m + x] = sr / 4f; gr[y * m + x] = sg / 4f; b[y * m + x] = sb / 4f
        }
        // Suavizado (3 pasadas de caja ≈ gaussiano) para que la textura y el ruido no hagan manchitas.
        val radio = (3 - 2 * d).roundToInt().coerceAtLeast(1)
        repeat(3) { for (canal in listOf(r, gr, b)) caja(canal, m, radio) }

        // k-medias sobre una muestra.
        val k = (3 + d * 9).roundToInt()
        val rnd = Random(7)
        val muestra = IntArray(4096) { rnd.nextInt(m * m) }
        val cr = FloatArray(k); val cg = FloatArray(k); val cb = FloatArray(k)
        // Inicio repartido (k-medias++ simplificado: cada centro, el punto de la muestra más lejano a los anteriores).
        cr[0] = r[muestra[0]]; cg[0] = gr[muestra[0]]; cb[0] = b[muestra[0]]
        for (c in 1 until k) {
            var mejor = muestra[0]; var mejorD = -1f
            for (p in muestra) {
                var dmin = Float.MAX_VALUE
                for (j in 0 until c) dmin = min(dmin, dist(r[p], gr[p], b[p], cr[j], cg[j], cb[j]))
                if (dmin > mejorD) { mejorD = dmin; mejor = p }
            }
            cr[c] = r[mejor]; cg[c] = gr[mejor]; cb[c] = b[mejor]
        }
        repeat(10) {
            val sr = FloatArray(k); val sg = FloatArray(k); val sb = FloatArray(k); val n = IntArray(k)
            for (p in muestra) {
                val c = cercano(r[p], gr[p], b[p], cr, cg, cb)
                sr[c] += r[p]; sg[c] += gr[p]; sb[c] += b[p]; n[c]++
            }
            for (c in 0 until k) if (n[c] > 0) { cr[c] = sr[c] / n[c]; cg[c] = sg[c] / n[c]; cb[c] = sb[c] / n[c] }
        }
        var etiqueta = IntArray(m * m) { cercano(r[it], gr[it], b[it], cr, cg, cb) }
        // Filtro de mayoría 5×5 (dos veces): bordes más lisos.
        repeat(2) { etiqueta = mayoria(etiqueta, m, k) }
        // Manchas pequeñas: a la etiqueta vecina más común.
        absorberManchas(etiqueta, m, (m * m * (0.004f - 0.0035f * d)).toInt().coerceAtLeast(6))

        val salida = BooleanArray(lado * lado)
        for (y in 0 until lado) for (x in 0 until lado) {
            val e = etiqueta[(y / 2) * m + x / 2]
            val derecha = if (x < lado - 1) etiqueta[(y / 2) * m + (x + 1) / 2] else e
            val abajo = if (y < lado - 1) etiqueta[((y + 1) / 2) * m + x / 2] else e
            if (derecha != e || abajo != e) salida[y * lado + x] = true
        }
        return salida
    }

    private fun dist(r: Float, g: Float, b: Float, r2: Float, g2: Float, b2: Float): Float {
        // Pesos aproximados de la vista: el verde se nota más.
        val dr = r - r2; val dg = g - g2; val db = b - b2
        return 2 * dr * dr + 4 * dg * dg + 3 * db * db
    }

    private fun cercano(r: Float, g: Float, b: Float, cr: FloatArray, cg: FloatArray, cb: FloatArray): Int {
        var mejor = 0; var mejorD = Float.MAX_VALUE
        for (c in cr.indices) {
            val dd = dist(r, g, b, cr[c], cg[c], cb[c])
            if (dd < mejorD) { mejorD = dd; mejor = c }
        }
        return mejor
    }

    /** Media en una caja de radio [r] (separable, con sumas acumuladas). */
    private fun caja(v: FloatArray, lado: Int, r: Int) {
        val tmp = FloatArray(v.size)
        for (y in 0 until lado) {
            var s = 0f
            for (x in -r..r) s += v[y * lado + x.coerceIn(0, lado - 1)]
            for (x in 0 until lado) {
                tmp[y * lado + x] = s / (2 * r + 1)
                s += v[y * lado + (x + r + 1).coerceAtMost(lado - 1)] - v[y * lado + (x - r).coerceAtLeast(0)]
            }
        }
        for (x in 0 until lado) {
            var s = 0f
            for (y in -r..r) s += tmp[y.coerceIn(0, lado - 1) * lado + x]
            for (y in 0 until lado) {
                v[y * lado + x] = s / (2 * r + 1)
                s += tmp[(y + r + 1).coerceAtMost(lado - 1) * lado + x] - tmp[(y - r).coerceAtLeast(0) * lado + x]
            }
        }
    }

    private fun mayoria(e: IntArray, lado: Int, k: Int): IntArray {
        val salida = IntArray(e.size)
        val cuenta = IntArray(k)
        for (y in 0 until lado) for (x in 0 until lado) {
            cuenta.fill(0)
            for (dy in -2..2) for (dx in -2..2) {
                val yy = (y + dy).coerceIn(0, lado - 1); val xx = (x + dx).coerceIn(0, lado - 1)
                cuenta[e[yy * lado + xx]]++
            }
            var mejor = e[y * lado + x]
            for (c in 0 until k) if (cuenta[c] > cuenta[mejor]) mejor = c
            salida[y * lado + x] = mejor
        }
        return salida
    }

    /** Las piezas conexas de una etiqueta con menos de [minimo] píxeles pasan a la etiqueta vecina más común. */
    private fun absorberManchas(e: IntArray, lado: Int, minimo: Int) {
        val visto = BooleanArray(e.size)
        val cola = IntArray(e.size)
        for (i in e.indices) {
            if (visto[i]) continue
            val et = e[i]
            var cab = 0; var fin = 0
            cola[fin++] = i; visto[i] = true
            val vecinas = HashMap<Int, Int>()
            while (cab < fin) {
                val p = cola[cab++]
                val x = p % lado
                for (v in intArrayOf(if (x > 0) p - 1 else -1, if (x < lado - 1) p + 1 else -1, p - lado, p + lado)) {
                    if (v < 0 || v >= e.size) continue
                    if (e[v] == et) { if (!visto[v]) { visto[v] = true; cola[fin++] = v } }
                    else vecinas.merge(e[v], 1, Int::plus)
                }
            }
            if (fin < minimo) {
                val destino = vecinas.maxByOrNull { it.value }?.key ?: continue
                for (j in 0 until fin) e[cola[j]] = destino
            }
        }
    }

    /** Quita las piezas de línea con menos de [minimo] píxeles (motas). */
    fun quitarMotas(m: BooleanArray, lado: Int, minimo: Int) {
        val visto = BooleanArray(m.size)
        val cola = IntArray(m.size)
        for (i in m.indices) {
            if (!m[i] || visto[i]) continue
            var cab = 0; var fin = 0
            cola[fin++] = i; visto[i] = true
            while (cab < fin) {
                val p = cola[cab++]
                val x = p % lado
                val y = p / lado
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx; val yy = y + dy
                    if (xx !in 0 until lado || yy !in 0 until lado) continue
                    val v = yy * lado + xx
                    if (m[v] && !visto[v]) { visto[v] = true; cola[fin++] = v }
                }
            }
            if (fin < minimo) for (j in 0 until fin) m[cola[j]] = false
        }
    }

    /** Engorda las líneas un disco de radio [r]. */
    fun engordar(m: BooleanArray, lado: Int, r: Int): BooleanArray {
        val salida = m.copyOf()
        val desp = ArrayList<Pair<Int, Int>>()
        for (dy in -r..r) for (dx in -r..r) if (dx * dx + dy * dy <= r * r + r) desp += dx to dy
        for (y in 0 until lado) for (x in 0 until lado) {
            if (!m[y * lado + x]) continue
            // Solo hace falta desde los píxeles de borde de la línea.
            val borde = x == 0 || y == 0 || x == lado - 1 || y == lado - 1 ||
                !m[y * lado + x - 1] || !m[y * lado + x + 1] || !m[(y - 1) * lado + x] || !m[(y + 1) * lado + x]
            if (!borde) continue
            for ((dx, dy) in desp) {
                val xx = x + dx; val yy = y + dy
                if (xx in 0 until lado && yy in 0 until lado) salida[yy * lado + xx] = true
            }
        }
        return salida
    }
}
