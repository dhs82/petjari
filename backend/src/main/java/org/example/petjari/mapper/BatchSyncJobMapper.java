package org.example.petjari.mapper;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BatchSyncJobMapper {

  int start(Map<String, Object> params);

  int finish(Map<String, Object> params);
}
