package org.example.petjari.batch.facility;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.batch.support.FacilityAttributes;
import org.example.petjari.mapper.FacilityUpsertMapper;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.stereotype.Component;

@Component
public class DisabledFacilityUpsertWriter implements ItemWriter<DisabledFacility> {

  private static final String SOURCE = "WELFARE";

  private final FacilityUpsertMapper mapper;

  public DisabledFacilityUpsertWriter(FacilityUpsertMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  public void write(Chunk<? extends DisabledFacility> chunk) {
    List<? extends DisabledFacility> items = chunk.getItems();
    for (DisabledFacility item : items) {
      mapper.upsert(toParams(item));
    }
  }

  private Map<String, Object> toParams(DisabledFacility facility) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("facilityType", "DISABLED_FACILITY");
    params.put("externalId", facility.getWfcltId());
    params.put("name", facility.getName());
    params.put("address", facility.getAddress());
    params.put("latitude", facility.getLatitude());
    params.put("longitude", facility.getLongitude());
    params.put(
        "attributes",
        FacilityAttributes.toJson(
            "subType", facility.getFacilityType(), "isOperating", facility.isOperating()));
    params.put("source", SOURCE);
    params.put("contentHash", contentHash(facility));
    return params;
  }

  private static String contentHash(DisabledFacility facility) {
    String raw =
        String.join(
            "|",
            nullSafe(facility.getName()),
            nullSafe(facility.getFacilityType()),
            nullSafe(facility.getAddress()),
            String.valueOf(facility.isOperating()),
            facility.getLatitude() == null ? "" : facility.getLatitude().toPlainString(),
            facility.getLongitude() == null ? "" : facility.getLongitude().toPlainString());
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
