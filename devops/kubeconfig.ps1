<#
Writes devops/.kube/config: the kubeconfig of the "oncampus" minikube cluster, pointed at the
cluster's address on the Docker network (not the 127.0.0.1 port of the host), so Jenkins can use it.
Run again after the cluster is recreated.
#>
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
$ip = (minikube ip -p oncampus).Trim()
$config = kubectl config view --minify --flatten --context oncampus
$config = $config -replace 'server: https://127\.0\.0\.1:\d+', "server: https://${ip}:8443"
New-Item -ItemType Directory -Force (Join-Path $here '.kube') | Out-Null
# ASCII without a BOM, so kubectl inside the Linux container can read it.
[System.IO.File]::WriteAllLines((Join-Path $here '.kube\config'), $config)
Write-Host "Wrote devops/.kube/config for https://${ip}:8443"
