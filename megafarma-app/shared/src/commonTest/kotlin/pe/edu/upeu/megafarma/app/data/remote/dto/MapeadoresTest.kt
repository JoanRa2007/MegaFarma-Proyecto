package pe.edu.upeu.megafarma.app.data.remote.dto

import pe.edu.upeu.megafarma.app.domain.model.MedioPago
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/* Cada DTO se convierte al modelo de dominio con los mismos valores. */
class MapeadoresTest {

    @Test
    fun login_a_sesion() {
        val dto = LoginResponseDto(
            token = "jwt", username = "admin", nombreCompleto = "Admin Uno", rol = "ADMIN",
            permisos = listOf("VENTAS_LEER"), debeCambiarPassword = true
        )
        val sesion = dto.aDominio()
        assertEquals("jwt", sesion.token)
        assertEquals("admin", sesion.username)
        assertEquals("Admin Uno", sesion.nombreCompleto)
        assertEquals("ADMIN", sesion.rol)
        assertEquals(listOf("VENTAS_LEER"), sesion.permisos)
        assertTrue(sesion.debeCambiarPassword)
    }

    @Test
    fun login_sin_permisos_usa_lista_vacia() {
        val sesion = LoginResponseDto("jwt", "u", "Nombre", "VENDEDOR").aDominio()
        assertTrue(sesion.permisos.isEmpty())
        assertEquals(false, sesion.debeCambiarPassword)
    }

    @Test
    fun login_incompleto_falla_claramente() {
        assertFailsWith<IllegalArgumentException> { LoginResponseDto().aDominio() }
        assertFailsWith<IllegalArgumentException> {
            LoginResponseDto(token = "jwt", username = "u", nombreCompleto = "N").aDominio()
        }
    }

    @Test
    fun pagina_generica() {
        val dto = PaginaDto(listOf(CategoriaDto(1, "A"), CategoriaDto(2, "B")), 3, 9, 88, false)
        val pagina = dto.aDominio { it.nombre }
        assertEquals(listOf("A", "B"), pagina.elementos)
        assertEquals(3, pagina.pagina)
        assertEquals(9, pagina.totalPaginas)
        assertEquals(88, pagina.totalElementos)
    }

    @Test
    fun catalogo() {
        val categoria = CategoriaDto(7, "Analgésicos").aDominio()
        assertEquals(7, categoria.id)
        assertEquals("Analgésicos", categoria.nombre)

        val producto = ProductoDto(
            1, "P001", "Paracetamol", "Paracetamol", "Caja", "Genfar", 2.5, 5, true, false, 7, "Analgésicos", 149
        ).aDominio()
        assertEquals("P001", producto.codigo)
        assertEquals(2.5, producto.precioVenta)
        assertTrue(producto.requiereReceta)
        assertEquals(false, producto.activo)
        assertEquals(149, producto.stockDisponible)
        assertEquals("Genfar", producto.laboratorio)
    }

    @Test
    fun inventario() {
        val loteDto = LoteDto(1, "P001", "Paracetamol", "L-1", "2027-01-31", 150, 149, false, false, 60, "MEDIO")
        val lote = loteDto.aDominio()
        assertEquals("L-1", lote.numeroLote)
        assertEquals(149, lote.cantidadActual)
        assertEquals("MEDIO", lote.nivelAlerta)

        val stock = StockProductoDto(1, "P001", "Paracetamol", 150, 149, 5, true, listOf(loteDto)).aDominio()
        assertEquals(1, stock.lotes.size)
        assertTrue(stock.bajoMinimo)
        assertEquals(149, stock.stockDisponible)

        val resumen = ResumenAlertasDto(1, 2, 3, 30, 4, 5, 6).aDominio()
        assertEquals(4, resumen.lotesCriticos)
        assertEquals(6, resumen.lotesBajos)
        assertEquals(30, resumen.diasConsiderados)
    }

    @Test
    fun venta_usa_el_numero_o_lo_genera() {
        val dto = VentaDto(
            id = 6, numero = "B001-00000006", fecha = "2026-11-17", estado = "EMITIDA", medioPago = "EFECTIVO",
            clienteNombre = "Cliente", vendedor = "admin", total = 2.5, motivoAnulacion = null,
            detalles = listOf(DetalleVentaDto("Paracetamol", "L-1", "2027-01-31", 1, 2.5, 2.5)),
            subtotal = 2.12, igv = 0.38, montoRecibido = 10.0, vuelto = 7.5,
            pagos = listOf(PagoDto("EFECTIVO", 10.0, null)),
            tipoComprobante = "BOLETA", numeroComprobante = "B001-00000006"
        )
        val venta = dto.aDominio()
        assertEquals("B001-00000006", venta.numero)
        assertEquals(1, venta.detalles.size)
        assertEquals(2.5, venta.detalles.single().subtotal)
        assertEquals("EFECTIVO", venta.pagos.single().medio)
        assertEquals("BOLETA", venta.tipoComprobante)

        val sinNumero = VentaDto(7, fecha = "2026-11-17", estado = "EMITIDA", medioPago = "YAPE", total = 1.0)
        assertEquals("V-7", sinNumero.aDominio().numero)
        assertNull(sinNumero.aDominio().clienteNombre)
    }

