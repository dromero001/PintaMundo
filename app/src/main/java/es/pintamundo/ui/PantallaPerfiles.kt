package es.pintamundo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.pintamundo.datos.Perfil
import es.pintamundo.logica.Grupo
import kotlin.random.Random

@Composable
fun PantallaPerfiles(
    perfiles: List<Perfil>,
    elegir: (Perfil) -> Unit,
    crear: (Perfil) -> Unit,
    abrirPadres: () -> Unit,
) {
    var creando by remember { mutableStateOf(false) }
    var pidiendoPadres by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "¿Quién va a pintar?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = { pidiendoPadres = true }) {
                Icon(Icons.Default.Lock, contentDescription = "Zona de padres")
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(perfiles, key = { it.id }) { p ->
                TarjetaPerfil(p.avatar, p.nombre) { elegir(p) }
            }
            item {
                Card(
                    onClick = { creando = true },
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.aspectRatio(0.85f),
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(64.dp))
                        Text(if (perfiles.isEmpty()) "Crear mi perfil" else "Nuevo", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }

    if (creando) DialogoPerfil(null, cerrar = { creando = false }, guardar = { crear(it); creando = false })
    if (pidiendoPadres) PreguntaPadres(cerrar = { pidiendoPadres = false }, acertada = { pidiendoPadres = false; abrirPadres() })
}

@Composable
private fun TarjetaPerfil(avatar: String, nombre: String, alPulsar: () -> Unit) {
    Card(
        onClick = alPulsar,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.aspectRatio(0.85f),
    ) {
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(avatar, fontSize = 72.sp)
            Text(nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

/** Crear o editar un perfil: nombre, edad y avatar. */
@Composable
fun DialogoPerfil(original: Perfil?, cerrar: () -> Unit, guardar: (Perfil) -> Unit) {
    var nombre by remember { mutableStateOf(original?.nombre ?: "") }
    var edad by remember { mutableIntStateOf(original?.edad ?: 4) }
    var avatar by remember { mutableStateOf(original?.avatar ?: AVATARES.random()) }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(if (original == null) "Nuevo perfil" else "Cambiar perfil") },
        text = {
            // Desplazable: con el teclado abierto en un móvil, el diálogo encoge y «Guardar» sigue a la vista.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    nombre, { nombre = it.take(20) }, label = { Text("Nombre") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Edad", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (e in 2..12) {
                        Circulo(e.toString() + if (e == 12) "+" else "", elegido = e == edad) { edad = e }
                    }
                }
                Text(Grupo.deEdad(edad).let { "Grupo ${it.letra}: ${it.descripcion.lowercase()}" }, style = MaterialTheme.typography.bodySmall)
                Text("Dibujo", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (a in AVATARES) Circulo(a, elegido = a == avatar, grande = true) { avatar = a }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nombre.isNotBlank(),
                onClick = {
                    val base = original ?: Perfil(nombre = "", edad = edad, avatar = avatar)
                    guardar(base.copy(nombre = nombre.trim(), edad = edad, avatar = avatar))
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = cerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun Circulo(texto: String, elegido: Boolean, grande: Boolean = false, alPulsar: () -> Unit) {
    val color = if (elegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
        Modifier.size(if (grande) 48.dp else 40.dp).clip(CircleShape).background(color)
            .border(BorderStroke(if (elegido) 3.dp else 0.dp, MaterialTheme.colorScheme.primary), CircleShape)
            .clickable(onClick = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            texto, fontSize = if (grande) 26.sp else 16.sp, fontWeight = FontWeight.Bold,
            color = if (elegido && !grande) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Pregunta para adultos antes de entrar en la zona de padres (una multiplicación). */
@Composable
fun PreguntaPadres(cerrar: () -> Unit, acertada: () -> Unit) {
    val a = remember { Random.nextInt(6, 10) }
    val b = remember { Random.nextInt(6, 10) }
    var respuesta by remember { mutableStateOf("") }
    var mal by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Zona de padres") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Para entrar, responde: ¿cuánto es $a × $b?")
                OutlinedTextField(
                    respuesta, { respuesta = it.filter(Char::isDigit).take(3); mal = false },
                    singleLine = true, isError = mal,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = { if (mal) Text("No es correcto") },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (respuesta.toIntOrNull() == a * b) acertada() else mal = true }) { Text("Entrar") }
        },
        dismissButton = { TextButton(onClick = cerrar) { Text("Cancelar") } },
    )
}
