package org.example.petjari.ingest;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 상가업소 파일 적재. {@code data/raw/store/*.csv}(소상공인시장진흥공단)를 읽어 {@code commercial_stores}(전 업종 원본)에
 * upsert한 뒤, 생활편의 엄선분만 {@code facilities(CONVENIENCE)}로 파생해 펫 적합도의 일상 편의 범주에 사용한다.
 */
@Service
public class StoreIngestService {

  private static final Logger log = LoggerFactory.getLogger(StoreIngestService.class);
  private static final int CHUNK = 2000;

  private final StoreUpsertDao storeUpsertDao;
  private final String baseDir;

  public StoreIngestService(
      StoreUpsertDao storeUpsertDao, @Value("${petjari.ingest.base-dir:data/raw}") String baseDir) {
    this.storeUpsertDao = storeUpsertDao;
    this.baseDir = baseDir;
  }

  /** {@code data/raw/store/} 의 모든 csv 적재 + facilities 파생. */
  public StoreIngestResult loadFromFiles() {
    Path dir = Path.of(baseDir, "store");
    if (!Files.isDirectory(dir)) {
      throw new IllegalStateException("적재 폴더가 없습니다: " + dir.toAbsolutePath());
    }
    int files = 0;
    int stores = 0;
    try (Stream<Path> stream = Files.list(dir)) {
      List<Path> csvFiles =
          stream.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".csv")).toList();
      for (Path csv : csvFiles) {
        files++;
        int n = loadFile(csv);
        stores += n;
        log.info("상가 적재: {} → {}행 (누적 {})", csv.getFileName(), n, stores);
      }
    } catch (IOException e) {
      throw new IllegalStateException("상가 파일 읽기 실패: " + e.getMessage(), e);
    }
    int convenience = storeUpsertDao.deriveConvenienceFacilities();
    log.info("생활편의 엄선 → facilities(CONVENIENCE) {}건 파생", convenience);
    return new StoreIngestResult("store", files, stores, convenience);
  }

  private int loadFile(Path csv) throws IOException {
    List<Map<String, String>> rows = SimpleCsvParser.readFile(csv);
    List<StoreRow> buffer = new ArrayList<>(CHUNK);
    int inserted = 0;
    for (Map<String, String> row : rows) {
      StoreRow store = toStore(row);
      if (store == null) {
        continue;
      }
      buffer.add(store);
      if (buffer.size() >= CHUNK) {
        inserted += storeUpsertDao.upsertBatch(buffer);
        buffer.clear();
      }
    }
    inserted += storeUpsertDao.upsertBatch(buffer);
    return inserted;
  }

  private StoreRow toStore(Map<String, String> row) {
    String storeNo = trim(row.get("상가업소번호"));
    if (storeNo.isEmpty()) {
      return null; // 자연키 없으면 제외
    }
    return new StoreRow(
        storeNo,
        nullable(row.get("상호명")),
        nullable(row.get("지점명")),
        nullable(row.get("상권업종대분류명")),
        nullable(row.get("상권업종중분류명")),
        nullable(row.get("상권업종소분류명")),
        nullable(row.get("시도명")),
        nullable(row.get("시군구코드")),
        nullable(row.get("시군구명")),
        nullable(row.get("행정동코드")),
        nullable(row.get("행정동명")),
        nullable(row.get("지번주소")),
        nullable(row.get("도로명주소")),
        parseDecimal(row.get("위도")),
        parseDecimal(row.get("경도")));
  }

  private static BigDecimal parseDecimal(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return new BigDecimal(value.trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static String trim(String value) {
    return value == null ? "" : value.trim();
  }

  private static String nullable(String value) {
    String t = trim(value);
    return t.isEmpty() ? null : t;
  }

  /** 적재 결과 요약. */
  public record StoreIngestResult(
      String dataset, int files, int stores, int convenienceFacilities) {}
}
