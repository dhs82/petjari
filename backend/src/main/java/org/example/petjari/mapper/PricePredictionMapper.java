package org.example.petjari.mapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PricePredictionMapper {

  List<Map<String, Object>> comparables(
      @Param("dbType") String dbType,
      @Param("sigunguCd") String sigunguCd,
      @Param("umdName") String umdName,
      @Param("minArea") double minArea,
      @Param("maxArea") double maxArea,
      @Param("rentMode") String rentMode,
      @Param("since") LocalDate since,
      @Param("limit") int limit);

  List<Map<String, Object>> monthlyPricePerM2(
      @Param("dbType") String dbType,
      @Param("sigunguCd") String sigunguCd,
      @Param("umdName") String umdName,
      @Param("minArea") double minArea,
      @Param("maxArea") double maxArea,
      @Param("rentMode") String rentMode,
      @Param("since") LocalDate since);
}
