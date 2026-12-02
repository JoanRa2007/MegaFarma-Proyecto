package pe.edu.upeu.megafarma.app.data.remote.dto

import kotlinx.serialization.encodeToString
import pe.edu.upeu.megafarma.app.jsonDePrueba
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/* Verifica que cada DTO viaje de ida y vuelta por JSON sin perder datos. */
class DtosTest {

    private val json = jsonDePrueba()

    private inline fun <reified T> vuelta(valor: T): T =
        json.decodeFromString<T>(json.encodeToString(valor))

    // ---------- Autenticacion ----------

    @Test
    fun autenticacion_ida_y_vuelta() {
        assertEquals(LoginRequestDto("admin", "Admin123"), vuelta(LoginRequestDto("admin", "Admin123")))

        val sesion = LoginResponseDto(
            token = "jwt", username = "admin", nombreCompleto = "Admin Uno", rol = "ADMIN",
            permisos = listOf("VENTAS_LEER"), debeCambiarPassword = true,
            solicitud = "sol-1", estado = "PENDIENTE", codigoRestanteMs = 30_000
        )
        assertEquals(sesion, vuelta(sesion))

        val vacia = LoginResponseDto()
        assertNull(vacia.token)
        assertNull(vacia.estado)
        assertEquals(false, vacia.debeCambiarPassword)

        assertEquals(ContinuarTraspasoDto("sol-1", "123456"), vuelta(ContinuarTraspasoDto("sol-1", "123456")))
        assertEquals(ContinuarTraspasoDto("sol-1"), vuelta(ContinuarTraspasoDto("sol-1")))
        assertEquals(DecidirTraspasoDto("id-1", true), vuelta(DecidirTraspasoDto("id-1", true)))
        assertEquals(AvisoTraspasoDto("id-1"), vuelta(AvisoTraspasoDto("id-1")))
        assertEquals(AvisoTraspasoDto(), vuelta(AvisoTraspasoDto()))
        assertEquals(EstadoTraspasoDto("ACEPTADA"), vuelta(EstadoTraspasoDto("ACEPTADA")))
        assertEquals(CambioPasswordDto("vieja", "nueva"), vuelta(CambioPasswordDto("vieja", "nueva")))
    }

    @Test
    fun error_del_backend_con_validaciones() {
        val error = ErrorDto("Datos inválidos", mapOf("dni" to "8 dígitos", "correo" to "formato"))
        assertEquals(error, vuelta(error))
        assertNull(ErrorDto().message)
        assertNull(ErrorDto().validationErrors)
    }

    // ---------- Catalogo ----------

    @Test
    fun pagina_y_categoria() {
        val pagina = PaginaDto(listOf(CategoriaDto(1, "Analgésicos")), 2, 5, 47, false)
        val copia = vuelta(pagina)
        assertEquals(pagina, copia)
        assertEquals(1, copia.contenido.size)
        assertTrue(copia.contenido.first().nombre.isNotBlank())

        val vacia = PaginaDto<CategoriaDto>()
        assertTrue(vacia.contenido.isEmpty())
        assertTrue(vacia.ultima)
        assertEquals(0L, vacia.totalElementos)
    }

    @Test
    fun producto_completo_y_minimo() {
        val producto = ProductoDto(
            id = 1, codigo = "P001", nombre = "Paracetamol", principioActivo = "Paracetamol",
            presentacion = "Caja x 10", laboratorio = "Genfar", precioVenta = 2.5, stockMinimo = 5,
            requiereReceta = false, activo = true, categoriaId = 2, categoriaNombre = "Analgésicos",
            stockDisponible = 10
        )
        assertEquals(producto, vuelta(producto))

        val minimo = ProductoDto(id = 2, codigo = "P002", nombre = "Ibuprofeno", precioVenta = 3.0, categoriaId = 2)
        assertNull(minimo.principioActivo)
        assertEquals(0, minimo.stockMinimo)
        assertTrue(minimo.activo)
        assertEquals("", minimo.categoriaNombre)
        assertEquals(minimo, vuelta(minimo))

        val request = ProductoRequestDto("P003", "Loratadina", null, "Tableta", null, 1.2, 3, true, 4)
        assertEquals(request, vuelta(request))
    }

