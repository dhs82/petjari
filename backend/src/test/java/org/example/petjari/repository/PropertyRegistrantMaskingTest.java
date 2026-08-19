package org.example.petjari.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.example.petjari.mapper.PropertyMapper;
import org.example.petjari.model.PropertyRegistrant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PropertyRegistrantMaskingTest {

  private final PropertyMapper mapper = mock(PropertyMapper.class);
  private final PropertyRepository repository = new PropertyRepository(mapper);

  @ParameterizedTest(name = "{0} -> {1}")
  @MethodSource("ownerNames")
  @DisplayName("집주인 직접 등록 매물의 공개 등록자 이름은 서버에서 마스킹한다")
  void masksOwnerRegistrantName(String name, String expected) {
    Map<String, Object> row = new HashMap<>();
    row.put("listing_type", "BY_OWNER");
    row.put("user_name", name);
    when(mapper.findRegistrant(1L)).thenReturn(List.of(row));

    PropertyRegistrant registrant = repository.findRegistrant(1L).orElseThrow();

    assertThat(registrant.type()).isEqualTo("OWNER");
    assertThat(registrant.name()).isEqualTo(expected);
    assertThat(registrant.verified()).isFalse();
    assertThat(registrant.officeName()).isNull();
    assertThat(registrant.businessRegistrationNo()).isNull();
    assertThat(registrant.realtorLicenseNo()).isNull();
    assertThat(registrant.officePhone()).isNull();
    assertThat(registrant.officeAddress()).isNull();
  }

  @Test
  @DisplayName("중개사 등록 매물은 대표자명과 중개사무소 공개 정보를 그대로 제공한다")
  void preservesAgentRegistrantInformation() {
    Map<String, Object> row = new HashMap<>();
    row.put("listing_type", "BY_AGENT");
    row.put("user_name", "박중개");
    row.put("verified", true);
    row.put("office_name", "펫자리 공인중개사무소");
    row.put("business_registration_no", "123-45-67890");
    row.put("realtor_license_no", "서울-12345");
    row.put("office_phone", "02-1234-5678");
    row.put("office_address", "서울특별시 송파구");
    when(mapper.findRegistrant(2L)).thenReturn(List.of(row));

    PropertyRegistrant registrant = repository.findRegistrant(2L).orElseThrow();

    assertThat(registrant)
        .isEqualTo(
            new PropertyRegistrant(
                "AGENT",
                "박중개",
                true,
                "펫자리 공인중개사무소",
                "123-45-67890",
                "서울-12345",
                "02-1234-5678",
                "서울특별시 송파구"));
  }

  private static Stream<Arguments> ownerNames() {
    return Stream.of(
        Arguments.of("홍길동", "홍*동"),
        Arguments.of(" 김철 ", "김*"),
        Arguments.of("박", "*"),
        Arguments.of("남궁민수", "남**수"),
        Arguments.of(" ", "개인 등록자"),
        Arguments.of(null, "개인 등록자"));
  }
}
