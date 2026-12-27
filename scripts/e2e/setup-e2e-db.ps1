param(
    [string]$Schema = "skillpilot_e2e"
)

$ErrorActionPreference = "Stop"
$allowed = @("skillpilot_e2e", "skillpilot_test")
if ($allowed -notcontains $Schema.ToLower()) {
    throw "REFUSED: Schema '$Schema' is not in the allowlist ($($allowed -join ', '))."
}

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
    & mysql --protocol=TCP --host=localhost --port=3306 --user=$dbUser -e "DROP DATABASE IF EXISTS ``$Schema``; CREATE DATABASE ``$Schema`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
    if ($LASTEXITCODE -ne 0) { throw "Failed to reset isolated test schema '$Schema'." }
    Write-Host "Reset isolated test database '$Schema' successfully."
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
