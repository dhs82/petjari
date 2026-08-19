-- =========================================================
-- V19 — 실거래가 단지 조회 성능 인덱스
-- transaction_deals가 100만+ 행으로 커지면서, 단지 상세(거래내역·시세추이)와
-- 단지 목록 쿼리가 (deal_type, sigungu_cd, umd_name, apt_name) 등호 4개로 거르는데
-- apt_name 인덱스가 없어 deal_date 인덱스 풀스캔(1.4M)으로 동작 → 매 호출 느림.
-- 등호 컬럼 + 정렬키(deal_date) 복합 인덱스로 해당 단지 행만 직접 탐색(ref)하게 한다.
--   - complexDeals : WHERE 4등호 → ORDER BY deal_date DESC (역방향 인덱스 스캔, filesort 제거)
--   - monthlyTrend : WHERE 4등호 → 소량 행만 GROUP BY
--   - listComplexes: WHERE deal_type(+sigungu_cd+umd_name) prefix로 동 단위만 스캔
-- 멱등: 이미 존재하면 건너뛴다(운영 DB에 수동 생성된 경우에도 안전).
-- =========================================================

SET @idx_exists := (
    SELECT COUNT(*)
      FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name   = 'transaction_deals'
       AND index_name   = 'idx_transaction_deals_complex'
);

SET @ddl := IF(
    @idx_exists = 0,
    'CREATE INDEX idx_transaction_deals_complex
        ON transaction_deals (deal_type, sigungu_cd, umd_name, apt_name, deal_date)',
    'DO 0'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
