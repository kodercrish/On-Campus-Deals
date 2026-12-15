<#
Stops what scripts\start-local.ps1 started: the services on their ports, then the Docker containers.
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

# Through cmd, so Docker's progress output (on stderr) is not shown as a PowerShell error.
$volumes = if ($Wipe) { '-v' } else { '' }
cmd /c "docker compose -f `"$root\docker-compose.yml`" down $volumes 2>&1"
