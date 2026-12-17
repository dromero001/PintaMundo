package es.pintamundo.ui

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import es.pintamundo.Abierto
import es.pintamundo.datos.Perfil
import es.pintamundo.logica.ColorConNombre
import es.pintamundo.logica.Colores
import es.pintamundo.logica.Encaje
import es.pintamundo.logica.FormaSello
import es.pintamundo.logica.Grupo
import es.pintamundo.logica.Herramienta
import es.pintamundo.logica.PEGATINAS
import es.pintamundo.logica.Trazo
import es.pintamundo.pintar.Lienzo
import es.pintamundo.pintar.Sonidos
import kotlinx.coroutines.delay
import kotlin.random.Random

/** Lo que la pantalla de pintar necesita de fuera. */
class Acciones(
    val preparar: (ladoEnPantallaPx: Float, pixelesPorMm: Float) -> Unit,
    val cambiado: () -> Unit,
    val atras: () -> Unit,
    val terminar: () -> Unit,
    val usarColor: (Int) -> Unit,
    val sonar: (Sonidos.Cual) -> Unit,
    val decir: (String) -> Unit,
)

private val EMOJI_SELLO = mapOf(
    FormaSello.ESTRELLA to "⭐", FormaSello.CORAZON to "❤️", FormaSello.CIRCULO to "⚪", FormaSello.FLOR to "🌸",
    FormaSello.NUBE to "☁️", FormaSello.LUNA to "🌙", FormaSello.GOTA to "💧", FormaSello.ROMBO to "🔷",
)

/**
 * Pintar: el dibujo lo más grande posible; herramientas, opciones y colores alrededor (en horizontal, a los lados,
 * cambiados de lado en modo zurdo; en vertical, arriba y abajo, con la paleta plegada en los móviles).
 */
