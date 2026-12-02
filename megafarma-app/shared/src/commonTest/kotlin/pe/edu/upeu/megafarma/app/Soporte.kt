package pe.edu.upeu.megafarma.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import pe.edu.upeu.megafarma.app.core.Resultado
import pe.edu.upeu.megafarma.app.data.local.AlmacenLocal
import pe.edu.upeu.megafarma.app.domain.model.Categoria
import pe.edu.upeu.megafarma.app.domain.model.Cliente
import pe.edu.upeu.megafarma.app.domain.model.Comprobante
import pe.edu.upeu.megafarma.app.domain.model.DatosCliente
import pe.edu.upeu.megafarma.app.domain.model.DatosProducto
import pe.edu.upeu.megafarma.app.domain.model.DatosUsuario
import pe.edu.upeu.megafarma.app.domain.model.DetalleVenta
import pe.edu.upeu.megafarma.app.domain.model.GrupoReporte
import pe.edu.upeu.megafarma.app.domain.model.ItemComprobante
import pe.edu.upeu.megafarma.app.domain.model.Lote
import pe.edu.upeu.megafarma.app.domain.model.NuevaEntrada
import pe.edu.upeu.megafarma.app.domain.model.Pagina
import pe.edu.upeu.megafarma.app.domain.model.PaginaAuditoria
import pe.edu.upeu.megafarma.app.domain.model.PaginaVentas
import pe.edu.upeu.megafarma.app.domain.model.PagoVenta
import pe.edu.upeu.megafarma.app.domain.model.Periodo
import pe.edu.upeu.megafarma.app.domain.model.Producto
import pe.edu.upeu.megafarma.app.domain.model.ProductoVendido
import pe.edu.upeu.megafarma.app.domain.model.RegistroAuditoria
import pe.edu.upeu.megafarma.app.domain.model.ReporteInventario
import pe.edu.upeu.megafarma.app.domain.model.ReporteVentas
import pe.edu.upeu.megafarma.app.domain.model.ResumenAlertas
import pe.edu.upeu.megafarma.app.domain.model.ResumenVentas
import pe.edu.upeu.megafarma.app.domain.model.Rol
import pe.edu.upeu.megafarma.app.domain.model.Sesion
import pe.edu.upeu.megafarma.app.domain.model.StockProducto
import pe.edu.upeu.megafarma.app.domain.model.Usuario
import pe.edu.upeu.megafarma.app.domain.model.Venta
import pe.edu.upeu.megafarma.app.domain.repository.AuthRepository
import pe.edu.upeu.megafarma.app.domain.repository.ClienteRepository
import pe.edu.upeu.megafarma.app.domain.repository.InventarioRepository
import pe.edu.upeu.megafarma.app.domain.repository.ProductoRepository
import pe.edu.upeu.megafarma.app.domain.repository.ReporteRepository
import pe.edu.upeu.megafarma.app.domain.repository.ResultadoAcceso
import pe.edu.upeu.megafarma.app.domain.repository.UsuarioRepository
import pe.edu.upeu.megafarma.app.domain.repository.VentaRepository

/* ------------------------------------------------------------------------- */
/* Utilidades compartidas por las pruebas                                     */
/* ------------------------------------------------------------------------- */

fun jsonDePrueba(): Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

class AlmacenEnMemoria : AlmacenLocal {
    val datos = mutableMapOf<String, String>()
    override fun leer(clave: String): String? = datos[clave]
    override fun guardar(clave: String, valor: String) {
        datos[clave] = valor
    }

    override fun borrar(clave: String) {
        datos.remove(clave)
    }
}

/* ------------------------------------------------------------------------- */
/* Datos de ejemplo                                                           */
/* ------------------------------------------------------------------------- */

fun sesionDePrueba(
    token: String = "jwt-123",
    rol: String = "ADMIN",
    permisos: List<String> = listOf("VENTAS_LEER", "VENTAS_REGISTRAR"),
    debeCambiarPassword: Boolean = false
) = Sesion(token, "admin", "Administrador del sistema", rol, permisos, debeCambiarPassword)

