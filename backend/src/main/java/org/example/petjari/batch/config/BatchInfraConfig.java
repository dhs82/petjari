package org.example.petjari.batch.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * 배치 인프라 공통 설정.
 *
 * <p>PETJARI 스키마를 가리키는 단일 {@link DataSource} 빈을 정의한다. 이 빈은 Spring Batch의 JobRepository 메타 저장과 외부
 * 데이터 적재(raw_ 및 도메인 테이블) 모두에 쓰인다.
 */
@Configuration
public class BatchInfraConfig {

  /**
   * petjari DB DataSource. {@code initializationFailTimeout=-1}로 두어 DB가 아직 없어도 설정 검증이 가능하고, 커넥션은 실제
   * DB 작업 시점에 lazy 획득한다.
   */
  @Bean
  @Primary
  public DataSource batchDataSource(
      @Value("${petjari.batch.datasource.url}") String url,
      @Value("${petjari.batch.datasource.username}") String username,
      @Value("${petjari.batch.datasource.password}") String password) {
    HikariConfig config = new HikariConfig();
    config.setPoolName("petjari-batch-pool");
    config.setJdbcUrl(url);
    config.setUsername(username);
    config.setPassword(password);
    config.setMaximumPoolSize(5);
    config.setInitializationFailTimeout(-1);
    return new HikariDataSource(config);
  }
}
