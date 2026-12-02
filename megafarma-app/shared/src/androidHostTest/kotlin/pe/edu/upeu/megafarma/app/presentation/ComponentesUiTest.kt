package pe.edu.upeu.megafarma.app.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import pe.edu.upeu.megafarma.app.comprobanteDePrueba
import pe.edu.upeu.megafarma.app.domain.model.Categoria
import pe.edu.upeu.megafarma.app.domain.model.DatosProducto
import pe.edu.upeu.megafarma.app.domain.model.GrupoReporte
import pe.edu.upeu.megafarma.app.domain.model.ItemComprobante
import pe.edu.upeu.megafarma.app.domain.model.Pagina
import pe.edu.upeu.megafarma.app.domain.model.ProductoVendido
import pe.edu.upeu.megafarma.app.domain.model.ReporteInventario
import pe.edu.upeu.megafarma.app.presentation.componentes.Avatar
import pe.edu.upeu.megafarma.app.presentation.componentes.Aviso
import pe.edu.upeu.megafarma.app.presentation.componentes.BarraHorizontal
import pe.edu.upeu.megafarma.app.presentation.componentes.BotonAccion
import pe.edu.upeu.megafarma.app.presentation.componentes.CabeceraResumen
import pe.edu.upeu.megafarma.app.presentation.componentes.Campo
import pe.edu.upeu.megafarma.app.presentation.componentes.CampoFecha
import pe.edu.upeu.megafarma.app.presentation.componentes.Cargando
import pe.edu.upeu.megafarma.app.presentation.componentes.Celda
import pe.edu.upeu.megafarma.app.presentation.componentes.Columna
import pe.edu.upeu.megafarma.app.presentation.componentes.EncabezadoSeccion
import pe.edu.upeu.megafarma.app.presentation.componentes.EncabezadoTabla
import pe.edu.upeu.megafarma.app.presentation.componentes.Etiqueta
import pe.edu.upeu.megafarma.app.presentation.componentes.FilaTabla
import pe.edu.upeu.megafarma.app.presentation.componentes.GraficoBarras
import pe.edu.upeu.megafarma.app.presentation.componentes.GraficoDona
import pe.edu.upeu.megafarma.app.presentation.componentes.GraficoLinea
import pe.edu.upeu.megafarma.app.presentation.componentes.GrillaTarjetas
import pe.edu.upeu.megafarma.app.presentation.componentes.Iconos
import pe.edu.upeu.megafarma.app.presentation.componentes.Insignia
import pe.edu.upeu.megafarma.app.presentation.componentes.Kpi
import pe.edu.upeu.megafarma.app.presentation.componentes.Leyenda
import pe.edu.upeu.megafarma.app.presentation.componentes.MensajeError
import pe.edu.upeu.megafarma.app.presentation.componentes.Paginador
import pe.edu.upeu.megafarma.app.presentation.componentes.Panel
import pe.edu.upeu.megafarma.app.presentation.componentes.Pastilla
import pe.edu.upeu.megafarma.app.presentation.componentes.PastillaPeriodo
import pe.edu.upeu.megafarma.app.presentation.componentes.Sparkline
import pe.edu.upeu.megafarma.app.presentation.componentes.Tabla
import pe.edu.upeu.megafarma.app.presentation.componentes.Tarjeta
import pe.edu.upeu.megafarma.app.presentation.componentes.TarjetaDato
import pe.edu.upeu.megafarma.app.presentation.componentes.Titulo
import pe.edu.upeu.megafarma.app.presentation.componentes.Vacio
import pe.edu.upeu.megafarma.app.presentation.comprobante.ComprobanteDialog
import pe.edu.upeu.megafarma.app.presentation.productos.ProductoFormDialog
import pe.edu.upeu.megafarma.app.presentation.reportes.ResumenVentasVista
import pe.edu.upeu.megafarma.app.presentation.tema.ColoresEstado
import pe.edu.upeu.megafarma.app.presentation.tema.ColoresMarca
import pe.edu.upeu.megafarma.app.presentation.tema.MegafarmaTema
import pe.edu.upeu.megafarma.app.resumenVentasDePrueba
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/*
 * Pruebas de interfaz sobre la JVM local (Robolectric). Pintan los componentes
 * reales y simulan toques: cubren el codigo de las pantallas que no se puede
 * ejercitar desde una prueba unitaria normal.
 */