fun productoDePrueba(
    id: Long = 1,
    codigo: String = "P001",
    precio: Double = 2.50,
    stock: Int = 10,
    activo: Boolean = true
) = Producto(
    id = id,
    codigo = codigo,
    nombre = "Paracetamol $codigo",
    principioActivo = "Paracetamol",
    presentacion = "Caja x 10",
    laboratorio = "Genfar",
    precioVenta = precio,
    stockMinimo = 5,
    requiereReceta = false,
    activo = activo,
    categoriaId = 2,
    categoriaNombre = "Analgésicos",
    stockDisponible = stock
)

fun loteDePrueba(
    id: Long = 1,
    numero: String = "L-001",
    cantidad: Int = 100,
    nivel: String? = null,
    vencido: Boolean = false
) = Lote(
    id = id,
    productoCodigo = "P001",
    productoNombre = "Paracetamol",
    numeroLote = numero,
    fechaVencimiento = "2027-01-31",
    cantidadInicial = 150,
    cantidadActual = cantidad,
    dadoDeBaja = false,
    vencido = vencido,
    diasParaVencer = 60,
    nivelAlerta = nivel
)

fun detalleDePrueba(cantidad: Int = 1) = DetalleVenta(
    productoNombre = "Paracetamol",
    numeroLote = "L-001",
    fechaVencimiento = "2027-01-31",
    cantidad = cantidad,
    precioUnitario = 2.50,
    subtotal = 2.50 * cantidad
)

fun ventaDePrueba(
    id: Long = 1,
    numero: String = "B001-00000001",
    estado: String = "EMITIDA",
    total: Double = 2.50,
    detalles: List<DetalleVenta> = listOf(detalleDePrueba()),
    pagos: List<PagoVenta> = emptyList()
) = Venta(
    id = id,
    numero = numero,
    fecha = "2026-11-17T09:14:31",
    estado = estado,
    medioPago = "EFECTIVO",
    clienteNombre = null,
    vendedor = "admin",
    total = total,
    motivoAnulacion = null,
    detalles = detalles,
    subtotal = 2.12,
    igv = 0.38,
    montoRecibido = 10.0,
    vuelto = 7.5,
    pagos = pagos,
    tipoComprobante = "BOLETA",
    numeroComprobante = numero
)

fun usuarioDePrueba(
    id: Long = 1,
    username: String = "vendedor",
    activo: Boolean = true,
    bloqueado: Boolean = false,
    temporal: String? = null
) = Usuario(
    id = id,
    username = username,
    nombreCompleto = "Vendedor de prueba",
    rol = "VENDEDOR",
    activo = activo,
    bloqueado = bloqueado,
    nombres = "Vendedor",
    apellidos = "de Prueba",
    dni = "12345678",
    telefono = "987654321",
    correo = "vendedor@megafarma.pe",
    debeCambiarPassword = temporal != null,
    passwordTemporal = temporal
)

fun comprobanteDePrueba(numero: String = "B001-00000006") = Comprobante(
    tipo = "BOLETA",
    numero = numero,
    fechaEmision = "2026-11-17T09:14:31",
    estado = "EMITIDO",
    emisorRuc = "20123456789",
    emisorRazonSocial = "Botica Megafarma S.A.C.",
    emisorDireccion = "Av. Los Incas 123, Puno",
    clienteTipoDoc = "DNI",
    clienteNumDoc = "12345678",
    clienteNombre = "Cliente de prueba",
    items = listOf(
        ItemComprobante("P001", "Paracetamol", 1, 2.50, 2.12, 0.38, 2.50)
    ),
    opGravada = 2.12,
    igv = 0.38,
    total = 2.50,
    totalEnLetras = "DOS CON 50/100 SOLES",
    pagos = listOf(PagoVenta("EFECTIVO", 10.0, null)),
    montoRecibido = 10.0,
    vuelto = 7.5,
    hash = "abc123",
    textoQr = "20123456789|B001-00000006|2.50|",
    ventaNumero = "V-1"
)

