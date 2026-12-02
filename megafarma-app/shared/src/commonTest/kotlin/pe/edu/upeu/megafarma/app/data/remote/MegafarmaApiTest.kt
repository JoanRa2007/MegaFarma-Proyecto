package pe.edu.upeu.megafarma.app.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import pe.edu.upeu.megafarma.app.AlmacenEnMemoria
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.core.TAMANIO_TABLA
import pe.edu.upeu.megafarma.app.data.local.SesionManager
import pe.edu.upeu.megafarma.app.data.remote.dto.AbonoDto
import pe.edu.upeu.megafarma.app.data.remote.dto.CambioPasswordDto
import pe.edu.upeu.megafarma.app.data.remote.dto.LineaVentaDto
import pe.edu.upeu.megafarma.app.data.remote.dto.LoginRequestDto
import pe.edu.upeu.megafarma.app.data.remote.dto.PagoDto
import pe.edu.upeu.megafarma.app.data.remote.dto.RecepcionDto
import pe.edu.upeu.megafarma.app.data.remote.dto.UsuarioRequestDto
import pe.edu.upeu.megafarma.app.data.remote.dto.VentaRequestDto
import pe.edu.upeu.megafarma.app.jsonDePrueba
import pe.edu.upeu.megafarma.app.sesionDePrueba
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MegafarmaApiTest {

    private val almacen = AlmacenEnMemoria()
    private val json = jsonDePrueba()
    private val sesion = SesionManager(almacen, json).apply { cambiarServidor("http://api.test") }
    private val peticiones = mutableListOf<HttpRequestData>()

    private fun api(
        tipo: ContentType = ContentType.Application.Json,
        manejador: (HttpRequestData) -> Pair<String, HttpStatusCode>
    ): MegafarmaApi {
        val engine = MockEngine { request ->
            peticiones += request
            val (cuerpo, estado) = manejador(request)
            respond(
                content = cuerpo,
                status = estado,
                headers = headersOf(HttpHeaders.ContentType, tipo.toString())
            )
        }
        return MegafarmaApi(cliente(engine), sesion)
    }

    private fun cliente(engine: MockEngine) = HttpClient(engine) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    private fun apiQueDevuelve(cuerpo: String, estado: HttpStatusCode = HttpStatusCode.OK) =
        api { cuerpo to estado }

    // ---------- Respuestas correctas ----------

    @Test
    fun productos_arma_la_url_y_los_filtros() = runTest {
        val api = apiQueDevuelve("""{"contenido":[],"pagina":0,"totalPaginas":0,"totalElementos":0}""")

        val r = api.productos("para", incluirInactivos = true, soloInactivos = false, pagina = 2, tamanio = 10)

        assertIs<Resultado.Exito<*>>(r)
        val peticion = peticiones.single()
        assertEquals(HttpMethod.Get, peticion.method)
        assertEquals("/api/v1/productos", peticion.url.encodedPath)
        assertEquals("para", peticion.url.parameters["q"])
        assertEquals("true", peticion.url.parameters["incluirInactivos"])
        assertEquals("false", peticion.url.parameters["soloInactivos"])
        assertEquals("2", peticion.url.parameters["pagina"])
        assertEquals("10", peticion.url.parameters["tamanio"])
    }

    @Test
    fun la_busqueda_rapida_usa_cien_filas_y_omite_el_texto_vacio() = runTest {
        val api = apiQueDevuelve("""{"contenido":[]}""")
        api.productos("", incluirInactivos = false)

        val peticion = peticiones.single()
        assertNull(peticion.url.parameters["q"])
        assertEquals("100", peticion.url.parameters["tamanio"])
    }

    @Test
    fun ventas_solo_manda_las_fechas_cuando_existen() = runTest {
        val api = apiQueDevuelve("""{"contenido":[]}""")
        api.ventas(null, null, 0, TAMANIO_TABLA)

        val peticion = peticiones.single()
        assertNull(peticion.url.parameters["desde"])
        assertNull(peticion.url.parameters["hasta"])
        assertEquals("0", peticion.url.parameters["pagina"])
        assertEquals("10", peticion.url.parameters["tamanio"])
    }

    @Test
    fun ventas_con_rango_de_fechas() = runTest {
        val api = apiQueDevuelve("""{"contenido":[]}""")
        api.ventas("2026-11-01", "2026-11-30", 1, 10)

        val peticion = peticiones.single()
        assertEquals("2026-11-01", peticion.url.parameters["desde"])
        assertEquals("2026-11-30", peticion.url.parameters["hasta"])
        assertEquals("1", peticion.url.parameters["pagina"])
    }

    @Test
    fun registrar_venta_envia_el_cuerpo_json() = runTest {
        val api = apiQueDevuelve(
            """{"id":6,"numero":"B001-00000006","fecha":"2026-11-17","estado":"EMITIDA","medioPago":"EFECTIVO","total":2.5}"""
        )
        val request = VentaRequestDto(
            detalles = listOf(LineaVentaDto(1, 2)),
            claveIdempotencia = "clave-abc",
            pagos = listOf(PagoDto("EFECTIVO", 5.0, null)),
            tipoComprobante = "BOLETA"
        )

        val r = api.registrarVenta(request)

        assertIs<Resultado.Exito<*>>(r)
        val peticion = peticiones.single()
        assertEquals(HttpMethod.Post, peticion.method)
        assertEquals("/api/v1/ventas", peticion.url.encodedPath)
        val cuerpo = peticion.body.toByteArray().decodeToString()
        assertTrue(cuerpo.contains("clave-abc"))
        assertTrue(cuerpo.contains("BOLETA"))
    }

    @Test
    fun los_endpoints_que_no_devuelven_datos_no_intentan_parsear_json() = runTest {
        val api = apiQueDevuelve("")
        assertIs<Resultado.Exito<Unit>>(api.logout())
        assertIs<Resultado.Exito<Unit>>(api.desactivarProducto(1))
    }

    @Test
    fun el_reporte_de_auditoria_devuelve_los_bytes() = runTest {
        val api = api(ContentType.Application.OctetStream) { "PK-contenido" to HttpStatusCode.OK }
        val r = api.descargarReporteAuditoria("admin", "LOGIN")
        assertIs<Resultado.Exito<ByteArray>>(r)
        assertEquals("PK-contenido", r.datos.decodeToString())
        assertEquals("admin", peticiones.single().url.parameters["usuario"])
        assertEquals("LOGIN", peticiones.single().url.parameters["accion"])
    }

    @Test
    fun el_reporte_de_auditoria_omite_los_filtros_vacios() = runTest {
        api(ContentType.Application.OctetStream) { "x" to HttpStatusCode.OK }
            .descargarReporteAuditoria("", "")
        val peticion = peticiones.single()
        assertNull(peticion.url.parameters["usuario"])
        assertNull(peticion.url.parameters["accion"])
    }

    @Test
    fun el_login_usa_la_url_absoluta_del_servidor() = runTest {
        val api = apiQueDevuelve("""{"token":"jwt","username":"admin","nombreCompleto":"Admin","rol":"ADMIN"}""")

        val r = api.login("http://localhost:8080", LoginRequestDto("admin", "Admin123"))

        assertIs<Resultado.Exito<*>>(r)
        val peticion = peticiones.single()
        assertEquals("http://localhost:8080/api/v1/auth/login", peticion.url.toString())
        assertEquals(HttpMethod.Post, peticion.method)
    }

    @Test
    fun vencimientos_manda_los_dias_solo_si_se_indican() = runTest {
        val api = apiQueDevuelve("[]")
        api.vencimientos(null)
        assertNull(peticiones.last().url.parameters["dias"])

        api.vencimientos(30)
        assertEquals("30", peticiones.last().url.parameters["dias"])
    }

    @Test
    fun los_usuarios_solo_mandan_la_busqueda_si_hay_texto() = runTest {
        val api = apiQueDevuelve("""{"contenido":[]}""")
        api.usuarios("", 0)
        assertNull(peticiones.last().url.parameters["q"])
        assertEquals("10", peticiones.last().url.parameters["tamanio"])

        api.usuarios("ana", 1)
        assertEquals("ana", peticiones.last().url.parameters["q"])
        assertEquals("1", peticiones.last().url.parameters["pagina"])
    }

    @Test
    fun el_dashboard_y_los_reportes_usan_sus_rutas() = runTest {
        val api = apiQueDevuelve(
            """{"periodo":"HOY","titulo":"Hoy","desde":"2026-11-17","hasta":"2026-11-17","agrupacion":"HORA"}"""
        )
        api.dashboard("HOY")
        assertEquals("/api/v1/dashboard", peticiones.last().url.encodedPath)
        assertEquals("HOY", peticiones.last().url.parameters["periodo"])

        api.reporteResumen("MES", null)
        assertEquals("/api/v1/reportes/resumen", peticiones.last().url.encodedPath)
        assertEquals("MES", peticiones.last().url.parameters["tipo"])
        assertNull(peticiones.last().url.parameters["fecha"])
        assertEquals("10", peticiones.last().url.parameters["tamanio"])

        api.reporteResumen("MES", "2026-11-17", 2, 3, 5)
        assertEquals("2026-11-17", peticiones.last().url.parameters["fecha"])
        assertEquals("2", peticiones.last().url.parameters["paginaSerie"])
        assertEquals("3", peticiones.last().url.parameters["paginaTop"])
        assertEquals("5", peticiones.last().url.parameters["tamanio"])

        api.masVendidos()
        assertEquals("/api/v1/reportes/mas-vendidos", peticiones.last().url.encodedPath)
        assertEquals("5", peticiones.last().url.parameters["limite"])
    }

    @Test
    fun las_operaciones_de_inventario_mandan_su_cuerpo() = runTest {
        val api = apiQueDevuelve("""{"id":1,"numeroLote":"L-1","fechaVencimiento":"2027-01-31"}""")

        api.darDeBaja(9, "Vencido")
        val peticion = peticiones.single()
        assertEquals("/api/v1/inventario/lotes/9/baja", peticion.url.encodedPath)
        assertTrue(peticion.body.toByteArray().decodeToString().contains("Vencido"))
    }

    @Test
    fun el_cambio_de_estado_de_un_usuario_usa_query() = runTest {
        val api = apiQueDevuelve("""{"id":1,"username":"u","nombreCompleto":"U","rol":"VENDEDOR"}""")
        api.cambiarEstadoUsuario(5, activo = false)

        val peticion = peticiones.single()
        assertEquals(HttpMethod.Patch, peticion.method)
        assertEquals("/api/v1/usuarios/5/estado", peticion.url.encodedPath)
        assertEquals("false", peticion.url.parameters["activo"])
    }

    // ---------- Errores ----------

    @Test
    fun un_401_con_sesion_abierta_la_cierra() = runTest {
        sesion.iniciar(sesionDePrueba())
        val api = apiQueDevuelve("""{"message":"token expirado"}""", HttpStatusCode.Unauthorized)

        val r = api.perfil()

        assertIs<Resultado.Error>(r)
        assertEquals(401, r.codigo)
        assertNull(sesion.sesion.value)
    }

    @Test
    fun un_401_sin_token_no_toca_la_sesion() = runTest {
        val api = apiQueDevuelve("""{"message":"no autorizado"}""", HttpStatusCode.Unauthorized)

        val r = api.perfil()

        assertIs<Resultado.Error>(r)
        assertEquals(401, r.codigo)
        assertNull(sesion.sesion.value)
    }

    @Test
    fun un_error_con_message_se_muestra_tal_cual() = runTest {
        val api = apiQueDevuelve("""{"message":"Stock insuficiente para el lote L-1"}""", HttpStatusCode.Conflict)
        val r = api.registrarVenta(
            VentaRequestDto(emptyList(), "k", emptyList(), "BOLETA")
        )
        assertIs<Resultado.Error>(r)
        assertEquals("Stock insuficiente para el lote L-1", r.mensaje)
        assertEquals(409, r.codigo)
    }

    @Test
    fun los_errores_de_validacion_se_unen() = runTest {
        val api = apiQueDevuelve(
            """{"validationErrors":{"dni":"8 dígitos","correo":"formato inválido"}}""",
            HttpStatusCode.BadRequest
        )
        val r = api.crearUsuario(UsuarioRequestDto("ana", "Ana", "Pérez", rol = "VENDEDOR"))
        assertIs<Resultado.Error>(r)
        assertTrue(r.mensaje.contains("8 dígitos"))
        assertTrue(r.mensaje.contains("formato inválido"))
        assertTrue(r.mensaje.contains(" · "))
    }

    @Test
    fun un_429_sin_mensaje_usa_el_texto_por_defecto() = runTest {
        val api = apiQueDevuelve("{}", HttpStatusCode.TooManyRequests)
        val r = api.login("http://api.test", LoginRequestDto("admin", "x"))
        assertIs<Resultado.Error>(r)
        assertEquals("Demasiados intentos. Espere un minuto e intente de nuevo.", r.mensaje)
        assertEquals(429, r.codigo)
    }

    @Test
    fun un_429_con_mensaje_lo_respeta() = runTest {
        val api = apiQueDevuelve("""{"message":"Espere 30 segundos"}""", HttpStatusCode.TooManyRequests)
        val r = api.login("http://api.test", LoginRequestDto("admin", "x"))
        assertIs<Resultado.Error>(r)
        assertEquals("Espere 30 segundos", r.mensaje)
    }

    @Test
    fun un_error_sin_json_muestra_el_codigo() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.InternalServerError) }
        val r = MegafarmaApi(cliente(engine), sesion).perfil()

        assertIs<Resultado.Error>(r)
        assertEquals("Error 500", r.mensaje)
        assertEquals(500, r.codigo)
    }

    @Test
    fun un_error_con_json_vacio_muestra_el_codigo() = runTest {
        val api = apiQueDevuelve("""{"otro":"campo"}""", HttpStatusCode.BadGateway)
        val r = api.perfil()
        assertIs<Resultado.Error>(r)
        assertEquals("Error 502", r.mensaje)
    }

    @Test
    fun sin_conexion_el_mensaje_nombra_al_servidor() = runTest {
        val engine = MockEngine { throw kotlinx.io.IOException("sin red") }
        val r = MegafarmaApi(cliente(engine), sesion).perfil()

        assertIs<Resultado.Error>(r)
        assertTrue(r.mensaje.contains("http://api.test"))
        assertTrue(r.mensaje.contains("no respondió"))
        assertNull(r.codigo)
    }

    @Test
    fun la_cancelacion_no_se_convierte_en_error() = runTest {
        val engine = MockEngine { throw CancellationException("cancelado") }

        assertFailsWith<CancellationException> {
            MegafarmaApi(cliente(engine), sesion).perfil()
        }
    }

    // ---------- Rutas del resto de la API ----------

    @Test
    fun las_rutas_del_catalogo() = runTest {
        val api = apiQueDevuelve("[]")
        api.categorias()
        assertEquals("/api/v1/categorias", peticiones.last().url.encodedPath)

        apiQueDevuelve("""{"id":1,"codigo":"P1","nombre":"N","precioVenta":1.0,"categoriaId":1}""")
            .activarProducto(1)
        assertEquals("/api/v1/productos/1/activar", peticiones.last().url.encodedPath)
        assertEquals(HttpMethod.Patch, peticiones.last().method)
    }

    @Test
    fun las_rutas_de_compras_y_traspaso() = runTest {
        val api = apiQueDevuelve("[]")

        api.compras()
        assertEquals("/api/v1/compras", peticiones.last().url.encodedPath)

        api.lineas(3)
        assertEquals("/api/v1/compras/3/lineas", peticiones.last().url.encodedPath)

        api.pagos(3)
        assertEquals("/api/v1/compras/3/pagos", peticiones.last().url.encodedPath)

        api.avisoTraspaso("inst-1")
        assertEquals("/api/v1/auth/traspaso/presencia", peticiones.last().url.encodedPath)
        assertEquals("inst-1", peticiones.last().url.parameters["instancia"])

        apiQueDevuelve("""{"estado":"ACEPTADA"}""").decidirTraspaso("id-1", true)
        assertEquals("/api/v1/auth/traspaso", peticiones.last().url.encodedPath)

        apiQueDevuelve("""{"token":"jwt"}""").continuarTraspaso("http://api.test", "sol-1", "123456")
        assertEquals("http://api.test/api/v1/auth/traspaso/continuar", peticiones.last().url.toString())
    }

    @Test
    fun las_rutas_de_ventas_y_comprobantes() = runTest {
        val api = apiQueDevuelve("""{"id":1,"fecha":"2026-11-17","estado":"EMITIDA","medioPago":"EFECTIVO","total":1.0}""")

        api.venta(1)
        assertEquals("/api/v1/ventas/1", peticiones.last().url.encodedPath)

        api.anularVenta(1, "Error")
        assertEquals("/api/v1/ventas/1/anular", peticiones.last().url.encodedPath)
        assertTrue(peticiones.last().body.toByteArray().decodeToString().contains("Error"))

        apiQueDevuelve(
            """{"tipo":"BOLETA","numero":"B001-1","fechaEmision":"2026-11-17","estado":"EMITIDO","emisorRuc":"1","emisorRazonSocial":"B","emisorDireccion":"D","opGravada":1.0,"igv":0.18,"total":1.18}"""
        ).comprobante(1)
        assertEquals("/api/v1/ventas/1/comprobante", peticiones.last().url.encodedPath)

        api(ContentType.Text.Xml) { "<xml/>" to HttpStatusCode.OK }.comprobanteXml(1)
        assertEquals("/api/v1/ventas/1/comprobante/xml", peticiones.last().url.encodedPath)
    }

    @Test
    fun las_rutas_de_inventario_alertas_y_reportes() = runTest {
        val api = apiQueDevuelve("""{"productoId":1,"codigo":"P1","nombre":"N"}""")
        api.stock(1)
        assertEquals("/api/v1/inventario/stock/1", peticiones.last().url.encodedPath)

        apiQueDevuelve("""{"productosBajoMinimo":1,"lotesPorVencer":2,"lotesVencidos":3,"diasConsiderados":30}""")
            .resumenAlertas()
        assertEquals("/api/v1/alertas/resumen", peticiones.last().url.encodedPath)

        apiQueDevuelve("[]").stockMinimo()
        assertEquals("/api/v1/alertas/stock-minimo", peticiones.last().url.encodedPath)

        apiQueDevuelve("""{"desde":"a","hasta":"b"}""").reporteVentas()
        assertEquals("/api/v1/reportes/ventas", peticiones.last().url.encodedPath)

        apiQueDevuelve("""{"productosConStock":1,"unidadesTotales":2,"valorAPrecioVenta":3.0}""").reporteInventario()
        assertEquals("/api/v1/reportes/inventario", peticiones.last().url.encodedPath)
    }

    @Test
    fun las_rutas_de_usuario_y_roles() = runTest {
        val api = apiQueDevuelve("""{"id":1,"username":"u","nombreCompleto":"U","rol":"VENDEDOR"}""")

        api.perfil()
        assertEquals("/api/v1/auth/me", peticiones.last().url.encodedPath)

        apiQueDevuelve("").cambiarPassword(CambioPasswordDto("a", "b"))
        assertEquals("/api/v1/auth/password", peticiones.last().url.encodedPath)
        assertEquals(HttpMethod.Put, peticiones.last().method)

        api.crearUsuario(UsuarioRequestDto("u", "U", "P", rol = "VENDEDOR"))
        assertEquals("/api/v1/usuarios", peticiones.last().url.encodedPath)

        api.actualizarUsuario(4, UsuarioRequestDto("u", "U", "P", rol = "VENDEDOR"))
        assertEquals("/api/v1/usuarios/4", peticiones.last().url.encodedPath)
        assertEquals(HttpMethod.Put, peticiones.last().method)

        apiQueDevuelve("""{"id":1,"username":"u","nombreCompleto":"U","rol":"VENDEDOR"}""").restablecerPassword(4)
        assertEquals("/api/v1/usuarios/4/restablecer-password", peticiones.last().url.encodedPath)

        apiQueDevuelve("[]").roles()
        assertEquals("/api/v1/roles", peticiones.last().url.encodedPath)

        apiQueDevuelve("""{"contenido":[]}""").auditoria("", "", 0)
        assertNull(peticiones.last().url.parameters["usuario"])
        assertNull(peticiones.last().url.parameters["accion"])
        assertEquals("10", peticiones.last().url.parameters["tamanio"])

        api.auditoria("admin", "LOGIN", 2)
        assertEquals("admin", peticiones.last().url.parameters["usuario"])
        assertEquals("LOGIN", peticiones.last().url.parameters["accion"])
        assertEquals("2", peticiones.last().url.parameters["pagina"])
    }

    @Test
    fun recibir_y_abonar_una_compra() = runTest {
        apiQueDevuelve("").recibir(
            RecepcionDto(
                proveedor = "Droguería",
                factura = "F001-1",
                lineas = emptyList()
            )
        )
        assertEquals("/api/v1/compras", peticiones.last().url.encodedPath)

        apiQueDevuelve("").abonar(3, AbonoDto("clave-1", 10.0, "EFECTIVO", "ref-1"))
        assertEquals("/api/v1/compras/3/pagos", peticiones.last().url.encodedPath)
    }

    @Test
    fun los_clientes_solo_mandan_la_busqueda_si_hay_texto() = runTest {
        val api = apiQueDevuelve("""{"contenido":[]}""")
        api.clientes("")
        assertNull(peticiones.last().url.parameters["q"])
        assertEquals("20", peticiones.last().url.parameters["tamanio"])

        api.clientes("ana")
        assertEquals("ana", peticiones.last().url.parameters["q"])
    }
}
