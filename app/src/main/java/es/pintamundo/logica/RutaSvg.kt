package es.pintamundo.logica

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Un punto en las unidades del dibujo (caja de 24×24 en la biblioteca). */
data class Punto(val x: Float, val y: Float)

/**
 * Lee el atributo «d» de un trazado SVG y lo convierte en líneas quebradas (curvas y arcos aproximados con tramos
 * cortos). Así el mismo dibujo se rasteriza igual en el móvil y en las pruebas, y se pinta con `Path.lineTo`.
 *
 * Admite M L H V C S Q T A Z, absolutos y relativos, y los números pegados de SVG («.5.5», «-1-2», banderas «011»).
 */
object RutaSvg {

    /** Longitud máxima de cada tramo al aproximar curvas, en unidades del dibujo. */
    private const val TRAMO = 0.25f

    fun aLineas(d: String): List<List<Punto>> {
        val lector = Lector(d)
        val lineas = mutableListOf<List<Punto>>()
        var actual = mutableListOf<Punto>()
        var x = 0f
        var y = 0f
        var inicioX = 0f
        var inicioY = 0f
        var ctrlX = 0f // último punto de control (para S y T)
        var ctrlY = 0f
        var anterior = ' '
        var orden = ' '

        fun cerrarActual() {
            if (actual.isNotEmpty()) lineas += actual
            actual = mutableListOf()
        }

        fun a(px: Float, py: Float) {
            if (actual.isEmpty()) actual += Punto(x, y)
            actual += Punto(px, py)
        }

        while (true) {
            lector.saltarSeparadores()
            if (lector.fin()) break
            val c = lector.mirar()
            if (c.isLetter()) {
                orden = c
                lector.avanzar()
            } else if (orden == ' ') {
                throw IllegalArgumentException("Trazado sin orden inicial: $d")
            } else if (orden == 'M') {
                orden = 'L' // las coordenadas que siguen a M son L
            } else if (orden == 'm') {
                orden = 'l'
            }
            val rel = orden.isLowerCase()
            val ox = if (rel) x else 0f
            val oy = if (rel) y else 0f
            when (orden.uppercaseChar()) {
                'M' -> {
                    cerrarActual()
                    x = ox + lector.numero(); y = oy + lector.numero()
                    inicioX = x; inicioY = y
                    actual += Punto(x, y)
                }
                'L' -> {
                    val nx = ox + lector.numero(); val ny = oy + lector.numero()
                    a(nx, ny); x = nx; y = ny
                }
                'H' -> {
                    val nx = (if (rel) x else 0f) + lector.numero()
                    a(nx, y); x = nx
                }
                'V' -> {
                    val ny = (if (rel) y else 0f) + lector.numero()
                    a(x, ny); y = ny
                }
                'C', 'S' -> {
                    val x1: Float
                    val y1: Float
                    if (orden.uppercaseChar() == 'C') {
                        x1 = ox + lector.numero(); y1 = oy + lector.numero()
                    } else if (anterior.uppercaseChar() in "CS") {
                        x1 = 2 * x - ctrlX; y1 = 2 * y - ctrlY
                    } else {
                        x1 = x; y1 = y
                    }
                    val x2 = ox + lector.numero(); val y2 = oy + lector.numero()
                    val x3 = ox + lector.numero(); val y3 = oy + lector.numero()
                    cubica(x, y, x1, y1, x2, y2, x3, y3, ::a)
                    ctrlX = x2; ctrlY = y2; x = x3; y = y3
                }
                'Q', 'T' -> {
                    val x1: Float
                    val y1: Float
                    if (orden.uppercaseChar() == 'Q') {
                        x1 = ox + lector.numero(); y1 = oy + lector.numero()
                    } else if (anterior.uppercaseChar() in "QT") {
                        x1 = 2 * x - ctrlX; y1 = 2 * y - ctrlY
                    } else {
                        x1 = x; y1 = y
                    }
                    val x2 = ox + lector.numero(); val y2 = oy + lector.numero()
                    // Una cuadrática es una cúbica con los controles a 2/3.
                    cubica(
                        x, y, x + 2f / 3 * (x1 - x), y + 2f / 3 * (y1 - y),
                        x2 + 2f / 3 * (x1 - x2), y2 + 2f / 3 * (y1 - y2), x2, y2, ::a,
                    )
                    ctrlX = x1; ctrlY = y1; x = x2; y = y2
                }
                'A' -> {
                    val rx = lector.numero(); val ry = lector.numero(); val giro = lector.numero()
                    val grande = lector.bandera(); val horario = lector.bandera()
                    val nx = ox + lector.numero(); val ny = oy + lector.numero()
                    arco(x, y, rx, ry, giro, grande, horario, nx, ny, ::a)
                    x = nx; y = ny
                }
                'Z' -> {
                    if (actual.isNotEmpty()) actual += Punto(inicioX, inicioY)
                    cerrarActual()
                    x = inicioX; y = inicioY
                    actual += Punto(x, y)
                    anterior = orden
                    orden = ' '
                    continue
                }
                else -> throw IllegalArgumentException("Orden SVG no admitida: $orden")
            }
            anterior = orden
        }
        cerrarActual()
        // Un «M» suelto sin trazo detrás no dibuja nada; un «M x y v.01» sí (es un punto, como los ojos).
        return lineas.filter { it.size >= 2 }
    }

