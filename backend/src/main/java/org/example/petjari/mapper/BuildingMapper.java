package org.example.petjari.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.example.petjari.batch.building.BuildingInfo;

@Mapper
public interface BuildingMapper {

  String findLegalDongCode(@Param("propertyId") long propertyId);

  int upsertBuilding(BuildingInfo building);

  int linkProperty(
      @Param("propertyId") long propertyId, @Param("mgmBldrgstPk") String mgmBldrgstPk);
}
