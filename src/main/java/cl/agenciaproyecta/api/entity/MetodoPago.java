package cl.agenciaproyecta.api.entity;

/** Métodos permitidos por el CHECK ck_pago_metodo (V4 agrega mercadopago). */
public enum MetodoPago {
    tarjeta,
    transferencia,
    efectivo,
    webpay,
    mercadopago
}
