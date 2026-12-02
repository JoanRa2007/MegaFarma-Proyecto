package pe.edu.upeu.megafarma.app.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pruebas de las utilidades de formato: son puras y sostienen toda la UI. */
class FormatoTest {

    @Test
    fun soles_formatea_miles_y_centimos() {
        assertEquals("S/ 0.00", 0.0.soles())
        assertEquals("S/ 0.07", 0.07.soles())
        assertEquals("S/ 1.50", 1.5.soles())
        assertEquals("S/ 12.30", 12.3.soles())
        assertEquals("S/ 999.99", 999.99.soles())
        assertEquals("S/ 1,000.00", 1000.0.soles())
        assertEquals("S/ 1,234.50", 1234.5.soles())
        assertEquals("S/ 1,234,567.89", 1234567.89.soles())
    }

    @Test
    fun soles_redondea_a_dos_decimales() {
        assertEquals("S/ 0.01", 0.005.soles())
        assertEquals("S/ 2.68", 2.675.soles())
        assertEquals("S/ 10.00", 9.999.soles())
    }

    @Test
    fun soles_muestra_negativos_con_signo_delante_del_monto() {
        assertEquals("S/ -1.50", (-1.5).soles())
        assertEquals("S/ -1,000.00", (-1000.0).soles())
    }

    @Test
    fun montoTexto_quita_simbolo_y_comas() {
        assertEquals("0.00", 0.0.montoTexto())
        assertEquals("1234.50", 1234.5.montoTexto())
        assertEquals("1234567.89", 1234567.89.montoTexto())
    }

    @Test
    fun rangoMostrado_arma_el_pie_de_la_tabla() {
        assertEquals("Mostrando 1\u201310 de 57", rangoMostrado(0, TAMANIO_TABLA, 10, 57))
        assertEquals("Mostrando 11\u201320 de 57", rangoMostrado(1, TAMANIO_TABLA, 10, 57))
        assertEquals("Mostrando 51\u201357 de 57", rangoMostrado(5, TAMANIO_TABLA, 7, 57))
        assertEquals("Mostrando 1\u20131 de 1", rangoMostrado(0, TAMANIO_TABLA, 1, 1))
    }

    @Test
    fun rangoMostrado_sin_registros() {
        assertEquals("Sin registros", rangoMostrado(0, TAMANIO_TABLA, 0, 0))
    }

    @Test
    fun fechaHora_recorta_el_iso() {
        assertEquals("2026-11-17 09:14", "2026-11-17T09:14:31.64".fechaHora())
        assertEquals("2026-11-17 09:14", "2026-11-17T09:14".fechaHora())
        assertEquals("corto", "corto".fechaHora())
    }

    @Test
    fun nuevaClave_es_hexadecimal_de_32_caracteres() {
        val clave = nuevaClave()
        assertEquals(32, clave.length)
        assertTrue(clave.all { it in "0123456789abcdef" }, "clave no hexadecimal: $clave")
        assertTrue(nuevaClave() != clave, "dos claves seguidas no deberían coincidir")
    }

    @Test
    fun esFechaValida_acepta_el_formato_del_backend() {
        assertTrue(esFechaValida("2026-11-17"))
        assertTrue(esFechaValida("2026-01-01"))
        assertTrue(esFechaValida("2026-12-31"))
    }

    @Test
    fun esFechaValida_rechaza_formatos_incorrectos() {
        assertFalse(esFechaValida(""))
        assertFalse(esFechaValida("2026-11"))
        assertFalse(esFechaValida("17-11-2026"))
        assertFalse(esFechaValida("2026-1-17"))
        assertFalse(esFechaValida("2026-11-1"))
        assertFalse(esFechaValida("2026-13-01"))
        assertFalse(esFechaValida("2026-00-01"))
        assertFalse(esFechaValida("2026-11-00"))
        assertFalse(esFechaValida("2026-11-32"))
        assertFalse(esFechaValida("aaaa-bb-cc"))
        assertFalse(esFechaValida("2026/11/17"))
    }

    @Test
    fun fechaDesdeMillis_convierte_la_epoca() {
        assertEquals("1970-01-01", fechaDesdeMillis(0L))
        assertEquals("1970-01-02", fechaDesdeMillis(86_400_000L))
        assertEquals("1969-12-31", fechaDesdeMillis(-86_400_000L))
    }

    @Test
    fun millisDesdeFecha_convierte_la_epoca() {
        assertEquals(0L, millisDesdeFecha("1970-01-01"))
        assertEquals(86_400_000L, millisDesdeFecha("1970-01-02"))
    }

    @Test
    fun millisDesdeFecha_devuelve_null_si_el_formato_es_invalido() {
        assertEquals(null, millisDesdeFecha("17/11/2026"))
        assertEquals(null, millisDesdeFecha("2026-13-01"))
    }

    @Test
    fun fecha_y_millis_son_inversos() {
        val fechas = listOf("1970-01-01", "2000-02-29", "2026-11-17", "2026-12-31")
        for (fecha in fechas) {
            val ms = millisDesdeFecha(fecha)
            assertTrue(ms != null, "fecha inválida: $fecha")
            assertEquals(fecha, fechaDesdeMillis(ms!!), "ida y vuelta falló para $fecha")
        }
    }

    @Test
    fun fechaCorta_cambia_al_orden_peruano() {
        assertEquals("23/11/2026", "2026-11-23".fechaCorta())
        assertEquals("sin-formato", "sin-formato".fechaCorta())
    }
}
