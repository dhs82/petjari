package org.example.petjari.batch.hospital;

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
public class HospitalUpsertWriter implements ItemWriter<Hospital> {

  private static final String SOURCE = "HIRA";

  private final FacilityUpsertMapper mapper;

  public HospitalUpsertWriter(FacilityUpsertMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  public void write(Chunk<? extends Hospital> chunk) {
    List<? extends Hospital> items = chunk.getItems();
    for (Hospital item : items) {
      mapper.upsert(toParams(item));
    }
  }

  private Map<String, Object> toParams(Hospital hospital) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("facilityType", "HOSPITAL");
    params.put("externalId", hospital.getYkiho());
    params.put("name", hospital.getName());
    params.put("address", hospital.getAddress());
    params.put("latitude", hospital.getLatitude());
    params.put("longitude", hospital.getLongitude());
    params.put(
        "attributes",
        FacilityAttributes.toJson(
            "classCode", hospital.getClassCode(),
            "className", hospital.getClassName(),
            "phone", hospital.getPhone()));
    params.put("source", SOURCE);
    params.put("contentHash", contentHash(hospital));
    return params;
  }

  private static String contentHash(Hospital hospital) {
    String raw =
        String.join(
            "|",
            nullSafe(hospital.getName()),
            nullSafe(hospital.getClassCode()),
            nullSafe(hospital.getClassName()),
            nullSafe(hospital.getAddress()),
            nullSafe(hospital.getPhone()),
            hospital.getLatitude() == null ? "" : hospital.getLatitude().toPlainString(),
            hospital.getLongitude() == null ? "" : hospital.getLongitude().toPlainString());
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