    private fun cubica(
        x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float,
        a: (Float, Float) -> Unit,
    ) {
        val largo = hypot(x1 - x0, y1 - y0) + hypot(x2 - x1, y2 - y1) + hypot(x3 - x2, y3 - y2)
        val n = ceil(largo / TRAMO).toInt().coerceIn(2, 200)
        for (i in 1..n) {
            val t = i.toFloat() / n
            val u = 1 - t
            val px = u * u * u * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3
            val py = u * u * u * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3
            a(px, py)
        }
    }

    /** Arco elíptico SVG: de la forma «extremos» a centro y ángulos (anexo F.6.5 de la especificación SVG). */
    private fun arco(
        x1: Float, y1: Float, rxIn: Float, ryIn: Float, giroGrados: Float, grande: Boolean, horario: Boolean,
        x2: Float, y2: Float, a: (Float, Float) -> Unit,
    ) {
        if (x1 == x2 && y1 == y2) return
        var rx = abs(rxIn).toDouble()
        var ry = abs(ryIn).toDouble()
        if (rx == 0.0 || ry == 0.0) {
            a(x2, y2); return
        }
        val fi = giroGrados * PI / 180
        val cf = cos(fi)
        val sf = sin(fi)
        val dx = (x1 - x2) / 2.0
        val dy = (y1 - y2) / 2.0
        val x1p = cf * dx + sf * dy
        val y1p = -sf * dx + cf * dy
        val lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry)
        if (lambda > 1) {
            rx *= sqrt(lambda); ry *= sqrt(lambda)
        }
        val num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p
        val den = rx * rx * y1p * y1p + ry * ry * x1p * x1p
        var coef = sqrt((num / den).coerceAtLeast(0.0))
        if (grande == horario) coef = -coef
        val cxp = coef * rx * y1p / ry
        val cyp = -coef * ry * x1p / rx
        val cx = cf * cxp - sf * cyp + (x1 + x2) / 2.0
        val cy = sf * cxp + cf * cyp + (y1 + y2) / 2.0
        fun angulo(ux: Double, uy: Double, vx: Double, vy: Double): Double {
            val d = (ux * vx + uy * vy) / (hypot(ux, uy) * hypot(vx, vy))
            val ang = acos(d.coerceIn(-1.0, 1.0))
            return if (ux * vy - uy * vx < 0) -ang else ang
        }
        val ux = (x1p - cxp) / rx
        val uy = (y1p - cyp) / ry
        val vx = (-x1p - cxp) / rx
        val vy = (-y1p - cyp) / ry
        val t1 = angulo(1.0, 0.0, ux, uy)
        var dt = angulo(ux, uy, vx, vy)
        if (!horario && dt > 0) dt -= 2 * PI
        if (horario && dt < 0) dt += 2 * PI
        val largo = abs(dt) * maxOf(rx, ry)
        val n = ceil(largo / TRAMO).toInt().coerceIn(2, 400)
        for (i in 1..n) {
            val t = t1 + dt * i / n
            val px = cf * rx * cos(t) - sf * ry * sin(t) + cx
            val py = sf * rx * cos(t) + cf * ry * sin(t) + cy
            if (i == n) a(x2, y2) else a(px.toFloat(), py.toFloat())
        }
    }

    private class Lector(val s: String) {
        var i = 0
        fun fin() = i >= s.length
        fun mirar() = s[i]
        fun avanzar() { i++ }
        fun saltarSeparadores() {
            while (i < s.length && (s[i].isWhitespace() || s[i] == ',')) i++
        }

        fun bandera(): Boolean {
            saltarSeparadores()
            val c = s[i++]
            require(c == '0' || c == '1') { "Bandera de arco no válida en «$s»" }
            return c == '1'
        }

        fun numero(): Float {
            saltarSeparadores()
            val ini = i
            if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
            var punto = false
            while (i < s.length) {
                val c = s[i]
                if (c.isDigit()) i++
                else if (c == '.' && !punto) { punto = true; i++ }
                else break
            }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                i++
                if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
                while (i < s.length && s[i].isDigit()) i++
            }
            require(i > ini) { "Se esperaba un número en la posición $ini de «$s»" }
            return s.substring(ini, i).toFloat()
        }
    }
}
