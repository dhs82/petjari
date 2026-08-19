package org.example.petjari.batch.support;

import java.util.LinkedHashMap;
import java.util.Map;
import org.example.petjari.mapper.BatchSyncJobMapper;
import org.springframework.stereotype.Component;

@Component
public class BatchSyncJobDao {

  private final BatchSyncJobMapper mapper;

  public BatchSyncJobDao(BatchSyncJobMapper mapper) {
    this.mapper = mapper;
  }

  public long start(String jobName, String source, String jobParamsJson) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("jobName", jobName);
    params.put("source", source);
    params.put("jobParams", jobParamsJson);
    mapper.start(params);
    Object key = params.get("id");
    if (key instanceof Number number) {
      return number.longValue();
    }
    throw new IllegalStateException("Failed to obtain generated id for sync_jobs");
  }

  public void finish(
      long id,
      String status,
      long fetchedCount,
      long upsertedCount,
      long skippedCount,
      long failedCount,
      String errorMessage) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("id", id);
    params.put("status", status);
    params.put("fetchedCount", fetchedCount);
    params.put("upsertedCount", upsertedCount);
    params.put("skippedCount", skippedCount);
    params.put("failedCount", failedCount);
    params.put("errorMessage", errorMessage);
    mapper.finish(params);
  }
}
