"""매물 사진 비율 왜곡 탐지 패키지.

3개 신호를 결합한다:
  A. CNN  (model.py)            - 비율 보존 입력 + 원본 W/H 비율 피처
  B. 포렌식 (forensics.py)      - 축별 리샘플링(보간) 흔적 추정
  C. 기준물체 (reference_objects.py) - YOLO 검출 물체의 비율 이상 검사
infer.py 가 셋을 묶어 최종 판정 + 사람이 읽을 reason 을 만든다.
"""
