# API Gateway (A02): Software Design

**Stack:** Java + Spring Cloud Gateway (reactive, Spring WebFlux) · **DB:** none (stateless) · **Modules:** M03 Authorization (JWT verification part)

The gateway is the **single entry point** of OnCampus Deals. The browser only ever talks to the gateway. The gateway checks who the caller is, then forwards the request to the right service. It holds **no business logic and no database**, so any number of replicas can run behind the Kubernetes Service.

![Request pipeline](request_pipeline.png)

## What it does, step by step
Every request passes through the same ordered chain of filters:

| # | Filter | Why it exists |
|---|---|---|
| 1 | `RequestIdFilter` | Gives every request an `X-Request-Id` and passes it to the services. In ELK you can then search one id and see the request's whole path through gateway → service. |
| 2 | `AccessLogFilter` | Writes one JSON log line per request (method, path, status, time taken, userId). This is the gateway's input to ELK. |
| 3 | `HeaderSanitizerFilter` | **Security.** Services trust `X-User-Id`, so the gateway deletes any copy the client sent. Otherwise anyone could send `X-User-Id: <someone else>` and act as that user. |
| 4 | `JwtAuthenticationFilter` | Public path (login page, `/api/auth/login`, …)? Let it through. Otherwise it reads the JWT from the session cookie and verifies the signature and expiry with auth-service's public key. If the token is valid, it adds `X-User-Id` and `X-User-Role`. If it's missing or invalid, it answers **401**. |
| 5 | Routing (`RouteConfig`) | Matches the path prefix and forwards to the right service. |

Errors from any step (401, no route 404, service down 503, timeout 504) go to `GatewayErrorHandler`. It always answers with the same JSON shape (`ErrorResponse`), so the frontend has only one error format to handle.

## Routes
| Path | Service | Notes |
|---|---|---|
| `/api/auth/**` | auth-service | `config`, `login`, `callback`, `logout` are public; `me` needs a JWT |
| `/api/listings/**` | marketplace-service | Listings, browse/search and media (`/api/listings/{id}/media`) |
| `/api/chats/**` | chat-service | REST: list chats, history |
| `/ws/chats/**` | chat-service | WebSocket. The JWT is checked once on the handshake (the cookie is sent automatically). |
| `/**` (everything else) | web-frontend | Static React app, public |
| `/internal/**`, `/.well-known/**` | **not routed** | Service-to-service only; unreachable from the internet |

Because the frontend and the API are served from the **same origin** (the gateway), no CORS setup is needed and the `SameSite=Lax` cookie just works.

## Diagrams
- **`design_patterns.png`** is the simple view: which pattern each class belongs to. Start here.
- **`class_diagram.png`** is the detailed view with every field and method.

![Design patterns](design_patterns.png)

![Class diagram](class_diagram.png)

## Design practices used (and why they keep it modular)
1. **Pipes & Filters / Chain of Responsibility:** each concern (tracing, logging, sanitising, auth) is one small filter with one job, and `getOrder()` sets the position. *Future:* rate limiting (Redis), CORS for a mobile app, or request-size limits are each **a new filter class**. Existing filters stay untouched.
2. **Strategy pattern, for where the token comes from:** `TokenResolver` has the v1 implementation `CookieTokenResolver`. A future mobile app sending `Authorization: Bearer` just needs `BearerTokenResolver` registered, and the JWT filter tries each resolver in turn.
3. **Strategy pattern, for how the token is checked:** `TokenVerifier` has the v1 implementation `JwksTokenVerifier`. If token checking changes (another algorithm, or asking auth-service directly), only this class is replaced.
4. **Open/Closed + Dependency Inversion:** `JwtAuthenticationFilter` depends only on the interfaces above and `RouteSecurityPolicy`, never on concrete classes. New behaviour comes from adding classes, not editing old ones. This is the same idea as the `AuthProvider` adapter in auth-service.
5. **Externalized configuration (12-factor):** service URLs, public paths, the JWKS URL, the cookie name and timeouts all live in `GatewayProperties`, filled from env vars or a Kubernetes ConfigMap. Moving a service or adding a public path is a **config change, not a code change**.
6. **Secure by default (fail-closed):** everything under `/api` and `/ws` needs a JWT **unless** it is explicitly listed as public. Forgetting to list a new endpoint makes it *protected*, not exposed.
7. **Gateway Offloading:** cross-cutting work (verifying the JWT, request ids, access logs, error format) is done **once** here, instead of being copied into every service.
8. **Correlation ID:** the request id from step 1 travels through every service's logs, which is what makes ELK useful when debugging microservices.

## Trust model (what the services can assume)
- Requests reaching a service came through the gateway, so `X-User-Id` is genuine. Services are not exposed outside the cluster, and a Kubernetes NetworkPolicy can enforce this later.
- The gateway proves **who** the user is (authentication). Each service still decides **what** that user may do, e.g. "only the owner can edit this listing" (authorization, M03).
- The gateway never calls auth-service per request. It downloads the public key once from `/.well-known/jwks.json`, caches it, and verifies tokens locally.
