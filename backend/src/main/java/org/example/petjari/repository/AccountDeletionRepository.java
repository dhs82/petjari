package org.example.petjari.repository;

import lombok.RequiredArgsConstructor;
import org.example.petjari.mapper.AccountDeletionMapper;
import org.springframework.stereotype.Repository;

/** 회원 FK는 보존하면서 계정 전용 개인화 데이터만 물리 삭제하는 저장소. */
@Repository
@RequiredArgsConstructor
public class AccountDeletionRepository {

  private final AccountDeletionMapper accountDeletionMapper;

  public void deletePersonalization(long memberId) {
    accountDeletionMapper.deleteNotificationsByMemberId(memberId);
    accountDeletionMapper.deleteViewHistoriesByMemberId(memberId);
    accountDeletionMapper.deleteFavoritesByMemberId(memberId);
    accountDeletionMapper.deletePetFitWeightsByMemberId(memberId);
    accountDeletionMapper.deletePetProfileByMemberId(memberId);
  }
}
