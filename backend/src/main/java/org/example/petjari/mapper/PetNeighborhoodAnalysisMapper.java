package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PetNeighborhoodAnalysisMapper {

  List<Map<String, Object>> findDistrictMetrics(
      @Param("sido") String sido, @Param("sigungu") String sigungu);
}
