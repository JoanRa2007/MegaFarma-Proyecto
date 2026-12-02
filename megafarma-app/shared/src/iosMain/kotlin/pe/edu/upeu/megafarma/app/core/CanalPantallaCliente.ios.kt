package pe.edu.upeu.megafarma.app.core

/* En el celular no hay segunda ventana: el canal existe pero no esta disponible. */
actual fun crearCanalPantallaCliente(): CanalPantallaCliente = CanalPantallaClienteVacio()
