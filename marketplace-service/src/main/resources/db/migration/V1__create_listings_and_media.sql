-- marketplace_db, v1 schema (see docs/software design/marketplace-service/README.md)
-- owner_id is a user id from auth-service: no foreign key across services.

CREATE TABLE listings (
    id           UUID          PRIMARY KEY,
    owner_id     UUID          NOT NULL,
    title        VARCHAR(120)  NOT NULL,
    description  VARCHAR(4000) NOT NULL,
    price        NUMERIC(10,2) NOT NULL CHECK (price >= 0),
    category     VARCHAR(20)   NOT NULL CHECK (category IN
                   ('BOOKS','ELECTRONICS','FURNITURE','CYCLES','CLOTHING','SPORTS','STATIONERY','OTHER')),
    condition    VARCHAR(20)   NOT NULL CHECK (condition IN ('NEW','LIKE_NEW','USED')),
    status       VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','SOLD','REMOVED')),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_listings_status_created ON listings (status, created_at DESC);  -- browse
CREATE INDEX idx_listings_owner          ON listings (owner_id);                 -- my listings

-- Photos / video. Files live in MinIO (bucket listing-media, key listings/{listingId}/{mediaId}).
-- PENDING = upload permit issued, READY = upload confirmed. position 0 = thumbnail.
CREATE TABLE listing_media (
    id            UUID          PRIMARY KEY,
    listing_id    UUID          NOT NULL REFERENCES listings (id),
    type          VARCHAR(10)   NOT NULL CHECK (type IN ('IMAGE','VIDEO')),
    object_key    VARCHAR(300)  NOT NULL UNIQUE,
    content_type  VARCHAR(100)  NOT NULL,
    size_bytes    BIGINT,
    status        VARCHAR(10)   NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','READY')),
    position      INT           NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_listing_media_listing ON listing_media (listing_id, position);
CREATE INDEX idx_listing_media_pending ON listing_media (status, created_at);    -- hourly purge job
