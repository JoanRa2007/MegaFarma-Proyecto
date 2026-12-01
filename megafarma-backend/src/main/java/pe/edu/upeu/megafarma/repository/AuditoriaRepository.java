package pe.edu.upeu.megafarma.repository;

/*
 * PARA ESTUDIAR · CAPA REPOSITORIO (repository)
 * Bitacora de auditoria. Los filtros vacios ('') significan "todos".
 * Los valores llegan como parametros (:usuario), nunca concatenados al SQL.
 */

import java.util.stream.Stream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.upeu.megafarma.entity.Auditoria;

public interface AuditoriaRepository extends JpaRepository<Auditoria, Long> {

    String CONSULTA = """
            SELECT a FROM Auditoria a
            WHERE (:usuario = '' OR LOWER(a.usuario) LIKE CONCAT('%', LOWER(:usuario), '%'))
              AND (:accion = '' OR a.accion = :accion)
            """;

    @Query(CONSULTA)
    Page<Auditoria> buscar(@Param("usuario") String usuario, @Param("accion") String accion, Pageable pageable);

    @Query(CONSULTA + " ORDER BY a.fecha DESC, a.id DESC")
    Stream<Auditoria> reporte(@Param("usuario") String usuario, @Param("accion") String accion);
}