fun resumenVentasDePrueba() = ResumenVentas(
    periodo = "HOY",
    titulo = "Ventas de hoy",
    desde = "2026-11-17",
    hasta = "2026-11-17",
    agrupacion = "HORA",
    totalVendido = 120.0,
    cantidadVentas = 8,
    ticketPromedio = 15.0,
    unidadesVendidas = 20,
    ventasAnuladas = 1,
    totalAnulado = 5.0,
    totalPeriodoAnterior = 100.0,
    variacionPorcentaje = 20.0,
    serie = listOf(GrupoReporte("09:00", 3, 40.0)),
    topProductos = listOf(ProductoVendido("P001", "Paracetamol", 10, 25.0)),
    porCategoria = listOf(GrupoReporte("Analgésicos", 4, 60.0)),
    porMedioPago = listOf(GrupoReporte("Efectivo", 5, 80.0)),
    boletasEmitidas = 7,
    facturasEmitidas = 1,
    porVendedor = listOf(GrupoReporte("admin", 5, 80.0)),
    serieAnterior = listOf(GrupoReporte("09:00", 2, 30.0))
)

fun paginaDeProductos(vararg productos: Producto) =
    Pagina(productos.toList(), 0, 1, productos.size.toLong())

/* ------------------------------------------------------------------------- */
/* Repositorios falsos (sin red ni base de datos)                             */
/* ------------------------------------------------------------------------- */

class AuthFalso : AuthRepository {
    private val _sesion = MutableStateFlow<Sesion?>(null)
    override val sesion: StateFlow<Sesion?> = _sesion
    override var servidor: String = "http://servidor"

    var acceso: Resultado<ResultadoAcceso> = Resultado.Exito(ResultadoAcceso("OK", null))
    var traspaso: Resultado<ResultadoAcceso> = Resultado.Exito(ResultadoAcceso("ACEPTADA", null))
    var perfilResultado: Resultado<Usuario> = Resultado.Exito(usuarioDePrueba())
    var cambioPassword: Resultado<Unit> = Resultado.Exito(Unit)
    val accesos = mutableListOf<Triple<String, String, String>>()
    val traspasos = mutableListOf<Triple<String, String, String?>>()
    var cerradas = 0

    fun conSesion(s: Sesion = sesionDePrueba()) {
        _sesion.value = s
    }

    override suspend fun iniciarSesion(usuario: String, clave: String, servidor: String): Resultado<ResultadoAcceso> {
        accesos += Triple(usuario, clave, servidor)
        val r = acceso
        if (r is Resultado.Exito && r.datos.solicitud == null) {
            _sesion.value = sesionDePrueba()
        }
        return r
    }

    override suspend fun continuarTraspaso(servidor: String, solicitud: String, codigo: String?): Resultado<ResultadoAcceso> {
        traspasos += Triple(servidor, solicitud, codigo)
        return traspaso
    }

    override suspend fun cerrarSesion() {
        cerradas++
        _sesion.value = null
    }

    override suspend fun perfil(): Resultado<Usuario> = perfilResultado

    override suspend fun cambiarPassword(actual: String, nueva: String): Resultado<Unit> = cambioPassword
}

class ProductosFalso : ProductoRepository {
    var busqueda: Resultado<List<Producto>> = Resultado.Exito(listOf(productoDePrueba()))
    var pagina: Resultado<Pagina<Producto>> = Resultado.Exito(paginaDeProductos(productoDePrueba()))
    var categoriasResultado: Resultado<List<Categoria>> = Resultado.Exito(listOf(Categoria(1, "Analgésicos")))
    var guardado: Resultado<Producto> = Resultado.Exito(productoDePrueba())
    var desactivado: Resultado<Unit> = Resultado.Exito(Unit)
    var activado: Resultado<Producto> = Resultado.Exito(productoDePrueba())
    var ultimaBusqueda: Pair<String, Boolean>? = null
    var ultimaPagina: List<Any> = emptyList()

    override suspend fun buscar(texto: String, incluirInactivos: Boolean): Resultado<List<Producto>> {
        ultimaBusqueda = texto to incluirInactivos
        return busqueda
    }

