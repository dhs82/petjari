-- =========================================================
-- V20 — 게시판(공지/자유/질문/정보·팁) 영속화
-- 기존에는 NoticeRepository가 메모리(ConcurrentHashMap)에 보관해 재시작 시 사라졌다.
-- 실제 테이블로 옮겨 글이 영구 저장되도록 한다. 분류(category)로 탭 필터링.
-- =========================================================

CREATE TABLE notices (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    title       VARCHAR(200)    NOT NULL,
    content     TEXT            NOT NULL,
    category    VARCHAR(20)     NOT NULL DEFAULT '자유' COMMENT '공지 | 자유 | 질문 | 정보·팁',
    views       INT             NOT NULL DEFAULT 0,
    created_at  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    deleted_at  DATETIME(6)     NULL,
    PRIMARY KEY (id),
    KEY idx_notices_category (category),
    KEY idx_notices_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 기존 메모리 시드와 동일한 기본 공지 3건
INSERT INTO notices (title, content, category) VALUES
  ('서비스 오픈 안내', '반려동물 동반 주거 플랫폼 PETJARI가 오픈되었습니다.', '공지'),
  ('실거래가 데이터 안내', '아파트/연립다세대 매매 및 전월세 데이터를 조회할 수 있습니다.', '공지'),
  ('반려생활 맞춤 기능 안내', '로그인 후 반려동물 프로필과 펫 적합도 가중치를 저장해 맞춤 매물을 추천받을 수 있습니다.', '공지');
