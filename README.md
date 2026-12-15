# OnCampus Deals

A marketplace where students of one campus buy and sell items with each other. Students list items with photos and a video, browse and search other students' listings, and chat live with the seller.

> **Status:** the app is built and tested, and every push to `main` goes through the pipeline: Jenkins tests the six services, pushes their images to Docker Hub and deploys them to Kubernetes with Ansible, Helm and Vault, with logs in ELK (see [devops/README.md](devops/README.md)). Design docs are in `docs/`.

## Architecture

Microservices behind a single API Gateway. The browser only talks to the gateway.

| ID | Application | Folder | Stack | Storage | Port |
|---|---|---|---|---|---|
| A01 | Web Frontend | `web-frontend/` | React, TypeScript, Vite, served by Nginx | none | 5173 (dev) |
| A02 | API Gateway | `api-gateway/` | Java 21, Spring Cloud Gateway | none | 8080 |
| A03 | Auth Service | `auth-service/` | Java 21, Spring Boot | `auth_db` (PostgreSQL) | 8081 |
| A04 | Marketplace Service | `marketplace-service/` | Java 21, Spring Boot | `marketplace_db` (PostgreSQL), MinIO | 8082 |
| A05 | Chat Service | `chat-service/` | Java 21, Spring Boot, WebSocket | `chat_db` (PostgreSQL), Redis | 8083 |
| A06 | ML Service | `ml-service/` | Python, FastAPI, scikit-learn, MLflow | model files | 8090 |

The ML service does five jobs: it suggests a price and a category while someone sells, refuses listings that look like scams, rates every asking price against what the item is worth (the "Great deal" badges, the deals row and the price meter), and finds similar listings ("You might also like"). It is optional: with it off, those parts are simply hidden and nothing is moderated automatically (see `ml-service/README.md`; the models train on synthetic data).

## Run it locally

**On Kubernetes, as it is deployed (Windows):** with Docker Desktop running, `scripts\start.cmd` starts the minikube cluster with the app, Vault and logging, plus Jenkins and the webhook tunnel, and opens the way in from the browser. Add `-Seed` to load the sample data the first time. Then:

| | |
|---|---|
| App | http://oncampus.127.0.0.1.nip.io |
| Kibana (logs) | http://kibana.127.0.0.1.nip.io |
| Jenkins | http://localhost:9090 (`admin`, password `JENKINS_ADMIN_PASSWORD` in `.env`) |

`scripts\stop.cmd` stops it all and keeps the data. How a push becomes a deployment: [devops/README.md](devops/README.md).

**On Linux** the same is `scripts/start.sh` (add `--seed`) and `scripts/stop.sh`. There the ingress is on the cluster's own address instead of 127.0.0.1; the script prints the `/etc/hosts` line that makes the addresses above work.

**For development, without Kubernetes:** `scripts\start-local.cmd` runs every service straight on this machine (Maven, uvicorn and the Vite dev server, with live reload) and tells you when to open http://localhost:8080. `scripts\stop-local.cmd` stops it. Logs are in `logs/`. On Linux: `scripts/start-local.sh` and `scripts/stop-local.sh`.

**By hand**, step by step:

You need Docker Desktop, JDK 21 or newer, Node 22, and Python 3.12 or newer.

1. **Infrastructure** (PostgreSQL with the three databases, Redis, MinIO):

       docker compose up -d

2. **Backend services**, each in its own terminal from the service folder:

       cd auth-service
       SPRING_PROFILES_ACTIVE=local mvn spring-boot:run     # dev login, cookies without https

       cd marketplace-service
       ML_SERVICE_URL=http://localhost:8090 mvn spring-boot:run   # leave ML_SERVICE_URL out to run without ML

       cd chat-service
       mvn spring-boot:run                                   # CHAT_BROKER=local runs without Redis

       cd api-gateway
       mvn spring-boot:run

   On Windows with an older default JDK, set `JAVA_HOME` to JDK 21+ first. On JDK 26 add `-DargLine=-Dnet.bytebuddy.experimental=true` to `mvn test`.

3. **ML service** (optional):

       cd ml-service
       python -m venv .venv && .venv/Scripts/activate        # bin/activate on Linux and macOS
       pip install -r requirements-dev.txt
       python -m training.train_all
       uvicorn app.main:app --port 8090

4. **Frontend:**

       cd web-frontend
       npm install
       npm run dev

5. Open **http://localhost:8080** (the gateway, not 5173). On the login page, create an account with a name, email and password, or sign in as one of the sample students. Use two browser profiles (or an incognito window) to chat between two users.

6. **Sample data** (optional, with everything running): `python scripts/seed/seed.py` creates 14 students, about 150 listings with photos (some already sold) and about 30 chats. Sign in as `asha@campus.dev`, `ben@campus.dev` or `carol@campus.dev` (the shared sample password is `SEED_PASSWORD` in `scripts/seed/catalog.py`) to find chats waiting. Run it again with `--reset` to start over. The photos are in `scripts/seed/images` (from Unsplash, listed in `CREDITS.md`), and `scripts/seed/sample-listings` has extra photos and texts for posting listings by hand.

## Tests

| Where | Command |
|---|---|
| each Java service | `mvn test` (the database tests start their own PostgreSQL, no Docker needed) |
| `web-frontend` | `npm test`, `npm run lint`, `npm run build` |
| `ml-service` | `pytest` |

## Configuration

Everything is set by environment variables with local defaults (see each service's `application.yml`). Sign-in is email and password by default (`AUTH_PROVIDER=password`; set `AUTH_ALLOWED_EMAIL_DOMAINS` to allow only campus emails). A real deployment needs `JWT_PRIVATE_KEY` for auth. Microsoft sign-in (`AUTH_PROVIDER=microsoft` with the `MS_*` settings) is still there if an institute tenant becomes available. The dev login (`AUTH_PROVIDER=dev`) must never be enabled outside local use.

## Repository layout

```
api-gateway/          A02
auth-service/         A03
marketplace-service/  A04
chat-service/         A05
ml-service/           A06
web-frontend/         A01
infrastructure/       local database setup (Kubernetes config comes with the pipeline)
scripts/              sample data and photos (seed/)
docs/                 architecture and software design
```

## Documentation

- `docs/report/DeploymentDestroyers.pdf`: the project report (pipeline, deployment, MLOps). Source in the same folder; build it with `pdflatex -output-directory=build DeploymentDestroyers.tex`.
- `docs/architecture details/`: feature and module tables, plus `application architecture/application_architecture.pdf`.
- `docs/software design/<application>/`: class diagrams, design patterns and flows, with a `README.md` per application:
  [api-gateway](docs/software%20design/api-gateway/README.md) ·
  [auth-service](docs/software%20design/auth-service/README.md) ·
  [marketplace-service](docs/software%20design/marketplace-service/README.md) ·
  [chat-service](docs/software%20design/chat-service/README.md) ·
  [web-frontend](docs/software%20design/web-frontend/README.md)

Diagram sources are the `.tex` files next to the images. Rebuild with `tectonic <name>.tex`, then `pdftoppm -png -r 200 -singlefile <name>.pdf <name>`.
