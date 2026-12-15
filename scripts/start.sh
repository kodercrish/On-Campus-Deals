#!/bin/bash
# Linux version of start.ps1. Starts the whole environment the way it is deployed: the Kubernetes
# cluster (minikube "oncampus") with the app, Vault and logging, and the CI side (Jenkins, the
# webhook router, the ngrok tunnel).
#
#     scripts/start.sh            start everything
#     scripts/start.sh --seed     also load the sample data if the marketplace is empty
#     scripts/stop.sh             stop it all again (data is kept)
#
# The first run creates the cluster and deploys the latest images from Docker Hub (several minutes).
# Needs Docker, minikube, kubectl and curl; secrets come from the project's .env (see .env.example).
# For development without Kubernetes, use scripts/start-local.sh instead.
set -uo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
logs="$root/logs"
mkdir -p "$logs"

profile=oncampus
jenkins=oncampus-ci-jenkins-1
app_host=oncampus.127.0.0.1.nip.io
kibana_host=kibana.127.0.0.1.nip.io
mlflow_host=mlflow.127.0.0.1.nip.io
seed=false
[ "${1:-}" = "--seed" ] && seed=true

say() { printf '\033[36m==> %s\033[0m\n' "$1"; }
fail() { printf '\033[31m%s\033[0m\n' "$1"; exit 1; }

# Waits until a URL answers with anything below 500. Extra arguments go to curl (e.g. a Host header).
wait_http() {
    local url=$1 seconds=$2; shift 2
    local deadline=$((SECONDS + seconds))
    while [ $SECONDS -lt $deadline ]; do
        local code
        code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 5 "$@" "$url")
        if [ "$code" != "000" ] && [ "$code" -lt 500 ]; then return 0; fi
        sleep 3
    done
    return 1
}

# Runs an Ansible playbook from this checkout inside the Jenkins container (that is where Ansible lives).
run_playbook() {
    local playbook=$1; shift
    local log="$logs/ansible-${playbook%.yml}.log"
    docker exec -u root "$jenkins" rm -rf /tmp/devops >/dev/null 2>&1
    docker cp "$root/devops" "$jenkins:/tmp/devops" >/dev/null 2>&1
    docker exec -u root "$jenkins" chown -R jenkins:jenkins /tmp/devops >/dev/null 2>&1
    docker exec -u jenkins -w /tmp/devops/ansible "$jenkins" ansible-playbook "$playbook" "$@" >"$log" 2>&1 \
        || fail "ansible-playbook $playbook failed, see $log"
}

# ---- Docker ----
docker info >/dev/null 2>&1 || fail 'Docker is not running. Start it and run this again.'

# ---- the cluster ----
say "Kubernetes cluster ($profile)"
status=$(minikube status -p "$profile" --format='{{.APIServer}}' 2>&1)
if [[ "$status" == *Running* ]]; then
    echo '    already running'
else
    if [[ "$status" == *"not found"* ]]; then
        echo '    creating it (first run only, a few minutes)'
        minikube start -p "$profile" --driver=docker --cpus=6 --memory=10240 --disk-size=40g \
            --addons=ingress,metrics-server >"$logs/minikube.log" 2>&1
    else
        echo '    starting'
        minikube start -p "$profile" >"$logs/minikube.log" 2>&1
    fi
    [ $? -eq 0 ] || fail "minikube start failed, see $logs/minikube.log"
    minikube addons enable ingress -p "$profile" >/dev/null 2>&1
    minikube addons enable metrics-server -p "$profile" >/dev/null 2>&1
fi
"$root/devops/kubeconfig.sh" >/dev/null
node_ip=$(minikube ip -p "$profile")

# ---- CI: Jenkins, router, ngrok ----
say 'CI: Jenkins, webhook router, ngrok tunnel'
docker compose -f "$root/devops/docker-compose.yml" --env-file "$root/.env" up -d >"$logs/ci.log" 2>&1 \
    || fail "starting Jenkins failed, see $logs/ci.log"
if wait_http http://localhost:9090/login 180; then echo '    Jenkins up'; else echo '    Jenkins not answering yet'; fi

# ---- secrets, and the app if it is not deployed yet ----
say 'Vault secrets'
run_playbook secrets.yml
echo '    in place'

if ! kubectl get deployment gateway -n oncampus -o name >/dev/null 2>&1; then
    say 'First deploy: logging, MLflow and the app, latest images from Docker Hub (several minutes)'
    run_playbook site.yml -e image_tag=latest
else
    # After a restart the pods that started before Vault was refilled are stuck: start them again.
    kubectl get pods -n oncampus --no-headers 2>/dev/null \
        | awk '{ split($2, r, "/"); if (r[1] != r[2] || $3 != "Running") print $1 }' \
        | while read -r pod; do kubectl delete pod "$pod" -n oncampus --wait=false >/dev/null 2>&1; done
fi

# ---- wait until the app answers through the ingress ----
# Checked on the cluster's own address with the host name as a header, so this does not depend on
# how the browser reaches the ingress.
say 'Waiting for the app'
if wait_http "http://$node_ip/api/auth/config" 420 -H "Host: $app_host"; then
    printf '    app     \033[32mup\033[0m\n'; app_up=true
else
    printf '    app     \033[31mNOT UP: kubectl get pods -n oncampus\033[0m\n'; app_up=false
fi
if wait_http "http://$node_ip/api/status" 120 -H "Host: $kibana_host"; then echo '    kibana  up'; else echo '    kibana  not answering yet'; fi

# The sample data goes through the app's own address, because photos are uploaded to the media host.
if $seed && $app_up; then
    say 'Sample data'
    if wait_http "http://$app_host/api/auth/config" 5; then
        (cd "$root/scripts/seed" && GATEWAY="http://$app_host" python3 seed.py)
    else
        echo "    skipped: http://$app_host does not reach the cluster yet (see the /etc/hosts note below)"
    fi
fi

echo
printf '\033[32mApp      http://%s\033[0m\n' "$app_host"
echo "Kibana   http://$kibana_host/app/dashboards#/view/oncampus-overview"
echo "MLflow   http://$mlflow_host"
echo 'Jenkins  http://localhost:9090  (admin, password JENKINS_ADMIN_PASSWORD in .env)'
echo
echo "On Linux the ingress is on the cluster's address ($node_ip), not on 127.0.0.1. If the addresses"
echo 'above do not open, add this line to /etc/hosts:'
echo "    $node_ip $app_host media.127.0.0.1.nip.io $kibana_host $mlflow_host"
echo 'Sample accounts: scripts/seed/catalog.py. Stop everything with scripts/stop.sh.'
