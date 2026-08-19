package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RecommendationMapper {

  List<Map<String, Object>> findCandidates(
      @Param("limit") int limit, @Param("tradeType") String tradeType);
}
