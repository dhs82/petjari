package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PetFitScoreMapper {

  List<Map<String, Object>> findCoordinates(@Param("propertyId") long propertyId);

  List<Map<String, Object>> findPetPolicy(@Param("propertyId") long propertyId);

  List<Map<String, Object>> countNearby(
      @Param("minLat") double minLat,
      @Param("maxLat") double maxLat,
      @Param("minLng") double minLng,
      @Param("maxLng") double maxLng,
      @Param("lat") double lat,
      @Param("lng") double lng,
      @Param("radiusMeters") double radiusMeters);

  int saveScores(Map<String, Object> params);

  List<Map<String, Object>> findScores(@Param("propertyId") long propertyId);

  List<Long> findActivePropertyIds();

  List<Map<String, Object>> findWeights(@Param("userId") long userId);

  int saveWeights(Map<String, Object> params);

  List<Map<String, Object>> findScoredProperties(
      @Param("sido") String sido,
      @Param("sigungu") String sigungu,
      @Param("eupmyeondong") String eupmyeondong,
      @Param("limit") int limit);

  List<Map<String, Object>> findScoredDeals(
      @Param("sidoCode") String sidoCode,
      @Param("sigunguCode") String sigunguCode,
      @Param("eupmyeondong") String eupmyeondong,
      @Param("limit") int limit);
}
