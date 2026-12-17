package es.pintamundo.pintar

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import es.pintamundo.logica.FormaSello
import es.pintamundo.logica.Herramienta
import es.pintamundo.logica.PEGATINAS
import es.pintamundo.logica.Simetria
import es.pintamundo.logica.Trazo
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Dibuja trazos a mano en un lienzo de [ladoLienzo] unidades (las del lienzo de trabajo) sobre bitmaps de otro tamaño.
 * Cada trazo se pinta solo en una capa auxiliar (para el grano del lápiz y las ceras, la transparencia de la acuarela
 * y el recorte de «no salirse») y después se pega en la capa de trazos (o la borra, si es la goma).
 */
class Pinceles(private val ladoLienzo: Int) {

    private val grano = textura(0.33f, 11)
    private val granoGordo = textura(0.22f, 23)

    /** Pinta [t] entero en [capa] (vacía), con el recorte de [limite] si no es null (máscara ALPHA_8 del área). */
    fun dibujar(capa: Bitmap, t: Trazo, limite: Bitmap?) {
        val c = Canvas(capa)
        val k = capa.width.toFloat() / ladoLienzo
        c.save()
        c.scale(k, k)
        for (puntos in Simetria.trazos(t.puntos, t.espejo, ladoLienzo.toFloat())) dibujarUno(c, t, puntos, k)
        c.restore()
        if (limite != null) recortar(capa, limite)
    }

