package es.pintamundo.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.pintamundo.datos.Importado
import es.pintamundo.datos.Perfil
import es.pintamundo.logica.Dibujo
import es.pintamundo.logica.Grupo
import es.pintamundo.versionDe

/** Zona de padres: perfiles y sus ajustes, dibujos importados, fijar la app y créditos. */
@Composable
fun PantallaPadres(
    perfiles: List<Perfil>,
    importados: List<Pair<Importado, Dibujo>>,
    atras: () -> Unit,
    guardar: (Perfil) -> Unit,
    borrar: (Perfil) -> Unit,
    importar: () -> Unit,
    borrarImportado: (Importado) -> Unit,
) {
    val ctx = LocalContext.current
    var editando by remember { mutableStateOf<Perfil?>(null) }
    var borrando by remember { mutableStateOf<Perfil?>(null) }
    var borrandoImportado by remember { mutableStateOf<Importado?>(null) }
    var creditos by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = atras) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text("Zona de padres", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        Titulo("Perfiles")
        if (perfiles.isEmpty()) Text("Todavía no hay perfiles.")
        for (p in perfiles) {
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.avatar, fontSize = 32.sp)
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(p.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${p.edad} años · grupo ${p.grupo.letra}" + if (p.grupoElegido != null) " (elegido a mano)" else "")
                        }
                        IconButton(onClick = { editando = p }) { Icon(Icons.Default.Edit, contentDescription = "Cambiar") }
                        IconButton(onClick = { borrando = p }) { Icon(Icons.Default.Delete, contentDescription = "Borrar") }
                    }
                    Text("Opciones de:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(p.grupoElegido == null, onClick = { guardar(p.copy(grupoElegido = null)) }, label = { Text("Su edad") })
                        for (g in Grupo.entries) {
                            FilterChip(p.grupoElegido == g.letra, onClick = { guardar(p.copy(grupoElegido = g.letra)) }, label = { Text(g.letra) })
                        }
                    }
                    Interruptor("Sonidos", p.sonidos) { guardar(p.copy(sonidos = it)) }
                    Interruptor("Confeti al terminar", p.confeti) { guardar(p.copy(confeti = it)) }
                    Interruptor("Decir el nombre del color en voz alta", p.voz) { guardar(p.copy(voz = it)) }
                    Interruptor("Zurdo (herramientas al otro lado, en horizontal)", p.zurdo) { guardar(p.copy(zurdo = it)) }
                }
            }
        }

        Titulo("Qué cambia con cada grupo")
        for (g in Grupo.entries) {
            Text(
                "• ${g.letra} (${g.descripcion.lowercase()}): ${g.paleta.size} colores" + (if (g.espectro) " y cualquier otro" else "") +
                    "; zonas " + g.tamanos.joinToString(", ") { it.nombre.lowercase() } +
                    "; herramientas: " + g.herramientas.joinToString(", ") { it.nombre.lowercase() } +
                    (if (g.porNumeros) "; pintar por números" else "") + (if (g.importar) "; importar imágenes" else "") +
                    (g.maximoAreas?.let { "; dibujos sencillos (hasta $it áreas)" } ?: "; todos los dibujos") + ".",
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Titulo("Dibujos importados")
        Text("Desde aquí también se puede traer una imagen de internet poniendo su dirección. Es lo único para lo que la app usa internet.")
        FilledTonalButton(onClick = importar, modifier = Modifier.padding(vertical = 6.dp)) { Text("📷 Importar un dibujo") }
        for ((i, d) in importados) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                MiniaturaDibujo(d, Modifier.size(48.dp))
                Text(i.nombre, modifier = Modifier.weight(1f).padding(start = 8.dp))
                IconButton(onClick = { borrandoImportado = i }) { Icon(Icons.Default.Delete, contentDescription = "Borrar") }
            }
        }

        Titulo("Fijar la app en la pantalla")
        Text(
            "Para que el niño no pueda salir de PintaMundo. Para soltarla, mantén pulsados a la vez «Atrás» y " +
                "«Recientes» (o desliza y mantén, según el móvil); Android puede pedir el PIN.",
        )
        FilledTonalButton(onClick = { (ctx as? Activity)?.startLockTask() }, modifier = Modifier.padding(vertical = 6.dp)) {
            Text("📌 Fijar ahora")
        }

        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        Text(
            "PintaMundo ${versionDe(ctx)} · sin anuncios, sin compras y sin recoger datos. Solo usa internet para " +
                "importar una imagen desde una dirección (desde esta zona). Los dibujos y perfiles se guardan solo en este dispositivo.",
        )
        TextButton(onClick = { creditos = true }) { Text("Créditos y licencias de los dibujos") }
    }

    editando?.let { p -> DialogoPerfil(p, cerrar = { editando = null }, guardar = { guardar(it); editando = null }) }
    borrando?.let { p ->
        AlertDialog(
            onDismissRequest = { borrando = null },
            title = { Text("¿Borrar el perfil de ${p.nombre}?") },
            text = { Text("Se borrarán también todos sus dibujos. No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { borrar(p); borrando = null }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { borrando = null }) { Text("Cancelar") } },
        )
    }
    borrandoImportado?.let { i ->
        AlertDialog(
            onDismissRequest = { borrandoImportado = null },
            title = { Text("¿Borrar «${i.nombre}»?") },
            text = { Text("Se borrarán también los dibujos pintados sobre él.") },
            confirmButton = { TextButton(onClick = { borrarImportado(i); borrandoImportado = null }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { borrandoImportado = null }) { Text("Cancelar") } },
        )
    }
    if (creditos) Creditos { creditos = false }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

@Composable
private fun Interruptor(texto: String, valor: Boolean, cambiar: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(texto, modifier = Modifier.weight(1f))
        Switch(valor, cambiar)
    }
}

@Composable
private fun Creditos(cerrar: () -> Unit) {
    val ctx = LocalContext.current
    val texto = remember {
        val l = { n: String -> ctx.assets.open("licencias/$n").bufferedReader().use { it.readText() } }
        "Los iconos de la biblioteca están hechos a partir de dos colecciones libres, redibujados con líneas más " +
            "gruesas para colorear; las escenas son composiciones propias de esos iconos. Los sonidos los genera la " +
            "propia app.\n\n" + l("tabler.txt") + "\n\n" + l("lucide.txt")
    }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Créditos") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(texto, style = MaterialTheme.typography.bodySmall) } },
        confirmButton = { TextButton(onClick = cerrar) { Text("Cerrar") } },
    )
}
