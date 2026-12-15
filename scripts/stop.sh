#!/bin/bash
# Linux version of stop.ps1. Stops what scripts/start.sh started: Jenkins and its webhook route,
# and the cluster. Everything is kept (the cluster's disks, Jenkins' home): the next start picks up
# where this left off.
root="$(cd "$(dirname "$0")/.." && pwd)"

docker compose -f "$root/devops/docker-compose.yml" --env-file "$root/.env" stop
minikube stop -p oncampus
