package es.pintamundo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import kotlin.random.Random

private class Papelito(val x: Float, val retraso: Float, val velocidad: Float, val vaiven: Float, val giro: Float, val color: Color, val ancho: Float)

/** Lluvia de confeti (unos 3 segundos) por encima de todo; llama a [fin] al acabar. */
@Composable
fun Confeti(fin: () -> Unit) {
    val colores = listOf(0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA, 0xFFFF4FA3).map { Color(it) }
    val papelitos = remember {
        val r = Random(System.nanoTime())
        List(140) {
            Papelito(r.nextFloat(), r.nextFloat() * 0.35f, 0.7f + r.nextFloat() * 0.8f, r.nextFloat() * 6.28f,
                r.nextFloat() * 720f, colores[r.nextInt(colores.size)], 6f + r.nextFloat() * 8f)
        }
    }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(1f, tween(3200, easing = LinearEasing))
        fin()
    }
    Canvas(Modifier.fillMaxSize()) {
        for (p in papelitos) {
            val avance = ((t.value - p.retraso) / (1 - p.retraso)).coerceIn(0f, 1f)
            if (avance <= 0f) continue
            val y = -20f + avance * p.velocidad * (size.height + 60f) * 1.1f
            val x = p.x * size.width + sin(avance * 12f + p.vaiven) * 24f
            rotate(p.giro * avance, Offset(x, y)) {
                drawRect(p.color, Offset(x - p.ancho / 2, y - p.ancho / 4), Size(p.ancho, p.ancho / 2))
            }
        }
    }
}
