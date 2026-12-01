package pe.edu.upeu.megafarma.security;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class SesionAdminVigente {
    private final JdbcTemplate db;

    public SesionAdminVigente(JdbcTemplate db) {
        this.db = db;
    }

    public boolean esVigente(String usuario, String jti) {
        return jti != null && db.queryForObject(
                "SELECT COUNT(*) FROM usuarios WHERE username = ? AND sesion_admin_jti = ? AND sesion_admin_expira > CURRENT_TIMESTAMP",
                Long.class, usuario, jti) == 1;
    }

    public void cerrar(String usuario, String jti) {
        db.update("UPDATE usuarios SET sesion_admin_jti = NULL, sesion_admin_expira = NULL WHERE username = ? AND sesion_admin_jti = ?",
                usuario, jti);
    }
}