@Composable
fun PantallaPintar(abierto: Abierto?, perfil: Perfil, acciones: Acciones) {
    val grupo = perfil.grupo
    val numeros = abierto?.lienzo?.numeros
    val paleta: List<ColorConNombre> = numeros?.colores ?: grupo.paleta

    var herramienta by rememberSaveable { mutableStateOf(Herramienta.CUBO) }
    var anterior by rememberSaveable { mutableStateOf(Herramienta.CUBO) }
    var color by rememberSaveable { mutableIntStateOf(paleta.first().argb) }
    var nombreColor by rememberSaveable { mutableStateOf(paleta.first().nombre) }
    var grosor by rememberSaveable { mutableFloatStateOf(grupo.grosores[grupo.grosores.size / 2]) }
    var goma by rememberSaveable { mutableFloatStateOf(grupo.gomas[grupo.gomas.size / 2]) }
    var espejo by rememberSaveable { mutableIntStateOf(1) }
    var noSalirse by rememberSaveable { mutableStateOf(false) }
    var figura by rememberSaveable { mutableIntStateOf(0) }
    var pegatina by rememberSaveable { mutableIntStateOf(0) }
    var version by remember { mutableIntStateOf(0) }
    var celebrando by remember { mutableStateOf<ImageBitmap?>(null) }
    var confeti by remember { mutableStateOf(false) }
    var paletaAbierta by remember { mutableStateOf(false) }
    var espectro by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var escala by remember { mutableFloatStateOf(1f) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }

    // En pintar por números, el color elegido debe ser de los numerados.
    LaunchedEffect(numeros) {
        if (numeros != null && paleta.none { it.argb == color }) { color = paleta[0].argb; nombreColor = paleta[0].nombre }
    }
    LaunchedEffect(mensaje) { if (mensaje != null) { delay(1800); mensaje = null } }

    fun elegirColor(c: ColorConNombre) {
        color = c.argb
        nombreColor = c.nombre
        acciones.usarColor(c.argb)
        if (perfil.voz) acciones.decir(c.nombre)
        if (herramienta == Herramienta.GOMA || herramienta == Herramienta.CUENTAGOTAS) herramienta = anterior
    }

    fun celebrar() {
        val img = abierto?.lienzo?.imagen(512)?.asImageBitmap() ?: return
        if (perfil.sonidos) acciones.sonar(Sonidos.Cual.FANFARRIA)
        if (perfil.confeti) confeti = true
        celebrando = img
    }

    val herramientas = if (numeros != null) listOf(Herramienta.CUBO) else grupo.herramientas

    val barraSuperior = @Composable { vertical: Boolean ->
        BarraSuperior(
            vertical, abierto, version, zoom = escala > 1.01f,
            atras = acciones.atras,
            deshacer = { if (abierto?.lienzo?.deshacer() == true) { version++; acciones.cambiado() } },
            rehacer = { if (abierto?.lienzo?.rehacer() == true) { version++; acciones.cambiado() } },
            sinZoom = { escala = 1f; desplazamiento = Offset.Zero },
            terminar = { celebrar() },
        )
    }
    val selectorHerramientas = @Composable { vertical: Boolean ->
        SelectorHerramientas(herramientas, herramienta, vertical) { h ->
            if (h != Herramienta.GOMA && h != Herramienta.CUENTAGOTAS) anterior = h
            herramienta = h
        }
    }
    val opciones = @Composable { vertical: Boolean ->
        Opciones(
            vertical, grupo, herramienta, grosor, goma, espejo, noSalirse, figura, pegatina, color,
            cambiarGrosor = { grosor = it }, cambiarGoma = { goma = it },
            cambiarEspejo = { espejo = it }, cambiarNoSalirse = { noSalirse = it },
            cambiarFigura = { figura = it }, cambiarPegatina = { pegatina = it },
        )
    }

    val lamina = @Composable { modifier: Modifier ->
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val lado = maxOf(120.dp, min(maxWidth, maxHeight))
            Lamina(
                abierto, lado, version, escala, desplazamiento,
                preparar = acciones.preparar,
                transformar = { e, d -> escala = e; desplazamiento = d },
                herramienta = herramienta, color = color,
                nuevoTrazo = { x, y, limite ->
                    val g = if (herramienta == Herramienta.GOMA) goma else grosor
                    val fig = if (herramienta == Herramienta.PEGATINA) pegatina else figura
                    Trazo(herramienta, color, g, if (grupo.espejo) espejo else 1, if (noSalirse) limite else -1,
                        Random.nextInt(), fig, floatArrayOf(x, y))
                },
                cambio = { tipo ->
                    version++
                    acciones.cambiado()
                    if (perfil.sonidos && tipo != null) acciones.sonar(tipo)
                    if (abierto?.lienzo?.completo == true) celebrar()
                },
                otroNumero = { zonaColor ->
                    if (perfil.sonidos) acciones.sonar(Sonidos.Cual.UY)
                    mensaje = "Esa zona es la del número ${zonaColor + 1}"
                },
                cogerColor = { c ->
                    if (c != 0) {
                        val nombre = Colores.nombreParecido(c)
                        color = c; nombreColor = nombre
                        acciones.usarColor(c)
                        if (perfil.voz) acciones.decir(nombre)
                    }
                    herramienta = anterior
                },
            )
            mensaje?.let { m ->
                Text(
                    m, color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                        .background(Color(0xCC2B2B2B), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(6.dp)) {
        val horizontal = maxWidth > maxHeight
        val estrecho = if (horizontal) maxHeight < 480.dp else maxWidth < 600.dp
        val compacta = estrecho && paleta.size > 12
        val colores = @Composable { vertical: Boolean ->
            ZonaColores(
                paleta, color, nombreColor, numeros != null, vertical, compacta, grupo, perfil.coloresRecientes,
                elegir = { elegirColor(it) }, abrirPaleta = { paletaAbierta = true }, abrirEspectro = { espectro = true },
                disponible = if (vertical) maxHeight else maxWidth,
            )
        }
        if (horizontal) {
            val herramientasLado = @Composable {
                Row(Modifier.fillMaxHeight()) {
                    Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        barraSuperior(true)
                    }
                    Column(
                        Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        selectorHerramientas(true)
                        opciones(true)
                    }
                }
            }
            val coloresLado = @Composable { Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) { colores(true) } }
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (perfil.zurdo) coloresLado() else herramientasLado()
                lamina(Modifier.weight(1f).fillMaxHeight())
                if (perfil.zurdo) herramientasLado() else coloresLado()
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                barraSuperior(false)
                lamina(Modifier.weight(1f).fillMaxWidth())
                selectorHerramientas(false)
                opciones(false)
                colores(false)
            }
        }
    }

    if (paletaAbierta) {
        AlertDialog(
            onDismissRequest = { paletaAbierta = false },
            title = { Text("Colores") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Paleta(paleta, color, 6, 40.dp, 6.dp, false) { elegirColor(it); paletaAbierta = false }
                    if (grupo.espectro && numeros == null) {
                        TextButton(onClick = { paletaAbierta = false; espectro = true }) { Text("🌈 Más colores") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { paletaAbierta = false }) { Text("Cerrar") } },
        )
    }
    if (espectro) {
        Espectro(cerrar = { espectro = false }) { c ->
            espectro = false
            elegirColor(ColorConNombre(Colores.nombreParecido(c), c))
        }
    }
    celebrando?.let { img ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("¡Qué bonito, ${perfil.nombre}!", fontWeight = FontWeight.Bold) },
            text = {
                Image(img, contentDescription = "Tu dibujo", modifier = Modifier.size(260.dp).clip(RoundedCornerShape(16.dp)))
            },
            confirmButton = { TextButton(onClick = { celebrando = null; acciones.terminar() }) { Text("¡Hecho!") } },
            dismissButton = { TextButton(onClick = { celebrando = null }) { Text("Seguir pintando") } },
        )
    }
    if (confeti) Confeti { confeti = false }
}

