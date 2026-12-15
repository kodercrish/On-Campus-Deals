# DevOps: from a push to a running deployment

```
git push ──► GitHub webhook ──► ngrok tunnel ──► router ──► Jenkins
                                                              │
     test 6 services ◄────────────────────────────────────────┤
     retrain ML models, log to MLflow, promote if better ◄────┤
     build 6 images, push to Docker Hub (tag = commit) ◄──────┤
     Ansible: Vault + logging + Helm rollout + smoke test ◄───┤
     drift check on live predictions (Evidently) ◄────────────┘
                                                              │
                         Kubernetes (minikube "oncampus") ◄───┘
```

| Piece | Where | What it does |
|---|---|---|
| Jenkins | `jenkins/` (image + `casc.yaml`), runs from `docker-compose.yml` | Configured as code. One pipeline job, `oncampus-deals`, built from the repo's `Jenkinsfile` on every push to `main`. The image carries JDK 21, Maven, Node, Python, the Docker CLI, kubectl, Helm and Ansible, so nothing is installed on the host. |
| Webhook path | `router/nginx.conf`, `ngrok` service | GitHub calls `https://<NGROK_DOMAIN>/oncampus-deals-webhook/`. ngrok forwards to the router, which lets only that path through to Jenkins (`/github-webhook/`); Jenkins itself is not on the internet. |
| Images | Docker Hub `mysticmoose/oncampus-<service>` | Six images, tagged with the short commit hash and `latest`. |
| Ansible | `ansible/` | `site.yml` builds the whole environment (namespaces, Vault, ELK, MLflow, app); `deploy.yml` only Vault and the app; `mlops.yml` only MLflow. Roles: `cluster`, `vault`, `logging`, `mlops`, `app`. Runs inside the Jenkins container. |
| Helm | `helm/oncampus-deals/` | The six services (Deployment, Service, ServiceAccount), PostgreSQL, Redis, the object store, the ingress, and a HorizontalPodAutoscaler for gateway, auth, marketplace, chat and ml. |
| Vault | namespace `vault` | Holds the database passwords, the JWT signing key and the object store keys. Each pod signs in with its Kubernetes service account and can read only its own secrets; the Vault Agent writes them into the pod before the service starts. Dev mode (in memory), refilled by Ansible on every deploy. |
| ELK | namespace `logging` | Filebeat on the node reads every container's log, Logstash keeps the app's namespace, parses JSON lines, the log level and the gateway's access log (method, route, status, latency), Elasticsearch stores them in `oncampus-logs-*`, and Kibana shows them on the "OnCampus Deals overview" dashboard (`ansible/roles/logging/files/kibana-dashboard.ndjson`, imported on every run). |
| MLflow | namespace `mlops` | Tracking server and model registry. Every pipeline run trains the three models (price, moderation, category) and logs the run; a model only replaces the one in use (kept in Jenkins' home, `~/ml-models`) if it scores better on the same test data, and then gets the registry alias `production`. The ML image ships the promoted models. |
| Drift check | `ml-service/monitoring/drift.py` | After the deploy, Evidently compares the live predictions logged in Elasticsearch (moderation score, suggested price) with the current models' answers on the training data. The HTML reports and `drift.json` are kept with the Jenkins build. A report, not a gate. |

## Running it

Needs Docker Desktop and minikube. Secrets come from the project's `.env` (see `.env.example`).

```powershell
minikube start -p oncampus --driver=docker --cpus=6 --memory=10240 --addons=ingress,metrics-server
powershell -File devops\kubeconfig.ps1                        # lets Jenkins reach the cluster (Linux: devops/kubeconfig.sh)
docker compose -f devops\docker-compose.yml --env-file .env up -d --build
minikube tunnel -p oncampus                                    # keep running: serves the ingress on 127.0.0.1
```

| Address | |
|---|---|
| http://localhost:9090 | Jenkins (`admin`, password `JENKINS_ADMIN_PASSWORD` in `.env`) |
| http://oncampus.127.0.0.1.nip.io | The app on Kubernetes |
| http://kibana.127.0.0.1.nip.io/app/dashboards#/view/oncampus-overview | Kibana dashboard: log lines per service, levels, errors, gateway traffic, status codes, latency, busiest routes, ML predictions. Discover has the raw lines (data view "OnCampus Deals logs"). |
| http://mlflow.127.0.0.1.nip.io | MLflow: runs of experiment `oncampus-deals`, models `oncampus-price` / `-moderation` / `-category` |

A push to `main` runs the whole pipeline. To deploy by hand from the Jenkins container:
`docker exec -u jenkins -w /var/jenkins_home/workspace/oncampus-deals/devops/ansible oncampus-ci-jenkins-1 ansible-playbook site.yml -e image_tag=<tag>`.

The generated passwords and keys are kept in the Jenkins container (`~/oncampus-secrets.yml`) so they survive Vault restarts; they are never in git.
