package es.pintamundo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import es.pintamundo.logica.Accion
import es.pintamundo.logica.Colores
import es.pintamundo.logica.Encaje
import es.pintamundo.pintar.Lienzo
import kotlinx.coroutines.delay

/**
 * «Ver cómo lo he pintado»: el dibujo vuelve a pintarse paso a paso (unos 12 segundos como mucho). [cargar] calcula
 * el lienzo con todo lo pintado; se reproduce sobre una copia vacía con las mismas zonas.
 */
@Composable
fun Repeticion(nombre: String, cargar: suspend () -> Lienzo?, cerrar: () -> Unit) {
    var lienzo by remember { mutableStateOf<Lienzo?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var vez by remember { mutableIntStateOf(0) }
    var sinPasos by remember { mutableStateOf(false) }

    LaunchedEffect(vez) {
        val origen = cargar() ?: return@LaunchedEffect
        val acciones = origen.historia.acciones.toList()
        if (acciones.isEmpty()) { sinPasos = true; lienzo = origen; return@LaunchedEffect }
        val copia = origen.vacio()
        lienzo = copia
        val pausa = (12_000L / acciones.size).coerceIn(40L, 350L)
        delay(500)
        for (a in acciones) {
            when (a) {
                is Accion.Relleno -> copia.pintarZona(a.zona, a.despues)
                is Accion.Pincelada -> copia.anadirTrazo(a.trazo)
            }
            version++
            delay(pausa)
        }
    }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(if (sinPasos) "$nombre (pintado con la versión anterior)" else "Así pintaste: $nombre") },
        text = {
            Box(Modifier.size(280.dp).clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                val l = lienzo
                if (l == null) CircularProgressIndicator() else VistaLienzo(l, version)
            }
        },
        confirmButton = { TextButton(onClick = cerrar) { Text("Cerrar") } },
        dismissButton = { TextButton(onClick = { vez++ }) { Text("Otra vez") } },
    )
}

/** Un lienzo dibujado sin tocar (relleno, trazos y líneas). */
@Composable
private fun VistaLienzo(lienzo: Lienzo, version: Int) {
    val relleno = remember(lienzo) { lienzo.relleno.asImageBitmap() }
    val trazos = remember(lienzo) { lienzo.trazos.asImageBitmap() }
    val lineas = remember(lienzo) { lienzo.lineasImagen?.asImageBitmap() }
    Canvas(Modifier.size(280.dp)) {
        @Suppress("UNUSED_VARIABLE") val v = version
        val dst = IntSize(size.width.toInt(), size.height.toInt())
        drawImage(relleno, IntOffset.Zero, IntSize(Lienzo.LADO, Lienzo.LADO), dstSize = dst, filterQuality = FilterQuality.Low)
        drawImage(trazos, IntOffset.Zero, IntSize(Lienzo.LADO_TRAZOS, Lienzo.LADO_TRAZOS), dstSize = dst, filterQuality = FilterQuality.Low)
        if (lineas != null) drawImage(lineas, IntOffset.Zero, IntSize(Lienzo.LADO, Lienzo.LADO), dstSize = dst, filterQuality = FilterQuality.Low)
        else {
            val encaje = Encaje(size.width.toInt(), lienzo.dibujo)
            val ruta = Path()
            for (l in lienzo.dibujo.lineas) {
                ruta.moveTo(encaje.x(l[0]), encaje.y(l[0]))
                for (k in 1 until l.size) ruta.lineTo(encaje.x(l[k]), encaje.y(l[k]))
            }
            drawPath(ruta, Color(Colores.LINEA), style = Stroke(encaje.grosor * 1.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
