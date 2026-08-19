package org.example.petjari.repository;

import java.util.List;
import org.example.petjari.mapper.PetAmenityMapper;
import org.example.petjari.model.PetAmenityMapItem;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;

@Repository
public class PetAmenityRepository {

  private static final int MAX_LIMIT = 2000;
  private final PetAmenityMapper mapper;

  public PetAmenityRepository(PetAmenityMapper mapper) {
    this.mapper = mapper;
  }

  public List<PetAmenityMapItem> findByType(
      String type, Double minLat, Double maxLat, Double minLng, Double maxLng, int limit) {
    int safeLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
    return mapper.findByType(type, minLat, maxLat, minLng, maxLng, safeLimit).stream()
        .map(
            row ->
                new PetAmenityMapItem(
                    RowMap.string(row, "name"),
                    RowMap.string(row, "facility_type"),
                    RowMap.string(row, "sub_type"),
                    RowMap.doubleObject(row, "latitude"),
                    RowMap.doubleObject(row, "longitude"),
                    RowMap.string(row, "address"),
                    RowMap.string(row, "phone")))
        .toList();
  }
}
