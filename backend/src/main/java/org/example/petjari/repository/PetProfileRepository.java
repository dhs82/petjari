package org.example.petjari.repository;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.mapper.PetProfileMapper;
import org.example.petjari.model.PetProfile;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
public class PetProfileRepository {

  private final PetProfileMapper mapper;

  public PetProfileRepository(PetProfileMapper mapper) {
    this.mapper = mapper;
  }

  public Optional<PetProfile.Response> findByUserId(long userId) {
    return mapper.findByUserId(userId).stream()
        .map(
            row ->
                new PetProfile.Response(
                    RowMap.string(row, "primary_pet_type"),
                    RowMap.string(row, "pet_size"),
                    RowMap.intValue(row, "pet_count"),
                    RowMap.booleanValue(row, "has_mobility_needs"),
                    RowMap.booleanValue(row, "needs_quiet_home"),
                    RowMap.booleanValue(row, "needs_nearby_vet"),
                    RowMap.booleanValue(row, "needs_walking_space"),
                    RowMap.string(row, "note")))
        .findFirst();
  }

  public void save(long userId, PetProfile.Request request) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("userId", userId);
    params.put("primaryPetType", request.primaryPetType());
    params.put("petSize", request.petSize());
    params.put("petCount", request.petCount());
    params.put("hasMobilityNeeds", request.hasMobilityNeeds());
    params.put("needsQuietHome", request.needsQuietHome());
    params.put("needsNearbyVet", request.needsNearbyVet());
    params.put("needsWalkingSpace", request.needsWalkingSpace());
    params.put("note", StringUtils.hasText(request.note()) ? request.note().trim() : null);
    mapper.save(params);
  }
}
