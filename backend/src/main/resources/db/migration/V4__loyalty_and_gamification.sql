-- Contul de client într-o firmă: cod de membru (cardul QR), monede și XP (totaluri; istoricul e în ledger-e).
ALTER TABLE tenant_memberships ADD COLUMN member_code VARCHAR(12);
ALTER TABLE tenant_memberships ADD COLUMN coins INTEGER NOT NULL DEFAULT 0;
ALTER TABLE tenant_memberships ADD COLUMN xp INTEGER NOT NULL DEFAULT 0;
UPDATE tenant_memberships SET member_code = UPPER(SUBSTRING(REPLACE(CAST(id AS VARCHAR(36)), '-', ''), 1, 8));
ALTER TABLE tenant_memberships ALTER COLUMN member_code SET NOT NULL;
ALTER TABLE tenant_memberships ADD CONSTRAINT uq_membership_code UNIQUE (tenant_id, member_code);
ALTER TABLE tenant_memberships ADD CONSTRAINT ck_membership_coins CHECK (coins >= 0);

-- Setări per firmă pentru module.
ALTER TABLE tenants ADD COLUMN coins_per_ron INTEGER NOT NULL DEFAULT 1;

-- LOIALITATE: istoricul monedelor (pozitiv = primite, negativ = cheltuite).
CREATE TABLE coin_transactions (
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    amount     INTEGER      NOT NULL,
    reason     VARCHAR(200) NOT NULL,
    created_by UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_coin_tx_tenant_user ON coin_transactions (tenant_id, user_id, created_at);

CREATE TABLE rewards (
    id          UUID PRIMARY KEY,
    tenant_id   UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    cost        INTEGER      NOT NULL CHECK (cost > 0),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_rewards_tenant ON rewards (tenant_id);

-- Un premiu cumpărat: cod scurt, arătat la casă și validat de personal.
CREATE TABLE reward_redemptions (
    id         UUID PRIMARY KEY,
    tenant_id  UUID        NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    reward_id  UUID        NOT NULL REFERENCES rewards (id),
    code       VARCHAR(12) NOT NULL,
    cost       INTEGER     NOT NULL,
    status     VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used_at    TIMESTAMP WITH TIME ZONE,
    used_by    UUID REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT uq_redemption_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_redemptions_tenant_user ON reward_redemptions (tenant_id, user_id);

-- GAMIFICARE: istoricul XP (pentru clasamentul lunii).
CREATE TABLE xp_events (
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    amount     INTEGER      NOT NULL,
    reason     VARCHAR(200) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_xp_events_tenant_time ON xp_events (tenant_id, created_at);

CREATE TABLE quests (
    id           UUID PRIMARY KEY,
    tenant_id    UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    title        VARCHAR(120) NOT NULL,
    description  VARCHAR(500),
    target       INTEGER      NOT NULL CHECK (target > 0),
    xp_reward    INTEGER      NOT NULL CHECK (xp_reward >= 0),
    coin_reward  INTEGER      NOT NULL CHECK (coin_reward >= 0),
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_quests_tenant ON quests (tenant_id);

CREATE TABLE quest_progress (
    id           UUID PRIMARY KEY,
    tenant_id    UUID    NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    quest_id     UUID    NOT NULL REFERENCES quests (id) ON DELETE CASCADE,
    user_id      UUID    NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    progress     INTEGER NOT NULL DEFAULT 0,
    completed_at TIMESTAMP WITH TIME ZONE,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_quest_progress UNIQUE (tenant_id, quest_id, user_id)
);
