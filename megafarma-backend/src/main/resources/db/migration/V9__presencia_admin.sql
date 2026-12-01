CREATE TABLE admin_presencia (
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
    instancia VARCHAR(40) NOT NULL,
    jti VARCHAR(36) NOT NULL,
    expira TIMESTAMP WITH TIME ZONE NOT NULL,
    cerrada BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (usuario_id, instancia)
);

INSERT INTO admin_presencia (usuario_id, instancia, jti, expira)
SELECT id, 'ARRANQUE', sesion_admin_jti, CURRENT_TIMESTAMP + INTERVAL '30' SECOND
FROM usuarios
WHERE sesion_admin_jti IS NOT NULL AND sesion_admin_expira > CURRENT_TIMESTAMP;
