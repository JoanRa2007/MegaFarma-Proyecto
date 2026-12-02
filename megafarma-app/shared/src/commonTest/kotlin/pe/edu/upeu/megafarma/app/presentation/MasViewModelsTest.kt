package pe.edu.upeu.megafarma.app.presentation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pe.edu.upeu.megafarma.app.AuthFalso
import pe.edu.upeu.megafarma.app.InventarioFalso
import pe.edu.upeu.megafarma.app.ProductosFalso
import pe.edu.upeu.megafarma.app.ReportesFalso
import pe.edu.upeu.megafarma.app.UsuariosFalso
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.domain.model.DatosProducto
import pe.edu.upeu.megafarma.app.domain.model.GrupoReporte
import pe.edu.upeu.megafarma.app.domain.model.Pagina
import pe.edu.upeu.megafarma.app.domain.model.PaginaAuditoria
import pe.edu.upeu.megafarma.app.domain.model.Periodo
import pe.edu.upeu.megafarma.app.domain.repository.ResultadoAcceso
import pe.edu.upeu.megafarma.app.domain.usecase.IniciarSesionUseCase
import pe.edu.upeu.megafarma.app.domain.usecase.RegistrarEntradaUseCase
import pe.edu.upeu.megafarma.app.loteDePrueba
import pe.edu.upeu.megafarma.app.presentation.alertas.AlertasViewModel
import pe.edu.upeu.megafarma.app.presentation.alertas.colorNivel
import pe.edu.upeu.megafarma.app.presentation.alertas.textoNivel
import pe.edu.upeu.megafarma.app.presentation.bitacora.BitacoraViewModel
import pe.edu.upeu.megafarma.app.presentation.componentes.nombreBonito
import pe.edu.upeu.megafarma.app.presentation.componentes.porcentaje
import pe.edu.upeu.megafarma.app.presentation.componentes.recortarHoras
import pe.edu.upeu.megafarma.app.presentation.componentes.solesCorto
import pe.edu.upeu.megafarma.app.presentation.dashboard.DashboardViewModel
import pe.edu.upeu.megafarma.app.presentation.inicio.InicioViewModel
import pe.edu.upeu.megafarma.app.presentation.login.LoginViewModel
import pe.edu.upeu.megafarma.app.presentation.perfil.PerfilViewModel
import pe.edu.upeu.megafarma.app.presentation.productos.DialogoDetalle
import pe.edu.upeu.megafarma.app.presentation.productos.ProductoDetalleViewModel
import pe.edu.upeu.megafarma.app.presentation.reportes.ReportesViewModel
import pe.edu.upeu.megafarma.app.productoDePrueba
import pe.edu.upeu.megafarma.app.resumenVentasDePrueba
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MasViewModelsTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun preparar() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun limpiar() = Dispatchers.resetMain()

    // ---------- AlertasViewModel ----------

    @Test
    fun alertas_carga_stock_vencimientos_y_filtros() = runTest(dispatcher) {
        val inventario = InventarioFalso()
        inventario.minimo = Resultado.Exito(listOf())
        val vm = AlertasViewModel(inventario)

        vm.cargar()
        advanceUntilIdle()
        assertFalse(vm.estado.value.cargando)
        assertEquals(1, vm.estado.value.vencimientos.size)
        assertNull(vm.estado.value.error)

        inventario.minimo = Resultado.Error("Sin conexión")
        vm.cargar()
        advanceUntilIdle()
        assertEquals("Sin conexión", vm.estado.value.error)

        inventario.minimo = Resultado.Exito(emptyList())
        inventario.vencimientosResultado = Resultado.Error("Sin vencimientos")
        vm.cargar()
        advanceUntilIdle()
        assertEquals("Sin vencimientos", vm.estado.value.error)

        vm.mostrar(false)
        assertFalse(vm.estado.value.verVencimientos)
        vm.filtrarNivel("CRITICO")
        assertEquals("CRITICO", vm.estado.value.nivel)
        vm.buscar("lote")
        assertEquals("lote", vm.estado.value.texto)
    }

    @Test
    fun alertas_traduce_los_niveles() {
        assertEquals("Crítico", textoNivel("CRITICO"))
        assertEquals("Medio", textoNivel("MEDIO"))
        assertEquals("Bajo", textoNivel("BAJO"))
        assertEquals("Sin alerta", textoNivel(null))
        assertTrue(colorNivel("CRITICO") != colorNivel("BAJO"))
        assertTrue(colorNivel("MEDIO") != colorNivel("CRITICO"))
        assertTrue(colorNivel(null) != colorNivel("MEDIO"))
    }

    // ---------- BitacoraViewModel ----------

    @Test
    fun bitacora_carga_filtra_y_refresca() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        repo.bitacoraResultado = Resultado.Exito(
            PaginaAuditoria(listOf(registroDePrueba()), 0, 2, 25)
        )
        val vm = BitacoraViewModel(repo)

        vm.cargar()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.registros.size)
        assertEquals(25L, vm.estado.value.totalElementos)
        assertFalse(vm.estado.value.cargando)

        vm.filtrar("LOGIN")
        advanceUntilIdle()
        assertEquals("LOGIN", vm.estado.value.accion)

        vm.cambiarUsuario(" Admin.!-@# ")
        assertEquals("Admin.-", vm.estado.value.usuario)
        vm.refrescar()
        advanceUntilIdle()
        assertEquals("Admin.-", vm.estado.value.usuario)

        repo.bitacoraResultado = Resultado.Error("Sin permiso")
        vm.cargar()
        advanceUntilIdle()
        assertEquals("Sin permiso", vm.estado.value.error)

        vm.cargar(mostrarCarga = false)
        advanceUntilIdle()
        assertEquals("Sin permiso", vm.estado.value.error)
    }

    @Test
    fun bitacora_espera_400ms_antes_de_consultar() = runTest(dispatcher) {
        val repo = UsuariosFalso()
        val vm = BitacoraViewModel(repo)

        vm.cambiarUsuario("ana")
        advanceTimeBy(399)
        assertEquals("ana", vm.estado.value.usuario)

        vm.refrescar()
        advanceUntilIdle()
        assertEquals("ana", vm.estado.value.usuario)
    }

    // ---------- DashboardViewModel ----------

    @Test
    fun dashboard_carga_el_periodo_y_conserva_lo_anterior_si_falla() = runTest(dispatcher) {
        val reportes = ReportesFalso()
        val inventario = InventarioFalso()
        val vm = DashboardViewModel(reportes, inventario)

        vm.cargar(Periodo.MES)
        advanceUntilIdle()
        assertFalse(vm.estado.value.cargando)
        assertEquals(Periodo.MES, vm.estado.value.periodo)
        assertEquals("HOY", vm.estado.value.resumen?.periodo)
        assertEquals(1, vm.estado.value.alertas?.productosBajoMinimo)

        reportes.dashboardResultado = Resultado.Error("Sin datos")
        vm.cargar()
        advanceUntilIdle()
        assertEquals("Sin datos", vm.estado.value.error)
        assertEquals("HOY", vm.estado.value.resumen?.periodo)

        inventario.resumen = Resultado.Error("Sin inventario")
        reportes.dashboardResultado = Resultado.Exito(resumenVentasDePrueba())
        vm.cargar()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.alertas?.productosBajoMinimo)
    }

    // ---------- InicioViewModel ----------

    @Test
    fun inicio_carga_el_resumen_de_alertas() = runTest(dispatcher) {
        val inventario = InventarioFalso()
        val vm = InicioViewModel(inventario)

        vm.cargar()
        advanceUntilIdle()
        assertFalse(vm.estado.value.cargando)
        assertEquals(1, vm.estado.value.resumen?.productosBajoMinimo)

        inventario.resumen = Resultado.Error("Sin conexión")
        vm.cargar()
        advanceUntilIdle()
        assertEquals("Sin conexión", vm.estado.value.error)
    }

    // ---------- PerfilViewModel ----------

    @Test
    fun perfil_carga_y_valida_el_cambio_de_contrasena() = runTest(dispatcher) {
        val auth = AuthFalso()
        val vm = PerfilViewModel(auth)

        vm.cargar()
        advanceUntilIdle()
        assertEquals("vendedor", vm.estado.value.usuario?.username)

        auth.perfilResultado = Resultado.Error("Sesión vencida")
        vm.cargar()
        advanceUntilIdle()
        assertEquals("Sesión vencida", vm.estado.value.error)

        vm.cambiarPassword("", "Nueva123", "Nueva123")
        assertTrue(vm.estado.value.errorPassword!!.contains("actual"))
        vm.cambiarPassword("Admin123", "corta", "corta")
        assertTrue(vm.estado.value.errorPassword!!.contains("8"))
        vm.cambiarPassword("Admin123", "solamenteletras", "solamenteletras")
        assertTrue(vm.estado.value.errorPassword!!.contains("letra y un número"))
        vm.cambiarPassword("Admin123", "Nueva123", "Otra1234")
        assertTrue(vm.estado.value.errorPassword!!.contains("confirmación"))
        vm.cambiarPassword("Nueva123", "Nueva123", "Nueva123")
        assertTrue(vm.estado.value.errorPassword!!.contains("distinta"))

        vm.cambiarPassword("Admin123", "Nueva123", "Nueva123")
        advanceUntilIdle()
        assertEquals("Contraseña actualizada", vm.estado.value.aviso)
        assertEquals(1, vm.estado.value.guardados)

        auth.cambioPassword = Resultado.Error("La actual no coincide")
        vm.cambiarPassword("Admin123", "Nueva123", "Nueva123")
        advanceUntilIdle()
        assertEquals("La actual no coincide", vm.estado.value.errorPassword)

        vm.cerrarAviso()
        assertNull(vm.estado.value.aviso)
    }

    // ---------- ProductoDetalleViewModel ----------

    @Test
    fun detalle_carga_stock_y_abre_los_dialogos() = runTest(dispatcher) {
        val vm = ProductoDetalleViewModel(InventarioFalso(), ProductosFalso(), RegistrarEntradaUseCase(InventarioFalso()))
        val producto = productoDePrueba()

        vm.iniciar(producto)
        advanceUntilIdle()
        assertFalse(vm.estado.value.cargando)
        assertEquals(150, vm.estado.value.stock?.stockDisponible)

        vm.iniciar(producto)
        advanceUntilIdle()
        assertEquals(producto, vm.estado.value.producto)

        vm.abrirEntrada()
        assertEquals(DialogoDetalle.Entrada, vm.estado.value.dialogo)
        vm.cerrarDialogo()
        assertNull(vm.estado.value.dialogo)

        vm.abrirBaja(loteDePrueba())
        assertTrue(vm.estado.value.dialogo is DialogoDetalle.Baja)

        vm.abrirEditar()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.categorias.size)
        assertEquals(DialogoDetalle.Editar, vm.estado.value.dialogo)
    }

    @Test
    fun detalle_sin_producto_no_consulta_ni_guarda() = runTest(dispatcher) {
        val vm = ProductoDetalleViewModel(InventarioFalso(), ProductosFalso(), RegistrarEntradaUseCase(InventarioFalso()))

        vm.cargarStock()
        advanceUntilIdle()
        assertNull(vm.estado.value.stock)

        vm.registrarEntrada("L-1", "2027-01-31", "10", "2.5")
        vm.guardarProducto(DatosProducto("P001", "Paracetamol", null, null, null, 2.5, 5, false, 2))
        vm.cambiarActivo()
        advanceUntilIdle()
        assertNull(vm.estado.value.aviso)
    }

    @Test
    fun detalle_registra_entradas_y_da_de_baja() = runTest(dispatcher) {
        val inventario = InventarioFalso()
        val vm = ProductoDetalleViewModel(inventario, ProductosFalso(), RegistrarEntradaUseCase(inventario))
        vm.iniciar(productoDePrueba())
        advanceUntilIdle()

        vm.abrirEntrada()
        vm.registrarEntrada("L-100", "2027-06-30", "50", "1,25")
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("L-001"))
        assertNull(vm.estado.value.dialogo)

        vm.abrirEntrada()
        vm.registrarEntrada("", "2027-06-30", "50", "1.25")
        advanceUntilIdle()
        assertTrue(vm.estado.value.errorDialogo!!.contains("lote"))
        vm.cerrarDialogo()

        vm.darDeBaja(loteDePrueba(vencido = true), " ")
        advanceUntilIdle()
        assertTrue(vm.estado.value.aviso!!.contains("dado de baja"))

        inventario.baja = Resultado.Error("Lote ya dado de baja")
        vm.darDeBaja(loteDePrueba(), "Vencido")
        advanceUntilIdle()
        assertEquals("Lote ya dado de baja", vm.estado.value.errorDialogo)
    }

    @Test
    fun detalle_guarda_edita_y_cambia_el_estado() = runTest(dispatcher) {
        val productos = ProductosFalso()
        val vm = ProductoDetalleViewModel(InventarioFalso(), productos, RegistrarEntradaUseCase(InventarioFalso()))
        vm.iniciar(productoDePrueba())
        advanceUntilIdle()

        vm.guardarProducto(DatosProducto("P001", "Paracetamol", null, null, null, 3.0, 5, false, 2))
        advanceUntilIdle()
        assertEquals("Producto actualizado", vm.estado.value.aviso)

        productos.guardado = Resultado.Error("Código repetido")
        vm.guardarProducto(DatosProducto("P001", "Paracetamol", null, null, null, 3.0, 5, false, 2))
        advanceUntilIdle()
        assertEquals("Código repetido", vm.estado.value.errorDialogo)

        vm.cambiarActivo()
        advanceUntilIdle()
        assertFalse(vm.estado.value.producto!!.activo)
        assertTrue(vm.estado.value.aviso!!.contains("desactivado"))

        vm.cambiarActivo()
        advanceUntilIdle()
        assertTrue(vm.estado.value.producto!!.activo)
        assertTrue(vm.estado.value.aviso!!.contains("reactivado"))

        productos.desactivado = Resultado.Error("No se pudo")
        vm.cambiarActivo()
        advanceUntilIdle()
        assertTrue(vm.estado.value.avisoEsError)

        vm.cerrarAviso()
        assertNull(vm.estado.value.aviso)
    }

    // ---------- ReportesViewModel ----------

    @Test
    fun reportes_carga_y_pagina_las_tablas() = runTest(dispatcher) {
        val repo = ReportesFalso()
        repo.resumenResultado = Resultado.Exito(
            resumenVentasDePrueba().copy(
                serieTabla = Pagina(emptyList(), 0, 2, 20),
                topProductosTabla = Pagina(emptyList(), 0, 3, 30)
            )
        )
        val vm = ReportesViewModel(repo)

        vm.cargar()
        advanceUntilIdle()
        assertFalse(vm.estado.value.cargando)
        assertEquals(500.0, vm.estado.value.inventario?.valorTotal)

        vm.elegirTipo(Periodo.MES)
        advanceUntilIdle()
        assertEquals(Periodo.MES, vm.estado.value.tipo)

        vm.serieSiguiente()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.paginaSerie)
        vm.serieAnterior()
        advanceUntilIdle()
        assertEquals(0, vm.estado.value.paginaSerie)

        vm.topSiguiente()
        advanceUntilIdle()
        assertEquals(1, vm.estado.value.paginaTop)
        vm.topAnterior()
        advanceUntilIdle()
        assertEquals(0, vm.estado.value.paginaTop)

        vm.cambiarFecha("2026-11-17")
        advanceUntilIdle()
        assertEquals("2026-11-17", vm.estado.value.fecha)

        vm.cambiarFecha("17/11/2026")
        advanceUntilIdle()
        assertTrue(vm.estado.value.error!!.contains("AAAA-MM-DD"))

        repo.resumenResultado = Resultado.Error("Sin datos")
        repo.inventarioResultado = Resultado.Error("Sin inventario")
        vm.cambiarFecha("2026-11-17")
        advanceUntilIdle()
        assertEquals("Sin datos", vm.estado.value.error)
    }

    @Test
    fun reportes_sin_resumen_no_pagina() = runTest(dispatcher) {
        val repo = ReportesFalso()
        repo.resumenResultado = Resultado.Error("Sin datos")
        val vm = ReportesViewModel(repo)

        vm.cargar()
        advanceUntilIdle()
        vm.serieSiguiente()
        vm.topSiguiente()
        assertEquals(0, vm.estado.value.paginaSerie)
        assertEquals(0, vm.estado.value.paginaTop)
    }

    // ---------- LoginViewModel: traspaso entre servidores ----------

    @Test
    fun login_pide_el_codigo_y_arranca_el_contador() = runTest(dispatcher) {
        val auth = AuthFalso()
        auth.acceso = Resultado.Exito(ResultadoAcceso("PENDIENTE", "SOL-1"))
        auth.traspaso = Resultado.Exito(ResultadoAcceso("CODIGO", "SOL-1", 90_000))
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.cambiarUsuario("admin")
        vm.cambiarClave("Admin123")
        vm.cambiarServidor("http://servidor/")
        vm.ingresar()
        runCurrent()

        assertTrue(vm.estado.value.solicitaCodigo)
        assertEquals("SOL-1", vm.estado.value.solicitud)
        assertEquals(90L, vm.estado.value.segundosCodigo)
        vm.volverAlLogin()
        advanceUntilIdle()
        assertNull(vm.estado.value.solicitud)
        assertEquals("", vm.estado.value.codigo)
        assertNull(vm.estado.value.segundosCodigo)
    }

    @Test
    fun login_avisa_codigo_invalido_y_rechazo() = runTest(dispatcher) {
        val auth = AuthFalso()
        auth.acceso = Resultado.Exito(ResultadoAcceso("PENDIENTE", "SOL-1"))
        auth.traspaso = Resultado.Exito(ResultadoAcceso("CODIGO_INVALIDO", "SOL-1"))
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.cambiarUsuario("admin")
        vm.cambiarClave("Admin123")
        vm.cambiarServidor("http://servidor")
        vm.ingresar()
        runCurrent()
        assertEquals("El código no coincide.", vm.estado.value.error)

        vm.cambiarCodigo("12a34b56789")
        assertEquals("123456", vm.estado.value.codigo)
        auth.traspaso = Resultado.Exito(ResultadoAcceso("ACEPTADA", null))
        vm.consultarTraspaso(enviarCodigo = true)
        advanceUntilIdle()
        assertNull(vm.estado.value.solicitud)
        assertEquals("", vm.estado.value.codigo)

        val auth2 = AuthFalso()
        auth2.acceso = Resultado.Exito(ResultadoAcceso("PENDIENTE", "SOL-2"))
        auth2.traspaso = Resultado.Exito(ResultadoAcceso("RECHAZADA", "SOL-2"))
        val vm2 = LoginViewModel(IniciarSesionUseCase(auth2), auth2)
        vm2.cambiarUsuario("admin")
        vm2.cambiarClave("Admin123")
        vm2.cambiarServidor("http://servidor")
        vm2.ingresar()
        advanceUntilIdle()
        assertNull(vm2.estado.value.solicitud)
        assertEquals("La solicitud fue rechazada.", vm2.estado.value.error)
    }

    @Test
    fun login_no_consulta_con_codigo_incompleto_y_avisa_vencida() = runTest(dispatcher) {
        val auth = AuthFalso()
        auth.acceso = Resultado.Exito(ResultadoAcceso("PENDIENTE", "SOL-3"))
        auth.traspaso = Resultado.Exito(ResultadoAcceso("CODIGO", "SOL-3"))
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.cambiarUsuario("admin")
        vm.cambiarClave("Admin123")
        vm.cambiarServidor("http://servidor")
        vm.ingresar()
        runCurrent()
        assertTrue(vm.estado.value.solicitaCodigo)

        val llamadas = auth.traspasos.size
        vm.cambiarCodigo("123")
        vm.consultarTraspaso(enviarCodigo = true)
        advanceUntilIdle()
        assertEquals(llamadas, auth.traspasos.size)

        auth.traspaso = Resultado.Exito(ResultadoAcceso("VENCIDA", "SOL-3"))
        vm.consultarTraspaso()
        advanceUntilIdle()
        assertEquals("El código venció. Inicia sesión nuevamente.", vm.estado.value.error)
        assertNull(vm.estado.value.solicitud)
    }

    @Test
    fun login_espera_mientras_la_solicitud_esta_pendiente() = runTest(dispatcher) {
        val auth = AuthFalso()
        auth.acceso = Resultado.Exito(ResultadoAcceso("PENDIENTE", "SOL-4"))
        auth.traspaso = Resultado.Exito(ResultadoAcceso("PENDIENTE", "SOL-4"))
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)

        vm.cambiarUsuario("admin")
        vm.cambiarClave("Admin123")
        vm.cambiarServidor("http://servidor")
        vm.ingresar()
        runCurrent()

        advanceTimeBy(3_000)
        runCurrent()
        assertEquals("SOL-4", vm.estado.value.solicitud)
        vm.volverAlLogin()
        advanceUntilIdle()
        assertNull(vm.estado.value.solicitud)
    }

    @Test
    fun login_no_se_reintenta_mientras_carga_ni_con_solicitud() = runTest(dispatcher) {
        val auth = AuthFalso()
        auth.acceso = Resultado.Exito(ResultadoAcceso("PENDIENTE", "SOL-5"))
        val vm = LoginViewModel(IniciarSesionUseCase(auth), auth)
        vm.cambiarUsuario("admin")
        vm.cambiarClave("Admin123")
        vm.cambiarServidor("http://servidor")

        vm.ingresar()
        vm.ingresar()
        runCurrent()
        vm.ingresar()
        runCurrent()
        assertEquals(1, auth.accesos.size)
        vm.volverAlLogin()
        advanceUntilIdle()
    }

    // ---------- Helpers de graficos (logica pura) ----------

    @Test
    fun graficos_formatea_importes_y_etiquetas() {
        assertEquals("S/ 350", 350.0.solesCorto())
        assertEquals("S/ 1.2 mil", 1_234.5.solesCorto())
        assertEquals("S/ 2 M", 2_000_000.0.solesCorto())
        assertEquals("Efectivo", nombreBonito("EFECTIVO"))
        assertEquals("Analgésicos", nombreBonito("Analgésicos"))
        assertEquals("0", porcentaje(1.0, 0.0))
        assertEquals("12.5", porcentaje(25.0, 200.0))
        assertEquals("100", porcentaje(1.0, 1.0))
    }

    @Test
    fun graficos_recorta_las_horas_sin_movimiento() {
        val serie = (0..23).map { GrupoReporte("$it", 0, if (it in 9..18) 10.0 else 0.0) }
        val anterior = (0..23).map { GrupoReporte("$it", 0, 0.0) }

        val (recortada, recortadaAnterior) = recortarHoras(serie, anterior, "HORA")
        assertEquals(13, recortada.size)
        assertEquals(13, recortadaAnterior.size)

        val sinRecorte = recortarHoras(serie, anterior, "DIA")
        assertEquals(24, sinRecorte.first.size)

        val corta = serie.take(10)
        assertEquals(10, recortarHoras(corta, anterior.take(10), "HORA").first.size)

        val sinVentas = (0..23).map { GrupoReporte("$it", 0, 0.0) }
        assertEquals(13, recortarHoras(sinVentas, emptyList(), "HORA").first.size)
    }

    private fun registroDePrueba() = pe.edu.upeu.megafarma.app.domain.model.RegistroAuditoria(
        1, "2026-11-17 09:00", "admin", "LOGIN", null, "127.0.0.1", true
    )
}