    /** Pega la capa de un trazo terminado en la capa de trazos (borra, si es la goma). */
    fun pegar(trazos: Bitmap, capa: Bitmap, herramienta: Herramienta) {
        val p = Paint().apply {
            if (herramienta == Herramienta.GOMA) xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        Canvas(trazos).drawBitmap(capa, 0f, 0f, p)
    }

    /** Deja en [capa] solo lo que cae dentro de la máscara [limite]. */
    fun recortar(capa: Bitmap, limite: Bitmap) {
        Canvas(capa).drawBitmap(limite, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
    }

    private fun dibujarUno(c: Canvas, t: Trazo, p: FloatArray, k: Float) {
        val g = t.grosor
        when (t.herramienta) {
            Herramienta.ROTULADOR -> c.drawPath(ruta(p), linea(t.color, g))
            Herramienta.GOMA -> c.drawPath(ruta(p), linea(Color.BLACK, g))
            Herramienta.LAPIZ -> {
                c.drawPath(ruta(p), linea(t.color, g).apply { alpha = 235 })
                quitarGrano(c, p, g, grano, k, 1f)
            }
            Herramienta.CERAS -> {
                c.drawPath(ruta(p), linea(t.color, g))
                quitarGrano(c, p, g, granoGordo, k, 2.5f)
            }
            Herramienta.ACUARELA -> c.drawPath(ruta(p), linea(t.color, g).apply {
                alpha = 105
                maskFilter = BlurMaskFilter(max(1f, g * 0.22f * k), BlurMaskFilter.Blur.NORMAL)
            })
            Herramienta.FOSFORITO -> c.drawPath(ruta(p), linea(t.color, g).apply {
                alpha = 125
                strokeCap = Paint.Cap.SQUARE
            })
            Herramienta.SPRAY -> puntitos(c, p, t, brillo = false)
            Herramienta.PURPURINA -> puntitos(c, p, t, brillo = true)
            Herramienta.ARCOIRIS -> arcoiris(c, p, t)
            Herramienta.SELLO -> espaciado(p, g * 1.15f) { x, y -> sello(c, FormaSello.entries[t.figura % FormaSello.entries.size], x, y, g, t.color) }
            Herramienta.PEGATINA -> espaciado(p, g * 1.2f) { x, y -> pegatina(c, PEGATINAS[t.figura % PEGATINAS.size], x, y, g) }
            Herramienta.CUBO, Herramienta.CUENTAGOTAS -> Unit
        }
    }

    private fun linea(color: Int, grosor: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = grosor
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    /** Trazado suave por los puntos (curvas por los puntos medios); un solo punto es un punto. */
    private fun ruta(p: FloatArray): Path {
        val r = Path()
        val n = p.size / 2
        if (n == 0) return r
        r.moveTo(p[0], p[1])
        if (n == 1) { r.lineTo(p[0] + 0.01f, p[1]); return r }
        for (i in 1 until n - 1) {
            val mx = (p[2 * i] + p[2 * i + 2]) / 2
            val my = (p[2 * i + 1] + p[2 * i + 3]) / 2
            r.quadTo(p[2 * i], p[2 * i + 1], mx, my)
        }
        r.lineTo(p[2 * n - 2], p[2 * n - 1])
        return r
    }

    /** Quita píxeles al trazo con una textura de grano (aspecto de lápiz o cera sobre papel). */
    private fun quitarGrano(c: Canvas, p: FloatArray, g: Float, textura: Bitmap, k: Float, escala: Float) {
        val sombreador = BitmapShader(textura, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            // La textura va en píxeles reales de la capa, no en unidades del lienzo.
            setLocalMatrix(Matrix().apply { setScale(escala / k, escala / k) })
        }
        c.drawPath(ruta(p), linea(Color.BLACK, g + 2).apply {
            shader = sombreador
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        })
    }

    /** Llama a [f] en puntos del recorrido separados [paso] (el primero siempre). */
    private inline fun espaciado(p: FloatArray, paso: Float, f: (Float, Float) -> Unit) {
        if (p.size < 2) return
        var px = p[0]; var py = p[1]
        f(px, py)
        var resto = 0f
        for (i in 1 until p.size / 2) {
            val x = p[2 * i]; val y = p[2 * i + 1]
            var d = hypot(x - px, y - py)
            var ox = px; var oy = py
            while (resto + d >= paso) {
                val t = (paso - resto) / d
                ox += (x - ox) * t; oy += (y - oy) * t
                f(ox, oy)
                d = hypot(x - ox, y - oy)
                resto = 0f
            }
            resto += d
            px = x; py = y
        }
    }

    private fun puntitos(c: Canvas, p: FloatArray, t: Trazo, brillo: Boolean) {
        val rnd = Random(t.semilla)
        val g = t.grosor
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cuantos = max(6, (g * if (brillo) 0.5f else 0.9f).toInt())
        espaciado(p, max(2f, g * 0.18f)) { x, y ->
            repeat(cuantos) {
                // Más puntos cerca del centro, como un spray de verdad.
                val ang = rnd.nextFloat() * 6.2832f
                val r = g / 2 * sqrt(rnd.nextFloat()) * (0.4f + 0.6f * rnd.nextFloat())
                val px = x + cos(ang) * r
                val py = y + sin(ang) * r
                if (brillo) {
                    pincel.color = when (rnd.nextInt(5)) {
                        0 -> Color.WHITE
                        1 -> aclarar(t.color, 0.45f)
                        2 -> oscurecer(t.color, 0.25f)
                        else -> t.color
                    }
                    c.drawCircle(px, py, max(1f, g * (0.03f + 0.05f * rnd.nextFloat())), pincel)
                } else {
                    pincel.color = t.color
                    pincel.alpha = 150 + rnd.nextInt(105)
                    c.drawCircle(px, py, max(0.7f, g * 0.025f), pincel)
                }
            }
        }
    }

    private fun arcoiris(c: Canvas, p: FloatArray, t: Trazo) {
        val hsv = FloatArray(3)
        Color.colorToHSV(t.color, hsv)
        val pincel = linea(t.color, t.grosor)
        var recorrido = 0f
        if (p.size == 2) { c.drawPoint(p[0], p[1], pincel); return }
        for (i in 1 until p.size / 2) {
            val x0 = p[2 * i - 2]; val y0 = p[2 * i - 1]; val x1 = p[2 * i]; val y1 = p[2 * i + 1]
            recorrido += hypot(x1 - x0, y1 - y0)
            pincel.color = Color.HSVToColor(floatArrayOf((hsv[0] + recorrido * 0.5f) % 360f, max(0.6f, hsv[1]), max(0.75f, hsv[2])))
            c.drawLine(x0, y0, x1, y1, pincel)
        }
    }

    private fun sello(c: Canvas, forma: FormaSello, x: Float, y: Float, g: Float, color: Int) {
        val r = g / 2
        val ruta = Formas.sello(forma, x, y, r)
        c.drawPath(ruta, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; this.color = color })
        c.drawPath(ruta, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(1.5f, g * 0.06f); strokeJoin = Paint.Join.ROUND
            this.color = oscurecer(color, 0.45f)
        })
    }

    private fun pegatina(c: Canvas, emoji: String, x: Float, y: Float, g: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = g * 1.4f; textAlign = Paint.Align.CENTER }
        val m = p.fontMetrics
        c.drawText(emoji, x, y - (m.ascent + m.descent) / 2, p)
    }

