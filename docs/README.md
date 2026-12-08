# Documentación — Agencia Proyecta Backend

Índice de la documentación del repositorio. Los documentos se agrupan por
propósito para separar el modelo de datos, los planes de implementación y las
reglas de negocio.

## Estructura

```text
docs/
├── modelo/                MER canónico y diagrama
├── planes/                Planes de implementación
├── reglas/                Reglas de negocio
├── despliegue.md          Guía de despliegue local y producción
└── despliegue-railway.md  Guía específica de Railway
```

- [`mercadopago.md`](mercadopago.md): pago con Mercado Pago, webhook, simulador, stock y producción.

## Modelo

- [`modelo/mer.md`](modelo/mer.md): explicación del modelo, reglas de precio,
  seed y decisiones de diseño.
- [`modelo/mer.dbml`](modelo/mer.dbml): fuente canónica del MER en DBML.
- [`modelo/mer-diagrama.svg`](modelo/mer-diagrama.svg) y
  [`modelo/mer-diagrama.png`](modelo/mer-diagrama.png): diagrama exportado.

## Planes

- [`planes/plan-api-catalogo-ventas.md`](planes/plan-api-catalogo-ventas.md):
  plan detallado para implementar la API de catálogo, ventas, pagos y
  generador de catálogos.

## Reglas

- [`reglas/reglas-proyecto-perfumeria.md`](reglas/reglas-proyecto-perfumeria.md):
  reglas de negocio y convenciones del proyecto.

## Despliegue

- [`despliegue.md`](despliegue.md): guía completa para local y producción:
  variables, Google Cloud, Mailpit, SMTP real, HTTPS, migraciones y
  verificación del checkout y la boleta.
- [`despliegue-railway.md`](despliegue-railway.md): detalles para publicar el
  backend y MySQL en Railway, incluyendo Google y el correo.

## Mantenimiento

- El MER se edita en `modelo/mer.dbml` y se exporta a `mer-diagrama.svg` y
  `mer-diagrama.png` cuando cambie una migración.
- Las migraciones aplicadas viven en `src/main/resources/db/migration/`.
- No se guardan imágenes del catálogo ni paquetes de análisis en este repo:
  los assets del catálogo pertenecen al repositorio web o al volumen de uploads.
