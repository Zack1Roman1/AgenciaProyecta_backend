# Despliegue en Railway

Guía para publicar el backend y una base MySQL administrada en
[Railway](https://railway.com). El despliegue usa el `Dockerfile` del
repositorio y las migraciones de Flyway se aplican solas al arrancar.

## Arquitectura

```text
Railway project
├── backend        Servicio con Dockerfile (Spring Boot, perfil prod)
│   └── volumen    /app/uploads  ← imágenes subidas
└── MySQL          Plugin de base de datos (red privada)
```

- El contenedor escucha en `$PORT`; Railway lo inyecta y el healthcheck usa
  `/actuator/health`.
- `SPRING_PROFILES_ACTIVE=prod` ya viene definido en el `Dockerfile`.
- La base no se expone a Internet: el backend la alcanza por la red privada.
- `railway.json` fija el builder Dockerfile, el healthcheck y la política de
  reinicio.

## 1. Subir el repositorio

```bash
git push origin main
```

Railway despliega desde GitHub. Si el repositorio es privado, autoriza la
GitHub App de Railway durante la creación del proyecto.

## 2. Crear el proyecto y la base

1. En Railway: **New Project → Deploy from GitHub repo** y elige este
   repositorio. Railway detecta `railway.json` y construye con el `Dockerfile`.
2. En el mismo proyecto: **New → Database → MySQL**.
3. Espera a que el servicio MySQL quede disponible.

No conectes la base por el puerto público salvo que necesites inspeccionarla
desde tu equipo; para el backend basta la red privada.

## 3. Variables del servicio backend

En **backend → Variables**, agrega las siguientes. Las referencias
`${{MySQL.MYSQL*}}` se resuelven solas y evitan copiar credenciales a mano
(ajusta `MySQL` si renombraste el servicio de base de datos).

| Variable | Valor |
| --- | --- |
| `DB_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?sslMode=DISABLED&allowPublicKeyRetrieval=true` |
| `DB_USER` | `${{MySQL.MYSQLUSER}}` |
| `DB_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `JWT_SECRET` | `openssl rand -hex 32` (mínimo 32 bytes) |
| `CORS_ORIGINS` | Dominio del frontend, por ejemplo `https://agenciaproyecta.cl` |
| `UPLOADS_DIR` | `/app/uploads` |
| `ADMIN_EMAIL` | Correo del administrador inicial |
| `ADMIN_PASSWORD` | Clave real de 8 a 72 caracteres |
| `ADMIN_RUN` | Cuerpo del RUN, sin DV (por ejemplo `11111111`) |
| `ADMIN_RUN_DV` | Dígito verificador |
| `ADMIN_NOMBRE` | Nombre |
| `ADMIN_APELLIDOS` | Apellidos |
| `ADMIN_FECHA_NACIMIENTO` | `AAAA-MM-DD` |
| `ADMIN_DIRECCION` | Dirección real |
| `ADMIN_TELEFONO` | Teléfono con formato `+569...` |
| `ADMIN_COMUNA` | Código de comuna (por ejemplo `13101`) |

Notas:

- **No definas `PORT`**: lo inyecta Railway. La app usa `${PORT:8080}`.
- `FLYWAY_USER` y `FLYWAY_PASSWORD` son opcionales: si faltan, Flyway reutiliza
  `DB_USER` y `DB_PASSWORD`, que es lo habitual con el plugin de Railway.
- Si prefieres mínimo privilegio, crea un usuario aparte en MySQL para la app y
  otro para Flyway, y define `DB_USER`/`DB_PASSWORD` y
  `FLYWAY_USER`/`FLYWAY_PASSWORD` en consecuencia.
- `ADMIN_*` solo se usa al crear el primer administrador. Si no defines
  `ADMIN_EMAIL` y `ADMIN_PASSWORD`, el arranque continúa sin crearlo (se
  registra una advertencia). Si los defines, deben ser datos reales: el arranque
  falla con los valores de ejemplo de `.env.example`.
- Si el frontend aún no tiene dominio, usa el que Railway genere para el
  servicio web y actualiza `CORS_ORIGINS` después.

## 4. Volumen para las imágenes

1. En **backend → Settings → Volumes → Add Volume**.
2. Monta el volumen en `/app/uploads`.

Sin volumen, los archivos subidos viven dentro del contenedor y se pierden en
cada redeploy. El `Dockerfile` ya crea `/app/uploads` con permisos para el
usuario `app` (uid 1000) y `UPLOADS_DIR` apunta ahí.

## 5. Dominio y primer despliegue

1. En **backend → Settings → Networking → Generate Domain**.
2. Railway ejecuta el deploy, espera el healthcheck y publica el dominio.
3. Verifica:

```bash
curl -fsS https://TU-DOMINIO.up.railway.app/actuator/health
# {"status":"UP"}
```

En los logs del primer arranque deberías ver las migraciones de Flyway
(`V1`, `V2`) y, si configuraste `ADMIN_*`, la creación del administrador.

## 6. Verificación rápida

```bash
# Salud
curl -fsS https://TU-DOMINIO.up.railway.app/actuator/health

# Login del administrador (ajusta correo y clave)
curl -fsS -X POST https://TU-DOMINIO.up.railway.app/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@agenciaproyecta.cl","password":"TU_CLAVE"}'
```

Swagger está desactivado en `prod`, así que la API no publica su
documentación en Railway.

## Actualizaciones

Cada push a la rama conectada dispara un nuevo deploy. Flyway aplica solo las
migraciones pendientes; los datos y el volumen se conservan. Si una migración
falla, el healthcheck no pasa y Railway mantiene el deploy anterior según la
política de reinicio.

## Solución de problemas

| Síntoma | Causa probable | Solución |
| --- | --- | --- |
| El deploy falla en el healthcheck | La app no arranca por una variable faltante o mal formada | Revisa los logs; `JWT_SECRET`, `DB_*` y `ADMIN_PASSWORD` deben ser válidos |
| `Communications link failure` | `DB_URL` mal armado o referencia de MySQL incorrecta | Comprueba `${{MySQL.MYSQLHOST}}` y el nombre real del servicio |
| `Public Key Retrieval is not allowed` | Falta `allowPublicKeyRetrieval=true` | Usa el `DB_URL` de la tabla |
| Las imágenes desaparecen tras un deploy | No hay volumen montado | Monta un volumen en `/app/uploads` |
| `CORS` bloquea al frontend | Origen distinto al declarado | Actualiza `CORS_ORIGINS` con el dominio exacto (esquema incluido) |

## Alternativa por CLI

```bash
npm i -g @railway/cli
railway login
railway link          # selecciona el proyecto
railway up            # construye y despliega el directorio actual
```

El resto de la configuración (base, variables, volumen y dominio) se hace igual
desde el panel de Railway.
