package pe.edu.upeu.megafarma.app.data.local

import pe.edu.upeu.megafarma.app.AlmacenEnMemoria
import pe.edu.upeu.megafarma.app.jsonDePrueba
import pe.edu.upeu.megafarma.app.sesionDePrueba
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SesionManagerTest {

    private val almacen = AlmacenEnMemoria()
    private val manager = SesionManager(almacen, jsonDePrueba())

    @Test
    fun sin_datos_guardados_no_hay_sesion() {
        assertNull(manager.sesion.value)
        assertNull(manager.token)
        assertEquals(servidorPorDefecto(), manager.servidor)
    }

    @Test
    fun iniciar_guarda_la_sesion_y_el_token() {
        val sesion = sesionDePrueba()
        manager.iniciar(sesion)

        assertEquals(sesion, manager.sesion.value)
        assertEquals("jwt-123", manager.token)
        assertEquals(1, almacen.datos.size)
        assertTrue(almacen.datos.values.single().contains("jwt-123"))
    }

    @Test
    fun la_sesion_sobrevive_al_reinicio_de_la_app() {
        val sesion = sesionDePrueba(rol = "VENDEDOR", debeCambiarPassword = true)
        manager.iniciar(sesion)

        val reiniciado = SesionManager(almacen, jsonDePrueba())
        val recuperada = reiniciado.sesion.value
        assertNotNull(recuperada)
        assertEquals(sesion, recuperada)
        assertEquals("VENDEDOR", recuperada.rol)
        assertTrue(recuperada.debeCambiarPassword)
    }

    @Test
    fun cerrar_borra_la_sesion() {
        manager.iniciar(sesionDePrueba())
        manager.cerrar()

        assertNull(manager.sesion.value)
        assertNull(manager.token)
        assertTrue(almacen.datos.isEmpty())
        assertNull(SesionManager(almacen, jsonDePrueba()).sesion.value)
    }

    @Test
    fun cambiar_servidor_lo_persiste_para_la_proxima_vez() {
        manager.cambiarServidor("http://192.168.1.50:8080")

        assertEquals("http://192.168.1.50:8080", manager.servidor)
        val reiniciado = SesionManager(almacen, jsonDePrueba())
        assertEquals("http://192.168.1.50:8080", reiniciado.servidor)
    }

    @Test
    fun un_json_corrupto_se_ignora() {
        almacen.guardar("megafarma.sesion", "{esto no es json")
        assertNull(SesionManager(almacen, jsonDePrueba()).sesion.value)
    }

    @Test
    fun un_json_incompleto_se_ignora() {
        almacen.guardar("megafarma.sesion", """{"token":"x"}""")
        assertNull(SesionManager(almacen, jsonDePrueba()).sesion.value)
    }
}
