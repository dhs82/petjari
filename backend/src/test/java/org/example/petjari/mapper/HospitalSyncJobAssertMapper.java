package org.example.petjari.mapper;

import java.math.BigDecimal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface HospitalSyncJobAssertMapper {

  long countHospitals();

  long countHiraFacilities();

  long countFacilitiesWithContentHash();

  BigDecimal findHospitalLatitude(@Param("externalId") String externalId);

  BigDecimal findHospitalLongitude(@Param("externalId") String externalId);

  String findSyncStatus();

  String findSyncSource();

  long findFetchedCount();

  long findUpsertedCount();

  long findFailedCount();
}
