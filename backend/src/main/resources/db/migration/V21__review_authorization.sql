-- 매물 후기는 사용자별·매물별 한 건만 허용한다.
-- 애플리케이션은 완료된 채팅의 buyer인지도 검증하고, 이 UNIQUE 제약은 동시 중복 요청을 차단한다.
ALTER TABLE reviews
    ADD CONSTRAINT uk_reviews_property_user UNIQUE (property_id, user_id);
