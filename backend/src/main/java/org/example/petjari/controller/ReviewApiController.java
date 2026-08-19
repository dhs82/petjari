package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.Review;
import org.example.petjari.model.UserSession;
import org.example.petjari.service.PropertyService;
import org.example.petjari.service.ReviewService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 매물 후기. 조회는 공개이며, 등록은 거래 완료 채팅의 구매자가 매물별 한 번만 할 수 있다. */
@RestController
@RequestMapping("/api/properties/{propertyId}/reviews")
@RequiredArgsConstructor
public class ReviewApiController {

  private final ReviewService reviewService;
  private final PropertyService propertyService;

  @GetMapping
  public ResponseEntity<?> list(@PathVariable long propertyId) {
    if (propertyService.findById(propertyId).isEmpty()) {
      return error(HttpStatus.NOT_FOUND, "매물을 찾을 수 없습니다.");
    }
    return ResponseEntity.ok(reviewService.findByProperty(propertyId));
  }

  @PostMapping
  public ResponseEntity<?> create(
      HttpServletRequest req, @PathVariable long propertyId, @RequestBody ReviewRequest request) {
    UserSession user = WebSupport.currentUser(req);
    if (user == null || user.getMemberId() == null) {
      return error(HttpStatus.UNAUTHORIZED, "로그인이 필요한 서비스입니다.");
    }
    if (propertyService.findById(propertyId).isEmpty()) {
      return error(HttpStatus.NOT_FOUND, "매물을 찾을 수 없습니다.");
    }

    Integer rating = request.rating();
    if (rating == null || rating < 1 || rating > 5) {
      return error(HttpStatus.BAD_REQUEST, "별점은 1~5 사이로 입력해주세요.");
    }
    Integer petLivingRating = request.petLivingRating();
    if (petLivingRating != null && (petLivingRating < 1 || petLivingRating > 5)) {
      return error(HttpStatus.BAD_REQUEST, "반려생활 별점은 1~5 사이로 입력해주세요.");
    }
    String content = WebSupport.trim(request.content());
    if (content.isBlank()) {
      return error(HttpStatus.BAD_REQUEST, "후기 내용을 입력해주세요.");
    }

    Review created =
        reviewService.create(propertyId, user.getMemberId(), rating, petLivingRating, content);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(Map.of("message", "후기가 등록되었습니다.", "review", created));
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("message", message));
  }

  public record ReviewRequest(Integer rating, Integer petLivingRating, String content) {}
}
