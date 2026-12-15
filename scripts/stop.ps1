<#
Stops what scripts\start.ps1 started: the tunnel, Jenkins and its webhook route, and the cluster.
Everything is kept (the cluster's disks, Jenkins' home): the next start picks up where this left off.
#>
$root = Split-Path -Parent $PSScriptRoot

Get-CimInstance Win32_Process -Filter "Name='minikube.exe'" | Where-Object { $_.CommandLine -match 'tunnel' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue; Write-Host 'stopped the tunnel' }

# Through cmd, so Docker's and minikube's progress output (on stderr) is not shown as a PowerShell error.
cmd /c "docker compose -f `"$root\devops\docker-compose.yml`" --env-file `"$root\.env`" stop 2>&1"
cmd /c "minikube stop -p oncampus 2>&1"
