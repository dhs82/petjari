package org.example.petjari.ingest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.example.petjari.mapper.PopulationIngestMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 행정동 성별·연령별 주민등록 인구 파일 적재. {@code data/raw/population/*.csv}(1세별 230컬럼)를 읽어 10세 구간 + 65세 이상으로 집계해
 * {@code region_population}에 upsert 한다. 일반 지역 통계이며 펫 적합도에는 사용하지 않는다.
 */
@Service
public class PopulationIngestService {

  private static final Logger log = LoggerFactory.getLogger(PopulationIngestService.class);
  private static final Pattern AGE = Pattern.compile("^\\s*(\\d+)\\s*세");
  private static final int CHUNK = 1000;
  private static final String[] BUCKETS = {
    "age0_9",
    "age10_19",
    "age20_29",
    "age30_39",
    "age40_49",
    "age50_59",
    "age60_69",
    "age70_79",
    "age80_plus"
  };

  private final PopulationIngestMapper mapper;
  private final String baseDir;

  public PopulationIngestService(
      PopulationIngestMapper mapper, @Value("${petjari.ingest.base-dir:data/raw}") String baseDir) {
    this.mapper = mapper;
    this.baseDir = baseDir;
  }

  /** {@code data/raw/population/} 의 모든 csv 적재. */
  public SchoolIngestService.IngestResult loadFromFiles() {
    Path dir = Path.of(baseDir, "population");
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
        log.info("인구 적재: {} → {}행 (skip {})", csv.getFileName(), r[0], r[1]);
      }
    } catch (IOException e) {
      throw new IllegalStateException("인구 파일 읽기 실패: " + e.getMessage(), e);
    }
    return new SchoolIngestService.IngestResult("population", files, inserted, skipped);
  }

  private int[] loadFile(Path csv) throws IOException {
    List<Map<String, String>> rows = SimpleCsvParser.readFile(csv);
    List<Map<String, Object>> buffer = new ArrayList<>(CHUNK);
    int inserted = 0;
    int skipped = 0;
    for (Map<String, String> row : rows) {
      Map<String, Object> params = toParams(row);
      if (params == null) {
        skipped++;
        continue;
      }
      buffer.add(params);
      if (buffer.size() >= CHUNK) {
        inserted += flush(buffer);
      }
    }
    inserted += flush(buffer);
    return new int[] {inserted, skipped};
  }

  private int flush(List<Map<String, Object>> buffer) {
    if (buffer.isEmpty()) {
      return 0;
    }
    for (Map<String, Object> params : buffer) {
      mapper.upsert(params);
    }
    int n = buffer.size();
    buffer.clear();
    return n;
  }

  private Map<String, Object> toParams(Map<String, String> row) {
    String adminCode = trim(row.get("행정기관코드"));
    if (adminCode.isEmpty()) {
      return null;
    }
    int[] buckets = new int[BUCKETS.length];
    int elderly = 0;
    for (Map.Entry<String, String> e : row.entrySet()) {
      Matcher m = AGE.matcher(e.getKey());
      if (!m.find() || !(e.getKey().contains("남자") || e.getKey().contains("여자"))) {
        continue;
      }
      int age = Integer.parseInt(m.group(1));
      int v = toInt(e.getValue());
      if (v == 0) {
        continue;
      }
      buckets[age < 80 ? age / 10 : 8] += v;
      if (age >= 65) {
        elderly += v;
      }
    }
    ParamMap p =
        new ParamMap()
            .addValue("adminCode", adminCode)
            .addValue("baseYm", trim(row.get("기준연월")))
            .addValue("sidoName", trim(row.get("시도명")))
            .addValue("sigunguName", trim(row.get("시군구명")))
            .addValue("dongName", trim(row.get("읍면동명")))
            .addValue("total", toInt(row.get("계")))
            .addValue("male", toInt(row.get("남자")))
            .addValue("female", toInt(row.get("여자")))
            .addValue("elderly", elderly);
    for (int i = 0; i < BUCKETS.length; i++) {
      p.addValue(BUCKETS[i], buckets[i]);
    }
    return p;
  }

  private static int toInt(String value) {
    if (value == null) {
      return 0;
    }
    String v = value.replace(",", "").trim();
    try {
      return v.isEmpty() ? 0 : Integer.parseInt(v);
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  private static String trim(String value) {
    return value == null ? "" : value.trim();
  }

  private static final class ParamMap extends LinkedHashMap<String, Object> {

    ParamMap addValue(String key, Object value) {
      put(key, value);
      return this;
    }
  }
}
