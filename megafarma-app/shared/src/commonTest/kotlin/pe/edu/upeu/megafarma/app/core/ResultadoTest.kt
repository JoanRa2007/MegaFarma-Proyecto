package pe.edu.upeu.megafarma.app.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ResultadoTest {

    @Test
    fun mapear_transformar_un_exito() {
        val r: Resultado<Int> = Resultado.Exito(21)
        val doble = r.mapear { it * 2 }
        assertTrue(doble is Resultado.Exito)
        assertEquals(42, doble.datos)
    }

    @Test
    fun mapear_deja_pasar_el_error_sin_tocarlo() {
        val error = Resultado.Error("falló", 500)
        val mapeado = error.mapear { _: Int -> "no debería ejecutarse" }
        assertSame(error, mapeado)
        assertEquals("falló", (mapeado as Resultado.Error).mensaje)
        assertEquals(500, mapeado.codigo)
    }

    @Test
    fun error_sin_codigo_es_valido() {
        assertNull(Resultado.Error("sin conexión").codigo)
    }

    @Test
    fun exito_conserva_el_valor() {
        val lista = listOf(1, 2, 3)
        val r = Resultado.Exito(lista)
        assertEquals(lista, r.datos)
    }
}
