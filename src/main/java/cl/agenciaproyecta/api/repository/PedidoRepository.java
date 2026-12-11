package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    Page<Pedido> findByUsuarioIdOrderByCreatedAtDesc(Long usuarioId, Pageable pageable);

    long countByEstado(cl.agenciaproyecta.api.entity.EstadoPedido estado);

    Page<Pedido> findByEstadoOrderByCreatedAtDesc(cl.agenciaproyecta.api.entity.EstadoPedido estado, Pageable pageable);

    /**
     * Bloquea la fila del pedido hasta el commit. Serializa los webhooks y las
     * resoluciones simuladas concurrentes del mismo pedido (idempotencia).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> buscarConBloqueo(@Param("id") Long id);
}
