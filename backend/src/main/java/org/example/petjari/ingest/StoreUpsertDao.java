package org.example.petjari.ingest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.StoreUpsertMapper;
import org.springframework.stereotype.Repository;

@Repository
public class StoreUpsertDao {

  private final StoreUpsertMapper mapper;

  public StoreUpsertDao(StoreUpsertMapper mapper) {
    this.mapper = mapper;
  }

  public int upsertBatch(List<StoreRow> rows) {
    if (rows.isEmpty()) {
      return 0;
    }
    for (StoreRow row : rows) {
      mapper.upsert(toParams(row));
    }
    return rows.size();
  }

  public int deriveConvenienceFacilities() {
    return mapper.deriveConvenienceFacilities();
  }

  private Map<String, Object> toParams(StoreRow row) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("storeNo", row.storeNo());
    params.put("name", row.name());
    params.put("branch", row.branch());
    params.put("catLarge", row.catLarge());
    params.put("catMid", row.catMid());
    params.put("catSmall", row.catSmall());
    params.put("sidoName", row.sidoName());
    params.put("sigunguCode", row.sigunguCode());
    params.put("sigunguName", row.sigunguName());
    params.put("adminDongCode", row.adminDongCode());
    params.put("adminDongName", row.adminDongName());
    params.put("jibunAddress", row.jibunAddress());
    params.put("roadAddress", row.roadAddress());
    params.put("latitude", row.latitude());
    params.put("longitude", row.longitude());
    return params;
  }
}
