# Chat Service (A05): Software Design

**Stack:** Java + Spring Boot (Spring WebSocket) · **Storage:** `chat_db` (PostgreSQL) + Redis pub/sub (not stored) · **Modules:** M07 Chat Management, M08 Real-time Messaging

Buyers and sellers talk about a listing here: start a chat from a listing, exchange live messages, see "My Chats", and get a read-only chat once the item is sold or removed.

## Diagrams
| File | What it shows |
|---|---|
| `design_patterns.png` | **Start here.** The simple view of which design pattern each class belongs to |
| `class_diagram.png` | The detailed view: every class, field and method, grouped by package |
| `message_flow.png` | One live message, step by step, from a buyer on replica A to a seller on replica B |

![Design patterns](design_patterns.png)

> Diagram sources are the `.tex` files next to the images (`design_patterns` and `message_flow` need `pstyle.tex`). Rebuild with `tectonic <name>.tex`, then `pdftoppm -png -r 200 -singlefile <name>.pdf <name>`.

## How the design was reached (the same six questions)
| Question | What we found in chat | Pattern |
|---|---|---|
| What are the rules, and who guards them? | One chat per (listing, buyer); you can't chat on your own listing; only the two participants can read or write; no new messages unless the listing is ACTIVE; message length 1–2000 | **Rich Domain Model** (`Chat`) + **Value Object** (`MessageText`) |
| What might be swapped later? | How we ask the marketplace about a listing; how messages reach other replicas (Redis → Kafka/RabbitMQ); user names | **Ports & Adapters** |
| Where is there if/else on a type? | WebSocket frames: `SEND` today, `TYPING` / `READ` later | **Command + Handler Registry** |
| What repeats in every call? | Asking the marketplace for status on *every* message would be slow | **Decorator** (caching) |
| Who else cares when something happens? | A new message must reach the other person, who may be connected to a *different* replica | **Publish–Subscribe (Observer)** + **Registry** of open sockets |
| What comes in many combinations? | Nothing significant here | *Specification not needed* |

## Package structure
```
chat/          M07 · REST API, ChatService, Chat / Message / MessageText, repositories
messaging/     M08 · WebSocket endpoint, frame dispatch, session registry, event delivery
integration/   ports + adapters: ListingDirectory, UserDirectory, MessageBroker
common/        @CurrentUser, error handler, config
```
Both REST (`ChatController`) and WebSocket (`SendMessageHandler`) call **the same `ChatService.sendMessage()`**, so every rule is checked once, whichever way the message arrives.

## 1. Rich Domain Model + Value Object
- `Chat.start(listing, buyerId)` refuses your own listing and listings that aren't ACTIVE (**409**).
- `chat.post(senderId, text, listingStatus)` checks that the sender is a participant (**403**) and that the listing is still ACTIVE (**409**, "chat closed"), then creates the `Message`.
- `MessageText` is a small **immutable value object**. `MessageText.of(raw)` trims the text and enforces 1–2000 characters. A `Message` can only hold valid text, and the rule lives in one place.
- **"Read-only" is not stored.** It is *derived* from the listing's current status: open if ACTIVE, read-only otherwise. That's why a **relisted** item's chats reopen by themselves, with no extra code.

## 2. Ports & Adapters + Decorator
| Port | Adapter | Notes |
|---|---|---|
| `ListingDirectory` | `MarketplaceListingClient` → marketplace `GET /internal/listings?ids=` | Batch: one call for a whole "My Chats" page |
| ↳ wrapped by | `CachingListingDirectory` (**Decorator**, `@Primary`) | Remembers each listing for **15 s**, so sending 10 messages doesn't mean 10 marketplace calls |
| `UserDirectory` | `AuthServiceUserDirectory` → auth `/internal/users?ids=` | Same as in the marketplace service; falls back to "Campus user" |
| `MessageBroker` | `RedisMessageBroker` (channel `chat-events`) | Could become Kafka/RabbitMQ without touching `ChatService` |

