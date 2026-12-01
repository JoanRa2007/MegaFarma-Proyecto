package pe.edu.upeu.megafarma.security;

import io.jsonwebtoken.Claims;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.upeu.megafarma.dto.auth.LoginResponseDTO;
import pe.edu.upeu.megafarma.repository.UsuarioRepository;

@Service
public class TraspasoAdmin {
    private final JdbcTemplate db;
    private final JwtService jwt;
    private final UserDetailsService detalles;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final ObjectProvider<JavaMailSender> correos;
    private final CorreoResend resend;
    private final String destino;
    private final String remitente;
    private final SecureRandom azar = new SecureRandom();

    public TraspasoAdmin(JdbcTemplate db, JwtService jwt, UserDetailsService detalles,
            UsuarioRepository usuarios, PasswordEncoder encoder, ObjectProvider<JavaMailSender> correos,
            CorreoResend resend,
            @Value("${app.seguridad.traspaso.destino:}") String destino,
            @Value("${spring.mail.username:}") String remitente) {
        this.db = db;
        this.jwt = jwt;
        this.detalles = detalles;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.correos = correos;
        this.resend = resend;
        this.destino = destino;
        this.remitente = remitente;
    }

    public record Aviso(String id) {}
    private record Activa(long id, String jti, Instant expira) {
        boolean vigente() { return jti != null && expira != null && expira.isAfter(Instant.now()); }
    }
    private record Solicitud(String id, String secreto, String anterior, Instant expira,
            String estado, String codigo, int intentos) {}

    @Transactional
    public LoginResponseDTO iniciar(String usuario, String token) {
        Activa activa = bloquear(usuario);
        if (!activa.vigente() || !hayPresencia(activa)) {
            activar(activa.id(), token);
            db.update("DELETE FROM traspaso_admin WHERE usuario_id=?", activa.id());
            return null;
        }
        Solicitud existente = solicitud(activa.id());
        if (vigente(activa, existente)) return estado("OCUPADO", null);
        String id = UUID.randomUUID().toString();
        String secreto = UUID.randomUUID().toString();
        db.update("DELETE FROM traspaso_admin WHERE usuario_id=?", activa.id());
        db.update("""
                INSERT INTO traspaso_admin(usuario_id, solicitud, secreto_hash, sesion_anterior, expira, estado)
                VALUES (?, ?, ?, ?, ?, 'PENDIENTE')
                """, activa.id(), id, hash(secreto), activa.jti(), Timestamp.from(Instant.now().plusSeconds(120)));
        return estado("PENDIENTE", id + "." + secreto);
    }

    @Transactional
    public Aviso aviso(Claims claims, String instancia) {
        Activa activa = bloquear(claims.getSubject());
        if (!activa.vigente() || !activa.jti().equals(claims.getId())) return new Aviso(null);
        registrarPresencia(activa, instancia == null ? "LEGACY" : instancia);
        Solicitud solicitud = solicitud(activa.id());
        return vigente(activa, solicitud) && solicitud.estado().equals("PENDIENTE")
                ? new Aviso(solicitud.id()) : new Aviso(null);
    }

    @Transactional
    public void cerrarPresencia(Claims claims, String instancia) {
        Activa activa = bloquear(claims.getSubject());
        if (!activa.vigente() || !activa.jti().equals(claims.getId())) return;
        Timestamp gracia = Timestamp.from(Instant.now().plusSeconds(6));
        int modificadas = db.update("""
                UPDATE admin_presencia
                SET cerrada=TRUE, expira=CASE WHEN expira > ? THEN ? ELSE expira END
                WHERE usuario_id=? AND instancia=? AND jti=?
                """, gracia, gracia, activa.id(), instancia, activa.jti());
        if (modificadas == 0) {
            db.update("INSERT INTO admin_presencia(usuario_id, instancia, jti, expira, cerrada) VALUES(?, ?, ?, ?, TRUE)",
                    activa.id(), instancia, activa.jti(), gracia);
        }
        db.update("DELETE FROM admin_presencia WHERE usuario_id=? AND instancia='ARRANQUE'", activa.id());
    }

