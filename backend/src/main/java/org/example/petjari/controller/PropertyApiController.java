package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.Property;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.PropertyImageStorageService;
import org.example.petjari.service.PropertyOptionDetectionService;
import org.example.petjari.service.PropertyService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/properties")
@RequiredArgsConstructor
public class PropertyApiController {

  private final PropertyService propertyService;
  private final PropertyImageStorageService propertyImageStorageService;
  private final PropertyOptionDetectionService propertyOptionDetectionService;
  private final UserRepository userRepository;

  @GetMapping
  public List<Property> list(
      @RequestParam(required = false) String sido,
      @RequestParam(required = false) String sigungu,
      @RequestParam(required = false) String eupmyeondong,
      @RequestParam(required = false) Boolean sold,
      @RequestParam(defaultValue = "300") int limit) {
    return propertyService.findForMap(sido, sigungu, eupmyeondong, sold, limit);
  }

  @GetMapping("/{id:\\d+}")
  public ResponseEntity<?> detail(@PathVariable long id) {
    return propertyService
        .findById(id)
        .<ResponseEntity<?>>map(ResponseEntity::ok)
        .orElseGet(
            () ->
                ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "매물을 찾을 수 없습니다.")));
  }

  @GetMapping("/{id:\\d+}/images")
  public ResponseEntity<?> images(@PathVariable long id) {
    return propertyService
        .findImages(id)
        .<ResponseEntity<?>>map(ResponseEntity::ok)
        .orElseGet(
            () ->
                ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "매물을 찾을 수 없습니다.")));
  }

  @GetMapping("/{id:\\d+}/options")
  public ResponseEntity<?> options(@PathVariable long id) {
    return propertyService
        .findOptions(id)
        .<ResponseEntity<?>>map(ResponseEntity::ok)
        .orElseGet(
            () ->
                ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "매물을 찾을 수 없습니다.")));
  }

  @GetMapping("/{id:\\d+}/registrant")
  public ResponseEntity<?> registrant(@PathVariable long id) {
    return propertyService
        .findRegistrant(id)
        .<ResponseEntity<?>>map(ResponseEntity::ok)
        .orElseGet(
            () ->
                ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "매물을 찾을 수 없습니다.")));
  }

  @GetMapping("/mine")
  public ResponseEntity<?> managedList(HttpServletRequest req) {
    Optional<User> user = currentAuthenticated(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(propertyService.findManagedByAgentUserId(user.get().getMemberId()));
  }

  @GetMapping("/mine/{id}")
  public ResponseEntity<?> managedDetail(HttpServletRequest req, @PathVariable long id) {
    Optional<User> user = currentAuthenticated(req);
    if (user.isEmpty()) {
      return unauthorized();
    }

    return propertyService
        .findManagedById(user.get().getMemberId(), id)
        .<ResponseEntity<?>>map(ResponseEntity::ok)
        .orElseGet(
            () ->
                ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "관리할 매물을 찾을 수 없습니다.")));
  }

  @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<?> uploadImage(
      HttpServletRequest req, @RequestParam("file") MultipartFile file) {
    Optional<User> user = currentAuthenticated(req);
    if (user.isEmpty()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "로그인이 필요합니다."));
    }

    try {
      String imageUrl = propertyImageStorageService.store(file);
      // 비율 왜곡(가로 늘림) 판정은 부가 기능 — 실패해도 업로드는 성공시키고 distorted=null(미검사) 반환.
      Boolean distorted = propertyOptionDetectionService.detectDistortion(file);
      Map<String, Object> body = new LinkedHashMap<>();
      body.put("imageUrl", imageUrl);
      body.put("imageType", "GENERAL");
      body.put("distorted", distorted);
      return ResponseEntity.status(HttpStatus.CREATED).body(body);
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    } catch (IllegalStateException e) {
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .body(Map.of("message", e.getMessage()));
    }
  }

  @PostMapping(value = "/detect-options", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<?> detectOptions(
      HttpServletRequest req, @RequestParam("files") List<MultipartFile> files) {
    Optional<User> user = currentAuthenticated(req);
    if (user.isEmpty()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "로그인이 필요합니다."));
    }

    try {
      return ResponseEntity.ok(propertyOptionDetectionService.detect(files));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    } catch (IllegalStateException e) {
      // ai-service 비활성/통신 실패 — 프론트는 수동 선택으로 자연스럽게 폴백한다.
      return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", e.getMessage()));
    }
  }

  @PostMapping
  public ResponseEntity<?> create(
      HttpServletRequest req,
      @Valid @RequestBody PropertyForm.Request request,
      @RequestParam(required = false, defaultValue = "BY_AGENT") String listingType,
      @RequestParam(required = false) String requestedConditions) {
    Optional<User> user = currentAuthenticated(req);
    if (user.isEmpty()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "로그인이 필요합니다."));
    }

    // 집주인 직접 등록(BY_OWNER)은 누구나, 중개사 등록(BY_AGENT)은 중개사/관리자만.
    boolean owner = "BY_OWNER".equals(listingType);
    boolean isAgent = "AGENT".equals(user.get().getRole()) || "ADMIN".equals(user.get().getRole());
    if (!owner && !isAgent) {
      return agentRegistrationForbidden();
    }
    String resolvedType = owner ? "BY_OWNER" : "BY_AGENT";
    String conditions = owner ? requestedConditions : null;

    try {
      long propertyId =
          propertyService.create(user.get().getMemberId(), request, resolvedType, conditions);
      return ResponseEntity.status(HttpStatus.CREATED)
          .body(Map.of("message", "매물이 등록되었습니다.", "propertyId", propertyId));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  private Optional<User> currentAuthenticated(HttpServletRequest req) {
    UserSession currentUser = WebSupport.currentUser(req);
    if (currentUser == null) {
      return Optional.empty();
    }
    Optional<User> user = userRepository.findById(currentUser.getId());
    if (user.isEmpty()) {
      WebSupport.logout(req);
    }
    return user;
  }

  @PutMapping("/{id}")
  public ResponseEntity<?> update(
      HttpServletRequest req,
      @PathVariable long id,
      @Valid @RequestBody PropertyForm.Request request) {
    Optional<User> user = currentAuthenticated(req);
    if (user.isEmpty()) {
      return unauthorized();
    }

    try {
      propertyService.update(user.get().getMemberId(), id, request);
      return ResponseEntity.ok(Map.of("message", "매물 정보가 수정되었습니다."));
    } catch (IllegalArgumentException e) {
      HttpStatus status =
          "수정할 매물을 찾을 수 없습니다.".equals(e.getMessage())
              ? HttpStatus.NOT_FOUND
              : HttpStatus.BAD_REQUEST;
      return ResponseEntity.status(status).body(Map.of("message", e.getMessage()));
    }
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<?> delete(HttpServletRequest req, @PathVariable long id) {
    Optional<User> user = currentAuthenticated(req);
    if (user.isEmpty()) {
      return unauthorized();
    }

    try {
      propertyService.delete(user.get().getMemberId(), id);
      return ResponseEntity.ok(Map.of("message", "매물이 삭제되었습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
    }
  }

  private ResponseEntity<Map<String, String>> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Map.of("message", "로그인이 필요한 서비스입니다."));
  }

  private ResponseEntity<Map<String, String>> agentRegistrationForbidden() {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(Map.of("message", "중개사 또는 관리자만 중개사 매물을 등록할 수 있습니다."));
  }
}
