package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {

  int countByEmail(
      @Param("email") String email, @Param("identityEmailHash") String identityEmailHash);

  int save(Map<String, Object> params);

  List<Map<String, Object>> findByEmail(@Param("email") String email);

  List<Map<String, Object>> findBySocialAccount(
      @Param("provider") String provider, @Param("providerUserId") String providerUserId);

  int countSocialAccount(
      @Param("provider") String provider, @Param("providerUserId") String providerUserId);

  List<Map<String, Object>> findAdminUsers(@Param("role") String role);

  int update(Map<String, Object> params);

  int updateRoleByMemberId(@Param("memberId") long memberId, @Param("role") String role);

  List<String> findNonDeletedEmailByMemberIdForUpdate(@Param("memberId") long memberId);

  List<String> findActiveEmailByMemberIdForUpdate(@Param("memberId") long memberId);

  int anonymizeAndSoftDeleteByMemberId(@Param("memberId") long memberId);

  int clearSocialAccountEmailByMemberId(@Param("memberId") long memberId);

  int anonymizeAgentProfileByMemberId(@Param("memberId") long memberId);

  int touchLastLogin(@Param("email") String email);

  int saveSocialAccount(Map<String, Object> params);
}
