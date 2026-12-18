package es.pintamundo.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.pintamundo.Casa
import es.pintamundo.PintaMundoApp
import es.pintamundo.logica.ALineas

/** Convertir una imagen en un dibujo para colorear. [conUrl]: solo desde la zona de padres. */
@Composable
fun PantallaImportar(casa: Casa, conUrl: Boolean, volver: () -> Unit) {
    val ctx = LocalContext.current
    val importacion by casa.importacion.collectAsState()
    val vista by casa.vistaImportacion.collectAsState()
    val importando by casa.importando.collectAsState()
    val guardando by casa.guardandoImportacion.collectAsState()
    var tipo by remember(importacion) { mutableStateOf(importacion?.sugerido ?: ALineas.Tipo.DIBUJO) }
    var detalle by remember(importacion) { mutableFloatStateOf(0.5f) }
    var nombre by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val fotoUri = remember { Exportar.uriParaFoto(ctx) }

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u: Uri? -> u?.let { casa.importarDe(it) } }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) casa.importarDe(fotoUri) }
    val archivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? -> u?.let { casa.importarDe(it) } }

    LaunchedEffect(importacion, tipo, detalle) { if (importacion != null) casa.convertir(tipo, detalle) }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text("Importar un dibujo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (importando) {
            CircularProgressIndicator()
            Text("Leyendo la imagen…")
        } else if (importacion == null) {
            Text(
                "Elige una imagen y se convertirá en un dibujo para colorear. Salen mejor los dibujos en blanco y " +
                    "negro (fichas para colorear, dibujos hechos a mano); las fotos en color se simplifican en manchas.",
                modifier = Modifier.widthIn(max = 520.dp),
            )
            Column(Modifier.widthIn(max = 360.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("🖼️ De la galería") }
                FilledTonalButton(onClick = { camara.launch(fotoUri) }, modifier = Modifier.fillMaxWidth()) { Text("📷 Hacer una foto") }
                FilledTonalButton(onClick = { archivo.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) { Text("📁 De un archivo") }
                if (conUrl) {
                    OutlinedTextField(
                        url, { url = it.trim() }, label = { Text("Dirección de una imagen (https://…)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth(),
                    )
                    FilledTonalButton(onClick = { casa.importarDeUrl(url) }, enabled = url.length > 8, modifier = Modifier.fillMaxWidth()) {
                        Text("🌐 Descargar de internet")
                    }
                }
            }
        } else {
            val imagen = remember(vista) { vista?.let { PintaMundoApp.imagenDe(ALineas.LADO, it) } }
            Box(Modifier.size(300.dp).clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                if (imagen == null) CircularProgressIndicator()
                else Image(imagen.asImageBitmap(), contentDescription = "Vista previa", modifier = Modifier.fillMaxSize())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tipo == ALineas.Tipo.DIBUJO, onClick = { tipo = ALineas.Tipo.DIBUJO }, label = { Text("✏️ Es un dibujo") })
                FilterChip(tipo == ALineas.Tipo.FOTO, onClick = { tipo = ALineas.Tipo.FOTO }, label = { Text("📷 Es una foto") })
            }
            Column(Modifier.widthIn(max = 360.dp).fillMaxWidth()) {
                Text("Nivel de detalle")
                Slider(detalle, { detalle = it }, valueRange = 0f..1f, steps = 9)
                OutlinedTextField(nombre, { nombre = it.take(30) }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { casa.importacion.value = null }) { Text("Otra imagen") }
                Button(onClick = { casa.guardarImportacion(nombre, volver) }, enabled = vista != null && !guardando) { Text("Guardar") }
            }
        }
    }
}
