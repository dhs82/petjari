package org.example.petjari.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.CommunityReview;
import org.example.petjari.service.ReviewService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class CommunityReviewApiController {

  private final ReviewService reviewService;

  @GetMapping
  public List<CommunityReview> list() {
    return reviewService.findCommunityReviews();
  }
}
