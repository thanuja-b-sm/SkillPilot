# Dedicated isolated E2E backend startup script (SkillPilot Stage 7.5).
# - Explicitly activates Spring profile 'e2e'
# - Targets ONLY isolated 'skillpilot_e2e' on port 8081 with CORS http://127.0.0.1:3002
# - Never enables FLYWAY_ALLOW_LIVE_UPGRADE
# - Independently verifies SELECT DATABASE() == 'skillpilot_e2e' before starting Spring Boot

param(
    [switch]$CheckOnly
)

$ErrorActionPreference = "Stop"

function Resolve-MySqlExe {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $fallback = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
    if (Test-Path $fallback) { return $fallback }
    throw "MySQL CLI ('mysql') was not found on PATH or at '$fallback'."
}

$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$backendDir = Join-Path $repoRoot "backend"
$envFile = Join-Path $backendDir ".env"

# Load ONLY database credentials from backend/.env if E2E_* overrides are not already set.
# Deliberately ignores DB_URL and all other development settings.
$envMap = @{}
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^([^#=]+)=(.*)$') {
            $envMap[$matches[1].Trim()] = $matches[2].Trim()
        }
    }
}

$e2eDbUrl = if ($env:E2E_DB_URL) {
    $env:E2E_DB_URL
} else {
    "jdbc:mysql://localhost:3306/skillpilot_e2e?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
}
$e2eDbName = ($e2eDbUrl -replace '^jdbc:mysql://[^/]+/([^?]+).*$','$1')
$e2eDbHost = ($e2eDbUrl -replace '^jdbc:mysql://([^:/]+).*$','$1')
$e2eDbPort = if ($e2eDbUrl -match ':(\d+)/') { $Matches[1] } else { '3306' }

if ($e2eDbName -ne "skillpilot_e2e") {
    throw "REFUSED: E2E JDBC URL must target exact database 'skillpilot_e2e' (resolved '$e2eDbName')."
}

$e2eUser = if ($env:E2E_DB_USERNAME) { $env:E2E_DB_USERNAME } elseif ($envMap['DB_USERNAME']) { $envMap['DB_USERNAME'] } else { "root" }
$e2ePass = if ($env:E2E_DB_PASSWORD) { $env:E2E_DB_PASSWORD } else { $envMap['DB_PASSWORD'] }
if (-not $e2ePass) {
    throw "Missing E2E database password. Set E2E_DB_PASSWORD or configure DB_PASSWORD in backend/.env."
}

$e2ePort = if ($env:E2E_PORT) { $env:E2E_PORT } else { "8081" }
$e2eOrigin = if ($env:E2E_FRONTEND_ORIGIN) { $env:E2E_FRONTEND_ORIGIN } else { "http://127.0.0.1:3002" }

Write-Host "Effective E2E configuration (credentials redacted):" -ForegroundColor Cyan
Write-Host "  SPRING_PROFILES_ACTIVE = e2e"
Write-Host "  E2E_DB_URL             = $e2eDbUrl"
Write-Host "  E2E_DB_USERNAME        = $e2eUser"
Write-Host "  E2E_DB_PASSWORD        = [REDACTED]"
Write-Host "  E2E_PORT               = $e2ePort"
Write-Host "  E2E_FRONTEND_ORIGIN    = $e2eOrigin"

# Independent database identity verification BEFORE Spring Boot / Flyway can run
$mysqlExe = Resolve-MySqlExe
$env:MYSQL_PWD = $e2ePass
try {
    $actualDb = (& $mysqlExe --protocol=TCP --host=$e2eDbHost --port=$e2eDbPort --user=$e2eUser -D $e2eDbName -N -B -e "SELECT DATABASE();" | Select-Object -First 1).Trim()
    if ($LASTEXITCODE -ne 0 -or $actualDb -ne "skillpilot_e2e") {
        throw "REFUSED: Database identity check failed. Expected 'skillpilot_e2e', got '$actualDb'."
    }
    Write-Host "Verified database identity: SELECT DATABASE() => $actualDb" -ForegroundColor Green
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}

if ($CheckOnly) {
    Write-Host "CheckOnly complete. Spring Boot was not started." -ForegroundColor Yellow
    exit 0
}

# Isolate child process environment strictly for E2E
Remove-Item Env:DB_URL -ErrorAction SilentlyContinue
Remove-Item Env:FLYWAY_ALLOW_LIVE_UPGRADE -ErrorAction SilentlyContinue
$env:SPRING_PROFILES_ACTIVE = "e2e"
$env:E2E_DB_URL = $e2eDbUrl
$env:E2E_DB_USERNAME = $e2eUser
$env:E2E_DB_PASSWORD = $e2ePass
$env:E2E_PORT = $e2ePort
$env:E2E_FRONTEND_ORIGIN = $e2eOrigin

Push-Location $backendDir
try {
    & "$backendDir\mvnw.cmd" spring-boot:run "-Dspring-boot.run.profiles=e2e"
} finally {
    Pop-Location
}
