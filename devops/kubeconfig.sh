#!/bin/bash
# Writes devops/.kube/config: the kubeconfig of the "oncampus" minikube cluster, pointed at the
# cluster's address on the Docker network, so Jenkins (in its own container) can use it.
# Linux version of kubeconfig.ps1. Run again after the cluster is recreated.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
ip="$(minikube ip -p oncampus)"
mkdir -p "$here/.kube"
kubectl config view --minify --flatten --context oncampus \
    | sed -E "s#server: https://(127\.0\.0\.1|localhost):[0-9]+#server: https://$ip:8443#" \
    > "$here/.kube/config"
echo "Wrote devops/.kube/config for https://$ip:8443"
