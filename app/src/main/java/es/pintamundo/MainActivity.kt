package es.pintamundo

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.pintamundo.datos.Perfil
import es.pintamundo.logica.TamanoZona
import es.pintamundo.ui.Acciones
import es.pintamundo.ui.PantallaDibujos
import es.pintamundo.ui.PantallaImportar
import es.pintamundo.ui.PantallaPadres
import es.pintamundo.ui.PantallaPerfiles
import es.pintamundo.ui.PantallaPintar
import es.pintamundo.ui.TemaPintaMundo
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val casa: Casa by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TemaPintaMundo {
                Surface {
                    Box(Modifier.fillMaxSize()) {
                        Pantallas(casa)
                        val aviso by casa.aviso.collectAsStateWithLifecycle()
                        aviso?.let { texto ->
                            LaunchedEffect(texto) { delay(3500); casa.aviso.value = null }
                            Snackbar(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp)) { Text(texto) }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        casa.guardar()
    }
}

@Composable
private fun Pantallas(casa: Casa) {
    val pantalla by casa.pantalla.collectAsStateWithLifecycle()
    val perfiles by casa.perfiles.collectAsStateWithLifecycle()
    val obras by casa.obras.collectAsStateWithLifecycle()
    val areas by casa.areas.collectAsStateWithLifecycle()
    val abierto by casa.abierto.collectAsStateWithLifecycle()
    val importados by casa.importados.collectAsStateWithLifecycle()

    BackHandler(enabled = pantalla != Pantalla.Perfiles) { casa.atras() }

    when (val p = pantalla) {
        Pantalla.Perfiles -> PantallaPerfiles(
            perfiles,
            elegir = { casa.ir(Pantalla.Dibujos(it.id)) },
            crear = { casa.guardarPerfil(it) },
            abrirPadres = { casa.ir(Pantalla.Padres) },
        )
        is Pantalla.Dibujos -> {
            val perfil = perfiles.firstOrNull { it.id == p.perfilId }
            if (perfil == null) SinPerfil(perfiles) { casa.ir(Pantalla.Perfiles) }
            else PantallaDibujos(
                perfil, casa, areas, obras, importados.map { it.second },
                empezar = { d, t, n -> casa.ir(Pantalla.Pintar(perfil.id, d.id, t, null, n)) },
                seguir = { o ->
                    val t = TamanoZona.entries.firstOrNull { it.name == o.tamano } ?: TamanoZona.MUY_GRANDE
                    casa.ir(Pantalla.Pintar(perfil.id, o.dibujoId, t, o.id, o.porNumeros))
                },
                importar = { casa.ir(Pantalla.Importar(perfil.id)) },
            )
        }
        is Pantalla.Pintar -> {
            val perfil = perfiles.firstOrNull { it.id == p.perfilId }
            // Cargar sonidos y voz antes del primer toque (tardan un momento la primera vez).
            LaunchedEffect(perfil?.sonidos, perfil?.voz) {
                if (perfil?.sonidos == true) casa.prepararSonidos()
                if (perfil?.voz == true) casa.prepararVoz()
            }
            if (perfil == null) SinPerfil(perfiles) { casa.ir(Pantalla.Perfiles) }
            else PantallaPintar(
                abierto, perfil,
                Acciones(
                    preparar = { lado, mm -> casa.abrir(p, lado, mm) },
                    cambiado = { casa.guardar() },
                    atras = { casa.atras() },
                    terminar = { casa.cerrarDibujo(terminada = true) { casa.ir(Pantalla.Dibujos(perfil.id)) } },
                    usarColor = { casa.usarColor(perfil.id, it) },
                    sonar = { casa.sonidos.sonar(it) },
                    decir = { casa.voz.decir(it) },
                ),
            )
        }
        Pantalla.Padres -> PantallaPadres(
            perfiles, importados,
            atras = { casa.atras() },
            guardar = { casa.guardarPerfil(it) },
            borrar = { casa.borrarPerfil(it) },
            importar = { casa.ir(Pantalla.Importar(null)) },
            borrarImportado = { casa.borrarImportado(it) },
        )
        is Pantalla.Importar -> PantallaImportar(casa, conUrl = p.perfilId == null) { casa.atras() }
    }
}

/** El perfil de la pantalla ya no existe (o aún no se han leído los perfiles): volver a la lista cuando se sepa. */
@Composable
private fun SinPerfil(perfiles: List<Perfil>, volver: () -> Unit) {
    LaunchedEffect(perfiles) { if (perfiles.isNotEmpty()) volver() }
}

/** Versión de la app, para la zona de padres. */
fun versionDe(ctx: Context): String = runCatching {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
}.getOrNull() ?: ""