@Composable
private fun BarraSuperior(
    vertical: Boolean, abierto: Abierto?, version: Int, zoom: Boolean,
    atras: () -> Unit, deshacer: () -> Unit, rehacer: () -> Unit, sinZoom: () -> Unit, terminar: () -> Unit,
) {
    @Suppress("UNUSED_VARIABLE") val v = version // releer los botones tras cada cambio
    val historia = abierto?.lienzo?.historia
    val tam = Modifier.size(52.dp)
    val contenido = @Composable {
        FilledTonalIconButton(onClick = atras, modifier = tam) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
        Spacer(Modifier.size(8.dp))
        FilledTonalIconButton(onClick = deshacer, enabled = historia?.puedeDeshacer == true, modifier = tam) {
            Icon(Icons.AutoMirrored.Filled.Undo, "Deshacer")
        }
        Spacer(Modifier.size(4.dp))
        FilledTonalIconButton(onClick = rehacer, enabled = historia?.puedeRehacer == true, modifier = tam) {
            Icon(Icons.AutoMirrored.Filled.Redo, "Rehacer")
        }
        if (zoom) {
            Spacer(Modifier.size(4.dp))
            FilledTonalIconButton(onClick = sinZoom, modifier = tam) { Icon(Icons.Default.ZoomOutMap, "Ver entero") }
        }
        Spacer(Modifier.size(8.dp))
        FilledIconButton(
            onClick = terminar, enabled = abierto != null, modifier = tam,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.tertiary),
        ) { Icon(Icons.Default.Check, "¡Terminado!") }
    }
    if (vertical) Column(horizontalAlignment = Alignment.CenterHorizontally) { contenido() }
    else Row(Modifier.height(58.dp), verticalAlignment = Alignment.CenterVertically) { contenido() }
}

