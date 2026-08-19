package org.example.petjari.batch.deal;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.example.petjari.batch.deal.RtmsDealApiClient.DealApiPage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemReader;

/** 실거래가 한 시군구(LAWD_CD) × 한 월(DEAL_YMD)을 페이지 단위로 읽어 {@link RawDeal}을 흘려보낸다. */
public class RtmsDealItemReader implements ItemReader<RawDeal> {

  private static final int MAX_CONSECUTIVE_ERRORS = 5;
  private static final Logger log = LoggerFactory.getLogger(RtmsDealItemReader.class);

  private final RtmsDealApiClient client;
  private final String dealType;
  private final String lawdCd;
  private final String dealYmd;
  private final int numOfRows;
  private final int maxPages;

  private final Deque<RawDeal> buffer = new ArrayDeque<>();
  private int nextPage = 1;
  private int pagesRead = 0;
  private long fetched = 0;
  private long totalCount = Long.MAX_VALUE;
  private boolean exhausted = false;
  private int consecutiveErrors = 0;

  public RtmsDealItemReader(
      RtmsDealApiClient client,
      String dealType,
      String lawdCd,
      String dealYmd,
      int numOfRows,
      int maxPages) {
    this.client = client;
    this.dealType = dealType;
    this.lawdCd = lawdCd;
    this.dealYmd = dealYmd;
    this.numOfRows = numOfRows;
    this.maxPages = maxPages;
  }

  @Override
  public RawDeal read() {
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
      DealApiPage page;
      try {
        page = client.fetchPage(dealType, lawdCd, dealYmd, nextPage, numOfRows);
      } catch (Exception e) {
        consecutiveErrors++;
        pagesRead++;
        nextPage++;
        log.warn(
            "실거래가 페이지 {} 실패, 건너뜀({}회 연속): {}", nextPage - 1, consecutiveErrors, e.getMessage());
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
      List<RawDeal> items = page.items();
      if (items.isEmpty()) {
        exhausted = true;
        return;
      }
      fetched += items.size();
      buffer.addAll(items);
    }
  }
}
