package pe.edu.upeu.megafarma.app.core

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

actual val descargaReporteDisponible = true

@OptIn(ExperimentalEncodingApi::class)
actual fun guardarReporteEnNavegador(bytes: ByteArray): Boolean = guardarArchivo(Base64.encode(bytes))

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun guardarArchivo(base64: String): Boolean = js("""
    (() => {
        try {
            const datos = Uint8Array.from(atob(base64), caracter => caracter.charCodeAt(0));
            const enlace = document.createElement('a');
            const url = URL.createObjectURL(new Blob([datos], {type: 'text/csv;charset=utf-8'}));
            const fecha = new Date().toISOString().slice(0, 19).replaceAll(':', '-');
            enlace.href = url;
            enlace.download = 'auditoria-megafarma-' + fecha + '.csv';
            document.body.appendChild(enlace);
            enlace.click();
            enlace.remove();
            setTimeout(() => URL.revokeObjectURL(url), 30000);
            return true;
        } catch (_) {
            return false;
        }
    })()
""")
