-- Relational schema that replaces the single DynamoDB table of the Python version.
-- There, every item of a user lived under PK = USER#<id> with SK prefixes (EMAIL#, SESSION#,
-- TRANSACTION#, GOAL#, PAYMENT#...) plus index items for email, username and recovery lookups.
-- Here each item type is a table, and those lookups are UNIQUE constraints and indexes.

CREATE TABLE users (
    id          UUID                     PRIMARY KEY,
    name        VARCHAR(100)             NOT NULL,
    last_name   VARCHAR(100)             NOT NULL,
    username    VARCHAR(32)              NOT NULL,
    password    VARCHAR(255)             NOT NULL,
    birth_date  DATE                     NOT NULL,
    genre       INTEGER                  NOT NULL DEFAULT 0,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    version     BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT ck_users_genre CHECK (genre BETWEEN 0 AND 2)
);

CREATE TABLE user_emails (
    id          UUID                     PRIMARY KEY,
    user_id     UUID                     NOT NULL,
    value       VARCHAR(255)             NOT NULL,
    is_verified BOOLEAN                  NOT NULL DEFAULT FALSE,
    is_primary  BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_user_emails_value UNIQUE (value),
    CONSTRAINT fk_user_emails_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_user_emails_user ON user_emails (user_id);

-- Email verification codes (6 digits, 15 minutes, 3 attempts)
CREATE TABLE verifications (
    id              UUID                     PRIMARY KEY,
    user_id         UUID                     NOT NULL,
    value_id        VARCHAR(255)             NOT NULL,
    code            VARCHAR(16)              NOT NULL,
    is_valid        BOOLEAN                  NOT NULL,
    attempts        INTEGER                  NOT NULL DEFAULT 0,
    expiration_date TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_verifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_verifications_user ON verifications (user_id);

-- Password recovery tokens (32 characters, 15 minutes)
CREATE TABLE recoveries (
    id              UUID                     PRIMARY KEY,
    user_id         UUID                     NOT NULL,
    token           VARCHAR(64)              NOT NULL,
    expiration_date TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_recoveries_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_recoveries_user ON recoveries (user_id);

-- Login sessions referenced by the JWT (1 hour)
CREATE TABLE sessions (
    id              UUID                     PRIMARY KEY,
    user_id         UUID                     NOT NULL,
    token           VARCHAR(64)              NOT NULL,
    expiration_date TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_sessions_user ON sessions (user_id);

-- Incomes and bills: unique, periodic or estimated (periodic with an end date)
CREATE TABLE transactions (
    id               UUID                     PRIMARY KEY,
    user_id          UUID                     NOT NULL,
    type             INTEGER                  NOT NULL,
    subtype          VARCHAR(16)              NOT NULL,
    is_unique        BOOLEAN                  NOT NULL,
    amount           NUMERIC(12, 2)           NOT NULL,
    financial_period INTEGER,
    start_date       DATE                     NOT NULL,
    end_date         DATE,
    title            VARCHAR(50)              NOT NULL,
    description      VARCHAR(200)             NOT NULL DEFAULT '',
    income_concept   INTEGER,
    bill_concept     INTEGER,
    group_id VARCHAR(64),
    deleted_at       TIMESTAMP WITH TIME ZONE,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    version          BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_transactions_type CHECK (type IN (0, 1)),
    CONSTRAINT ck_transactions_subtype CHECK (subtype IN ('unique', 'estimated', 'periodic')),
    CONSTRAINT ck_transactions_amount CHECK (amount >= 0),
    CONSTRAINT ck_transactions_concept CHECK (
        (type = 0 AND bill_concept IS NOT NULL) OR (type = 1 AND income_concept IS NOT NULL))
);

CREATE INDEX idx_transactions_user_type ON transactions (user_id, type);
CREATE INDEX idx_transactions_group ON transactions (user_id, group_id);

-- Savings goals and their payments
CREATE TABLE goals (
    id               UUID                     PRIMARY KEY,
    user_id          UUID                     NOT NULL,
    title            VARCHAR(50)              NOT NULL,
    description      VARCHAR(200)             NOT NULL DEFAULT '',
    amount           NUMERIC(12, 2)           NOT NULL,
    amount_period    INTEGER,
    financial_period INTEGER,
    start_date       DATE                     NOT NULL,
    end_date         DATE,
    deleted_at       TIMESTAMP WITH TIME ZONE,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    version          BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT fk_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_goals_amount CHECK (amount >= 0)
);

CREATE INDEX idx_goals_user ON goals (user_id);

CREATE TABLE goal_payments (
    id           UUID                     PRIMARY KEY,
    goal_id      UUID                     NOT NULL,
    amount       NUMERIC(12, 2)           NOT NULL,
    payment_date DATE                     NOT NULL,
    deleted_at   TIMESTAMP WITH TIME ZONE,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_goal_payments_goal FOREIGN KEY (goal_id) REFERENCES goals (id) ON DELETE CASCADE,
    CONSTRAINT ck_goal_payments_amount CHECK (amount > 0)
);

CREATE INDEX idx_goal_payments_goal ON goal_payments (goal_id);
