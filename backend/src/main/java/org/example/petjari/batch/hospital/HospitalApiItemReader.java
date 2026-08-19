package org.example.petjari.batch.hospital;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.example.petjari.batch.hospital.HospitalApiClient.HospitalApiPage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemReader;

/**
 * 병원정보 API를 페이지 단위로 읽어 {@link RawHospital}을 하나씩 흘려보내는 Reader.
 *
 * <p>버퍼가 비면 다음 페이지를 당겨오고, {@code maxPages} 도달·총건수 소진·빈 페이지 중 하나면 종료(null 반환)한다. {@code maxPages}로 한
 * 번의 실행 범위를 묶어 공공 API 일일 호출 제한을 보호한다. 청크 기반 단발 실행 전제이며 재시작 복원은 지원하지 않는다.
 */
public class HospitalApiItemReader implements ItemReader<RawHospital> {

  private final HospitalApiClient client;
  private final int numOfRows;
  private final int maxPages;
  private final String sidoCd;

  private static final int MAX_CONSECUTIVE_ERRORS = 5;
  private static final Logger log = LoggerFactory.getLogger(HospitalApiItemReader.class);

  private final Deque<RawHospital> buffer = new ArrayDeque<>();
  private int nextPage = 1;
  private int pagesRead = 0;
  private long fetched = 0;
  private long totalCount = Long.MAX_VALUE;
  private boolean exhausted = false;
  private int consecutiveErrors = 0;

  public HospitalApiItemReader(
      HospitalApiClient client, int numOfRows, int maxPages, String sidoCd) {
    this.client = client;
    this.numOfRows = numOfRows;
    this.maxPages = maxPages;
    this.sidoCd = sidoCd;
  }

  @Override
  public RawHospital read() {
    if (buffer.isEmpty()) {
      fillBuffer();
    }
    return buffer.poll();
  }

  private void fillBuffer() {
    while (buffer.isEmpty() && !exhausted) {
      if (pagesRead >= maxPages || fetched >= totalCount) {
        exhausted = true;
        return;
      }
      HospitalApiPage page;
      try {
        page = client.fetchPage(nextPage, numOfRows, sidoCd);
      } catch (Exception e) {
        // 한 페이지 실패는 건너뛰고 계속(전량 적재 견고성). 단, 연속 실패가 한계를 넘으면
        // 일시적 결함이 아니라 지속 장애(API 호출 한도 등)로 보고 잡을 실패시킨다.
        consecutiveErrors++;
        pagesRead++;
        nextPage++;
        log.warn("병원 페이지 {} 실패, 건너뜀({}회 연속): {}", nextPage - 1, consecutiveErrors, e.getMessage());
        if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
          throw new IllegalStateException(
              "연속 " + MAX_CONSECUTIVE_ERRORS + "페이지 실패 — 적재 중단(API 호출 한도/장애 의심)", e);
        }
        continue;
      }
      consecutiveErrors = 0;
      if (page.totalCount() > 0) {
        totalCount = page.totalCount();
      }
      pagesRead++;
      nextPage++;

      List<RawHospital> items = page.items();
      if (items.isEmpty()) {
        exhausted = true;
        return;
      }
      fetched += items.size();
      buffer.addAll(items);
    }
  }
}
