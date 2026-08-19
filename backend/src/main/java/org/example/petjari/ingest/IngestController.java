package org.example.petjari.ingest;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 수동 다운로드 파일 → DB 적재 트리거. 공공데이터를 라이브 API로 긁는 대신, {@code data/raw/<dataset>/} 에 떨군 파일을 읽어 적재한다. 라이브
 * 배치({@code /api/batch/...})는 같은 파서/Writer를 재사용할 예정.
 */
@RestController
@RequestMapping("/api/ingest")
public class IngestController {

  private final SchoolIngestService schoolIngestService;
  private final StoreIngestService storeIngestService;
  private final SubwayIngestService subwayIngestService;
  private final PopulationIngestService populationIngestService;

  public IngestController(
      SchoolIngestService schoolIngestService,
      StoreIngestService storeIngestService,
      SubwayIngestService subwayIngestService,
      PopulationIngestService populationIngestService) {
    this.schoolIngestService = schoolIngestService;
    this.storeIngestService = storeIngestService;
    this.subwayIngestService = subwayIngestService;
    this.populationIngestService = populationIngestService;
  }

  /** 학교 파일 적재: data/raw/school/*.csv → facilities(SCHOOL). */
  @PostMapping("/school/load-file")
  public SchoolIngestService.IngestResult loadSchool() {
    return schoolIngestService.loadFromFiles();
  }

  /** 상가 파일 적재: data/raw/store/*.csv → commercial_stores + facilities(CONVENIENCE). */
  @PostMapping("/store/load-file")
  public StoreIngestService.StoreIngestResult loadStore() {
    return storeIngestService.loadFromFiles();
  }

  /** 지하철 역사 파일 적재: data/raw/subway/*.csv → facilities(SUBWAY). */
  @PostMapping("/subway/load-file")
  public SchoolIngestService.IngestResult loadSubway() {
    return subwayIngestService.loadFromFiles();
  }

  /** 인구 파일 적재: data/raw/population/*.csv → region_population. */
  @PostMapping("/population/load-file")
  public SchoolIngestService.IngestResult loadPopulation() {
    return populationIngestService.loadFromFiles();
  }
}
