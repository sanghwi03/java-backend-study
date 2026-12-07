-- 핵심 테이블 5개: users, items, user_items, market_listings, trade_logs
-- MySQL 8 기준 문법. (테스트에서는 H2의 MySQL 호환 모드로 같은 파일을 실행한다)

CREATE TABLE users (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    email          VARCHAR(100) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    nickname       VARCHAR(30)  NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    wallet_balance BIGINT       NOT NULL DEFAULT 0,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_nickname UNIQUE (nickname),
    CONSTRAINT ck_users_wallet_balance CHECK (wallet_balance >= 0)
);

CREATE TABLE items (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    name       VARCHAR(100) NOT NULL,
    grade      VARCHAR(20)  NOT NULL,
    base_price BIGINT       NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_items_name UNIQUE (name)
);

CREATE TABLE user_items (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    item_id    BIGINT      NOT NULL,
    quantity   INT         NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_items_user_item UNIQUE (user_id, item_id),
    CONSTRAINT ck_user_items_quantity CHECK (quantity >= 0),
    CONSTRAINT fk_user_items_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_items_item FOREIGN KEY (item_id) REFERENCES items (id)
);

CREATE TABLE market_listings (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    seller_id  BIGINT      NOT NULL,
    item_id    BIGINT      NOT NULL,
    quantity   INT         NOT NULL,
    price      BIGINT      NOT NULL,
    status     VARCHAR(20) NOT NULL,
    buyer_id   BIGINT      NULL,
    version    BIGINT      NOT NULL DEFAULT 0,
    sold_at    DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_market_listings_quantity CHECK (quantity > 0),
    CONSTRAINT ck_market_listings_price CHECK (price > 0),
    CONSTRAINT fk_market_listings_seller FOREIGN KEY (seller_id) REFERENCES users (id),
    CONSTRAINT fk_market_listings_item FOREIGN KEY (item_id) REFERENCES items (id),
    CONSTRAINT fk_market_listings_buyer FOREIGN KEY (buyer_id) REFERENCES users (id)
);

-- 거래소 목록: "판매 중 + 아이템 + 가격순" 검색을 인덱스로 처리
CREATE INDEX idx_listings_status_item_price ON market_listings (status, item_id, price);
-- 최신 등록순 목록
CREATE INDEX idx_listings_status_created ON market_listings (status, created_at);
-- 내 판매 목록
CREATE INDEX idx_listings_seller_status ON market_listings (seller_id, status);

-- 거래 원장: INSERT만 한다. (UPDATE/DELETE 금지)
-- 한 줄 = "한 유저의 돈/아이템이 얼마나 변했는가"(부호 있는 변화량)
CREATE TABLE trade_logs (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    user_id         BIGINT      NOT NULL,
    type            VARCHAR(20) NOT NULL,
    item_id         BIGINT      NULL,
    listing_id      BIGINT      NULL,
    counterparty_id BIGINT      NULL,
    amount_delta    BIGINT      NOT NULL,
    quantity_delta  INT         NOT NULL,
    balance_after   BIGINT      NOT NULL,
    idempotency_key VARCHAR(64) NULL,
    created_at      DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_trade_logs_user_idempotency UNIQUE (user_id, idempotency_key),
    CONSTRAINT fk_trade_logs_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_trade_logs_item FOREIGN KEY (item_id) REFERENCES items (id),
    CONSTRAINT fk_trade_logs_listing FOREIGN KEY (listing_id) REFERENCES market_listings (id),
    CONSTRAINT fk_trade_logs_counterparty FOREIGN KEY (counterparty_id) REFERENCES users (id)
);

-- 내 거래 내역 조회
CREATE INDEX idx_trade_logs_user_id ON trade_logs (user_id, id);
-- 랭킹 재구축/DB 랭킹: 기간 안의 PURCHASE·SALE 집계
CREATE INDEX idx_trade_logs_type_created ON trade_logs (type, created_at, user_id, amount_delta);
