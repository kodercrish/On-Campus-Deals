#!/bin/bash
# Linux version of stop-local.ps1. Stops what scripts/start-local.sh started: the services, then the
# Docker containers. The database keeps its data (the Docker volume stays). Add --wipe to delete it.
root="$(cd "$(dirname "$0")/.." && pwd)"
logs="$root/logs"

for name in auth marketplace chat gateway ml frontend; do
    pidfile="$logs/$name.pid"
    [ -f "$pidfile" ] || continue
    # Each service was started in its own process group: stop the whole group (Maven and its java,
    # npm and its node), not just the first process.
    if kill -- -"$(cat "$pidfile")" 2>/dev/null; then echo "stopped $name"; fi
    rm -f "$pidfile"
done

if [ "${1:-}" = "--wipe" ]; then
    docker compose -f "$root/docker-compose.yml" down -v
else
    docker compose -f "$root/docker-compose.yml" down
fi
