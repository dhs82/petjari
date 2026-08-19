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
 * 학교 파일 적재. {@code data/raw/school/*.csv}(전국초중등학교위치표준데이터)를 읽어 통합 {@code facilities} 테이블에 {@code
 * facility_type='SCHOOL'}로 upsert 한다. 일반 지역정보이며 펫 적합도에는 사용하지 않는다.
 *
 * <p>좌표(위도/경도)가 파일에 이미 있으므로 지오코딩 없이 그대로 적재한다.
 */
@Service
public class SchoolIngestService {

  private static final Logger log = LoggerFactory.getLogger(SchoolIngestService.class);
  private static final String SOURCE = "SCHOOL_SAFETY"; // 한국교육시설안전원
  private static final int CHUNK = 500;

  private final FacilityUpsertDao facilityUpsertDao;
  private final String baseDir;

  public SchoolIngestService(
      FacilityUpsertDao facilityUpsertDao,
      @Value("${petjari.ingest.base-dir:data/raw}") String baseDir) {
    this.facilityUpsertDao = facilityUpsertDao;
    this.baseDir = baseDir;
  }

  /** {@code data/raw/school/} 의 모든 csv 적재. */
  public IngestResult loadFromFiles() {
    Path dir = Path.of(baseDir, "school");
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
        FileLoad result = loadFile(csv);
        inserted += result.inserted();
        skipped += result.skipped();
        log.info(
            "학교 적재: {} → {}건 (skip {})", csv.getFileName(), result.inserted(), result.skipped());
      }
    } catch (IOException e) {
      throw new IllegalStateException("학교 파일 읽기 실패: " + e.getMessage(), e);
    }
    return new IngestResult("school", files, inserted, skipped);
  }

  private FileLoad loadFile(Path csv) throws IOException {
    List<Map<String, String>> rows = SimpleCsvParser.readFile(csv);
    List<FacilityRow> buffer = new ArrayList<>(CHUNK);
    int inserted = 0;
    int skipped = 0;
    for (Map<String, String> row : rows) {
      FacilityRow facility = toFacility(row);
      if (facility == null) {
        skipped++;
        continue;
      }
      buffer.add(facility);
      if (buffer.size() >= CHUNK) {
        inserted += facilityUpsertDao.upsertBatch(buffer);
        buffer.clear();
      }
    }
    inserted += facilityUpsertDao.upsertBatch(buffer);
    return new FileLoad(inserted, skipped);
  }

  private FacilityRow toFacility(Map<String, String> row) {
    String externalId = trim(row.get("학교ID"));
    String name = trim(row.get("학교명"));
    BigDecimal lat = parseDecimal(row.get("위도"));
    BigDecimal lng = parseDecimal(row.get("경도"));
    if (externalId.isEmpty() || name.isEmpty() || lat == null || lng == null) {
      return null; // 자연키·이름·좌표 없으면 점수에 못 쓰므로 제외
    }
    String address = firstNonBlank(row.get("소재지도로명주소"), row.get("소재지지번주소"));
    String attributes =
        FacilityAttributes.toJson(
            "schoolLevel", emptyToNull(row.get("학교급구분")),
            "establishment", emptyToNull(row.get("설립형태")),
            "status", emptyToNull(row.get("운영상태")));
    return new FacilityRow("SCHOOL", externalId, name, address, lat, lng, attributes, SOURCE);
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

  private static String firstNonBlank(String a, String b) {
    String ta = trim(a);
    return !ta.isEmpty() ? ta : trim(b);
  }

  /** 적재 결과 요약. */
  public record IngestResult(String dataset, int files, int inserted, int skipped) {}

  private record FileLoad(int inserted, int skipped) {}
}
