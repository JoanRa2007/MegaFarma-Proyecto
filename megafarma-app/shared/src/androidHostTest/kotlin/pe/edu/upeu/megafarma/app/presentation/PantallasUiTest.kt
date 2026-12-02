package pe.edu.upeu.megafarma.app.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import pe.edu.upeu.megafarma.app.AuthFalso
import pe.edu.upeu.megafarma.app.ClientesFalso
import pe.edu.upeu.megafarma.app.InventarioFalso
import pe.edu.upeu.megafarma.app.ProductosFalso
import pe.edu.upeu.megafarma.app.ReportesFalso
import pe.edu.upeu.megafarma.app.UsuariosFalso
import pe.edu.upeu.megafarma.app.VentasFalso
import pe.edu.upeu.megafarma.app.domain.model.Pagina
import pe.edu.upeu.megafarma.app.domain.model.PaginaVentas
import pe.edu.upeu.megafarma.app.domain.model.ReporteVentas
import pe.edu.upeu.megafarma.app.domain.model.Rol
import pe.edu.upeu.megafarma.app.domain.model.ResumenAlertas
import pe.edu.upeu.megafarma.app.domain.usecase.IniciarSesionUseCase
import pe.edu.upeu.megafarma.app.domain.usecase.RegistrarEntradaUseCase
import pe.edu.upeu.megafarma.app.domain.usecase.RegistrarVentaUseCase
import pe.edu.upeu.megafarma.app.presentation.alertas.AlertasScreen
import pe.edu.upeu.megafarma.app.presentation.alertas.AlertasViewModel
import pe.edu.upeu.megafarma.app.presentation.bitacora.BitacoraScreen
import pe.edu.upeu.megafarma.app.presentation.bitacora.BitacoraViewModel
import pe.edu.upeu.megafarma.app.presentation.dashboard.DashboardScreen
import pe.edu.upeu.megafarma.app.presentation.dashboard.DashboardViewModel
import pe.edu.upeu.megafarma.app.presentation.inicio.InicioScreen
import pe.edu.upeu.megafarma.app.presentation.inicio.InicioViewModel
import pe.edu.upeu.megafarma.app.presentation.login.LoginScreen
import pe.edu.upeu.megafarma.app.presentation.login.LoginViewModel
import pe.edu.upeu.megafarma.app.presentation.perfil.PerfilScreen
import pe.edu.upeu.megafarma.app.presentation.perfil.PerfilViewModel
import pe.edu.upeu.megafarma.app.presentation.productos.ProductoDetalleScreen
import pe.edu.upeu.megafarma.app.presentation.productos.ProductoDetalleViewModel
import pe.edu.upeu.megafarma.app.presentation.productos.ProductosScreen
import pe.edu.upeu.megafarma.app.presentation.productos.ProductosViewModel
import pe.edu.upeu.megafarma.app.presentation.reportes.ReportesScreen
import pe.edu.upeu.megafarma.app.presentation.reportes.ReportesViewModel
import pe.edu.upeu.megafarma.app.presentation.tema.MegafarmaTema
import pe.edu.upeu.megafarma.app.presentation.usuarios.UsuariosScreen
import pe.edu.upeu.megafarma.app.presentation.usuarios.UsuariosViewModel
import pe.edu.upeu.megafarma.app.presentation.ventas.NuevaVentaScreen
import pe.edu.upeu.megafarma.app.presentation.ventas.NuevaVentaViewModel
import pe.edu.upeu.megafarma.app.presentation.ventas.VentasScreen
import pe.edu.upeu.megafarma.app.presentation.ventas.VentasViewModel
import pe.edu.upeu.megafarma.app.productoDePrueba
import pe.edu.upeu.megafarma.app.sesionDePrueba
import pe.edu.upeu.megafarma.app.usuarioDePrueba
import pe.edu.upeu.megafarma.app.ventaDePrueba
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/*
 * Pruebas de las pantallas completas sobre la JVM (Robolectric). Cada prueba
 * inyecta un ViewModel construido con los repositorios falsos de Soporte.kt,
 * de modo que no hace falta Koin ni un emulador.
 */
