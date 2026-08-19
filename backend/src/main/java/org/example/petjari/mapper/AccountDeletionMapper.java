package org.example.petjari.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 탈퇴 계정에만 귀속되는 비거래 개인화 데이터를 제거한다. */
@Mapper
public interface AccountDeletionMapper {

  int deletePetProfileByMemberId(@Param("memberId") long memberId);

  int deletePetFitWeightsByMemberId(@Param("memberId") long memberId);

  int deleteFavoritesByMemberId(@Param("memberId") long memberId);

  int deleteViewHistoriesByMemberId(@Param("memberId") long memberId);

  int deleteNotificationsByMemberId(@Param("memberId") long memberId);
}