    @Transactional
    public String decidir(Claims claims, String id, boolean autorizar) {
        Activa activa = bloquear(claims.getSubject());
        Solicitud solicitud = solicitud(activa.id());
        if (!vigente(activa, solicitud) || !activa.jti().equals(claims.getId())
                || !solicitud.id().equals(id) || !solicitud.estado().equals("PENDIENTE")) return "VENCIDA";
        if (!autorizar) {
            cambiarEstado(activa.id(), "RECHAZADA", null);
            return "RECHAZADA";
        }
        JavaMailSender correo = correos.getIfAvailable();
        boolean smtpHabilitado = correo != null && !destino.isBlank() && !remitente.isBlank();
        if ("admin".equals(claims.getSubject()) && (resend.habilitado() || smtpHabilitado)) {
            String codigo = String.format(Locale.ROOT, "%06d", azar.nextInt(1_000_000));
            String asunto = "MegaFarma · Código de cambio de sesión";
            String texto = "Código de verificación: " + codigo
                    + ". Úsalo solo en el dispositivo que acabas de autorizar. Vence en dos minutos y es de un solo uso.";
            boolean enviado = resend.habilitado()
                    ? resend.enviar(destino, asunto, texto)
                    : enviarSmtp(correo, asunto, texto);
            if (!enviado) return "ERROR_CORREO";
            db.update("UPDATE traspaso_admin SET estado='CODIGO', codigo_hash=?, expira=? WHERE usuario_id=?",
                    encoder.encode(codigo), Timestamp.from(Instant.now().plusSeconds(120)), activa.id());
            return "CODIGO";
        }
        cambiarEstado(activa.id(), "APROBADA", null);
        return "APROBADA";
    }

    private boolean enviarSmtp(JavaMailSender correo, String asunto, String texto) {
        var mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(destino);
        mensaje.setSubject(asunto);
        mensaje.setText(texto);
        try {
            correo.send(mensaje);
            return true;
        } catch (MailException e) {
            return false;
        }
    }

    @Transactional
    public LoginResponseDTO continuar(String llave, String codigo) {
        String[] partes = llave.split("\\.", -1);
        if (partes.length != 2) return estado("VENCIDA", null);
        String id = partes[0];
        String secreto = hash(partes[1]);
        var candidatos = db.queryForList("""
                SELECT u.username FROM usuarios u JOIN traspaso_admin t ON u.id=t.usuario_id
                WHERE t.solicitud=? AND t.secreto_hash=?
                """, String.class, id, secreto);
        if (candidatos.isEmpty()) return estado("VENCIDA", null);
        String nombre = candidatos.getFirst();
        Activa activa = bloquear(nombre);
        Solicitud solicitud = solicitud(activa.id());
        if (!vigente(activa, solicitud) || !solicitud.id().equals(id) || !solicitud.secreto().equals(secreto)) {
            return estado("VENCIDA", null);
        }
        switch (solicitud.estado()) {
            case "PENDIENTE":
                if (hayPresencia(activa)) return estado("PENDIENTE", null);
                break;
            case "RECHAZADA":
                return estado(solicitud.estado(), null);
            case "CODIGO":
                if (codigo == null || codigo.isEmpty()) return estadoCodigo("CODIGO", solicitud.expira());
                if (!encoder.matches(codigo, solicitud.codigo())) {
                    if (solicitud.intentos() >= 4) {
                        cambiarEstado(activa.id(), "RECHAZADA", null);
                        return estado("RECHAZADA", null);
                    }
                    db.update("UPDATE traspaso_admin SET intentos=intentos+1 WHERE usuario_id=?", activa.id());
                    return estadoCodigo("CODIGO_INVALIDO", solicitud.expira());
                }
                break;
            case "APROBADA":
                break;
            default:
                return estado("VENCIDA", null);
        }
        var usuario = usuarios.findByUsername(nombre).orElseThrow();
        var principal = detalles.loadUserByUsername(nombre);
        String rol = usuario.getRol().getNombre();
        if (!principal.isEnabled() || !principal.isAccountNonLocked() || !PermisosPorRol.ADMIN.equals(rol)) {
            cambiarEstado(activa.id(), "RECHAZADA", null);
            return estado("RECHAZADA", null);
        }
        String token = jwt.generarToken(principal);
        activar(activa.id(), token);
        db.update("DELETE FROM traspaso_admin WHERE usuario_id=?", activa.id());
        return new LoginResponseDTO(token, "Bearer", jwt.getExpiracionSegundos(), usuario.getUsername(),
                usuario.getNombreCompleto(), rol, PermisosPorRol.permisos(rol), usuario.isDebeCambiarPassword(),
                null, null, null);
    }

