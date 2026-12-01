package pe.edu.upeu.megafarma.app.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.domain.repository.AuthRepository
import pe.edu.upeu.megafarma.app.domain.usecase.IniciarSesionUseCase
import kotlin.time.TimeSource

/* Estado de la pantalla de login (UiState). */
data class LoginUiState(
    val usuario: String = "",
    val clave: String = "",
    val servidor: String = "",
    val verServidor: Boolean = false,
    val cargando: Boolean = false,
    val error: String? = null,
    val solicitud: String? = null,
    val solicitaCodigo: Boolean = false,
    val codigo: String = "",
    val segundosCodigo: Long? = null
)

/*
 * MVVM: la pantalla solo dibuja el estado y avisa los eventos;
 * el ViewModel decide que hacer y actualiza el estado (StateFlow).
 */
class LoginViewModel(
    private val iniciarSesion: IniciarSesionUseCase,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(LoginUiState(servidor = auth.servidor))
    val estado: StateFlow<LoginUiState> = _estado.asStateFlow()
    private var espera: Job? = null
    private var contadorCodigo: Job? = null

    fun cambiarUsuario(valor: String) = _estado.update { it.copy(usuario = valor, error = null) }
    fun cambiarClave(valor: String) = _estado.update { it.copy(clave = valor, error = null) }
    fun cambiarServidor(valor: String) = _estado.update { it.copy(servidor = valor, error = null) }
    fun alternarServidor() = _estado.update { it.copy(verServidor = !it.verServidor) }

    fun ingresar() {
        val actual = _estado.value
        if (actual.cargando || actual.solicitud != null) return
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val resultado = iniciarSesion(actual.usuario, actual.clave, actual.servidor)) {
                // Al guardar la sesion, App cambia sola a la pantalla principal.
                is Resultado.Exito -> {
                    val datos = resultado.datos
                    _estado.update {
                        it.copy(cargando = false, clave = "", solicitud = datos.solicitud,
                            error = if (datos.estado == "OCUPADO") "Ya hay una solicitud reciente. Intenta de nuevo en unos minutos." else null)
                    }
                    if (datos.solicitud != null) consultarTraspaso()
                }
                is Resultado.Error -> _estado.update { it.copy(cargando = false, error = resultado.mensaje) }
            }
        }
    }

    fun cambiarCodigo(valor: String) = _estado.update {
        it.copy(codigo = valor.filter { c -> c in '0'..'9' }.take(6), error = null)
    }

    fun volverAlLogin() {
        espera?.cancel()
        detenerContador()
        _estado.update {
            it.copy(solicitud = null, solicitaCodigo = false, codigo = "", segundosCodigo = null,
                cargando = false, error = null)
        }
    }

    fun consultarTraspaso(enviarCodigo: Boolean = false) {
        val inicio = _estado.value
        val solicitud = inicio.solicitud ?: return
        if (espera?.isActive == true) return
        if (enviarCodigo && (inicio.codigo.length != 6 || inicio.segundosCodigo == 0L)) return
        espera = viewModelScope.launch {
            _estado.update { it.copy(cargando = enviarCodigo, error = null) }
            do {
                val resultado = auth.continuarTraspaso(inicio.servidor.trim().trimEnd('/'), solicitud,
                    inicio.codigo.takeIf { enviarCodigo })
                when (resultado) {
                    is Resultado.Error -> {
                        _estado.update { it.copy(cargando = false, error = resultado.mensaje) }
                        return@launch
                    }
                    is Resultado.Exito -> when (resultado.datos.estado) {
                        "PENDIENTE" -> delay(3_000)
                        "CODIGO", "CODIGO_INVALIDO" -> {
                            resultado.datos.codigoRestanteMs?.let(::iniciarContador)
                            _estado.update {
                                it.copy(cargando = false, solicitaCodigo = true,
                                    error = if (resultado.datos.estado == "CODIGO_INVALIDO") "El código no coincide." else null)
                            }
                            return@launch
                        }
                        else -> {
                            detenerContador()
                            _estado.update { it.copy(cargando = false, solicitud = null, solicitaCodigo = false, codigo = "",
                                segundosCodigo = null,
                                error = when (resultado.datos.estado) {
                                    "RECHAZADA" -> "La solicitud fue rechazada."
                                    "VENCIDA" -> if (inicio.solicitaCodigo) "El código venció. Inicia sesión nuevamente."
                                        else "La solicitud venció. Inicia sesión nuevamente."
                                    null -> null
                                    else -> "La solicitud venció. Inicia sesión nuevamente."
                                }) }
                            return@launch
                        }
                    }
                }
            } while (_estado.value.solicitud == solicitud && !enviarCodigo)
            _estado.update { it.copy(cargando = false) }
        }
    }

    private fun iniciarContador(restanteMs: Long) {
        if (contadorCodigo != null) return
        val recibido = TimeSource.Monotonic.markNow()
        contadorCodigo = viewModelScope.launch {
            while (true) {
                val restante = (restanteMs - recibido.elapsedNow().inWholeMilliseconds).coerceAtLeast(0)
                _estado.update { it.copy(segundosCodigo = (restante + 999) / 1_000) }
                if (restante == 0L) return@launch
                delay((restante - 1) % 1_000 + 1)
            }
        }
    }

    private fun detenerContador() {
        contadorCodigo?.cancel()
        contadorCodigo = null
    }
}
