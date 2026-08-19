package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PropertyMapper {

  List<Map<String, Object>> findForMap(
      @Param("sido") String sido,
      @Param("sigungu") String sigungu,
      @Param("eupmyeondong") String eupmyeondong,
      @Param("sold") Boolean sold,
      @Param("limit") int limit);

  List<Map<String, Object>> findById(@Param("id") long id);

  List<Map<String, Object>> findRecentViewedByUserId(
      @Param("userId") long userId, @Param("limit") int limit);

  List<Map<String, Object>> findManagedByAgentUserId(@Param("agentUserId") long agentUserId);

  List<Map<String, Object>> findManagedById(
      @Param("id") long id, @Param("agentUserId") long agentUserId);

  List<Map<String, Object>> findAdminManaged(@Param("status") String status);

  int updateAdminStatus(Map<String, Object> params);

  List<Long> findRegionId(Map<String, Object> params);

  int insertRegion(Map<String, Object> params);

  int create(Map<String, Object> params);

  int update(Map<String, Object> params);

  int deleteImages(@Param("propertyId") long propertyId);

  int insertImage(Map<String, Object> params);

  int deletePetPolicy(@Param("propertyId") long propertyId);

  int insertPetPolicy(Map<String, Object> params);

  int deleteOptions(@Param("propertyId") long propertyId);

  int insertOption(Map<String, Object> params);

  List<Map<String, Object>> findOptions(@Param("propertyId") long propertyId);

  List<Map<String, Object>> findRegistrant(@Param("propertyId") long propertyId);

  int softDelete(@Param("propertyId") long propertyId);

  int closeOwnedListings(@Param("ownerUserId") long ownerUserId);

  List<Map<String, Object>> findImages(@Param("propertyId") long propertyId);

  List<Map<String, Object>> findPetPolicy(@Param("propertyId") long propertyId);
}
