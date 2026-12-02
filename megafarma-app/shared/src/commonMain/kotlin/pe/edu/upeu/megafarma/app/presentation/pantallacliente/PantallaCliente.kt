package pe.edu.upeu.megafarma.app.presentation.pantallacliente

/*
 * PARA ESTUDIAR · PANTALLA DEL CLIENTE
 * Es la ventana que mira al cliente (segundo monitor). No tiene login ni menu:
 * solo escucha lo que publica la caja por el CanalPantallaCliente y lo dibuja
 * con letra grande, para leerse a 1 o 2 metros.
 *
 *  INACTIVA       -> logo de MegaFarma y "Bienvenido".
 *  VENTA_EN_CURSO -> productos con cantidades y el TOTAL en grande.
 *  COBRO_QR       -> "Paga con Yape/Plin", el monto y el QR grande y centrado.
 *  PAGADA         -> "¡Gracias por su compra!" y a los 5 s vuelve a INACTIVA.
 */

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.koin.compose.koinInject
import pe.edu.upeu.megafarma.app.core.CanalPantallaCliente
import pe.edu.upeu.megafarma.app.core.EstadoPantallaCliente
import pe.edu.upeu.megafarma.app.core.FasePantallaCliente
import pe.edu.upeu.megafarma.app.core.soles
import pe.edu.upeu.megafarma.app.presentation.componentes.Iconos
import pe.edu.upeu.megafarma.app.presentation.tema.ColoresMarca
import pe.edu.upeu.megafarma.app.recursos.Res

/* Segundos que se muestra el "Gracias" antes de volver a la bienvenida. */
private const val GRACIAS_MS = 5_000L

@Composable
fun PantallaCliente(canal: CanalPantallaCliente = koinInject()) {
    var estado by remember { mutableStateOf(EstadoPantallaCliente()) }
    // Se escucha una sola vez: cada mensaje de la caja reemplaza el estado y redibuja.
    LaunchedEffect(canal) { canal.escuchar { nuevo -> estado = nuevo } }
    // El "Gracias" dura 5 s; si mientras tanto llega otra venta, este efecto se cancela.
    LaunchedEffect(estado) {
        if (estado.fase == FasePantallaCliente.PAGADA) {
            delay(GRACIAS_MS)
            estado = EstadoPantallaCliente()
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(32.dp)) {
            Marca()
            Spacer(Modifier.height(24.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (estado.fase) {
                    FasePantallaCliente.INACTIVA -> Bienvenida()
                    FasePantallaCliente.VENTA_EN_CURSO -> VentaEnCurso(estado)
                    FasePantallaCliente.COBRO_QR -> CobroQr(estado)
                    FasePantallaCliente.PAGADA -> Gracias()
                }
            }
        }
    }
}

/* Logo pequeño arriba a la izquierda, siempre visible. */
@Composable
private fun Marca() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Logo(56)
        Text("MegaFarma", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun Logo(tamano: Int) {
    Box(
        Modifier.size(tamano.dp).clip(RoundedCornerShape((tamano / 4).dp)).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(Iconos.Farmacia, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size((tamano * 0.55f).dp))
    }
}

@Composable
private fun Bienvenida() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Logo(160)
        Text("Bienvenido", fontSize = 72.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Text("a MegaFarma, su botica de confianza", fontSize = 32.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/* Productos a la izquierda y el total a la derecha (o abajo, si la ventana es angosta). */
@Composable
private fun VentaEnCurso(estado: EstadoPantallaCliente) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val ancho = maxWidth >= 900.dp
        if (ancho) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                ListaProductos(estado, Modifier.weight(1.4f).fillMaxHeight())
                PanelTotal(estado.total, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                ListaProductos(estado, Modifier.weight(1f).fillMaxWidth())
                PanelTotal(estado.total, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ListaProductos(estado: EstadoPantallaCliente, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(28.dp)) {
            Text("Su compra", fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(estado.items) { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${item.cantidad} ×", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(96.dp))
                        Text(item.nombre, fontSize = 30.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f))
                        Text(item.subtotal.soles(), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun PanelTotal(total: Double, modifier: Modifier) {
    Column(
        modifier.clip(MaterialTheme.shapes.large).background(Brush.verticalGradient(ColoresMarca.degradadoPanel)).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("TOTAL", fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f))
        Text(total.soles(), fontSize = 88.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CobroQr(estado: EstadoPantallaCliente) {
    val medio = estado.medio ?: "YAPE"
    val nombre = medio.lowercase().replaceFirstChar { it.uppercase() }
    val qr by produceState<ImageBitmap?>(null, medio) { value = cargarQrCobro(medio) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // El QR ocupa lo que permita la ventana, sin pasar de 560 dp.
        val lado = minOf(maxHeight * 0.62f, maxWidth * 0.8f, 560.dp)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            Text("Paga con $nombre", fontSize = 56.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(estado.monto.soles(), fontSize = 80.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            val imagen = qr
            if (imagen != null) {
                // Fondo blanco: el QR se lee mejor con contraste, tambien en modo oscuro.
                Box(Modifier.size(lado).clip(MaterialTheme.shapes.large).background(Color.White).padding(16.dp)) {
                    Image(imagen, "QR de cobro de $nombre", Modifier.fillMaxSize())
                }
            } else {
                Text("Escanee el QR de $nombre que le muestra el vendedor", fontSize = 30.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Gracias() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Icon(Iconos.Ok, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(160.dp))
        Text("¡Gracias por su compra!", fontSize = 72.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Text("Vuelva pronto", fontSize = 36.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/*
 * Busca la imagen del QR de cobro en composeResources/files: cobro-yape.* o cobro-plin.*
 * (jpeg, jpg o png). Si no existe, devuelve null y la pantalla solo muestra el texto.
 * La usan la pantalla del cliente y el dialogo de respaldo de la caja.
 */
@OptIn(ExperimentalResourceApi::class)
internal suspend fun cargarQrCobro(medio: String): ImageBitmap? {
    for (extension in listOf("jpeg", "jpg", "png")) {
        try {
            return Res.readBytes("files/cobro-${medio.lowercase()}.$extension").decodeToImageBitmap()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // no existe con esta extension: se prueba la siguiente
        }
    }
    return null
}
