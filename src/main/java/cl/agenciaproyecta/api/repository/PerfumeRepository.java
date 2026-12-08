package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Perfume;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PerfumeRepository extends JpaRepository<Perfume, Long> {

    /**
     * Descuento atómico: solo actúa si alcanza el stock. Devuelve las filas
     * afectadas (0 = stock insuficiente o perfume inexistente). Sube la versión
     * para que una edición con datos viejos no pise el stock.
     */
    @Modifying(flushAutomatically = true)
    @Query("update versioned Perfume p set p.stock = p.stock - :cantidad "
            + "where p.id = :id and p.stock >= :cantidad")
    int descontarStock(@Param("id") Long id, @Param("cantidad") int cantidad);

    @Modifying(flushAutomatically = true)
    @Query("update versioned Perfume p set p.stock = p.stock + :cantidad "
            + "where p.id = :id")
    int reponerStock(@Param("id") Long id, @Param("cantidad") int cantidad);
}
