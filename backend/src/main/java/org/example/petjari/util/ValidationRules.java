package org.example.petjari.util;

/**
 * 입력 검증 규칙 중앙 정의. 정규식·길이·범위 상한을 한곳에 모아 Bean Validation 어노테이션(@Pattern/@Size/@Max 등)과 (불가피한) 수동 검증이
 * 같은 값을 참조하게 한다.
 *
 * <p>모두 컴파일 타임 상수(static final)라 어노테이션 속성에서 직접 참조할 수 있다.
 */
public final class ValidationRules {

  private ValidationRules() {}

  // --- 정규식 ---
  public static final String EMAIL = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";

  /** 영문 + 숫자 포함, 8자 이상. */
  public static final String PASSWORD = "^(?=.*[a-zA-Z])(?=.*\\d).{8,}$";

  /** 휴대폰 번호(하이픈 유무 허용). 예: 010-1234-5678, 01012345678. */
  public static final String PHONE = "^01[016789]-?\\d{3,4}-?\\d{4}$";

  public static final String PROPERTY_TYPE = "^(APARTMENT|OFFICETEL|VILLA|HOUSE|ROOM|OTHER)$";
  public static final String TRADE_TYPE = "^(MONTHLY_RENT|JEONSE|SALE)$";

  // --- 길이 상한 ---
  public static final int NAME_MAX = 50;
  public static final int TITLE_MAX = 200; // properties.title VARCHAR(200)
  public static final int DESCRIPTION_MAX = 2000;
  public static final int OFFER_MESSAGE_MAX = 1000;
  public static final int PROPERTY_IMAGE_MAX = 5;
  public static final int IMAGE_URL_MAX = 2048;

  // --- 수치 범위 ---
  /** 금액 상한(원). 자릿수 실수 방어. 1조원. */
  public static final long AMOUNT_MAX = 1_000_000_000_000L;

  /** 중개보수율(%) 상한. brokerage_fee_rate DECIMAL(4,2) 한계. */
  public static final String FEE_RATE_MAX = "99.99";

  /** 면적(㎡) 상한. 비현실값 방어. */
  public static final String AREA_MAX = "100000";

  public static final long FLOOR_MIN = -10; // 지하층 허용
  public static final long FLOOR_MAX = 200;
  public static final long ROOM_MAX = 50;
}
