package org.example.petjari.batch.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.example.petjari.batch.hospital.HospitalSyncJobConfig;
import org.example.petjari.batch.support.BatchSyncJobListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 외부 데이터 수집 잡 수동 트리거.
 *
 * <p>{@code SecurityConfig}에서 {@code /api/batch/**}를 ADMIN 전용으로 제한한다. 동기 실행이므로 대량 적재 시 HTTP 스레드를 오래
 * 점유한다 — 실제 전량 적재는 스케줄러/비동기 런처로 분리하고, 여기서는 maxPages로 범위를 묶어 사용한다.
 */
@RestController
@RequestMapping("/api/batch")
public class BatchTriggerController {

  private static final Logger log = LoggerFactory.getLogger(BatchTriggerController.class);

  private final JobLauncher jobLauncher;
  private final Job hospitalSyncJob;
  private final Job disabledFacilitySyncJob;
  private final Job dealSyncJob;
  private final org.example.petjari.service.BuildingEnrichmentService buildingEnrichmentService;
  private final org.example.petjari.service.DealGeocodeBackfillService dealGeocodeBackfillService;

  public BatchTriggerController(
      JobLauncher jobLauncher,
      Job hospitalSyncJob,
      Job disabledFacilitySyncJob,
      Job dealSyncJob,
      org.example.petjari.service.BuildingEnrichmentService buildingEnrichmentService,
      org.example.petjari.service.DealGeocodeBackfillService dealGeocodeBackfillService) {
    this.jobLauncher = jobLauncher;
    this.hospitalSyncJob = hospitalSyncJob;
    this.disabledFacilitySyncJob = disabledFacilitySyncJob;
    this.dealSyncJob = dealSyncJob;
    this.buildingEnrichmentService = buildingEnrichmentService;
    this.dealGeocodeBackfillService = dealGeocodeBackfillService;
  }

  /** 실거래가 적재 — 한 시군구(LAWD_CD 5자리) × 한 월(DEAL_YMD YYYYMM). */
  @PostMapping("/deals/sync")
  public ResponseEntity<?> syncDeals(
      @RequestParam(defaultValue = "APT_TRADE") String dealType,
      @RequestParam String lawdCd,
      @RequestParam String dealYmd,
      @RequestParam(required = false) Long numOfRows,
      @RequestParam(required = false) Long maxPages) {
    JobParametersBuilder builder =
        new JobParametersBuilder()
            .addLong("runId", System.currentTimeMillis())
            .addString("dealType", dealType, false)
            .addString("lawdCd", lawdCd, false)
            .addString("dealYmd", dealYmd, false);
    if (numOfRows != null) {
      builder.addLong("numOfRows", numOfRows, false);
    }
    if (maxPages != null) {
      builder.addLong("maxPages", maxPages, false);
    }
    try {
      JobExecution execution = jobLauncher.run(dealSyncJob, builder.toJobParameters());
      return ResponseEntity.ok(summary(execution));
    } catch (Exception e) {
      log.error("DEAL_SYNC trigger failed", e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .body(Map.of("code", "BATCH_LAUNCH_FAILED", "message", String.valueOf(e.getMessage())));
    }
  }

  /**
   * 이미 적재된 실거래가 좌표를 지번(필지) 단위로 재지오코딩해 실제 건물 위치로 보정한다(아파트·연립다세대·주택 공통). 초기 적재가 법정동 중심점이라 마커가 행정복지센터
   * 근처에 찍히는 문제를 일괄 정정한다. 필지 단위 1회 호출이라 거래 수보다 호출량이 훨씬 작고, limit/offset 으로 분할 실행할 수 있다.
   */
  @PostMapping("/deals/geocode")
  public ResponseEntity<?> backfillDealCoordinates(
      @RequestParam(defaultValue = "100000") int limit,
      @RequestParam(defaultValue = "0") int offset) {
    try {
      return ResponseEntity.ok(dealGeocodeBackfillService.backfill(limit, offset));
    } catch (Exception e) {
      log.error("DEAL_GEOCODE_BACKFILL failed", e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .body(Map.of("code", "BACKFILL_FAILED", "message", String.valueOf(e.getMessage())));
    }
  }

  /** 매물 주소(필지)로 건축물대장을 조회해 엘리베이터를 공식 데이터로 보강하고 점수를 갱신한다. */
  @PostMapping("/buildings/enrich")
  public ResponseEntity<?> enrichBuilding(
      @RequestParam long propertyId,
      @RequestParam String bun,
      @RequestParam(required = false, defaultValue = "0") String ji) {
    try {
      return buildingEnrichmentService
          .enrich(propertyId, bun, ji)
          .<ResponseEntity<?>>map(
              info ->
                  ResponseEntity.ok(
                      Map.of(
                          "message", "건축물대장으로 보강했습니다.",
                          "mgmBldrgstPk", String.valueOf(info.mgmBldrgstPk()),
                          "buildingName", String.valueOf(info.buildingName()),
                          "elevatorCount", String.valueOf(info.elevatorCount()))))
          .orElseGet(
              () ->
                  ResponseEntity.status(HttpStatus.NOT_FOUND)
                      .body(Map.of("message", "해당 필지의 건축물대장을 찾지 못했습니다.")));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    } catch (Exception e) {
      log.error("Building enrich failed", e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .body(Map.of("code", "ENRICH_FAILED", "message", String.valueOf(e.getMessage())));
    }
  }

  @PostMapping("/hospitals/sync")
  public ResponseEntity<?> syncHospitals(
      @RequestParam(required = false) String sidoCd,
      @RequestParam(required = false) Long numOfRows,
      @RequestParam(required = false) Long maxPages) {
    JobParametersBuilder builder =
        new JobParametersBuilder().addLong("runId", System.currentTimeMillis());
    if (sidoCd != null && !sidoCd.isBlank()) {
      builder.addString("sidoCd", sidoCd, false);
    }
    if (numOfRows != null) {
      builder.addLong("numOfRows", numOfRows, false);
    }
    if (maxPages != null) {
      builder.addLong("maxPages", maxPages, false);
    }
    JobParameters parameters = builder.toJobParameters();

    try {
      JobExecution execution = jobLauncher.run(hospitalSyncJob, parameters);
      return ResponseEntity.ok(summary(execution));
    } catch (Exception e) {
      log.error("HOSPITAL_SYNC trigger failed", e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .body(Map.of("code", "BATCH_LAUNCH_FAILED", "message", String.valueOf(e.getMessage())));
    }
  }

  @PostMapping("/facilities/sync")
  public ResponseEntity<?> syncDisabledFacilities(
      @RequestParam(required = false) Long numOfRows,
      @RequestParam(required = false) Long maxPages) {
    JobParametersBuilder builder =
        new JobParametersBuilder().addLong("runId", System.currentTimeMillis());
    if (numOfRows != null) {
      builder.addLong("numOfRows", numOfRows, false);
    }
    if (maxPages != null) {
      builder.addLong("maxPages", maxPages, false);
    }

    try {
      JobExecution execution = jobLauncher.run(disabledFacilitySyncJob, builder.toJobParameters());
      return ResponseEntity.ok(summary(execution));
    } catch (Exception e) {
      log.error("DISABLED_FACILITY_SYNC trigger failed", e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .body(Map.of("code", "BATCH_LAUNCH_FAILED", "message", String.valueOf(e.getMessage())));
    }
  }

  private Map<String, Object> summary(JobExecution execution) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("jobName", execution.getJobInstance().getJobName());
    body.put("jobExecutionId", execution.getId());
    body.put(
        "syncJobId",
        execution.getExecutionContext().getLong(BatchSyncJobListener.SYNC_JOB_ID_KEY, -1L));
    body.put("status", execution.getStatus().toString());
    execution
        .getStepExecutions()
        .forEach(
            step -> {
              Map<String, Object> stepInfo = new LinkedHashMap<>();
              stepInfo.put("read", step.getReadCount());
              stepInfo.put("write", step.getWriteCount());
              stepInfo.put("filter", step.getFilterCount());
              stepInfo.put("skip", step.getSkipCount());
              body.put(step.getStepName(), stepInfo);
            });
    body.put("syncStep", HospitalSyncJobConfig.SYNC_STEP);
    return body;
  }
}
