package org.example.petjari.batch.facility;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.petjari.batch.support.BatchSyncJobDao;
import org.example.petjari.batch.support.BatchSyncJobListener;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * DISABLED_FACILITY_SYNC 잡 — 장애인편의시설 수집 (ETL 직적재, 단일 스텝, 병원과 동일 패턴).
 *
 * <pre>
 * Step disabledFacilitySyncStep : API → (검증·정규화) → disabled_facilities UPSERT
 * </pre>
 */
@Configuration
@EnableConfigurationProperties(DisabledFacilityProperties.class)
public class DisabledFacilitySyncJobConfig {

  public static final String JOB_NAME = "DISABLED_FACILITY_SYNC";
  public static final String SOURCE = "WELFARE";
  public static final String SYNC_STEP = "disabledFacilitySyncStep";
  private static final int CHUNK_SIZE = 100;

  @Bean
  public BatchSyncJobListener disabledFacilitySyncJobListener(
      BatchSyncJobDao batchSyncJobDao, ObjectMapper objectMapper) {
    return new BatchSyncJobListener(batchSyncJobDao, objectMapper, JOB_NAME, SOURCE, SYNC_STEP);
  }

  @Bean
  @StepScope
  public DisabledFacilityApiItemReader disabledFacilityApiItemReader(
      DisabledFacilityApiClient client,
      DisabledFacilityProperties props,
      @Value("#{jobParameters['numOfRows']}") Long numOfRows,
      @Value("#{jobParameters['maxPages']}") Long maxPages) {
    int rows = numOfRows != null ? numOfRows.intValue() : props.defaultNumOfRows();
    int pages = maxPages != null ? maxPages.intValue() : props.defaultMaxPages();
    return new DisabledFacilityApiItemReader(client, rows, pages);
  }

  @Bean
  public Step disabledFacilitySyncStep(
      JobRepository jobRepository,
      PlatformTransactionManager transactionManager,
      DisabledFacilityApiItemReader disabledFacilityApiItemReader,
      DisabledFacilityProcessor disabledFacilityProcessor,
      DisabledFacilityUpsertWriter disabledFacilityUpsertWriter) {
    return new StepBuilder(SYNC_STEP, jobRepository)
        .<RawDisabledFacility, DisabledFacility>chunk(CHUNK_SIZE, transactionManager)
        .reader(disabledFacilityApiItemReader)
        .processor(disabledFacilityProcessor)
        .writer(disabledFacilityUpsertWriter)
        .build();
  }

  @Bean
  public Job disabledFacilitySyncJob(
      JobRepository jobRepository,
      Step disabledFacilitySyncStep,
      BatchSyncJobListener disabledFacilitySyncJobListener) {
    return new JobBuilder(JOB_NAME, jobRepository)
        .listener(disabledFacilitySyncJobListener)
        .start(disabledFacilitySyncStep)
        .build();
  }
}
