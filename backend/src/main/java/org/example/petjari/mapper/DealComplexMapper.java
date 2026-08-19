package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DealComplexMapper {

  List<Map<String, Object>> listComplexes(
      @Param("dealType") String dealType,
      @Param("gugunCode") String gugunCode,
      @Param("dongName") String dongName,
      @Param("limit") int limit);

  List<Map<String, Object>> complexDeals(
      @Param("dealType") String dealType,
      @Param("aptName") String aptName,
      @Param("umdName") String umdName,
      @Param("sigunguCd") String sigunguCd);

  List<Map<String, Object>> monthlyTrend(
      @Param("dealType") String dealType,
      @Param("aptName") String aptName,
      @Param("umdName") String umdName,
      @Param("sigunguCd") String sigunguCd);
}
