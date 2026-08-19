package org.example.petjari.service;

import lombok.RequiredArgsConstructor;
import org.example.petjari.repository.AccountDeletionRepository;
import org.example.petjari.repository.InterestRepository;
import org.example.petjari.repository.PropertyOfferRepository;
import org.example.petjari.repository.PropertyRepository;
import org.example.petjari.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원 탈퇴의 DB 생명주기를 한 트랜잭션으로 처리한다. 참조 무결성과 거래 이력은 보존한다. */
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

  private final UserRepository userRepository;
  private final AccountDeletionRepository accountDeletionRepository;
  private final InterestRepository interestRepository;
  private final PropertyRepository propertyRepository;
  private final PropertyOfferRepository propertyOfferRepository;

  @Transactional
  public void withdraw(long memberId) {
    String email =
        userRepository
            .findNonDeletedEmailByMemberIdForUpdate(memberId)
            .orElseThrow(() -> new IllegalArgumentException("삭제할 회원을 찾을 수 없습니다."));

    // 먼저 매물 행을 잠그고 제안 수신을 닫아 동시에 시작된 제안이 뒤늦게 PENDING으로 남지 않게 한다.
    // 행은 채팅·제안·후기 FK와 운영 이력을 위해 보존하되 공개/신규 거래 대상에서는 제외한다.
    propertyRepository.closeOwnedListings(memberId);
    // 제안자가 탈퇴하는 경우와 탈퇴자의 매물에 도착한 경우 모두 더 이상 선택할 수 없게 한다.
    propertyOfferRepository.closePendingRelatedToUser(memberId);
    // 펫 프로필·가중치·관심·열람·알림은 거래 증적이 아닌 계정 전용 개인화 데이터이므로 제거한다.
    accountDeletionRepository.deletePersonalization(memberId);
    // 소셜 제공자 식별자는 재연결 방지 tombstone으로 유지하고, 복제된 이메일만 제거한다.
    userRepository.clearSocialAccountEmailByMemberId(memberId);
    // 중개사 FK 행과 비식별 거래 통계는 남기되 사업자·연락·주소 식별 정보는 제거한다.
    userRepository.anonymizeAgentProfileByMemberId(memberId);

    if (userRepository.anonymizeAndSoftDeleteByMemberId(memberId) != 1) {
      throw new IllegalStateException("회원 탈퇴 상태를 저장하지 못했습니다.");
    }
    interestRepository.deleteAllByUserId(email);
  }
}
