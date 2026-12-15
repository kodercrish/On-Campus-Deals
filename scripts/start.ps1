<#
Starts the whole environment the way it is deployed: the Kubernetes cluster (minikube "oncampus")
with the app, Vault and logging, the CI side (Jenkins, the webhook router, the ngrok tunnel), and
the tunnel that makes the app reachable from the browser.

    scripts\start.cmd            (or: powershell -ExecutionPolicy Bypass -File scripts\start.ps1)
    scripts\start.cmd -Seed      also loads the sample data if the marketplace is empty
    scripts\stop.cmd             stops it all again (data is kept)

The first run creates the cluster and deploys the latest images from Docker Hub (several minutes).
Needs Docker Desktop and minikube; secrets come from the project's .env (see .env.example).
For development without Kubernetes, use scripts\start-local.cmd instead.
#>
param([switch]$Seed)

$ErrorActionPreference = 'Continue'   # native tools write progress to stderr; failures are checked by hand
$root = Split-Path -Parent $PSScriptRoot
$logs = Join-Path $root 'logs'
New-Item -ItemType Directory -Force $logs | Out-Null

$profileName = 'oncampus'
$appUrl = 'http://oncampus.127.0.0.1.nip.io'
$kibanaUrl = 'http://kibana.127.0.0.1.nip.io'
$mlflowUrl = 'http://mlflow.127.0.0.1.nip.io'
$jenkins = 'oncampus-ci-jenkins-1'

function Say($text) { Write-Host "==> $text" -ForegroundColor Cyan }

function Wait-Http($url, $seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
            if ($r.StatusCode -lt 500) { return $true }
        } catch { }
        Start-Sleep -Seconds 3
    }
    return $false
}

# Runs an Ansible playbook from this checkout inside the Jenkins container (that is where Ansible lives).
function Invoke-Playbook($playbook, $extra) {
    cmd /c "docker exec -u root $jenkins rm -rf /tmp/devops >nul 2>&1"
    cmd /c "docker cp `"$root\devops`" ${jenkins}:/tmp/devops >nul 2>&1"
    cmd /c "docker exec -u root $jenkins chown -R jenkins:jenkins /tmp/devops >nul 2>&1"
    $log = Join-Path $logs "ansible-$($playbook -replace '\.yml$', '').log"
    cmd /c "docker exec -u jenkins -w /tmp/devops/ansible $jenkins ansible-playbook $playbook $extra > `"$log`" 2>&1"
    if ($LASTEXITCODE -ne 0) { throw "ansible-playbook $playbook failed, see $log" }
}

# ---- Docker ----
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw 'Docker is not running. Start Docker Desktop and run this again.' }

# ---- the cluster ----
Say "Kubernetes cluster ($profileName)"
$status = cmd /c "minikube status -p $profileName --format={{.APIServer}} 2>&1"
if ("$status" -match 'Running') {
    Write-Host '    already running'
} else {
    if ("$status" -match 'not found') {
        Write-Host '    creating it (first run only, a few minutes)'
        cmd /c "minikube start -p $profileName --driver=docker --cpus=6 --memory=10240 --disk-size=40g --addons=ingress,metrics-server > `"$logs\minikube.log`" 2>&1"
    } else {
        Write-Host '    starting'
        cmd /c "minikube start -p $profileName > `"$logs\minikube.log`" 2>&1"
    }
    if ($LASTEXITCODE -ne 0) { throw "minikube start failed, see $logs\minikube.log" }
    cmd /c "minikube addons enable ingress -p $profileName >nul 2>&1"
    cmd /c "minikube addons enable metrics-server -p $profileName >nul 2>&1"
}
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'devops\kubeconfig.ps1') | Out-Null

# ---- CI: Jenkins, router, ngrok ----
Say 'CI: Jenkins, webhook router, ngrok tunnel'
cmd /c "docker compose -f `"$root\devops\docker-compose.yml`" --env-file `"$root\.env`" up -d > `"$logs\ci.log`" 2>&1"
if ($LASTEXITCODE -ne 0) { throw "starting Jenkins failed, see $logs\ci.log" }
$jenkinsUp = Wait-Http 'http://localhost:9090/login' 180
Write-Host "    Jenkins $(if ($jenkinsUp) { 'up' } else { 'not answering yet' })"

# ---- the tunnel from the browser to the ingress ----
Say 'Tunnel to the cluster (127.0.0.1)'
$tunnel = Get-CimInstance Win32_Process -Filter "Name='minikube.exe'" | Where-Object { $_.CommandLine -match 'tunnel' }
if ($tunnel) {
    Write-Host '    already running'
} else {
    Start-Process -FilePath minikube -ArgumentList 'tunnel', '-p', $profileName -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $logs 'tunnel.log') -RedirectStandardError (Join-Path $logs 'tunnel.err.log') | Out-Null
    Write-Host '    started'
}

# ---- secrets, and the app if it is not deployed yet ----
Say 'Vault secrets'
Invoke-Playbook 'secrets.yml' ''
Write-Host '    in place'

$deployed = cmd /c "kubectl get deployment gateway -n oncampus -o name 2>nul"
if (-not $deployed) {
    Say 'First deploy: logging and the app, latest images from Docker Hub (several minutes)'
    Invoke-Playbook 'site.yml' '-e image_tag=latest'
} else {
    # After a restart the pods that started before Vault was refilled are stuck: start them again.
    $stuck = cmd /c "kubectl get pods -n oncampus --no-headers 2>nul" | Where-Object { $_ -notmatch '\s(\d+)/\1\s+Running' }
    foreach ($line in $stuck) {
        $pod = ($line -split '\s+')[0]
        if ($pod) { cmd /c "kubectl delete pod $pod -n oncampus --wait=false >nul 2>&1" }
    }
}

# ---- wait until the app answers through the ingress ----
Say 'Waiting for the app'
$appUp = Wait-Http "$appUrl/api/auth/config" 420
Write-Host "    app     $(if ($appUp) { 'up' } else { 'NOT UP: kubectl get pods -n oncampus' })" -ForegroundColor $(if ($appUp) { 'Green' } else { 'Red' })
$kibanaUp = Wait-Http "$kibanaUrl/api/status" 120
Write-Host "    kibana  $(if ($kibanaUp) { 'up' } else { 'not answering yet' })"

if ($Seed -and $appUp) {
    Say 'Sample data'
    $env:GATEWAY = $appUrl
    Push-Location (Join-Path $root 'scripts\seed'); python seed.py; Pop-Location
    Remove-Item env:GATEWAY
}

Write-Host ''
Write-Host "App      $appUrl" -ForegroundColor Green
Write-Host "Kibana   $kibanaUrl/app/dashboards#/view/oncampus-overview"
Write-Host "MLflow   $mlflowUrl"
Write-Host 'Jenkins  http://localhost:9090  (admin, password JENKINS_ADMIN_PASSWORD in .env)'
Write-Host 'Sample accounts: scripts/seed/catalog.py. Stop everything with scripts\stop.cmd.'
