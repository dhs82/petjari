package org.example.petjari.ingest;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.example.petjari.batch.support.FacilityAttributes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 도시철도 역사정보 파일 적재. {@code data/raw/subway/*.csv}(전국 도시철도 역사 표준데이터)를 읽어 통합 {@code facilities} 테이블에
 * {@code facility_type='SUBWAY'} 로 적재한다. 좌표가 있어 지오코딩 불필요.
 *
 * <p>"지하철역 근접" 대중교통 신호로 사용한다(역별 엘리베이터 유무는 깨끗한 전국 데이터가 없어 제외). 적재된 SUBWAY는 펫 적합도의 '대중교통
 * 역세권'(transit) 카테고리로 반경 카운트되어 반영된다.
 */
@Service
public class SubwayIngestService {

  private static final Logger log = LoggerFactory.getLogger(SubwayIngestService.class);
  private static final String SOURCE = "RAIL_STD";
  private static final int CHUNK = 500;

  private final FacilityUpsertDao facilityUpsertDao;
  private final String baseDir;

  public SubwayIngestService(
      FacilityUpsertDao facilityUpsertDao,
      @Value("${petjari.ingest.base-dir:data/raw}") String baseDir) {
    this.facilityUpsertDao = facilityUpsertDao;
    this.baseDir = baseDir;
  }

  /** {@code data/raw/subway/} 의 모든 csv 적재. */
  public SchoolIngestService.IngestResult loadFromFiles() {
    Path dir = Path.of(baseDir, "subway");
    if (!Files.isDirectory(dir)) {
      throw new IllegalStateException("적재 폴더가 없습니다: " + dir.toAbsolutePath());
    }
    int files = 0;
    int inserted = 0;
    int skipped = 0;
    try (Stream<Path> stream = Files.list(dir)) {
      List<Path> csvFiles =
          stream.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".csv")).toList();
      for (Path csv : csvFiles) {
        files++;
        int[] r = loadFile(csv);
        inserted += r[0];
        skipped += r[1];
        log.info("지하철 적재: {} → {}건 (skip {})", csv.getFileName(), r[0], r[1]);
      }
    } catch (IOException e) {
      throw new IllegalStateException("지하철 파일 읽기 실패: " + e.getMessage(), e);
    }
    return new SchoolIngestService.IngestResult("subway", files, inserted, skipped);
  }

  private int[] loadFile(Path csv) throws IOException {
    List<Map<String, String>> rows = SimpleCsvParser.readFile(csv);
    List<FacilityRow> buffer = new ArrayList<>(CHUNK);
    int inserted = 0;
    int skipped = 0;
    for (Map<String, String> row : rows) {
      FacilityRow f = toFacility(row);
      if (f == null) {
        skipped++;
        continue;
      }
      buffer.add(f);
      if (buffer.size() >= CHUNK) {
        inserted += facilityUpsertDao.upsertBatch(buffer);
        buffer.clear();
      }
    }
    inserted += facilityUpsertDao.upsertBatch(buffer);
    return new int[] {inserted, skipped};
  }

  private FacilityRow toFacility(Map<String, String> row) {
    String name = trim(row.get("역사명"));
    BigDecimal lat = parseDecimal(row.get("역위도"));
    BigDecimal lng = parseDecimal(row.get("역경도"));
    if (name.isEmpty() || lat == null || lng == null) {
      return null;
    }
    String externalId = trim(row.get("노선번호")) + "-" + trim(row.get("역번호"));
    String address = trim(row.get("역사도로명주소"));
    String attributes =
        FacilityAttributes.toJson(
            "line", emptyToNull(row.get("노선명")),
            "operator", emptyToNull(row.get("운영기관명")),
            "transfer", emptyToNull(row.get("환승역구분")));
    return new FacilityRow("SUBWAY", externalId, name, address, lat, lng, attributes, SOURCE);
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

  private static String emptyToNull(String value) {
    String t = trim(value);
    return t.isEmpty() ? null : t;
  }
}
