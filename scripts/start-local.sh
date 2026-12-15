#!/bin/bash
# Linux version of start-local.ps1. Development mode: runs every service straight on this machine
# (no Kubernetes), in the background: PostgreSQL, Redis and the object store (Docker), auth,
# marketplace, chat, the gateway, the ML service and the frontend dev server. Logs go to logs/.
# Then open http://localhost:8080.
#
#     scripts/start-local.sh            start everything
#     scripts/start-local.sh --seed     also load the sample data if the marketplace is empty
#     scripts/stop-local.sh             stop it all again
#
# Needs Docker, JDK 21 or newer, Maven, Node and Python 3. The first run takes a few minutes
# (Maven and npm downloads, the ML virtual environment and model training); later runs about a minute.
set -uo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
logs="$root/logs"
mkdir -p "$logs"
seed=false
[ "${1:-}" = "--seed" ] && seed=true

say() { printf '\033[36m==> %s\033[0m\n' "$1"; }
fail() { printf '\033[31m%s\033[0m\n' "$1"; exit 1; }

# True if something listens on the port (bash's own /dev/tcp, so no extra tools are needed).
port_busy() { (echo >"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }

wait_http() {
    local url=$1 seconds=$2
    local deadline=$((SECONDS + seconds))
    while [ $SECONDS -lt $deadline ]; do
        local code
        code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 3 "$url")
        if [ "$code" != "000" ] && [ "$code" -lt 500 ]; then return 0; fi
        sleep 2
    done
    return 1
}

# Starts a command in its own process group, output in logs/<name>.log, and remembers the group
# in logs/<name>.pid so stop-local.sh can stop it with everything it started (Maven and its java).
start_background() {
    local name=$1 dir=$2; shift 2
    # setsid may fork, so the new group leader writes its own id ($$, the group id) before it
    # becomes the command.
    # shellcheck disable=SC2016
    (cd "$dir" && setsid bash -c 'echo $$ >"$0"; exec "$@"' "$logs/$name.pid" "$@" \
        >"$logs/$name.log" 2>"$logs/$name.err.log" </dev/null &)
}

# The Java services are built for Java 21. Use JAVA_HOME if it is new enough, otherwise java on PATH.
java_version() { "$1" -version 2>&1 | sed -nE 's/.*version "([0-9]+).*/\1/p' | head -1; }
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] && [ "$(java_version "$JAVA_HOME/bin/java")" -ge 21 ] 2>/dev/null; then
    :
elif command -v java >/dev/null && [ "$(java_version java)" -ge 21 ] 2>/dev/null; then
    JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"
else
    fail 'No JDK 21 or newer found. Install one, or set JAVA_HOME to it.'
fi
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"

# ---- infrastructure ----
say 'Docker: PostgreSQL, Redis, object store'
docker info >/dev/null 2>&1 || fail 'Docker is not running. Start it and run this again.'
docker compose -f "$root/docker-compose.yml" up -d || fail 'docker compose up failed (see above).'

# ---- Java services ----
say "Java services (using $JAVA_HOME)"
start_java() {
    local name=$1 dir=$2 port=$3; shift 3
    if port_busy "$port"; then echo "    $name is already running on $port"; return; fi
    start_background "$name" "$root/$dir" env "$@" mvn -q spring-boot:run
    echo "    $name starting on $port"
}
start_java auth        auth-service        8081 SPRING_PROFILES_ACTIVE=local
start_java marketplace marketplace-service 8082 ML_SERVICE_URL=http://localhost:8090
start_java chat        chat-service        8083
start_java gateway     api-gateway         8080

# ---- ML service ----
say 'ML service'
ml="$root/ml-service"
python="$ml/.venv/bin/python"
if port_busy 8090; then
    echo '    already running on 8090'
else
    if [ ! -x "$python" ]; then
        echo '    creating the virtual environment (first run only)'
        python3 -m venv "$ml/.venv" && "$python" -m pip install -q -r "$ml/requirements-dev.txt"
    fi
    if [ ! -f "$ml/models/price.joblib" ]; then
        echo '    training the models (first run only)'
        (cd "$ml" && "$python" -m training.train_all)
    fi
    start_background ml "$ml" "$python" -m uvicorn app.main:app --port 8090
    echo '    starting on 8090'
fi

# ---- frontend ----
say 'Frontend'
web="$root/web-frontend"
if port_busy 5173; then
    echo '    already running on 5173'
else
    if [ ! -d "$web/node_modules" ]; then
        echo '    installing packages (first run only)'
        (cd "$web" && npm install --silent)
    fi
    start_background frontend "$web" npm run dev
    echo '    starting on 5173'
fi

# ---- wait until everything answers ----
say 'Waiting for everything to come up'
all_up=true
for check in "auth 8081 http://localhost:8081/actuator/health" \
             "marketplace 8082 http://localhost:8082/actuator/health" \
             "chat 8083 http://localhost:8083/actuator/health" \
             "gateway 8080 http://localhost:8080/actuator/health" \
             "ml 8090 http://localhost:8090/readyz" \
             "frontend 5173 http://127.0.0.1:5173/"; do
    read -r name port url <<<"$check"
    if wait_http "$url" 240; then
        printf '    %-11s :%s  \033[32mup\033[0m\n' "$name" "$port"
    else
        printf '    %-11s :%s  \033[31mNOT UP - see logs/%s.log\033[0m\n' "$name" "$port" "$name"
        all_up=false
    fi
done

if $seed && $all_up; then
    say 'Sample data'
    (cd "$root/scripts/seed" && python3 seed.py)
fi

echo
printf '\033[32mOpen http://localhost:8080 and create an account, or sign in as a sample student (see scripts/seed/catalog.py).\033[0m\n'
echo "Logs are in $logs. Stop everything with scripts/stop-local.sh."
