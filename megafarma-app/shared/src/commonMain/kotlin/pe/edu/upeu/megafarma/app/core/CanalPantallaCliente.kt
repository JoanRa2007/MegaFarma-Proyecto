package pe.edu.upeu.megafarma.app.core

/*
 * PARA ESTUDIAR · PANTALLA DEL CLIENTE (customer-facing display)
 * La caja la usa solo el vendedor, pero el cliente necesita ver lo que compra,
 * el total y el QR de Yape/Plin. En la web se abre una SEGUNDA ventana del navegador
 * (pensada para un monitor que mira al cliente) y las dos ventanas se hablan por un canal.
 *
 *  - commonMain solo conoce la interfaz CanalPantallaCliente: no sabe COMO viajan los mensajes.
 *  - Cada plataforma entrega su implementacion con expect/actual (crearCanalPantallaCliente):
 *      · Web (wasmJs): BroadcastChannel del navegador, mensajes en JSON.
 *      · Android e iOS: implementacion vacia (disponible = false), no hay segunda ventana.
 *  - El vendedor PUBLICA el estado; la pantalla del cliente lo ESCUCHA y lo dibuja.
 *  - Por el canal nunca viajan datos sensibles: ni cliente, ni vendedor, ni token.
 */

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/* Lo que se ve en la pantalla del cliente en cada momento de la venta. */
@Serializable
enum class FasePantallaCliente { INACTIVA, VENTA_EN_CURSO, COBRO_QR, PAGADA }

/* Un producto del carrito, solo con lo que el cliente necesita ver. */
@Serializable
data class ItemPantallaCliente(val nombre: String, val cantidad: Int, val subtotal: Double)

/*
 * Estado que publica la caja. @Serializable: se convierte a JSON para viajar
 * entre ventanas (el canal del navegador solo transporta datos simples).
 */
@Serializable
data class EstadoPantallaCliente(
    val items: List<ItemPantallaCliente> = emptyList(),
    val total: Double = 0.0,
    val fase: FasePantallaCliente = FasePantallaCliente.INACTIVA,
    /* "YAPE" o "PLIN" mientras se muestra el QR; null en las demas fases. */
    val medio: String? = null,
    /* Monto a cobrar con el QR (puede ser menor al total en un pago mixto). */
    val monto: Double = 0.0
)

interface CanalPantallaCliente {
    /* true solo donde existe una segunda ventana (la web). En Android e iOS es false. */
    val disponible: Boolean

    /*
     * true mientras la ventana del cliente esta abierta. La pantalla del cliente avisa
     * "estoy aqui" cada pocos segundos; si deja de avisar, se considera cerrada.
     */
    val pantallaAbierta: StateFlow<Boolean>

    /* Lado del vendedor: envia el estado a la pantalla del cliente. */
    fun publicar(estado: EstadoPantallaCliente)

    /* Lado del cliente: recibe cada estado publicado por la caja. */
    fun escuchar(onEstado: (EstadoPantallaCliente) -> Unit)

    /* Abre (o trae al frente) la ventana de la pantalla del cliente. */
    fun abrirPantalla()
}

/* Cada plataforma crea su canal (BroadcastChannel en la web, uno vacio en el celular). */
expect fun crearCanalPantallaCliente(): CanalPantallaCliente

/* Implementacion para plataformas sin segunda ventana: no hace nada. */
class CanalPantallaClienteVacio : CanalPantallaCliente {
    override val disponible: Boolean = false
    override val pantallaAbierta: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(false)
    override fun publicar(estado: EstadoPantallaCliente) = Unit
    override fun escuchar(onEstado: (EstadoPantallaCliente) -> Unit) = Unit
    override fun abrirPantalla() = Unit
}

/* Fragmento de la URL web que muestra la pantalla del cliente en lugar de la caja. */
const val RUTA_PANTALLA_CLIENTE = "pantalla-cliente"
