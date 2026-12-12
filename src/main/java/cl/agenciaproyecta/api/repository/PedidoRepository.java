package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    Page<Pedido> findByUsuarioIdOrderByCreatedAtDesc(Long usuarioId, Pageable pageable);

    long countByEstado(EstadoPedido estado);

    Page<Pedido> findByEstadoOrderByCreatedAtDesc(EstadoPedido estado, Pageable pageable);

    @Query("""
            select p from Pedido p
            where (:estado is null or p.estado = :estado)
              and (:desde is null or p.createdAt >= :desde)
              and (:hasta is null or p.createdAt <= :hasta)
              and (:q is null
                   or lower(p.nombreContacto) like lower(concat('%', :q, '%'))
                   or lower(p.correoContacto) like lower(concat('%', :q, '%'))
                   or str(p.numero) like concat('%', :q, '%')
                   or str(p.id) like concat('%', :q, '%'))
            order by p.createdAt desc
            """)
    Page<Pedido> buscarAdmin(@Param("estado") EstadoPedido estado,
                             @Param("q") String q,
                             @Param("desde") LocalDateTime desde,
                             @Param("hasta") LocalDateTime hasta,
                             Pageable pageable);

    /**
     * Bloquea la fila del pedido hasta el commit. Serializa los webhooks y las
     * resoluciones simuladas concurrentes del mismo pedido (idempotencia).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> buscarConBloqueo(@Param("id") Long id);
}