@Suppress("DEPRECATION")
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w1280dp-h960dp")
class ComponentesUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun comunes_y_paneles_se_pintan_y_responden() {
        val clics = mutableListOf<String>()
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Cargando()
                    MensajeError("Fallo de red") { clics += "reintentar" }
                    MensajeError("Sin boton")
                    Aviso("Guardado", false) { clics += "cerrar" }
                    Aviso("No se pudo", true) { clics += "cerrar-error" }
                    Vacio("Sin resultados")
                    Etiqueta("Vencido", ColoresEstado.peligro, Iconos.Alerta)
                    Etiqueta("Normal", ColoresEstado.ok)
                    Pastilla("10", ColoresEstado.info)
                    BotonAccion(Iconos.Editar, "Editar", ColoresEstado.info) { clics += "editar" }
                    TarjetaDato("Ventas", "S/ 100.00", ColoresEstado.ok, detalle = "8 ventas") { clics += "tarjeta" }
                    TarjetaDato("Stock", "10", ColoresEstado.alerta)
                    Titulo("Titulo de seccion")
                    Campo("texto", {}, "Nombre")
                    Campo("", {}, "Cantidad", numerico = true, ayuda = "Solo numeros")
                    BarraHorizontal("Efectivo", 0.5f, "S/ 50.00")
                    Paginador(0, 3, { clics += "anterior" }, { clics += "siguiente" }, "Mostrando 1-10 de 30")

