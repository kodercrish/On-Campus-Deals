-- One database and one user per service (database per service).
-- The names and passwords match the defaults in each service's application.yml.

CREATE USER auth_db WITH PASSWORD 'auth_db';
CREATE DATABASE auth_db OWNER auth_db;

CREATE USER marketplace_db WITH PASSWORD 'marketplace_db';
CREATE DATABASE marketplace_db OWNER marketplace_db;

CREATE USER chat_db WITH PASSWORD 'chat_db';
CREATE DATABASE chat_db OWNER chat_db;