    override suspend fun buscarPagina(
        texto: String,
        incluirInactivos: Boolean,
        soloInactivos: Boolean,
        pagina: Int,
        tamanio: Int
    ): Resultado<Pagina<Producto>> {
        ultimaPagina = listOf(texto, incluirInactivos, soloInactivos, pagina, tamanio)
        return when (val r = this.pagina) {
            is Resultado.Exito -> Resultado.Exito(r.datos.copy(pagina = pagina))
            is Resultado.Error -> r
        }
    }

    override suspend fun categorias(): Resultado<List<Categoria>> = categoriasResultado
    override suspend fun guardar(id: Long?, datos: DatosProducto): Resultado<Producto> = guardado
    override suspend fun desactivar(id: Long): Resultado<Unit> = desactivado
    override suspend fun activar(id: Long): Resultado<Producto> = activado
}

class VentasFalso : VentaRepository {
    var registro: Resultado<Venta> = Resultado.Exito(ventaDePrueba())
    var comprobanteResultado: Resultado<Comprobante> = Resultado.Exito(comprobanteDePrueba())
    var xmlResultado: Resultado<String> = Resultado.Exito("<xml/>")
    var listado: Resultado<PaginaVentas> = Resultado.Exito(PaginaVentas(listOf(ventaDePrueba()), 0, 1, 1))
    var detalle: Resultado<Venta> = Resultado.Exito(ventaDePrueba())
    var anulacion: Resultado<Venta> = Resultado.Exito(ventaDePrueba(estado = "ANULADA"))
    var ultimaClave: String? = null
    var ultimaLista: List<Any?> = emptyList()
    var ultimaAnulacion: Pair<Long, String>? = null

    override suspend fun registrar(
        venta: pe.edu.upeu.megafarma.app.domain.model.NuevaVenta,
        clave: String
    ): Resultado<Venta> {
        ultimaClave = clave
        return registro
    }

    override suspend fun comprobante(ventaId: Long): Resultado<Comprobante> = comprobanteResultado
    override suspend fun comprobanteXml(ventaId: Long): Resultado<String> = xmlResultado
    override suspend fun listar(desde: String?, hasta: String?, pagina: Int, tamanio: Int): Resultado<PaginaVentas> {
        ultimaLista = listOf(desde, hasta, pagina, tamanio)
        return when (val r = listado) {
            is Resultado.Exito -> Resultado.Exito(r.datos.copy(pagina = pagina))
            is Resultado.Error -> r
        }
    }

    override suspend fun buscar(id: Long): Resultado<Venta> = detalle
    override suspend fun anular(id: Long, motivo: String): Resultado<Venta> {
        ultimaAnulacion = id to motivo
        return anulacion
    }
}

class UsuariosFalso : UsuarioRepository {
    var listado: Resultado<Pagina<Usuario>> = Resultado.Exito(Pagina(listOf(usuarioDePrueba()), 0, 1, 1))
    var rolesResultado: Resultado<List<Rol>> = Resultado.Exito(listOf(Rol("ADMIN", "Todo", listOf("USUARIOS_ADMINISTRAR"))))
    var guardado: Resultado<Usuario> = Resultado.Exito(usuarioDePrueba())
    var estado: Resultado<Usuario> = Resultado.Exito(usuarioDePrueba())
    var restablecido: Resultado<Usuario> = Resultado.Exito(usuarioDePrueba(temporal = "Temp1234"))
    var bitacoraResultado: Resultado<PaginaAuditoria> = Resultado.Exito(PaginaAuditoria(emptyList(), 0, 0, 0))
    var ultimaLista: List<Any> = emptyList()
    var ultimoGuardado: List<Any?> = emptyList()

    override suspend fun listar(texto: String, pagina: Int, tamanio: Int): Resultado<Pagina<Usuario>> {
        ultimaLista = listOf(texto, pagina, tamanio)
        return when (val r = listado) {
            is Resultado.Exito -> Resultado.Exito(r.datos.copy(pagina = pagina))
            is Resultado.Error -> r
        }
    }

