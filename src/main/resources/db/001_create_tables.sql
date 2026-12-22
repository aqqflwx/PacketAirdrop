CREATE TABLE airdrops (
    id          VARCHAR(36) PRIMARY KEY,
    world       VARCHAR(64) NOT NULL,
    x           INTEGER     NOT NULL,
    y           INTEGER     NOT NULL,
    z           INTEGER     NOT NULL,
    status      VARCHAR(16) NOT NULL,
    created_at  BIGINT      NOT NULL,
    finished_at BIGINT
);

CREATE TABLE airdrop_claims (
    airdrop_id  VARCHAR(36) NOT NULL REFERENCES airdrops (id),
    slot        INTEGER     NOT NULL,
    player_id   VARCHAR(36) NOT NULL,
    item        VARCHAR(64) NOT NULL,
    amount      INTEGER     NOT NULL,
    rarity      VARCHAR(16) NOT NULL,
    claimed_at  BIGINT      NOT NULL,
    PRIMARY KEY (airdrop_id, slot)
);

CREATE TABLE player_stats (
    player_id       VARCHAR(36) PRIMARY KEY,
    player_name     VARCHAR(16) NOT NULL,
    items_claimed   INTEGER     NOT NULL DEFAULT 0,
    legendary_count INTEGER     NOT NULL DEFAULT 0
);
