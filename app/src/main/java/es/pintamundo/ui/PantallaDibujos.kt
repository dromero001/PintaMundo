package es.pintamundo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.pintamundo.Casa
import es.pintamundo.PintaMundoApp
import es.pintamundo.datos.Obra
import es.pintamundo.datos.Perfil
import es.pintamundo.logica.Dibujo
import es.pintamundo.logica.TamanoZona
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PantallaDibujos(
    perfil: Perfil,
    casa: Casa,
    areas: Map<String, Int>,
    obras: List<Obra>,
    importados: List<Dibujo>,
    empezar: (Dibujo, TamanoZona, Boolean) -> Unit,
    seguir: (Obra) -> Unit,
    importar: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as PintaMundoApp
    val ctx = LocalContext.current
    val grupo = perfil.grupo
    val biblioteca = casa.biblioteca
    var categoria by rememberSaveable { mutableStateOf<String?>(null) }
    var eligiendo by remember { mutableStateOf<Dibujo?>(null) }
    var viendo by remember { mutableStateOf<Obra?>(null) }
    var repitiendo by remember { mutableStateOf<Obra?>(null) }
    var pidiendoPadres by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Dibujos para su edad (hasta que se calcula la dificultad, todos). Los importados, siempre.
    val paraSuEdad = remember(biblioteca, areas, grupo, importados) {
        val max = grupo.maximoAreas
        importados + biblioteca.dibujos.filter { max == null || (areas[it.id] ?: 0) <= max }
    }
    val categorias = remember(paraSuEdad) {
        (listOf(Dibujo.CATEGORIA_IMPORTADOS) + biblioteca.categorias).filter { c -> paraSuEdad.any { it.categoria == c } }
    }
    val visibles = paraSuEdad.filter { categoria == null || it.categoria == categoria }
    val dibujoDe = { id: String -> casa.dibujo(id) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { casa.atras() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text(perfil.avatar, fontSize = 36.sp)
            Text(
                "  ${perfil.nombre}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (grupo.importar) FilledTonalButton(onClick = importar) { Text("📷 Importar") }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            if (obras.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Text("Mis dibujos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                            items(obras, key = { it.id }) { o ->
                                Box(Modifier.width(132.dp).clickable { viendo = o }) {
                                    MiniaturaObra(app.miniatura(o.id), o.actualizada, dibujoDe(o.dibujoId), Modifier.fillMaxWidth())
                                    if (o.terminada) Marca(Modifier.align(Alignment.TopEnd))
                                    if (o.porNumeros) Text("123", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                            .background(Color(0xCCFFFFFF), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(categoria == null, onClick = { categoria = null }, label = { Text("🎨 Todos", fontSize = 18.sp) }) }
                    items(categorias) { c ->
                        FilterChip(categoria == c, onClick = { categoria = c }, label = { Text("${ICONO_CATEGORIA[c] ?: ""} $c", fontSize = 18.sp) })
                    }
                }
            }
            items(visibles, key = { it.id }) { d ->
                Card(
                    onClick = {
                        if (grupo.tamanos.size == 1 && !grupo.porNumeros) empezar(d, grupo.tamanos[0], false) else eligiendo = d
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                ) {
                    MiniaturaDibujo(d, Modifier.fillMaxWidth().padding(10.dp))
                }
            }
        }
    }

    eligiendo?.let { d ->
        ElegirTamano(
            tamanos = grupo.tamanos, propuesto = grupo.tamanoInicial, porNumeros = grupo.porNumeros,
            cerrar = { eligiendo = null },
            elegir = { t, n -> eligiendo = null; empezar(d, t, n) },
        )
    }
    viendo?.let { o ->
        val nombre = dibujoDe(o.dibujoId)?.nombre ?: "Dibujo"
        AlertDialog(
            onDismissRequest = { viendo = null },
            title = { Text(nombre) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImagenObra(casa.imagenDe(o), o.actualizada, Modifier.size(240.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton(onClick = { viendo = null; seguir(o) }) { Text("🖍️ Seguir pintando") }
                        FilledTonalButton(onClick = { viendo = null; repitiendo = o }) { Text("▶️ Ver cómo lo pinté") }
                        FilledTonalButton(onClick = {
                            casa.imagenDe(o)?.let { casa.aviso.value = Exportar.guardarEnGaleria(ctx, it, nombre) }
                        }) { Text("💾 Guardar en el móvil") }
                        FilledTonalButton(onClick = {
                            pidiendoPadres = { casa.imagenDe(o)?.let { Exportar.compartir(ctx, it, nombre) } }
                        }) { Text("📤 Compartir") }
                        FilledTonalButton(onClick = {
                            pidiendoPadres = { casa.imagenDe(o)?.let { Exportar.imprimir(ctx, it, nombre) } }
                        }) { Text("🖨️ Imprimir") }
                        FilledTonalButton(onClick = { pidiendoPadres = { casa.borrarObra(o); viendo = null } }) { Text("🗑️ Borrar") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viendo = null }) { Text("Cerrar") } },
        )
    }
    repitiendo?.let { o ->
        Repeticion(dibujoDe(o.dibujoId)?.nombre ?: "", cargar = { casa.lienzoParaRepetir(o) }) { repitiendo = null }
    }
    pidiendoPadres?.let { accion ->
        PreguntaPadres(cerrar = { pidiendoPadres = null }, acertada = { pidiendoPadres = null; accion() })
    }
}

@Composable
private fun Marca(modifier: Modifier) {
    Box(
        modifier.padding(6.dp).size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Default.Check, contentDescription = "Terminado", tint = Color.White) }
}

@Composable
private fun ImagenObra(archivo: java.io.File?, version: Long, modifier: Modifier) {
    val img = produceState<android.graphics.Bitmap?>(null, archivo, version) {
        value = withContext(Dispatchers.IO) { archivo?.let { android.graphics.BitmapFactory.decodeFile(it.path) } }
    }.value
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) {
        if (img != null) Image(img.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        else Text("Aún sin imagen", textAlign = TextAlign.Center)
    }
}

/** Elegir el tamaño de las zonas (con un dibujito de cuadros de cada tamaño) y si se pinta por números. */
@Composable
private fun ElegirTamano(
    tamanos: List<TamanoZona>, propuesto: TamanoZona, porNumeros: Boolean,
    cerrar: () -> Unit, elegir: (TamanoZona, Boolean) -> Unit,
) {
    var numeros by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("¿Cómo de grandes las zonas?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in tamanos) {
                        Card(
                            onClick = { elegir(t, numeros) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (t == propuesto) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                            modifier = Modifier.width(96.dp),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Cuadricula(
                                    when (t) {
                                        TamanoZona.MUY_PEQUENA -> 5; TamanoZona.PEQUENA -> 4; TamanoZona.MEDIANA -> 3
                                        TamanoZona.GRANDE -> 2; TamanoZona.MUY_GRANDE -> 1
                                    },
                                    Modifier.size(48.dp),
                                )
                                Text(t.nombre, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                if (porNumeros) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🔢 Pintar por números", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Switch(numeros, { numeros = it })
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = cerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun Cuadricula(n: Int, modifier: Modifier) {
    val colores = listOf(Color(0xFFE53935), Color(0xFFFDD835), Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFF8E24AA))
    Canvas(modifier) {
        val c = size.width / n
        for (i in 0 until n) for (j in 0 until n) {
            drawRect(colores[(i * 2 + j) % colores.size], Offset(i * c, j * c), androidx.compose.ui.geometry.Size(c, c))
            drawRect(Color(0xFF2B2B2B), Offset(i * c, j * c), androidx.compose.ui.geometry.Size(c, c), style = Stroke(2f))
        }
    }
}