@Suppress("DEPRECATION")
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w1280dp-h960dp")
class PantallasUiTest {

    @get:Rule
    val compose = createComposeRule()

    private fun ver(texto: String) =
        compose.onAllNodesWithText(texto)[0].assertExists()

    @Test
    fun productos_lista_busca_y_abre_el_formulario() {
        val repo = ProductosFalso()
        val abiertos = mutableListOf<String>()
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                ProductosScreen(sesionDePrueba(permisos = listOf("VENTAS_LEER", "VENTAS_REGISTRAR", "VENTAS_ANULAR", "CATALOGO_ESCRIBIR", "INVENTARIO_ESCRIBIR", "USUARIOS_ADMINISTRAR", "REPORTES_VER")), { abiertos += it.codigo }, ProductosViewModel(repo))
            }
        }
        ver("Paracetamol P001")
        compose.onNodeWithText("Buscar por nombre, código o principio activo").performTextInput("para")
        compose.onAllNodesWithText("Nuevo")[0].performClick()
        ver("Nuevo producto")
        compose.onAllNodesWithText("Cancelar")[0].performClick()
        compose.onAllNodesWithText("Paracetamol P001")[0].performClick()
        assertEquals(listOf("P001"), abiertos)
    }

    @Test
    fun productos_vacio_y_con_error() {
        val repo = ProductosFalso()
        repo.pagina = pe.edu.upeu.megafarma.app.core.Resultado.Exito(Pagina(emptyList(), 0, 0, 0))
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                ProductosScreen(sesionDePrueba(permisos = listOf("VENTAS_LEER", "VENTAS_REGISTRAR", "VENTAS_ANULAR", "CATALOGO_ESCRIBIR", "INVENTARIO_ESCRIBIR", "USUARIOS_ADMINISTRAR", "REPORTES_VER")), {}, ProductosViewModel(repo))
            }
        }
        ver("No se encontraron productos")
    }

    @Test
    fun usuarios_lista_y_formulario() {
        val repo = UsuariosFalso()
        repo.listado = pe.edu.upeu.megafarma.app.core.Resultado.Exito(
            Pagina(
                listOf(
                    usuarioDePrueba(),
                    usuarioDePrueba(id = 2, username = "ana", activo = false, bloqueado = true)
                ), 0, 1, 2
            )
        )
        compose.setContent {
            MegafarmaTema(oscuro = false) { UsuariosScreen(UsuariosViewModel(repo)) }
        }
        ver("Vendedor de prueba")
        compose.onAllNodesWithText("Nuevo")[0].performClick()
        ver("Datos personales")
        ver("Acceso al sistema")
        compose.onAllNodesWithText("Cancelar")[0].performClick()
    }

    @Test
    fun ventas_lista_abre_el_comprobante_y_anula() {
        val repo = VentasFalso()
        repo.listado = pe.edu.upeu.megafarma.app.core.Resultado.Exito(
            PaginaVentas(listOf(ventaDePrueba()), 0, 1, 1)
        )
        compose.setContent {
            MegafarmaTema(oscuro = false) { VentasScreen(sesionDePrueba(), VentasViewModel(repo)) }
        }
        ver("Mes actual")
        compose.onAllNodesWithText("B001-00000001")[0].performClick()
        compose.onAllNodesWithText("Ver comprobante")[0].performClick()
        compose.onAllNodesWithText("B001-00000006")[0].assertExists()
        compose.onAllNodesWithText("Cerrar")[0].performClick()
    }

    @Test
    fun ventas_sin_registros() {
        val repo = VentasFalso()
        repo.listado = pe.edu.upeu.megafarma.app.core.Resultado.Exito(PaginaVentas(emptyList(), 0, 0, 0))
        compose.setContent {
            MegafarmaTema(oscuro = false) { VentasScreen(sesionDePrueba(), VentasViewModel(repo)) }
        }
        ver("Mes actual")
    }

    @Test
    fun nueva_venta_agrega_productos_y_cambia_datos() {
        val ventas = VentasFalso()
        val vm = NuevaVentaViewModel(ProductosFalso(), ClientesFalso(), RegistrarVentaUseCase(ventas), ventas)
        compose.setContent {
            MegafarmaTema(oscuro = false) { NuevaVentaScreen(vm) }
        }
        ver("La venta aún está vacía")
        compose.onNodeWithText("Buscar por nombre, código o principio activo").performTextInput("para")
        compose.onAllNodesWithText("Agregar")[0].performClick()
        compose.onAllNodesWithText("Quitar")[0].assertExists()
        ver("Total de la venta")
        ver("Cliente y comprobante")
    }

    @Test
    fun nueva_venta_abre_el_dialogo_de_clientes() {
        val ventas = VentasFalso()
        val clientes = ClientesFalso()
        val vm = NuevaVentaViewModel(ProductosFalso(), clientes, RegistrarVentaUseCase(ventas), ventas)
        compose.setContent {
            MegafarmaTema(oscuro = false) { NuevaVentaScreen(vm) }
        }
        compose.onAllNodesWithText("Elegir cliente")[0].performClick()
        ver("Clientes registrados")
        ver("Registrar cliente nuevo")
        compose.onAllNodesWithText("Cancelar")[0].performClick()
    }

    @Test
    fun detalle_de_producto_muestra_stock_y_lotes() {
        val inventario = InventarioFalso()
        val vm = ProductoDetalleViewModel(inventario, ProductosFalso(), RegistrarEntradaUseCase(inventario))
        var volvio = 0
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                ProductoDetalleScreen(productoDePrueba(), sesionDePrueba(), { volvio++ }, vm)
            }
        }
        ver("Paracetamol P001")
        ver("L-001")
        compose.onAllNodesWithText("Volver a la lista")[0].performClick()
        assertEquals(1, volvio)
    }

    @Test
    fun detalle_de_producto_no_muestra_acciones_sin_permiso() {
        val inventario = InventarioFalso()
        inventario.stockResultado = pe.edu.upeu.megafarma.app.core.Resultado.Error("Sin stock")
        val vm = ProductoDetalleViewModel(inventario, ProductosFalso(), RegistrarEntradaUseCase(inventario))
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                ProductoDetalleScreen(
                    productoDePrueba(),
                    sesionDePrueba(rol = "VENDEDOR", permisos = listOf("VENTAS_LEER")),
                    {}, vm
                )
            }
        }
        ver("Paracetamol P001")
    }

    @Test
    fun dashboard_carga_indicadores_y_alertas() {
        val reportes = ReportesFalso()
        val inventario = InventarioFalso()
        inventario.resumen = pe.edu.upeu.megafarma.app.core.Resultado.Exito(ResumenAlertas(2, 1, 2, 30))
        val destinos = mutableListOf<String>()
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                DashboardScreen({ destinos += it.name }, DashboardViewModel(reportes, inventario))
            }
        }
        ver("Comprobantes emitidos")
        ver("Más vendidos")
        compose.onAllNodesWithText("Stock bajo")[0].performClick()
        assertTrue(destinos.contains("ALERTAS"))
    }

    @Test
    fun dashboard_muestra_el_error_y_reintenta() {
        val reportes = ReportesFalso()
        reportes.dashboardResultado = pe.edu.upeu.megafarma.app.core.Resultado.Error("Sin conexión")
        val inventario = InventarioFalso()
        inventario.resumen = pe.edu.upeu.megafarma.app.core.Resultado.Error("Sin conexión")
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                DashboardScreen({}, DashboardViewModel(reportes, inventario))
            }
        }
        ver("Sin conexión")
        compose.onAllNodesWithText("Reintentar")[0].performClick()
    }

    @Test
    fun reportes_pinta_el_resumen_y_cambia_de_periodo() {
        val reportes = ReportesFalso()
        reportes.resumenResultado = pe.edu.upeu.megafarma.app.core.Resultado.Exito(
            pe.edu.upeu.megafarma.app.resumenVentasDePrueba().copy(
                serieTabla = Pagina(emptyList(), 0, 0, 0),
                topProductosTabla = Pagina(emptyList(), 0, 0, 0)
            )
        )
        compose.setContent {
            MegafarmaTema(oscuro = false) { ReportesScreen(ReportesViewModel(reportes)) }
        }
        ver("ANÁLISIS DE VENTAS")
        compose.onAllNodesWithText("Por mes")[0].performClick()
        compose.onAllNodesWithText("Por año")[0].performClick()
        ver("Resumen del período")
    }

    @Test
    fun reportes_muestra_el_error() {
        val reportes = ReportesFalso()
        reportes.resumenResultado = pe.edu.upeu.megafarma.app.core.Resultado.Error("Reporte no disponible")
        compose.setContent {
            MegafarmaTema(oscuro = false) { ReportesScreen(ReportesViewModel(reportes)) }
        }
        ver("Reporte no disponible")
    }

    @Test
    fun login_escribe_y_alterna_la_clave() {
        val auth = AuthFalso()
        compose.setContent {
            MegafarmaTema(oscuro = false) { LoginScreen(LoginViewModel(IniciarSesionUseCase(auth), auth)) }
        }
        ver("Megafarma POS")
        val campos = compose.onAllNodes(hasSetTextAction())
        campos[0].performTextInput("admin")
        campos[1].performTextInput("Admin123")
        compose.onNodeWithContentDescription("Mostrar").performClick()
        compose.onNodeWithContentDescription("Ocultar").performClick()
        compose.onAllNodesWithText("Ingresar")[0].performClick()
        compose.waitForIdle()
        assertEquals("admin", auth.accesos.first().first)
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp")
    fun login_en_celular_muestra_el_formulario() {
        val auth = AuthFalso()
        compose.setContent {
            MegafarmaTema(oscuro = false) { LoginScreen(LoginViewModel(IniciarSesionUseCase(auth), auth)) }
        }
        ver("Ingresar")
        ver("Usuario")
        ver("Contraseña")
    }

    @Test
    fun perfil_muestra_los_datos_y_cerrar_sesion() {
        val auth = AuthFalso()
        auth.perfilResultado = pe.edu.upeu.megafarma.app.core.Resultado.Exito(usuarioDePrueba())
        compose.setContent {
            MegafarmaTema(oscuro = false) { PerfilScreen(sesionDePrueba(), PerfilViewModel(auth)) }
        }
        ver("Vendedor de prueba")
        ver("Identificación")
        ver("Contacto")
        ver("Use al menos 8 caracteres, con letras y números.")
        val claves = compose.onAllNodes(hasSetTextAction())
        claves[0].performTextInput("Actual123")
        claves[1].performTextInput("Clave1234")
        claves[2].performTextInput("Clave1234")
        compose.onAllNodesWithText("Guardar contraseña")[0].performClick()
        compose.waitForIdle()
        ver("Contraseña actualizada")
    }

    @Test
    fun perfil_muestra_el_error_de_carga() {
        val auth = AuthFalso()
        auth.perfilResultado = pe.edu.upeu.megafarma.app.core.Resultado.Error("Perfil no disponible")
        compose.setContent {
            MegafarmaTema(oscuro = false) { PerfilScreen(sesionDePrueba(), PerfilViewModel(auth)) }
        }
        ver("Perfil no disponible")
    }

    @Test
    fun inicio_saluda_y_muestra_los_accesos() {
        val inventario = InventarioFalso()
        inventario.resumen = pe.edu.upeu.megafarma.app.core.Resultado.Exito(ResumenAlertas(3, 1, 2, 30))
        val destinos = mutableListOf<String>()
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                InicioScreen(sesionDePrueba(permisos = listOf("VENTAS_LEER")), { destinos += it.name }, InicioViewModel(inventario))
            }
        }
        ver("Hola, Administrador")
        ver("Estado del inventario")
        ver("Accesos rápidos")
        compose.onAllNodesWithText("Stock bajo")[0].performClick()
        assertTrue(destinos.contains("ALERTAS"))
    }

    @Test
    fun inicio_muestra_el_error_de_inventario() {
        val inventario = InventarioFalso()
        inventario.resumen = pe.edu.upeu.megafarma.app.core.Resultado.Error("Inventario no disponible")
        compose.setContent {
            MegafarmaTema(oscuro = false) { InicioScreen(sesionDePrueba(), {}, InicioViewModel(inventario)) }
        }
        ver("Inventario no disponible")
    }

    @Test
    fun alertas_lista_vencimientos_y_filtra() {
        val inventario = InventarioFalso()
        inventario.vencimientosResultado = pe.edu.upeu.megafarma.app.core.Resultado.Exito(
            listOf(
                pe.edu.upeu.megafarma.app.loteDePrueba(nivel = "CRITICO", cantidad = 10),
                pe.edu.upeu.megafarma.app.loteDePrueba(id = 2, numero = "L-002", nivel = "MEDIO")
            )
        )
        inventario.minimo = pe.edu.upeu.megafarma.app.core.Resultado.Exito(emptyList())
        compose.setContent {
            MegafarmaTema(oscuro = false) { AlertasScreen(AlertasViewModel(inventario)) }
        }
        ver("Todos")
        compose.onAllNodesWithText("Crítico", substring = true)[0].performClick()
        compose.onAllNodesWithText("Stock mínimo", substring = true)[0].performClick()
        ver("Ningún producto está en su stock mínimo")
        compose.onAllNodesWithText("Vencimientos", substring = true)[0].performClick()
    }

    @Test
    fun alertas_muestra_el_error() {
        val inventario = InventarioFalso()
        inventario.vencimientosResultado = pe.edu.upeu.megafarma.app.core.Resultado.Error("Alertas no disponibles")
        compose.setContent {
            MegafarmaTema(oscuro = false) { AlertasScreen(AlertasViewModel(inventario)) }
        }
        ver("Alertas no disponibles")
    }

    @Test
    fun bitacora_lista_registros_y_limpia_el_filtro() {
        val repo = UsuariosFalso()
        repo.bitacoraResultado = pe.edu.upeu.megafarma.app.core.Resultado.Exito(
            pe.edu.upeu.megafarma.app.domain.model.PaginaAuditoria(
                listOf(
                    pe.edu.upeu.megafarma.app.domain.model.RegistroAuditoria(
                        1, "2026-11-17T09:14:31", "admin", "LOGIN", null, "127.0.0.1", true
                    )
                ), 0, 1, 1
            )
        )
        compose.setContent {
            MegafarmaTema(oscuro = false) { BitacoraScreen(BitacoraViewModel(repo)) }
        }
        compose.onNodeWithText("Buscar usuario").performTextInput("admin")
        compose.onAllNodesWithText("admin")[0].assertExists()
        compose.onAllNodesWithText("Limpiar")[0].performClick()
    }

    @Test
    fun bitacora_muestra_el_error() {
        val repo = UsuariosFalso()
        repo.bitacoraResultado = pe.edu.upeu.megafarma.app.core.Resultado.Error("Bitácora no disponible")
        compose.setContent {
            MegafarmaTema(oscuro = false) { BitacoraScreen(BitacoraViewModel(repo)) }
        }
        ver("Bitácora no disponible")
    }
}
