package pe.edu.upeu.megafarma.app.domain.usecase

import kotlinx.coroutines.test.runTest
import pe.edu.upeu.megafarma.app.AuthFalso
import pe.edu.upeu.megafarma.app.InventarioFalso
import pe.edu.upeu.megafarma.app.VentasFalso
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.domain.model.Cliente
import pe.edu.upeu.megafarma.app.domain.model.LineaVenta
import pe.edu.upeu.megafarma.app.domain.model.MedioPago
import pe.edu.upeu.megafarma.app.domain.model.NuevaEntrada
import pe.edu.upeu.megafarma.app.domain.model.NuevaVenta
import pe.edu.upeu.megafarma.app.domain.model.NuevoPago
import pe.edu.upeu.megafarma.app.domain.model.TipoComprobante
import pe.edu.upeu.megafarma.app.domain.repository.ResultadoAcceso
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CasosDeUsoTest {

    // ---------- Iniciar sesion ----------

    @Test
    fun iniciar_sesion_exige_usuario_y_clave() = runTest {
        val repo = AuthFalso()
        val caso = IniciarSesionUseCase(repo)

        val sinUsuario = caso("", "clave", "http://servidor")
        assertIs<Resultado.Error>(sinUsuario)
        assertEquals("Ingrese usuario y contraseña", sinUsuario.mensaje)

        val sinClave = caso("admin", " ", "http://servidor")
        assertIs<Resultado.Error>(sinClave)
        assertEquals("Ingrese usuario y contraseña", sinClave.mensaje)
        assertTrue(repo.accesos.isEmpty())
    }

    @Test
    fun iniciar_sesion_exige_un_servidor_con_protocolo() = runTest {
        val repo = AuthFalso()
        val caso = IniciarSesionUseCase(repo)

        for (servidor in listOf("", "servidor:8080", "ftp://servidor", "localhost:8080")) {
            val r = caso("admin", "Admin123", servidor)
            assertIs<Resultado.Error>(r)
            assertTrue(r.mensaje.startsWith("La dirección del servidor debe empezar"), "servidor=$servidor")
        }
        assertTrue(repo.accesos.isEmpty())
    }

    @Test
    fun iniciar_sesion_limpia_los_espacios_y_la_barra_final() = runTest {
        val repo = AuthFalso()
        val caso = IniciarSesionUseCase(repo)

        val r = caso("  admin ", " Admin123 ", "http://localhost:8080/")

        assertIs<Resultado.Exito<ResultadoAcceso>>(r)
        // El usuario y el servidor se limpian; la contraseña se envía tal cual.
        assertEquals(Triple("admin", " Admin123 ", "http://localhost:8080"), repo.accesos.single())
    }

    @Test
    fun iniciar_sesion_propaga_el_error_del_repositorio() = runTest {
        val repo = AuthFalso().apply { acceso = Resultado.Error("Credenciales inválidas", 401) }
        val r = IniciarSesionUseCase(repo)("admin", "mala", "https://servidor")
        assertIs<Resultado.Error>(r)
        assertEquals("Credenciales inválidas", r.mensaje)
        assertEquals(401, r.codigo)
    }

    // ---------- Registrar venta ----------

    @Test
    fun venta_valida_pasa_todas_las_reglas() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        assertNull(caso.validar(venta(), total = 2.5))
    }

    @Test
    fun venta_sin_productos_no_es_valida() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        assertEquals("Agregue al menos un producto", caso.validar(venta(lineas = emptyList()), 0.0))
    }

    @Test
    fun venta_con_cantidad_invalida_no_pasa() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        assertEquals(
            "Las cantidades deben ser mayores que cero",
            caso.validar(venta(lineas = listOf(LineaVenta(1, 0))), 2.5)
        )
        assertEquals(
            "Las cantidades deben ser mayores que cero",
            caso.validar(venta(lineas = listOf(LineaVenta(1, -3))), 2.5)
        )
    }

    @Test
    fun venta_sin_pagos_no_pasa() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        assertEquals("Agregue una forma de pago", caso.validar(venta(pagos = emptyList()), 2.5))
    }

    @Test
    fun cada_pago_debe_tener_monto() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val pagos = listOf(NuevoPago(MedioPago.EFECTIVO, 0.0, null))
        assertEquals("Cada pago debe tener un monto mayor que cero", caso.validar(venta(pagos = pagos), 2.5))
    }

    @Test
    fun transferencia_exige_numero_de_operacion() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val pagos = listOf(NuevoPago(MedioPago.TRANSFERENCIA, 2.5, "12"))
        assertEquals("Ingrese el número de operación de Transferencia", caso.validar(venta(pagos = pagos), 2.5))

        val conOperacion = listOf(NuevoPago(MedioPago.TRANSFERENCIA, 2.5, " 1234 "))
        assertNull(caso.validar(venta(pagos = conOperacion), 2.5))
    }

    @Test
    fun tarjeta_exige_los_cuatro_digitos_finales() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val malo = listOf(NuevoPago(MedioPago.TARJETA, 2.5, "12a4"))
        assertEquals("Para el pago con tarjeta ingrese los últimos 4 dígitos", caso.validar(venta(pagos = malo), 2.5))

        val corto = listOf(NuevoPago(MedioPago.TARJETA, 2.5, "123"))
        assertEquals("Para el pago con tarjeta ingrese los últimos 4 dígitos", caso.validar(venta(pagos = corto), 2.5))

        val bueno = listOf(NuevoPago(MedioPago.TARJETA, 2.5, "1234"))
        assertNull(caso.validar(venta(pagos = bueno), 2.5))
    }

    @Test
    fun los_pagos_electronicos_no_pueden_superar_el_total() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val pagos = listOf(NuevoPago(MedioPago.YAPE, 5.0, "OP-1"))
        assertEquals(
            "Los pagos con tarjeta, billetera o transferencia superan el total",
            caso.validar(venta(pagos = pagos), 2.5)
        )
    }

    @Test
    fun el_efectivo_si_puede_generar_vuelto() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val pagos = listOf(NuevoPago(MedioPago.EFECTIVO, 10.0, null))
        assertNull(caso.validar(venta(pagos = pagos), 2.5))
    }

    @Test
    fun el_pago_debe_cubrir_el_total() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val pagos = listOf(NuevoPago(MedioPago.EFECTIVO, 1.0, null))
        assertEquals("El pago no cubre el total de la venta", caso.validar(venta(pagos = pagos), 2.5))
    }

    @Test
    fun la_factura_exige_cliente_con_ruc() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val pagos = listOf(NuevoPago(MedioPago.EFECTIVO, 2.5, null))

        assertEquals(
            "La factura requiere un cliente con RUC",
            caso.validar(venta(pagos = pagos, tipo = TipoComprobante.FACTURA, cliente = null), 2.5)
        )
        assertEquals(
            "La factura requiere un cliente con RUC",
            caso.validar(venta(pagos = pagos, tipo = TipoComprobante.FACTURA, cliente = cliente("DNI")), 2.5)
        )
        assertNull(caso.validar(venta(pagos = pagos, tipo = TipoComprobante.FACTURA, cliente = cliente("RUC")), 2.5))
    }

    @Test
    fun la_boleta_grande_exige_dni() {
        val caso = RegistrarVentaUseCase(VentasFalso())
        val pagos = listOf(NuevoPago(MedioPago.EFECTIVO, 800.0, null))

        assertEquals(
            "Las boletas mayores a S/ 700.00 deben identificar al cliente (DNI)",
            caso.validar(venta(pagos = pagos), 800.0)
        )
        assertNull(caso.validar(venta(pagos = pagos, cliente = cliente("DNI")), 800.0))
        assertNull(caso.validar(venta(pagos = pagos), 700.0))
    }

    @Test
    fun registrar_venta_no_llama_al_repositorio_si_la_validacion_falla() = runTest {
        val repo = VentasFalso()
        val r = RegistrarVentaUseCase(repo)(venta(lineas = emptyList()), 0.0, "clave")
        assertIs<Resultado.Error>(r)
        assertNull(repo.ultimaClave)
    }

    @Test
    fun registrar_venta_envia_la_clave_de_idempotencia() = runTest {
        val repo = VentasFalso()
        val r = RegistrarVentaUseCase(repo)(venta(), 2.5, "clave-123")
        assertIs<Resultado.Exito<*>>(r)
        assertEquals("clave-123", repo.ultimaClave)
        assertSame(repo.registro, r)
    }

    // ---------- Registrar entrada ----------

    @Test
    fun entrada_exige_lote_fecha_y_cantidad() = runTest {
        val repo = InventarioFalso()
        val caso = RegistrarEntradaUseCase(repo)

        val sinLote = caso(NuevaEntrada(1, "  ", "2027-01-31", 10, 2.0), "k")
        assertIs<Resultado.Error>(sinLote)
        assertEquals("Ingrese el número de lote", sinLote.mensaje)

        val malaFecha = caso(NuevaEntrada(1, "L-1", "31-01-2027", 10, 2.0), "k")
        assertIs<Resultado.Error>(malaFecha)
        assertEquals("La fecha debe tener el formato AAAA-MM-DD", malaFecha.mensaje)

        val cantidad = caso(NuevaEntrada(1, "L-1", "2027-01-31", 0, 2.0), "k")
        assertIs<Resultado.Error>(cantidad)
        assertEquals("La cantidad debe ser mayor que cero", cantidad.mensaje)
    }

    @Test
    fun entrada_valida_llega_al_repositorio() = runTest {
        val repo = InventarioFalso()
        val r = RegistrarEntradaUseCase(repo)(NuevaEntrada(1, "L-1", "2027-01-31", 10, 2.0), "k")
        assertIs<Resultado.Exito<*>>(r)
    }

    // ---------- Datos de apoyo ----------

    private fun venta(
        lineas: List<LineaVenta> = listOf(LineaVenta(1, 1)),
        pagos: List<NuevoPago> = listOf(NuevoPago(MedioPago.EFECTIVO, 2.5, null)),
        tipo: TipoComprobante = TipoComprobante.BOLETA,
        cliente: Cliente? = null
    ) = NuevaVenta(lineas, pagos, tipo, cliente)

    private fun cliente(documento: String) =
        Cliente(1, documento, if (documento == "RUC") "20123456789" else "12345678", "Cliente", null)
}
