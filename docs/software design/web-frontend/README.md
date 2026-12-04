# Web Frontend (A01): Software Design

**Stack:** React + TypeScript + Vite · React Router · TanStack Query (React Query) · Vitest + React Testing Library · served by **Nginx** in a container, reached through the gateway at `/**`.

The frontend is the only thing a student sees. It signs in through Microsoft, browses and searches listings, creates and manages their own listings with photos and a video, and chats live with sellers or buyers.

## Diagrams
| File | What it shows |
|---|---|
| `design_patterns.png` | **Start here.** The simple view of which design pattern each part belongs to |
| `class_diagram.png` | The detailed view: every module, hook, page and component, grouped by feature folder |
| `screen_flow.png` | Every screen, its URL, the API it calls, and how the user moves between screens |

![Design patterns](design_patterns.png)

> Diagram sources are the `.tex` files next to the images (`design_patterns` and `screen_flow` need `pstyle.tex`). Rebuild with `tectonic <name>.tex`, then `pdftoppm -png -r 200 -singlefile <name>.pdf <name>`.

## How the design was reached (the same six questions, frontend edition)
| Question | What we found in the frontend | Pattern |
|---|---|---|
| Where does each kind of code live? | Without a rule, `fetch()` calls end up scattered inside buttons and pages | **Layered**: page → hook → api module → `httpClient` (**Facade**) |
| What state must survive a refresh or a shared link? | Search text, filters and page number | **URL as state** (`useSearchCriteria`) |
| What do many screens need to know? | Who is signed in | **Provider (React Context)** + **Guard** (`ProtectedRoute`) |
| Where is there if/else on a type? | Image vs video rules before upload; WebSocket frame types | **Strategy** (`MediaRule`) · **Handler Registry** (`frameHandlers`) |
| Who else cares when something happens? | A new chat message must update the open chat *and* "My Chats" | **Observer** (`ChatSocket.subscribe`) + one **Singleton** socket per tab |
| What makes the app feel slow? | Waiting for the server before showing your own message | **Optimistic UI** (`useSendMessage`) |

Rule we follow (same as the backend): **a pattern only goes in if we can name the rule or change it protects against.**

## Folder structure: by feature
```
src/
  app/        main.tsx, App (providers), router.tsx, AppShell + NavBar
  lib/        httpClient, ApiError, queryClient
  features/
    auth/      authApi, AuthProvider/useAuth, ProtectedRoute, LoginPage          F01–F03
    browse/    browseApi, useSearchCriteria, useListingSearch, BrowsePage,
               ListingDetailsPage, ListingCard/Grid, SearchBar, FilterPanel      F10–F12
    listings/  listingsApi, useListingMutations, ListingForm, ListingActions,
               Create / Edit / MyListings pages                                  F04, F06–F09
    media/     mediaApi, uploadToStorage, useMediaUpload, mediaRules,
               MediaUploader, MediaGallery                                       F05
    chat/      chatsApi, ChatSocket(+Provider), frameHandlers, chat hooks,
               MyChatsPage, ChatPage, MessageList, MessageComposer               F13–F16
  shared/     components (Button, Spinner, ErrorBoundary, ...), constants, types
```
The folders mirror the backend modules (M01–M08), so a feature change usually touches one backend package and one frontend folder.

**Dependency rule:** pages → hooks → api modules → `lib/httpClient`. Pages and components never call `fetch()` themselves. A feature uses another feature only through its api or hooks (for example `ListingDetailsPage` calls `chatsApi.open()`).

## 1. Layered + Facade (`lib/httpClient`)
Every API call in the app goes through one small module:
```ts
const page = await http.get<Page<ListingCard>>(`/api/listings?${params}`);
```
`httpClient` hides the details in one place:
- **Same origin, relative paths.** The gateway serves both the app and the API, so there is no CORS and no API URL to configure.
- **The cookie is sent automatically** (`credentials: "same-origin"`). JavaScript never sees or stores the JWT. It is `HttpOnly`, which is safer against XSS.
- **Errors become one type.** Every non-2xx answer is the gateway/service `ErrorResponse` JSON, which turns into an `ApiError {status, code, message, requestId}`. The `requestId` can be shown to the user and found in ELK.
- **401 anywhere → `/login`.** The session cookie expires after about 24 h (no refresh token in v1). The user simply signs in again.

*Why a hook layer between page and api?* Hooks wrap the api calls in **React Query**, which gives caching, loading/error states, retries and "refresh after a change" for free. Pages stay about layout.

## 2. URL as state (`useSearchCriteria`)
`/?q=cycle&category=SPORTS&page=2`: search text, filters and page number are read from and written to the URL.
- Refresh, the Back button and sharing a link all keep the search.
- React Query caches results **per criteria**, so going back to page 1 shows instantly.