    override suspend fun roles(): Resultado<List<Rol>> = rolesResultado
    override suspend fun guardar(id: Long?, datos: DatosUsuario): Resultado<Usuario> {
        ultimoGuardado = listOf(id, datos)
        return guardado
    }

    override suspend fun cambiarEstado(id: Long, activo: Boolean): Resultado<Usuario> = estado
    override suspend fun restablecerPassword(id: Long): Resultado<Usuario> = restablecido
    override suspend fun bitacora(usuario: String, accion: String, pagina: Int): Resultado<PaginaAuditoria> = bitacoraResultado
}

class ClientesFalso : ClienteRepository {
    var busqueda: Resultado<List<Cliente>> = Resultado.Exito(emptyList())
    var creado: Resultado<Cliente> = Resultado.Exito(Cliente(1, "DNI", "12345678", "Cliente", null))
    var ultimoTexto: String? = null

    override suspend fun buscar(texto: String): Resultado<List<Cliente>> {
        ultimoTexto = texto
        return busqueda
    }

    override suspend fun crear(datos: DatosCliente): Resultado<Cliente> = creado
}

class InventarioFalso : InventarioRepository {
    var stockResultado: Resultado<StockProducto> = Resultado.Exito(
        StockProducto(1, "P001", "Paracetamol", 150, 150, 5, false, listOf(loteDePrueba()))
    )
    var entrada: Resultado<Lote> = Resultado.Exito(loteDePrueba())
    var baja: Resultado<Lote> = Resultado.Exito(loteDePrueba())
    var resumen: Resultado<ResumenAlertas> = Resultado.Exito(ResumenAlertas(1, 2, 3, 30))
    var minimo: Resultado<List<StockProducto>> = Resultado.Exito(emptyList())
    var vencimientosResultado: Resultado<List<Lote>> = Resultado.Exito(listOf(loteDePrueba()))

    override suspend fun stock(productoId: Long): Resultado<StockProducto> = stockResultado
    override suspend fun registrarEntrada(entrada: NuevaEntrada, clave: String): Resultado<Lote> = this.entrada
    override suspend fun darDeBaja(loteId: Long, motivo: String): Resultado<Lote> = baja
    override suspend fun resumenAlertas(): Resultado<ResumenAlertas> = resumen
    override suspend fun stockMinimo(): Resultado<List<StockProducto>> = minimo
    override suspend fun vencimientos(dias: Int?): Resultado<List<Lote>> = vencimientosResultado
}

class ReportesFalso : ReporteRepository {
    var ventasResultado: Resultado<ReporteVentas> = Resultado.Exito(
        ReporteVentas("2026-11-01", "2026-11-30", 10, 200.0, 20.0, 1, 5.0, emptyList(), emptyList())
    )
    var masVendidosResultado: Resultado<List<ProductoVendido>> = Resultado.Exito(emptyList())
    var inventarioResultado: Resultado<ReporteInventario> = Resultado.Exito(ReporteInventario(10, 100, 500.0))
    var dashboardResultado: Resultado<ResumenVentas> = Resultado.Exito(resumenVentasDePrueba())
    var resumenResultado: Resultado<ResumenVentas> = Resultado.Exito(resumenVentasDePrueba())
    var ultimoPeriodo: Periodo? = null

    override suspend fun ventas(): Resultado<ReporteVentas> = ventasResultado
    override suspend fun masVendidos(): Resultado<List<ProductoVendido>> = masVendidosResultado
    override suspend fun inventario(): Resultado<ReporteInventario> = inventarioResultado
    override suspend fun dashboard(periodo: Periodo): Resultado<ResumenVentas> {
        ultimoPeriodo = periodo
        return dashboardResultado
    }

    override suspend fun resumen(
        tipo: Periodo,
        fecha: String?,
        paginaSerie: Int,
        paginaTop: Int,
        tamanio: Int
    ): Resultado<ResumenVentas> = resumenResultado
}

@Suppress("unused")
private val ejemploRegistro = RegistroAuditoria(1, "2026-11-17", "admin", "LOGIN", null, "127.0.0.1", true)
