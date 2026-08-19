package org.example.petjari.batch.facility;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.example.petjari.batch.facility.DisabledFacilityApiClient.FacilityApiPage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemReader;

/**
 * 장애인편의시설 API를 페이지 단위로 읽어 {@link RawDisabledFacility}을 하나씩 흘려보내는 Reader.
 *
 * <p>버퍼가 비면 다음 페이지를 당겨오고, {@code maxPages} 도달·총건수 소진·빈 페이지 중 하나면 종료한다. 청크 기반 단발 실행 전제.
 */
public class DisabledFacilityApiItemReader implements ItemReader<RawDisabledFacility> {

  private final DisabledFacilityApiClient client;
  private final int numOfRows;
  private final int maxPages;

  private static final int MAX_CONSECUTIVE_ERRORS = 5;
  private static final Logger log = LoggerFactory.getLogger(DisabledFacilityApiItemReader.class);

  private final Deque<RawDisabledFacility> buffer = new ArrayDeque<>();
  private int nextPage = 1;
  private int pagesRead = 0;
  private long fetched = 0;
  private long totalCount = Long.MAX_VALUE;
  private boolean exhausted = false;
  private int consecutiveErrors = 0;

  public DisabledFacilityApiItemReader(
      DisabledFacilityApiClient client, int numOfRows, int maxPages) {
    this.client = client;
    this.numOfRows = numOfRows;
    this.maxPages = maxPages;
  }

  @Override
  public RawDisabledFacility read() {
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
      FacilityApiPage page;
      try {
        page = client.fetchPage(nextPage, numOfRows);
      } catch (Exception e) {
        // 한 페이지 실패는 건너뛰고 계속(전량 적재 견고성). 단, 연속 실패가 한계를 넘으면
        // 일시적 결함이 아니라 지속 장애(API 호출 한도 등)로 보고 잡을 실패시킨다.
        consecutiveErrors++;
        pagesRead++;
        nextPage++;
        log.warn(
            "장애인편의시설 페이지 {} 실패, 건너뜀({}회 연속): {}", nextPage - 1, consecutiveErrors, e.getMessage());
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

      List<RawDisabledFacility> items = page.items();
      if (items.isEmpty()) {
        exhausted = true;
        return;
      }
      fetched += items.size();
      buffer.addAll(items);
    }
  }
}
