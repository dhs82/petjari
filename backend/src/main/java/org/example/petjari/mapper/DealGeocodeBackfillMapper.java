package org.example.petjari.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DealGeocodeBackfillMapper {

  List<Map<String, Object>> findParcels(@Param("limit") int limit, @Param("offset") int offset);

  int updateParcelCoordinates(
      @Param("latitude") BigDecimal latitude,
      @Param("longitude") BigDecimal longitude,
      @Param("sigunguCd") String sigunguCd,
      @Param("umdName") String umdName,
      @Param("jibun") String jibun);
}
