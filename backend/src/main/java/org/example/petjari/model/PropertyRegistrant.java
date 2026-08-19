package org.example.petjari.model;

/**
 * 매물 등록자(올린 사람) 공개 정보. 매물 상세에서 "누가 내놓았는지" 보여주기 위한 발췌 결과다.
 *
 * <p>{@code type}이 {@code AGENT}면 공인중개사무소 정보(상호·등록번호·중개사무소 연락처·주소)를 공개한다. {@code OWNER}(집주인 직접 등록)면
 * 개인정보 보호를 위해 이름은 마스킹하고 사무소 필드는 모두 {@code null}이며, 연락은 채팅으로 유도한다.
 */
public record PropertyRegistrant(
    String type,
    String name,
    boolean verified,
    String officeName,
    String businessRegistrationNo,
    String realtorLicenseNo,
    String officePhone,
    String officeAddress) {}
