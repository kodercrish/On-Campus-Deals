# Jenkins with everything the pipeline needs, so nothing has to be installed on the host:
# JDK 21 (from the base image), Maven, Node, Python, the Docker CLI (talks to the host's Docker),
# kubectl, Helm and Ansible (with the kubernetes.core collection).
FROM jenkins/jenkins:lts-jdk21

USER root

ARG KUBECTL_VERSION=v1.34.1
ARG HELM_VERSION=v3.19.0
ARG NODE_VERSION=24.16.0
ARG DOCKER_VERSION=28.5.1

RUN apt-get update \
    && apt-get install -y --no-install-recommends maven python3 python3-venv python3-pip gosu curl xz-utils \
    && rm -rf /var/lib/apt/lists/*

# Docker CLI only (the daemon is the host's, through the mounted socket)
RUN curl -fsSL "https://download.docker.com/linux/static/stable/x86_64/docker-${DOCKER_VERSION}.tgz" \
    | tar -xz --strip-components=1 -C /usr/local/bin docker/docker

RUN curl -fsSL -o /usr/local/bin/kubectl "https://dl.k8s.io/release/${KUBECTL_VERSION}/bin/linux/amd64/kubectl" \
    && chmod +x /usr/local/bin/kubectl \
    && curl -fsSL "https://get.helm.sh/helm-${HELM_VERSION}-linux-amd64.tar.gz" \
    | tar -xz --strip-components=1 -C /usr/local/bin linux-amd64/helm

RUN curl -fsSL "https://nodejs.org/dist/v${NODE_VERSION}/node-v${NODE_VERSION}-linux-x64.tar.xz" \
    | tar -xJ --strip-components=1 -C /usr/local

# Ansible in its own virtual environment, with the Python client the Kubernetes modules need
RUN python3 -m venv /opt/ansible \
    && /opt/ansible/bin/pip install --no-cache-dir ansible-core==2.18.* kubernetes==31.* \
    && /opt/ansible/bin/ansible-galaxy collection install kubernetes.core -p /usr/share/ansible/collections \
    && ln -s /opt/ansible/bin/ansible-playbook /usr/local/bin/ansible-playbook \
    && ln -s /opt/ansible/bin/ansible /usr/local/bin/ansible

COPY plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

COPY casc.yaml /var/jenkins_home/casc.yaml
ENV CASC_JENKINS_CONFIG=/var/jenkins_home/casc.yaml \
    JAVA_OPTS="-Djenkins.install.runSetupWizard=false"

COPY entrypoint.sh /usr/local/bin/entrypoint.sh
RUN chmod +x /usr/local/bin/entrypoint.sh

# Starts as root only to let the jenkins user use the Docker socket, then drops to jenkins.
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
