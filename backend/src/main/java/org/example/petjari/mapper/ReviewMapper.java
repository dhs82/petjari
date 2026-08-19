package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReviewMapper {

  List<Map<String, Object>> findByPropertyId(@Param("propertyId") long propertyId);

  List<Map<String, Object>> findCommunityReviews();

  List<Map<String, Object>> findById(@Param("id") long id);

  int countCompletedBuyerRoom(@Param("propertyId") long propertyId, @Param("userId") long userId);

  int countByPropertyAndUser(@Param("propertyId") long propertyId, @Param("userId") long userId);

  int create(Map<String, Object> params);
}
