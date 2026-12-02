package pe.edu.upeu.megafarma.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import pe.edu.upeu.megafarma.app.core.RUTA_PANTALLA_CLIENTE
import pe.edu.upeu.megafarma.app.di.initKoin

/*
 * Punto de entrada de la pagina web: arranca Koin y dibuja la misma App de Compose en el navegador.
 * PARA ESTUDIAR: si la URL termina en #pantalla-cliente, esta ventana es la que mira al
 * cliente (segundo monitor): se dibuja PantallaCliente en lugar de la App con login y menu.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    quitarMensajeDeCarga()
    initKoin()
    val esPantallaCliente = fragmentoUrl() == "#$RUTA_PANTALLA_CLIENTE"
    if (esPantallaCliente) cambiarTitulo("MegaFarma · Pantalla del cliente")
    ComposeViewport {
        if (esPantallaCliente) AppPantallaCliente() else App()
    }
}

private fun quitarMensajeDeCarga() {
    js("var e = document.getElementById('cargando'); if (e) { e.remove(); }")
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun fragmentoUrl(): String = js("window.location.hash")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun cambiarTitulo(titulo: String): Unit = js("{ document.title = titulo; }")
