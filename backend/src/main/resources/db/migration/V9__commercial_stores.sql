-- 상가업소 원천정보: 소상공인시장진흥공단 전국 상가업소의 일반 지역 데이터.
-- 펫 적합도의 일상 편의 범주는 facilities(CONVENIENCE)에 생활편의 엄선분만 별도로 적재한다.
-- 이 테이블의 전 업종 원본을 펫서비스로 일괄 재분류하지 않는다.
--
-- Flyway가 테이블을 만들고, 원본 파일은 이후 관리자 전용 ingest API로 적재한다.
CREATE TABLE IF NOT EXISTS commercial_stores (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    store_no         VARCHAR(30)     NOT NULL COMMENT '상가업소번호(자연키)',
    name             VARCHAR(200)    NULL COMMENT '상호명',
    branch           VARCHAR(200)    NULL COMMENT '지점명',
    cat_large        VARCHAR(50)     NULL COMMENT '상권업종대분류명',
    cat_mid          VARCHAR(60)     NULL COMMENT '상권업종중분류명',
    cat_small        VARCHAR(80)     NULL COMMENT '상권업종소분류명',
    sido_name        VARCHAR(40)     NULL COMMENT '시도명',
    sigungu_code     VARCHAR(10)     NULL COMMENT '시군구코드',
    sigungu_name     VARCHAR(40)     NULL COMMENT '시군구명',
    admin_dong_code  VARCHAR(15)     NULL COMMENT '행정동코드',
    admin_dong_name  VARCHAR(40)     NULL COMMENT '행정동명',
    jibun_address    VARCHAR(300)    NULL COMMENT '지번주소',
    road_address     VARCHAR(300)    NULL COMMENT '도로명주소',
    latitude         DECIMAL(10,7)   NULL,
    longitude        DECIMAL(10,7)   NULL,
    source           VARCHAR(40)     NOT NULL DEFAULT 'SEMAS' COMMENT '소상공인시장진흥공단',
    synced_at        DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at       DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_commercial_stores_no (store_no),
    KEY idx_commercial_stores_sigungu (sigungu_code),
    KEY idx_commercial_stores_cat (cat_large, sigungu_code),
    KEY idx_commercial_stores_geo (latitude, longitude)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
