-- chat_db, v1 schema (see docs/software design/chat-service/README.md)
-- listing_id, buyer_id, seller_id come from other services: no cross-service foreign keys.

CREATE TABLE chats (
    id                    UUID          PRIMARY KEY,
    listing_id            UUID          NOT NULL,
    buyer_id              UUID          NOT NULL,
    seller_id             UUID          NOT NULL,
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    last_message_at       TIMESTAMPTZ,
    last_message_preview  VARCHAR(200),
    CONSTRAINT uq_chat_listing_buyer UNIQUE (listing_id, buyer_id),   -- one chat per buyer per listing
    CONSTRAINT ck_chat_not_self      CHECK (buyer_id <> seller_id)
);

CREATE INDEX idx_chats_buyer_recent  ON chats (buyer_id,  last_message_at DESC);  -- "My Chats"
CREATE INDEX idx_chats_seller_recent ON chats (seller_id, last_message_at DESC);

CREATE TABLE messages (
    id          UUID           PRIMARY KEY,
    chat_id     UUID           NOT NULL REFERENCES chats (id),
    sender_id   UUID           NOT NULL,
    body        VARCHAR(2000)  NOT NULL CHECK (char_length(body) >= 1),
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_messages_chat_created ON messages (chat_id, created_at DESC);  -- history, keyset paging
