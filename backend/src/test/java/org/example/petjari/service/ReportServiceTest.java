package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.AdminReport;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.User;
import org.example.petjari.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class ReportServiceTest {

  @Autowired private ReportService reportService;
  @Autowired private PropertyService propertyService;
  @Autowired private UserRepository userRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @MockitoBean private AddressGeocodingService addressGeocodingService;

  @Test
  @DisplayName("회원은 매물을 신고할 수 있다")
  void createsPropertyReport() {
    User reporter = createUser("report-member@example.com", "USER");
    User agent = createUser("report-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request());

    reportService.createPropertyReport(
        reporter.getMemberId(), propertyId, "FALSE_PROPERTY", "허위 매물로 의심됩니다.");
  }

  @Test
  @DisplayName("검토 중인 동일 매물 신고는 중복 접수하지 않는다")
  void rejectsDuplicateOpenReport() {
    User reporter = createUser("report-duplicate-member@example.com", "USER");
    User agent = createUser("report-duplicate-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request());
    reportService.createPropertyReport(
        reporter.getMemberId(), propertyId, "FALSE_PROPERTY", "이미 접수할 신고입니다.");

    assertThatThrownBy(
            () ->
                reportService.createPropertyReport(
                    reporter.getMemberId(), propertyId, "FALSE_PROPERTY", "다시 접수할 신고입니다."))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("이미 접수되어 검토 중인 신고가 있습니다.");
  }

  @Test
  @DisplayName("신고 사유는 5자 이상이어야 한다")
  void rejectsShortReason() {
    User reporter = createUser("report-short-member@example.com", "USER");
    User agent = createUser("report-short-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request());

    assertThatThrownBy(
            () ->
                reportService.createPropertyReport(
                    reporter.getMemberId(), propertyId, "OTHER", "짧음"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("신고 사유는 5자 이상 입력해주세요.");
  }

  @Test
  @DisplayName("관리자는 신고 목록을 확인하고 처리 상태를 변경할 수 있다")
  void adminListsAndUpdatesReportStatus() {
    User admin = createUser("report-admin@example.com", "ADMIN");
    User reporter = createUser("report-admin-member@example.com", "USER");
    User agent = createUser("report-admin-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request());
    reportService.createPropertyReport(
        reporter.getMemberId(), propertyId, "FRAUD", "거래 조건이 의심되어 신고합니다.");

    AdminReport.Summary received =
        reportService.findAdminReports("RECEIVED").stream()
            .filter(report -> report.propertyId() != null && report.propertyId() == propertyId)
            .findFirst()
            .orElseThrow();

    assertThat(received.reporterEmail()).isEqualTo(reporter.getEmail());
    assertThat(received.propertyTitle()).isEqualTo("신고 테스트 매물");
    assertThat(received.status()).isEqualTo("RECEIVED");

    reportService.updateAdminStatus(
        admin.getMemberId(),
        received.id(),
        new AdminReport.StatusUpdateRequest("RESOLVED", "허위 신고 검토를 완료했습니다."));

    AdminReport.Summary resolved =
        reportService.findAdminReports("RESOLVED").stream()
            .filter(report -> report.id() == received.id())
            .findFirst()
            .orElseThrow();
    assertThat(resolved.resultMessage()).isEqualTo("허위 신고 검토를 완료했습니다.");
    assertThat(resolved.handledByName()).isEqualTo("신고 테스트");
    assertThat(resolved.handledAt()).isNotBlank();
  }

  @Test
  @DisplayName("커뮤니티 신고 목록은 신고자 이메일 없이 신고 내용을 제공한다")
  void findsCommunityReportsWithoutReporterEmail() {
    User reporter = createUser("report-community-member@example.com", "USER");
    User agent = createUser("report-community-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request());
    reportService.createPropertyReport(
        reporter.getMemberId(), propertyId, "WRONG_PET_POLICY", "미끄럼 방지 바닥 정보가 실제와 다릅니다.");

    assertThat(reportService.findCommunityReports())
        .anySatisfy(
            report -> {
              assertThat(report.propertyId()).isEqualTo(propertyId);
              assertThat(report.propertyTitle()).isEqualTo("신고 테스트 매물");
              assertThat(report.reportType()).isEqualTo("WRONG_PET_POLICY");
              assertThat(report.reporterName()).isEqualTo("신고 테스트");
            });
  }

  @Test
  @DisplayName("비공개 매물 신고는 공개 커뮤니티에서 노출하지 않고 관리자 목록에는 유지한다")
  void hidesUnpublishedPropertyReportsFromCommunity() {
    User reporter = createUser("report-hidden-member@example.com", "USER");
    User agent = createUser("report-hidden-agent@example.com", "AGENT");
    long propertyId = propertyService.create(agent.getMemberId(), request());
    reportService.createPropertyReport(
        reporter.getMemberId(), propertyId, "WRONG_PET_POLICY", "반려동물 허용 정책이 실제와 다릅니다.");
    propertyService.updateAdminStatus(
        propertyId, new AdminProperty.StatusUpdateRequest("REJECTED", "정책 증빙 부족"));

    assertThat(reportService.findCommunityReports())
        .noneMatch(report -> report.propertyId() != null && report.propertyId() == propertyId);
    assertThat(reportService.findAdminReports(null))
        .anyMatch(report -> report.propertyId() != null && report.propertyId() == propertyId);
  }

  @Test
  @DisplayName("관리자 신고 처리 상태는 허용된 값만 사용할 수 있다")
  void rejectsInvalidAdminReportStatus() {
    User admin = createUser("report-invalid-admin@example.com", "ADMIN");

    assertThatThrownBy(
            () ->
                reportService.updateAdminStatus(
                    admin.getMemberId(),
                    999_999L,
                    new AdminReport.StatusUpdateRequest("DONE", "잘못된 상태")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("지원하지 않는 신고 상태입니다.");
  }

  @Test
  @DisplayName("좌표가 없는 매물도 주소 좌표 변환 후 신고할 수 있다")
  void reportsGeocodedProperty() {
    User reporter = createUser("report-geocode-member@example.com", "USER");
    User agent = createUser("report-geocode-agent@example.com", "AGENT");
    when(addressGeocodingService.findCoordinates("서울특별시 종로구 청운동 10"))
        .thenReturn(Optional.of(new AddressGeocodingService.Coordinates(37.5842, 126.9681)));

    long propertyId = propertyService.create(agent.getMemberId(), requestWithoutCoordinates());

    reportService.createPropertyReport(
        reporter.getMemberId(), propertyId, "WRONG_PET_POLICY", "반려동물 허용 정책이 실제와 다릅니다.");
  }

  private User createUser(String email, String role) {
    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode("pass1234"));
    user.setName("신고 테스트");
    user.setPhone("010-2345-6789");
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return userRepository.findById(email).orElseThrow();
  }

  private PropertyForm.Request request() {
    return new PropertyForm.Request(
        new PropertyForm.RegionSelection("11", "서울특별시", "11110", "종로구", "11110101", "청운동"),
        "신고 테스트 매물",
        "신고 테스트용 매물입니다.",
        "OFFICETEL",
        "MONTHLY_RENT",
        false,
        "서울특별시 종로구 청운동 10",
        "101호",
        37.5842,
        126.9681,
        10000000L,
        650000L,
        null,
        70000L,
        28.5,
        3,
        5,
        1,
        1,
        "2026-06-15",
        List.of(
            new PropertyForm.ImageInput("https://example.com/report-property.jpg", "GENERAL", 0)),
        new PropertyForm.PetPolicyInput(
            true,
            List.of("DOG", "CAT"),
            "ANY",
            2,
            0L,
            true,
            true,
            true,
            true,
            false,
            true,
            "현관 안전문 포함"));
  }

  private PropertyForm.Request requestWithoutCoordinates() {
    PropertyForm.Request request = request();
    return new PropertyForm.Request(
        request.region(),
        request.title(),
        request.description(),
        request.propertyType(),
        request.tradeType(),
        request.sold(),
        request.address(),
        request.addressDetail(),
        null,
        null,
        request.depositAmount(),
        request.monthlyRent(),
        request.saleAmount(),
        request.maintenanceFee(),
        request.areaM2(),
        request.floor(),
        request.totalFloors(),
        request.roomCount(),
        request.bathroomCount(),
        request.availableFrom(),
        request.images(),
        request.petPolicy());
  }
}
