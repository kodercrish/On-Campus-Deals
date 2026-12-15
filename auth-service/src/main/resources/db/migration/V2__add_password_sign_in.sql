-- Email and password sign-in. Accounts made through another provider (dev, microsoft) have no password.
ALTER TABLE users ADD COLUMN password_hash VARCHAR(100);
