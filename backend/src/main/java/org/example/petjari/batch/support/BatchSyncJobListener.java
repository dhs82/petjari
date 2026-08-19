package org.example.petjari.batch.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.batch.core.StepExecution;

/**
 * 잡 생명주기를 sync_jobs 한 행으로 기록하는 리스너 (ETL 직적재 단일 스텝).
 *
 * <p>beforeJob: RUNNING 행을 만들고 id를 잡 실행 컨텍스트의 {@code syncJobId}로 넣는다. afterJob: 단일 스텝의 read를 받은건수,
 * write를 UPSERT건수, skip을 실패건수로 집계하고 상태를 마감한다.
 *
 * <p>잡마다 (잡명, source, 스텝명)을 주입받아 다른 도메인 잡에도 재사용한다.
 */
public class BatchSyncJobListener implements JobExecutionListener {

  public static final String SYNC_JOB_ID_KEY = "syncJobId";
  private static final Logger log = LoggerFactory.getLogger(BatchSyncJobListener.class);

  private final BatchSyncJobDao dao;
  private final ObjectMapper objectMapper;
  private final String jobName;
  private final String source;
  private final String stepName;

  public BatchSyncJobListener(
      BatchSyncJobDao dao,
      ObjectMapper objectMapper,
      String jobName,
      String source,
      String stepName) {
    this.dao = dao;
    this.objectMapper = objectMapper;
    this.jobName = jobName;
    this.source = source;
    this.stepName = stepName;
  }

  @Override
  public void beforeJob(JobExecution jobExecution) {
    long id = dao.start(jobName, source, jobParamsJson(jobExecution));
    jobExecution.getExecutionContext().putLong(SYNC_JOB_ID_KEY, id);
    log.info("sync_jobs started: id={}, job={}, source={}", id, jobName, source);
  }

  @Override
  public void afterJob(JobExecution jobExecution) {
    long id = jobExecution.getExecutionContext().getLong(SYNC_JOB_ID_KEY, -1L);
    if (id < 0) {
      log.warn("No syncJobId in context; skip sync_jobs finish for job={}", jobName);
      return;
    }
    StepExecution step = stepExecution(jobExecution);
    long fetched = step == null ? 0 : step.getReadCount();
    long upserted = step == null ? 0 : step.getWriteCount();
    long failed = step == null ? 0 : step.getSkipCount();
    boolean completed = jobExecution.getStatus() == BatchStatus.COMPLETED;
    String status = completed ? (failed > 0 ? "PARTIAL" : "SUCCESS") : "FAILED";

    dao.finish(id, status, fetched, upserted, 0, failed, errorMessage(jobExecution));
    log.info(
        "sync_jobs finished: id={}, status={}, fetched={}, upserted={}, failed={}",
        id,
        status,
        fetched,
        upserted,
        failed);
  }

  private StepExecution stepExecution(JobExecution jobExecution) {
    return jobExecution.getStepExecutions().stream()
        .filter(step -> step.getStepName().equals(stepName))
        .findFirst()
        .orElse(null);
  }

  private String jobParamsJson(JobExecution jobExecution) {
    Map<String, Object> params = new LinkedHashMap<>();
    jobExecution
        .getJobParameters()
        .getParameters()
        .forEach((key, parameter) -> params.put(key, parameter.getValue()));
    try {
      return objectMapper.writeValueAsString(params);
    } catch (Exception e) {
      return "{}";
    }
  }

  private String errorMessage(JobExecution jobExecution) {
    List<Throwable> failures = jobExecution.getAllFailureExceptions();
    if (failures.isEmpty()) {
      return null;
    }
    String message = failures.get(0).getMessage();
    return message == null ? failures.get(0).getClass().getName() : message;
  }
}
