package es.pintamundo.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import es.pintamundo.PintaMundoApp
import es.pintamundo.logica.Colores
import es.pintamundo.logica.Dibujo
import es.pintamundo.logica.Encaje
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val Crema = Color(0xFFFFF8EC)

@Composable
fun TemaPintaMundo(contenido: @Composable () -> Unit) {
    // Siempre claro: es un cuaderno de colorear (en modo oscuro los colores no se verían como al pintarlos).
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFFE8590C),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD8B5),
            onPrimaryContainer = Color(0xFF4A1A00),
            secondary = Color(0xFF1E88E5),
            secondaryContainer = Color(0xFFD3E8FF),
            tertiary = Color(0xFF43A047),
            tertiaryContainer = Color(0xFFD5F2C8),
            background = Crema,
            surface = Crema,
            surfaceContainer = Color(0xFFFFF0D9),
            surfaceContainerHigh = Color(0xFFFFE9C9),
        ),
        content = contenido,
    )
}

/** Dibujo de la biblioteca en pequeño (solo líneas), para elegirlo. */
@Composable
fun MiniaturaDibujo(dibujo: Dibujo, modifier: Modifier = Modifier) {
    val mascara = dibujo.mascara
    if (mascara != null) {
        val img = remember(dibujo) { PintaMundoApp.imagenDe(256, mascara.aLado(256)).asImageBitmap() }
        Image(img, contentDescription = dibujo.nombre, modifier = modifier.aspectRatio(1f))
        return
    }
    Spacer(
        modifier.aspectRatio(1f).drawWithCache {
            val encaje = Encaje(size.minDimension.toInt().coerceAtLeast(1), dibujo)
            val ruta = Path()
            for (l in dibujo.lineas) {
                ruta.moveTo(encaje.x(l[0]), encaje.y(l[0]))
                for (k in 1 until l.size) ruta.lineTo(encaje.x(l[k]), encaje.y(l[k]))
            }
            val estilo = Stroke(encaje.grosor.coerceAtLeast(1.5f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind { drawPath(ruta, Color(Colores.LINEA), style = estilo) }
        },
    )
}

/** Miniatura guardada de una obra; si aún no existe, el dibujo en líneas. */
@Composable
fun MiniaturaObra(archivo: File, version: Long, dibujo: Dibujo?, modifier: Modifier = Modifier) {
    val imagen = produceState<android.graphics.Bitmap?>(null, archivo, version) {
        value = withContext(Dispatchers.IO) { if (archivo.exists()) BitmapFactory.decodeFile(archivo.path) else null }
    }.value
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White)) {
        if (imagen != null) {
            val bmp = remember(imagen) { imagen.asImageBitmap() }
            Image(bmp, contentDescription = dibujo?.nombre, modifier = Modifier.fillMaxSize())
        } else if (dibujo != null) {
            MiniaturaDibujo(dibujo, Modifier.fillMaxSize().padding(4.dp))
        }
    }
}

/** Avatares para los perfiles: se reconocen sin saber leer. */
val AVATARES = listOf("🐶", "🐱", "🦊", "🐻", "🐼", "🐸", "🐵", "🦁", "🐯", "🐨", "🐰", "🐷", "🦄", "🐙", "🐢", "🦋")

/** Icono de cada categoría de la biblioteca. */
val ICONO_CATEGORIA = mapOf(
    "Importados" to "📷", "Animales" to "🐾", "Comida" to "🍎", "Vehículos" to "🚗", "Naturaleza" to "🌳",
    "Cielo" to "☀️", "Casa" to "🏠", "Juguetes" to "🧸", "Música" to "🎵", "Ropa" to "👕", "Cosas" to "🎒",
    "Herramientas" to "🔨", "Ciudad" to "🏙️", "Deporte" to "⚽", "Caras" to "😊", "Personas" to "🧒",
    "Formas" to "⭐", "Fiestas" to "🎁", "Escenas" to "🖼️",
)
