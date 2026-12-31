param(
    [string]$Schema = "skillpilot_e2e"
)

$ErrorActionPreference = "Stop"
$allowed = @("skillpilot_e2e", "skillpilot_test")
if ($allowed -notcontains $Schema.ToLower()) {
    throw "REFUSED: Schema '$Schema' is not in the allowlist ($($allowed -join ', '))."
}

function Resolve-MySqlExe {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $fallback = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
    if (Test-Path $fallback) { return $fallback }
    throw "MySQL CLI ('mysql') was not found on PATH or at '$fallback'. Install MySQL 8 client or add it to PATH."
}

$mysqlExe = Resolve-MySqlExe
$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$envFile = Join-Path $repoRoot "backend\.env"
$envMap = @{}
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^([^#=]+)=(.*)$') {
            $envMap[$matches[1].Trim()] = $matches[2].Trim()
        }
    }
}

$dbUser = if ($env:E2E_DB_USERNAME) { $env:E2E_DB_USERNAME } elseif ($envMap['DB_USERNAME']) { $envMap['DB_USERNAME'] } else { "root" }
$dbPass = if ($env:E2E_DB_PASSWORD) { $env:E2E_DB_PASSWORD } else { $envMap['DB_PASSWORD'] }

$env:MYSQL_PWD = $dbPass
try {
    & $mysqlExe --protocol=TCP --host=localhost --port=3306 --user=$dbUser -e "CREATE DATABASE IF NOT EXISTS ``$Schema`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
    if ($LASTEXITCODE -ne 0) { throw "Failed to ensure isolated test schema '$Schema'." }

    $dbIdentity = (& $mysqlExe --protocol=TCP --host=localhost --port=3306 --user=$dbUser -D $Schema -N -B -e "SELECT DATABASE();" | Select-Object -First 1).Trim()
    if ($dbIdentity -ne $Schema) {
        throw "REFUSED: Database identity check failed. Expected '$Schema', got '$dbIdentity'."
    }
    Write-Host "Confirmed isolated test database '$dbIdentity' is ready."
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
