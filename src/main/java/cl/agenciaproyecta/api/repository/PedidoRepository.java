package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
}
