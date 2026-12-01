package pe.edu.upeu.megafarma.service;

/*
 * PARA ESTUDIAR · CAPA SERVICIO - CONTRATO (service)
 * Bitacora de auditoria (HU-45).
 */

import java.io.IOException;
import java.io.OutputStream;
import pe.edu.upeu.megafarma.dto.AuditoriaResponseDTO;
import pe.edu.upeu.megafarma.dto.PaginaResponseDTO;

public interface AuditoriaService {

    /* Registra una accion del usuario autenticado. */
    void registrar(String accion, String detalle, boolean exito);

    /* Guarda una acción exitosa en la misma transacción que la operación. */
    void registrarEnTransaccion(String accion, String detalle);

    /* Registra una accion de un usuario indicado (por ejemplo, un login fallido). */
    void registrarDe(String usuario, String accion, String detalle, boolean exito);

    PaginaResponseDTO<AuditoriaResponseDTO> buscar(String usuario, String accion, int pagina, int tamanio);

    void escribirReporte(String usuario, String accion, OutputStream salida) throws IOException;
}
