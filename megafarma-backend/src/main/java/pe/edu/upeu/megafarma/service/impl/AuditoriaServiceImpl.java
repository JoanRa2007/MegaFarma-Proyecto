package pe.edu.upeu.megafarma.service.impl;

/*
 * PARA ESTUDIAR · CAPA SERVICIO - IMPLEMENTACION (service.impl)
 * Bitacora de auditoria (HU-45).
 *  - REQUIRES_NEW: el registro se guarda en su propia transaccion, asi queda
 *    aunque la operacion principal falle (por ejemplo, un login rechazado).
 *  - Nunca rompe el flujo principal: si falla al guardar, solo se registra en el log.
 *  - La IP es la de la conexion (getRemoteAddr). No se confia en X-Forwarded-For,
 *    porque cualquier cliente podria falsificarla.
 */

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import pe.edu.upeu.megafarma.dto.AuditoriaResponseDTO;
import pe.edu.upeu.megafarma.dto.PaginaResponseDTO;
import pe.edu.upeu.megafarma.entity.Auditoria;
import pe.edu.upeu.megafarma.repository.AuditoriaRepository;
import pe.edu.upeu.megafarma.service.AuditoriaService;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class AuditoriaServiceImpl implements AuditoriaService {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaServiceImpl.class);

    private final AuditoriaRepository repositorio;

    public AuditoriaServiceImpl(AuditoriaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(String accion, String detalle, boolean exito) {
        guardar(usuarioActual(), accion, detalle, exito);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarDe(String usuario, String accion, String detalle, boolean exito) {
        guardar(usuario, accion, detalle, exito);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarEnTransaccion(String accion, String detalle) {
        repositorio.save(crearRegistro(usuarioActual(), accion, detalle, true));
    }

    private static String usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null || !auth.isAuthenticated() ? "anonimo" : auth.getName();
    }

    private static Auditoria crearRegistro(String usuario, String accion, String detalle, boolean exito) {
        Auditoria a = new Auditoria();
        a.setFecha(LocalDateTime.now());
        a.setUsuario(recortar(usuario == null || usuario.isBlank() ? "anonimo" : usuario, 50));
        a.setAccion(recortar(accion, 40));
        a.setDetalle(recortar(detalle, 250));
        a.setIp(ipActual());
        a.setExito(exito);
        return a;
    }

    private void guardar(String usuario, String accion, String detalle, boolean exito) {
        try {
            Auditoria a = repositorio.save(crearRegistro(usuario, accion, detalle, exito));
            log.info("AUDITORIA | usuario={} accion={} exito={} ip={} detalle={}",
                    a.getUsuario(), a.getAccion(), exito, a.getIp(), a.getDetalle());
        } catch (Exception e) {
            log.error("No se pudo registrar la auditoria de {}", accion, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponseDTO<AuditoriaResponseDTO> buscar(String usuario, String accion, int pagina, int tamanio) {
        PageRequest pageable = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamanio, 1), 100),
                Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("id")));
        Page<Auditoria> resultado = repositorio.buscar(
                filtroUsuario(usuario),
                filtroAccion(accion),
                pageable);
        return PaginaResponseDTO.de(resultado, resultado.getContent().stream()
                .map(a -> new AuditoriaResponseDTO(a.getId(), a.getFecha(), a.getUsuario(), a.getAccion(),
                        a.getDetalle(), a.getIp(), a.isExito()))
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public void escribirReporte(String usuario, String accion, OutputStream salida) throws IOException {
        var csv = new BufferedWriter(new OutputStreamWriter(salida, StandardCharsets.UTF_8));
        csv.write("\uFEFFFecha;Usuario;Acción;Detalle;IP;Resultado\r\n");
        try (var registros = repositorio.reporte(filtroUsuario(usuario), filtroAccion(accion))) {
            var filas = registros.iterator();
            while (filas.hasNext()) {
                Auditoria a = filas.next();
                csv.write(String.join(";", celdaCsv(a.getFecha().toString()), celdaCsv(a.getUsuario()),
                        celdaCsv(a.getAccion()), celdaCsv(a.getDetalle()), celdaCsv(a.getIp()),
                        celdaCsv(a.isExito() ? "Exitoso" : "Rechazado")));
                csv.write("\r\n");
            }
        }
        csv.flush();
    }

    private static String filtroUsuario(String usuario) {
        return usuario == null ? "" : usuario.trim().toLowerCase(Locale.ROOT);
    }

    private static String filtroAccion(String accion) {
        return accion == null ? "" : accion.trim().toUpperCase(Locale.ROOT);
    }

    private static String celdaCsv(String valor) {
        String texto = valor == null ? "" : valor;
        String inicio = texto.stripLeading();
        // Evita que una hoja de cálculo ejecute campos de texto como fórmulas.
        if (!inicio.isEmpty() && "=+-@".indexOf(inicio.charAt(0)) >= 0) {
            texto = "'" + texto;
        }
        return "\"" + texto.replace("\"", "\"\"") + "\"";
    }

    private static String ipActual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            HttpServletRequest request = atributos.getRequest();
            return request.getRemoteAddr();
        }
        return null;
    }

    private static String recortar(String texto, int maximo) {
        if (texto == null) {
            return null;
        }
        // Se quitan saltos de linea para que nadie pueda falsificar lineas en el log.
        String limpio = texto.replaceAll("[\\r\\n\\t]", " ");
        return limpio.length() > maximo ? limpio.substring(0, maximo) : limpio;
    }
}
