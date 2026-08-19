package org.example.petjari.batch.deal;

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
 * DEAL_SYNC 잡 — 국토부 실거래가 수집 (ETL 직적재, 단일 스텝). 한 실행 = 한 시군구(LAWD_CD) × 한 월(DEAL_YMD).
 *
 * <pre>
 * Step dealSyncStep : RTMS API → (검증·동좌표·주변시설점수) → transaction_deals UPSERT
 * </pre>
 */
@Configuration
@EnableConfigurationProperties(RtmsDealProperties.class)
public class DealSyncJobConfig {

  public static final String JOB_NAME = "DEAL_SYNC";
  public static final String SOURCE = "MOLIT_RTMS";
  public static final String SYNC_STEP = "dealSyncStep";
  private static final int CHUNK_SIZE = 100;

  @Bean
  public BatchSyncJobListener dealSyncJobListener(
      BatchSyncJobDao batchSyncJobDao, ObjectMapper objectMapper) {
    return new BatchSyncJobListener(batchSyncJobDao, objectMapper, JOB_NAME, SOURCE, SYNC_STEP);
  }

  @Bean
  @StepScope
  public RtmsDealItemReader rtmsDealItemReader(
      RtmsDealApiClient client,
      @Value("#{jobParameters['dealType']}") String dealType,
      @Value("#{jobParameters['lawdCd']}") String lawdCd,
      @Value("#{jobParameters['dealYmd']}") String dealYmd,
      @Value("#{jobParameters['numOfRows']}") Long numOfRows,
      @Value("#{jobParameters['maxPages']}") Long maxPages) {
    String type = dealType != null ? dealType : "APT_TRADE";
    int rows = numOfRows != null ? numOfRows.intValue() : 1000;
    int pages = maxPages != null ? maxPages.intValue() : 5;
    return new RtmsDealItemReader(client, type, lawdCd, dealYmd, rows, pages);
  }

  @Bean
  public Step dealSyncStep(
      JobRepository jobRepository,
      PlatformTransactionManager transactionManager,
      RtmsDealItemReader rtmsDealItemReader,
      DealScoringProcessor dealScoringProcessor,
      TransactionDealUpsertWriter transactionDealUpsertWriter) {
    return new StepBuilder(SYNC_STEP, jobRepository)
        .<RawDeal, TransactionDeal>chunk(CHUNK_SIZE, transactionManager)
        .reader(rtmsDealItemReader)
        .processor(dealScoringProcessor)
        .writer(transactionDealUpsertWriter)
        .build();
  }

  @Bean
  public Job dealSyncJob(
      JobRepository jobRepository, Step dealSyncStep, BatchSyncJobListener dealSyncJobListener) {
    return new JobBuilder(JOB_NAME, jobRepository)
        .listener(dealSyncJobListener)
        .start(dealSyncStep)
        .build();
  }
}
