package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PetAmenityMapper {

  List<Map<String, Object>> findByType(
      @Param("facilityType") String facilityType,
      @Param("minLat") Double minLat,
      @Param("maxLat") Double maxLat,
      @Param("minLng") Double minLng,
      @Param("maxLng") Double maxLng,
      @Param("limit") int limit);
}