                    Panel(Modifier.fillMaxWidth()) { Text("Panel simple") }
                    Panel(Modifier.fillMaxWidth(), onClick = { clics += "panel" }, acento = ColoresEstado.ok) {
                        Text("Panel con acento")
                    }
                    Kpi("Ventas", "S/ 100", Iconos.Dinero, ColoresEstado.ok)
                    Kpi(
                        "Ticket", "S/ 12.50", Iconos.Recibo, ColoresEstado.info,
                        detalle = "+5 %", colorDetalle = ColoresEstado.ok,
                        onClick = { clics += "kpi" }, fondoConAcento = true
                    )
                    Kpi("Alerta", "3", Iconos.Alerta, ColoresEstado.peligro, detalle = "Revisar")
                    Insignia(Iconos.Caja, ColoresEstado.info, 40)
                    Avatar("Ana Torres")
                    Avatar(" ")
                    EncabezadoSeccion("Usuarios", "Gestion del personal") {
                        Text("accion")
                    }
                    EncabezadoSeccion("Solo titulo")
                    GrillaTarjetas {
                        Kpi("Uno", "1", Iconos.Ok, ColoresEstado.ok, Modifier.weight(1f))
                        Kpi("Dos", "2", Iconos.Ok, ColoresEstado.ok, Modifier.weight(1f))
                    }
                    EncabezadoTabla(listOf(Columna("Nombre", 2f), Columna("Total", 1f)))
                    Tabla {
                        FilaTabla(onClick = { clics += "fila" }) {
                            Celda("Ana", 2f, negrita = true)
                            Celda("10", 1f, secundario = true)
                        }
                        FilaTabla { Celda("Sin clic", 2f) }
                    }
                    Tarjeta(Modifier.fillMaxWidth()) { Text("Tarjeta borde") }
                    CabeceraResumen(
                        etiqueta = "Hoy", titulo = "Ventas de hoy", detalle = "8 ventas",
                        cargando = true, opciones = {
                            PastillaPeriodo("Hoy", true) { clics += "periodo" }
                            PastillaPeriodo("Mes", false) {}
                        }
                    ) { Text("accion cabecera") }
                }
            }
        }

        compose.onNodeWithText("Reintentar").assertExists()
        compose.onAllNodesWithText("Cerrar")[0].assertExists()
        compose.onNodeWithText("S/ 100.00").assertExists()
        compose.onNodeWithText("Siguiente", substring = true).assertExists()
        compose.onNodeWithText("Panel con acento").assertExists()
        compose.onNodeWithText("S/ 12.50").assertExists()
        compose.onNodeWithText("Ana").assertExists()
        compose.onNodeWithText("Mes").assertExists()
        compose.onNodeWithText("Mostrando 1-10 de 30").assertExists()
        assertTrue(clics.isEmpty())
    }

    @Test
    fun controles_responden_a_los_toques() {
        val clics = mutableListOf<String>()
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column(Modifier.fillMaxWidth()) {
                    Aviso("Guardado", false) { clics += "cerrar" }
                    MensajeError("Fallo de red") { clics += "reintentar" }
                    BotonAccion(Iconos.Editar, "Editar", ColoresEstado.info) { clics += "editar" }
                    TarjetaDato("Ventas", "S/ 100.00", ColoresEstado.ok, detalle = "8 ventas") { clics += "tarjeta" }
                    Paginador(1, 3, { clics += "anterior" }, { clics += "siguiente" }, "Mostrando 11-20 de 30")
                    Panel(Modifier.fillMaxWidth(), onClick = { clics += "panel" }, acento = ColoresEstado.ok) {
                        Text("Panel con acento")
                    }
                    Kpi("Ticket", "S/ 12.50", Iconos.Recibo, ColoresEstado.info, onClick = { clics += "kpi" })
                    Tabla {
                        FilaTabla(onClick = { clics += "fila" }) {
                            Celda("Ana", 2f, negrita = true)
                        }
                    }
                    CabeceraResumen(
                        etiqueta = "Hoy", titulo = "Ventas de hoy", detalle = "8 ventas", cargando = false,
                        opciones = {
                            PastillaPeriodo("Mes", false) { clics += "periodo" }
                        }
                    ) { Text("accion cabecera") }
                }
            }
        }

        compose.onNodeWithText("Cerrar").performClick()
        compose.onNodeWithText("Reintentar").performClick()
        compose.onNodeWithContentDescription("Editar").performClick()
        compose.onNodeWithText("S/ 100.00").performClick()
        compose.onNodeWithText("Siguiente", substring = true).performClick()
        compose.onNodeWithText("Anterior", substring = true).performClick()
        compose.onNodeWithText("Panel con acento").performClick()
        compose.onNodeWithText("S/ 12.50").performClick()
        compose.onNodeWithText("Ana").performClick()
        compose.onNodeWithText("Mes").performClick()

        assertEquals(
            listOf("cerrar", "reintentar", "editar", "tarjeta", "siguiente", "anterior", "panel", "kpi", "fila", "periodo"),
            clics
        )
    }

    @Test
    fun campo_fecha_abre_el_calendario_y_borra() {
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                var fecha by remember { mutableStateOf("2026-11-17") }
                Column {
                    CampoFecha(fecha, { fecha = it }, "Desde", ayuda = "Formato del backend")
                    androidx.compose.material3.TextButton(onClick = { fecha = "2026-12-01" }) {
                        Text("Poner fecha")
                    }
                    Text("Valor: $fecha")
                }
            }
        }

        compose.onNodeWithText("17/11/2026").performClick()
        compose.onNodeWithText("Cancelar").performClick()

        compose.onNodeWithContentDescription("Abrir calendario").performClick()
        compose.onNodeWithText("Borrar").performClick()
        compose.onNodeWithText("Valor: ").assertExists()

        compose.onNodeWithText("Desde").performClick()
        compose.onNodeWithText("Aceptar").performClick()

        compose.onNodeWithText("Poner fecha").performClick()
        compose.onNodeWithText("01/12/2026").performClick()
        compose.onNodeWithText("Aceptar").performClick()
        compose.onNodeWithText("Valor: 2026-12-01").assertExists()
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp")
    fun encabezado_y_grilla_en_celular() {
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column {
                    EncabezadoSeccion("Celular", "Subtitulo") { Text("accion") }
                    GrillaTarjetas(anchoMinimo = 160.dp) {
                        Kpi("Uno", "1", Iconos.Ok, ColoresEstado.ok, Modifier.weight(1f))
                    }
                }
            }
        }
        compose.onNodeWithText("Celular").assertExists()
        compose.onNodeWithText("accion").assertExists()
    }

    @Test
    fun todos_los_iconos_se_inicializan() {
        val iconos = listOf(
            Iconos.Inicio, Iconos.Caja, Iconos.Dashboard, Iconos.Recibo, Iconos.Inventario,
            Iconos.Alerta, Iconos.Reportes, Iconos.Usuarios, Iconos.Escudo, Iconos.Salir,
            Iconos.Luna, Iconos.Sol, Iconos.Buscar, Iconos.Agregar, Iconos.Menu, Iconos.Atras,
            Iconos.Farmacia, Iconos.Candado, Iconos.Dinero, Iconos.Sube, Iconos.Baja,
            Iconos.Advertencia, Iconos.Ok, Iconos.Persona, Iconos.Ver, Iconos.Ocultar,
            Iconos.Editar, Iconos.Eliminar, Iconos.Restaurar, Iconos.Calendario, Iconos.Llave,
            Iconos.Abajo
        )
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column { iconos.forEach { Icon(it, null) } }
            }
        }
        assertEquals(32, iconos.size)
    }

    @Test
    fun graficos_con_datos_y_sin_datos() {
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    GraficoLinea(
                        serie = listOf(
                            GrupoReporte("08:00", 1, 10.0),
                            GrupoReporte("09:00", 2, 40.0),
                            GrupoReporte("10:00", 0, 0.0)
                        ),
                        anterior = listOf(GrupoReporte("08:00", 1, 5.0), GrupoReporte("09:00", 1, 20.0))
                    )
                    GraficoLinea(listOf(GrupoReporte("09:00", 1, 10.0)))
                    GraficoLinea(emptyList())
                    GraficoBarras(
                        listOf(
                            GrupoReporte("Efectivo", 2, 30.0),
                            GrupoReporte("Yape", 1, 10.0),
                            GrupoReporte("Tarjeta", 0, 0.0)
                        )
                    )
                    GraficoBarras(emptyList())
                    Sparkline(listOf(1.0, 4.0, 2.0, 8.0), ColoresEstado.ok)
                    Sparkline(listOf(1.0), ColoresEstado.ok)
                    GraficoDona(
                        listOf(GrupoReporte("Analgesicos", 4, 60.0), GrupoReporte("Otros", 2, 40.0)),
                        centro = "S/ 100"
                    )
                    GraficoDona(emptyList())
                    Leyenda(ColoresEstado.ok, "Actual")
                    Leyenda(ColoresEstado.info, "Anterior", punteada = true)
                }
            }
        }
        compose.onAllNodesWithText("Sin datos").assertCountEquals(2)
        compose.onNodeWithText("Actual").assertExists()
    }

    @Test
    fun comprobante_muestra_ticket_xml_y_estados() {
        var xml by mutableStateOf<String?>(null)
        var cerrado = 0
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                ComprobanteDialog(
                    comprobante = comprobanteDePrueba(),
                    cargando = false,
                    error = null,
                    xml = xml,
                    onVerXml = { xml = "<xml/>" },
                    onCerrarXml = { xml = null },
                    onCerrar = { cerrado++ }
                )
            }
        }
        compose.onNodeWithText("B001-00000006").assertExists()
        compose.onNodeWithText("TOTAL").assertExists()
        compose.onNodeWithText("Ver XML").performClick()
        compose.onNodeWithText("XML UBL 2.1").assertExists()
        compose.onNodeWithText("Volver").performClick()
        compose.onAllNodesWithText("Cerrar")[0].performClick()
        assertEquals(1, cerrado)
    }

    @Test
    fun comprobante_factura_anulada_y_estados_de_carga() {
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column {
                    ComprobanteDialog(
                        comprobante = comprobanteDePrueba().copy(
                            tipo = "FACTURA",
                            estado = "ANULADO",
                            clienteNombre = null,
                            clienteNumDoc = null,
                            items = listOf(ItemComprobante("P002", "Ibuprofeno", 2, 3.0, 5.08, 0.92, 6.0)),
                            pagos = emptyList(),
                            montoRecibido = null,
                            vuelto = null,
                            totalEnLetras = "SEIS CON 00/100 SOLES"
                        ),
                        cargando = false, error = null, xml = null,
                        onVerXml = {}, onCerrarXml = {}, onCerrar = {}
                    )
                    ComprobanteDialog(
                        comprobante = null, cargando = true, error = null, xml = null,
                        onVerXml = {}, onCerrarXml = {}, onCerrar = {}
                    )
                    ComprobanteDialog(
                        comprobante = null, cargando = false, error = "No se pudo cargar", xml = null,
                        onVerXml = {}, onCerrarXml = {}, onCerrar = {}
                    )
                }
            }
        }
        compose.onNodeWithText("FACTURA ELECTRÓNICA").assertExists()
        compose.onNodeWithText("ANULADO").assertExists()
        compose.onNodeWithText("No se pudo cargar").assertExists()
    }

    @Test
    fun formulario_de_producto_valida_categoria_y_guarda() {
        var guardado: DatosProducto? = null
        var cerrado = 0
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                ProductoFormDialog(
                    inicial = null,
                    categorias = listOf(Categoria(1, "Analgésicos"), Categoria(2, "Antibióticos")),
                    guardando = false,
                    error = null,
                    onGuardar = { guardado = it },
                    onCerrar = { cerrado++ }
                )
            }
        }
        compose.onNodeWithText("Nuevo producto").assertExists()
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText("Código y nombre son obligatorios").assertExists()

        val campos = compose.onAllNodes(hasSetTextAction())
        campos[0].performTextInput("P100")
        campos[1].performTextInput("Ibuprofeno")
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText("Ingrese un precio mayor que cero").assertExists()

        campos[5].performTextInput("3,50")
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText("Elija una categoría").assertExists()

        compose.onNodeWithText("Elegir categoría *").performClick()
        compose.onNodeWithText("Analgésicos").performClick()
        compose.onNodeWithText("Guardar").performClick()

        assertEquals("P100", guardado?.codigo)
        assertEquals("Ibuprofeno", guardado?.nombre)
        assertEquals(3.5, guardado?.precioVenta)
        assertEquals(1L, guardado?.categoriaId)
        assertEquals(0, cerrado)
    }

    @Test
    fun formulario_de_producto_edita_y_bloquea_mientras_guarda() {
        var cerrado = 0
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column {
                    ProductoFormDialog(
                        inicial = pe.edu.upeu.megafarma.app.productoDePrueba(),
                        categorias = emptyList(),
                        guardando = true,
                        error = "Codigo repetido",
                        onGuardar = {},
                        onCerrar = { cerrado++ }
                    )
                }
            }
        }
        compose.onNodeWithText("Editar producto").assertExists()
        compose.onNodeWithText("P001").assertExists()
        compose.onNodeWithText("Codigo repetido").assertExists()
        compose.onNodeWithText("Guardando…").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
    }

    @Test
    fun resumen_de_ventas_pinta_tablas_y_comparacion() {
        val resumen = resumenVentasDePrueba().copy(
            serieTabla = Pagina(listOf(GrupoReporte("09:00", 4, 50.0), GrupoReporte("10:00", 2, 20.0)), 0, 1, 2),
            topProductosTabla = Pagina(listOf(ProductoVendido("P001", "Paracetamol", 10, 25.0)), 0, 1, 1),
            agrupacion = "MES",
            variacionPorcentaje = -12.5
        )
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    ResumenVentasVista(
                        r = resumen,
                        inventario = ReporteInventario(300, 40, 900.0),
                        paginaSerie = 0,
                        onSerieAnterior = {},
                        onSerieSiguiente = {},
                        paginaTop = 0,
                        onTopAnterior = {},
                        onTopSiguiente = {}
                    )
                }
            }
        }
        compose.onNodeWithText("Resumen del período").assertExists()
        compose.onNodeWithText("Inventario valorizado (hoy)").assertExists()
        compose.onNodeWithText("Paracetamol").assertExists()
        compose.onAllNodesWithText("S/ 120.00")[0].assertExists()
    }

    @Test
    fun resumen_de_ventas_sin_tablas_ni_inventario() {
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    ResumenVentasVista(
                        r = resumenVentasDePrueba().copy(
                            serie = emptyList(),
                            porCategoria = emptyList(),
                            porVendedor = emptyList(),
                            porMedioPago = emptyList(),
                            variacionPorcentaje = null,
                            serieTabla = Pagina(emptyList(), 0, 0, 0),
                            topProductosTabla = Pagina(emptyList(), 0, 0, 0)
                        ),
                        inventario = null,
                        paginaSerie = 0, onSerieAnterior = {}, onSerieSiguiente = {},
                        paginaTop = 0, onTopAnterior = {}, onTopSiguiente = {}
                    )
                }
            }
        }
        compose.onNodeWithText("Sin datos anteriores").assertExists()
        compose.onAllNodesWithText("Sin ventas en el período")[0].assertExists()
    }

    @Test
    fun tema_oscuro_y_colores_de_marca() {
        compose.setContent {
            MegafarmaTema(oscuro = true) {
                Column(Modifier.height(200.dp)) {
                    Text("Modo oscuro")
                    Titulo("Titulo")
                }
            }
        }
        compose.onNodeWithText("Modo oscuro").assertExists()
        assertEquals(3, ColoresMarca.degradado.size)
        assertEquals(3, ColoresMarca.degradadoPanel.size)
        assertTrue(ColoresEstado.ok != ColoresEstado.peligro)
    }
}
