package org.example.petjari.model;

import java.util.List;

public final class NearbyFacilityChat {

  private NearbyFacilityChat() {}

  public record Request(
      String message, List<Message> history, String sido, String sigungu, String petType) {

    public Request(String message, List<Message> history) {
      this(message, history, null, null, null);
    }
  }

  public record Message(String role, String content) {}

  public record Response(String answer, String model, PetNeighborhoodAnalysis analysis) {

    public Response(String answer, String model) {
      this(answer, model, null);
    }
  }

  public record PetNeighborhoodAnalysis(
      String sido,
      String sigungu,
      String petType,
      String dataNote,
      List<PetNeighborhoodDistrict> districts) {}

  public record PetNeighborhoodDistrict(
      String dongName,
      double petLifeScore,
      int veterinaryCount,
      int walkingParkCount,
      int petServiceCount,
      int dailyConvenienceCount,
      int transitCount,
      List<String> reasons,
      List<String> cautions) {}
}