    @Test
    fun inventario_y_alertas() {
        val lote = LoteDto(
            id = 1, productoCodigo = "P001", productoNombre = "Paracetamol", numeroLote = "L-1",
            fechaVencimiento = "2027-01-31", cantidadInicial = 150, cantidadActual = 149,
            dadoDeBaja = false, vencido = false, diasParaVencer = 60, nivelAlerta = "MEDIO"
        )
        assertEquals(lote, vuelta(lote))
        assertNull(LoteDto(1, numeroLote = "L-1", fechaVencimiento = "2027-01-31").nivelAlerta)

        val stock = StockProductoDto(1, "P001", "Paracetamol", 150, 149, 5, true, listOf(lote))
        assertEquals(stock, vuelta(stock))
        assertTrue(vuelta(StockProductoDto(1, "P001", "Paracetamol")).lotes.isEmpty())

        val entrada = EntradaRequestDto(1, "L-2", "2027-06-30", 100, 1.8, "clave-1")
        assertEquals(entrada, vuelta(entrada))
        assertNull(EntradaRequestDto(1, "L-2", "2027-06-30", 100, null, "clave-1").precioCompra)

        assertEquals(MotivoDto("Vencido"), vuelta(MotivoDto("Vencido")))

        val resumen = ResumenAlertasDto(1, 2, 3, 30, 4, 5, 6)
        assertEquals(resumen, vuelta(resumen))
        assertEquals(0, ResumenAlertasDto().lotesCriticos)
    }

    // ---------- Ventas ----------

    @Test
    fun venta_y_sus_pagos() {
        val request = VentaRequestDto(
            detalles = listOf(LineaVentaDto(1, 2)),
            claveIdempotencia = "clave",
            pagos = listOf(PagoDto("EFECTIVO", 10.0, null), PagoDto("YAPE", 2.5, "OP-1")),
            tipoComprobante = "BOLETA",
            clienteId = 5,
            medioPago = "EFECTIVO"
        )
        assertEquals(request, vuelta(request))

        val venta = VentaDto(
            id = 1, numero = "B001-00000006", fecha = "2026-11-17T09:14:31", estado = "EMITIDA",
            medioPago = "EFECTIVO", clienteNombre = "Cliente", vendedor = "admin", total = 2.5,
            motivoAnulacion = null,
            detalles = listOf(DetalleVentaDto("Paracetamol", "L-1", "2027-01-31", 1, 2.5, 2.5)),
            subtotal = 2.12, igv = 0.38, montoRecibido = 10.0, vuelto = 7.5,
            pagos = listOf(PagoDto("EFECTIVO", 10.0, null)),
            tipoComprobante = "BOLETA", numeroComprobante = "B001-00000006"
        )
        assertEquals(venta, vuelta(venta))

        val sinNumero = VentaDto(2, fecha = "2026-11-18", estado = "ANULADA", medioPago = "YAPE", total = 0.0)
        assertNull(sinNumero.numero)
        assertNull(sinNumero.motivoAnulacion)
        assertTrue(sinNumero.detalles.isEmpty())
        assertEquals("", sinNumero.vendedor)
        assertNull(sinNumero.copy(numero = "x").motivoAnulacion)
    }

    // ---------- Reportes ----------

    @Test
    fun reportes_y_dashboard() {
        assertEquals(GrupoDto("09:00", 3, 40.0), vuelta(GrupoDto("09:00", 3, 40.0)))

        val reporte = ReporteVentasDto(
            "2026-11-01", "2026-11-30", 10, 200.0, 20.0, 1, 5.0,
            listOf(GrupoDto("2026-11-01", 3, 60.0)), listOf(GrupoDto("Efectivo", 7, 140.0))
        )
        assertEquals(reporte, vuelta(reporte))
        assertEquals(0, ReporteVentasDto("a", "b").cantidadVentas)

        assertEquals(
            MasVendidoDto("P001", "Paracetamol", 10, 25.0),
            vuelta(MasVendidoDto("P001", "Paracetamol", 10, 25.0))
        )
        assertEquals(
            ReporteInventarioDto(10, 100, 500.0),
            vuelta(ReporteInventarioDto(10, 100, 500.0))
        )

        val resumen = ResumenVentasDto(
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
            topProductosTabla = PaginaDto(listOf(MasVendidoDto("P001", "Paracetamol", 10, 25.0)), 0, 1, 1)
        )
        assertEquals(resumen, vuelta(resumen))
        assertNull(ResumenVentasDto("HOY", "Hoy", "a", "b", "HORA").variacionPorcentaje)
    }

    // ---------- Comprobante ----------