## 3. Provider + Guard (sign-in)
- `AuthProvider` calls `GET /api/auth/me` **once** when the app starts. It answers `loading`, `in` (with the user) or `out`.
- `ProtectedRoute` wraps every page except `/login`. It shows a spinner while loading, redirects to `/login` when out, and otherwise renders the page.
- `LoginPage` is **provider-neutral**. It asks `GET /api/auth/config` for the button label ("Sign in with Microsoft") and links to `/api/auth/login`. That is a full-page redirect, not a fetch, because the browser has to visit Microsoft. If auth-service ever adds another provider (the `AuthProvider` adapter on the backend), the page does not change.
- **Logout:** `POST /api/auth/logout` clears the cookie. Then the React Query cache is cleared (so the next user can't see old data) and the app goes to `/login`.

> Note: the frontend's `AuthProvider` (a React context) and the backend's `AuthProvider` (the Microsoft adapter interface) share a name but are unrelated.

## 4. Strategy (media rules before upload)
`useMediaUpload(listingId).upload(file)` has four steps (see `../marketplace-service/upload_flow.png`):
1. **Check rules in the browser.** `mediaRules` holds an `ImageRule` (jpeg/png/webp, ≤ 5 MB, max 5) and a `VideoRule` (mp4/webm, ≤ 50 MB, max 1, about 1 minute; the duration is read from a hidden `<video>` element). The rule whose `accepts(file)` is true validates the file.
2. **Get a permit:** `POST /api/listings/{id}/media` returns a pre-signed upload ticket.
3. **Upload straight to MinIO:** `uploadToStorage` uses `XMLHttpRequest`, not `fetch`, **because only XHR reports upload progress** for the progress bar.
4. **Confirm:** `POST /api/listings/{id}/media/{mediaId}/confirm`.

The rules **mirror** the server's `ImagePolicy`/`VideoPolicy`. The browser check is only for a fast, friendly message. **The server check is the real one**, because anyone can bypass browser code.

## 5. Real-time chat: Singleton + Observer + Handler Registry + Optimistic UI
- **One `ChatSocket` per tab** (Singleton, created by `ChatSocketProvider` after sign-in) connects to `wss://<same host>/ws/chats`. The cookie authenticates it through the gateway. All chats share this one socket.
- **Observer:** hooks call `chatSocket.subscribe(listener)` and get an unsubscribe function back for clean-up when the page closes.
- **Handler Registry:** `frameHandlers` maps a frame `type` to a function. This mirrors the backend's `FrameDispatcher`.
  - `MESSAGE`: write into the React Query cache with `setQueryData`, for both the open chat's messages and the "My Chats" list (new preview, moved to the top). Every screen showing that data re-renders by itself.
  - `ERROR`: mark the matching "sending…" bubble as failed (for example `CHAT_CLOSED`) and show the banner.
  - Adding "typing…" later means one new handler, with no new if/else.
- **Optimistic UI:** `useSendMessage` shows your message at once as a grey "sending…" bubble with a fresh `clientMessageId`. When the server echoes a `MESSAGE` with the same id, the bubble becomes "sent".
- **Reconnect:** exponential backoff (1 s, 2 s, 4 s, … max 30 s). After reconnecting, the open chat's history is re-fetched, because the database is the source of truth and nothing is lost if frames were missed.
- **History:** `useChatMessages` uses `useInfiniteQuery` with `?before=` (keyset paging) to load older messages when scrolling up.

## 6. Container / Presentational
`ListingDetailsPage` (container) fetches data and decides what the user may do. `ListingView`, `ListingCard` and `StatusBadge` (presentational) only take props and render.

`ListingActions` decides which buttons to show from one function, `allowedActions(status)`:

| Status | Owner sees |
|---|---|
| ACTIVE | Edit · Mark sold · Remove |
| SOLD | Relist · Remove |

This mirrors the backend's `ListingStatus.canMoveTo()`, but again **only to hide buttons**. A forced request still gets **409** from the server.

## Screens and routes
![Screen flow](screen_flow.png)

| Route | Page | API used |
|---|---|---|
| `/login` | LoginPage (public) | `GET /api/auth/config`, link to `/api/auth/login` |
| `/` | BrowsePage | `GET /api/listings?q&category&condition&minPrice&maxPrice&sort&page` |
| `/listings/:id` | ListingDetailsPage | `GET /api/listings/{id}`, `POST /api/chats` |
| `/sell` | CreateListingPage | `POST /api/listings`, then media steps |
| `/listings/:id/edit` | EditListingPage | `PUT /api/listings/{id}`, media add/delete |
| `/my-listings` | MyListingsPage | `GET /api/listings/mine`, sold / relist / remove |
| `/chats` | MyChatsPage | `GET /api/chats?page` |
| `/chats/:chatId` | ChatPage | `GET /api/chats/{id}`, `.../messages?before`, `WS /ws/chats` |

Categories and conditions are a **fixed list** in `shared/constants`, mirroring the backend enums. There is no `/api/categories` endpoint in v1. If the list changes, both sides change together.

## Errors and loading
- Each page sits inside an `ErrorBoundary`, so a crash in one page doesn't blank the whole app.
- `ApiError` codes map to friendly messages: **404** → "This listing is no longer available", **409** → the server's message (for example "Listing is sold"), **503** → "Service busy, try again".
- Every list has explicit loading, empty and error states (`Spinner`, `EmptyState`, `ErrorMessage`).

## Build and deploy
- Multi-stage `Dockerfile`: **Node** stage runs `npm ci && npm run build`, then an **Nginx** stage serves `dist/`.
- Nginx has an **SPA fallback** (`try_files $uri /index.html`), so a refresh on `/chats/123` still loads the app.
- Hashed assets (`/assets/*`) are cached long-term, and `index.html` is never cached, so a new deploy is picked up at once.
- No API URL is baked into the build. The same image works in every environment because all calls are relative.
- Jenkins stage (when `frontend/**` changes): lint → type-check → Vitest → build image → push.

## Testing
- **Unit:** `mediaRules`, `allowedActions`, `frameHandlers`, `useSearchCriteria` (pure functions, easy to test).
- **Component:** pages with React Testing Library, with `httpClient` mocked (for example with MSW).
- The backend stays the authority on rules. The frontend tests check that the UI *reflects* the rules, not that it enforces them.
