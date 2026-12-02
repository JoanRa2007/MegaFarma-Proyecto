package pe.edu.upeu.megafarma.app.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import pe.edu.upeu.megafarma.app.AlmacenEnMemoria
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.data.local.SesionManager
import pe.edu.upeu.megafarma.app.data.remote.MegafarmaApi
import pe.edu.upeu.megafarma.app.domain.model.Categoria
import pe.edu.upeu.megafarma.app.domain.model.Cliente
import pe.edu.upeu.megafarma.app.domain.model.Comprobante
import pe.edu.upeu.megafarma.app.domain.model.DatosCliente
import pe.edu.upeu.megafarma.app.domain.model.DatosProducto
import pe.edu.upeu.megafarma.app.domain.model.DatosUsuario
import pe.edu.upeu.megafarma.app.domain.model.Lote
import pe.edu.upeu.megafarma.app.domain.model.LineaVenta
import pe.edu.upeu.megafarma.app.domain.model.MedioPago
import pe.edu.upeu.megafarma.app.domain.model.NuevaEntrada
import pe.edu.upeu.megafarma.app.domain.model.NuevaVenta
import pe.edu.upeu.megafarma.app.domain.model.NuevoPago
import pe.edu.upeu.megafarma.app.domain.model.Pagina
import pe.edu.upeu.megafarma.app.domain.model.PaginaAuditoria
import pe.edu.upeu.megafarma.app.domain.model.PaginaVentas
import pe.edu.upeu.megafarma.app.domain.model.Periodo
import pe.edu.upeu.megafarma.app.domain.model.Producto
import pe.edu.upeu.megafarma.app.domain.model.ProductoVendido
import pe.edu.upeu.megafarma.app.domain.model.ReporteInventario
import pe.edu.upeu.megafarma.app.domain.model.ReporteVentas
import pe.edu.upeu.megafarma.app.domain.model.ResumenAlertas
import pe.edu.upeu.megafarma.app.domain.model.ResumenVentas
import pe.edu.upeu.megafarma.app.domain.model.Rol
import pe.edu.upeu.megafarma.app.domain.model.StockProducto
import pe.edu.upeu.megafarma.app.domain.model.TipoComprobante
import pe.edu.upeu.megafarma.app.domain.model.Usuario
import pe.edu.upeu.megafarma.app.domain.model.Venta
import pe.edu.upeu.megafarma.app.domain.repository.ResultadoAcceso
import pe.edu.upeu.megafarma.app.jsonDePrueba
import pe.edu.upeu.megafarma.app.sesionDePrueba
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RepositoriosImplTest {

    private val almacen = AlmacenEnMemoria()
    private val sesion = SesionManager(almacen, jsonDePrueba()).apply { cambiarServidor("http://api.test") }
    private val peticiones = mutableListOf<HttpRequestData>()

    private fun api(
        respuestas: Map<String, String>,
        estados: Map<String, HttpStatusCode> = emptyMap()
    ): MegafarmaApi {
        val engine = MockEngine { peticion ->
            peticiones += peticion
            val clave = claveDe(peticion, respuestas.keys)
                ?: error("Sin respuesta preparada para ${peticion.method.value} ${peticion.url.encodedPath}")
            respond(
                content = respuestas.getValue(clave),
                status = estados[clave] ?: HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        return MegafarmaApi(client, sesion)
    }

    private fun claveDe(peticion: HttpRequestData, claves: Set<String>): String? =
        claves.firstOrNull { it == "${peticion.method.value} ${peticion.url.encodedPath}" }
            ?: claves.firstOrNull { it == peticion.url.encodedPath }
            ?: claves.filter { peticion.url.encodedPath.startsWith(it) }.maxByOrNull { it.length }

    private suspend fun cuerpo(peticion: HttpRequestData) = peticion.body.toByteArray().decodeToString()
    private fun ultima() = peticiones.last()

    // ---------- Autenticacion ----------

    @Test
    fun iniciar_sesion_con_token_guarda_la_sesion_y_el_servidor() = runTest {
        val repo = AuthRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/auth/login" to
                        """{"token":"jwt","username":"admin","nombreCompleto":"Admin","rol":"ADMIN","permisos":["VENTAS_LEER"]}"""
                )
            ),
            sesion
        )

        val r = repo.iniciarSesion("admin", "Admin123", "http://nuevo:8080")

        assertIs<Resultado.Exito<ResultadoAcceso>>(r)
        assertEquals("http://nuevo:8080", sesion.servidor)
        assertEquals("jwt", sesion.token)
        assertTrue(sesion.sesion.value!!.permisos.contains("VENTAS_LEER"))
    }

    @Test
    fun un_traspaso_pendiente_no_abre_la_sesion() = runTest {
        val repo = AuthRepositoryImpl(
            api(mapOf("/api/v1/auth/traspaso/continuar" to """{"estado":"PENDIENTE","solicitud":"sol-1"}""")),
            sesion
        )

        val r = repo.continuarTraspaso("http://api.test", "sol-1", null)

        assertIs<Resultado.Exito<ResultadoAcceso>>(r)
        assertEquals("PENDIENTE", r.datos.estado)
        assertNull(sesion.sesion.value)
    }

    @Test
    fun un_login_fallido_no_cambia_el_servidor_ni_la_sesion() = runTest {
        val repo = AuthRepositoryImpl(
            api(
                mapOf("/api/v1/auth/login" to """{"message":"Credenciales inválidas"}"""),
                estados = mapOf("/api/v1/auth/login" to HttpStatusCode.Unauthorized)
            ),
            sesion
        )

        val r = repo.iniciarSesion("admin", "mala", "http://otro:8080")

        assertIs<Resultado.Error>(r)
        assertEquals("Credenciales inválidas", r.mensaje)
        assertEquals("http://api.test", sesion.servidor)
        assertNull(sesion.sesion.value)
    }

    @Test
    fun cerrar_sesion_revoca_el_token_cuando_existe() = runTest {
        sesion.iniciar(sesionDePrueba())
        val repo = AuthRepositoryImpl(api(mapOf("/api/v1/auth/logout" to "")), sesion)

        repo.cerrarSesion()

        assertEquals("/api/v1/auth/logout", ultima().url.encodedPath)
        assertNull(sesion.sesion.value)
    }

    @Test
    fun cerrar_sesion_sin_token_no_llama_al_servidor() = runTest {
        val repo = AuthRepositoryImpl(api(emptyMap()), sesion)

        repo.cerrarSesion()

        assertTrue(peticiones.isEmpty())
        assertNull(sesion.sesion.value)
    }

    @Test
    fun el_perfil_se_convierte_al_modelo_de_dominio() = runTest {
        val repo = AuthRepositoryImpl(
            api(mapOf("/api/v1/auth/me" to """{"id":2,"username":"ana","nombreCompleto":"Ana Pérez","rol":"VENDEDOR","activo":false}""")),
            sesion
        )

        val r = repo.perfil()

        assertIs<Resultado.Exito<Usuario>>(r)
        assertEquals("ana", r.datos.username)
        assertFalse(r.datos.activo)
    }

    @Test
    fun cambiar_la_contrasena_limpia_la_marca_de_cambio_obligatorio() = runTest {
        sesion.iniciar(sesionDePrueba(debeCambiarPassword = true))
        val repo = AuthRepositoryImpl(api(mapOf("/api/v1/auth/password" to "")), sesion)

        val r = repo.cambiarPassword("vieja", "nueva")

        assertIs<Resultado.Exito<Unit>>(r)
        assertEquals(false, sesion.sesion.value!!.debeCambiarPassword)
    }

    @Test
    fun si_cambiar_la_contrasena_falla_no_se_limpia_la_marca() = runTest {
        sesion.iniciar(sesionDePrueba(debeCambiarPassword = true))
        val repo = AuthRepositoryImpl(
            api(
                mapOf("/api/v1/auth/password" to """{"message":"La actual no coincide"}"""),
                estados = mapOf("/api/v1/auth/password" to HttpStatusCode.BadRequest)
            ),
            sesion
        )

        val r = repo.cambiarPassword("vieja", "nueva")

        assertIs<Resultado.Error>(r)
        assertTrue(sesion.sesion.value!!.debeCambiarPassword)
    }

    // ---------- Productos ----------

    @Test
    fun buscar_productos_convierte_la_pagina() = runTest {
        val repo = ProductoRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/productos" to
                        """{"contenido":[{"id":1,"codigo":"P001","nombre":"Paracetamol","precioVenta":2.5,"categoriaId":2,"stockDisponible":9}],"pagina":1,"totalPaginas":3,"totalElementos":25}"""
                )
            )
        )

        val r = repo.buscar("para", false)

        assertIs<Resultado.Exito<List<Producto>>>(r)
        assertEquals(1, r.datos.size)
        assertEquals("P001", r.datos.single().codigo)
        assertEquals(9, r.datos.single().stockDisponible)
        assertEquals("false", ultima().url.parameters["incluirInactivos"])
    }

    @Test
    fun buscar_pagina_conserva_la_paginacion() = runTest {
        val repo = ProductoRepositoryImpl(
            api(mapOf("/api/v1/productos" to """{"contenido":[],"pagina":2,"totalPaginas":4,"totalElementos":33}"""))
        )

        val r = repo.buscarPagina("", false, true, 2, 10)

        assertIs<Resultado.Exito<Pagina<Producto>>>(r)
        assertEquals(2, r.datos.pagina)
        assertEquals(4, r.datos.totalPaginas)
        assertEquals(33L, r.datos.totalElementos)
        assertEquals("true", ultima().url.parameters["soloInactivos"])
    }

    @Test
    fun las_categorias_se_convierten() = runTest {
        val repo = ProductoRepositoryImpl(api(mapOf("/api/v1/categorias" to """[{"id":2,"nombre":"Analgésicos"}]""")))

        val r = repo.categorias()

        assertIs<Resultado.Exito<List<Categoria>>>(r)
        assertEquals("Analgésicos", r.datos.single().nombre)
    }

    @Test
    fun guardar_un_producto_nuevo_usa_post() = runTest {
        val repo = ProductoRepositoryImpl(
            api(mapOf("/api/v1/productos" to """{"id":9,"codigo":"P009","nombre":"Ibuprofeno","precioVenta":3.0,"categoriaId":2}"""))
        )
        val datos = DatosProducto("P009", "Ibuprofeno", "Ibuprofeno", "Caja", "Genfar", 3.0, 5, false, 2)

        val r = repo.guardar(null, datos)

        assertIs<Resultado.Exito<Producto>>(r)
        assertEquals(9L, r.datos.id)
        assertEquals(HttpMethod.Post, ultima().method)
        assertEquals("/api/v1/productos", ultima().url.encodedPath)
        assertTrue(cuerpo(ultima()).contains("P009"))
    }

    @Test
    fun guardar_un_producto_existente_usa_put() = runTest {
        val repo = ProductoRepositoryImpl(
            api(mapOf("/api/v1/productos/9" to """{"id":9,"codigo":"P009","nombre":"Ibuprofeno","precioVenta":3.5,"categoriaId":2}"""))
        )
        val datos = DatosProducto("P009", "Ibuprofeno", null, null, null, 3.5, 5, false, 2)

        val r = repo.guardar(9, datos)

        assertIs<Resultado.Exito<Producto>>(r)
        assertEquals(3.5, r.datos.precioVenta)
        assertEquals(HttpMethod.Put, ultima().method)
    }

    @Test
    fun desactivar_y_activar_un_producto() = runTest {
        val repo = ProductoRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/productos/9" to "",
                    "/api/v1/productos/9/activar" to
                        """{"id":9,"codigo":"P009","nombre":"Ibuprofeno","precioVenta":3.0,"categoriaId":2,"activo":true}"""
                )
            )
        )

        assertIs<Resultado.Exito<Unit>>(repo.desactivar(9))
        assertEquals(HttpMethod.Delete, ultima().method)

        val activado = repo.activar(9)
        assertIs<Resultado.Exito<Producto>>(activado)
        assertTrue(activado.datos.activo)
        assertEquals(HttpMethod.Patch, ultima().method)
    }

    // ---------- Inventario ----------

    @Test
    fun el_stock_y_las_alertas_se_convierten() = runTest {
        val repo = InventarioRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/inventario/stock/1" to
                        """{"productoId":1,"codigo":"P001","nombre":"Paracetamol","stockRegistrado":150,"stockDisponible":149,"stockMinimo":5,"bajoMinimo":false,"lotes":[]}""",
                    "/api/v1/alertas/resumen" to
                        """{"productosBajoMinimo":1,"lotesPorVencer":2,"lotesVencidos":3,"diasConsiderados":30,"lotesCriticos":1}"""
                )
            )
        )

        val stock = repo.stock(1)
        assertIs<Resultado.Exito<StockProducto>>(stock)
        assertEquals(149, stock.datos.stockDisponible)
        assertEquals("Paracetamol", stock.datos.nombre)

        val resumen = repo.resumenAlertas()
        assertIs<Resultado.Exito<ResumenAlertas>>(resumen)
        assertEquals(1, resumen.datos.productosBajoMinimo)
        assertEquals(1, resumen.datos.lotesCriticos)
    }

    @Test
    fun registrar_una_entrada_limpia_los_espacios() = runTest {
        val repo = InventarioRepositoryImpl(
            api(mapOf("/api/v1/inventario/entradas" to """{"id":7,"numeroLote":"L-7","fechaVencimiento":"2027-05-31","cantidadActual":50}"""))
        )

        val r = repo.registrarEntrada(NuevaEntrada(1, "  L-7 ", " 2027-05-31 ", 50, 1.75), "clave-1")

        assertIs<Resultado.Exito<Lote>>(r)
        assertEquals(50, r.datos.cantidadActual)
        val enviado = cuerpo(ultima())
        assertTrue(enviado.contains("\"numeroLote\":\"L-7\""))
        assertTrue(enviado.contains("\"fechaVencimiento\":\"2027-05-31\""))
        assertTrue(enviado.contains("clave-1"))
    }

    @Test
    fun dar_de_baja_un_lote_manda_el_motivo() = runTest {
        val repo = InventarioRepositoryImpl(
            api(mapOf("/api/v1/inventario/lotes/7/baja" to """{"id":7,"numeroLote":"L-7","fechaVencimiento":"2027-05-31","dadoDeBaja":true}"""))
        )

        val r = repo.darDeBaja(7, "Vencido")

        assertIs<Resultado.Exito<Lote>>(r)
        assertTrue(r.datos.dadoDeBaja)
        assertTrue(cuerpo(ultima()).contains("Vencido"))
    }

    @Test
    fun stock_minimo_y_vencimientos_devuelven_listas() = runTest {
        val repo = InventarioRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/alertas/stock-minimo" to
                        """[{"productoId":1,"codigo":"P001","nombre":"Paracetamol","stockDisponible":2,"bajoMinimo":true}]""",
                    "/api/v1/alertas/vencimientos" to
                        """[{"id":1,"numeroLote":"L-1","fechaVencimiento":"2027-01-31","diasParaVencer":60}]"""
                )
            )
        )

        val minimo = repo.stockMinimo()
        assertIs<Resultado.Exito<List<StockProducto>>>(minimo)
        assertTrue(minimo.datos.single().bajoMinimo)

        val vencen = repo.vencimientos(30)
        assertIs<Resultado.Exito<List<Lote>>>(vencen)
        assertEquals("L-1", vencen.datos.single().numeroLote)
        assertEquals("30", ultima().url.parameters["dias"])
    }

    // ---------- Ventas ----------

    @Test
    fun registrar_una_venta_arma_el_cuerpo() = runTest {
        val repo = VentaRepositoryImpl(
            api(mapOf("/api/v1/ventas" to """{"id":6,"fecha":"2026-11-17","estado":"EMITIDA","medioPago":"EFECTIVO","total":5.0}"""))
        )
        val venta = NuevaVenta(
            lineas = listOf(LineaVenta(1, 2)),
            pagos = listOf(NuevoPago(MedioPago.EFECTIVO, 10.0, "  ")),
            tipoComprobante = TipoComprobante.BOLETA,
            cliente = Cliente(3, "DNI", "12345678", "Ana", null)
        )

        val r = repo.registrar(venta, "clave-xyz")

        assertIs<Resultado.Exito<Venta>>(r)
        assertEquals(6L, r.datos.id)
        val enviado = cuerpo(ultima())
        assertTrue(enviado.contains("clave-xyz"))
        assertTrue(enviado.contains("\"productoId\":1"))
        assertTrue(enviado.contains("\"cantidad\":2"))
        assertTrue(enviado.contains("\"clienteId\":3"))
        assertTrue(enviado.contains("\"tipoComprobante\":\"BOLETA\""))
    }

    @Test
    fun los_comprobantes_y_su_xml() = runTest {
        val repo = VentaRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/ventas/6/comprobante" to
                        """{"tipo":"BOLETA","numero":"B001-00000006","fechaEmision":"2026-11-17","estado":"EMITIDO","emisorRuc":"20123456789","emisorRazonSocial":"Botica","emisorDireccion":"Puno","opGravada":2.12,"igv":0.38,"total":2.5}"""
                )
            )
        )

        val c = repo.comprobante(6)

        assertIs<Resultado.Exito<Comprobante>>(c)
        assertEquals("B001-00000006", c.datos.numero)
        assertEquals(2.5, c.datos.total)
    }

    @Test
    fun listar_buscar_y_anular_ventas() = runTest {
        val repo = VentaRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/ventas/6" to
                        """{"id":6,"numero":"B001-00000006","fecha":"2026-11-17","estado":"EMITIDA","medioPago":"EFECTIVO","total":2.5}""",
                    "/api/v1/ventas" to
                        """{"contenido":[{"id":6,"fecha":"2026-11-17","estado":"EMITIDA","medioPago":"EFECTIVO","total":2.5}],"pagina":0,"totalPaginas":1,"totalElementos":1}"""
                )
            )
        )

        val lista = repo.listar("2026-11-01", "2026-11-30", 0, 10)
        assertIs<Resultado.Exito<PaginaVentas>>(lista)
        assertEquals(1, lista.datos.ventas.size)
        assertEquals(1L, lista.datos.totalElementos)

        val detalle = repo.buscar(6)
        assertIs<Resultado.Exito<Venta>>(detalle)
        assertEquals("B001-00000006", detalle.datos.numero)

        val anulada = repo.anular(6, "Error de digitación")
        assertIs<Resultado.Exito<Venta>>(anulada)
        assertEquals("/api/v1/ventas/6/anular", ultima().url.encodedPath)
        assertTrue(cuerpo(ultima()).contains("Error de digitación"))
    }

    // ---------- Reportes ----------

    @Test
    fun los_reportes_se_convierten_al_dominio() = runTest {
        val repo = ReporteRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/reportes/ventas" to
                        """{"desde":"2026-11-01","hasta":"2026-11-30","cantidadVentas":10,"totalVendido":200.0}""",
                    "/api/v1/reportes/mas-vendidos" to
                        """[{"codigo":"P001","nombre":"Paracetamol","unidadesVendidas":7,"importe":17.5}]""",
                    "/api/v1/reportes/inventario" to
                        """{"productosConStock":10,"unidadesTotales":100,"valorAPrecioVenta":500.0}""",
                    "/api/v1/dashboard" to
                        """{"periodo":"MES","titulo":"Mes","desde":"2026-11-01","hasta":"2026-11-30","agrupacion":"DIA"}""",
                    "/api/v1/reportes/resumen" to
                        """{"periodo":"MES","titulo":"Mes","desde":"2026-11-01","hasta":"2026-11-30","agrupacion":"DIA"}"""
                )
            )
        )

        val ventas = repo.ventas()
        assertIs<Resultado.Exito<ReporteVentas>>(ventas)
        assertEquals(200.0, ventas.datos.totalVendido)

        val mas = repo.masVendidos()
        assertIs<Resultado.Exito<List<ProductoVendido>>>(mas)
        assertEquals(7L, mas.datos.single().unidades)

        val inv = repo.inventario()
        assertIs<Resultado.Exito<ReporteInventario>>(inv)
        assertEquals(500.0, inv.datos.valorTotal)

        val tablero = repo.dashboard(Periodo.MES)
        assertIs<Resultado.Exito<ResumenVentas>>(tablero)
        assertEquals("MES", tablero.datos.periodo)
        assertEquals("MES", ultima().url.parameters["periodo"])

        val resumen = repo.resumen(Periodo.MES, "2026-11-17", 1, 0, 10)
        assertIs<Resultado.Exito<ResumenVentas>>(resumen)
        assertEquals("MES", ultima().url.parameters["tipo"])
        assertEquals("1", ultima().url.parameters["paginaSerie"])
    }

    // ---------- Clientes ----------

    @Test
    fun buscar_y_crear_clientes() = runTest {
        val repo = ClienteRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/clientes" to
                        """{"contenido":[{"id":3,"tipoDocumento":"DNI","numeroDocumento":"12345678","nombre":"Ana"}]}""",
                    "POST /api/v1/clientes" to
                        """{"id":3,"tipoDocumento":"DNI","numeroDocumento":"12345678","nombre":"Ana"}"""
                )
            )
        )

        val r = repo.buscar("ana")
        assertIs<Resultado.Exito<List<Cliente>>>(r)
        assertEquals("Ana", r.datos.single().nombre)

        val creado = repo.crear(DatosCliente("DNI", " 12345678 ", " Ana ", ""))
        assertIs<Resultado.Exito<Cliente>>(creado)
        assertEquals(3L, creado.datos.id)
        val enviado = cuerpo(ultima())
        assertTrue(enviado.contains("\"numeroDocumento\":\"12345678\""))
        assertTrue(enviado.contains("\"nombre\":\"Ana\""))
    }

    // ---------- Usuarios ----------

    @Test
    fun listar_usuarios_y_roles() = runTest {
        val repo = UsuarioRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/usuarios" to
                        """{"contenido":[{"id":1,"username":"admin","nombreCompleto":"Admin","rol":"ADMIN"}],"pagina":0,"totalPaginas":1,"totalElementos":1}""",
                    "/api/v1/roles" to """[{"nombre":"ADMIN","descripcion":"Todo","permisos":["X"]}]"""
                )
            )
        )

        val lista = repo.listar("adm", 0, 10)
        assertIs<Resultado.Exito<Pagina<Usuario>>>(lista)
        assertEquals("admin", lista.datos.elementos.single().username)

        val roles = repo.roles()
        assertIs<Resultado.Exito<List<Rol>>>(roles)
        assertEquals("ADMIN", roles.datos.single().nombre)
    }

    @Test
    fun guardar_un_usuario_limpia_los_campos_opcionales() = runTest {
        val repo = UsuarioRepositoryImpl(
            api(mapOf("/api/v1/usuarios" to """{"id":5,"username":"ana","nombreCompleto":"Ana Pérez","rol":"VENDEDOR"}"""))
        )
        val datos = DatosUsuario("  ana ", " Ana ", " Pérez ", "  ", "", "ana@x.pe", "VENDEDOR")

        val r = repo.guardar(null, datos)

        assertIs<Resultado.Exito<Usuario>>(r)
        assertEquals("ana", r.datos.username)
        assertEquals(HttpMethod.Post, ultima().method)
        val enviado = cuerpo(ultima())
        assertTrue(enviado.contains("\"username\":\"ana\""))
        assertTrue(enviado.contains("\"nombres\":\"Ana\""))
        assertFalse(enviado.contains("\"dni\":\"\""))
    }

    @Test
    fun actualizar_un_usuario_usa_put() = runTest {
        val repo = UsuarioRepositoryImpl(
            api(mapOf("/api/v1/usuarios/5" to """{"id":5,"username":"ana","nombreCompleto":"Ana Pérez","rol":"VENDEDOR"}"""))
        )

        val r = repo.guardar(5, DatosUsuario("ana", "Ana", "Pérez", "12345678", "987654321", "ana@x.pe", "VENDEDOR"))

        assertIs<Resultado.Exito<Usuario>>(r)
        assertEquals(HttpMethod.Put, ultima().method)
    }

    @Test
    fun cambiar_estado_restablecer_y_bitacora() = runTest {
        val repo = UsuarioRepositoryImpl(
            api(
                mapOf(
                    "/api/v1/usuarios/5/estado" to
                        """{"id":5,"username":"ana","nombreCompleto":"Ana","rol":"VENDEDOR","activo":false}""",
                    "/api/v1/usuarios/5/restablecer-password" to
                        """{"id":5,"username":"ana","nombreCompleto":"Ana","rol":"VENDEDOR","passwordTemporal":"Tmp123"}""",
                    "/api/v1/auditoria" to
                        """{"contenido":[{"id":1,"fecha":"2026-11-17","usuario":"admin","accion":"LOGIN"}],"pagina":0,"totalPaginas":1,"totalElementos":1}"""
                )
            )
        )

        val estado = repo.cambiarEstado(5, false)
        assertIs<Resultado.Exito<Usuario>>(estado)
        assertFalse(estado.datos.activo)

        val temporal = repo.restablecerPassword(5)
        assertIs<Resultado.Exito<Usuario>>(temporal)
        assertEquals("Tmp123", temporal.datos.passwordTemporal)

        val bitacora = repo.bitacora("admin", "LOGIN", 0)
        assertIs<Resultado.Exito<PaginaAuditoria>>(bitacora)
        assertEquals("LOGIN", bitacora.datos.registros.single().accion)
        assertEquals(1L, bitacora.datos.totalElementos)
    }
}