    @Test
    fun comprobante_con_items_y_pagos() {
        val item = ItemComprobanteDto("P001", "Paracetamol", 1, 2.5, 2.12, 0.38, 2.5)
        assertEquals(item, vuelta(item))

        val comprobante = ComprobanteDto(
            tipo = "BOLETA", numero = "B001-1", fechaEmision = "2026-11-17", estado = "EMITIDO",
            emisorRuc = "20123456789", emisorRazonSocial = "Botica", emisorDireccion = "Puno",
            clienteTipoDoc = "DNI", clienteNumDoc = "12345678", clienteNombre = "Cliente",
            items = listOf(item), opGravada = 2.12, igv = 0.38, total = 2.5,
            totalEnLetras = "DOS CON 50/100", pagos = listOf(PagoDto("EFECTIVO", 10.0, null)),
            montoRecibido = 10.0, vuelto = 7.5, hash = "h", textoQr = "qr", ventaNumero = "V-1"
        )
        assertEquals(comprobante, vuelta(comprobante))

        val minimo = ComprobanteDto(
            "BOLETA", "B001-2", "2026-11-17", "EMITIDO", "20123456789", "Botica", "Puno", opGravada = 1.0, igv = 0.18, total = 1.18
        )
        assertNull(minimo.clienteNombre)
        assertEquals("", minimo.hash)
        assertTrue(minimo.pagos.isEmpty())
    }

    // ---------- Clientes, usuarios y auditoria ----------

    @Test
    fun clientes_usuarios_roles_y_auditoria() {
        val cliente = ClienteDto(1, "DNI", "12345678", "Cliente", "987654321")
        assertEquals(cliente, vuelta(cliente))
        assertNull(ClienteDto(2, "RUC", "20123456789", "Empresa").telefono)

        assertEquals(
            ClienteRequestDto("DNI", "12345678", "Cliente", null),
            vuelta(ClienteRequestDto("DNI", "12345678", "Cliente", null))
        )

        val usuario = UsuarioDto(
            id = 1, username = "vendedor", nombreCompleto = "Vendedor", rol = "VENDEDOR",
            activo = true, bloqueado = false, nombres = "Ana", apellidos = "Pérez", dni = "12345678",
            telefono = "987654321", correo = "ana@megafarma.pe", debeCambiarPassword = true,
            passwordTemporal = "Temp1234"
        )
        assertEquals(usuario, vuelta(usuario))
        assertEquals(true, UsuarioDto(2, "otro", "Otro", "VENDEDOR").activo)

        val request = UsuarioRequestDto("vendedor", "Ana", "Pérez", "12345678", "987654321", "ana@megafarma.pe", "VENDEDOR")
        assertEquals(request, vuelta(request))
        assertNull(UsuarioRequestDto("u", "a", "b", rol = "ADMIN").dni)

        val rol = RolDto("ADMIN", "Todo", listOf("USUARIOS_ADMINISTRAR"))
        assertEquals(rol, vuelta(rol))
        assertTrue(RolDto("VENDEDOR").permisos.isEmpty())

        val auditoria = AuditoriaDto(1, "2026-11-17", "admin", "LOGIN", "ok", "127.0.0.1", true)
        assertEquals(auditoria, vuelta(auditoria))
        assertEquals(true, AuditoriaDto(2, "2026-11-17", "admin", "LOGOUT").exito)
    }

    // ---------- Forma real del backend ----------

    @Test
    fun decodifica_un_json_real_del_backend() {
        val texto = """
            {
              "id": 6,
              "numero": "B001-00000006",
              "fecha": "2026-11-17T09:14:31.64",
              "estado": "EMITIDA",
              "medioPago": "EFECTIVO",
              "clienteNombre": null,
              "vendedor": "admin",
              "total": 0.2,
              "detalles": [
                {"productoNombre":"Paracetamol 500 mg","numeroLote":"L-PARA-01",
                 "fechaVencimiento":"2027-05-31","cantidad":1,"precioUnitario":0.2,"subtotal":0.2}
              ],
              "pagos": [{"medio":"EFECTIVO","monto":0.2,"referencia":null}]
            }
        """.trimIndent()

        val venta = json.decodeFromString<VentaDto>(texto)
        assertEquals("B001-00000006", venta.numero)
        assertEquals(0.2, venta.total)
        assertEquals("L-PARA-01", venta.detalles.single().numeroLote)
        assertEquals("EFECTIVO", venta.pagos.single().medio)
        assertNull(venta.clienteNombre)
    }
}
