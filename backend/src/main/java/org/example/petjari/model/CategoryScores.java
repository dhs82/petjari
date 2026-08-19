package org.example.petjari.model;

/** 카테고리별 객관 펫 적합도 점수(0~100, null=정보 없음). */
public record CategoryScores(
    Double access,
    Double petMobilitySafety,
    Double veterinary,
    Double walkingParks,
    Double dailyConvenience,
    Double petServices,
    Double transit) {}
