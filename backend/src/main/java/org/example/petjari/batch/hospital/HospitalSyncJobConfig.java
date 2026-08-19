package org.example.petjari.batch.hospital;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.example.petjari.batch.support.BatchSyncJobDao;
import org.example.petjari.batch.support.BatchSyncJobListener;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.support.CompositeItemProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * HOSPITAL_SYNC 잡 — 병원정보 수집 (ETL → 운영 직적재, 단일 스텝).
 *
 * <pre>
 * Job: HOSPITAL_SYNC
 *  └─ Step hospitalSyncStep : API → (검증 → 정규화) → hospitals UPSERT
 *       reader    = HospitalApiItemReader          (공공 API 페이지 스트림)
 *       processor = RawHospitalProcessor → HospitalNormalizeProcessor (검증→매핑, 합성)
 *       writer    = HospitalUpsertWriter           (자연키 ykiho UPSERT, content_hash)
 * </pre>
 *
 * 운영 이력은 {@link BatchSyncJobListener}가 sync_jobs에 기록한다. 메달리온 raw 단계 없음(설계:
 * docs/architecture/external-data-batch-design.md).
 */
@Configuration
@EnableConfigurationProperties(HiraHospitalProperties.class)
public class HospitalSyncJobConfig {

  public static final String JOB_NAME = "HOSPITAL_SYNC";
  public static final String SOURCE = "HIRA";
  public static final String SYNC_STEP = "hospitalSyncStep";
  private static final int CHUNK_SIZE = 100;

  @Bean
  public BatchSyncJobListener hospitalSyncJobListener(
      BatchSyncJobDao batchSyncJobDao, ObjectMapper objectMapper) {
    return new BatchSyncJobListener(batchSyncJobDao, objectMapper, JOB_NAME, SOURCE, SYNC_STEP);
  }

  @Bean
  @StepScope
  public HospitalApiItemReader hospitalApiItemReader(
      HospitalApiClient client,
      HiraHospitalProperties props,
      @Value("#{jobParameters['numOfRows']}") Long numOfRows,
      @Value("#{jobParameters['maxPages']}") Long maxPages,
      @Value("#{jobParameters['sidoCd']}") String sidoCd) {
    int rows = numOfRows != null ? numOfRows.intValue() : props.defaultNumOfRows();
    int pages = maxPages != null ? maxPages.intValue() : props.defaultMaxPages();
    return new HospitalApiItemReader(client, rows, pages, sidoCd);
  }

  /** 검증(RawHospital→RawHospital) → 정규화(RawHospital→Hospital) 합성 프로세서. */
  @Bean
  public CompositeItemProcessor<RawHospital, Hospital> hospitalItemProcessor(
      RawHospitalProcessor rawHospitalProcessor,
      HospitalNormalizeProcessor hospitalNormalizeProcessor) {
    CompositeItemProcessor<RawHospital, Hospital> processor = new CompositeItemProcessor<>();
    processor.setDelegates(
        List.<ItemProcessor<?, ?>>of(rawHospitalProcessor, hospitalNormalizeProcessor));
    return processor;
  }

  @Bean
  public Step hospitalSyncStep(
      JobRepository jobRepository,
      PlatformTransactionManager transactionManager,
      HospitalApiItemReader hospitalApiItemReader,
      CompositeItemProcessor<RawHospital, Hospital> hospitalItemProcessor,
      HospitalUpsertWriter hospitalUpsertWriter) {
    return new StepBuilder(SYNC_STEP, jobRepository)
        .<RawHospital, Hospital>chunk(CHUNK_SIZE, transactionManager)
        .reader(hospitalApiItemReader)
        .processor(hospitalItemProcessor)
        .writer(hospitalUpsertWriter)
        .build();
  }

  @Bean
  public Job hospitalSyncJob(
      JobRepository jobRepository,
      Step hospitalSyncStep,
      BatchSyncJobListener hospitalSyncJobListener) {
    return new JobBuilder(JOB_NAME, jobRepository)
        .listener(hospitalSyncJobListener)
        .start(hospitalSyncStep)
        .build();
  }
}
