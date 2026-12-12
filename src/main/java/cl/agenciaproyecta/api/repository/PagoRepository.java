package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.MetodoPago;
import cl.agenciaproyecta.api.entity.Pago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    Optional<Pago> findByReferenciaExterna(String referenciaExterna);

    boolean existsByPedidoIdAndEstado(Long pedidoId, EstadoPago estado);

    List<Pago> findByPedidoIdOrderByCreatedAtDescIdDesc(Long pedidoId);

    Optional<Pago> findFirstByPedidoIdOrderByCreatedAtDescIdDesc(Long pedidoId);

    @Query("select p from Pago p where p.pedidoId in :pedidoIds order by p.createdAt desc, p.id desc")
    List<Pago> findByPedidoIdInOrderByCreatedAtDescIdDesc(@Param("pedidoIds") List<Long> pedidoIds);

    /** Solo el id del pedido (sin cargar la entidad), para bloquear el pedido antes de leer el pago. */
    @Query("select p.pedidoId from Pago p where p.referenciaExterna = :referencia")
    Optional<Long> buscarPedidoIdPorReferenciaExterna(@Param("referencia") String referencia);

    /** Último intento pendiente que todavía no recibió un payment id de la pasarela. */
    Optional<Pago> findFirstByPedidoIdAndMetodoAndEstadoAndReferenciaExternaIsNullOrderByIdDesc(
            Long pedidoId, MetodoPago metodo, EstadoPago estado);

    @Query("select p from Pago p where p.pedidoId in "
            + "(select ped.id from Pedido ped where ped.usuarioId = :usuarioId) "
            + "order by p.createdAt desc, p.id desc")
    List<Pago> findDelUsuario(@Param("usuarioId") Long usuarioId);
}
