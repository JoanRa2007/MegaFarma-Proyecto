package pe.edu.upeu.megafarma.app.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelosTest {

    // ---------- Sesion y permisos ----------

    @Test
    fun sesion_consulta_sus_permisos() {
        val s = Sesion("tok", "admin", "Admin", "ADMIN", listOf(Permiso.VENTAS_LEER, Permiso.VENTAS_ANULAR))
        assertTrue(s.puede(Permiso.VENTAS_LEER))
        assertTrue(s.puede(Permiso.VENTAS_ANULAR))
        assertFalse(s.puede(Permiso.USUARIOS_ADMINISTRAR))
        assertFalse(s.debeCambiarPassword)
        assertEquals("VENTAS_LEER", Permiso.VENTAS_LEER)
        assertEquals("CLIENTES_ESCRIBIR", Permiso.CLIENTES_ESCRIBIR)
    }

    @Test
    fun sesion_marca_el_cambio_de_contrasena() {
        val s = Sesion("tok", "nuevo", "Nuevo", "VENDEDOR", emptyList(), debeCambiarPassword = true)
        assertTrue(s.debeCambiarPassword)
        assertFalse(s.puede(Permiso.VENTAS_REGISTRAR))
    }

    // ---------- Catalogo ----------

    @Test
    fun producto_y_datos_del_producto() {
        val p = Producto(1, "P001", "Paracetamol", "Paracetamol", "Caja", "Genfar", 2.5, 5, false, true, 2, "Analgésicos", 10)
        assertEquals("P001", p.codigo)
        assertEquals(10, p.stockDisponible)
        assertTrue(p.activo)

        val datos = DatosProducto("P002", "Ibuprofeno", null, null, null, 3.0, 4, true, 2)
        val copia = datos.copy(precioVenta = 4.0)
        assertEquals(4.0, copia.precioVenta)
        assertEquals("P002", copia.codigo)
        assertEquals(datos, datos.copy())
        assertTrue(datos.toString().contains("Ibuprofeno"))

        val categoria = Categoria(2, "Analgésicos")
        assertEquals("Analgésicos", categoria.nombre)
    }

    @Test
    fun lote_stock_y_entrada() {
        val lote = Lote(1, "P001", "Paracetamol", "L-001", "2027-01-31", 150, 149, false, false, 60, "MEDIO")
        assertEquals(149, lote.cantidadActual)
        assertEquals("MEDIO", lote.nivelAlerta)
        assertNull(lote.copy(nivelAlerta = null).nivelAlerta)

        val stock = StockProducto(1, "P001", "Paracetamol", 150, 149, 5, true, listOf(lote))
        assertTrue(stock.bajoMinimo)
        assertEquals(1, stock.lotes.size)

        val entrada = NuevaEntrada(1, "L-002", "2027-06-30", 100, 1.8)
        assertNull(entrada.copy(precioCompra = null).precioCompra)
        assertEquals(100, entrada.cantidad)
    }

    // ---------- Alertas ----------

    @Test
    fun resumen_alertas_tiene_tramos_por_defecto() {
        val r = ResumenAlertas(1, 2, 3, 30)
        assertEquals(0, r.lotesCriticos)
        assertEquals(0, r.lotesMedios)
        assertEquals(0, r.lotesBajos)
        val completo = r.copy(lotesCriticos = 4, lotesMedios = 5, lotesBajos = 6)
        assertEquals(4, completo.lotesCriticos)
        assertEquals(5, completo.lotesMedios)
        assertEquals(6, completo.lotesBajos)
    }

    // ---------- Ventas ----------

    @Test
    fun una_venta_anulada_lo_indica() {
        val emitida = venta(estado = "EMITIDA")
        assertFalse(emitida.anulada)
        assertTrue(emitida.copy(estado = "ANULADA").anulada)
        assertNull(emitida.motivoAnulacion)
        assertTrue(emitida.copy(motivoAnulacion = "Error de digitación").motivoAnulacion!!.isNotBlank())
    }

    @Test
    fun venta_conserva_detalle_y_pagos() {
        val detalle = DetalleVenta("Paracetamol", "L-001", "2027-01-31", 2, 2.5, 5.0)
        val pago = PagoVenta("EFECTIVO", 10.0, null)
        val v = venta(estado = "EMITIDA").copy(detalles = listOf(detalle), pagos = listOf(pago))
        assertEquals(1, v.detalles.size)
        assertEquals(5.0, v.detalles.first().subtotal)
        assertEquals("EFECTIVO", v.pagos.first().medio)
    }

    @Test
    fun billeteras_y_transferencia_piden_numero_de_operacion() {
        assertTrue(NuevoPago(MedioPago.TRANSFERENCIA, 10.0, "OP-1").requiereOperacion)
        assertTrue(NuevoPago(MedioPago.YAPE, 10.0, null).requiereOperacion)
        assertTrue(NuevoPago(MedioPago.PLIN, 10.0, null).requiereOperacion)
        assertFalse(NuevoPago(MedioPago.EFECTIVO, 10.0, null).requiereOperacion)
        assertFalse(NuevoPago(MedioPago.TARJETA, 10.0, "1234").requiereOperacion)
        assertTrue(MedioPago.YAPE.esBilletera)
        assertFalse(MedioPago.TRANSFERENCIA.esBilletera)
        assertEquals("Tarjeta", MedioPago.TARJETA.etiqueta)
        assertEquals("Boleta", TipoComprobante.BOLETA.etiqueta)
        assertEquals("Factura", TipoComprobante.FACTURA.etiqueta)
    }

    @Test
    fun pagina_y_pagina_de_ventas() {
        val pagina = Pagina(listOf("a", "b"), 1, 3, 25)
        assertEquals(2, pagina.elementos.size)
        assertEquals(3, pagina.totalPaginas)
        assertEquals(25, pagina.totalElementos)

        val ventas = PaginaVentas(listOf(venta()), 0, 1, 1)
        assertEquals(1, ventas.ventas.size)
        assertEquals(1, ventas.totalPaginas)
    }

    // ---------- Reportes ----------

    @Test
    fun reporte_de_ventas_agrupa_por_dia_y_medio() {
        val r = ReporteVentas(
            "2026-11-01", "2026-11-30", 10, 200.0, 20.0, 1, 5.0,
            listOf(GrupoReporte("2026-11-01", 3, 60.0)),
            listOf(GrupoReporte("Efectivo", 7, 140.0))
        )
        assertEquals(10, r.cantidadVentas)
        assertEquals("Efectivo", r.porMedioPago.first().etiqueta)
        assertEquals(3, r.porDia.first().cantidadVentas)
    }

    @Test
    fun producto_vendido_y_reporte_de_inventario() {
        val p = ProductoVendido("P001", "Paracetamol", 10, 25.0)
        assertEquals(10, p.unidades)
        assertEquals(25.0, p.importe)

        val inv = ReporteInventario(10, 100, 500.0)
        assertEquals(100, inv.unidadesTotales)
        assertEquals(500.0, inv.valorTotal)
    }

    // ---------- Comprobante ----------

    @Test
    fun comprobante_completo() {
        val c = Comprobante(
            "BOLETA", "B001-1", "2026-11-17", "EMITIDO", "20123456789", "Botica", "Av. Puno",
            "DNI", "12345678", "Cliente", listOf(ItemComprobante("P001", "Paracetamol", 1, 2.5, 2.12, 0.38, 2.5)),
            2.12, 0.38, 2.5, "DOS CON 50/100", listOf(PagoVenta("EFECTIVO", 10.0, null)),
            10.0, 7.5, "hash", "qr", "V-1"
        )
        assertEquals("B001-1", c.numero)
        assertEquals(1, c.items.size)
        assertEquals(0.38, c.igv)
        assertNull(c.copy(clienteNombre = null).clienteNombre)
        assertEquals("Boleta", TipoComprobante.BOLETA.etiqueta)
    }

    @Test
    fun resumen_de_ventas_tiene_valores_por_defecto() {
        val r = ResumenVentas(
            "HOY", "Hoy", "2026-11-17", "2026-11-17", "HORA", 100.0, 5, 20.0, 10,
            0, 0.0, 80.0, 25.0, emptyList(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(0, r.boletasEmitidas)
        assertEquals(0, r.facturasEmitidas)
        assertTrue(r.porVendedor.isEmpty())
        assertTrue(r.serieAnterior.isEmpty())
        assertEquals(0, r.serieTabla.totalPaginas)
        assertEquals(0L, r.topProductosTabla.totalElementos)
        assertEquals("Año", Periodo.ANIO.etiqueta)
        assertEquals("Día", Periodo.DIA.etiqueta)
    }

    // ---------- Usuarios y auditoria ----------

    @Test
    fun usuario_rol_y_datos_del_usuario() {
        val u = Usuario(1, "vendedor", "Vendedor", "VENDEDOR", true, false)
        assertTrue(u.activo)
        assertFalse(u.bloqueado)
        assertNull(u.passwordTemporal)
        assertFalse(u.debeCambiarPassword)

        val datos = DatosUsuario("vendedor", "Ana", "Pérez", "12345678", "987654321", "ana@megafarma.pe", "VENDEDOR")
        assertEquals("ana@megafarma.pe", datos.correo)

        val rol = Rol("ADMIN", "Todo", listOf("USUARIOS_ADMINISTRAR"))
        assertEquals(1, rol.permisos.size)
        assertEquals("Todo", rol.descripcion)
    }

    @Test
    fun bitacora_de_seguridad() {
        val registro = RegistroAuditoria(1, "2026-11-17", "admin", "LOGIN", "Ingreso correcto", "127.0.0.1", true)
        assertTrue(registro.exito)
        assertNull(registro.copy(detalle = null).detalle)
        assertEquals("LOGIN", registro.accion)

        val pagina = PaginaAuditoria(listOf(registro), 0, 1, 1)
        assertEquals(1, pagina.registros.size)
        assertEquals(1, pagina.totalElementos)
    }

    // ---------- Utilidades ----------

    private fun venta(estado: String = "EMITIDA") = Venta(
        1, "B001-1", "2026-11-17T09:00", estado, "EFECTIVO", null, "admin", 2.5, null, listOf(detalle())
    )

    private fun detalle() = DetalleVenta("Paracetamol", "L-001", "2027-01-31", 1, 2.5, 2.5)
}