@Composable
private fun BotonEmoji(emoji: String, etiqueta: String, elegido: Boolean, alPulsar: () -> Unit) {
    Column(
        Modifier.width(58.dp).clip(RoundedCornerShape(14.dp))
            .background(if (elegido) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = alPulsar).padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 26.sp)
        Text(etiqueta, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun SelectorHerramientas(lista: List<Herramienta>, elegida: Herramienta, vertical: Boolean, elegir: (Herramienta) -> Unit) {
    if (lista.size <= 1) return
    val contenido = @Composable {
        for (h in lista) BotonEmoji(h.icono, h.nombre.substringBefore(' '), h == elegida) { elegir(h) }
    }
    if (vertical) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { contenido() }
    else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) { contenido() }
}

/** Grosor, goma, espejo, «no salirse», forma del sello o pegatina, según la herramienta. */
@Composable
private fun Opciones(
    vertical: Boolean, grupo: Grupo, herramienta: Herramienta, grosor: Float, goma: Float, espejo: Int, noSalirse: Boolean,
    figura: Int, pegatina: Int, color: Int,
    cambiarGrosor: (Float) -> Unit, cambiarGoma: (Float) -> Unit, cambiarEspejo: (Int) -> Unit,
    cambiarNoSalirse: (Boolean) -> Unit, cambiarFigura: (Int) -> Unit, cambiarPegatina: (Int) -> Unit,
) {
    val contenido = @Composable {
        when {
            herramienta == Herramienta.GOMA -> for (g in grupo.gomas) Punto(g, g == goma, Color(0xFFBDBDBD)) { cambiarGoma(g) }
            herramienta == Herramienta.SELLO -> FormaSello.entries.forEachIndexed { i, f ->
                BotonEmoji(EMOJI_SELLO[f] ?: "⭐", f.nombre, i == figura) { cambiarFigura(i) }
            }
            herramienta == Herramienta.PEGATINA -> PEGATINAS.forEachIndexed { i, e -> BotonEmoji(e, "", i == pegatina) { cambiarPegatina(i) } }
            herramienta.esPincel && grupo.grosorLibre -> {
                Column(Modifier.width(if (vertical) 120.dp else 180.dp)) {
                    Text("Grosor", fontSize = 11.sp)
                    Slider(grosor, cambiarGrosor, valueRange = 3f..70f)
                }
            }
            herramienta.esPincel && grupo.grosores.size > 1 -> for (g in grupo.grosores) Punto(g, g == grosor, Color(color)) { cambiarGrosor(g) }
        }
        if ((herramienta.esPincel || herramienta == Herramienta.SELLO || herramienta == Herramienta.PEGATINA) && grupo.espejo) {
            BotonEmoji("🦋", if (espejo == 1) "Espejo" else "×$espejo", espejo > 1) {
                cambiarEspejo(when (espejo) { 1 -> 2; 2 -> 4; 4 -> 8; else -> 1 })
            }
        }
        if (herramienta.esPincel) BotonEmoji("🚧", "No salirse", noSalirse) { cambiarNoSalirse(!noSalirse) }
    }
    if (vertical) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) { contenido() }
    else Row(
        Modifier.horizontalScroll(rememberScrollState()).height(62.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) { contenido() }
}

/** Un círculo del tamaño de un grosor (escalado), para elegirlo. */
@Composable
private fun Punto(grosor: Float, elegido: Boolean, color: Color, alPulsar: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape)
            .background(if (elegido) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size((6 + grosor * 0.5f).coerceAtMost(46f).dp).clip(CircleShape).background(color).border(1.dp, Color(0x55000000), CircleShape))
    }
}

@Composable
private fun ZonaColores(
    paleta: List<ColorConNombre>, color: Int, nombre: String, conNumeros: Boolean, vertical: Boolean, compacta: Boolean,
    grupo: Grupo, recientes: List<Int>, elegir: (ColorConNombre) -> Unit, abrirPaleta: () -> Unit, abrirEspectro: () -> Unit,
    disponible: Dp,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        NombreDelColor(color, nombre, conNumeros, paleta)
        when {
            compacta -> {
                // Móvil: los colores recientes y los básicos en una fila, y el resto en una ventana.
                val fila = (recientes.mapNotNull { r -> paleta.firstOrNull { it.argb == r } ?: ColorConNombre(Colores.nombreParecido(r), r) } +
                    Colores.ARCOIRIS.mapNotNull { a -> paleta.firstOrNull { it.argb == a.argb } }).distinctBy { it.argb }.take(7)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in fila) Circulo(c, c.argb == color, 40.dp, null) { elegir(c) }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(Brush.sweepGradient(ARCOIRIS_BRUSH)).clickable(onClick = abrirPaleta),
                        contentAlignment = Alignment.Center,
                    ) { Text("+", fontSize = 24.sp, color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
            else -> {
                val columnas = when {
                    conNumeros -> if (vertical) 2 else paleta.size.coerceAtMost(10)
                    paleta.size <= 7 -> if (vertical) 2 else 7
                    else -> 6
                }
                val filas = (paleta.size + columnas - 1) / columnas
                val tam = if (vertical) min(if (paleta.size <= 10) 64.dp else 46.dp, (disponible - 90.dp) / filas - 6.dp)
                else min(if (paleta.size <= 10) 56.dp else 44.dp, (disponible - 24.dp) / columnas - 6.dp)
                Paleta(paleta, color, columnas, tam, 6.dp, conNumeros, elegir)
                if (grupo.espectro && !conNumeros) TextButton(onClick = abrirEspectro) { Text("🌈 Más colores") }
            }
        }
    }
}

