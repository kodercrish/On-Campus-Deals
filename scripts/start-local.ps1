<#
Development mode: runs every service straight on this machine (no Kubernetes), in the background:
PostgreSQL, Redis and the object store (Docker), auth, marketplace, chat, the gateway, the ML service
and the frontend dev server. Logs go to the logs/ folder. Then open http://localhost:8080.

    scripts\start-local.cmd            (or: powershell -ExecutionPolicy Bypass -File scripts\start-local.ps1)
    scripts\start-local.cmd -Seed      also loads the sample data if the marketplace is empty
    scripts\stop-local.cmd             stops it all again

Needs Docker Desktop, JDK 21 or newer, Maven, Node and Python. The first run takes a few minutes
(Maven and npm downloads, the ML virtual environment and model training); later runs about a minute.
#>
param([switch]$Seed)

$ErrorActionPreference = 'Continue'   # native tools write progress to stderr; failures are checked by hand
$root = Split-Path -Parent $PSScriptRoot
$logs = Join-Path $root 'logs'
New-Item -ItemType Directory -Force $logs | Out-Null

function Say($text) { Write-Host "==> $text" -ForegroundColor Cyan }

function Test-Port($port) {
    [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}

function Wait-Http($url, $seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3
            if ($r.StatusCode -lt 500) { return $true }
        } catch { }
        Start-Sleep -Seconds 2
    }
    return $false
}

# The Java services are built for Java 21. Use JAVA_HOME if it is new enough, otherwise look for a JDK.
function Find-Jdk {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    foreach ($dir in 'C:\Program Files\Java', 'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Microsoft') {
        if (Test-Path $dir) {
            $candidates += Get-ChildItem $dir -Directory -Filter 'jdk*' | Sort-Object Name -Descending | ForEach-Object FullName
        }
    }
    foreach ($jdk in $candidates) {
        $java = Join-Path $jdk 'bin\java.exe'
        if (-not (Test-Path $java)) { continue }
        # A JDK that cannot be run (no permission, broken install) prints no version and is skipped.
        $out = & cmd /c "`"$java`" -version 2>&1"
        if ("$out" -match 'version "(\d+)' -and [int]$Matches[1] -ge 21) { return $jdk }
    }
    throw 'No JDK 21 or newer found. Install one, or set JAVA_HOME to it.'
}

# Starts a command in a hidden window with its output in logs/<name>.log.
function Start-Background($name, $dir, $file, $arguments) {
    $log = Join-Path $logs "$name.log"
    Start-Process -FilePath $file -ArgumentList $arguments -WorkingDirectory $dir -WindowStyle Hidden `
        -RedirectStandardOutput $log -RedirectStandardError (Join-Path $logs "$name.err.log") | Out-Null
}

# ---- infrastructure ----
Say 'Docker: PostgreSQL, Redis, object store'
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw 'Docker is not running. Start Docker Desktop and run this again.' }
# Through cmd, so Docker's progress output (on stderr) is not shown as a PowerShell error.
cmd /c "docker compose -f `"$root\docker-compose.yml`" up -d 2>&1"
if ($LASTEXITCODE -ne 0) { throw 'docker compose up failed (see above).' }

# ---- Java services ----
$env:JAVA_HOME = Find-Jdk
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Say "Java services (using $env:JAVA_HOME)"

$services = @(
    @{ Name = 'auth';        Dir = 'auth-service';        Port = 8081; Env = @{ SPRING_PROFILES_ACTIVE = 'local' } },
    @{ Name = 'marketplace'; Dir = 'marketplace-service'; Port = 8082; Env = @{ ML_SERVICE_URL = 'http://localhost:8090' } },
    @{ Name = 'chat';        Dir = 'chat-service';        Port = 8083; Env = @{} },
    @{ Name = 'gateway';     Dir = 'api-gateway';         Port = 8080; Env = @{} }
)
foreach ($s in $services) {
    if (Test-Port $s.Port) { Write-Host "    $($s.Name) is already running on $($s.Port)"; continue }
    foreach ($key in $s.Env.Keys) { Set-Item "env:$key" $s.Env[$key] }
    Start-Background $s.Name (Join-Path $root $s.Dir) 'mvn.cmd' @('-q', 'spring-boot:run')
    foreach ($key in $s.Env.Keys) { Remove-Item "env:$key" }
    Write-Host "    $($s.Name) starting on $($s.Port)"
}

# ---- ML service ----
Say 'ML service'
$ml = Join-Path $root 'ml-service'
$python = Join-Path $ml '.venv\Scripts\python.exe'
if (Test-Port 8090) {
    Write-Host '    already running on 8090'
} else {
    if (-not (Test-Path $python)) {
        Write-Host '    creating the virtual environment (first run only)'
        python -m venv (Join-Path $ml '.venv')
        & $python -m pip install -q -r (Join-Path $ml 'requirements-dev.txt')
    }
    if (-not (Test-Path (Join-Path $ml 'models\price.joblib'))) {
        Write-Host '    training the models (first run only)'
        Push-Location $ml; & $python -m training.train_all; Pop-Location
    }
    Start-Background 'ml' $ml $python @('-m', 'uvicorn', 'app.main:app', '--port', '8090')
    Write-Host '    starting on 8090'
}

# ---- frontend ----
Say 'Frontend'
$web = Join-Path $root 'web-frontend'
if (Test-Port 5173) {
    Write-Host '    already running on 5173'
} else {
    if (-not (Test-Path (Join-Path $web 'node_modules'))) {
        Write-Host '    installing packages (first run only)'
        Push-Location $web; npm install --silent; Pop-Location
    }
    Start-Background 'frontend' $web 'npm.cmd' @('run', 'dev')
    Write-Host '    starting on 5173'
}

# ---- wait until everything answers ----
Say 'Waiting for everything to come up'
$checks = [ordered]@{
    'auth        :8081' = 'http://localhost:8081/actuator/health'
    'marketplace :8082' = 'http://localhost:8082/actuator/health'
    'chat        :8083' = 'http://localhost:8083/actuator/health'
    'gateway     :8080' = 'http://localhost:8080/actuator/health'
    'ml          :8090' = 'http://localhost:8090/readyz'
    'frontend    :5173' = 'http://127.0.0.1:5173/'
}
$allUp = $true
foreach ($name in $checks.Keys) {
    $up = Wait-Http $checks[$name] 240
    $allUp = $allUp -and $up
    Write-Host ("    {0}  {1}" -f $name, $(if ($up) { 'up' } else { 'NOT UP - see logs\' + $name.Split(' ')[0] + '.log' })) `
        -ForegroundColor $(if ($up) { 'Green' } else { 'Red' })
}

if ($Seed -and $allUp) {
    Say 'Sample data'
    Push-Location (Join-Path $root 'scripts\seed'); python seed.py; Pop-Location
}

Write-Host ''
Write-Host 'Open http://localhost:8080 and create an account, or sign in as a sample student (see scripts/seed/catalog.py).' -ForegroundColor Green
Write-Host "Logs are in $logs. Stop everything with scripts\stop-local.cmd."
