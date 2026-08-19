package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PetProfileMapper {

  List<Map<String, Object>> findByUserId(@Param("userId") long userId);

  int save(Map<String, Object> params);
}