    companion object {
        fun aclarar(c: Int, f: Float): Int = Color.rgb(
            (Color.red(c) + (255 - Color.red(c)) * f).toInt(), (Color.green(c) + (255 - Color.green(c)) * f).toInt(),
            (Color.blue(c) + (255 - Color.blue(c)) * f).toInt(),
        )

        fun oscurecer(c: Int, f: Float): Int =
            Color.rgb((Color.red(c) * (1 - f)).toInt(), (Color.green(c) * (1 - f)).toInt(), (Color.blue(c) * (1 - f)).toInt())

        /** Textura de puntos opacos (densidad 0..1) para quitar grano a un trazo. */
        private fun textura(densidad: Float, semilla: Int): Bitmap {
            val lado = 96
            val rnd = Random(semilla)
            val px = IntArray(lado * lado) { if (rnd.nextFloat() < densidad) Color.argb(130 + rnd.nextInt(125), 0, 0, 0) else 0 }
            return Bitmap.createBitmap(px, lado, lado, Bitmap.Config.ARGB_8888)
        }
    }
}

/** Formas de los sellos, centradas en (x, y) con radio r. */
object Formas {
    fun sello(forma: FormaSello, x: Float, y: Float, r: Float): Path = Path().apply {
        when (forma) {
            FormaSello.ESTRELLA -> {
                for (i in 0 until 10) {
                    val ang = -Math.PI / 2 + i * Math.PI / 5
                    val rr = if (i % 2 == 0) r else r * 0.45f
                    val px = x + (cos(ang) * rr).toFloat(); val py = y + (sin(ang) * rr).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            FormaSello.CORAZON -> {
                moveTo(x, y + r * 0.85f)
                cubicTo(x - r * 1.3f, y - r * 0.1f, x - r * 0.6f, y - r * 1.05f, x, y - r * 0.4f)
                cubicTo(x + r * 0.6f, y - r * 1.05f, x + r * 1.3f, y - r * 0.1f, x, y + r * 0.85f)
                close()
            }
            FormaSello.CIRCULO -> addCircle(x, y, r * 0.9f, Path.Direction.CW)
            FormaSello.FLOR -> {
                for (i in 0 until 5) {
                    val ang = i * 2 * Math.PI / 5
                    addCircle(x + (cos(ang) * r * 0.5f).toFloat(), y + (sin(ang) * r * 0.5f).toFloat(), r * 0.42f, Path.Direction.CW)
                }
                addCircle(x, y, r * 0.3f, Path.Direction.CW)
                fillType = Path.FillType.WINDING
            }
            FormaSello.NUBE -> {
                addCircle(x - r * 0.45f, y + r * 0.1f, r * 0.42f, Path.Direction.CW)
                addCircle(x + r * 0.05f, y - r * 0.2f, r * 0.55f, Path.Direction.CW)
                addCircle(x + r * 0.5f, y + r * 0.12f, r * 0.4f, Path.Direction.CW)
                addRect(x - r * 0.45f, y + r * 0.1f, x + r * 0.5f, y + r * 0.52f, Path.Direction.CW)
                fillType = Path.FillType.WINDING
            }
            FormaSello.LUNA -> {
                val fuera = Path().apply { addCircle(x, y, r * 0.9f, Path.Direction.CW) }
                val dentro = Path().apply { addCircle(x + r * 0.45f, y - r * 0.25f, r * 0.75f, Path.Direction.CW) }
                op(fuera, dentro, Path.Op.DIFFERENCE)
            }
            FormaSello.GOTA -> {
                moveTo(x, y - r)
                cubicTo(x + r * 0.2f, y - r * 0.5f, x + r * 0.8f, y, x + r * 0.8f, y + r * 0.3f)
                arcTo(RectF(x - r * 0.8f, y - r * 0.5f, x + r * 0.8f, y + r * 1.1f), 0f, 180f)
                cubicTo(x - r * 0.8f, y, x - r * 0.2f, y - r * 0.5f, x, y - r)
                close()
            }
            FormaSello.ROMBO -> {
                moveTo(x, y - r); lineTo(x + r * 0.7f, y); lineTo(x, y + r); lineTo(x - r * 0.7f, y); close()
            }
        }
    }
}
