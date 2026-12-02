package pe.edu.upeu.megafarma.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlinx.coroutines.delay
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.core.nuevaClave
import pe.edu.upeu.megafarma.app.core.observarSalidaAdmin
import pe.edu.upeu.megafarma.app.core.dejarDeObservarSalidaAdmin
import pe.edu.upeu.megafarma.app.data.remote.MegafarmaApi
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pe.edu.upeu.megafarma.app.data.local.AlmacenLocal
import pe.edu.upeu.megafarma.app.domain.repository.AuthRepository
import pe.edu.upeu.megafarma.app.presentation.login.LoginScreen
import pe.edu.upeu.megafarma.app.presentation.pantallacliente.PantallaCliente
import pe.edu.upeu.megafarma.app.presentation.navegacion.PantallaPrincipal
import pe.edu.upeu.megafarma.app.presentation.perfil.CambioPasswordObligatorioScreen
import pe.edu.upeu.megafarma.app.presentation.tema.MegafarmaTema

/*
 * Raiz de la interfaz, compartida por Android, iOS y Web.
 * Si no hay sesion muestra el login; si la hay, la pantalla principal.
 * Cuando el token vence, la sesion se cierra sola y vuelve al login.
 */
@Composable
fun App() {
    val almacen = koinInject<AlmacenLocal>()
    // Modo claro por defecto; la eleccion de cada dispositivo queda guardada.
    var oscuro by remember { mutableStateOf(almacen.leer(CLAVE_TEMA) == "oscuro") }

    MegafarmaTema(oscuro = oscuro) {
        val auth = koinInject<AuthRepository>()
        val scope = rememberCoroutineScope()
        val sesion by auth.sesion.collectAsState()
        val actual = sesion

        if (actual == null) {
            LoginScreen()
        } else {
            // Cada sesion tiene sus propios ViewModels: al cerrar sesion se descartan,
            // asi el siguiente usuario no ve lo que dejo el anterior (caja, filtros, formularios).
            if (actual.rol == "ADMIN") {
                AutorizacionAdmin(auth.servidor, actual.token)
            }
            val propietario = remember(actual.username, actual.token) { ViewModelsDeSesion() }
            DisposableEffect(propietario) { onDispose { propietario.viewModelStore.clear() } }
            val cerrarSesion: () -> Unit = { scope.launch { auth.cerrarSesion() } }

            CompositionLocalProvider(LocalViewModelStoreOwner provides propietario) {
                if (actual.debeCambiarPassword) {
                    CambioPasswordObligatorioScreen(actual, onCerrarSesion = cerrarSesion)
                } else {
                    PantallaPrincipal(
                        sesion = actual,
                        oscuro = oscuro,
                        onCambiarTema = {
                            oscuro = !oscuro
                            almacen.guardar(CLAVE_TEMA, if (oscuro) "oscuro" else "claro")
                        },
                        onCerrarSesion = cerrarSesion
                    )
                }
            }
        }
    }
}

@Composable
private fun AutorizacionAdmin(servidor: String, token: String) {
    val api = koinInject<MegafarmaApi>()
    val scope = rememberCoroutineScope()
    var solicitud by remember(token) { mutableStateOf<String?>(null) }
    var procesando by remember(token) { mutableStateOf(false) }
    var error by remember(token) { mutableStateOf<String?>(null) }
    val instancia = remember(token) { nuevaClave() }
    DisposableEffect(servidor, token, instancia) {
        observarSalidaAdmin(servidor, token, instancia)
        onDispose { dejarDeObservarSalidaAdmin() }
    }
    LaunchedEffect(token, instancia) {
        while (true) {
            if (!procesando) {
                val respuesta = api.avisoTraspaso(instancia)
                if (respuesta is Resultado.Exito && !procesando) solicitud = respuesta.datos.id
            }
            delay(5_000)
        }
    }
    solicitud?.let { id ->
        fun decidir(autorizar: Boolean) {
            if (procesando) return
            procesando = true
            error = null
            scope.launch {
                try {
                    when (val resultado = api.decidirTraspaso(id, autorizar)) {
                        is Resultado.Exito -> {
                            if (resultado.datos.estado == "ERROR_CORREO") {
                                error = "El correo no pudo enviarse. Puedes reintentar o rechazar la solicitud."
                            } else {
                                solicitud = null
                            }
                        }
                        is Resultado.Error -> error = resultado.mensaje
                    }
                } finally {
                    procesando = false
                }
            }
        }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Solicitud de inicio de sesión") },
            text = { Text(error ?: "Otro dispositivo solicita entrar como Admin. Si lo autorizas, tu sesión se cerrará cuando el otro dispositivo complete el ingreso.") },
            confirmButton = { Button(onClick = { decidir(true) }, enabled = !procesando) { Text("Autorizar") } },
            dismissButton = { TextButton(onClick = { decidir(false) }, enabled = !procesando) { Text("Rechazar") } }
        )
    }
}

/*
 * PARA ESTUDIAR · Raiz de la ventana que mira al cliente (solo web, ruta #pantalla-cliente).
 * No pide sesion ni muestra menu: solo la PantallaCliente con el tema que eligio la caja
 * (el tema se guarda en el almacen local, que ambas ventanas comparten).
 */
@Composable
fun AppPantallaCliente() {
    val almacen = koinInject<AlmacenLocal>()
    MegafarmaTema(oscuro = almacen.leer(CLAVE_TEMA) == "oscuro") {
        PantallaCliente()
    }
}

/* Contenedor de los ViewModels de una sesion; se limpia al cerrarla. */
private class ViewModelsDeSesion : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()
}

internal const val CLAVE_TEMA = "megafarma.tema"
