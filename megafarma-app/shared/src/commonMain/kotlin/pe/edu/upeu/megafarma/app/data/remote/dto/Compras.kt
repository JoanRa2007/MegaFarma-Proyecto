package pe.edu.upeu.megafarma.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable data class CompraDto(val id: Long, val proveedor: String, val factura: String, val fecha: String, val total: Double, val pagado: Double)
@Serializable data class RecepcionDto(val proveedor: String, val factura: String, val lineas: List<EntradaRequestDto>)
@Serializable data class AbonoDto(val clave: String, val importe: Double, val metodo: String, val referencia: String)
@Serializable data class LineaCompraDto(val producto: String,val lote: String,val vencimiento: String,val cantidad: Int,val costo: Double)
@Serializable data class PagoCompraDto(val fecha: String,val importe: Double,val metodo: String,val referencia: String)
