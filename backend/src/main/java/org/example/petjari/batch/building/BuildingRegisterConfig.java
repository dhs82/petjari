package org.example.petjari.batch.building;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** 건축물대장 설정 프로퍼티 활성화(잡 구성 없이 enrichment 클라이언트만 쓰므로 별도 Config로 둔다). */
@Configuration
@EnableConfigurationProperties(BuildingRegisterProperties.class)
public class BuildingRegisterConfig {}
