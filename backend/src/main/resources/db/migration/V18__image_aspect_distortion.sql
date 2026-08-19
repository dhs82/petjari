-- 매물 사진 비율 왜곡(가로 늘림) 감지 플래그.
-- ai-service `/distortion/detect` 판정 결과를 업로드 시점에 사진별로 저장한다.
--   TRUE  = 비율 왜곡(넓어보이게 늘림) 감지
--   FALSE = 정상
--   NULL  = 미검사(AI 비활성/통신 실패/기존 데이터)
ALTER TABLE property_images
    ADD COLUMN is_aspect_distorted BOOLEAN NULL DEFAULT NULL
    COMMENT '사진 비율 왜곡(가로 늘림) 감지: TRUE=왜곡, FALSE=정상, NULL=미검사';
