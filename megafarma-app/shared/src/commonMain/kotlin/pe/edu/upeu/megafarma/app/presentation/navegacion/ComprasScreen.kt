package pe.edu.upeu.megafarma.app.presentation.navegacion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pe.edu.upeu.megafarma.app.core.*
import pe.edu.upeu.megafarma.app.data.remote.MegafarmaApi
import pe.edu.upeu.megafarma.app.data.remote.dto.*
import pe.edu.upeu.megafarma.app.presentation.componentes.GrillaTarjetas
import pe.edu.upeu.megafarma.app.presentation.componentes.Iconos
import pe.edu.upeu.megafarma.app.presentation.componentes.Insignia
import pe.edu.upeu.megafarma.app.presentation.tema.ColoresMarca

private data class AcentosCompras(val cian: Color, val rojo: Color)

@Composable
private fun acentosCompras(): AcentosCompras =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.25f) {
        AcentosCompras(Color(0xFF65E5FF), Color(0xFFFF737D))
    } else {
        AcentosCompras(Color(0xFF00657A), Color(0xFFB42335))
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComprasScreen(puedePagar: Boolean) {
    val api = koinInject<MegafarmaApi>()
    var compras by remember { mutableStateOf(emptyList<CompraDto>()) }
    var revision by remember { mutableStateOf(0) }
    var nueva by remember { mutableStateOf(false) }
    var seleccion by remember { mutableStateOf<Long?>(null) }
    var mensaje by remember { mutableStateOf("") }
    var avisoError by remember { mutableStateOf(false) }
    var mes by remember { mutableStateOf("") }
    LaunchedEffect(revision) {
        when(val r = api.compras()) {
            is Resultado.Exito -> compras = r.datos
            is Resultado.Error -> {
                avisoError = true
                mensaje = r.mensaje
            }
        }
    }
    val acentos = acentosCompras()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (mensaje.isNotBlank()) AvisoCompra(mensaje, avisoError) { mensaje = "" }
        if (nueva) {
            RecepcionForm(api, { nueva = false }) {
                nueva = false
                revision++
                avisoError = false
                mensaje = "Compra registrada e inventario actualizado."
            }
        } else {
            FlowRow(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    .background(Brush.horizontalGradient(ColoresMarca.degradadoPanel)).padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(Modifier.weight(1f).widthIn(min = 220.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Insignia(Iconos.Inventario, Color.White, 48)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Abastecimiento", style = MaterialTheme.typography.headlineSmall,
                            color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Facturas, recepciones y pagos a proveedores.",
                            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.86f))
                    }
                }
                Button(
                    onClick = { nueva = true; mensaje = "" },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0B534D))
                ) { Text("Registrar recepción") }
            }
            CampoCompra("Mes de compra (AAAA-MM)", mes) { mes = it }
            val visibles = compras.filter { it.fecha.startsWith(mes.trim()) }
            val total = visibles.sumOf { it.total }
            val pagado = visibles.sumOf { it.pagado }
            val colores = MaterialTheme.colorScheme
            GrillaTarjetas(anchoMinimo = 210.dp) {
                val tarjeta = Modifier.weight(1f).fillMaxRowHeight()
                val saldo = total - pagado
                IndicadorCompra("Total facturado", total, colores.onPrimaryContainer, Iconos.Recibo, tarjeta)
                IndicadorCompra("Pagado", pagado, acentos.cian, Iconos.Ok, tarjeta)
                IndicadorCompra("Saldo pendiente", saldo,
                    if (saldo > 0.004) acentos.rojo else acentos.cian, Iconos.Recibo, tarjeta)
            }
            Text("Facturas del período", style = MaterialTheme.typography.titleLarge)
            if (visibles.isEmpty()) Text("Sin facturas para este período.")
            for (compra in visibles) {
                val saldo = compra.total - compra.pagado
                val colorEstado = if (compra.pagado < compra.total) acentos.rojo else acentos.cian
                val estado = when {
                    compra.pagado >= compra.total -> "Pagada"
                    compra.pagado > 0 -> "Pago parcial"
                    else -> "Pendiente"
                }
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                    color = colores.surface, border = BorderStroke(1.dp, acentos.cian.copy(alpha = 0.24f))) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Insignia(Iconos.Recibo, acentos.cian, 40)
                            Column(Modifier.weight(1f)) {
                                Text(compra.proveedor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Factura " + compra.factura + " · " + compra.fecha.take(10),
                                    style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
                                if (compra.factura.startsWith("DEMO-")) {
                                    Text("Demostración", style = MaterialTheme.typography.labelSmall, color = colores.onSurfaceVariant)
                                }
                            }
                            Surface(shape = MaterialTheme.shapes.small, color = lerp(colores.surface, colorEstado, 0.12f),
                                contentColor = colorEstado) {
                                Text(estado, Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        HorizontalDivider(color = colores.outlineVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Total", style = MaterialTheme.typography.labelMedium, color = colores.onSurfaceVariant)
                                Text(compra.total.soles(), fontWeight = FontWeight.SemiBold)
                            }
                            Column {
                                Text("Saldo pendiente", style = MaterialTheme.typography.labelMedium, color = colores.onSurfaceVariant)
                                Text(saldo.soles(), color = colorEstado, fontWeight = FontWeight.Bold)
                            }
                            FilledTonalButton(onClick = { seleccion = compra.id }) { Text("Ver lotes y pagos") }
                        }
                        if(seleccion == compra.id) key(compra.id,revision) {
                            DetalleCompraDialog(api, compra, puedePagar, cerrar = { seleccion = null }) {
                                revision++
                                avisoError = false
                                mensaje = "Pago registrado."
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampoCompra(label: String, valor: String, cambiar: (String)->Unit) {
    OutlinedTextField(valor, cambiar, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecepcionForm(api: MegafarmaApi, cerrar: ()->Unit, listo: ()->Unit) {
    val scope = rememberCoroutineScope()
    var proveedor by remember { mutableStateOf("") }
    var factura by remember { mutableStateOf("") }
    var buscar by remember { mutableStateOf("") }
    var opciones by remember { mutableStateOf(emptyList<ProductoDto>()) }
    var producto by remember { mutableStateOf<ProductoDto?>(null) }
    var lote by remember { mutableStateOf("") }
    var vence by remember { mutableStateOf("") }
    var cantidad by remember { mutableStateOf("") }
    var costo by remember { mutableStateOf("") }
    val lineas = remember { mutableStateListOf<Pair<String,EntradaRequestDto>>() }
    var error by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    val acentos = acentosCompras()
    Text("Recepción de mercadería", style = MaterialTheme.typography.titleLarge)
    SelectorProveedor(proveedor) { proveedor = it }
    OutlinedTextField(
        value = factura,
        onValueChange = { factura = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Serie y número de factura") },
        placeholder = { Text("F001-00001234") },
        supportingText = { Text("Copia la serie y el correlativo del comprobante del proveedor.") },
        singleLine = true
    )
    HorizontalDivider()
    Text("Productos y lotes", style = MaterialTheme.typography.titleMedium)
    CampoCompra("Buscar producto por nombre o código", buscar) { buscar = it; producto = null }
    LaunchedEffect(buscar, producto) {
        opciones = emptyList()
        if(buscar.isNotBlank() && producto == null) {
            kotlinx.coroutines.delay(250)
            when(val r = api.productos(buscar,false)) {
                is Resultado.Exito -> opciones = r.datos.contenido.take(6)
                is Resultado.Error -> error = r.mensaje
            }
        }
    }
    opciones.forEach { p -> TextButton({ buscar = p.nombre; producto = p }) { Text(p.nombre + " · " + p.codigo) } }
    CampoCompra("Número de lote", lote) { lote = it }
    CampoCompra("Vencimiento (AAAA-MM-DD)", vence) { vence = it }
    CampoCompra("Cantidad recibida", cantidad) { cantidad = it }
    CampoCompra("Costo unitario (S/)", costo) { costo = it }
    val unidades = cantidad.toIntOrNull() ?: 0
    val precio = costo.replace(',','.').toDoubleOrNull() ?: 0.0
    OutlinedButton({
        val p = producto ?: return@OutlinedButton
        lineas.add(p.nombre to EntradaRequestDto(p.id,lote.trim(),vence,unidades,precio,nuevaClave()))
        error = ""
        producto = null; buscar = ""; lote = ""; vence = ""; cantidad = ""; costo = ""
    }, enabled = !ocupado && producto != null && lote.isNotBlank() && esFechaValida(vence) && unidades>0 && precio.isFinite() && precio>0) { Text("Agregar lote a la factura") }
    if (lineas.isNotEmpty()) {
        SeccionDetalleCompra("Lotes de la recepción", lineas.size, Iconos.Inventario, acentos.cian) {
            lineas.forEachIndexed { index, (nombre, linea) ->
                val costoUnitario = linea.precioCompra ?: 0.0
                FichaMovimientoCompra(
                    nombre, "Lote ${linea.numeroLote}", (linea.cantidad * costoUnitario).soles(),
                    acentos.cian.copy(alpha = 0.12f), acentos.cian
                ) {
                    Text("Vence el ${linea.fechaVencimiento.take(10)}")
                    Text("${linea.cantidad} unidades · ${costoUnitario.soles()} por unidad")
                    TextButton(
                        onClick = { lineas.removeAt(index) },
                        enabled = !ocupado,
                        colors = ButtonDefaults.textButtonColors(contentColor = acentos.rojo)
                    ) {
                        Icon(Iconos.Eliminar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Quitar lote")
                    }
                }
            }
        }
    }
    val total = lineas.sumOf { (_, linea) -> linea.cantidad * (linea.precioCompra ?: 0.0) }
    IndicadorCompra("Total de recepción", total, acentos.cian, Iconos.Recibo, Modifier.widthIn(min = 172.dp))
    if (error.isNotBlank()) AvisoCompra(error, esError = true) { error = "" }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = cerrar, enabled = !ocupado, border = BorderStroke(1.dp, acentos.cian),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = acentos.cian)
        ) {
            Text("←  Volver a compras")
        }
        Button(
            onClick = {
                error = ""
                ocupado = true
                scope.launch {
                    when (val resultado = api.recibir(RecepcionDto(proveedor, factura, lineas.map { it.second }))) {
                        is Resultado.Exito -> listo()
                        is Resultado.Error -> error = resultado.mensaje
                    }
                    ocupado = false
                }
            },
            enabled = !ocupado && proveedor.isNotBlank() && factura.isNotBlank() && lineas.isNotEmpty() && buscar.isBlank()
        ) {
            Text("Confirmar recepción")
        }
    }
}

@Composable
private fun DetalleCompraDialog(
    api: MegafarmaApi, compra: CompraDto, puedePagar: Boolean, cerrar: () -> Unit, listo: () -> Unit
) {
    val acentos = acentosCompras()
    Dialog(onDismissRequest = cerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            val altoMaximo = maxHeight * 0.92f
            Surface(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().heightIn(max = altoMaximo),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, acentos.cian.copy(alpha = 0.45f))
            ) {
                Column {
                    Surface(color = acentos.cian.copy(alpha = 0.10f)) {
                        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Lotes y pagos", color = acentos.cian, style = MaterialTheme.typography.headlineSmall)
                                Text(compra.proveedor + " · " + compra.factura, style = MaterialTheme.typography.bodyMedium)
                            }
                            CerrarAviso(cerrar)
                        }
                    }
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        DetalleCompra(api, compra, puedePagar, listo)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetalleCompra(api: MegafarmaApi, compra: CompraDto, puedePagar: Boolean, listo: () -> Unit) {
    val acentos = acentosCompras()
    var lineas by remember { mutableStateOf(emptyList<LineaCompraDto>()) }
    var pagos by remember { mutableStateOf(emptyList<PagoCompraDto>()) }
    var error by remember { mutableStateOf("") }
    var cargando by remember { mutableStateOf(true) }
    LaunchedEffect(compra.id) {
        when(val r = api.lineas(compra.id)) {
            is Resultado.Exito -> lineas = r.datos
            is Resultado.Error -> error = r.mensaje
        }
        when(val r = api.pagos(compra.id)) {
            is Resultado.Exito -> pagos = r.datos
            is Resultado.Error -> error = r.mensaje
        }
        cargando = false
    }
    if (cargando) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    ResumenPagoCompra(compra)
    SeccionDetalleCompra("Lotes recibidos", lineas.size, Iconos.Inventario, acentos.cian) {
        if (lineas.isEmpty()) Text("Sin lotes para mostrar.", style = MaterialTheme.typography.bodySmall)
        lineas.forEach { linea ->
            FichaMovimientoCompra(linea.producto, linea.lote, (linea.cantidad * linea.costo).soles(),
                acentos.cian.copy(alpha = 0.12f), acentos.cian) {
                Text("Vence el " + linea.vencimiento.take(10))
                Text("${linea.cantidad} unidades · ${linea.costo.soles()} por unidad")
            }
        }
    }
    SeccionDetalleCompra("Historial de pagos", pagos.size, Iconos.Caja, acentos.cian) {
        if (pagos.isEmpty()) Text("Aún no se muestran pagos para esta factura.", style = MaterialTheme.typography.bodySmall)
        pagos.forEach { pago ->
            FichaMovimientoCompra(pago.metodo, pago.fecha.take(10), pago.importe.soles(),
                acentos.cian.copy(alpha = 0.12f), acentos.cian) {
                if (pago.referencia.isNotBlank()) Text("Referencia " + pago.referencia)
            }
        }
    }
    if (error.isNotBlank()) AvisoCompra(error, esError = true) { error = "" }
    if (!puedePagar || compra.total <= compra.pagado) return
    HorizontalDivider(Modifier.padding(vertical = 6.dp))
    Text("Registrar un abono", style = MaterialTheme.typography.titleMedium)
    var importe by remember { mutableStateOf("") }
    var referencia by remember { mutableStateOf("") }
    var metodo by remember { mutableStateOf("Transferencia") }
    var menu by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clave = remember(importe,referencia,metodo) {
        val s = nuevaClave()
        listOf(s.take(8),s.substring(8,12),s.substring(12,16),s.substring(16,20),s.drop(20)).joinToString("-")
    }
    CampoCompra("Importe del pago (S/)", importe) { importe = it }
    Box {
        OutlinedButton({ menu = true }) { Text("Método · " + metodo) }
        DropdownMenu(menu,{ menu = false }) {
            listOf("Efectivo","Transferencia","Tarjeta","Yape","Plin").forEach {
                DropdownMenuItem(text={Text(it)},onClick={metodo = it; menu = false})
            }
        }
    }
    CampoCompra("Referencia de la operación",referencia) { referencia = it }
    val monto = importe.replace(',','.').toDoubleOrNull() ?: 0.0
    Button({
        ocupado = true
        scope.launch {
            when(val r = api.abonar(compra.id,AbonoDto(clave,monto,metodo,referencia))) {
                is Resultado.Exito -> listo()
                is Resultado.Error -> error = r.mensaje
            }
            ocupado = false
        }
    },enabled = !ocupado && monto>0 && monto.isFinite() && (metodo=="Efectivo" || referencia.isNotBlank())) { Text("Registrar pago") }
}

@Composable
private fun AvisoCompra(mensaje: String, esError: Boolean, cerrar: () -> Unit) {
    val acentos = acentosCompras()
    val acento = if (esError) acentos.rojo else acentos.cian
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = acento.copy(alpha = 0.12f),
        contentColor = acento,
        border = BorderStroke(1.dp, acento.copy(alpha = 0.35f))
    ) {
        Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (esError) Iconos.Alerta else Iconos.Recibo, contentDescription = null)
            Text(mensaje, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            CerrarAviso(cerrar)
        }
    }
}

@Composable
private fun CerrarAviso(cerrar: () -> Unit) {
    IconButton(onClick = cerrar) {
        Text("×", style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { contentDescription = "Cerrar" })
    }
}

@Composable
private fun ResumenPagoCompra(compra: CompraDto) {
    val colores = MaterialTheme.colorScheme
    val acentos = acentosCompras()
    val saldo = (compra.total - compra.pagado).coerceAtLeast(0.0)
    val avance = if (compra.total > 0) (compra.pagado / compra.total).coerceIn(0.0, 1.0).toFloat() else 0f
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        color = acentos.cian.copy(alpha = 0.10f), contentColor = colores.onSurface) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pagado ${compra.pagado.soles()} de ${compra.total.soles()}", fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth(),
                color = acentos.cian, trackColor = colores.surfaceVariant)
            Text("Saldo pendiente ${saldo.soles()}", color = if (saldo > 0) acentos.rojo else acentos.cian,
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SeccionDetalleCompra(
    titulo: String, cantidad: Int, icono: androidx.compose.ui.graphics.vector.ImageVector,
    acento: Color, contenido: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, contentDescription = null, tint = acento)
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(cantidad.toString(), color = acento, style = MaterialTheme.typography.labelLarge)
        }
        contenido()
    }
}

@Composable
private fun FichaMovimientoCompra(
    titulo: String, etiqueta: String, importe: String, fondo: Color, texto: Color,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(titulo, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(importe, color = texto, fontWeight = FontWeight.Bold)
            }
            Surface(shape = RoundedCornerShape(20.dp), color = fondo, contentColor = texto) {
                Text(etiqueta, Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
            ProvideTextStyle(MaterialTheme.typography.bodySmall) { contenido() }
        }
    }
}

@Composable
private fun IndicadorCompra(
    titulo: String, monto: Double, acento: Color, icono: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier
) {
    val fondo = lerp(MaterialTheme.colorScheme.surface, acento, 0.09f)
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = fondo,
        border = BorderStroke(1.dp, acento.copy(alpha = 0.23f))) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Insignia(icono, acento, 40)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titulo, style = MaterialTheme.typography.labelLarge, color = acento)
                Text(monto.soles(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private data class ProveedorCatalogo(val nombre: String, val rubro: String)

private val proveedoresCatalogo = listOf(
    ProveedorCatalogo("Química Suiza S.A.C.", "Distribución y logística"),
    ProveedorCatalogo("Medifarma S.A.", "Laboratorio farmacéutico"),
    ProveedorCatalogo("Drofasa · FASADRO S.A.C.", "Distribución farmacéutica")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectorProveedor(proveedor: String, seleccionar: (String) -> Unit) {
    var otro by remember { mutableStateOf(false) }
    val colores = MaterialTheme.colorScheme
    val cian = acentosCompras().cian
    Text("Seleccionar proveedor", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        proveedoresCatalogo.forEach { opcion ->
            val seleccionado = proveedor == opcion.nombre
            Surface(
                Modifier.widthIn(min = 210.dp), shape = RoundedCornerShape(20.dp),
                color = if (seleccionado) cian.copy(alpha = 0.13f) else colores.surfaceVariant,
                contentColor = colores.onSurface,
                border = BorderStroke(1.dp, if (seleccionado) cian else colores.outlineVariant)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(opcion.nombre, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(opcion.rubro, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { otro = false; seleccionar(opcion.nombre) },
                        colors = ButtonDefaults.textButtonColors(contentColor = cian)) {
                        Text(if (seleccionado) "Seleccionado" else "Seleccionar")
                    }
                }
            }
        }
    }
    TextButton(onClick = { otro = !otro; seleccionar("") }) {
        Text(if (otro) "Volver al catálogo" else "Usar otro proveedor")
    }
    if (otro) CampoCompra("Nombre del proveedor", proveedor, seleccionar)
}