    @Test
    fun reportes() {
        val grupo = GrupoDto("09:00", 3, 40.0).aDominio()
        assertEquals("09:00", grupo.etiqueta)
        assertEquals(3, grupo.cantidadVentas)
        assertEquals(40.0, grupo.total)

        val reporte = ReporteVentasDto(
            "2026-11-01", "2026-11-30", 10, 200.0, 20.0, 1, 5.0,
            listOf(GrupoDto("a", 1, 1.0)), listOf(GrupoDto("b", 2, 2.0))
        ).aDominio()
        assertEquals(10, reporte.cantidadVentas)
        assertEquals(1, reporte.porDia.size)
        assertEquals(2, reporte.porMedioPago.first().cantidadVentas)

        val vendido = MasVendidoDto("P001", "Paracetamol", 10, 25.0).aDominio()
        assertEquals(10, vendido.unidades)
        assertEquals("Paracetamol", vendido.nombre)

        val inventario = ReporteInventarioDto(10, 100, 500.0).aDominio()
        assertEquals(100, inventario.unidadesTotales)
        assertEquals(500.0, inventario.valorTotal)
    }

    @Test
    fun comprobante_con_items() {
        val dto = ComprobanteDto(
            tipo = "BOLETA", numero = "B001-1", fechaEmision = "2026-11-17", estado = "EMITIDO",
            emisorRuc = "20123456789", emisorRazonSocial = "Botica", emisorDireccion = "Puno",
            clienteTipoDoc = "DNI", clienteNumDoc = "12345678", clienteNombre = "Cliente",
            items = listOf(ItemComprobanteDto("P001", "Paracetamol", 1, 2.5, 2.12, 0.38, 2.5)),
            opGravada = 2.12, igv = 0.38, total = 2.5, totalEnLetras = "DOS",
            pagos = listOf(PagoDto("EFECTIVO", 10.0, null)),
            montoRecibido = 10.0, vuelto = 7.5, hash = "h", textoQr = "qr", ventaNumero = "V-1"
        )
        val comprobante = dto.aDominio()
        assertEquals("B001-1", comprobante.numero)
        assertEquals(1, comprobante.items.size)
        assertEquals(0.38, comprobante.items.single().igv)
        assertEquals(MedioPago.EFECTIVO.name, comprobante.pagos.single().medio)
        assertEquals(7.5, comprobante.vuelto)
    }

    @Test
    fun resumen_de_ventas_con_tablas_paginadas() {
        val dto = ResumenVentasDto(
            periodo = "HOY", titulo = "Hoy", desde = "2026-11-17", hasta = "2026-11-17", agrupacion = "HORA",
            totalVendido = 120.0, cantidadVentas = 8, ticketPromedio = 15.0, unidadesVendidas = 20,
            ventasAnuladas = 1, totalAnulado = 5.0, totalPeriodoAnterior = 100.0, variacionPorcentaje = 20.0,
            serie = listOf(GrupoDto("09:00", 3, 40.0)),
            topProductos = listOf(MasVendidoDto("P001", "Paracetamol", 10, 25.0)),
            porCategoria = listOf(GrupoDto("Analgésicos", 4, 60.0)),
            porMedioPago = listOf(GrupoDto("Efectivo", 5, 80.0)),
            boletasEmitidas = 7, facturasEmitidas = 1,
            porVendedor = listOf(GrupoDto("admin", 5, 80.0)),
            serieAnterior = listOf(GrupoDto("09:00", 2, 30.0)),
            serieTabla = PaginaDto(listOf(GrupoDto("09:00", 3, 40.0)), 0, 1, 1),
            topProductosTabla = PaginaDto(listOf(MasVendidoDto("P001", "Paracetamol", 10, 25.0)), 0, 2, 11)
        )
        val resumen = dto.aDominio()
        assertEquals("HOY", resumen.periodo)
        assertEquals(8, resumen.cantidadVentas)
        assertEquals(1, resumen.serie.size)
        assertEquals(1, resumen.porVendedor.size)
        assertEquals(1, resumen.serieTabla.elementos.size)
        assertEquals(11, resumen.topProductosTabla.totalElementos)
        assertEquals(7, resumen.boletasEmitidas)
    }

    @Test
    fun clientes_usuarios_roles_y_auditoria() {
        val cliente = ClienteDto(1, "DNI", "12345678", "Cliente", "987654321").aDominio()
        assertEquals("12345678", cliente.numeroDocumento)
        assertEquals("987654321", cliente.telefono)

        val usuario = UsuarioDto(
            1, "vendedor", "Vendedor", "VENDEDOR", false, true,
            "Ana", "Pérez", "12345678", "987654321", "ana@megafarma.pe", true, "Temp1234"
        ).aDominio()
        assertEquals(false, usuario.activo)
        assertTrue(usuario.bloqueado)
        assertEquals("Temp1234", usuario.passwordTemporal)
        assertTrue(usuario.debeCambiarPassword)

        val rol = RolDto("ADMIN", "Todo", listOf("X")).aDominio()
        assertEquals("Todo", rol.descripcion)
        assertEquals(listOf("X"), rol.permisos)

        val registro = AuditoriaDto(1, "2026-11-17", "admin", "LOGIN", "ok", "127.0.0.1", false).aDominio()
        assertEquals("LOGIN", registro.accion)
        assertEquals(false, registro.exito)
        assertNull(registro.copy(detalle = null).detalle)
    }
}
