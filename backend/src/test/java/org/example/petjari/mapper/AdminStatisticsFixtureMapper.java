package org.example.petjari.mapper;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AdminStatisticsFixtureMapper {

  int insertUser(Map<String, Object> params);

  int insertRegion(Map<String, Object> params);

  int insertProperty(Map<String, Object> params);

  int insertPetPolicy(Map<String, Object> params);

  int insertPetFitScore(Map<String, Object> params);

  int insertImage(Map<String, Object> params);

  int insertReport(Map<String, Object> params);

  int insertReview(Map<String, Object> params);

  int insertOffer(Map<String, Object> params);
}