**Decorator** means a class that implements the *same interface* and wraps another implementation to add behaviour (here: caching). `ChatService` doesn't know the cache exists.
*Trade-off:* a listing marked SOLD may still accept messages for up to 15 s. That's fine for v1, and the TTL is configurable.

## 3. Real-time: Command + Handler Registry
One WebSocket per browser tab: `/ws/chats`. All of a user's chats share it.
```json
client → server   { "type": "SEND", "chatId": "...", "clientMessageId": "c-17", "text": "Is it still available?" }
server → client   { "type": "MESSAGE", "chatId": "...", "message": { "id", "senderId", "text", "createdAt" }, "clientMessageId": "c-17" }
server → client   { "type": "ERROR", "code": "CHAT_CLOSED", "clientMessageId": "c-17" }
```
`FrameDispatcher` looks up the `FrameHandler` for the frame's `type`; v1 has only `SendMessageHandler`. Adding "is typing…" later means **one new `TypingHandler` class**, with no new `if/else`.
`clientMessageId` lets the sender's page turn its grey "sending…" bubble into "sent" when its own message comes back.

Authentication: the gateway checks the JWT on the WebSocket handshake (the cookie is sent automatically) and adds `X-User-Id`. `UserHandshakeInterceptor` stores it on the socket session, and every frame after that is from that user.

## 4. Publish–Subscribe across replicas
With 2+ replicas on Kubernetes, the buyer may be connected to replica A and the seller to replica B. Replica A cannot reach B's sockets directly, so:

![Message flow](message_flow.png)

1. Replica A checks the rules and **saves the message in PostgreSQL first**.
2. After the commit, it **publishes** a `ChatEvent` to Redis.
3. **Every** replica is subscribed. Each one's `ChatEventDeliverer` (the observer) looks in its own `SessionRegistry` for sockets of the buyer or seller, and pushes the `MESSAGE` frame to those it holds.

- **The database is the source of truth.** Redis pub/sub stores nothing, so if a replica misses an event, the browser reloads history when it reconnects and nothing is lost.
- **Offline users** simply see new messages the next time they open the chat or "My Chats".

## API
| Method & path | Purpose |
|---|---|
| `POST /api/chats` `{listingId}` | Open a chat with the owner, or get the existing one (idempotent) |
| `GET /api/chats?page` | My chats: listing title, thumbnail, status, other person, last message; newest first |
| `GET /api/chats/{chatId}` | Chat header: listing summary, other person, `canSend` (false → show banner) |
| `GET /api/chats/{chatId}/messages?before&limit` | History, newest first, keyset paging (`before` = timestamp of the oldest loaded message) |
| `POST /api/chats/{chatId}/messages` | Send without a WebSocket (fallback, handy for tests) |
| `WS /ws/chats` | Live messages (frames above) |

Errors: chat not found **404** · not a participant **403** · own listing / chat closed **409** · invalid text **400** · marketplace unreachable **503**.

## Data (`chat_db`)
- `chats(id UUID PK, listing_id UUID, buyer_id UUID, seller_id UUID, created_at, last_message_at, last_message_preview)`
  - `UNIQUE(listing_id, buyer_id)`: one chat per buyer per listing; reopening returns the same chat.
  - `CHECK(buyer_id <> seller_id)`: no chatting with yourself.
  - Indexes `(buyer_id, last_message_at DESC)` and `(seller_id, last_message_at DESC)` for "My Chats".
- `messages(id UUID PK, chat_id FK, sender_id UUID, body VARCHAR(2000), created_at)`, index `(chat_id, created_at DESC)` for history.
- `listing_id`, `buyer_id` and `seller_id` are UUIDs from other services (no cross-service foreign keys). Titles, thumbnails and names are fetched in batches when a page is built.
- Redis holds nothing permanent; it only relays live events between replicas.

## What changed in other services because of this design
- **Marketplace:** the internal endpoint is now a batch call, `GET /internal/listings?ids=` (one call per "My Chats" page instead of one per chat). Its docs are updated.