private val ARCOIRIS_BRUSH = listOf(0xFFE53935, 0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA, 0xFFE53935).map { Color(it) }

@Composable
private fun NombreDelColor(color: Int, nombre: String, conNumeros: Boolean, paleta: List<ColorConNombre>) {
    val numero = if (conNumeros) paleta.indexOfFirst { it.argb == color }.takeIf { it >= 0 }?.let { "${it + 1} · " } ?: "" else ""
    Row(Modifier.height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(Color(color)).border(1.dp, Color.Gray, CircleShape))
        Text("  $numero" + nombre.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Paleta(
    colores: List<ColorConNombre>, elegido: Int, columnas: Int, circulo: Dp, hueco: Dp, conNumeros: Boolean,
    elegir: (ColorConNombre) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(hueco)) {
        for (fila in colores.indices.chunked(columnas)) {
            Row(horizontalArrangement = Arrangement.spacedBy(hueco)) {
                for (i in fila) Circulo(colores[i], colores[i].argb == elegido, circulo, if (conNumeros) "${i + 1}" else null) { elegir(colores[i]) }
            }
        }
    }
}

@Composable
private fun Circulo(c: ColorConNombre, sel: Boolean, tam: Dp, numero: String?, alPulsar: () -> Unit) {
    Box(
        Modifier.size(tam).clip(CircleShape).background(Color(c.argb))
            .border(if (sel) BorderStroke(4.dp, Color(0xFF2B2B2B)) else BorderStroke(1.dp, Color(0x55000000)), CircleShape)
            .clickable(onClick = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        val contraste = if (esClaro(c.argb)) Color(0xFF2B2B2B) else Color.White
        if (numero != null) Text(numero, color = contraste, fontWeight = FontWeight.Bold, fontSize = (tam.value * 0.38f).sp)
        else if (sel) Box(Modifier.size(tam / 4).clip(CircleShape).background(contraste))
    }
}

/** Elegir cualquier color: tono y luz con dos barras. */
@Composable
private fun Espectro(cerrar: () -> Unit, usar: (Int) -> Unit) {
    var tono by remember { mutableFloatStateOf(200f) }
    var luz by remember { mutableFloatStateOf(0.5f) }
    val c = Colores.desdeHsl(tono, 0.85f, luz)
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Más colores") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)).background(Color(c)))
                Text("Color", fontSize = 12.sp)
                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(
                    Brush.horizontalGradient((0..6).map { Color(Colores.desdeHsl(it * 60f, 0.85f, 0.5f)) }),
                ))
                Slider(tono, { tono = it }, valueRange = 0f..359f)
                Text("Claro u oscuro", fontSize = 12.sp)
                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(
                    Brush.horizontalGradient(listOf(Color(Colores.desdeHsl(tono, 0.85f, 0.12f)), Color(Colores.desdeHsl(tono, 0.85f, 0.5f)), Color(Colores.desdeHsl(tono, 0.85f, 0.92f)))),
                ))
                Slider(luz, { luz = it }, valueRange = 0.12f..0.92f)
            }
        },
        confirmButton = { TextButton(onClick = { usar(c) }) { Text("Usar este color") } },
        dismissButton = { TextButton(onClick = cerrar) { Text("Cancelar") } },
    )
}

/**
 * La lámina: capas del lienzo dibujadas con zoom y desplazamiento. Un dedo pinta (o rellena, o coge un color); dos
 * dedos acercan, alejan y mueven el dibujo.
 */
