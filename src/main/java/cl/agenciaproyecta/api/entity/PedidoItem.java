package cl.agenciaproyecta.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Detalle con los datos del perfume congelados al momento de la compra. */
@Entity
@Table(name = "pedido_item")
@Getter
@Setter
@NoArgsConstructor
public class PedidoItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Column(name = "perfume_id", nullable = false)
    private Long perfumeId;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    /** Snapshot de marca al momento de la compra. */
    @Column(name = "marca", nullable = false, length = 150)
    private String marca = "";

    /** Snapshot de familia al momento de la compra (nullable). */
    @Column(name = "familia", length = 100)
    private String familia;

    @Column(name = "codigo", nullable = false, length = 60)
    private String codigo;

    @Column(name = "ml", nullable = false)
    private Integer ml;

    @Column(name = "precio_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioUnitario;

    @Column(name = "cantidad", nullable = false)
    private Integer cantidad;

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;
}
