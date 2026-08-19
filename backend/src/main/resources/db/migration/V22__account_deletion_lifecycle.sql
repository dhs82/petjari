-- 탈퇴 시 users.email 원문을 지우면서도 같은 이메일의 재가입 경쟁을 DB에서 차단한다.
-- 정규화(lower/trim)된 SHA-256만 보존하며 FK가 참조하는 users.id 행은 유지한다.
ALTER TABLE users
    ADD COLUMN identity_email_hash CHAR(64) NULL AFTER email;

UPDATE users
   SET identity_email_hash = SHA2(LOWER(TRIM(email)), 256);

ALTER TABLE users
    MODIFY COLUMN identity_email_hash CHAR(64) NOT NULL,
    ADD UNIQUE KEY uk_users_identity_email_hash (identity_email_hash);