@Composable
private fun Lamina(
    abierto: Abierto?, lado: Dp, version: Int, escala: Float, desplazamiento: Offset,
    preparar: (Float, Float) -> Unit, transformar: (Float, Offset) -> Unit,
    herramienta: Herramienta, color: Int,
    nuevoTrazo: (x: Float, y: Float, limite: Int) -> Trazo,
    cambio: (Sonidos.Cual?) -> Unit, otroNumero: (Int) -> Unit, cogerColor: (Int) -> Unit,
) {
    val densidad = LocalDensity.current
    val metricas = LocalContext.current.resources.displayMetrics
    val ladoPx = with(densidad) { lado.toPx() }
    val haptica = LocalHapticFeedback.current
    // Píxeles por milímetro de esta pantalla (xdpi/ydpi son los reales; si el fabricante los da mal, la densidad).
    val pxPorMm = remember(metricas) {
        val real = (metricas.xdpi + metricas.ydpi) / 2
        (if (real / metricas.densityDpi in 0.7f..1.3f) real else metricas.densityDpi.toFloat()) / 25.4f
    }
    LaunchedEffect(abierto == null, ladoPx) { if (abierto == null && ladoPx > 0) preparar(ladoPx, pxPorMm) }

    Box(
        Modifier.size(lado).shadow(4.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        if (abierto == null) {
            CircularProgressIndicator()
            return@Box
        }
        val lienzo = abierto.lienzo
        val relleno = remember(lienzo) { lienzo.relleno.asImageBitmap() }
        val trazos = remember(lienzo) { lienzo.trazos.asImageBitmap() }
        val actual = remember(lienzo) { lienzo.actual.asImageBitmap() }
        val lineasImg = remember(lienzo) { lienzo.lineasImagen?.asImageBitmap() }
        val ruta = remember(lienzo, ladoPx) {
            val encaje = Encaje(ladoPx.toInt().coerceAtLeast(1), lienzo.dibujo)
            Path().apply {
                for (l in lienzo.dibujo.lineas) {
                    moveTo(encaje.x(l[0]), encaje.y(l[0]))
                    for (k in 1 until l.size) lineTo(encaje.x(l[k]), encaje.y(l[k]))
                }
            } to encaje.grosor
        }
        val pincelNumeros = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true } }
        val radioToque = (3f * pxPorMm * Lienzo.LADO / ladoPx).toInt() // 3 mm alrededor del dedo

        val h by rememberUpdatedState(herramienta)
        val c by rememberUpdatedState(color)
        val e by rememberUpdatedState(escala)
        val d by rememberUpdatedState(desplazamiento)
        val crear by rememberUpdatedState(nuevoTrazo)

        Canvas(
            Modifier.size(lado).clipToBounds().pointerInput(lienzo, ladoPx) {
                fun aLienzo(p: Offset): Offset = ((p - d) / e) * (Lienzo.LADO / ladoPx)
                awaitEachGesture {
                    val primero = awaitFirstDown(requireUnconsumed = false)
                    val inicio = primero.position
                    var dosDedos = false
                    var movido = false
                    var trazando = false
                    val herr = h
                    if (herr.esPincel || herr == Herramienta.SELLO || herr == Herramienta.PEGATINA) {
                        val p = aLienzo(inicio)
                        lienzo.empezar(crear(p.x, p.y, lienzo.areaEn(p.x, p.y, radioToque)))
                        trazando = true
                        cambio(null)
                    }
                    while (true) {
                        val ev = awaitPointerEvent()
                        val pulsados = ev.changes.filter { it.pressed }
                        if (pulsados.isEmpty()) break
                        if (pulsados.size >= 2) {
                            if (trazando) { lienzo.cancelar(); trazando = false; cambio(null) }
                            dosDedos = true
                            val zoom = ev.calculateZoom()
                            val pan = ev.calculatePan()
                            val centro = ev.calculateCentroid()
                            val nuevaE = (e * zoom).coerceIn(1f, 6f)
                            var nuevoD = centro - (centro - d) * (nuevaE / e) + pan
                            // Que el dibujo no se salga del recuadro.
                            nuevoD = Offset(
                                nuevoD.x.coerceIn(ladoPx * (1 - nuevaE), 0f),
                                nuevoD.y.coerceIn(ladoPx * (1 - nuevaE), 0f),
                            )
                            transformar(nuevaE, nuevoD)
                            ev.changes.forEach { it.consume() }
                        } else if (!dosDedos) {
                            val ch = pulsados[0]
                            if ((ch.position - inicio).getDistance() > viewConfiguration.touchSlop) movido = true
                            if (trazando && ch.positionChanged()) {
                                val p = aLienzo(ch.position)
                                lienzo.mover(p.x, p.y)
                                cambio(null)
                            }
                            ch.consume()
                        }
                    }
                    if (dosDedos) return@awaitEachGesture
                    if (trazando) {
                        lienzo.terminar()
                        cambio(if (herr == Herramienta.SELLO || herr == Herramienta.PEGATINA) Sonidos.Cual.PLIC else null)
                    } else if (!movido) {
                        val p = aLienzo(inicio)
                        when (herr) {
                            Herramienta.CUBO -> when (lienzo.tocarZona(p.x, p.y, c, radioToque)) {
                                Lienzo.Toque.PINTADA -> {
                                    haptica.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    cambio(Sonidos.Cual.POP)
                                }
                                Lienzo.Toque.OTRO_NUMERO -> {
                                    val z = lienzo.zonas.zonaEn(p.x.toInt(), p.y.toInt(), radioToque)
                                    lienzo.numeros?.let { n -> if (z >= 0) otroNumero(n.colorDeZona[z]) }
                                }
                                Lienzo.Toque.NADA -> Unit
                            }
                            Herramienta.CUENTAGOTAS -> cogerColor(lienzo.colorEn(p.x, p.y))
                            else -> Unit
                        }
                    }
                }
            },
        ) {
            @Suppress("UNUSED_VARIABLE") val v = version // redibujar tras cada cambio
            val dst = IntSize(size.width.toInt(), size.height.toInt())
            withTransform({
                translate(desplazamiento.x, desplazamiento.y)
                scale(escala, escala, Offset.Zero)
            }) {
                drawImage(relleno, IntOffset.Zero, IntSize(Lienzo.LADO, Lienzo.LADO), dstSize = dst, filterQuality = FilterQuality.Low)
                drawImage(trazos, IntOffset.Zero, IntSize(Lienzo.LADO_TRAZOS, Lienzo.LADO_TRAZOS), dstSize = dst, filterQuality = FilterQuality.Low)
                drawImage(actual, IntOffset.Zero, IntSize(Lienzo.LADO_TRAZOS, Lienzo.LADO_TRAZOS), dstSize = dst, filterQuality = FilterQuality.Low)
                if (lineasImg != null) {
                    drawImage(lineasImg, IntOffset.Zero, IntSize(Lienzo.LADO, Lienzo.LADO), dstSize = dst, filterQuality = FilterQuality.Low)
                } else {
                    // Un pelo más gruesas que en el lienzo de trabajo, para tapar el borde suavizado del relleno.
                    drawPath(ruta.first, Color(Colores.LINEA), style = Stroke(ruta.second * 1.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                // Pintar por números: el número de cada zona que aún no tiene su color.
                lienzo.numeros?.let { n ->
                    val k = size.width / Lienzo.LADO
                    for (z in 0 until lienzo.zonas.numZonas) {
                        if (n.acierta(z, lienzo.historia[z])) continue
                        val px = n.centro[z]
                        val r = n.radio[z] * k
                        pincelNumeros.textSize = (r * 1.1f).coerceIn(8f, size.width * 0.06f)
                        pincelNumeros.color = 0xFF555555.toInt()
                        val x = (px % Lienzo.LADO + 0.5f) * k
                        val y = (px / Lienzo.LADO + 0.5f) * k
                        val m = pincelNumeros.fontMetrics
                        drawContext.canvas.nativeCanvas.drawText("${n.colorDeZona[z] + 1}", x, y - (m.ascent + m.descent) / 2, pincelNumeros)
                    }
                }
            }
        }
    }
}

private fun esClaro(argb: Int): Boolean {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return 0.299 * r + 0.587 * g + 0.114 * b > 160
}
