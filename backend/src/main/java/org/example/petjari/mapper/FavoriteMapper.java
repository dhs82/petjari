package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FavoriteMapper {

  List<Long> findPropertyIdsByUserId(@Param("userId") long userId);

  List<Map<String, Object>> findPropertiesByUserId(@Param("userId") long userId);

  Integer countFavorite(@Param("userId") long userId, @Param("propertyId") long propertyId);

  Integer countAvailableProperty(@Param("propertyId") long propertyId);

  int add(@Param("userId") long userId, @Param("propertyId") long propertyId);

  int delete(@Param("userId") long userId, @Param("propertyId") long propertyId);
}
