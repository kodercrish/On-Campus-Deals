# OnCampus Deals

A marketplace where students of one campus buy and sell items with each other. Students list items with photos and a video, browse and search other students' listings, and chat live with the seller.

> **Status:** design phase. The architecture and software design are documented in `docs/`; the service folders hold placeholders for the implementation.

## Architecture

Microservice architecture behind a single API Gateway. The browser only talks to the gateway.

| ID | Application | Folder | Stack | Storage |
|---|---|---|---|---|
| A01 | Web Frontend | `web-frontend/` | React + TypeScript (Vite), served by Nginx | none |
| A02 | API Gateway | `api-gateway/` | Java, Spring Cloud Gateway | none (stateless) |
| A03 | Auth Service | `auth-service/` | Java, Spring Boot | `auth_db` (PostgreSQL) |
| A04 | Marketplace Service | `marketplace-service/` | Java, Spring Boot | `marketplace_db` (PostgreSQL), MinIO |
| A05 | Chat Service | `chat-service/` | Java, Spring Boot | `chat_db` (PostgreSQL), Redis (pub/sub) |

Each service owns its own database (database per service) and the whole system runs on Kubernetes (`infrastructure/`).

## Repository layout

```
api-gateway/          A02 · src/, tests/
auth-service/         A03 · src/, tests/
marketplace-service/  A04 · src/, tests/
chat-service/         A05 · src/, tests/
web-frontend/         A01 · src/, tests/
infrastructure/       deployment config
docs/                 architecture and software design
```

## Documentation

- `docs/architecture details/`: feature and module tables, plus `application architecture/application_architecture.pdf` (architecture style, justification and data management for each application).
- `docs/software design/<application>/`: class diagrams, design patterns and flows, with a `README.md` per application:
  [api-gateway](docs/software%20design/api-gateway/README.md) ·
  [auth-service](docs/software%20design/auth-service/README.md) ·
  [marketplace-service](docs/software%20design/marketplace-service/README.md) ·
  [chat-service](docs/software%20design/chat-service/README.md) ·
  [web-frontend](docs/software%20design/web-frontend/README.md)

Diagram sources are the `.tex` files next to the images. Rebuild with `tectonic <name>.tex`, then `pdftoppm -png -r 200 -singlefile <name>.pdf <name>`.
