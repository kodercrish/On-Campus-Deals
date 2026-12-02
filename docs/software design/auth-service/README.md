# Auth Service (A03): Software Design

**Stack:** Java + Spring Boot · **DB:** `auth_db` (PostgreSQL) · **Modules:** M01 Authentication, M02 User Management

**Diagrams:** `design_patterns.png` is the simple view of which pattern each class belongs to; `class_diagram.png` is the detailed view.

![Design patterns](design_patterns.png)

![Auth service class diagram](class_diagram.png)

> The diagram sources are the `.tex` files (TikZ; `design_patterns.tex` needs `pstyle.tex` next to it). Rebuild with `tectonic <name>.tex`, then `pdftoppm -png -r 200 -singlefile <name>.pdf <name>`.

## What the service does
- It signs students in with their **institute Microsoft account**. There is no local password login.
- It creates the user on first sign-in and keeps name and email in sync on later sign-ins.
- It issues **our own JWT** (RS256, ~24 h) in an HttpOnly cookie. Other services never see Microsoft tokens.
- It publishes the public key so the API gateway can verify JWTs on its own.

**v1 has no refresh token.** When the JWT expires, the user signs in with Microsoft again. Their Microsoft session is usually still active, so this is close to one click. Logout clears the cookie. JWTs are stateless and can't be revoked, so a copied token stays valid until it expires.

## Packages
| Package | Responsibility |
|---|---|
| `controller` | HTTP only: read the request, call a service, set cookies, redirect. No business logic. |
| `service` | The sign-in flow (`AuthService`) and user rules (`UserService`). |
| `provider` | **The plug-in point.** All Microsoft-specific code lives here. |
| `security` | Signing JWTs (`JwtUtil`) and building, signing and reading cookies (`CookieUtil`). |
| `repository` / `entity` | JPA access to the `users` and `auth_identities` tables. |
| `dto` | Immutable records passed between layers. Entities are never returned from the API. |
| `config` | `AuthProperties`, bound from environment variables (Kubernetes ConfigMap/Secret). |
| `exception` | `AuthException`, plus a handler that redirects to the login page with an error code. |

## Design patterns used
| Pattern | Where | Why |
|---|---|---|
| Plug-in / Adapter (Microkernel) | `AuthProvider` + `MicrosoftAuthProvider` | Adding a login provider is one new class; the core never changes |
| Simple Factory | `AuthProviderFactory` | Picks the provider named in config and fails fast if it is unknown |
| Facade | `AuthService` | The controller sees one simple API (`startLogin`, `completeLogin`) hiding provider, user and JWT steps |
| Provider-neutral DTO | `VerifiedIdentity` | Every provider returns the same shape, so `UserService` never knows which provider was used |
| Repository | `UserRepository`, `AuthIdentityRepository` | Database access behind interfaces (Spring Data JPA) |

## The adapter (how a provider plugs in)
- `AuthProvider` is the contract every provider implements: `name()`, `buttonLabel()`, `buildAuthorizationUrl()` and `handleCallback()`. The last one returns a provider-neutral `VerifiedIdentity`.
- `AuthProviderFactory` receives every `AuthProvider` bean and returns the one named by `AUTH_PROVIDER`. An unknown name stops the app at startup.
- `AuthService` depends only on the interface. Adding Google later means writing a `GoogleAuthProvider` and changing `AUTH_PROVIDER`. No other class changes.
- `MicrosoftAuthProvider` exchanges the code for an ID token and validates it: signature against Microsoft's keys, plus `iss`, `aud`, `exp`, `nonce`, and that `tid` equals our institute tenant. It then maps `oid`, `email` and `name` into a `VerifiedIdentity`.

## Sign-in flow
1. **`GET /api/auth/login`** → `AuthService.startLogin()` generates a random `state`, a `nonce` and a PKCE `codeVerifier`, then asks the provider for the Microsoft URL. The controller stores these values in a short-lived **signed login-state cookie** and redirects the browser to Microsoft.
2. The student signs in at Microsoft. Microsoft redirects back to **`GET /api/auth/callback?code&state`**.
3. The controller reads the login-state cookie → `AuthService.completeLogin()`:
   - checks that the returned `state` matches the saved one,
   - calls `provider.handleCallback()` to get a `VerifiedIdentity`,
   - calls `UserService.provisionOrSync()`, which finds the identity by `(provider, oid)` and syncs the name and email, or else creates the `User` and `AuthIdentity`,
   - calls `JwtUtil.issueToken(user)`, which creates a JWT with `sub = userId` and `role = student`.
4. The controller sets the **session cookie** (the JWT), clears the login-state cookie, and redirects to `APP_URL`.

From then on, the browser sends the cookie with every request, including the chat WebSocket handshake. The gateway verifies it using `/.well-known/jwks.json` and forwards `X-User-Id`, so `/me` just reads that header.

## Endpoints
| Method & path | Exposed via gateway | Purpose |
|---|---|---|
| `GET /api/auth/config` | yes | Provider name and button label for the login page |
| `GET /api/auth/login` | yes | Start sign-in (redirect to Microsoft) |
| `GET /api/auth/callback` | yes | Finish sign-in, set session cookie |
| `POST /api/auth/logout` | yes | Clear session cookie |
| `GET /api/auth/me` | yes (JWT required) | Current user's profile |
| `GET /.well-known/jwks.json` | gateway only | Public key for JWT verification |
| `GET /internal/users?ids=` | no (cluster-internal) | Batch name lookup for Marketplace and Chat |

## Cookies
| Cookie | Content | Lifetime | Flags |
|---|---|---|---|
| session | our JWT | `JWT_TTL` (24 h) | HttpOnly, Secure, SameSite=Lax, Path=/ |
| login-state | state, nonce, PKCE verifier (HMAC-signed) | ~10 min, deleted after callback | HttpOnly, Secure, SameSite=Lax, Path=/api/auth |

## Data (`auth_db`)
- `users(user_id UUID PK, name, email UNIQUE, role, created_at, last_login_at)`
- `auth_identities(id PK, provider, external_id, user_id FK → users, created_at, UNIQUE(provider, external_id))`

The rest of the platform only ever uses `user_id`. The Microsoft `oid` stays in `auth_identities`.
