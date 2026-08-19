package org.example.petjari.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.petjari.repository.PropertyRepository;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.AddressGeocodingService;
import org.example.petjari.service.OfferService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** demo 프로파일에서 시더가 매물·제안 더미를 실제로 적재하는지 검증(좌표 주입으로 지오코딩 불필요). */
@SpringBootTest(properties = "petjari.demo.password=petjari-demo-test-password")
@ActiveProfiles("demo")
class DemoDataSeederTest {

  @Autowired private PropertyRepository propertyRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private OfferService offerService;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("demo 프로파일 부팅 시 매물탐색용 매물과 역경매 제안이 시드된다")
  void seedsDemoData() {
    // 시더는 컨텍스트 시작(ApplicationRunner) 때 이미 실행됐다.
    assertThat(userRepository.findById("demo-agent@petjari.local")).isPresent();

    // 매물탐색(findForMap)에 더미 매물이 노출된다.
    assertThat(propertyRepository.findForMap(null, null, null, null, 100).size())
        .isGreaterThanOrEqualTo(8);

    // 집주인 직접 매물에 경쟁 제안 2건이 들어가 '받은 제안' 시연이 된다.
    long ownerId = userRepository.findById("demo-owner@petjari.local").orElseThrow().getMemberId();
    var ownerProperties = offerService.ownerProperties(ownerId);
    assertThat(ownerProperties).hasSize(1);
    long ownerPropertyId = ((Number) ownerProperties.get(0).get("id")).longValue();
    assertThat(offerService.offersForOwnerProperty(ownerId, ownerPropertyId)).hasSize(2);
  }
}
