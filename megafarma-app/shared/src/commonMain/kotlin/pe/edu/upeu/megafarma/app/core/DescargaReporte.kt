package pe.edu.upeu.megafarma.app.core

expect val descargaReporteDisponible: Boolean

expect fun guardarReporteEnNavegador(bytes: ByteArray): Boolean
