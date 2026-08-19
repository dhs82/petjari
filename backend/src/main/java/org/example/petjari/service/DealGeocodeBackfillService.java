package org.example.petjari.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.example.petjari.batch.deal.SigunguNameResolver;
import org.example.petjari.mapper.DealGeocodeBackfillMapper;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class DealGeocodeBackfillService {

  private final DealGeocodeBackfillMapper mapper;
  private final AddressGeocodingService geocoder;
  private final SigunguNameResolver sigunguNameResolver;

  public DealGeocodeBackfillService(
      DealGeocodeBackfillMapper mapper,
      AddressGeocodingService geocoder,
      SigunguNameResolver sigunguNameResolver) {
    this.mapper = mapper;
    this.geocoder = geocoder;
    this.sigunguNameResolver = sigunguNameResolver;
  }

  public Map<String, Object> backfill(int limit, int offset) {
    int safeLimit = Math.max(1, limit);
    int safeOffset = Math.max(0, offset);
    List<Map<String, Object>> parcels = mapper.findParcels(safeLimit, safeOffset);

    int geocoded = 0;
    int failed = 0;
    long updatedRows = 0;
    int processed = 0;

    for (Map<String, Object> parcel : parcels) {
      String sigunguCd = RowMap.string(parcel, "sigungu_cd");
      String umdName = RowMap.string(parcel, "umd_name");
      String jibun = RowMap.string(parcel, "jibun");
      processed++;

      String fullName = sigunguNameResolver.fullNameOf(sigunguCd);
      String address = ((fullName == null ? "" : fullName + " ") + umdName + " " + jibun).trim();
      Optional<AddressGeocodingService.Coordinates> coordinates = geocoder.findCoordinates(address);
      if (coordinates.isEmpty()) {
        failed++;
        continue;
      }

      updatedRows +=
          mapper.updateParcelCoordinates(
              BigDecimal.valueOf(coordinates.get().latitude()),
              BigDecimal.valueOf(coordinates.get().longitude()),
              sigunguCd,
              umdName,
              jibun);
      geocoded++;

      if (processed % 500 == 0) {
        log.info(
            "Deal geocode backfill progress: {}/{} parcels (success {}, failed {}, updated {})",
            processed,
            parcels.size(),
            geocoded,
            failed,
            updatedRows);
      }
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("parcels", parcels.size());
    result.put("geocoded", geocoded);
    result.put("failed", failed);
    result.put("updatedRows", updatedRows);
    result.put("offset", offset);
    result.put("limit", limit);
    log.info("Deal geocode backfill completed: {}", result);
    return result;
  }
}
