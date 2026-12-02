package pe.edu.upeu.megafarma.app.presentation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pe.edu.upeu.megafarma.app.AuthFalso
import pe.edu.upeu.megafarma.app.ClientesFalso
import pe.edu.upeu.megafarma.app.ProductosFalso
import pe.edu.upeu.megafarma.app.UsuariosFalso
import pe.edu.upeu.megafarma.app.VentasFalso
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.domain.model.Cliente
import pe.edu.upeu.megafarma.app.domain.model.DatosCliente
import pe.edu.upeu.megafarma.app.domain.model.DatosProducto
import pe.edu.upeu.megafarma.app.domain.model.DatosUsuario
import pe.edu.upeu.megafarma.app.domain.model.MedioPago
import pe.edu.upeu.megafarma.app.domain.model.Periodo
import pe.edu.upeu.megafarma.app.domain.model.Producto
import pe.edu.upeu.megafarma.app.domain.model.TipoComprobante
import pe.edu.upeu.megafarma.app.domain.usecase.IniciarSesionUseCase
import pe.edu.upeu.megafarma.app.domain.usecase.RegistrarVentaUseCase
import pe.edu.upeu.megafarma.app.presentation.login.LoginViewModel
import pe.edu.upeu.megafarma.app.presentation.productos.FiltroEstado
import pe.edu.upeu.megafarma.app.presentation.productos.ProductosViewModel
import pe.edu.upeu.megafarma.app.presentation.usuarios.UsuariosViewModel
import pe.edu.upeu.megafarma.app.presentation.ventas.ItemCarrito
import pe.edu.upeu.megafarma.app.presentation.ventas.NuevaVentaUiState
import pe.edu.upeu.megafarma.app.presentation.ventas.NuevaVentaViewModel
import pe.edu.upeu.megafarma.app.presentation.ventas.PagoEditable
import pe.edu.upeu.megafarma.app.presentation.ventas.VentasViewModel
import pe.edu.upeu.megafarma.app.productoDePrueba
import pe.edu.upeu.megafarma.app.usuarioDePrueba
import pe.edu.upeu.megafarma.app.ventaDePrueba
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun preparar() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun limpiar() = Dispatchers.resetMain()

    // ---------- ProductosViewModel ----------

    @Test
    fun productos_carga_la_pagina_y_expone_el_error() = runTest(dispatcher) {
        val repo = ProductosFalso()
        val vm = ProductosViewModel(repo)

        vm.cargar()
        advanceUntilIdle()

        assertFalse(vm.estado.value.cargando)
        assertEquals(1, vm.estado.value.productos.size)
        assertEquals(1, vm.estado.value.totalPaginas)
        assertEquals(1L, vm.estado.value.totalElementos)
        assertEquals(listOf("", false, false, 0, 10), repo.ultimaPagina)

        repo.pagina = Resultado.Error("Sin conexión")
        vm.cargar()
        advanceUntilIdle()

        assertEquals("Sin conexión", vm.estado.value.error)
        assertFalse(vm.estado.value.cargando)
    }

    @Test
    fun productos_filtra_y_pagina() = runTest(dispatcher) {
        val repo = ProductosFalso()
        val vm = ProductosViewModel(repo)
        vm.cargar()
        advanceUntilIdle()

        vm.filtrar(FiltroEstado.DESACTIVADOS)
        advanceUntilIdle()
        assertEquals(listOf("", true, true, 0, 10), repo.ultimaPagina)

        vm.paginaSiguiente()
        advanceUntilIdle()
        assertEquals(0, vm.estado.value.pagina)

        repo.pagina = Resultado.Exito(
            pe.edu.upeu.megafarma.app.domain.model.Pagina(listOf(productoDePrueba()), 0, 3, 25)
        )
        vm.cargar()
        advanceUntilIdle()
        vm.paginaSiguiente()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.pagina)

        vm.paginaAnterior()
        advanceUntilIdle()
        assertEquals(0, vm.estado.value.pagina)
    }

    @Test
    fun productos_espera_antes_de_buscar_al_escribir() = runTest(dispatcher) {
        val repo = ProductosFalso()
        val vm = ProductosViewModel(repo)
        vm.cargar()
        advanceUntilIdle()

        vm.cambiarTexto("para")
        advanceTimeBy(349)
        assertEquals("", repo.ultimaPagina.first())

        advanceUntilIdle()
        assertEquals("para", vm.estado.value.texto)
        assertEquals("para", repo.ultimaPagina.first())
    }

    @Test
    fun productos_abre_el_formulario_y_carga_categorias() = runTest(dispatcher) {
        val repo = ProductosFalso()
        val vm = ProductosViewModel(repo)

        vm.abrirFormulario()
        advanceUntilIdle()
        assertTrue(vm.estado.value.formularioAbierto)
        assertNull(vm.estado.value.editando)
        assertEquals(1, vm.estado.value.categorias.size)

        vm.cerrarFormulario()
        assertFalse(vm.estado.value.formularioAbierto)

        vm.abrirEditar(productoDePrueba())
        assertTrue(vm.estado.value.formularioAbierto)
        assertEquals("P001", vm.estado.value.editando?.codigo)
    }

    @Test
    fun productos_guarda_y_avisa() = runTest(dispatcher) {
        val repo = ProductosFalso()
        val vm = ProductosViewModel(repo)
        val datos = DatosProducto("P002", "Ibuprofeno", null, null, null, 3.0, 5, false, 2)

        vm.guardar(datos)
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("registrado correctamente"))
        assertFalse(vm.estado.value.formularioAbierto)

        vm.abrirEditar(productoDePrueba())
        vm.guardar(datos)
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("actualizado"))

        repo.guardado = Resultado.Error("Código repetido")
        vm.guardar(datos)
        advanceUntilIdle()
        assertEquals("Código repetido", vm.estado.value.errorFormulario)
    }

    @Test
    fun productos_desactiva_reactiva_y_cierra_avisos() = runTest(dispatcher) {
        val repo = ProductosFalso()
        val vm = ProductosViewModel(repo)
        val producto = productoDePrueba()

        vm.pedirDesactivar(producto)
        assertEquals(producto, vm.estado.value.porDesactivar)
        vm.cancelarDesactivar()
        assertNull(vm.estado.value.porDesactivar)

        vm.confirmarDesactivar()
        advanceUntilIdle()
        assertNull(vm.estado.value.porDesactivar)

        vm.pedirDesactivar(producto)
        vm.confirmarDesactivar()
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("desactivado"))

        repo.desactivado = Resultado.Error("No se pudo")
        vm.pedirDesactivar(producto)
        vm.confirmarDesactivar()
        advanceUntilIdle()
        assertTrue(vm.estado.value.avisoEsError)

        vm.reactivar(producto)
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("reactivado"))

        repo.activado = Resultado.Error("No se pudo reactivar")
        vm.reactivar(producto)
        advanceUntilIdle()
        assertTrue(vm.estado.value.avisoEsError)

        vm.cerrarAviso()
        assertNull(vm.estado.value.aviso)
    }

    // ---------- VentasViewModel ----------

    @Test
    fun ventas_valida_las_fechas_antes_de_consultar() = runTest(dispatcher) {
        val repo = VentasFalso()
        val vm = VentasViewModel(repo)

        vm.buscar()
        advanceUntilIdle()
        assertEquals("Mes actual", vm.estado.value.filtroAplicado)

        vm.cambiarDesde("2026-11-17")
        advanceUntilIdle()
        assertEquals("Día 2026-11-17", vm.estado.value.filtroAplicado)

        vm.cambiarHasta("2026-11-30")
        advanceUntilIdle()
        assertEquals("Del 2026-11-17 al 2026-11-30", vm.estado.value.filtroAplicado)

        vm.cambiarDesde("17/11/2026")
        advanceUntilIdle()
        assertTrue(vm.estado.value.error!!.contains("AAAA-MM-DD"))

        vm.cambiarDesde("2026-12-01")
        vm.cambiarHasta("2026-11-01")
        advanceUntilIdle()
        assertTrue(vm.estado.value.error!!.contains("posterior"))
    }

    @Test
    fun ventas_limpiar_y_paginar() = runTest(dispatcher) {
        val repo = VentasFalso()
        val vm = VentasViewModel(repo)

        vm.cambiarDesde("2026-11-01")
        vm.cambiarHasta("2026-11-30")
        advanceUntilIdle()

        vm.limpiar()
        advanceUntilIdle()
        assertEquals("", vm.estado.value.desde)
        assertEquals("", vm.estado.value.hasta)

        repo.listado = Resultado.Exito(
            pe.edu.upeu.megafarma.app.domain.model.PaginaVentas(listOf(ventaDePrueba()), 0, 2, 15)
        )
        vm.cargar()
        advanceUntilIdle()
        vm.paginaSiguiente()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.pagina)

        vm.paginaAnterior()
        advanceUntilIdle()
        assertEquals(0, vm.estado.value.pagina)
    }

    @Test
    fun ventas_consulta_el_detalle_actualizado() = runTest(dispatcher) {
        val repo = VentasFalso()
        val vm = VentasViewModel(repo)

        vm.seleccionar(ventaDePrueba())
        advanceUntilIdle()
        assertEquals("B001-00000001", vm.estado.value.seleccionada?.numero)
        assertFalse(vm.estado.value.cargandoDetalle)

        repo.detalle = Resultado.Error("Venta no encontrada")
        vm.seleccionar(ventaDePrueba())
        advanceUntilIdle()
        assertEquals("Venta no encontrada", vm.estado.value.errorAnular)

        vm.seleccionar(null)
        assertNull(vm.estado.value.seleccionada)
    }

    @Test
    fun ventas_abre_el_comprobante_y_su_xml() = runTest(dispatcher) {
        val repo = VentasFalso()
        val vm = VentasViewModel(repo)

        vm.abrirComprobante(ventaDePrueba())
        advanceUntilIdle()
        assertTrue(vm.estado.value.verComprobante)
        assertEquals("B001-00000006", vm.estado.value.comprobante?.numero)

        vm.verXml(ventaDePrueba())
        advanceUntilIdle()
        assertEquals("<xml/>", vm.estado.value.xml)

        vm.cerrarXml()
        assertNull(vm.estado.value.xml)
        vm.cerrarComprobante()
        assertFalse(vm.estado.value.verComprobante)

        repo.comprobanteResultado = Resultado.Error("Comprobante no disponible")
        repo.xmlResultado = Resultado.Error("XML no disponible")
        vm.abrirComprobante(ventaDePrueba())
        advanceUntilIdle()
        assertEquals("Comprobante no disponible", vm.estado.value.errorComprobante)
        vm.verXml(ventaDePrueba())
        advanceUntilIdle()
        assertEquals("XML no disponible", vm.estado.value.errorComprobante)
    }

    @Test
    fun ventas_pide_motivo_y_anula() = runTest(dispatcher) {
        val repo = VentasFalso()
        val vm = VentasViewModel(repo)

        vm.pedirConfirmacion("  ")
        assertTrue(vm.estado.value.errorAnular!!.contains("motivo"))
        assertFalse(vm.estado.value.confirmandoAnulacion)

        vm.pedirConfirmacion("Error de digitación")
        assertTrue(vm.estado.value.confirmandoAnulacion)
        vm.cancelarConfirmacion()
        assertFalse(vm.estado.value.confirmandoAnulacion)

        vm.anular(ventaDePrueba(), "Error de digitación")
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("anulada"))
        assertNull(vm.estado.value.seleccionada)

        repo.anulacion = Resultado.Error("No se puede anular")
        vm.anular(ventaDePrueba(), "Error")
        advanceUntilIdle()
        assertEquals("No se puede anular", vm.estado.value.errorAnular)
        vm.cerrarAviso()
        assertNull(vm.estado.value.aviso)
    }

    // ---------- NuevaVentaUiState (logica pura) ----------

    @Test
    fun nueva_venta_calcula_totales_y_vuelto() {
        val carrito = listOf(ItemCarrito(productoDePrueba(precio = 2.50), 2))
        val base = NuevaVentaUiState(carrito = carrito)

        assertEquals(5.0, base.total)

        val exacto = base.copy(pagos = listOf(PagoEditable(1, MedioPago.EFECTIVO, "")))
        assertEquals(5.0, exacto.pagosAEnviar.single().monto)

        val conVuelto = base.copy(pagos = listOf(PagoEditable(1, MedioPago.EFECTIVO, "10")))
        assertEquals(5.0, conVuelto.vuelto)
        assertEquals(0.0, conVuelto.falta)
        assertTrue(conVuelto.listoParaCobrar)

        val incompleto = base.copy(pagos = listOf(PagoEditable(1, MedioPago.EFECTIVO, "3")))
        assertEquals(2.0, incompleto.falta)
        assertFalse(incompleto.listoParaCobrar)

        val mixto = base.copy(
            pagos = listOf(
                PagoEditable(1, MedioPago.YAPE, "3", referencia = "OP-1234"),
                PagoEditable(2, MedioPago.EFECTIVO, "2")
            )
        )
        assertEquals(listOf(MedioPago.PLIN), mixto.mediosLibres)
        assertEquals(0.0, mixto.falta)
        assertTrue(mixto.listoParaCobrar)

        // Sin N.° de operacion de Yape (o con menos de 4 caracteres) no se puede cobrar.
        val sinOperacion = mixto.copy(pagos = mixto.pagos.map { it.copy(referencia = "12") })
        assertFalse(sinOperacion.operacionesCompletas)
        assertFalse(sinOperacion.listoParaCobrar)
    }

    @Test
    fun nueva_venta_detecta_exceso_sin_efectivo_y_medios_libres() {
        val carrito = listOf(ItemCarrito(productoDePrueba(precio = 2.50), 1))
        val exceso = NuevaVentaUiState(
            carrito = carrito,
            pagos = listOf(PagoEditable(1, MedioPago.YAPE, "3"))
        )
        assertTrue(exceso.excesoSinEfectivo)
        assertFalse(exceso.listoParaCobrar)

        val sinProductos = NuevaVentaUiState(
            pagos = listOf(PagoEditable(1, MedioPago.EFECTIVO, "3"))
        )
        assertFalse(sinProductos.puedeAgregarPago)
        assertEquals(listOf(MedioPago.YAPE, MedioPago.PLIN), sinProductos.mediosLibres)

        val vacio = NuevaVentaUiState()
        assertEquals(0.0, vacio.total)
        assertEquals(0.0, vacio.faltaEscrita)
        assertEquals(1, vacio.pagos.size)
    }

    // ---------- NuevaVentaViewModel ----------

    @Test
    fun nueva_venta_busca_productos_y_respeta_el_stock() = runTest(dispatcher) {
        val productos = ProductosFalso()
        val vm = NuevaVentaViewModel(productos, ClientesFalso(), RegistrarVentaUseCase(VentasFalso()), VentasFalso())

        vm.cargar()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.resultados.size)

        vm.cambiarTexto("para")
        advanceTimeBy(299)
        assertEquals("", productos.ultimaBusqueda?.first ?: "")
        advanceUntilIdle()
        assertEquals("para", vm.estado.value.texto)
        assertEquals("para", productos.ultimaBusqueda?.first)

        val producto = productoDePrueba(stock = 2)
        vm.agregar(producto)
        vm.agregar(producto)
        vm.agregar(producto)
        assertEquals(2, vm.estado.value.carrito.single().cantidad)
        assertTrue(vm.estado.value.error!!.contains("Solo hay 2"))

        vm.cambiarCantidad(producto, -1)
        assertEquals(1, vm.estado.value.carrito.single().cantidad)

        vm.cambiarCantidad(producto, -1)
        assertTrue(vm.estado.value.carrito.isEmpty())

        vm.cambiarCantidad(producto, +1)
        vm.quitar(producto)
        assertTrue(vm.estado.value.carrito.isEmpty())
    }

    @Test
    fun nueva_venta_elige_cliente_y_comprobante() = runTest(dispatcher) {
        val clientes = ClientesFalso()
        val vm = NuevaVentaViewModel(ProductosFalso(), clientes, RegistrarVentaUseCase(VentasFalso()), VentasFalso())

        vm.abrirClientes()
        advanceUntilIdle()
        assertTrue(vm.estado.value.dialogoCliente)

        vm.cambiarTextoCliente("ana")
        advanceUntilIdle()
        assertEquals("ana", clientes.ultimoTexto)

        vm.elegirCliente(Cliente(3, "RUC", "20123456789", "Botica", null))
        assertFalse(vm.estado.value.dialogoCliente)
        assertEquals(TipoComprobante.FACTURA, vm.estado.value.tipoComprobante)

        vm.elegirCliente(null)
        assertEquals(TipoComprobante.BOLETA, vm.estado.value.tipoComprobante)

        clientes.creado = Resultado.Exito(Cliente(3, "DNI", "12345678", "Ana", null))
        vm.registrarCliente(DatosCliente("DNI", "12345678", "Ana", null))
        advanceUntilIdle()
        assertEquals("Ana", vm.estado.value.cliente?.nombre)

        clientes.creado = Resultado.Error("DNI duplicado")
        vm.registrarCliente(DatosCliente("DNI", "12345678", "Ana", null))
        advanceUntilIdle()
        assertEquals("DNI duplicado", vm.estado.value.errorCliente)

        vm.cerrarClientes()
        assertFalse(vm.estado.value.dialogoCliente)
    }

    @Test
    fun nueva_venta_administra_los_pagos() = runTest(dispatcher) {
        val vm = NuevaVentaViewModel(ProductosFalso(), ClientesFalso(), RegistrarVentaUseCase(VentasFalso()), VentasFalso())
        vm.cambiarCantidad(productoDePrueba(precio = 2.50), +1)

        vm.agregarPago()
        assertEquals(2, vm.estado.value.pagos.size)
        assertEquals(MedioPago.YAPE, vm.estado.value.pagos.last().medio)
        assertEquals("2.50", vm.estado.value.pagos.last().monto.replace(',', '.'))

        vm.cambiarMonto(vm.estado.value.pagos.last().id, "1,50")
        assertEquals("1.50", vm.estado.value.pagos.last().monto)

        vm.cambiarMonto(vm.estado.value.pagos.last().id, "1.234")
        assertEquals("1.50", vm.estado.value.pagos.last().monto)

        vm.quitarPago(vm.estado.value.pagos.last().id)
        assertEquals(1, vm.estado.value.pagos.size)

        vm.quitarPago(vm.estado.value.pagos.single().id)
        assertEquals(1, vm.estado.value.pagos.size)
        assertEquals(MedioPago.EFECTIVO, vm.estado.value.pagos.single().medio)
    }

    @Test
    fun nueva_venta_registra_y_carga_el_comprobante() = runTest(dispatcher) {
        val ventas = VentasFalso()
        val vm = NuevaVentaViewModel(ProductosFalso(), ClientesFalso(), RegistrarVentaUseCase(ventas), ventas)
        vm.cambiarCantidad(productoDePrueba(precio = 2.50), +1)
        vm.cambiarMonto(1, "10")

        vm.registrar()
        advanceUntilIdle()

        assertFalse(vm.estado.value.registrando)
        assertTrue(vm.estado.value.carrito.isEmpty())
        assertEquals("B001-00000001", vm.estado.value.ventaRegistrada?.numero)
        assertEquals("B001-00000006", vm.estado.value.comprobante?.numero)

        vm.verXml()
        advanceUntilIdle()
        assertEquals("<xml/>", vm.estado.value.xml)
        vm.cerrarXml()
        assertNull(vm.estado.value.xml)

        vm.cerrarVenta()
        assertNull(vm.estado.value.ventaRegistrada)

        ventas.registro = Resultado.Error("Stock insuficiente")
        vm.cambiarCantidad(productoDePrueba(precio = 2.50), +1)
        vm.registrar()
        advanceUntilIdle()
        assertEquals("Stock insuficiente", vm.estado.value.error)

        vm.cerrarError()
        assertNull(vm.estado.value.error)
    }

    @Test
    fun nueva_venta_no_registra_dos_veces_seguidas() = runTest(dispatcher) {
        val ventas = VentasFalso()
        val vm = NuevaVentaViewModel(ProductosFalso(), ClientesFalso(), RegistrarVentaUseCase(ventas), ventas)
        vm.cambiarCantidad(productoDePrueba(precio = 2.50), +1)

        vm.registrar()
        vm.registrar()
        advanceUntilIdle()

        assertEquals(1, vm.estado.value.ventaRegistrada?.id)
    }

    // ---------- UsuariosViewModel ----------

    @Test
    fun usuarios_carga_y_pagina() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        val vm = UsuariosViewModel(repo)

        vm.cargar()
        advanceUntilIdle()
        assertEquals(listOf("", 0, 10), repo.ultimaLista)
        assertEquals(1, vm.estado.value.usuarios.size)

        repo.listado = Resultado.Error("Sin permiso")
        vm.cargar()
        advanceUntilIdle()
        assertEquals("Sin permiso", vm.estado.value.error)

        repo.listado = Resultado.Exito(
            pe.edu.upeu.megafarma.app.domain.model.Pagina(listOf(usuarioDePrueba()), 0, 3, 25)
        )
        vm.cargar()
        advanceUntilIdle()
        vm.paginaSiguiente()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.pagina)

        vm.paginaAnterior()
        advanceUntilIdle()
        assertEquals(0, vm.estado.value.pagina)
    }

    @Test
    fun usuarios_busca_con_retraso_y_abre_el_formulario() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        val vm = UsuariosViewModel(repo)

        vm.buscar("ana")
        advanceTimeBy(349)
        assertTrue(repo.ultimaLista.isEmpty())
        advanceUntilIdle()
        assertEquals("ana", vm.estado.value.texto)
        assertEquals("ana", repo.ultimaLista.first())

        vm.nuevo()
        assertEquals(0L, vm.estado.value.editando?.id)
        vm.editar(usuarioDePrueba())
        assertEquals("vendedor", vm.estado.value.editando?.username)
        vm.cerrarFormulario()
        assertNull(vm.estado.value.editando)
    }

    @Test
    fun usuarios_valida_los_datos_antes_de_guardar() = runTest(dispatcher) {
        val vm = UsuariosViewModel(UsuariosFalso())
        vm.nuevo()

        val valido = DatosUsuario("vendedor", "Ana", "Pérez", "12345678", "987654321", "ana@x.pe", "VENDEDOR")

        vm.guardar(valido.copy(nombres = " "))
        assertTrue(vm.estado.value.errorFormulario!!.contains("nombres"))
        vm.guardar(valido.copy(apellidos = ""))
        assertTrue(vm.estado.value.errorFormulario!!.contains("apellidos"))
        vm.guardar(valido.copy(dni = "123"))
        assertTrue(vm.estado.value.errorFormulario!!.contains("DNI"))
        vm.guardar(valido.copy(telefono = "123456789"))
        assertTrue(vm.estado.value.errorFormulario!!.contains("teléfono"))
        vm.guardar(valido.copy(correo = "correo"))
        assertTrue(vm.estado.value.errorFormulario!!.contains("correo"))
        vm.guardar(valido.copy(username = "ab"))
        assertTrue(vm.estado.value.errorFormulario!!.contains("usuario"))
    }

    @Test
    fun usuarios_guarda_muestra_la_temporal_y_avisa() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        val vm = UsuariosViewModel(repo)
        vm.nuevo()

        vm.guardar(DatosUsuario("vendedor", "Ana", "Pérez", "12345678", "987654321", "ana@x.pe", "VENDEDOR"))
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("creado"))
        assertNull(vm.estado.value.editando)

        repo.guardado = Resultado.Exito(usuarioDePrueba(temporal = "Temp1234"))
        vm.nuevo()
        vm.guardar(DatosUsuario("vendedor", "Ana", "Pérez", "12345678", "987654321", "ana@x.pe", "VENDEDOR"))
        advanceUntilIdle()
        assertEquals("Temp1234", vm.estado.value.temporal?.second)
        vm.cerrarTemporal()
        assertNull(vm.estado.value.temporal)

        repo.guardado = Resultado.Error("Usuario repetido")
        vm.nuevo()
        vm.guardar(DatosUsuario("vendedor", "Ana", "Pérez", "12345678", "987654321", "ana@x.pe", "VENDEDOR"))
        advanceUntilIdle()
        assertEquals("Usuario repetido", vm.estado.value.errorFormulario)
    }

    @Test
    fun usuarios_actualiza_si_el_formulario_tiene_id() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        val vm = UsuariosViewModel(repo)
        vm.editar(usuarioDePrueba(id = 5))

        vm.guardar(DatosUsuario("vendedor", "Ana", "Pérez", "12345678", "987654321", "ana@x.pe", "VENDEDOR"))
        advanceUntilIdle()

        assertEquals(5L, (repo.ultimoGuardado.first() as? Long))
        assertTrue(vm.estado.value.aviso!!.contains("actualizado"))
    }

    @Test
    fun usuarios_desactiva_restablece_y_avisa() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        val vm = UsuariosViewModel(repo)

        vm.pedirDesactivar(usuarioDePrueba())
        assertTrue(vm.estado.value.porDesactivar != null)
        vm.cancelarDesactivar()
        assertNull(vm.estado.value.porDesactivar)

        vm.pedirDesactivar(usuarioDePrueba(activo = true))
        vm.confirmarDesactivar()
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("desactivada"))

        vm.cambiarEstado(usuarioDePrueba(activo = false))
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("activada"))

        repo.estado = Resultado.Error("No se pudo")
        vm.cambiarEstado(usuarioDePrueba())
        advanceUntilIdle()
        assertTrue(vm.estado.value.avisoEsError)

        vm.pedirRestablecer(usuarioDePrueba())
        vm.cancelarRestablecer()
        assertNull(vm.estado.value.porRestablecer)

        vm.pedirRestablecer(usuarioDePrueba())
        vm.confirmarRestablecer()
        advanceUntilIdle()
        assertEquals("Temp1234", vm.estado.value.temporal?.second)

        repo.restablecido = Resultado.Error("No se pudo restablecer")
        vm.pedirRestablecer(usuarioDePrueba())
        vm.confirmarRestablecer()
        advanceUntilIdle()
        assertEquals("No se pudo restablecer", vm.estado.value.aviso)

        vm.cerrarAviso()
        assertNull(vm.estado.value.aviso)
    }

    @Test
    fun usuarios_confirmar_desactivar_sin_seleccion_no_hace_nada() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        val vm = UsuariosViewModel(repo)

        vm.confirmarDesactivar()
        vm.confirmarRestablecer()
        advanceUntilIdle()

        assertTrue(repo.ultimaLista.isEmpty())
        assertNull(vm.estado.value.aviso)
    }

    // ---------- LoginViewModel ----------

    @Test
    fun login_ingresa_y_limpia_la_clave() = runTest(dispatcher) {
        val auth = AuthFalso()
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.cambiarUsuario("  admin ")
        vm.cambiarClave("Admin123")
        vm.cambiarServidor("http://servidor/")
        vm.ingresar()
        advanceUntilIdle()

        assertFalse(vm.estado.value.cargando)
        assertEquals("", vm.estado.value.clave)
        assertNull(vm.estado.value.error)
        assertEquals(Triple("admin", "Admin123", "http://servidor"), auth.accesos.single())
    }

    @Test
    fun login_muestra_errores_y_estado_ocupado() = runTest(dispatcher) {
        val auth = AuthFalso()
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.ingresar()
        advanceUntilIdle()
        assertTrue(vm.estado.value.error!!.contains("Ingrese usuario"))

        vm.cambiarUsuario("admin")
        vm.cambiarClave("x")
        vm.cambiarServidor("servidor")
        vm.ingresar()
        advanceUntilIdle()
        assertTrue(vm.estado.value.error!!.contains("http://"))

        auth.acceso = Resultado.Error("Credenciales inválidas")
        vm.cambiarServidor("http://servidor")
        vm.ingresar()
        advanceUntilIdle()
        assertEquals("Credenciales inválidas", vm.estado.value.error)

        auth.acceso = Resultado.Exito(
            pe.edu.upeu.megafarma.app.domain.repository.ResultadoAcceso("OCUPADO", null)
        )
        vm.ingresar()
        advanceUntilIdle()
        assertTrue(vm.estado.value.error!!.contains("solicitud reciente"))
    }

    @Test
    fun login_alterna_servidor_y_filtra_el_codigo() = runTest(dispatcher) {
        val auth = AuthFalso()
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.alternarServidor()
        assertTrue(vm.estado.value.verServidor)

        vm.cambiarCodigo("12a34b56789")
        assertEquals("123456", vm.estado.value.codigo)

        vm.volverAlLogin()
        assertEquals("", vm.estado.value.codigo)
        assertNull(vm.estado.value.solicitud)
        assertFalse(vm.estado.value.solicitaCodigo)
    }

    @Test
    fun login_sin_solicitud_no_consulta_el_traspaso() = runTest(dispatcher) {
        val auth = AuthFalso()
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.consultarTraspaso()
        advanceUntilIdle()

        assertTrue(auth.traspasos.isEmpty())
    }
}
