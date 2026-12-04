# Marketplace Service (A04): Software Design

**Stack:** Java + Spring Boot · **Storage:** `marketplace_db` (PostgreSQL) + MinIO (images/videos) · **Modules:** M04 Listing Management, M05 Media Management, M06 Browse & Search

The service owns everything about the things students sell: creating and managing listings, their photos and video, and browsing/searching them.

## Diagrams
| File | What it shows |
|---|---|
| `design_patterns.png` | **Start here.** The simple view of which design pattern each class belongs to |
| `class_diagram.png` | The detailed view: every class, field and method, grouped by package |
| `listing_status.png` | The listing lifecycle (ACTIVE → SOLD → REMOVED, with relist) |
| `upload_flow.png` | How a photo or video gets uploaded, step by step |

![Design patterns](design_patterns.png)

> Diagram sources are the `.tex` files next to the images (`design_patterns`, `listing_status` and `upload_flow` need `pstyle.tex`). Rebuild with `tectonic <name>.tex`, then `pdftoppm -png -r 200 -singlefile <name>.pdf <name>`.

## How the design was reached
We did not start from patterns. We asked six questions about the requirements and let the answers pick the patterns:

| Question | What we found | Pattern |
|---|---|---|
| What are the rules, and who guards them? | Owner-only actions and status rules were about to be copy-pasted into every endpoint | **Rich Domain Model + State Machine** |
| What might be swapped later? | MinIO (→ S3/Azure), simple search (→ ranked search), the auth-service call | **Ports & Adapters** |
| Where is there if/else on a type? | Image vs video upload rules | **Strategy + Registry** |
| What repeats in every endpoint? | Reading the user id, turning errors into HTTP codes | **Cross-cutting components** |
| What comes in many combinations? | Optional search filters | **Specification** |
| Who else cares when something happens? | Media cleanup on remove, but we keep media (soft delete) | *Domain events: not needed in v1* |

Rule we follow: **a pattern only goes in if we can name the rule or change it protects against.**

## Package structure: by feature, not by layer
```
listing/   M04 · write side: create, edit, mark sold, relist, remove
media/     M05 · upload permits, confirm, delete, view URLs
browse/    M06 · read side: search, details, my listings, internal summary for chat
common/    @CurrentUser, error handler, config
```
Each package has its own controller/service/repository. Packages talk only through public service methods: `media` calls `ListingService.requireEditable()`, and `browse` reads listings and asks `MediaService` for URLs. If media ever needs to become its own microservice, we lift out one folder.

Splitting **write side** (`listing`) from **read side** (`browse`) is light *Command–Query Separation*. Commands enforce rules on one listing; queries combine listings, thumbnails and owner names for pages. It also avoids a `listing ↔ media` circular dependency.

## 1. Rich Domain Model + State Machine (`listing/`)
`Listing` is not a bag of getters/setters. It **protects its own rules**:
```java
listing.markSold(userId);   // checks owner, checks ACTIVE → SOLD is allowed, then changes status
```
There is no `setStatus()`, so no code anywhere can put a listing into an invalid state. `ListingService` stays thin: *load → call the domain method → save*.

![Listing status](listing_status.png)

| From → To | Method | Allowed? |
|---|---|---|
| ACTIVE → SOLD | `markSold` | ✅ |
| SOLD → ACTIVE | `relist` | ✅ (deal fell through) |
| ACTIVE / SOLD → REMOVED | `remove` | ✅ soft delete |
| REMOVED → anything | | ❌ final |
| edit while SOLD / REMOVED | `edit` | ❌ (relist first) |

The table lives in one place: `ListingStatus.canMoveTo()`. Errors: not owner → **403**, bad transition → **409**.

## 2. Ports & Adapters (storage, search, users)
The business code talks to **interfaces we own**. One adapter class wraps each external technology:

| Port (interface) | v1 adapter | Later |
|---|---|---|
| `MediaStorage` | `MinioMediaStorage` (only class importing the MinIO SDK) | S3 / Azure Blob adapter |
| `ListingSearch` | `JpaListingSearch`: keyword match (ILIKE) + filters | `FullTextListingSearch`: PostgreSQL full-text with **relevance ranking**; no new infrastructure |
| `UserDirectory` | `AuthServiceUserDirectory`: one batch call to auth `/internal/users?ids=` per page | e.g. a cached version |

Bonus: unit tests can use fake adapters, so they don't need MinIO or the auth service running.

## 3. Strategy + Registry (media rules)
| Policy | Max size | Max per listing | Types |
|---|---|---|---|
| `ImagePolicy` | 5 MB | 5 | jpeg, png, webp |
| `VideoPolicy` | 50 MB | 1 | mp4, webm |

`MediaPolicyRegistry` picks the policy by `MediaType`, the same idea as `AuthProviderFactory` in auth-service. A new media type means one new policy class.

## 4. Specification (search filters)
Each optional filter is one small method in `ListingSpecifications`. Filters that are not given are skipped:
```java
isActive().and(notOwnedBy(viewer)).and(keyword(q)).and(inCategory(c)).and(priceBetween(min, max))
```
Adding a filter = adding one method. Supported by Spring Data JPA (`JpaSpecificationExecutor`).

## 5. Media upload: browser → MinIO directly
![Upload flow](upload_flow.png)

1. **Permit:** the browser asks to upload. The service checks owner + ACTIVE + policy, saves a `PENDING` row and returns a **pre-signed URL**. This is a 10-minute, size-limited upload permit for one file.
2. **Upload:** the browser sends the file **straight to MinIO**. Big videos never pass through our Java service.
3. **Confirm:** the service asks MinIO for the real size/type. If it is OK the row becomes `READY`; otherwise the file and row are deleted.
4. **Clean-up:** an hourly job deletes `PENDING` rows older than 1 hour (abandoned uploads).

Viewing works the same way in reverse: short-lived **download** URLs, and the browser loads media from MinIO.

## API
| Method & path | Who | Purpose |
|---|---|---|
| `POST /api/listings` | any student | Create listing |
| `PUT /api/listings/{id}` | owner, ACTIVE | Edit |
| `POST /api/listings/{id}/sold` | owner | Mark sold |
| `POST /api/listings/{id}/relist` | owner | Back to ACTIVE |
| `DELETE /api/listings/{id}` | owner | Remove (soft delete) |
| `GET /api/listings?q&category&condition&minPrice&maxPrice&sort&page` | any | Browse / search ACTIVE listings of others |
| `GET /api/listings/{id}` | any | Details (ACTIVE or SOLD; REMOVED → 404) |
| `GET /api/listings/mine` | owner | My listings (ACTIVE + SOLD) |
| `POST /api/listings/{id}/media` | owner, ACTIVE | Request upload permit |
| `POST /api/listings/{id}/media/{mediaId}/confirm` | owner | Confirm upload |
| `DELETE /api/listings/{id}/media/{mediaId}` | owner, ACTIVE | Delete one photo/video (real delete) |
| `GET /internal/listings?ids=` | chat-service only | Batch: owner, title, status, thumbnail per listing (also for REMOVED) |

The user is always taken from `X-User-Id` (set by the gateway) through `@CurrentUser`; it is never read from the request body.

## Data (`marketplace_db`)
- `listings(id UUID PK, owner_id UUID, title, description, price NUMERIC CHECK ≥ 0, category, condition, status, created_at, updated_at)`. Indexes: `(status, created_at)` for browse, `(owner_id)` for my listings.
- `listing_media(id UUID PK, listing_id FK, type, object_key, content_type, size_bytes, status, position, created_at)`. `position = 0` is the thumbnail.
- MinIO bucket `listing-media`, object key `listings/{listingId}/{mediaId}`.
- `owner_id` is only a UUID from auth-service (no foreign key across services). Owner names are fetched in batch when a page is built.
- Removed listings keep their rows and files (soft delete). Only deleting a single photo while editing removes a file.
