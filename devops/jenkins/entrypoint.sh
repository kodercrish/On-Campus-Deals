#!/bin/sh
# The Docker socket from the host belongs to a group that does not exist in this image.
# Give the jenkins user that group, then run Jenkins as jenkins (never as root: the embedded
# PostgreSQL used by the tests refuses to run as root).
set -e

SOCKET=/var/run/docker.sock
if [ -S "$SOCKET" ]; then
    GID=$(stat -c '%g' "$SOCKET")
    if [ "$GID" = "0" ]; then
        # Docker Desktop shares the socket as root:root; let the jenkins user in through a group.
        groupadd -f docker-host
        chgrp docker-host "$SOCKET"
        chmod g+rw "$SOCKET"
        usermod -aG docker-host jenkins
    else
        getent group "$GID" >/dev/null || groupadd -g "$GID" docker-host
        usermod -aG "$(getent group "$GID" | cut -d: -f1)" jenkins
    fi
fi

# The kubeconfig is mounted read-only; Jenkins gets its own copy.
if [ -f /kube/config ]; then
    mkdir -p /var/jenkins_home/.kube
    cp /kube/config /var/jenkins_home/.kube/config
    chown -R jenkins:jenkins /var/jenkins_home/.kube
fi

chown jenkins:jenkins /var/jenkins_home
exec gosu jenkins /usr/bin/tini -- /usr/local/bin/jenkins.sh "$@"