    private Activa bloquear(String usuario) {
        return db.queryForObject("SELECT id, sesion_admin_jti, sesion_admin_expira FROM usuarios WHERE username=? FOR UPDATE",
                (r, i) -> {
                    Timestamp expira = r.getTimestamp("sesion_admin_expira");
                    return new Activa(r.getLong("id"), r.getString("sesion_admin_jti"),
                            expira == null ? null : expira.toInstant());
                }, usuario);
    }

    private Solicitud solicitud(long usuario) {
        return db.query("SELECT * FROM traspaso_admin WHERE usuario_id=?", (r, i) ->
                new Solicitud(r.getString("solicitud"), r.getString("secreto_hash"), r.getString("sesion_anterior"),
                        r.getTimestamp("expira").toInstant(), r.getString("estado"), r.getString("codigo_hash"),
                        r.getInt("intentos")), usuario).stream().findFirst().orElse(null);
    }

    private boolean vigente(Activa activa, Solicitud solicitud) {
        return solicitud != null && activa.vigente() && activa.jti().equals(solicitud.anterior())
                && solicitud.expira().isAfter(Instant.now());
    }

    private void activar(long usuario, String token) {
        Claims claims = jwt.leerClaims(token);
        db.update("UPDATE usuarios SET sesion_admin_jti=?, sesion_admin_expira=? WHERE id=?",
                claims.getId(), Timestamp.from(claims.getExpiration().toInstant()), usuario);
        db.update("DELETE FROM admin_presencia WHERE usuario_id=?", usuario);
        db.update("INSERT INTO admin_presencia(usuario_id, instancia, jti, expira) VALUES(?, 'ARRANQUE', ?, ?)",
                usuario, claims.getId(), Timestamp.from(Instant.now().plusSeconds(30)));
    }

    private boolean hayPresencia(Activa activa) {
        return db.queryForObject("""
                SELECT COUNT(*) FROM admin_presencia
                WHERE usuario_id=? AND jti=? AND expira > CURRENT_TIMESTAMP
                """, Long.class, activa.id(), activa.jti()) > 0;
    }

    private void registrarPresencia(Activa activa, String instancia) {
        Instant ahora = Instant.now();
        db.update("DELETE FROM admin_presencia WHERE usuario_id=? AND expira < ?",
                activa.id(), Timestamp.from(ahora.minusSeconds(120)));
        Timestamp expira = Timestamp.from(ahora.plusSeconds(90));
        int modificadas = db.update("""
                UPDATE admin_presencia SET expira=CASE WHEN cerrada THEN expira ELSE ? END
                WHERE usuario_id=? AND instancia=? AND jti=?
                """, expira, activa.id(), instancia, activa.jti());
        if (modificadas == 0) {
            db.update("INSERT INTO admin_presencia(usuario_id, instancia, jti, expira) VALUES(?, ?, ?, ?)",
                    activa.id(), instancia, activa.jti(), expira);
        }
        db.update("DELETE FROM admin_presencia WHERE usuario_id=? AND instancia='ARRANQUE'", activa.id());
    }

    private void cambiarEstado(long usuario, String estado, String codigo) {
        db.update("UPDATE traspaso_admin SET estado=?, codigo_hash=? WHERE usuario_id=?", estado, codigo, usuario);
    }

    private static LoginResponseDTO estado(String valor, String solicitud) {
        return new LoginResponseDTO(null, null, 0, null, null, null, null, false, solicitud, valor, null);
    }

    private static LoginResponseDTO estadoCodigo(String valor, Instant expira) {
        var respuesta = estado(valor, null);
        respuesta.setCodigoRestanteMs(Math.max(0, Duration.between(Instant.now(), expira).toMillis()));
        return respuesta;
    }

    private static String hash(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
