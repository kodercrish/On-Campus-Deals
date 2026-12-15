<#
Stops what scripts\start.ps1 started: the services on their ports, then the Docker containers.
The database keeps its data (the Docker volume stays). Add -Wipe to delete it as well.
#>
param([switch]$Wipe)

$root = Split-Path -Parent $PSScriptRoot

foreach ($port in 8080, 8081, 8082, 8083, 8090, 5173) {
    $owners = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty OwningProcess -Unique
    foreach ($id in $owners) {
        # Kill the whole tree, so Maven and npm go along with the java and node they started.
        taskkill /PID $id /T /F *> $null
        Write-Host "stopped what was on port $port"
    }
}

if ($Wipe) {
    docker compose -f (Join-Path $root 'docker-compose.yml') down -v
} else {
    docker compose -f (Join-Path $root 'docker-compose.yml') down
}
