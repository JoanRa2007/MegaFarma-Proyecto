ALTER TABLE usuarios ADD COLUMN sesion_admin_expira TIMESTAMP WITH TIME ZONE;

CREATE TABLE traspaso_admin (
    usuario_id BIGINT PRIMARY KEY REFERENCES usuarios(id) ON DELETE CASCADE,
    solicitud VARCHAR(36) NOT NULL UNIQUE,
    secreto_hash VARCHAR(64) NOT NULL,
    sesion_anterior VARCHAR(36) NOT NULL,
    expira TIMESTAMP WITH TIME ZONE NOT NULL,
    estado VARCHAR(20) NOT NULL,
    codigo_hash VARCHAR(100),
    intentos INTEGER NOT NULL DEFAULT 0
);
