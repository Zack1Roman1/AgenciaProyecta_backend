# Contrato de la API (paridad con el frontend)

JSON en camelCase. Montos en CLP enteros. Autenticación: `Authorization: Bearer <jwt>`.
Roles: ADMINISTRADOR (todo), VENDEDOR (solo lectura de gestión), CLIENTE, público.

## Perfume (`PerfumeResponse`)
```json
{
  "id": 1, "slug": "carolina-herrera-212-black", "codigo": "PERF-001",
  "nombre": "212 BLACK", "descripcion": "…",
  "marcaId": 7, "marcaNombre": "CAROLINA HERRERA",
  "categoriaId": 1, "categoriaNombre": "Formales",
  "genero": "Hombre",
  "familia": "DULCE",
  "descriptores": ["AHUMADO"],
  "notas": ["anís", "lavanda", "vainilla", "almizcle"],
  "ml": 100,
  "precio": 54990, "descuento": 20, "precioOferta": 43990,
  "moneda": "CLP",
  "stock": 23, "stockCritico": 3, "critico": false,
  "temporada": "todo_el_ano",
  "destacado": true, "novedad": true, "vistas": 442,
  "activo": true,
  "imagenPrincipal": { "id": 1, "ruta": "/uploads/perfumes/x.jpg", "alt": "…" }
}
```
`genero` ∈ Hombre|Mujer|Mixto; `familia` nullable; `precioOferta` null si `descuento = 0`;
`critico = stock <= stockCritico`. Las fichas (`/{id}`, `/slug/{slug}`) agregan
`otrasPresentaciones: [{id, slug, ml, precio, precioOferta, stock}]`.
`precioOferta = max(9990, round(precio·(1−d/100)/1000)·1000 − 10)`.

### Endpoints de perfumes
| Método | Ruta | Acceso |
|---|---|---|
| GET | `/api/v1/perfumes` | público (activos) |
| GET | `/api/v1/perfumes/{id}`, `/slug/{slug}` | público |
| POST | `/api/v1/perfumes/slug/{slug}/vista` → 204 | público |
| GET | `/api/v1/perfumes/gestion`, `/gestion/{id}`, `/gestion/slug/{slug}` | ADMIN, VENDEDOR |
| POST/PUT/PATCH/DELETE | `/api/v1/perfumes…` | ADMIN |
| POST | `/api/v1/perfumes/{id}/duplicar` `{ml,precio,stock}` → 201 | ADMIN |

Filtros (opcionales, listas con repetición): `q, categoriaId, marcaId, genero, familia, descriptor, nota,
temporada, ml, minPrecio, maxPrecio, soloOfertas, soloDestacados, soloNovedades, disponibles`,
`orden = vistos|precio-asc|precio-desc|novedades|nombre`. Gestión suma `stock=con|bajo|agotado`, `soloCriticos`
(y `orden=stock-asc`). Un `orden` o `stock` desconocido se ignora.

**PerfumeRequest** agrega `genero`, `familia`, `descriptores[]`, `notas[]`, `descuento` (0–90), `destacado`, `novedad`.
`GET /api/v1/etiquetas?tipo=GENERO|FAMILIA|DESCRIPTOR`, `GET /api/v1/notas`.

## Categoría
`{ "id", "nombre", "slug", "descripcion", "activa" }`. Borrar una categoría con perfumes → 409.

## Pedido (`PedidoResponse`)
```json
{
  "id": 1, "numero": 10001, "usuarioId": 8,
  "estado": "pagada",
  "metodoPago": "MercadoPago",
  "pagoEstado": "aprobado",
  "creadoEn": "2026-12-11T15:05:00",
  "subtotal": 199950, "descuento": 0, "envio": 0, "total": 199950,
  "cliente": {
    "nombre": "…", "correo": "…", "telefono": "+569…", "direccion": "…",
    "comunaId": 7101, "comuna": "Talca", "regionId": 7, "region": "Maule"
  },
  "items": [
    { "id": 1, "productoId": 90, "codigo": "PERF-090", "nombre": "TACO ROSADO",
      "marca": "Carolina Herrera", "familia": "DULCE", "ml": 100,
      "precioUnitario": 72990, "cantidad": 2, "subtotal": 145980 }
  ]
}
```
`estado` ∈ pendiente|preparando|pagada|enviada|entregada|cancelada; `pagoEstado` ∈ aprobado|pendiente|rechazado|reembolsado.
Dinero: subtotal = Σ precio efectivo × cantidad; `descuento` informativo (no se resta); `envio` = 4990 si
0 < subtotal < 50000 (`tienda.envio.costo`, `tienda.envio.umbral-gratis`); `total = subtotal + envio`.
Transiciones de estado (`PATCH /pedidos/{id}/estado`, ADMIN): cancelada es final; mismo estado es idempotente;
no se vuelve a pendiente; desde pendiente solo `cancelada` (el paso a pagada ocurre al aprobarse el pago);
cancelar repone stock.

## Usuarios (ADMIN)
`GET /usuarios?q&rol&activo`, `POST /usuarios/admin`, `PUT /{id}`, `PATCH /{id}/rol`, `PATCH /{id}/activar`,
`PATCH /{id}/desactivar`, `DELETE /{id}`. `UsuarioResponse` suma `comunaId`, `regionId`, `creadoEn`.
Reglas: no autodesactivarse/borrarse/cambiarse el rol; siempre ≥1 ADMIN activo; borrar con pedidos o blogs → 409.

## Contacto
`POST /contactos` público `{nombre, correo, asunto?, comentario}`. ADMIN: `GET ?leido=`, `PATCH /{id}/leido {leido}`, `DELETE /{id}`.
Respuesta: `{id, nombre, correo, asunto, comentario, leido, createdAt}`.

## Dashboard (ADMIN)
Venta = pedido pagada|preparando|enviada|entregada.
- `GET /dashboard/resumen` → contadores + `ventasUltimos30Dias`, `pedidosUltimos30Dias`, `clientes`.
- `GET /dashboard/ventas-por-dia?desde&hasta` → `[{fecha,total}]` (días en cero rellenados, máx. 366).
- `GET /dashboard/ventas-por-familia?desde&hasta` → `[{familia,total,porcentaje}]`.
- `GET /dashboard/top-productos?desde&hasta&limite=5` → `[{productoId,nombre,marca,unidades,total}]`.
- `GET /dashboard/ultimos-pedidos?limite=6` → `PedidoResponse[]`.

## Imágenes
`POST /api/v1/imagenes` (multipart) y `POST /api/v1/imagenes/url` `{url, alt}` (https, sin credenciales ni hosts
internos, sin descarga). Rutas `/uploads/...` o `https://...`; solo se borran del almacenamiento las propias.
CSP del frontend: permitir en `img-src` el dominio del bucket/URLs externas.

## Propuesta de mapeo del blog (4.13, sin cambiar el modelo)
Faltan en el modelo: `categoria`, `autor` (hoy `usuario`), `minutosLectura`, y el cuerpo como bloques vs texto plano.
Propuesta: `autor` = nombre del usuario ya asociado; `minutosLectura` calculado (palabras/200) en la respuesta;
`categoria` como campo opcional futuro (migración aparte) y, mientras tanto, el frontend usa un valor fijo;
bloques: guardar el texto plano y que el frontend lo divida por líneas en blanco.
