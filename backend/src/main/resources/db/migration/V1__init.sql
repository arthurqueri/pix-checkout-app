CREATE TABLE charges (
    id            UUID PRIMARY KEY,
    txid          VARCHAR(35)  NOT NULL UNIQUE,
    pix_key       VARCHAR(77)  NOT NULL,
    receiver_name VARCHAR(25)  NOT NULL,
    receiver_city VARCHAR(15)  NOT NULL,
    description   VARCHAR(72),
    amount_cents  BIGINT       NOT NULL CHECK (amount_cents > 0),
    payload       TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    end_to_end_id VARCHAR(32),
    created_at    TIMESTAMP WITH TIME ZONE  NOT NULL,
    paid_at       TIMESTAMP WITH TIME ZONE
);
