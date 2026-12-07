# Levanta MySQL en el puerto 3307 y arranca el backend con el perfil local.
# Uso: .\scripts\dev.ps1
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not (Test-Path ".env")) {
    Write-Error "Falta el archivo .env. Copia .env.example y completa las claves."
    exit 1
}

# Spring no lee .env: lo parseamos y exportamos al proceso.
Get-Content ".env" | ForEach-Object {
    $line = $_.Trim()
    if ($line -eq "" -or $line.StartsWith("#")) { return }

    $parts = $line -split "=", 2
    if ($parts.Count -ne 2) { return }

    $name = $parts[0].Trim()
    $value = $parts[1].Trim()
    if ($value.Length -ge 2) {
        $first = $value[0]
        $last = $value[$value.Length - 1]
        if (($first -eq "'" -and $last -eq "'") -or ($first -eq '"' -and $last -eq '"')) {
            $value = $value.Substring(1, $value.Length - 2)
        }
    }
    [Environment]::SetEnvironmentVariable($name, $value, "Process")
}

if (-not $env:SPRING_PROFILES_ACTIVE) { $env:SPRING_PROFILES_ACTIVE = "local" }
if (-not $env:DB_URL) { $env:DB_URL = "jdbc:mysql://localhost:3307/agenciaproyecta" }
if (-not $env:DB_USER) { $env:DB_USER = "root" }

# No arrancar con los valores de ejemplo de .env.example.
$requeridas = @("DB_PASSWORD", "MIGRATOR_PASSWORD", "APP_DB_PASSWORD", "JWT_SECRET", "ADMIN_PASSWORD", "GOOGLE_CLIENT_ID")
foreach ($nombre in $requeridas) {
    $valor = [Environment]::GetEnvironmentVariable($nombre, "Process")
    if ([string]::IsNullOrWhiteSpace($valor) -or $valor -match "CAMBIAR|cambia_esta_clave") {
        Write-Error "La variable $nombre falta o conserva un valor de ejemplo. Edita .env antes de continuar."
        exit 1
    }
}

# El Client ID de Google debe ser el de un cliente OAuth de tipo Web.
if ($env:GOOGLE_CLIENT_ID -notmatch "\.apps\.googleusercontent\.com$") {
    Write-Error "GOOGLE_CLIENT_ID no parece un Client ID de Google Cloud."
    exit 1
}

# MySQL y Mailpit: la app espera la base lista y el SMTP local en el 1025.
docker compose up -d --wait db mailpit
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Mailpit: http://localhost:8025 (los correos de la boleta quedan ahi)"

& .\mvnw.cmd spring-boot:run
exit $LASTEXITCODE
