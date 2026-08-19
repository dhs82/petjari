package org.example.petjari.ingest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.FacilityUpsertMapper;
import org.springframework.stereotype.Repository;

@Repository
public class FacilityUpsertDao {

  private final FacilityUpsertMapper mapper;

  public FacilityUpsertDao(FacilityUpsertMapper mapper) {
    this.mapper = mapper;
  }

  public int upsertBatch(List<FacilityRow> rows) {
    if (rows.isEmpty()) {
      return 0;
    }
    for (FacilityRow row : rows) {
      mapper.upsert(toParams(row));
    }
    return rows.size();
  }

  private Map<String, Object> toParams(FacilityRow row) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("facilityType", row.facilityType());
    params.put("externalId", row.externalId());
    params.put("name", row.name());
    params.put("address", row.address());
    params.put("latitude", row.latitude());
    params.put("longitude", row.longitude());
    params.put("attributes", row.attributesJson());
    params.put("source", row.source());
    params.put("contentHash", contentHash(row));
    return params;
  }

  private static String contentHash(FacilityRow row) {
    String raw =
        String.join(
            "|",
            nullSafe(row.name()),
            nullSafe(row.address()),
            row.latitude() == null ? "" : row.latitude().toPlainString(),
            row.longitude() == null ? "" : row.longitude().toPlainString(),
            nullSafe(row.attributesJson()));
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
      StringBuilder hex = new StringBuilder(digest.length * 2);
      for (byte b : digest) {
        hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
      }
      return hex.toString();
    } catch (NoSuchAlgorithmException e) {
      return null;
    }
  }

  private static String nullSafe(String value) {
    return value == null ? "" : value;
  }
}
