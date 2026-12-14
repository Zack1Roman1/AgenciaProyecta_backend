package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    /** Reserva el envío de la boleta: devuelve 1 solo para el primero que llega (idempotente). */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update Pedido p set p.boletaEnviadaAt = :ahora where p.id = :id and p.boletaEnviadaAt is null")
    int reservarEnvioBoleta(@Param("id") Long id, @Param("ahora") LocalDateTime ahora);

    /** Marca la boleta como enviada (reenvío manual). */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update Pedido p set p.boletaEnviadaAt = :ahora where p.id = :id")
    int marcarBoletaEnviada(@Param("id") Long id, @Param("ahora") LocalDateTime ahora);

    /** Libera la reserva cuando el correo falló, para poder reintentar. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update Pedido p set p.boletaEnviadaAt = null where p.id = :id")
    int liberarEnvioBoleta(@Param("id") Long id);

    boolean existsByUsuarioId(Long usuarioId);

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

    // ---- Dashboard (4.12): "venta" = pagada | preparando | enviada | entregada ----

    @Query("select p from Pedido p where p.estado in :estados and p.createdAt >= :desde and p.createdAt < :hasta")
    List<Pedido> ventasEntre(@Param("estados") java.util.Collection<EstadoPedido> estados,
                             @Param("desde") LocalDateTime desde,
                             @Param("hasta") LocalDateTime hasta);

    @Query("select coalesce(sum(p.total), 0) from Pedido p where p.estado in :estados and p.createdAt >= :desde")
    java.math.BigDecimal sumarVentasDesde(@Param("estados") java.util.Collection<EstadoPedido> estados,
                                          @Param("desde") LocalDateTime desde);

    @Query("select count(p) from Pedido p where p.estado in :estados and p.createdAt >= :desde")
    long contarVentasDesde(@Param("estados") java.util.Collection<EstadoPedido> estados,
                           @Param("desde") LocalDateTime desde);

    @Query("""
            select coalesce(i.familia, 'SIN FAMILIA'), sum(i.subtotal)
            from PedidoItem i join i.pedido p
            where p.estado in :estados and p.createdAt >= :desde and p.createdAt < :hasta
            group by coalesce(i.familia, 'SIN FAMILIA')
            order by sum(i.subtotal) desc
            """)
    List<Object[]> ventasPorFamilia(@Param("estados") java.util.Collection<EstadoPedido> estados,
                                    @Param("desde") LocalDateTime desde,
                                    @Param("hasta") LocalDateTime hasta);

    @Query("""
            select i.perfumeId, max(i.nombre), max(i.marca), sum(i.cantidad), sum(i.subtotal)
            from PedidoItem i join i.pedido p
            where p.estado in :estados and p.createdAt >= :desde and p.createdAt < :hasta
            group by i.perfumeId
            order by sum(i.cantidad) desc, sum(i.subtotal) desc
            """)
    List<Object[]> topProductos(@Param("estados") java.util.Collection<EstadoPedido> estados,
                                @Param("desde") LocalDateTime desde,
                                @Param("hasta") LocalDateTime hasta,
                                Pageable pageable);

    List<Pedido> findTop50ByOrderByCreatedAtDesc();
}
