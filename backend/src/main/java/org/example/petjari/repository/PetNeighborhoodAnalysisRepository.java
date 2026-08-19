package org.example.petjari.repository;

import java.util.List;
import org.example.petjari.mapper.PetNeighborhoodAnalysisMapper;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;

@Repository
public class PetNeighborhoodAnalysisRepository {

  private final PetNeighborhoodAnalysisMapper mapper;

  public PetNeighborhoodAnalysisRepository(PetNeighborhoodAnalysisMapper mapper) {
    this.mapper = mapper;
  }

  public List<DistrictMetrics> findDistrictMetrics(String sido, String sigungu) {
    return mapper.findDistrictMetrics(sido, sigungu).stream()
        .map(
            row ->
                new DistrictMetrics(
                    RowMap.string(row, "dong_name"),
                    RowMap.intValue(row, "veterinary_count"),
                    RowMap.intValue(row, "walking_park_count"),
                    RowMap.intValue(row, "pet_service_count"),
                    RowMap.intValue(row, "daily_convenience_count"),
                    RowMap.intValue(row, "transit_count")))
        .toList();
  }

  public record DistrictMetrics(
      String dongName,
      int veterinaryCount,
      int walkingParkCount,
      int petServiceCount,
      int dailyConvenienceCount,
      int transitCount) {}
}
