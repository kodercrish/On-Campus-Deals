-- Unread messages: each side remembers up to when it has read the chat.
ALTER TABLE chats ADD COLUMN buyer_last_read_at  TIMESTAMPTZ;
ALTER TABLE chats ADD COLUMN seller_last_read_at TIMESTAMPTZ;
