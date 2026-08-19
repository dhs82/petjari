package org.example.petjari.mapper;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StoreUpsertMapper {

  int upsert(Map<String, Object> params);

  int deriveConvenienceFacilities();
}
