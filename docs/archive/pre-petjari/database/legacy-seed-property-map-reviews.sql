-- ARCHIVE ONLY: 리팩터링 이전 시드이며 현재 PETJARI schema/계약과 호환되지 않는다.
-- 실행·배포·테스트 fixture로 사용하지 말 것. 현재 demo는 DemoDataSeeder를 사용한다.

-- =========================================================
-- 매물 지도 + 리뷰 기능 시드 (petjari DB)
-- 정본 스키마: docs/database/petjari-schema.sql (properties.is_sold 포함)
-- =========================================================
-- 목적:
--   1) 기존 petjari DB(properties 테이블이 is_sold 없이 먼저 생성된 경우)에 컬럼 보강
--   2) 지도에 바로 보일 표본 매물 시드 (요청: "기존데이터는 실제로 모두 팔린거")
--      → 거래완료(is_sold=TRUE) 다수 + 판매중(is_sold=FALSE) 일부
--
-- 사용:
--   USE petjari;
--   SOURCE docs/database/petjari-schema.sql;            -- 최초 1회 (전체 스키마)
--   SOURCE docs/database/seed-property-map-reviews.sql;
--
-- 멱등(idempotent): 여러 번 실행해도 중복 행이 생기지 않는다.
-- =========================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------
-- 0. 컬럼 보강 — properties.is_sold 가 없으면 추가
--    (petjari-schema.sql 최신본을 적용했다면 이미 존재하므로 건너뛴다)
-- ---------------------------------------------------------
SET @has_is_sold := (
  SELECT COUNT(*) FROM information_schema.columns
   WHERE table_schema = DATABASE()
     AND table_name = 'properties'
     AND column_name = 'is_sold'
);
SET @ddl := IF(@has_is_sold = 0,
  'ALTER TABLE properties ADD COLUMN is_sold BOOLEAN NOT NULL DEFAULT FALSE AFTER status, ADD KEY idx_properties_is_sold (is_sold, status)',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------
-- 1. 지역 시드 (uk_regions_full 기준 멱등)
-- ---------------------------------------------------------
INSERT IGNORE INTO regions (sido, sigungu, eupmyeondong, legal_dong_code, latitude, longitude) VALUES
  ('서울특별시', '강남구', '역삼동', '1168010100', 37.5006000, 127.0364000),
  ('서울특별시', '송파구', '잠실동', '1171010100', 37.5133000, 127.1028000),
  ('서울특별시', '마포구', '합정동', '1144012000', 37.5495000, 126.9136000),
  ('서울특별시', '종로구', '청운동', '1111010100', 37.5870000, 126.9694000);

-- ---------------------------------------------------------
-- 2. 매물 담당 중개사 시드 (uk_users_email 기준 멱등)
--    실제 로그인은 레거시 인메모리 인증을 쓰므로 이 계정은 FK 충족용 표본이다.
-- ---------------------------------------------------------
INSERT IGNORE INTO users (email, password_hash, name, phone, role, status) VALUES
  ('agent.demo@petjari.local', 'SEED_NO_LOGIN', '펫자리 데모 중개사', '010-0000-0000', 'AGENT', 'ACTIVE');

-- ---------------------------------------------------------
-- 3. 표본 매물 시드
--    region_id / agent_user_id 는 유니크 키 서브쿼리로 해석한다.
--    멱등: 같은 title 매물이 있으면 삽입하지 않는다.
-- ---------------------------------------------------------
SET @agent := (SELECT id FROM users WHERE email = 'agent.demo@petjari.local');
SET @r_yeoksam := (SELECT id FROM regions WHERE sido='서울특별시' AND sigungu='강남구' AND eupmyeondong='역삼동');
SET @r_jamsil  := (SELECT id FROM regions WHERE sido='서울특별시' AND sigungu='송파구' AND eupmyeondong='잠실동');
SET @r_hapjeong:= (SELECT id FROM regions WHERE sido='서울특별시' AND sigungu='마포구' AND eupmyeondong='합정동');
SET @r_cheongun:= (SELECT id FROM regions WHERE sido='서울특별시' AND sigungu='종로구' AND eupmyeondong='청운동');

-- 컬럼 순서: agent_user_id, region_id, title, description, property_type, trade_type,
--            status, is_sold, address, latitude, longitude, deposit_amount, monthly_rent,
--            sale_amount, maintenance_fee, area_m2, floor, total_floors, room_count, bathroom_count
-- 멱등: 데모 중개사 매물이 하나도 없을 때만 일괄 삽입한다(WHERE NOT EXISTS는 비상관 조건).
INSERT INTO properties
  (agent_user_id, region_id, title, description, property_type, trade_type, status, is_sold,
   address, latitude, longitude, deposit_amount, monthly_rent, sale_amount, maintenance_fee,
   area_m2, floor, total_floors, room_count, bathroom_count)
SELECT * FROM (
  SELECT @agent AS agent_user_id, @r_yeoksam AS region_id, '역삼 센트럴 아파트' AS title,
         '역세권 무장애 동선 아파트' AS description, 'APARTMENT' AS property_type, 'SALE' AS trade_type,
         'ACTIVE' AS status, TRUE AS is_sold, '서울특별시 강남구 역삼동 700-1' AS address,
         37.5009000 AS latitude, 127.0360000 AS longitude, NULL AS deposit_amount,
         NULL AS monthly_rent, 1450000000 AS sale_amount, 180000 AS maintenance_fee,
         84.97 AS area_m2, 12 AS floor, 25 AS total_floors, 3 AS room_count, 2 AS bathroom_count
  UNION ALL
  SELECT @agent, @r_jamsil, '잠실 레이크뷰', '잠실 호수 인근, 엘리베이터 직통', 'APARTMENT', 'SALE', 'ACTIVE', TRUE,
         '서울특별시 송파구 잠실동 40-1', 37.5136000, 127.1024000, NULL, NULL, 1980000000, 220000, 109.50, 18, 33, 4, 2 UNION ALL
  SELECT @agent, @r_hapjeong, '합정 스테이 오피스텔', '경사로·자동문 완비', 'OFFICETEL', 'JEONSE', 'ACTIVE', TRUE,
         '서울특별시 마포구 합정동 412', 37.5498000, 126.9132000, 320000000, NULL, NULL, 90000, 33.20, 7, 15, 1, 1 UNION ALL
  SELECT @agent, @r_cheongun, '청운 한옥뷰 빌라', '저층 진입, 단차 없음', 'VILLA', 'SALE', 'ACTIVE', TRUE,
         '서울특별시 종로구 청운동 5-3', 37.5873000, 126.9690000, NULL, NULL, 760000000, 120000, 59.80, 2, 4, 2, 1 UNION ALL
  SELECT @agent, @r_yeoksam, '역삼 스마트 오피스텔', '월세, 폭 넓은 복도', 'OFFICETEL', 'MONTHLY_RENT', 'ACTIVE', TRUE,
         '서울특별시 강남구 역삼동 825', 37.5002000, 127.0369000, 20000000, 900000, NULL, 110000, 29.70, 9, 20, 1, 1 UNION ALL
  SELECT @agent, @r_jamsil, '잠실 파크 빌라', '주차장-현관 무단차', 'VILLA', 'SALE', 'ACTIVE', TRUE,
         '서울특별시 송파구 잠실동 312', 37.5129000, 127.1033000, NULL, NULL, 540000000, 80000, 49.50, 3, 5, 2, 1 UNION ALL
  -- 이하 판매중(안 팔림)
  SELECT @agent, @r_yeoksam, '역삼 뉴웨이 아파트', '판매중, 광폭 현관', 'APARTMENT', 'SALE', 'ACTIVE', FALSE,
         '서울특별시 강남구 역삼동 711', 37.5012000, 127.0357000, NULL, NULL, 1320000000, 170000, 76.30, 10, 22, 3, 2 UNION ALL
  SELECT @agent, @r_hapjeong, '합정 코지 원룸', '판매중, 1층 경사로', 'ROOM', 'MONTHLY_RENT', 'ACTIVE', FALSE,
         '서울특별시 마포구 합정동 388', 37.5492000, 126.9140000, 10000000, 650000, NULL, 70000, 19.80, 1, 6, 1, 1 UNION ALL
  SELECT @agent, @r_jamsil, '잠실 리버 오피스텔', '판매중, 자동문', 'OFFICETEL', 'JEONSE', 'ACTIVE', FALSE,
         '서울특별시 송파구 잠실동 88', 37.5139000, 127.1020000, 280000000, NULL, NULL, 85000, 31.40, 14, 19, 1, 1 UNION ALL
  SELECT @agent, @r_cheongun, '청운 마운틴 주택', '판매중, 단층 무단차', 'HOUSE', 'SALE', 'ACTIVE', FALSE,
         '서울특별시 종로구 청운동 12', 37.5867000, 126.9698000, NULL, NULL, 980000000, NULL, 132.00, 1, 2, 4, 2
) AS seed
WHERE NOT EXISTS (SELECT 1 FROM properties p WHERE p.agent_user_id = @agent);
