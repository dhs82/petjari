package org.example.petjari.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PropertyViewHistoryMapper {

  int updateViewedAt(@Param("userId") long userId, @Param("propertyId") long propertyId);

  int insert(@Param("userId") long userId, @Param("propertyId") long propertyId);

  List<Long> findLatestIds(@Param("userId") long userId, @Param("keepLimit") int keepLimit);

  int deleteExcept(@Param("userId") long userId, @Param("keepIds") List<Long> keepIds);
}
