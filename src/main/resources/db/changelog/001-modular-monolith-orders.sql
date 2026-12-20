--liquibase formatted sql

--changeset kuznetsova:1
DROP TABLE IF EXISTS order_items CASCADE;
DROP TABLE IF EXISTS orders CASCADE;

CREATE TABLE orders (
                        id BIGSERIAL PRIMARY KEY,
                        user_id BIGINT NOT NULL,
                        user_email VARCHAR(255) NOT NULL,
                        total_price NUMERIC(19, 2) NOT NULL,
                        created_at TIMESTAMP
);

CREATE TABLE order_items (
                             id BIGSERIAL PRIMARY KEY,
                             order_id BIGINT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
                             product_id BIGINT NOT NULL,
                             product_title VARCHAR(255) NOT NULL,
                             quantity INTEGER NOT NULL,
                             price NUMERIC(19, 2) NOT NULL
);
