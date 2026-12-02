@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package pe.edu.upeu.megafarma.app.core

/*
 * PARA ESTUDIAR · CANAL ENTRE VENTANAS (BroadcastChannel)
 * BroadcastChannel es una API del navegador: todas las ventanas y pestanas del MISMO
 * origen que abren un canal con el mismo nombre reciben los mensajes que las otras envian
 * (la ventana que envia no recibe su propio mensaje). No necesita servidor ni internet.
 *
 * Mensajes (texto JSON con un campo "tipo"):
 *  - "estado":   la caja envia el EstadoPantallaCliente para que la otra ventana lo dibuje.
 *  - "presente": la pantalla del cliente avisa cada 2 s que sigue abierta.
 *  - "cerrada":  la pantalla del cliente avisa que se esta cerrando.
 *
 * Interop Kotlin/Wasm: las funciones con js("...") ejecutan JavaScript; los parametros
 * de Kotlin (incluidas las lambdas) se usan en el JS por su mismo nombre.
 */

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val NOMBRE_CANAL = "megafarma-pantalla-cliente"
private const val AVISO_MS = 2_000
private const val SIN_AVISO_MS = 5_000.0

@Serializable
private data class MensajeCanal(val tipo: String, val estado: EstadoPantallaCliente? = null)

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

actual fun crearCanalPantallaCliente(): CanalPantallaCliente =
    if (broadcastChannelDisponible()) CanalPantallaClienteWeb() else CanalPantallaClienteVacio()

private class CanalPantallaClienteWeb : CanalPantallaCliente {
    override val disponible: Boolean = true

    private val _pantallaAbierta = MutableStateFlow(false)
    override val pantallaAbierta: StateFlow<Boolean> = _pantallaAbierta.asStateFlow()

    /* Lo ultimo publicado: se reenvia cuando la pantalla del cliente recien se abre. */
    private var ultimoEstado: EstadoPantallaCliente? = null
    private var ultimoAviso = 0.0
    private var alRecibirEstado: ((EstadoPantallaCliente) -> Unit)? = null

    private val canal: JsAny = abrirCanal(NOMBRE_CANAL) { texto -> recibir(texto) }

    init {
        // Lado del vendedor: si la otra ventana deja de avisar, se da por cerrada.
        cadaCierto(AVISO_MS) {
            if (_pantallaAbierta.value && ahora() - ultimoAviso > SIN_AVISO_MS) _pantallaAbierta.value = false
        }
    }

    private fun recibir(texto: String) {
        val mensaje = try {
            json.decodeFromString<MensajeCanal>(texto)
        } catch (_: Exception) {
            return // un mensaje que no entendemos se ignora
        }
        when (mensaje.tipo) {
            "estado" -> mensaje.estado?.let { estado -> alRecibirEstado?.invoke(estado) }
            "presente" -> {
                ultimoAviso = ahora()
                if (!_pantallaAbierta.value) {
                    _pantallaAbierta.value = true
                    // La pantalla recien abierta aun no sabe nada: se le envia lo actual
                    // (salvo un "Gracias" viejo: ese ya paso).
                    ultimoEstado?.takeIf { it.fase != FasePantallaCliente.PAGADA }?.let { enviar(MensajeCanal("estado", it)) }
                }
            }
            "cerrada" -> _pantallaAbierta.value = false
        }
    }

    private fun enviar(mensaje: MensajeCanal) = enviarTexto(canal, json.encodeToString(mensaje))

    override fun publicar(estado: EstadoPantallaCliente) {
        ultimoEstado = estado
        enviar(MensajeCanal("estado", estado))
    }

    override fun escuchar(onEstado: (EstadoPantallaCliente) -> Unit) {
        alRecibirEstado = onEstado
        // Lado del cliente: avisa ahora, luego cada 2 s, y tambien al cerrar la ventana.
        enviar(MensajeCanal("presente"))
        cadaCierto(AVISO_MS) { enviar(MensajeCanal("presente")) }
        alCerrarVentana { enviar(MensajeCanal("cerrada")) }
    }

    override fun abrirPantalla() = abrirVentanaCliente(RUTA_PANTALLA_CLIENTE)
}

// ---------- JavaScript ----------

private fun broadcastChannelDisponible(): Boolean = js("typeof BroadcastChannel !== 'undefined'")

private fun abrirCanal(nombre: String, alMensaje: (String) -> Unit): JsAny = js("""
    (() => {
        const canal = new BroadcastChannel(nombre);
        canal.onmessage = evento => alMensaje(String(evento.data));
        return canal;
    })()
""")

private fun enviarTexto(canal: JsAny, texto: String): Unit = js("canal.postMessage(texto)")

private fun ahora(): Double = js("Date.now()")

private fun cadaCierto(ms: Int, accion: () -> Unit): Unit = js("{ setInterval(() => accion(), ms); }")

private fun alCerrarVentana(accion: () -> Unit): Unit = js("{ window.addEventListener('pagehide', () => accion()); }")

/*
 * window.open con el mismo nombre ("pantallaCliente") reutiliza la ventana si ya existe.
 * "popup" pide una ventana aparte (sin pestanas) que se puede arrastrar al segundo monitor.
 */
private fun abrirVentanaCliente(ruta: String): Unit = js("""
    {
        const url = window.location.href.split('#')[0] + '#' + ruta;
        const ventana = window.open(url, 'pantallaCliente', 'popup');
        if (ventana) ventana.focus();
    }
""")
