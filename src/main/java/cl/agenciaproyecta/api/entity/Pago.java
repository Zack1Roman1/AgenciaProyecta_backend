package cl.agenciaproyecta.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Un intento de pago de un pedido. Cada intento es una fila nueva. */
@Entity
@Table(name = "pago")
@Getter
@Setter
@NoArgsConstructor
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "pedido_id", nullable = false)
    private Long pedidoId;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo", nullable = false, length = 30)
    private MetodoPago metodo;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoPago estado = EstadoPago.pendiente;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    /** Referencia interna del intento (MP-uuid). */
    @Column(name = "referencia")
    private String referencia;

    /** Payment id de Mercado Pago, o token SIM-uuid del simulador. Único. */
    @Column(name = "referencia_externa", unique = true)
    private String referenciaExterna;

    @Column(name = "preferencia_id")
    private String preferenciaId;

    @Column(name = "estado_externo", length = 50)
    private String estadoExterno;

    /** Resumen corto del último estado informado; nunca datos de tarjeta ni personales. */
    @Column(name = "payload_resumen", length = 500)
    private String payloadResumen;

    @Column(name = "stock_descontado", nullable = false)
    private boolean stockDescontado = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "actualizado_at")
    private LocalDateTime actualizadoAt;

    @PrePersist
    void antesDeCrear() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
