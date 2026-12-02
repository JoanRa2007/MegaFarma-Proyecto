package pe.edu.upeu.megafarma.app.presentation

/*
 * PARA ESTUDIAR · PRUEBA DE LA PANTALLA DEL CLIENTE
 * No se abre ninguna ventana: un canal FALSO guarda lo que la caja publica y
 * se comprueba que cada paso de la venta envie la fase correcta.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import pe.edu.upeu.megafarma.app.ClientesFalso
import pe.edu.upeu.megafarma.app.ProductosFalso
import pe.edu.upeu.megafarma.app.VentasFalso
import pe.edu.upeu.megafarma.app.core.CanalPantallaCliente
import pe.edu.upeu.megafarma.app.core.EstadoPantallaCliente
import pe.edu.upeu.megafarma.app.core.FasePantallaCliente
import pe.edu.upeu.megafarma.app.core.ItemPantallaCliente
import pe.edu.upeu.megafarma.app.domain.model.MedioPago
import pe.edu.upeu.megafarma.app.domain.model.PagoVenta
import pe.edu.upeu.megafarma.app.domain.usecase.RegistrarVentaUseCase
import pe.edu.upeu.megafarma.app.presentation.ventas.NuevaVentaViewModel
import pe.edu.upeu.megafarma.app.presentation.ventas.textoPago
import pe.edu.upeu.megafarma.app.productoDePrueba
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/* Canal falso: guarda cada estado publicado y simula si la otra ventana esta abierta. */
private class CanalFalso(abierta: Boolean = true) : CanalPantallaCliente {
    val publicados = mutableListOf<EstadoPantallaCliente>()
    var aperturas = 0
    override val disponible = true
    override val pantallaAbierta = MutableStateFlow(abierta)
    override fun publicar(estado: EstadoPantallaCliente) { publicados += estado }
    override fun escuchar(onEstado: (EstadoPantallaCliente) -> Unit) = Unit
    override fun abrirPantalla() { aperturas++ }
    val ultimo get() = publicados.last()
}

@OptIn(ExperimentalCoroutinesApi::class)
class PantallaClienteTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun preparar() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun limpiar() = Dispatchers.resetMain()

    private fun cajaCon(canal: CanalFalso, ventas: VentasFalso = VentasFalso()) =
        NuevaVentaViewModel(ProductosFalso(), ClientesFalso(), RegistrarVentaUseCase(ventas), ventas, canal)

    @Test
    fun el_carrito_se_ve_en_la_pantalla_del_cliente() = runTest(dispatcher) {
        val canal = CanalFalso()
        val vm = cajaCon(canal)
        advanceUntilIdle()
        assertEquals(FasePantallaCliente.INACTIVA, canal.ultimo.fase)

        val producto = productoDePrueba(precio = 2.50)
        vm.cambiarCantidad(producto, +1)
        vm.cambiarCantidad(producto, +1)
        advanceUntilIdle()

        assertEquals(FasePantallaCliente.VENTA_EN_CURSO, canal.ultimo.fase)
        assertEquals(5.0, canal.ultimo.total)
        assertEquals(2, canal.ultimo.items.single().cantidad)

        vm.abrirPantallaCliente()
        assertEquals(1, canal.aperturas)
    }

    @Test
    fun ver_qr_publica_el_cobro_y_cambiar_el_monto_lo_oculta() = runTest(dispatcher) {
        val canal = CanalFalso()
        val vm = cajaCon(canal)
        vm.cambiarCantidad(productoDePrueba(precio = 4.00), +1)
        val id = vm.estado.value.pagos.single().id
        vm.cambiarPago(id) { it.copy(medio = MedioPago.YAPE) }

        // Sin monto no hay QR que mostrar.
        vm.mostrarQr(id)
        assertNull(vm.estado.value.qrEnPantalla)

        vm.cambiarMonto(id, "4")
        vm.mostrarQr(id)
        advanceUntilIdle()
        assertEquals(FasePantallaCliente.COBRO_QR, canal.ultimo.fase)
        assertEquals("YAPE", canal.ultimo.medio)
        assertEquals(4.0, canal.ultimo.monto)

        // Escribir el N.° de operacion no quita el QR...
        vm.cambiarOperacion(id, "op 1234!")
        assertEquals("op1234", vm.estado.value.pagos.single().referencia)
        assertEquals(id, vm.estado.value.qrEnPantalla)

        // ...pero cambiar el monto si: el QR ya no corresponde.
        vm.cambiarMonto(id, "3")
        advanceUntilIdle()
        assertNull(vm.estado.value.qrEnPantalla)
        assertEquals(FasePantallaCliente.VENTA_EN_CURSO, canal.ultimo.fase)
    }

    @Test
    fun cobrar_publica_gracias_y_no_la_pisa_con_la_bienvenida() = runTest(dispatcher) {
        val canal = CanalFalso()
        val vm = cajaCon(canal)
        vm.cambiarCantidad(productoDePrueba(precio = 2.50), +1)
        val id = vm.estado.value.pagos.single().id
        vm.cambiarPago(id) { it.copy(medio = MedioPago.YAPE) }
        vm.cambiarMonto(id, "2.50")

        // Yape sin N.° de operacion: no se puede cobrar.
        assertFalse(vm.estado.value.listoParaCobrar)
        assertEquals(MedioPago.YAPE, vm.estado.value.pagoSinOperacion?.medio)

        vm.cambiarOperacion(id, "12345678")
        assertTrue(vm.estado.value.listoParaCobrar)

        vm.registrar()
        advanceUntilIdle()

        assertTrue(vm.estado.value.carrito.isEmpty())
        assertEquals(FasePantallaCliente.PAGADA, canal.ultimo.fase)
    }

    @Test
    fun cancelar_la_venta_vuelve_a_la_bienvenida() = runTest(dispatcher) {
        val canal = CanalFalso()
        val vm = cajaCon(canal)
        vm.cambiarCantidad(productoDePrueba(precio = 2.50), +1)
        advanceUntilIdle()
        assertEquals(FasePantallaCliente.VENTA_EN_CURSO, canal.ultimo.fase)

        vm.cancelarVenta()
        advanceUntilIdle()

        assertTrue(vm.estado.value.carrito.isEmpty())
        assertEquals(EstadoPantallaCliente(), canal.ultimo)
    }

    @Test
    fun el_estado_viaja_como_json_y_vuelve_igual() {
        val estado = EstadoPantallaCliente(
            items = listOf(ItemPantallaCliente("Paracetamol 500 mg", 2, 5.0)),
            total = 5.0, fase = FasePantallaCliente.COBRO_QR, medio = "PLIN", monto = 5.0
        )
        val texto = Json.encodeToString(EstadoPantallaCliente.serializer(), estado)
        assertEquals(estado, Json.decodeFromString(EstadoPantallaCliente.serializer(), texto))
    }

    @Test
    fun el_detalle_muestra_la_referencia_de_cada_pago() {
        assertEquals("Yape: S/ 10.00 · N.° de operación 12345678", textoPago(PagoVenta("YAPE", 10.0, "12345678")))
        assertEquals("Tarjeta: S/ 5.00 · terminada en 1234", textoPago(PagoVenta("TARJETA", 5.0, "1234")))
        assertEquals("Efectivo: S/ 2.00", textoPago(PagoVenta("EFECTIVO", 2.0, null)))
    }
}
