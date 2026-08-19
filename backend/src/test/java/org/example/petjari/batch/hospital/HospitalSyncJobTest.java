package org.example.petjari.batch.hospital;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.example.petjari.batch.hospital.HospitalApiClient.HospitalApiPage;
import org.example.petjari.mapper.HospitalSyncJobAssertMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

@SpringBootTest
@SpringBatchTest
@Import(HospitalSyncJobTest.FakeApiConfig.class)
class HospitalSyncJobTest {

  @Autowired private JobLauncherTestUtils jobLauncherTestUtils;
  @Autowired private HospitalSyncJobAssertMapper assertMapper;

  @Autowired
  @Qualifier("hospitalSyncJob")
  private Job hospitalSyncJob;

  @BeforeEach
  void bindJob() {
    jobLauncherTestUtils.setJob(hospitalSyncJob);
  }

  @Test
  @DisplayName("API 응답을 정규화해 facilities upsert와 sync_jobs 기록을 수행한다")
  void runsSingleStepEtl() throws Exception {
    JobParameters params =
        new JobParametersBuilder()
            .addLong("runId", 1L)
            .addLong("numOfRows", 2L)
            .addLong("maxPages", 5L)
            .toJobParameters();

    JobExecution execution = jobLauncherTestUtils.launchJob(params);

    assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(assertMapper.countHospitals()).isEqualTo(3);
    assertThat(assertMapper.countHiraFacilities()).isEqualTo(3);
    assertThat(assertMapper.countFacilitiesWithContentHash()).isEqualTo(3);

    BigDecimal lat = assertMapper.findHospitalLatitude("Y1");
    BigDecimal lng = assertMapper.findHospitalLongitude("Y1");
    assertThat(lat).isEqualByComparingTo("37.4979");
    assertThat(lng).isEqualByComparingTo("127.0276");

    assertThat(assertMapper.findSyncStatus()).isEqualTo("SUCCESS");
    assertThat(assertMapper.findSyncSource()).isEqualTo("HIRA");
    assertThat(assertMapper.findFetchedCount()).isEqualTo(4);
    assertThat(assertMapper.findUpsertedCount()).isEqualTo(3);
    assertThat(assertMapper.findFailedCount()).isZero();
  }

  @TestConfiguration
  static class FakeApiConfig {

    @Bean
    @Primary
    HospitalApiClient fakeHospitalApiClient() {
      return (pageNo, numOfRows, sidoCd) -> {
        if (pageNo == 1) {
          return new HospitalApiPage(
              List.of(
                  raw("Y1", "한빛병원", "127.0276", "37.4979"),
                  raw("Y2", "강남의원", "127.0500", "37.5100")),
              4);
        }
        if (pageNo == 2) {
          return new HospitalApiPage(
              List.of(
                  raw("Y3", "서초병원", "126.9780", "37.5665"), raw("  ", "아이디없는병원", "127.0", "37.5")),
              4);
        }
        return new HospitalApiPage(List.of(), 4);
      };
    }

    private static RawHospital raw(String ykiho, String name, String xPos, String yPos) {
      return RawHospital.builder()
          .ykiho(ykiho)
          .yadmNm(name)
          .clCd("01")
          .clCdNm("병원")
          .addr("서울시 어딘가")
          .estbDd("20100101")
          .drTotCnt(5)
          .xPos(new BigDecimal(xPos))
          .yPos(new BigDecimal(yPos))
          .rawPayload("{\"ykiho\":\"" + ykiho + "\",\"yadmNm\":\"" + name + "\"}")
          .requestParams("{\"pageNo\":1}")
          .build();
    }
  }
}
